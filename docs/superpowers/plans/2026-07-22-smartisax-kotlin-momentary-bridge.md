# Smartisax Kotlin Momentary Bridge Implementation Plan

> **For agentic workers:** REQUIRED SUB-SKILL: Use superpowers:subagent-driven-development to implement this plan task-by-task. Steps use checkbox (`- [ ]`) syntax for tracking.

**Goal:** Migrate screenshot/lock-screen momentary controls and the complete 18-method `ShellBridge` ABI from Java to behavior-equivalent Kotlin while leaving Activity, Portal/Agent protocols, general input, screen capture and all device state untouched.

**Architecture:** Task 1 adds one deliberately unwired, platform-neutral `MomentaryControls.kt` contract/seam file and moves the existing `MomentaryActionGateway` declaration into it. Task 2 adds the controller to that same file, adds one Android gateway file, replaces `ShellBridge.java` with `ShellBridge.kt`, and exposes a same-file facade from `SmartisaxAgentConfig.kt`; this is the only decomposition that reaches the required 13J/22K then 12J/24K source counts without empty files. `QuickControlsController` continues to own state rereads and JSON stays at the bridge boundary.

**Tech Stack:** Kotlin 2.3.21, Java 8 bytecode, Android 11/API 30 runtime contract, AGP 8.13.2, Gradle 8.13, JUnit 4/Robolectric, Python `unittest`, `org.json`.

## Global Constraints

- Approved design: `docs/superpowers/specs/2026-07-21-smartisax-kotlin-native-dock-design.md`; slice review base is exactly `9e9a15d6d4b80015b36abda5b2923076d4b889bd` on `codex/kotlin-platform-controls` in `${HOME}/Documents/Smartisax/.worktrees/smartisax-kotlin-platform-controls`. The reviewed plan is committed after that SHA; Task 1 records the actual plan-commit HEAD as its implementation base, and Task 2 records the approved Task 1 HEAD as its implementation base.
- Use the existing linked worktree. Never create another worktree and never modify the project-root checkout or unrelated changes.
- Stay offline-only. Do not invoke `adb`, `fastboot`, APK installation, package/device queries, screenshots, flash, reboot, erase, uninstall, clear-data or any device-facing script.
- Preserve package `com.smartisax.browser`, versionName `0.7.19`, versionCode `70`, minSdk/targetSdk `30`, manifest, signing identity, generated assets, WebRTC AAR and exactly `arm64-v8a`, `armeabi-v7a`, `x86`, `x86_64` in the APK.
- Preserve exactly 18 public, final-class, non-static, synchronous, String-returning `@JavascriptInterface` methods with the exact names and parameters already frozen by `ShellBridgeCompatibilityTest`; preserve public, non-static, non-JS `void startHeadingProvider()` and `void stopHeadingProvider()`.
- Preserve Portal JSON insertion order and values, Agent JSON and exception behavior, Portal action strings and exact sleeps: enable/autostart-enable 500 ms, disable 200 ms, no sleep for status/autostart-disable. Interrupted sleep restores the current thread interrupt flag.
- Preserve screenshot's deliberately non-atomic `@Volatile` busy check/set, user-unlocked-before-busy gate order, 600/1500 ms delay selection, thread name `SmartisaxScreenshotChord`, exact Volume-Down then Menu down/up order, cancelled flags only on both up events, default flags on all four events, swallowed worker exceptions, unconditional worker `finally` cleanup, and the legacy behavior that `Thread.start()` failure escapes while busy remains stuck true.
- Preserve lock scheduling at 120 ms, thread name `SmartisaxLockScreen`, `goToSleep(uptime, 8, 0)`, success short-circuit, Power down then 80 ms then Power up, and root `input keyevent 26` only when Power-key injection throws. `goToSleep` failure alone must not run root.
- The Android momentary gateway must perform fresh `InputManager` class/method/instance reflection for every injected key event. Do not cache an InputManager or reflection Method; `SmartisaxInputController.java` and its independently cached streaming-input behavior remain byte-identical.
- Freeze these exact untouched hashes throughout the slice: `ShellActivity.java` `9086655f3031c25647d64aee55540c96c8d0f225ad6610c3c2665cfb5585c478`; `SmartisaxInputController.java` `8f7521d02d33527768ab8f497575eab27a9ec7da37b4ff91512ed298d59de62f`; `SmartisaxScreenCapture.java` `890a169837ea5eec20e76e22122f7a1df2b4446376a1fe97df099eac430c1d89`.
- Preserve Heading lifecycle wrappers and `getHeadingStatus()` start-before-status order. Do not migrate or alter ShellActivity, general input, screen capture, projection, Portal service/server, Agent runtime/provider, Accessibility, WebRTC, Theme, Heading, Wireless ADB or non-momentary Quick Controls behavior.
- Task 1 must finish at exactly 13 production Java / 22 production Kotlin files. Task 2 and the full slice must finish at exactly 12 Java / 24 Kotlin files and Java line count 8,062.
- Every production change follows genuine RED -> verify expected failure -> minimal GREEN -> refactor. A passing first run is not RED and must be corrected before implementation.
- Use a fresh implementation subagent for each task and explicitly select `gpt-5.6-sol`. Never run shared-worktree implementers concurrently. Generate a review package from the recorded task base and dispatch a fresh `gpt-5.6-sol` reviewer after each task.
- Every task review and the full-slice review must separately conclude **Specification compliance: APPROVED** and **Code quality: APPROVED**. The same implementer fixes every Critical/Important finding, reruns covering tests, appends evidence to the report, and the task is re-reviewed before proceeding.
- Record progress only after clean review in `.superpowers/sdd/progress.md`; after compaction reconcile that ledger with `git log` before dispatching work.
- Require at least 50 GiB available (`52428800` KiB) before each task and the full-slice gate. Every shell pipeline uses `set -euo pipefail`; a `tee` log without pipeline failure propagation is invalid evidence.

---

## Frozen external behavior

### JavaScript ABI

The exact ABI is:

```text
getWirelessAdbStatus()
enableWirelessAdb()
disableWirelessAdb()
getPortalStatus()
enablePortal()
disablePortal()
enablePortalAutoStart()
disablePortalAutoStart()
getAgentStatus()
saveAgentConfig(String)
startAgent(String)
stopAgent()
getSystemThemeStatus()
getHeadingStatus()
setSystemThemeMode(String)
getQuickToggleStatus()
toggleQuickControl(String)
setQuickBrightness(String)
```

Every method returns Java `String`. Kotlin nullability metadata must not add overloads or change reflection shape.

### Portal and Agent bridge contract

`portalStatusJson(action)` constructs a fresh object and inserts exactly: `ok=true`, `action`, `running`, `ip`, `port`, `url`, `pairingCode`, `successfulPairs`, `startedAtMs`, `lastPairAtMs`, `startReason`, `autoStartEnabled`, `error`. A `JSONException` during insertion is swallowed and the partial object is returned. Portal actions remain:

| Method | Side effect | Delay | Returned action |
| --- | --- | ---: | --- |
| `getPortalStatus` | snapshot only | 0 | empty string |
| `enablePortal` | `requestStart(context,"shell_enable")` | 500 | `start_requested` |
| `disablePortal` | `ACTION_STOP` via `context.startService` | 200 | `stop_requested` |
| `enablePortalAutoStart` | set true, request `shell_autostart_enable` | 500 | `autostart_enabled` |
| `disablePortalAutoStart` | set false | 0 | `autostart_disabled` |

Agent status/start/stop return the runtime's `JSONObject.toString()` directly. `saveAgentConfig(null)` parses `{}`; success inserts `ok=true`, `action=agent_config_saved`, then runtime `status`. Only `JSONException` is caught; the error path attempts `ok=false` then `error=e.toString()`, swallows a secondary `JSONException`, and returns the accumulated object. Runtime exceptions continue to escape.

---

### Task 1: Add unwired momentary contract and typed seams

**Files:**

- Create: `apps/SmartisaxShell/src/com/smartisax/browser/controls/MomentaryControls.kt`
- Create: `apps/SmartisaxShell/test/com/smartisax/browser/controls/MomentaryControlsContractTest.kt`
- Create: `tests/test_r2_smartisax_momentary_bridge_migration.py`
- Modify: `apps/SmartisaxShell/src/com/smartisax/browser/controls/QuickControlsController.kt`

**Interfaces:**

- Produces `MomentaryActionGateway`, `MomentaryKey`, `MomentaryKeyAction`, `MomentaryKeyRequest`, `MomentaryControlsContract` and `MomentaryPlatformGateway` with the exact declarations below.
- Task 1 does not instantiate, call or wire any new type. `ShellBridge.java` remains byte-for-byte identical at this task boundary.

- [ ] **Step 1: Record Task 1 base, clean-tree and disk preflight**

```bash
set -euo pipefail
test -z "$(git status --porcelain)"
slice_base=9e9a15d6d4b80015b36abda5b2923076d4b889bd
git merge-base --is-ancestor "$slice_base" HEAD
test "$(git diff --name-only "$slice_base"..HEAD)" = \
  "docs/superpowers/plans/2026-07-22-smartisax-kotlin-momentary-bridge.md"
git diff --check "$slice_base"..HEAD
available_kib="$(df -Pk ${HOME}/Documents/Smartisax | awk 'NR == 2 { print $4 }')"
test "$available_kib" -ge 52428800
git rev-parse HEAD > .superpowers/sdd/momentary-bridge-task-1-base.txt
${HOME}/.codex/plugins/cache/openai-curated-remote/superpowers/6.1.1/skills/subagent-driven-development/scripts/task-brief \
  docs/superpowers/plans/2026-07-22-smartisax-kotlin-momentary-bridge.md 1 \
  .superpowers/sdd/momentary-bridge-task-1-brief.md
```

- [ ] **Step 2: Write the Python/source RED first**

Create `tests/test_r2_smartisax_momentary_bridge_migration.py` exactly as follows:

```python
import hashlib
import pathlib
import unittest


ROOT = pathlib.Path(__file__).resolve().parents[1]
SOURCE = ROOT / "apps/SmartisaxShell/src/com/smartisax/browser"
CONTROLS = SOURCE / "controls/MomentaryControls.kt"
QUICK = SOURCE / "controls/QuickControlsController.kt"
BRIDGE_JAVA = SOURCE / "ShellBridge.java"
FROZEN = {
    "ShellActivity.java": "9086655f3031c25647d64aee55540c96c8d0f225ad6610c3c2665cfb5585c478",
    "SmartisaxInputController.java": "8f7521d02d33527768ab8f497575eab27a9ec7da37b4ff91512ed298d59de62f",
    "SmartisaxScreenCapture.java": "890a169837ea5eec20e76e22122f7a1df2b4446376a1fe97df099eac430c1d89",
}


class SmartisaxMomentaryBridgeMigrationTest(unittest.TestCase):
    def test_task1_unwired_contract_and_seams_exist(self):
        self.assertTrue(CONTROLS.is_file())
        contract = CONTROLS.read_text("utf-8")
        quick = QUICK.read_text("utf-8")
        bridge = BRIDGE_JAVA.read_text("utf-8")
        for expected in (
            "interface MomentaryActionGateway",
            "internal enum class MomentaryKey",
            "internal enum class MomentaryKeyAction",
            "internal data class MomentaryKeyRequest",
            "internal object MomentaryControlsContract",
            "internal interface MomentaryPlatformGateway",
            'const val SCREENSHOT_THREAD = "SmartisaxScreenshotChord"',
            'const val LOCK_THREAD = "SmartisaxLockScreen"',
            'const val ROOT_POWER_SCRIPT = "input keyevent 26"',
        ):
            self.assertIn(expected, contract)
        self.assertNotIn("interface MomentaryActionGateway", quick)
        self.assertNotIn("MomentaryControlsContract", bridge)
        self.assertNotIn("MomentaryControlsController", bridge)
        self.assertEqual(13, len(list(SOURCE.rglob("*.java"))))
        self.assertEqual(22, len(list(SOURCE.rglob("*.kt"))))

    def test_frozen_neighbor_sources_keep_exact_hashes(self):
        for name, expected in FROZEN.items():
            actual = hashlib.sha256((SOURCE / name).read_bytes()).hexdigest()
            self.assertEqual(expected, actual, name)
```

- [ ] **Step 3: Run and prove genuine RED**

```bash
set -euo pipefail
if python3 -m unittest \
  tests.test_r2_smartisax_momentary_bridge_migration -v \
  > .superpowers/sdd/momentary-bridge-task-1-red.log 2>&1; then
  cat .superpowers/sdd/momentary-bridge-task-1-red.log
  exit 1
fi
grep -q "test_task1_unwired_contract_and_seams_exist" .superpowers/sdd/momentary-bridge-task-1-red.log
grep -Eq "MomentaryControls.kt|False is not true" .superpowers/sdd/momentary-bridge-task-1-red.log
```

Expected: failure because `MomentaryControls.kt` does not exist; the frozen-hash test passes.

- [ ] **Step 4: Write the JVM contract test before production**

Create `apps/SmartisaxShell/test/com/smartisax/browser/controls/MomentaryControlsContractTest.kt`:

```kotlin
package com.smartisax.browser.controls

import org.junit.Assert.assertEquals
import org.junit.Test

class MomentaryControlsContractTest {
    @Test
    fun freezesDelaysThreadsOutputsAndPowerArguments() {
        assertEquals(600L, MomentaryControlsContract.SCREENSHOT_CHORD_DELAY_MS)
        assertEquals(1_500L, MomentaryControlsContract.SCREENSHOT_KEYGUARD_DELAY_MS)
        assertEquals(120L, MomentaryControlsContract.LOCK_SCREEN_DELAY_MS)
        assertEquals(80L, MomentaryControlsContract.POWER_KEY_DELAY_MS)
        assertEquals("SmartisaxScreenshotChord", MomentaryControlsContract.SCREENSHOT_THREAD)
        assertEquals("SmartisaxLockScreen", MomentaryControlsContract.LOCK_THREAD)
        assertEquals("native-inputmanager", MomentaryControlsContract.INPUT_BACKEND)
        assertEquals("native-power", MomentaryControlsContract.POWER_BACKEND)
        assertEquals("user_locked", MomentaryControlsContract.USER_LOCKED)
        assertEquals("screenshot_already_running", MomentaryControlsContract.SCREENSHOT_BUSY)
        assertEquals("input keyevent 26", MomentaryControlsContract.ROOT_POWER_SCRIPT)
        assertEquals(8, MomentaryControlsContract.GO_TO_SLEEP_REASON)
        assertEquals(0, MomentaryControlsContract.GO_TO_SLEEP_FLAGS)
        assertEquals(0, MomentaryControlsContract.INPUT_INJECT_MODE_ASYNC)
    }

    @Test
    fun keyRequestDefaultsAndEnumsArePlatformNeutral() {
        val request = MomentaryKeyRequest(
            MomentaryKeyAction.DOWN,
            MomentaryKey.VOLUME_DOWN,
            flags = 0,
            downTime = 11,
            eventTime = 12,
        )
        assertEquals(true, request.applyDefaultFlags)
        assertEquals(listOf("VOLUME_DOWN", "MENU", "POWER"), MomentaryKey.entries.map { it.name })
        assertEquals(listOf("DOWN", "UP"), MomentaryKeyAction.entries.map { it.name })
    }
}
```

Run it and retain compilation RED:

```bash
set -euo pipefail
export JAVA_HOME=/opt/homebrew/opt/openjdk@21
export ANDROID_SDK_ROOT="$PWD/third_party/android-sdk"
if ./gradlew --no-daemon :apps:SmartisaxShell:testDebugUnitTest \
  --tests com.smartisax.browser.controls.MomentaryControlsContractTest \
  > .superpowers/sdd/momentary-bridge-task-1-jvm-red.log 2>&1; then
  cat .superpowers/sdd/momentary-bridge-task-1-jvm-red.log
  exit 1
fi
grep -q "MomentaryControlsContract" .superpowers/sdd/momentary-bridge-task-1-jvm-red.log
```

- [ ] **Step 5: Add the minimal unwired production contract**

Create `apps/SmartisaxShell/src/com/smartisax/browser/controls/MomentaryControls.kt` exactly:

```kotlin
package com.smartisax.browser.controls

interface MomentaryActionGateway {
    fun scheduleScreenshot(): ControlAction
    fun scheduleLockScreen(): ControlAction
}

internal enum class MomentaryKey { VOLUME_DOWN, MENU, POWER }

internal enum class MomentaryKeyAction { DOWN, UP }

internal data class MomentaryKeyRequest(
    val action: MomentaryKeyAction,
    val key: MomentaryKey,
    val flags: Int,
    val downTime: Long,
    val eventTime: Long,
    val applyDefaultFlags: Boolean = true,
)

internal object MomentaryControlsContract {
    const val INPUT_INJECT_MODE_ASYNC = 0
    const val SCREENSHOT_CHORD_DELAY_MS = 600L
    const val SCREENSHOT_KEYGUARD_DELAY_MS = 1_500L
    const val LOCK_SCREEN_DELAY_MS = 120L
    const val POWER_KEY_DELAY_MS = 80L
    const val GO_TO_SLEEP_REASON = 8
    const val GO_TO_SLEEP_FLAGS = 0
    const val SCREENSHOT_THREAD = "SmartisaxScreenshotChord"
    const val LOCK_THREAD = "SmartisaxLockScreen"
    const val INPUT_BACKEND = "native-inputmanager"
    const val POWER_BACKEND = "native-power"
    const val USER_LOCKED = "user_locked"
    const val SCREENSHOT_BUSY = "screenshot_already_running"
    const val ROOT_POWER_SCRIPT = "input keyevent 26"
}

internal interface MomentaryPlatformGateway {
    fun isUserUnlocked(): Boolean
    fun isKeyguardLocked(): Boolean
    fun uptimeMillis(): Long
    fun sleep(millis: Long)
    fun startThread(name: String, block: () -> Unit)
    @Throws(Exception::class)
    fun injectKeyEvent(request: MomentaryKeyRequest)
    fun goToSleepForLockScreen(): ControlAction
}
```

Delete only this declaration from `QuickControlsController.kt`; do not reorder imports or change controller behavior:

```kotlin
interface MomentaryActionGateway {
    fun scheduleScreenshot(): ControlAction
    fun scheduleLockScreen(): ControlAction
}
```

- [ ] **Step 6: GREEN, commit and independent dual review**

```bash
set -euo pipefail
export JAVA_HOME=/opt/homebrew/opt/openjdk@21
export ANDROID_SDK_ROOT="$PWD/third_party/android-sdk"
./gradlew --no-daemon :apps:SmartisaxShell:testDebugUnitTest \
  --tests com.smartisax.browser.controls.MomentaryControlsContractTest \
  --tests com.smartisax.browser.controls.QuickControlsControllerTest \
  --tests com.smartisax.browser.ShellBridgeMomentaryCompatibilityTest \
  2>&1 | tee .superpowers/sdd/momentary-bridge-task-1-jvm-green.log
python3 -m unittest tests.test_r2_smartisax_momentary_bridge_migration -v \
  2>&1 | tee .superpowers/sdd/momentary-bridge-task-1-python-green.log
git diff --check
test "$(find apps/SmartisaxShell/src/com/smartisax/browser -name '*.java' | wc -l | tr -d ' ')" = 13
test "$(find apps/SmartisaxShell/src/com/smartisax/browser -name '*.kt' | wc -l | tr -d ' ')" = 22
git add \
  apps/SmartisaxShell/src/com/smartisax/browser/controls/MomentaryControls.kt \
  apps/SmartisaxShell/src/com/smartisax/browser/controls/QuickControlsController.kt \
  apps/SmartisaxShell/test/com/smartisax/browser/controls/MomentaryControlsContractTest.kt \
  tests/test_r2_smartisax_momentary_bridge_migration.py
git commit -m "test(shell): characterize momentary bridge contract"
```

Write `.superpowers/sdd/momentary-bridge-task-1-report.md` with both RED failures, both GREEN commands/results, source counts, frozen hashes, commit, self-review, disk evidence and explicit no-device-command audit. Generate the package using the recorded base, never `HEAD~1`:

```bash
set -euo pipefail
${HOME}/.codex/plugins/cache/openai-curated-remote/superpowers/6.1.1/skills/subagent-driven-development/scripts/review-package \
  "$(cat .superpowers/sdd/momentary-bridge-task-1-base.txt)" HEAD
```

Pass the printed package, brief and report paths to a fresh reviewer. Do not begin Task 2 until both verdicts are APPROVED and every Critical/Important issue has been fixed by the Task 1 implementer, tested and re-reviewed.

After final approval, record the reviewed repair-aware HEAD in both the artifact and ledger using this exact format; do not record the initial Task 1 commit if review fixes followed it:

```bash
set -euo pipefail
test -z "$(git status --porcelain)"
task1_approved_head="$(git rev-parse HEAD)"
printf '%s\n' "$task1_approved_head" \
  > .superpowers/sdd/momentary-bridge-task-1-approved-head.txt
printf 'Momentary Bridge Task 1: complete at `%s` (Specification compliance: APPROVED; Code quality: APPROVED; Critical/Important: none).\n' \
  "$task1_approved_head" >> .superpowers/sdd/progress.md
```

---

### Task 2: Implement momentary controller/gateway and replace ShellBridge with Kotlin

**Files:**

- Modify: `apps/SmartisaxShell/src/com/smartisax/browser/controls/MomentaryControls.kt`
- Create: `apps/SmartisaxShell/src/com/smartisax/browser/platform/MomentaryControlsGateway.kt`
- Create: `apps/SmartisaxShell/test/com/smartisax/browser/controls/MomentaryControlsControllerTest.kt`
- Create: `apps/SmartisaxShell/test/com/smartisax/browser/platform/MomentaryControlsGatewayTest.kt`
- Create: `apps/SmartisaxShell/src/com/smartisax/browser/ShellBridge.kt`
- Delete: `apps/SmartisaxShell/src/com/smartisax/browser/ShellBridge.java`
- Modify: `apps/SmartisaxShell/src/com/smartisax/browser/SmartisaxAgentConfig.kt`
- Create: `apps/SmartisaxShell/test/com/smartisax/browser/ShellBridgeLegacyBehaviorTest.kt`
- Replace: `apps/SmartisaxShell/test/com/smartisax/browser/ShellBridgeMomentaryCompatibilityTest.kt`
- Modify: `tests/test_r2_smartisax_momentary_bridge_migration.py`
- Modify: `tests/test_r2_smartisax_wireless_adb_migration.py`
- Modify: `tests/test_r2_smartisax_quick_controls_migration.py`
- Modify: `tests/test_r2_smartisax_theme_heading_migration.py`
- Modify: `tests/test_r2_smartisax_kotlin_migration_baseline.py`
- Modify: `tests/test_r2_smartisax_platform_controls_migration.py`
- Modify: `tools/r2-agent0-offline-tests.py`

**Interfaces:**

```kotlin
internal class MomentaryControlsController(
    private val platform: MomentaryPlatformGateway,
    private val root: (String) -> ControlAction,
) : MomentaryActionGateway {
    override fun scheduleScreenshot(): ControlAction
    override fun scheduleLockScreen(): ControlAction
    companion object {
        @JvmStatic fun create(context: Context, root: RootCommandRunner): MomentaryControlsController
    }
}

internal interface MomentaryAndroidAccess {
    fun userUnlocked(): Boolean?
    fun keyguardLocked(): Boolean?
    fun powerManager(): PowerManager?
    fun uptimeMillis(): Long
    @Throws(InterruptedException::class) fun sleep(millis: Long)
    fun goToSleep(manager: PowerManager, uptime: Long, reason: Int, flags: Int)
    @Throws(Exception::class) fun injectInputEvent(event: InputEvent, mode: Int)
}

internal class ContextMomentaryAndroidAccess(context: Context) : MomentaryAndroidAccess
internal class AndroidMomentaryControlsGateway(
    private val access: MomentaryAndroidAccess,
) : MomentaryPlatformGateway {
    internal constructor(context: Context) : this(ContextMomentaryAndroidAccess(context.applicationContext))
}

internal object SmartisaxAgentConfigFacade {
    fun save(context: Context, json: JSONObject)
}

internal data class LegacyPortalSnapshot(
    val running: Boolean, val ip: String, val port: Int, val url: String,
    val pairingCode: String, val successfulPairs: Int, val startedAtMs: Long,
    val lastPairAtMs: Long, val startReason: String, val error: String,
)
internal interface LegacyJsonObject {
    @Throws(JSONException::class) fun put(key: String, value: Any?): LegacyJsonObject
    fun stringify(): String
}
internal interface LegacyBridgeGateway {
    fun newJsonObject(): LegacyJsonObject
    @Throws(JSONException::class) fun parseJson(raw: String): JSONObject
    fun portalSnapshot(): LegacyPortalSnapshot
    fun isPortalAutoStartEnabled(): Boolean
    fun requestPortalStart(reason: String)
    fun requestPortalStop()
    fun setPortalAutoStartEnabled(enabled: Boolean)
    fun sleep(millis: Long)
    fun agentStatusJson(): JSONObject
    fun saveAgentConfig(json: JSONObject)
    fun startAgent(goal: String?): JSONObject
    fun stopAgent(): JSONObject
}
```

- [ ] **Step 1: Record Task 2 base, clean-tree and disk preflight**

```bash
set -euo pipefail
test -z "$(git status --porcelain)"
available_kib="$(df -Pk ${HOME}/Documents/Smartisax | awk 'NR == 2 { print $4 }')"
test "$available_kib" -ge 52428800
test -s .superpowers/sdd/momentary-bridge-task-1-approved-head.txt
task1_approved_head="$(cat .superpowers/sdd/momentary-bridge-task-1-approved-head.txt)"
test "$(git rev-parse "$task1_approved_head^{commit}")" = "$task1_approved_head"
test "$(git rev-parse HEAD)" = "$task1_approved_head"
grep -Fqx \
  "Momentary Bridge Task 1: complete at \`$task1_approved_head\` (Specification compliance: APPROVED; Code quality: APPROVED; Critical/Important: none)." \
  .superpowers/sdd/progress.md
test -f apps/SmartisaxShell/src/com/smartisax/browser/controls/MomentaryControls.kt
test -f apps/SmartisaxShell/test/com/smartisax/browser/controls/MomentaryControlsContractTest.kt
test -f tests/test_r2_smartisax_momentary_bridge_migration.py
test -f apps/SmartisaxShell/src/com/smartisax/browser/ShellBridge.java
test ! -e apps/SmartisaxShell/src/com/smartisax/browser/ShellBridge.kt
test "$(find apps/SmartisaxShell/src/com/smartisax/browser -name '*.java' | wc -l | tr -d ' ')" = 13
test "$(find apps/SmartisaxShell/src/com/smartisax/browser -name '*.kt' | wc -l | tr -d ' ')" = 22
git rev-parse HEAD > .superpowers/sdd/momentary-bridge-task-2-base.txt
${HOME}/.codex/plugins/cache/openai-curated-remote/superpowers/6.1.1/skills/subagent-driven-development/scripts/task-brief \
  docs/superpowers/plans/2026-07-22-smartisax-kotlin-momentary-bridge.md 2 \
  .superpowers/sdd/momentary-bridge-task-2-brief.md
```

- [ ] **Step 2: Extend source/migration tests and prove Python RED**

Append these methods to `SmartisaxMomentaryBridgeMigrationTest` and add `import re`:

```python
    def test_task2_kotlin_owns_momentary_bridge_and_preserves_boundaries(self):
        kotlin = SOURCE / "ShellBridge.kt"
        java = SOURCE / "ShellBridge.java"
        gateway = SOURCE / "platform/MomentaryControlsGateway.kt"
        config = SOURCE / "SmartisaxAgentConfig.kt"
        self.assertTrue(kotlin.is_file())
        self.assertFalse(java.exists())
        self.assertTrue(gateway.is_file())
        bridge = kotlin.read_text("utf-8")
        platform = gateway.read_text("utf-8")
        momentary = CONTROLS.read_text("utf-8")
        for expected in (
            "class MomentaryControlsController(",
            "@Volatile private var screenshoting = false",
            "if (!platform.isUserUnlocked())",
            "if (screenshoting)",
            "screenshoting = true",
            "finally { screenshoting = false }",
            "platform.goToSleepForLockScreen()",
            "root(MomentaryControlsContract.ROOT_POWER_SCRIPT)",
        ):
            self.assertIn(expected, momentary)
        for expected in (
            'Class.forName("android.hardware.input.InputManager")',
            'getDeclaredMethod("getInstance")',
            "Thread(block, name).start()",
            "Thread.currentThread().interrupt()",
        ):
            self.assertIn(expected, platform)
        inject_pattern = (
            r'getDeclaredMethod\(\s*"injectInputEvent"\s*,\s*'
            r'InputEvent::class\.java\s*,\s*Int::class\.javaPrimitiveType\s*,?\s*\)'
        )
        self.assertEqual(1, len(re.findall(inject_pattern, platform)))
        for forbidden in ("inputManagerInstance", "injectInputEventMethod", "lazy"):
            self.assertNotIn(forbidden, platform)
        for expected in (
            "class ShellBridge internal constructor(context: Context, private val legacy: LegacyBridgeGateway)",
            "MomentaryControlsController.create(context, rootCommandRunner)",
            "QuickControlsController.create(context, momentaryControlsController)",
            "legacy.saveAgentConfig(json)",
            "headingController.start()",
            "ShellJsonAdapter.heading(headingController.status())",
        ):
            self.assertIn(expected, bridge)
        self.assertEqual(1, bridge.count("private val context = context.applicationContext"))
        self.assertIn("internal object SmartisaxAgentConfigFacade", config)
        self.assertEqual(12, len(list(SOURCE.rglob("*.java"))))
        self.assertEqual(24, len(list(SOURCE.rglob("*.kt"))))
        self.assertEqual(8062, sum(len(p.read_text("utf-8").splitlines()) for p in SOURCE.rglob("*.java")))

    def test_portal_agent_and_heading_source_order_is_frozen(self):
        bridge = (SOURCE / "ShellBridge.kt").read_text("utf-8")
        for ordered in (
            ('legacy.requestPortalStart("shell_enable")', "legacy.sleep(500)", 'portalStatusJson("start_requested")'),
            ("legacy.requestPortalStop()", "legacy.sleep(200)", 'portalStatusJson("stop_requested")'),
            ("legacy.setPortalAutoStartEnabled(true)", 'legacy.requestPortalStart("shell_autostart_enable")', "legacy.sleep(500)", 'portalStatusJson("autostart_enabled")'),
            ("headingController.start()", "ShellJsonAdapter.heading(headingController.status())"),
        ):
            positions = []
            cursor = 0
            for value in ordered:
                cursor = bridge.index(value, cursor)
                positions.append(cursor)
                cursor += len(value)
            self.assertEqual(sorted(positions), positions, ordered)
        portal_keys = [
            'put("ok", true)', 'put("action", action)', 'put("running", snapshot.running)',
            'put("ip", snapshot.ip)', 'put("port", snapshot.port)', 'put("url", snapshot.url)',
            'put("pairingCode", snapshot.pairingCode)', 'put("successfulPairs", snapshot.successfulPairs)',
            'put("startedAtMs", snapshot.startedAtMs)', 'put("lastPairAtMs", snapshot.lastPairAtMs)',
            'put("startReason", snapshot.startReason)',
            'put("autoStartEnabled", legacy.isPortalAutoStartEnabled())',
            'put("error", snapshot.error)',
        ]
        positions = [bridge.index(value) for value in portal_keys]
        self.assertEqual(sorted(positions), positions)
        self.assertIn('legacy.parseJson(rawConfig ?: "{}")', bridge)
        self.assertIn('put("action", "agent_config_saved")', bridge)
        self.assertRegex(bridge, r"catch \(_:\s*JSONException\)")
```

Before implementation, update every old Python source guard with this exact source-selection rule:

```python
def shell_bridge_source(source):
    candidates = [source / "ShellBridge.java", source / "ShellBridge.kt"]
    existing = [path for path in candidates if path.is_file()]
    if len(existing) != 1:
        raise AssertionError(f"expected exactly one ShellBridge source, got {existing}")
    return existing[0]
```

In `tests/test_r2_smartisax_wireless_adb_migration.py`, remove the now-unused `import re`, place the helper before `SHELL_BRIDGE = shell_bridge_source(SOURCE)`, and replace `test_shell_bridge_only_delegates_wireless_adb` completely:

```python
    def test_shell_bridge_only_delegates_wireless_adb(self):
        bridge = SHELL_BRIDGE.read_text("utf-8")
        self.assertEqual(SHELL_BRIDGE.suffix, ".kt")
        self.assertEqual(bridge.count("private val wirelessAdbController"), 1)
        self.assertEqual(bridge.count("WirelessAdbController.create(context)"), 1)
        self.assertEqual(bridge.count("ShellJsonAdapter.wirelessAdb("), 3)
        for signature in ("fun getWirelessAdbStatus()", "fun enableWirelessAdb()", "fun disableWirelessAdb()"):
            self.assertEqual(bridge.count(signature), 1)
        for removed in ("ADB_DESCRIPTOR", "CURRENT_WIFI_BSSID_SENTINEL", "ADB_ALLOW_WIRELESS_DEBUGGING",
                        "ADB_DENY_WIRELESS_DEBUGGING", "ADB_GET_WIRELESS_PORT", "STATUS_SCRIPT",
                        "PORT_PATTERN", "privilegedStatus(", "rootStatus(", "tryEnablePrivileged(",
                        "tryDisablePrivileged(", "allowWirelessDebugging(", "denyWirelessDebugging(",
                        "adbBinder(", "currentBssid(", "bssidFromWifiManager(", "wlanIpv4(", "parsePort("):
            self.assertNotIn(removed, bridge)
        momentary = (SOURCE / "controls/MomentaryControls.kt").read_text("utf-8")
        self.assertIn("root(MomentaryControlsContract.ROOT_POWER_SCRIPT)", momentary)
        self.assertNotIn('rootCommandRunner.execute("input keyevent 26")', bridge)
        self.assertEqual(12, len(list(SOURCE.rglob("*.java"))))
        self.assertEqual(24, len(list(SOURCE.rglob("*.kt"))))
```

In `tests/test_r2_smartisax_quick_controls_migration.py`, retain `import re`, add `MOMENTARY_CONTROLS` and `MOMENTARY_GATEWAY` paths, and select exactly one bridge source. Delete all six old methods (`test_kotlin_owns_non_momentary_quick_controls_and_java_delegates`, `test_java_keeps_momentary_delegates_theme_heading_and_not_root_process`, `test_source_counts_match_task_two_boundary`, `test_java_keeps_exact_momentary_input_and_sleep_contract`, `test_java_keeps_screenshot_busy_cleanup_and_private_momentary_methods`, and `test_kotlin_contract_does_not_take_momentary_implementation_literals`) and replace them with these four complete methods:

```python
    def test_kotlin_bridge_delegates_quick_controls_and_momentary(self):
        bridge = SHELL_BRIDGE.read_text("utf-8")
        momentary = MOMENTARY_CONTROLS.read_text("utf-8")
        self.assertEqual(SHELL_BRIDGE.suffix, ".kt")
        for token in ("private val quickControlsController", "private val rootCommandRunner",
                      "MomentaryControlsController.create(context, rootCommandRunner)",
                      "QuickControlsController.create(context, momentaryControlsController)",
                      "ShellJsonAdapter.quickControls(quickControlsController.status())",
                      "ShellJsonAdapter.quickControls(quickControlsController.toggle(key))",
                      "ShellJsonAdapter.quickControls(quickControlsController.setBrightness(value))"):
            self.assertIn(token, bridge)
        for removed in ("scheduleScreenshotChord(", "lockScreen(", "goToSleepForLockScreen(",
                        "injectKeyEvent(", "SCREENSHOT_CHORD_DELAY_MS", "SCREENSHOT_KEYGUARD_DELAY_MS",
                        "LOCK_SCREEN_DELAY_MS", 'input keyevent 26'):
            self.assertNotIn(removed, bridge)
        for moved in ("override fun scheduleScreenshot()", "override fun scheduleLockScreen()",
                      "@Volatile private var screenshoting = false",
                      "root(MomentaryControlsContract.ROOT_POWER_SCRIPT)"):
            self.assertIn(moved, momentary)

    def test_kotlin_momentary_contract_keeps_input_sleep_and_failure_tokens(self):
        momentary = MOMENTARY_CONTROLS.read_text("utf-8")
        gateway = MOMENTARY_GATEWAY.read_text("utf-8")
        for token in ("SCREENSHOT_CHORD_DELAY_MS = 600L", "SCREENSHOT_KEYGUARD_DELAY_MS = 1_500L",
                      "LOCK_SCREEN_DELAY_MS = 120L", "POWER_KEY_DELAY_MS = 80L",
                      'SCREENSHOT_THREAD = "SmartisaxScreenshotChord"', 'LOCK_THREAD = "SmartisaxLockScreen"',
                      'ROOT_POWER_SCRIPT = "input keyevent 26"', "GO_TO_SLEEP_REASON = 8",
                      "if (!platform.isUserUnlocked())", "if (screenshoting)", "screenshoting = true",
                      "finally { screenshoting = false }", "MomentaryKey.VOLUME_DOWN", "MomentaryKey.MENU",
                      "MomentaryKey.POWER", "root(MomentaryControlsContract.ROOT_POWER_SCRIPT)"):
            self.assertIn(token, momentary)
        for token in ('Class.forName("android.hardware.input.InputManager")',
                      'getDeclaredMethod("getInstance")', "KeyEvent.FLAG_FROM_SYSTEM",
                      "KeyEvent.FLAG_VIRTUAL_HARD_KEY", "Thread.currentThread().interrupt()"):
            self.assertIn(token, gateway)
        inject_pattern = (
            r'getDeclaredMethod\(\s*"injectInputEvent"\s*,\s*'
            r'InputEvent::class\.java\s*,\s*Int::class\.javaPrimitiveType\s*,?\s*\)'
        )
        self.assertEqual(1, len(re.findall(inject_pattern, gateway)))
        self.assertNotIn("inputManagerInstance", gateway)
        self.assertNotIn("injectInputEventMethod", gateway)

    def test_source_counts_match_momentary_bridge_boundary(self):
        self.assertEqual(12, len(list(SOURCE.rglob("*.java"))))
        self.assertEqual(24, len(list(SOURCE.rglob("*.kt"))))

    def test_quick_contract_only_classifies_momentary_keys(self):
        quick = QUICK_CONTROLS_CONTRACT.read_text("utf-8")
        self.assertIn('setOf("screenshot", "lockScreen")', quick)
        for owned_elsewhere in ("input keyevent 26", "SCREENSHOT_CHORD_DELAY_MS", "LOCK_SCREEN_DELAY_MS",
                                "screenshot_chord_scheduled", "lock_screen_scheduled", "goToSleep"):
            self.assertNotIn(owned_elsewhere, quick)
```

In `tests/test_r2_smartisax_theme_heading_migration.py`, select exactly one bridge source and replace `test_kotlin_owns_theme_heading_and_java_is_thin` completely. Keep the balanced-brace helpers only for `HeadingController.kt`; delete the Java bridge signature extraction and semicolon regex:

```python
    def test_kotlin_owns_theme_heading_and_bridge_is_thin(self):
        bridge = SHELL_BRIDGE.read_text("utf-8")
        activity = SHELL_ACTIVITY.read_text("utf-8")
        self.assertEqual(SHELL_BRIDGE.suffix, ".kt")
        for path in (THEME_CONTROLLER, HEADING_CONTROLLER, SYSTEM_THEME_GATEWAY, HEADING_SENSOR_GATEWAY):
            self.assertTrue(path.is_file(), path)
        for token in ("private val themeController", "private val headingController",
                      "ThemeController.create(context)", "HeadingController.create(context)",
                      "ShellJsonAdapter.theme(themeController.status())",
                      "ShellJsonAdapter.theme(themeController.setMode(mode))",
                      "ShellJsonAdapter.heading(headingController.status())",
                      "fun startHeadingProvider() = headingController.start()",
                      "fun stopHeadingProvider() = headingController.stop()"):
            self.assertIn(token, bridge)
        self.assertLess(bridge.index("fun getHeadingStatus()"), bridge.index("headingController.start()"))
        self.assertLess(bridge.index("headingController.start()"),
                        bridge.index("ShellJsonAdapter.heading(headingController.status())"))
        for removed in ("implements SensorEventListener", "SensorManager", "SensorEvent", "headingLock",
                        "headingStatusJson(", "headingFromRotationVector(", "systemThemeJson(",
                        "currentThemeMode(", "normalizeHeading(", "shortestHeadingDelta("):
            self.assertNotIn(removed, bridge)
        self.assertEqual(12, len(list(SOURCE.rglob("*.java"))))
        self.assertEqual(24, len(list(SOURCE.rglob("*.kt"))))
        controller = HEADING_CONTROLLER.read_text("utf-8")
        for signature in ("fun start()", "fun stop()", "fun status(): HeadingState",
                          "override fun onSensorChanged(", "override fun onAccuracyChanged("):
            assert_entire_method_uses_lock(self, controller, signature)
        base_activity = subprocess.run(
            ["git", "show", "c5046bc:apps/SmartisaxShell/src/com/smartisax/browser/ShellActivity.java"],
            cwd=ROOT, check=True, text=True, stdout=subprocess.PIPE,
        ).stdout
        self.assertEqual(base_activity, activity)
```

In `tests/test_r2_smartisax_kotlin_migration_baseline.py`, add the same `shell_bridge_source` helper above the test class, replace the source-count portion of `test_current_source_contract`, and replace both later Java-count assertions in the Agent Action/Provider and Agent Config methods:

```python
        self.assertEqual(baseline["java"]["file_count"], 12)
        self.assertEqual(baseline["java"]["line_count"], 8062)
        self.assertEqual(baseline["kotlin"]["file_count"], 24)
        bridge = shell_bridge_source(ROOT / "apps/SmartisaxShell/src/com/smartisax/browser")
        self.assertEqual(bridge.name, "ShellBridge.kt")
        self.assertFalse(bridge.with_suffix(".java").exists())
```

```python
        self.assertEqual(len(list(source.glob("*.java"))), 12)
```

Add this live-repository case to `tests/test_r2_smartisax_platform_controls_migration.py`; keep its temporary-directory exactly-one tests unchanged:

```python
    def test_repository_has_exactly_one_kotlin_shell_bridge(self):
        module = load_module()
        source = ROOT / "apps/SmartisaxShell/src/com/smartisax/browser"
        selected = module.exactly_one_source(source, "ShellBridge")
        self.assertEqual(selected.name, "ShellBridge.kt")
        self.assertEqual(12, len(list(source.rglob("*.java"))))
        self.assertEqual(24, len(list(source.rglob("*.kt"))))
```

In `tools/r2-agent0-offline-tests.py`, replace the direct `ShellBridge.java` read in `main()` with these three reads. Replace the existing Wireless/Quick/Theme bridge `require` blocks and the root-runner bridge `require` block with every fail-closed assertion shown here; retain the surrounding controller/platform checks and migrated-owner loop unchanged:

```python
    shell_bridge_path = exactly_one_source(SRC, "ShellBridge")
    shell_bridge = shell_bridge_path.read_text(encoding="utf-8")
    momentary_controls = (SRC / "controls" / "MomentaryControls.kt").read_text(encoding="utf-8")
    momentary_gateway = (SRC / "platform" / "MomentaryControlsGateway.kt").read_text(encoding="utf-8")
    require(shell_bridge_path.suffix == ".kt", "ShellBridge Kotlin source selected")
    require(
        shell_bridge.count("ShellJsonAdapter.wirelessAdb(") == 3
        and "WirelessAdbController.create(context)" in shell_bridge,
        "ShellBridge Wireless ADB Kotlin controller delegation",
    )
    require(
        shell_bridge.count("ShellJsonAdapter.quickControls(") == 3
        and "QuickControlsController.create(context, momentaryControlsController)" in shell_bridge,
        "ShellBridge Quick Controls Kotlin controller delegation",
    )
    require(
        shell_bridge.count("ShellJsonAdapter.theme(") == 2
        and shell_bridge.count("ShellJsonAdapter.heading(") == 1
        and shell_bridge.index("headingController.start()")
            < shell_bridge.index("ShellJsonAdapter.heading(headingController.status())"),
        "Theme and Heading controller delegation/order",
    )
    require(
        "@Volatile private var screenshoting = false" in momentary_controls
        and "MomentaryControlsContract.SCREENSHOT_THREAD" in momentary_controls
        and "MomentaryControlsContract.LOCK_THREAD" in momentary_controls
        and "root(MomentaryControlsContract.ROOT_POWER_SCRIPT)" in momentary_controls,
        "Momentary controller ownership and root fallback",
    )
    inject_pattern = (
        r'getDeclaredMethod\(\s*"injectInputEvent"\s*,\s*'
        r'InputEvent::class\.java\s*,\s*Int::class\.javaPrimitiveType\s*,?\s*\)'
    )
    require(
        'Class.forName("android.hardware.input.InputManager")' in momentary_gateway
        and 'getDeclaredMethod("getInstance")' in momentary_gateway
        and len(re.findall(inject_pattern, momentary_gateway)) == 1
        and "inputManagerInstance" not in momentary_gateway
        and "injectInputEventMethod" not in momentary_gateway,
        "Momentary gateway performs uncached per-event InputManager reflection",
    )
    require(
        "internal object SmartisaxAgentConfigFacade" in config
        and "SmartisaxAgentConfigFacade.save(context, json)" in shell_bridge,
        "ShellBridge Agent Config same-file facade",
    )
```

Add this reusable helper beside the verifier's other source helpers:

```python
def exactly_one_source(directory: Path, stem: str) -> Path:
    candidates = [directory / f"{stem}.java", directory / f"{stem}.kt"]
    existing = [path for path in candidates if path.is_file()]
    require(len(existing) == 1, f"exactly one {stem} source")
    return existing[0]
```

Run the focused Python set under a fail-closed wrapper. Expected RED must mention missing `ShellBridge.kt`, still-present `ShellBridge.java`, missing controller/gateway, and/or count mismatch; syntax errors and unrelated failures are not accepted RED.

```bash
set -euo pipefail
if python3 -m unittest \
  tests.test_r2_smartisax_momentary_bridge_migration \
  tests.test_r2_smartisax_wireless_adb_migration \
  tests.test_r2_smartisax_quick_controls_migration \
  tests.test_r2_smartisax_theme_heading_migration \
  tests.test_r2_smartisax_kotlin_migration_baseline \
  tests.test_r2_smartisax_platform_controls_migration -v \
  > .superpowers/sdd/momentary-bridge-task-2-python-red.log 2>&1; then
  cat .superpowers/sdd/momentary-bridge-task-2-python-red.log
  exit 1
fi
grep -Eq "ShellBridge.kt|MomentaryControlsController|MomentaryControlsGateway|12 != 13|24 != 22" \
  .superpowers/sdd/momentary-bridge-task-2-python-red.log

if python3 tools/r2-agent0-offline-tests.py \
  > .superpowers/sdd/momentary-bridge-task-2-agent-offline-red.log 2>&1; then
  cat .superpowers/sdd/momentary-bridge-task-2-agent-offline-red.log
  exit 1
fi
grep -Eq "ShellBridge Kotlin source selected|Momentary controller ownership|same-file facade" \
  .superpowers/sdd/momentary-bridge-task-2-agent-offline-red.log
```

- [ ] **Step 3: Write controller/gateway JVM tests and prove compilation RED**

Create `MomentaryControlsControllerTest.kt` with a fake platform that captures the named block instead of starting it. The complete test matrix is:

```kotlin
package com.smartisax.browser.controls

import org.junit.Assert.*
import org.junit.Test

class MomentaryControlsControllerTest {
    @Test fun screenshotGateOrderAndScheduledOutput() {
        val p = FakePlatform(userUnlocked = false)
        val c = MomentaryControlsController(p) { error("root") }
        assertEquals(ControlAction("native-inputmanager", 2, "user_locked"), c.scheduleScreenshot())
        assertTrue(p.threads.isEmpty())
        p.userUnlocked = true
        assertEquals(ControlAction("native-inputmanager", 0, "screenshot_chord_scheduled delay_ms=600"), c.scheduleScreenshot())
        assertEquals(listOf("SmartisaxScreenshotChord"), p.threads.map { it.first })
        assertEquals(ControlAction("native-inputmanager", 1, "screenshot_already_running"), c.scheduleScreenshot())
    }

    @Test fun screenshotUsesKeyguardDelayExactOrderFlagsAndFinallyCleanup() {
        val p = FakePlatform(userUnlocked = true, keyguardLocked = true, times = mutableListOf(10, 20))
        val c = MomentaryControlsController(p) { error("root") }
        assertEquals(0, c.scheduleScreenshot().exitCode)
        p.threads.single().second.invoke()
        assertEquals(listOf(1500L), p.sleeps)
        assertEquals(listOf(
            MomentaryKeyRequest(MomentaryKeyAction.DOWN, MomentaryKey.VOLUME_DOWN, 0, 10, 10),
            MomentaryKeyRequest(MomentaryKeyAction.DOWN, MomentaryKey.MENU, 0, 10, 10),
            MomentaryKeyRequest(MomentaryKeyAction.UP, MomentaryKey.VOLUME_DOWN, 32, 10, 20),
            MomentaryKeyRequest(MomentaryKeyAction.UP, MomentaryKey.MENU, 32, 10, 20),
        ), p.keys)
        assertEquals(0, c.scheduleScreenshot().exitCode)
    }

    @Test fun screenshotSwallowsWorkerExceptionAndStartFailureLeavesBusyStuck() {
        val p = FakePlatform(userUnlocked = true).apply { injectFailureAt = 1 }
        val c = MomentaryControlsController(p) { error("root") }
        c.scheduleScreenshot(); p.threads.single().second.invoke()
        assertEquals(0, c.scheduleScreenshot().exitCode)
        val startFail = FakePlatform(userUnlocked = true).apply { startFailure = IllegalStateException("start") }
        val stuck = MomentaryControlsController(startFail) { error("root") }
        try { stuck.scheduleScreenshot(); fail() } catch (_: IllegalStateException) {}
        startFail.startFailure = null
        assertEquals(1, stuck.scheduleScreenshot().exitCode)
    }

    @Test fun lockUsesSleepGoToSleepThenPowerAndRootsOnlyOnInjectionException() {
        val roots = mutableListOf<String>()
        val p = FakePlatform(userUnlocked = true, times = mutableListOf(30, 40))
        p.sleepResult = ControlAction("native-power", 125, "native failed")
        val c = MomentaryControlsController(p) { script -> roots += script; ControlAction("root", 0, "ok") }
        assertEquals(ControlAction("native-power", 0, "lock_screen_scheduled delay_ms=120"), c.scheduleLockScreen())
        assertEquals("SmartisaxLockScreen", p.threads.single().first)
        p.threads.single().second.invoke()
        assertEquals(listOf(120L, 80L), p.sleeps)
        assertEquals(listOf(
            MomentaryKeyRequest(MomentaryKeyAction.DOWN, MomentaryKey.POWER, 0, 30, 30),
            MomentaryKeyRequest(MomentaryKeyAction.UP, MomentaryKey.POWER, 0, 30, 40),
        ), p.keys)
        assertTrue(roots.isEmpty())

        val failing = FakePlatform(userUnlocked = true, times = mutableListOf(50)).apply {
            sleepResult = ControlAction("native-power", 125, "native failed")
            injectFailureAt = 1
        }
        val c2 = MomentaryControlsController(failing) { script -> roots += script; ControlAction("root", 0, "ok") }
        c2.scheduleLockScreen(); failing.threads.single().second.invoke()
        assertEquals(listOf("input keyevent 26"), roots)
    }

    @Test fun successfulGoToSleepShortCircuitsPowerAndRoot() {
        val p = FakePlatform(userUnlocked = true)
        p.sleepResult = ControlAction("native-power", 0, "lock_screen=go_to_sleep")
        val c = MomentaryControlsController(p) { error("root") }
        c.scheduleLockScreen(); p.threads.single().second.invoke()
        assertEquals(listOf(120L), p.sleeps)
        assertTrue(p.keys.isEmpty())
    }

    private class FakePlatform(
        var userUnlocked: Boolean,
        var keyguardLocked: Boolean = false,
        val times: MutableList<Long> = mutableListOf(1, 2),
    ) : MomentaryPlatformGateway {
        val threads = mutableListOf<Pair<String, () -> Unit>>()
        val sleeps = mutableListOf<Long>()
        val keys = mutableListOf<MomentaryKeyRequest>()
        var injectFailureAt = -1
        var startFailure: RuntimeException? = null
        var sleepResult = ControlAction("native-power", 0, "lock_screen=go_to_sleep")
        override fun isUserUnlocked() = userUnlocked
        override fun isKeyguardLocked() = keyguardLocked
        override fun uptimeMillis() = times.removeFirst()
        override fun sleep(millis: Long) { sleeps += millis }
        override fun startThread(name: String, block: () -> Unit) {
            startFailure?.let { throw it }
            threads += name to block
        }
        override fun injectKeyEvent(request: MomentaryKeyRequest) {
            if (keys.size + 1 == injectFailureAt) throw IllegalStateException("inject")
            keys += request
        }
        override fun goToSleepForLockScreen() = sleepResult
    }
}
```

Create `MomentaryControlsGatewayTest.kt` exactly:

```kotlin
package com.smartisax.browser.platform

import android.content.Context
import android.os.PowerManager
import android.view.InputDevice
import android.view.InputEvent
import android.view.KeyEvent
import androidx.test.core.app.ApplicationProvider
import com.smartisax.browser.controls.ControlAction
import com.smartisax.browser.controls.MomentaryKey
import com.smartisax.browser.controls.MomentaryKeyAction
import com.smartisax.browser.controls.MomentaryKeyRequest
import org.junit.After
import org.junit.Assert.*
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner

@RunWith(RobolectricTestRunner::class)
class MomentaryControlsGatewayTest {
    @After fun clearInterrupt() { Thread.interrupted() }

    @Test fun userAndKeyguardDefaultsAndExceptionsMatchLegacy() {
        val access = FakeAccess()
        val gateway = AndroidMomentaryControlsGateway(access)
        assertTrue(gateway.isUserUnlocked())
        assertFalse(gateway.isKeyguardLocked())
        access.userThrow = true
        access.keyguardThrow = true
        assertTrue(gateway.isUserUnlocked())
        assertFalse(gateway.isKeyguardLocked())
        access.userThrow = false
        access.keyguardThrow = false
        access.user = false
        access.keyguard = true
        assertFalse(gateway.isUserUnlocked())
        assertTrue(gateway.isKeyguardLocked())
    }

    @Test fun everyRequestBuildsAndInjectsAnIndependentExactKeyEvent() {
        val access = FakeAccess()
        val gateway = AndroidMomentaryControlsGateway(access)
        gateway.injectKeyEvent(MomentaryKeyRequest(MomentaryKeyAction.DOWN, MomentaryKey.VOLUME_DOWN, 0, 10, 10))
        gateway.injectKeyEvent(MomentaryKeyRequest(MomentaryKeyAction.UP, MomentaryKey.MENU, KeyEvent.FLAG_CANCELED, 10, 20))
        gateway.injectKeyEvent(MomentaryKeyRequest(MomentaryKeyAction.DOWN, MomentaryKey.POWER, 0, 30, 30))
        assertEquals(3, access.injected.size)
        val volume = access.injected[0]
        assertEquals(KeyEvent.ACTION_DOWN, volume.action)
        assertEquals(KeyEvent.KEYCODE_VOLUME_DOWN, volume.keyCode)
        assertEquals(InputDevice.SOURCE_KEYBOARD, volume.source)
        assertEquals(0, volume.repeatCount)
        assertTrue(volume.flags and KeyEvent.FLAG_FROM_SYSTEM != 0)
        assertTrue(volume.flags and KeyEvent.FLAG_VIRTUAL_HARD_KEY != 0)
        val menu = access.injected[1]
        assertEquals(KeyEvent.ACTION_UP, menu.action)
        assertEquals(KeyEvent.KEYCODE_MENU, menu.keyCode)
        assertTrue(menu.flags and KeyEvent.FLAG_CANCELED != 0)
        assertEquals(10L, menu.downTime)
        assertEquals(20L, menu.eventTime)
        assertEquals(KeyEvent.KEYCODE_POWER, access.injected[2].keyCode)
        assertEquals(listOf(0, 0, 0), access.modes)
    }

    @Test fun goToSleepUsesExactReasonFlagsAndMapsExceptions() {
        val access = FakeAccess()
        val gateway = AndroidMomentaryControlsGateway(access)
        assertEquals(ControlAction("native-power", 0, "lock_screen=go_to_sleep"), gateway.goToSleepForLockScreen())
        assertEquals(listOf(Triple(77L, 8, 0)), access.sleepCalls)
        access.powerFailure = IllegalStateException("power")
        val failed = gateway.goToSleepForLockScreen()
        assertEquals("native-power", failed.backend)
        assertEquals(125, failed.exitCode)
        assertTrue(failed.output.contains("power"))
        access.powerFailure = null
        access.managerAvailable = false
        assertEquals(125, gateway.goToSleepForLockScreen().exitCode)
    }

    @Test fun interruptedSleepRestoresCurrentThreadInterrupt() {
        val access = FakeAccess().apply { interruptSleep = true }
        AndroidMomentaryControlsGateway(access).sleep(120)
        assertTrue(Thread.currentThread().isInterrupted)
    }

    private class FakeAccess : MomentaryAndroidAccess {
        private val context = ApplicationProvider.getApplicationContext<Context>()
        var user: Boolean? = null
        var keyguard: Boolean? = null
        var userThrow = false
        var keyguardThrow = false
        var managerAvailable = true
        var interruptSleep = false
        var powerFailure: RuntimeException? = null
        val injected = mutableListOf<KeyEvent>()
        val modes = mutableListOf<Int>()
        val sleepCalls = mutableListOf<Triple<Long, Int, Int>>()
        override fun userUnlocked(): Boolean? {
            if (userThrow) throw IllegalStateException("user")
            return user
        }
        override fun keyguardLocked(): Boolean? {
            if (keyguardThrow) throw IllegalStateException("keyguard")
            return keyguard
        }
        override fun powerManager(): PowerManager? = if (managerAvailable) {
            context.getSystemService(Context.POWER_SERVICE) as PowerManager
        } else null
        override fun uptimeMillis() = 77L
        override fun sleep(millis: Long) {
            if (interruptSleep) throw InterruptedException("interrupt")
        }
        override fun goToSleep(manager: PowerManager, uptime: Long, reason: Int, flags: Int) {
            powerFailure?.let { throw it }
            sleepCalls += Triple(uptime, reason, flags)
        }
        override fun injectInputEvent(event: InputEvent, mode: Int) {
            injected += event as KeyEvent
            modes += mode
        }
    }
}
```

Do not add test-only production methods.

Run both under a fail-closed wrapper and require unresolved production types as RED:

```bash
set -euo pipefail
export JAVA_HOME=/opt/homebrew/opt/openjdk@21
export ANDROID_SDK_ROOT="$PWD/third_party/android-sdk"
if ./gradlew --no-daemon :apps:SmartisaxShell:testDebugUnitTest \
  --tests com.smartisax.browser.controls.MomentaryControlsControllerTest \
  --tests com.smartisax.browser.platform.MomentaryControlsGatewayTest \
  > .superpowers/sdd/momentary-bridge-task-2-jvm-red.log 2>&1; then
  cat .superpowers/sdd/momentary-bridge-task-2-jvm-red.log
  exit 1
fi
grep -Eq "MomentaryControlsController|MomentaryAndroidAccess|AndroidMomentaryControlsGateway" \
  .superpowers/sdd/momentary-bridge-task-2-jvm-red.log
```

- [ ] **Step 4: Implement the controller minimally in the Task 1 file**

Append this class to `controls/MomentaryControls.kt` (add the three imports):

```kotlin
import android.content.Context
import com.smartisax.browser.platform.AndroidMomentaryControlsGateway
import com.smartisax.browser.platform.RootCommandRunner

internal class MomentaryControlsController(
    private val platform: MomentaryPlatformGateway,
    private val root: (String) -> ControlAction,
) : MomentaryActionGateway {
    @Volatile private var screenshoting = false

    override fun scheduleScreenshot(): ControlAction {
        if (!platform.isUserUnlocked()) return ControlAction(MomentaryControlsContract.INPUT_BACKEND, 2, MomentaryControlsContract.USER_LOCKED)
        if (screenshoting) return ControlAction(MomentaryControlsContract.INPUT_BACKEND, 1, MomentaryControlsContract.SCREENSHOT_BUSY)
        screenshoting = true
        val delay = if (platform.isKeyguardLocked()) MomentaryControlsContract.SCREENSHOT_KEYGUARD_DELAY_MS else MomentaryControlsContract.SCREENSHOT_CHORD_DELAY_MS
        platform.startThread(MomentaryControlsContract.SCREENSHOT_THREAD) {
            try {
                val downTime = platform.uptimeMillis()
                platform.injectKeyEvent(MomentaryKeyRequest(MomentaryKeyAction.DOWN, MomentaryKey.VOLUME_DOWN, 0, downTime, downTime))
                platform.injectKeyEvent(MomentaryKeyRequest(MomentaryKeyAction.DOWN, MomentaryKey.MENU, 0, downTime, downTime))
                platform.sleep(delay)
                val upTime = platform.uptimeMillis()
                platform.injectKeyEvent(MomentaryKeyRequest(MomentaryKeyAction.UP, MomentaryKey.VOLUME_DOWN, 32, downTime, upTime))
                platform.injectKeyEvent(MomentaryKeyRequest(MomentaryKeyAction.UP, MomentaryKey.MENU, 32, downTime, upTime))
            } catch (_: Exception) {
            } finally { screenshoting = false }
        }
        return ControlAction(MomentaryControlsContract.INPUT_BACKEND, 0, "screenshot_chord_scheduled delay_ms=$delay")
    }

    override fun scheduleLockScreen(): ControlAction {
        platform.startThread(MomentaryControlsContract.LOCK_THREAD) {
            platform.sleep(MomentaryControlsContract.LOCK_SCREEN_DELAY_MS)
            if (platform.goToSleepForLockScreen().exitCode == 0) return@startThread
            try {
                val downTime = platform.uptimeMillis()
                platform.injectKeyEvent(MomentaryKeyRequest(MomentaryKeyAction.DOWN, MomentaryKey.POWER, 0, downTime, downTime))
                platform.sleep(MomentaryControlsContract.POWER_KEY_DELAY_MS)
                platform.injectKeyEvent(MomentaryKeyRequest(MomentaryKeyAction.UP, MomentaryKey.POWER, 0, downTime, platform.uptimeMillis()))
            } catch (_: Exception) {
                root(MomentaryControlsContract.ROOT_POWER_SCRIPT)
            }
        }
        return ControlAction(MomentaryControlsContract.POWER_BACKEND, 0, "lock_screen_scheduled delay_ms=${MomentaryControlsContract.LOCK_SCREEN_DELAY_MS}")
    }

    companion object {
        @JvmStatic
        fun create(context: Context, root: RootCommandRunner) = MomentaryControlsController(
            AndroidMomentaryControlsGateway(context),
            root::execute,
        )
    }
}
```

- [ ] **Step 5: Implement the Android gateway with no reflection cache**

Create `platform/MomentaryControlsGateway.kt` exactly. The reflection block intentionally resolves the InputManager class, singleton and method anew on every event:

```kotlin
package com.smartisax.browser.platform

import android.app.KeyguardManager
import android.content.Context
import android.os.PowerManager
import android.os.SystemClock
import android.os.UserManager
import android.view.InputDevice
import android.view.InputEvent
import android.view.KeyEvent
import com.smartisax.browser.controls.ControlAction
import com.smartisax.browser.controls.MomentaryControlsContract
import com.smartisax.browser.controls.MomentaryKey
import com.smartisax.browser.controls.MomentaryKeyAction
import com.smartisax.browser.controls.MomentaryKeyRequest
import com.smartisax.browser.controls.MomentaryPlatformGateway
import java.lang.reflect.Method

internal interface MomentaryAndroidAccess {
    fun userUnlocked(): Boolean?
    fun keyguardLocked(): Boolean?
    fun powerManager(): PowerManager?
    fun uptimeMillis(): Long
    @Throws(InterruptedException::class) fun sleep(millis: Long)
    fun goToSleep(manager: PowerManager, uptime: Long, reason: Int, flags: Int)
    @Throws(Exception::class) fun injectInputEvent(event: InputEvent, mode: Int)
}

internal class ContextMomentaryAndroidAccess(context: Context) : MomentaryAndroidAccess {
    private val context = context.applicationContext
    override fun userUnlocked() = (context.getSystemService(Context.USER_SERVICE) as UserManager?)?.isUserUnlocked
    override fun keyguardLocked() = (context.getSystemService(Context.KEYGUARD_SERVICE) as KeyguardManager?)?.isKeyguardLocked
    override fun powerManager() = context.getSystemService(Context.POWER_SERVICE) as PowerManager?
    override fun uptimeMillis() = SystemClock.uptimeMillis()
    override fun sleep(millis: Long) = Thread.sleep(millis)
    override fun goToSleep(manager: PowerManager, uptime: Long, reason: Int, flags: Int) {
        method(manager.javaClass, "goToSleep", java.lang.Long.TYPE, Integer.TYPE, Integer.TYPE)
            .invoke(manager, uptime, reason, flags)
    }
    override fun injectInputEvent(event: InputEvent, mode: Int) {
        val inputManagerClass = Class.forName("android.hardware.input.InputManager")
        val getInstance = inputManagerClass.getDeclaredMethod("getInstance")
        val manager = getInstance.invoke(null)
        val inject = inputManagerClass.getDeclaredMethod(
            "injectInputEvent",
            InputEvent::class.java,
            Int::class.javaPrimitiveType,
        )
        inject.isAccessible = true
        inject.invoke(manager, event, mode)
    }
    private fun method(type: Class<*>, name: String, vararg parameters: Class<*>): Method {
        val result = try { type.getMethod(name, *parameters) } catch (_: NoSuchMethodException) {
            type.getDeclaredMethod(name, *parameters)
        }
        result.isAccessible = true
        return result
    }
}

internal class AndroidMomentaryControlsGateway(
    private val access: MomentaryAndroidAccess,
) : MomentaryPlatformGateway {
    internal constructor(context: Context) : this(ContextMomentaryAndroidAccess(context.applicationContext))
    override fun isUserUnlocked() = try { access.userUnlocked() ?: true } catch (_: Exception) { true }
    override fun isKeyguardLocked() = try { access.keyguardLocked() ?: false } catch (_: Exception) { false }
    override fun uptimeMillis() = access.uptimeMillis()
    override fun sleep(millis: Long) {
        try { access.sleep(millis) } catch (_: InterruptedException) { Thread.currentThread().interrupt() }
    }
    override fun startThread(name: String, block: () -> Unit) { Thread(block, name).start() }
    override fun injectKeyEvent(request: MomentaryKeyRequest) {
        val action = when (request.action) {
            MomentaryKeyAction.DOWN -> KeyEvent.ACTION_DOWN
            MomentaryKeyAction.UP -> KeyEvent.ACTION_UP
        }
        val code = when (request.key) {
            MomentaryKey.VOLUME_DOWN -> KeyEvent.KEYCODE_VOLUME_DOWN
            MomentaryKey.MENU -> KeyEvent.KEYCODE_MENU
            MomentaryKey.POWER -> KeyEvent.KEYCODE_POWER
        }
        var flags = request.flags
        val repeat = if (flags and KeyEvent.FLAG_LONG_PRESS != 0) 1 else 0
        if (request.applyDefaultFlags) flags = flags or KeyEvent.FLAG_FROM_SYSTEM or KeyEvent.FLAG_VIRTUAL_HARD_KEY
        val event = KeyEvent(request.downTime, request.eventTime, action, code, repeat, 0,
            0, 0, flags, InputDevice.SOURCE_KEYBOARD)
        access.injectInputEvent(event, MomentaryControlsContract.INPUT_INJECT_MODE_ASYNC)
    }
    override fun goToSleepForLockScreen() = try {
        val manager = access.powerManager() ?: throw IllegalStateException("power_manager_unavailable")
        access.goToSleep(manager, access.uptimeMillis(), MomentaryControlsContract.GO_TO_SLEEP_REASON, MomentaryControlsContract.GO_TO_SLEEP_FLAGS)
        ControlAction(MomentaryControlsContract.POWER_BACKEND, 0, "lock_screen=go_to_sleep")
    } catch (error: Exception) {
        ControlAction(MomentaryControlsContract.POWER_BACKEND, 125, error.toString())
    }
}
```

- [ ] **Step 6: Write Legacy bridge behavior RED, then replace ShellBridge and add the same-file AgentConfig facade**

Read this whole step first. Create `ShellBridgeLegacyBehaviorTest.kt` from the complete fixture in this step before creating `ShellBridge.kt`, then run the following fail-closed RED. Only after the failure names missing `LegacyBridgeGateway`, `AndroidLegacyBridgeGateway` or the internal two-argument `ShellBridge` constructor may production code in this step be written.

```bash
set -euo pipefail
export JAVA_HOME=/opt/homebrew/opt/openjdk@21
export ANDROID_SDK_ROOT="$PWD/third_party/android-sdk"
if ./gradlew --no-daemon :apps:SmartisaxShell:testDebugUnitTest \
  --tests com.smartisax.browser.ShellBridgeLegacyBehaviorTest \
  > .superpowers/sdd/momentary-bridge-task-2-legacy-red.log 2>&1; then
  cat .superpowers/sdd/momentary-bridge-task-2-legacy-red.log
  exit 1
fi
grep -Eq "LegacyBridgeGateway|AndroidLegacyBridgeGateway|ShellBridge" \
  .superpowers/sdd/momentary-bridge-task-2-legacy-red.log
```

Add this at the bottom of `SmartisaxAgentConfig.kt` without changing the private class:

```kotlin
internal object SmartisaxAgentConfigFacade {
    fun save(context: Context, json: JSONObject) = SmartisaxAgentConfig.save(context, json)
}
```

Create `ShellBridge.kt` exactly, then delete `ShellBridge.java`. The internal constructor is the JVM behavior-test seam; the public one-argument Context constructor remains the only constructor used by Java `ShellActivity`:

```kotlin
package com.smartisax.browser

import android.content.Context
import android.webkit.JavascriptInterface
import com.smartisax.browser.controls.HeadingController
import com.smartisax.browser.controls.MomentaryControlsController
import com.smartisax.browser.controls.QuickControlsController
import com.smartisax.browser.controls.ShellJsonAdapter
import com.smartisax.browser.controls.ThemeController
import com.smartisax.browser.controls.WirelessAdbController
import com.smartisax.browser.platform.RootCommandRunner
import org.json.JSONException
import org.json.JSONObject

internal data class LegacyPortalSnapshot(
    val running: Boolean, val ip: String, val port: Int, val url: String,
    val pairingCode: String, val successfulPairs: Int, val startedAtMs: Long,
    val lastPairAtMs: Long, val startReason: String, val error: String,
)

internal interface LegacyJsonObject {
    @Throws(JSONException::class) fun put(key: String, value: Any?): LegacyJsonObject
    fun stringify(): String
}

internal class AndroidLegacyJsonObject(private val json: JSONObject = JSONObject()) : LegacyJsonObject {
    override fun put(key: String, value: Any?) = apply { json.put(key, value) }
    override fun stringify() = json.toString()
}

internal interface LegacyBridgeGateway {
    fun newJsonObject(): LegacyJsonObject
    @Throws(JSONException::class) fun parseJson(raw: String): JSONObject
    fun portalSnapshot(): LegacyPortalSnapshot
    fun isPortalAutoStartEnabled(): Boolean
    fun requestPortalStart(reason: String)
    fun requestPortalStop()
    fun setPortalAutoStartEnabled(enabled: Boolean)
    fun sleep(millis: Long)
    fun agentStatusJson(): JSONObject
    fun saveAgentConfig(json: JSONObject)
    fun startAgent(goal: String?): JSONObject
    fun stopAgent(): JSONObject
}

internal class AndroidLegacyBridgeGateway(context: Context) : LegacyBridgeGateway {
    private val context = context.applicationContext
    override fun newJsonObject(): LegacyJsonObject = AndroidLegacyJsonObject()
    override fun parseJson(raw: String) = JSONObject(raw)
    override fun portalSnapshot(): LegacyPortalSnapshot = DevicePortalService.snapshot().let {
        LegacyPortalSnapshot(it.running, it.ip, it.port, it.url, it.pairingCode,
            it.successfulPairs, it.startedAtMs, it.lastPairAtMs, it.startReason, it.error)
    }
    override fun isPortalAutoStartEnabled() = DevicePortalService.isAutoStartEnabled(context)
    override fun requestPortalStart(reason: String) = DevicePortalService.requestStart(context, reason)
    override fun requestPortalStop() {
        val intent = android.content.Intent(context, DevicePortalService::class.java)
        intent.action = DevicePortalService.ACTION_STOP
        context.startService(intent)
    }
    override fun setPortalAutoStartEnabled(enabled: Boolean) = DevicePortalService.setAutoStartEnabled(context, enabled)
    override fun sleep(millis: Long) {
        try { Thread.sleep(millis) } catch (_: InterruptedException) { Thread.currentThread().interrupt() }
    }
    override fun agentStatusJson() = SmartisaxAgentRuntime.get(context).statusJson()
    override fun saveAgentConfig(json: JSONObject) = SmartisaxAgentConfigFacade.save(context, json)
    override fun startAgent(goal: String?) = SmartisaxAgentRuntime.get(context).start(goal)
    override fun stopAgent() = SmartisaxAgentRuntime.get(context).stop()
}

class ShellBridge internal constructor(context: Context, private val legacy: LegacyBridgeGateway) {
    constructor(context: Context) : this(context, AndroidLegacyBridgeGateway(context))
    private val wirelessAdbController = WirelessAdbController.create(context)
    private val rootCommandRunner = RootCommandRunner.create()
    private val momentaryControlsController = MomentaryControlsController.create(context, rootCommandRunner)
    private val quickControlsController = QuickControlsController.create(context, momentaryControlsController)
    private val themeController = ThemeController.create(context)
    private val headingController = HeadingController.create(context)

    @JavascriptInterface
    fun getWirelessAdbStatus() = ShellJsonAdapter.wirelessAdb(wirelessAdbController.status())

    @JavascriptInterface
    fun enableWirelessAdb() = ShellJsonAdapter.wirelessAdb(wirelessAdbController.enable())

    @JavascriptInterface
    fun disableWirelessAdb() = ShellJsonAdapter.wirelessAdb(wirelessAdbController.disable())

    @JavascriptInterface
    fun getPortalStatus() = portalStatusJson("")

    @JavascriptInterface
    fun enablePortal(): String {
        legacy.requestPortalStart("shell_enable")
        legacy.sleep(500)
        return portalStatusJson("start_requested")
    }

    @JavascriptInterface
    fun disablePortal(): String {
        legacy.requestPortalStop()
        legacy.sleep(200)
        return portalStatusJson("stop_requested")
    }

    @JavascriptInterface
    fun enablePortalAutoStart(): String {
        legacy.setPortalAutoStartEnabled(true)
        legacy.requestPortalStart("shell_autostart_enable")
        legacy.sleep(500)
        return portalStatusJson("autostart_enabled")
    }

    @JavascriptInterface
    fun disablePortalAutoStart(): String {
        legacy.setPortalAutoStartEnabled(false)
        return portalStatusJson("autostart_disabled")
    }

    @JavascriptInterface
    fun getAgentStatus() = legacy.agentStatusJson().toString()

    @JavascriptInterface
    fun saveAgentConfig(rawConfig: String?): String {
        val result = legacy.newJsonObject()
        try {
            val json = legacy.parseJson(rawConfig ?: "{}")
            legacy.saveAgentConfig(json)
            result.put("ok", true)
            result.put("action", "agent_config_saved")
            result.put("status", legacy.agentStatusJson())
        } catch (error: JSONException) {
            try {
                result.put("ok", false)
                result.put("error", error.toString())
            } catch (_: JSONException) {
            }
        }
        return result.stringify()
    }

    @JavascriptInterface
    fun startAgent(goal: String?) = legacy.startAgent(goal).toString()

    @JavascriptInterface
    fun stopAgent() = legacy.stopAgent().toString()

    @JavascriptInterface
    fun getSystemThemeStatus() = ShellJsonAdapter.theme(themeController.status())

    @JavascriptInterface
    fun getHeadingStatus(): String {
        headingController.start()
        return ShellJsonAdapter.heading(headingController.status())
    }

    @JavascriptInterface
    fun setSystemThemeMode(mode: String?) = ShellJsonAdapter.theme(themeController.setMode(mode))

    @JavascriptInterface
    fun getQuickToggleStatus() = ShellJsonAdapter.quickControls(quickControlsController.status())

    @JavascriptInterface
    fun toggleQuickControl(key: String?) = ShellJsonAdapter.quickControls(quickControlsController.toggle(key))

    @JavascriptInterface
    fun setQuickBrightness(value: String?) = ShellJsonAdapter.quickControls(quickControlsController.setBrightness(value))

    fun startHeadingProvider() = headingController.start()

    fun stopHeadingProvider() = headingController.stop()

    private fun portalStatusJson(action: String): String {
        val snapshot = legacy.portalSnapshot()
        val json = legacy.newJsonObject()
        try {
            json.put("ok", true)
                .put("action", action)
                .put("running", snapshot.running)
                .put("ip", snapshot.ip)
                .put("port", snapshot.port)
                .put("url", snapshot.url)
                .put("pairingCode", snapshot.pairingCode)
                .put("successfulPairs", snapshot.successfulPairs)
                .put("startedAtMs", snapshot.startedAtMs)
                .put("lastPairAtMs", snapshot.lastPairAtMs)
                .put("startReason", snapshot.startReason)
                .put("autoStartEnabled", legacy.isPortalAutoStartEnabled())
                .put("error", snapshot.error)
        } catch (_: JSONException) {
        }
        return json.stringify()
    }
}
```

Create `apps/SmartisaxShell/test/com/smartisax/browser/ShellBridgeLegacyBehaviorTest.kt` exactly. This is the behavioral proof for the bridge code above, including failure paths that source matching cannot establish:

```kotlin
package com.smartisax.browser

import androidx.test.core.app.ApplicationProvider
import org.json.JSONException
import org.json.JSONObject
import org.junit.After
import org.junit.Assert.*
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows.shadowOf

@RunWith(RobolectricTestRunner::class)
class ShellBridgeLegacyBehaviorTest {
    private val context = ApplicationProvider.getApplicationContext<android.app.Application>()
    @After fun clearInterrupt() { Thread.interrupted() }

    @Test fun portalStatusKeepsCompleteOrderAndValuesWithoutSleeping() {
        val gateway = FakeLegacyGateway()
        val bridge = ShellBridge(context, gateway)
        val output = JSONObject(bridge.getPortalStatus())
        assertEquals(listOf("ok", "action", "running", "ip", "port", "url", "pairingCode",
            "successfulPairs", "startedAtMs", "lastPairAtMs", "startReason", "autoStartEnabled", "error"),
            gateway.created.single().keys)
        assertEquals(true, output.getBoolean("ok")); assertEquals("", output.getString("action"))
        assertEquals(true, output.getBoolean("running")); assertEquals("192.0.2.2", output.getString("ip"))
        assertEquals(37601, output.getInt("port")); assertEquals("http://192.0.2.2:37601/", output.getString("url"))
        assertEquals("123456", output.getString("pairingCode")); assertEquals(3, output.getInt("successfulPairs"))
        assertEquals(11L, output.getLong("startedAtMs")); assertEquals(12L, output.getLong("lastPairAtMs"))
        assertEquals("test", output.getString("startReason")); assertEquals(true, output.getBoolean("autoStartEnabled"))
        assertEquals("", output.getString("error")); assertTrue(gateway.sleeps.isEmpty())
    }

    @Test fun portalJsonExceptionReturnsThePartialObject() {
        val gateway = FakeLegacyGateway().apply { nextPutFailure = 3 }
        val output = JSONObject(ShellBridge(context, gateway).getPortalStatus())
        assertEquals(setOf("ok", "action", "running"), output.keys().asSequence().toSet())
        assertFalse(output.has("ip"))
    }

    @Test fun portalActionsKeepCallsArgumentsDelaysAndNoSleepCases() {
        val gateway = FakeLegacyGateway(); val bridge = ShellBridge(context, gateway)
        assertEquals("start_requested", JSONObject(bridge.enablePortal()).getString("action"))
        assertEquals("stop_requested", JSONObject(bridge.disablePortal()).getString("action"))
        assertEquals("autostart_enabled", JSONObject(bridge.enablePortalAutoStart()).getString("action"))
        assertEquals("autostart_disabled", JSONObject(bridge.disablePortalAutoStart()).getString("action"))
        assertEquals(listOf("shell_enable", "shell_autostart_enable"), gateway.startReasons)
        assertEquals(1, gateway.stopCalls)
        assertEquals(listOf(true, false), gateway.autoStartWrites)
        assertEquals(listOf(500L, 200L, 500L), gateway.sleeps)
        assertEquals(listOf(
            "start:shell_enable", "sleep:500", "snapshot", "autoStartRead",
            "stop", "sleep:200", "snapshot", "autoStartRead",
            "autoStartWrite:true", "start:shell_autostart_enable", "sleep:500", "snapshot", "autoStartRead",
            "autoStartWrite:false", "snapshot", "autoStartRead",
        ), gateway.portalEvents)
    }

    @Test fun AndroidGatewayUsesActionStopAndRestoresInterruptedSleep() {
        val gateway = AndroidLegacyBridgeGateway(context)
        gateway.requestPortalStop()
        assertEquals(DevicePortalService.ACTION_STOP, shadowOf(context).nextStartedService.action)
        Thread.currentThread().interrupt(); gateway.sleep(1)
        assertTrue(Thread.currentThread().isInterrupted)
    }

    @Test fun agentStatusStartStopAndSuccessfulNullConfigStayExact() {
        val gateway = FakeLegacyGateway(); val bridge = ShellBridge(context, gateway)
        assertEquals("status", JSONObject(bridge.getAgentStatus()).getString("kind"))
        assertEquals("start:null", JSONObject(bridge.startAgent(null)).getString("kind"))
        assertEquals("stop", JSONObject(bridge.stopAgent()).getString("kind"))
        val saved = JSONObject(bridge.saveAgentConfig(null))
        assertEquals("{}", gateway.parsedRaw.single())
        assertEquals(1, gateway.saved.size)
        assertEquals(listOf("ok", "action", "status"), gateway.created.single().keys)
        assertTrue(saved.getBoolean("ok")); assertEquals("agent_config_saved", saved.getString("action"))
        assertEquals("status", saved.getJSONObject("status").getString("kind"))
    }

    @Test fun agentPrimaryAndSecondaryJsonExceptionsAreMappedAndSwallowed() {
        val primary = FakeLegacyGateway().apply { parseJsonFailure = JSONException("primary") }
        val mapped = JSONObject(ShellBridge(context, primary).saveAgentConfig("bad"))
        assertFalse(mapped.getBoolean("ok")); assertTrue(mapped.getString("error").contains("primary"))
        val saveFailure = FakeLegacyGateway().apply { saveJsonFailure = JSONException("save") }
        val saveMapped = JSONObject(ShellBridge(context, saveFailure).saveAgentConfig("{}"))
        assertFalse(saveMapped.getBoolean("ok")); assertTrue(saveMapped.getString("error").contains("save"))
        val secondary = FakeLegacyGateway().apply {
            parseJsonFailure = JSONException("primary"); nextPutFailure = 0
        }
        assertEquals("{}", ShellBridge(context, secondary).saveAgentConfig("bad"))
    }

    @Test fun agentNonJsonFailureStillPropagates() {
        val gateway = FakeLegacyGateway().apply { parseRuntimeFailure = IllegalStateException("runtime") }
        try { ShellBridge(context, gateway).saveAgentConfig("bad"); fail("runtime must escape") }
        catch (error: IllegalStateException) { assertEquals("runtime", error.message) }
    }

    private class RecordingJson(private val failAt: Int?) : LegacyJsonObject {
        val keys = mutableListOf<String>(); private val values = linkedMapOf<String, Any?>()
        override fun put(key: String, value: Any?): LegacyJsonObject {
            if (keys.size == failAt) throw JSONException("put-$key")
            keys += key; values[key] = value; return this
        }
        override fun stringify(): String {
            val json = JSONObject(); values.forEach { (key, value) -> json.put(key, value) }; return json.toString()
        }
    }

    private class FakeLegacyGateway : LegacyBridgeGateway {
        val created = mutableListOf<RecordingJson>(); val startReasons = mutableListOf<String>()
        val autoStartWrites = mutableListOf<Boolean>(); val sleeps = mutableListOf<Long>()
        val parsedRaw = mutableListOf<String>(); val saved = mutableListOf<JSONObject>()
        val portalEvents = mutableListOf<String>()
        var stopCalls = 0; var nextPutFailure: Int? = null
        var parseJsonFailure: JSONException? = null; var saveJsonFailure: JSONException? = null
        var parseRuntimeFailure: RuntimeException? = null
        override fun newJsonObject() = RecordingJson(nextPutFailure).also { created += it; nextPutFailure = null }
        override fun parseJson(raw: String): JSONObject {
            parseRuntimeFailure?.let { throw it }; parseJsonFailure?.let { throw it }
            parsedRaw += raw; return JSONObject(raw)
        }
        override fun portalSnapshot(): LegacyPortalSnapshot {
            portalEvents += "snapshot"
            return LegacyPortalSnapshot(true, "192.0.2.2", 37601,
                "http://192.0.2.2:37601/", "123456", 3, 11, 12, "test", "")
        }
        override fun isPortalAutoStartEnabled(): Boolean { portalEvents += "autoStartRead"; return true }
        override fun requestPortalStart(reason: String) { portalEvents += "start:$reason"; startReasons += reason }
        override fun requestPortalStop() { portalEvents += "stop"; stopCalls++ }
        override fun setPortalAutoStartEnabled(enabled: Boolean) {
            portalEvents += "autoStartWrite:$enabled"; autoStartWrites += enabled
        }
        override fun sleep(millis: Long) { portalEvents += "sleep:$millis"; sleeps += millis }
        override fun agentStatusJson() = JSONObject().put("kind", "status")
        override fun saveAgentConfig(json: JSONObject) { saveJsonFailure?.let { throw it }; saved += json }
        override fun startAgent(goal: String?) = JSONObject().put("kind", "start:$goal")
        override fun stopAgent() = JSONObject().put("kind", "stop")
    }
}
```

- [ ] **Step 7: Replace bridge compatibility tests for Kotlin ownership**

Keep `ShellBridgeCompatibilityTest.bridgeKeepsExactJavascriptContract()` unchanged as the authoritative full reflection fixture. Replace `ShellBridgeMomentaryCompatibilityTest.kt` exactly; private Java fields/methods are no longer part of the test:

```kotlin
package com.smartisax.browser

import android.webkit.JavascriptInterface
import com.smartisax.browser.controls.MomentaryActionGateway
import com.smartisax.browser.controls.MomentaryControlsController
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.lang.reflect.Modifier

class ShellBridgeMomentaryCompatibilityTest {
    @Test fun bridgeAndQuickMethodsKeepTheirJavaVisibleShape() {
        val type = ShellBridge::class.java
        assertTrue(Modifier.isPublic(type.modifiers))
        assertTrue(Modifier.isFinal(type.modifiers))
        val annotated = type.declaredMethods.filter { it.isAnnotationPresent(JavascriptInterface::class.java) }
        assertEquals(18, annotated.size)
        assertEquals(18, annotated.map { it.name }.toSet().size)
        mapOf(
            "getQuickToggleStatus" to emptyArray<Class<*>>(),
            "toggleQuickControl" to arrayOf(String::class.java),
            "setQuickBrightness" to arrayOf(String::class.java),
        ).forEach { (name, parameters) ->
            val method = type.getDeclaredMethod(name, *parameters)
            assertEquals(String::class.java, method.returnType)
            assertTrue(Modifier.isPublic(method.modifiers))
            assertFalse(Modifier.isStatic(method.modifiers))
            assertTrue(method.isAnnotationPresent(JavascriptInterface::class.java))
        }
    }

    @Test fun controllerRemainsTheMomentaryGatewayUsedByQuickControls() {
        assertTrue(MomentaryActionGateway::class.java.isAssignableFrom(MomentaryControlsController::class.java))
    }
}
```

The detailed schedule behavior belongs only in `MomentaryControlsControllerTest`, not duplicated through private reflection.

Run focused GREEN with a fresh rerun:

```bash
set -euo pipefail
export JAVA_HOME=/opt/homebrew/opt/openjdk@21
export ANDROID_SDK_ROOT="$PWD/third_party/android-sdk"
./gradlew --no-daemon :apps:SmartisaxShell:testDebugUnitTest --rerun-tasks \
  --tests com.smartisax.browser.controls.MomentaryControlsContractTest \
  --tests com.smartisax.browser.controls.MomentaryControlsControllerTest \
  --tests com.smartisax.browser.platform.MomentaryControlsGatewayTest \
  --tests com.smartisax.browser.ShellBridgeLegacyBehaviorTest \
  --tests com.smartisax.browser.ShellBridgeCompatibilityTest \
  --tests com.smartisax.browser.ShellBridgeMomentaryCompatibilityTest \
  --tests com.smartisax.browser.controls.QuickControlsControllerTest \
  2>&1 | tee .superpowers/sdd/momentary-bridge-task-2-jvm-green.log
python3 -m unittest \
  tests.test_r2_smartisax_momentary_bridge_migration \
  tests.test_r2_smartisax_wireless_adb_migration \
  tests.test_r2_smartisax_quick_controls_migration \
  tests.test_r2_smartisax_theme_heading_migration \
  tests.test_r2_smartisax_kotlin_migration_baseline \
  tests.test_r2_smartisax_platform_controls_migration -v \
  2>&1 | tee .superpowers/sdd/momentary-bridge-task-2-python-green.log
python3 tools/r2-agent0-offline-tests.py \
  2>&1 | tee .superpowers/sdd/momentary-bridge-task-2-agent-offline.log
./gradlew --no-daemon :apps:SmartisaxShell:lintDebug \
  2>&1 | tee .superpowers/sdd/momentary-bridge-task-2-lint.log
git diff --check
test "$(find apps/SmartisaxShell/src/com/smartisax/browser -name '*.java' | wc -l | tr -d ' ')" = 12
test "$(find apps/SmartisaxShell/src/com/smartisax/browser -name '*.kt' | wc -l | tr -d ' ')" = 24
test "$(find apps/SmartisaxShell/src/com/smartisax/browser -name '*.java' -print0 | xargs -0 cat | wc -l | tr -d ' ')" = 8062
printf '%s  %s\n' \
  9086655f3031c25647d64aee55540c96c8d0f225ad6610c3c2665cfb5585c478 \
  apps/SmartisaxShell/src/com/smartisax/browser/ShellActivity.java \
  | shasum -a 256 -c -
printf '%s  %s\n' \
  8f7521d02d33527768ab8f497575eab27a9ec7da37b4ff91512ed298d59de62f \
  apps/SmartisaxShell/src/com/smartisax/browser/SmartisaxInputController.java \
  | shasum -a 256 -c -
printf '%s  %s\n' \
  890a169837ea5eec20e76e22122f7a1df2b4446376a1fe97df099eac430c1d89 \
  apps/SmartisaxShell/src/com/smartisax/browser/SmartisaxScreenCapture.java \
  | shasum -a 256 -c -
```

- [ ] **Step 8: Commit and independent Task 2 review**

Stage only the paths listed in Task 2 after inspecting `git diff --name-status`, then commit:

```bash
set -euo pipefail
git diff --name-status
git add \
  apps/SmartisaxShell/src/com/smartisax/browser/controls/MomentaryControls.kt \
  apps/SmartisaxShell/src/com/smartisax/browser/platform/MomentaryControlsGateway.kt \
  apps/SmartisaxShell/src/com/smartisax/browser/ShellBridge.kt \
  apps/SmartisaxShell/src/com/smartisax/browser/ShellBridge.java \
  apps/SmartisaxShell/src/com/smartisax/browser/SmartisaxAgentConfig.kt \
  apps/SmartisaxShell/test/com/smartisax/browser/controls/MomentaryControlsControllerTest.kt \
  apps/SmartisaxShell/test/com/smartisax/browser/platform/MomentaryControlsGatewayTest.kt \
  apps/SmartisaxShell/test/com/smartisax/browser/ShellBridgeLegacyBehaviorTest.kt \
  apps/SmartisaxShell/test/com/smartisax/browser/ShellBridgeMomentaryCompatibilityTest.kt \
  tests/test_r2_smartisax_momentary_bridge_migration.py \
  tests/test_r2_smartisax_wireless_adb_migration.py \
  tests/test_r2_smartisax_quick_controls_migration.py \
  tests/test_r2_smartisax_theme_heading_migration.py \
  tests/test_r2_smartisax_kotlin_migration_baseline.py \
  tests/test_r2_smartisax_platform_controls_migration.py \
  tools/r2-agent0-offline-tests.py
git diff --cached --check
git commit -m "refactor(shell): migrate momentary bridge to Kotlin"
```

Write `.superpowers/sdd/momentary-bridge-task-2-report.md` with both genuine REDs, GREEN counts, lint/offline results, three frozen hashes, commit, self-review, disk evidence and explicit device-command audit. Generate `review-package "$(cat .superpowers/sdd/momentary-bridge-task-2-base.txt)" HEAD`; dispatch the package, brief and report to a fresh reviewer. Repair/retest/re-review every Critical/Important finding before the full-slice gate.

---

## Full-Slice Completion Gate

After Task 2 has both approvals, run this authoritative offline gate from a clean tree:

```bash
set -euo pipefail
export JAVA_HOME=/opt/homebrew/opt/openjdk@21
export ANDROID_SDK_ROOT="$PWD/third_party/android-sdk"
export AAPT2="$PWD/third_party/android-build-tools/build-tools_r35.0.1_macosx/android-15/aapt2"
test -z "$(git status --porcelain)"
available_kib="$(df -Pk ${HOME}/Documents/Smartisax | awk 'NR == 2 { print $4 }')"
test "$available_kib" -ge 52428800
python3 -m unittest discover -s tests -p 'test_r2_smartisax*.py' -v \
  2>&1 | tee .superpowers/sdd/momentary-bridge-full-python.log
./gradlew --no-daemon :apps:SmartisaxShell:testDebugUnitTest --rerun-tasks \
  2>&1 | tee .superpowers/sdd/momentary-bridge-full-jvm.log
./gradlew --no-daemon :apps:SmartisaxShell:lintDebug \
  2>&1 | tee .superpowers/sdd/momentary-bridge-full-lint.log
tools/r2-build-smartisax-shell.sh \
  2>&1 | tee .superpowers/sdd/momentary-bridge-full-build.log
python3 tools/r2-agent0-offline-tests.py \
  2>&1 | tee .superpowers/sdd/momentary-bridge-full-agent-offline.log
python3 tools/r2-verify-smartisax-apk.py hard-rom/build/apk/SmartisaxShell.apk --aapt2 "$AAPT2" \
  2>&1 | tee .superpowers/sdd/momentary-bridge-full-apk-verify.log
python3 tools/r2-compare-smartisax-manifests.py \
  hard-rom/build/apk/SmartisaxShell-legacy.apk hard-rom/build/apk/SmartisaxShell.apk --aapt2 "$AAPT2" \
  2>&1 | tee .superpowers/sdd/momentary-bridge-full-manifest-compare.log
unzip -Z1 hard-rom/build/apk/SmartisaxShell.apk \
  | sed -n 's#^lib/\([^/]*\)/.*#\1#p' | sort -u \
  | diff -u <(printf '%s\n' arm64-v8a armeabi-v7a x86 x86_64) -
git diff --check 9e9a15d6d4b80015b36abda5b2923076d4b889bd..HEAD
test "$(find apps/SmartisaxShell/src/com/smartisax/browser -name '*.java' | wc -l | tr -d ' ')" = 12
test "$(find apps/SmartisaxShell/src/com/smartisax/browser -name '*.kt' | wc -l | tr -d ' ')" = 24
test "$(find apps/SmartisaxShell/src/com/smartisax/browser -name '*.java' -print0 | xargs -0 cat | wc -l | tr -d ' ')" = 8062
test -f apps/SmartisaxShell/src/com/smartisax/browser/ShellBridge.kt
test ! -e apps/SmartisaxShell/src/com/smartisax/browser/ShellBridge.java
printf '%s  %s\n' \
  9086655f3031c25647d64aee55540c96c8d0f225ad6610c3c2665cfb5585c478 \
  apps/SmartisaxShell/src/com/smartisax/browser/ShellActivity.java \
  | shasum -a 256 -c -
printf '%s  %s\n' \
  8f7521d02d33527768ab8f497575eab27a9ec7da37b4ff91512ed298d59de62f \
  apps/SmartisaxShell/src/com/smartisax/browser/SmartisaxInputController.java \
  | shasum -a 256 -c -
printf '%s  %s\n' \
  890a169837ea5eec20e76e22122f7a1df2b4446376a1fe97df099eac430c1d89 \
  apps/SmartisaxShell/src/com/smartisax/browser/SmartisaxScreenCapture.java \
  | shasum -a 256 -c -
test -z "$(git status --porcelain)"
apk_sha="$(shasum -a 256 hard-rom/build/apk/SmartisaxShell.apk | awk '{print $1}')"
manifest_sha="$(sed -n 's/^sha256\.apk=//p' hard-rom/build/apk/SmartisaxShell.SHA256SUMS.txt)"
test -n "$manifest_sha"
test "$apk_sha" = "$manifest_sha"
printf 'apk_sha=%s\n' "$apk_sha"
printf 'ShellActivity.java_sha256=%s\n' \
  "$(shasum -a 256 apps/SmartisaxShell/src/com/smartisax/browser/ShellActivity.java | awk '{print $1}')"
printf 'SmartisaxInputController.java_sha256=%s\n' \
  "$(shasum -a 256 apps/SmartisaxShell/src/com/smartisax/browser/SmartisaxInputController.java | awk '{print $1}')"
printf 'SmartisaxScreenCapture.java_sha256=%s\n' \
  "$(shasum -a 256 apps/SmartisaxShell/src/com/smartisax/browser/SmartisaxScreenCapture.java | awk '{print $1}')"
shasum -a 256 hard-rom/build/apk/SmartisaxShell.SHA256SUMS.txt
```

Record all command results, test counts, APK/checksum-manifest hashes, semantic manifest equality, exact ABI set, 18-method ABI, 12J/24K counts, Java lines, three frozen hashes, clean state, disk and explicit device-command audit in `.superpowers/sdd/momentary-bridge-full-slice-verification.md`.

Generate a full review package for `9e9a15d6d4b80015b36abda5b2923076d4b889bd..HEAD` and dispatch it to a fresh most-capable reviewer with explicit model `gpt-5.6-sol`. Both **Specification compliance** and **Code quality** must be APPROVED. Send one complete finding list to one fixer for any final Critical/Important wave, rerun covering and full gates, regenerate the package and re-review.

Accepted limitations are strictly the offline boundary: JVM/source/APK evidence cannot prove R2 key injection, screenshot chord recognition, lock/sleep behavior, Keyguard timing, Portal/Agent live behavior, APK installation or flashing. This slice does not authorize any device operation. After full-slice approval, update `.superpowers/sdd/progress.md` and continue to the next separately planned Kotlin migration slice; do not invoke `finishing-a-development-branch` until the overall approved migration phase is actually complete.
