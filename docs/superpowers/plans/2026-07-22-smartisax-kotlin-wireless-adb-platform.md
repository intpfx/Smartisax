# Smartisax Kotlin Wireless ADB Platform Implementation Plan

> **For agentic workers:** REQUIRED SUB-SKILL: Use superpowers:subagent-driven-development to implement this plan task-by-task. Steps use checkbox (`- [ ]`) syntax for tracking.

**Goal:** Freeze the current Smartisan R2 Wireless ADB behavior, then move its root execution, global-setting access, private ADB Binder access, network lookup and controller logic to Kotlin while preserving the JavaScript, JSON and ROM contracts exactly.

**Architecture:** `ShellBridge` keeps its three synchronous `@JavascriptInterface` methods and delegates them to a Kotlin `WirelessAdbController`. Android-private work lives behind focused gateways in `platform`; the controller returns `WirelessAdbState`, and the existing `ShellJsonAdapter` remains the only JSON serializer. This slice intentionally leaves the Java root helper used by Quick Controls in place; the new Kotlin root executor is used only by Wireless ADB until the separately planned Quick Controls slice.

**Tech Stack:** Gradle 8.13, AGP 8.13.2, Kotlin 2.3.21, JDK 21, compileSdk 35, minSdk/targetSdk 30, Robolectric 4.16.1, JUnit 4, Android `Settings.Global`, raw `IBinder`/`Parcel`, Python unittest.

## Global Constraints

- Work only in `${HOME}/Documents/Smartisax/.worktrees/smartisax-kotlin-platform-controls` on `codex/kotlin-platform-controls`.
- Tested starting commit is `5d06855a16fe950a7cd8b8235b3ed7be173c523c`; `main` and `origin/main` remain untouched.
- Approved design: `docs/superpowers/specs/2026-07-21-smartisax-kotlin-native-dock-design.md`.
- Preceding reviewed slice: `docs/superpowers/plans/2026-07-22-smartisax-kotlin-agent-config.md`.
- Preserve package `com.smartisax.browser`, versionName `0.7.19`, versionCode `70`, minSdk/targetSdk `30`, manifest, signing identity, WebRTC AAR, generated shell assets and the exact four packaged ABIs.
- Preserve all 18 public non-static String-returning `@JavascriptInterface` methods and the two public heading lifecycle methods. In particular, `getWirelessAdbStatus()`, `enableWirelessAdb()` and `disableWirelessAdb()` remain synchronous zero-argument methods.
- Preserve Binder service `adb`, descriptor `android.debug.IAdbManager`, transaction codes allow=`4`, deny=`5`, port=`10`, Parcel field order, and sentinel `__smartisax_current_wifi__`. Do not use `IAdbManager.Stub.asInterface`.
- Preserve setting key `adb_wifi_enabled`; enabled means exactly integer `1`. Ignore the boolean return values of `IBinder.transact` and `Settings.Global.putInt`, as the Java implementation does.
- Preserve privileged backend name `privileged`, raw port `direct`, full privileged-to-root fallback, exit codes `124` for timeout and `125` for exception, `/system/bin/kp -c`, stderr merging, 10-second wait, first matching `key=` line, and port pattern `0000([0-9a-fA-F]{4})`.
- Preserve enable ordering: allow(always=true, sentinel), write setting `1`, sleep 3000 ms, read port. Preserve disable ordering: deny, write setting `0`, sleep 1000 ms.
- Preserve the three shell strings byte-for-behavior: status script; enable fallback with real BSSID, `service call adb 4`, setting write and `sleep 3`; disable fallback with `service call adb 5 ... || true`, setting write and `sleep 1`.
- Preserve BSSID lookup: `WifiManager.connectionInfo` first; trim it; treat null, empty and `REDACTED_WIFI_MAC` as absent; only then run the root BSSID script. Preserve the first non-loopback IPv4 on `wlan0`.
- Preserve action/status separation: enable or disable produces an action result, then status is queried again. A privileged status exception discards all partial privileged values and uses the complete root status; fallback log is `privileged[<exit>] <log>\nroot[<exit>] <log>`.
- Preserve `WirelessAdbState` and `ShellJsonAdapter.wirelessAdb` field names, field derivation, JSON null versus empty string, order, Java-compatible trim and 1,200-character truncation.
- Do not introduce coroutines, asynchronous JS behavior, new settings, public APIs, dependencies, hidden-API stubs, UI changes, Portal/Agent/WebRTC changes or device-control changes.
- Task 1 uses TDD to add one behavior-neutral, initially unused Kotlin contract object containing the exact legacy constants, scripts and pure parsers. Task 2 records a second genuine source-contract RED before integrating production Kotlin.
- Every task uses a fresh implementation subagent with model `gpt-5.6-sol` explicitly selected. Only one implementation subagent may write the shared worktree at a time.
- Each task produces a brief, base, logs, report and review package under `.superpowers/sdd/`. A fresh independent reviewer separately concludes **Specification compliance** and **Code quality**. Repair and re-review every Critical or Important finding before continuing.
- Maintain `.superpowers/sdd/progress.md`; reconcile it with `git log --oneline 5d06855..HEAD` after compaction.
- Stay offline-only. Do not run ADB, fastboot, install, flash, reboot, erase, uninstall, clear-data, package queries, screenshots or any physical-device script.
- Enforce at least 50 GiB available before Task 1 and at the completion gate:

```bash
available_kib="$(df -Pk ${HOME}/Documents/Smartisax | awk 'NR == 2 { print $4 }')"
test "$available_kib" -ge 52428800
```

## File and Responsibility Map

Production:

- Create `apps/SmartisaxShell/src/com/smartisax/browser/platform/WirelessAdbContract.kt` — exact constants, scripts and pure legacy parsers; added unused in Task 1, consumed in Task 2.
- Create `apps/SmartisaxShell/src/com/smartisax/browser/platform/RootCommandExecutor.kt` — `RootCommandExecutor` contract and `/system/bin/kp` implementation.
- Create `apps/SmartisaxShell/src/com/smartisax/browser/platform/SettingsGateway.kt` — only `adb_wifi_enabled` reads/writes.
- Create `apps/SmartisaxShell/src/com/smartisax/browser/platform/AdbBinderGateway.kt` — only raw ADB Binder lookup and transact/Parcel ordering.
- Create `apps/SmartisaxShell/src/com/smartisax/browser/platform/WirelessNetworkGateway.kt` — `wlan0` IPv4 and `WifiManager` BSSID lookup/filtering.
- Create `apps/SmartisaxShell/src/com/smartisax/browser/controls/WirelessAdbController.kt` — privileged-first status/actions, root fallback, parsing and typed state.
- Modify `apps/SmartisaxShell/src/com/smartisax/browser/ShellBridge.java` — construct the controller and delegate only its three Wireless ADB JS methods; retain Quick Controls' Java root helper.

Tests and gates:

- Create `apps/SmartisaxShell/test/com/smartisax/browser/platform/WirelessAdbContractTest.kt` — immutable golden characterization of constants, scripts and parser behavior.
- Create `apps/SmartisaxShell/test/com/smartisax/browser/platform/RootCommandExecutorTest.kt` — success, nonzero and exception behavior with a harmless local executable; no `/system/bin/kp` invocation.
- Create `apps/SmartisaxShell/test/com/smartisax/browser/platform/AdbBinderGatewayTest.kt` — raw Binder service, transaction, Parcel payload/flags and recycling contract.
- Create `apps/SmartisaxShell/test/com/smartisax/browser/controls/WirelessAdbControllerTest.kt` — fake-gateway call order, fallback, parsing and JSON parity.
- Create `tests/test_r2_smartisax_wireless_adb_migration.py` — source boundary, private transaction and ShellBridge delegation contract.
- Modify `tests/test_r2_smartisax_kotlin_migration_baseline.py` — exact Java/Kotlin source counts and hashes after migration.
- Modify `tools/r2-agent0-offline-tests.py` — locate Wireless ADB contracts in Kotlin while retaining static ROM assertions.

## Execution and Review Loop

For each task, use `task-brief`, record the exact base, retain named RED/GREEN logs, write a report, then run `review-package BASE HEAD`. The reviewer receives the brief, report and package paths. All repairs are non-amended commits by the same implementer and receive a fresh package and re-review.

---

### Task 1: Freeze the Wireless ADB constants and pure parsing contract

**Files:**

- Create: `apps/SmartisaxShell/src/com/smartisax/browser/platform/WirelessAdbContract.kt`
- Create: `apps/SmartisaxShell/test/com/smartisax/browser/platform/WirelessAdbContractTest.kt`

**Interfaces:**

- Consumes: the literal constants, scripts, `valueFor` and `parsePort` behavior in `ShellBridge.java` at `5d06855`.
- Produces: `WirelessAdbContract`, a behavior-neutral and initially unused Kotlin source of truth that Task 2 consumes without changing the golden test.

- [ ] **Step 1: Record the base and extract the brief**

```bash
git rev-parse HEAD | tee .superpowers/sdd/wadb-task-1-base.txt
${HOME}/.codex/plugins/cache/openai-curated-remote/superpowers/6.1.1/skills/subagent-driven-development/scripts/task-brief \
  docs/superpowers/plans/2026-07-22-smartisax-kotlin-wireless-adb-platform.md 1 \
  .superpowers/sdd/wadb-task-1-brief.md
```

- [ ] **Step 2: Write the golden contract test and observe RED**

Create `WirelessAdbContractTest.kt` in package `com.smartisax.browser.platform`. Assert the exact descriptor, service name, sentinel, setting key, transaction codes, all three complete scripts, first-match parsing, and port parsing:

```kotlin
@Test fun privateConstantsAndParsersStayExact() {
    assertEquals("android.debug.IAdbManager", WirelessAdbContract.ADB_DESCRIPTOR)
    assertEquals("adb", WirelessAdbContract.ADB_SERVICE)
    assertEquals("adb_wifi_enabled", WirelessAdbContract.SETTING_KEY)
    assertEquals("__smartisax_current_wifi__", WirelessAdbContract.CURRENT_WIFI_BSSID_SENTINEL)
    assertEquals(4, WirelessAdbContract.ADB_ALLOW_WIRELESS_DEBUGGING)
    assertEquals(5, WirelessAdbContract.ADB_DENY_WIRELESS_DEBUGGING)
    assertEquals(10, WirelessAdbContract.ADB_GET_WIRELESS_PORT)
    assertEquals("first", WirelessAdbContract.valueFor("x=1\nk= first \nk=second", "k"))
    assertEquals("", WirelessAdbContract.valueFor("prefix-k=no", "k"))
    assertEquals(0, WirelessAdbContract.parsePort("Result: Parcel(00000000 000090eb   '........')"))
    assertEquals(37099, WirelessAdbContract.parsePort("Parcel(000090eb)"))
    assertEquals(0, WirelessAdbContract.parsePort("Parcel(0000zzzz)"))
}
```

The expected strings in this test are copied verbatim from `ShellBridge.java`; do not construct them from smaller fragments. Run the focused test before creating production:

```bash
export JAVA_HOME=/opt/homebrew/opt/openjdk@21
export ANDROID_SDK_ROOT="$PWD/third_party/android-sdk"
./gradlew --no-daemon :apps:SmartisaxShell:testDebugUnitTest \
  --tests com.smartisax.browser.platform.WirelessAdbContractTest \
  | tee .superpowers/sdd/wadb-task-1-red.log
```

Expected RED: unresolved reference to `WirelessAdbContract`.

- [ ] **Step 3: Add the behavior-neutral contract object and run GREEN**

Create `WirelessAdbContract.kt` with `internal object WirelessAdbContract`. Use `const val` for service/descriptor/sentinel/key/transaction codes and complete scripts. Implement `valueFor` by scanning lines in order and applying legacy `<= U+0020` edge trim; implement `parsePort` with the first `Regex("0000([0-9a-fA-F]{4})").find(raw)` match across the complete raw String and base-16 conversion returning zero on no match or invalid input. Do not skip a leading Parcel status word: legacy Java therefore returns `0` for `Parcel(00000000 000090eb...)` and `37099` for `Parcel(000090eb)`.

The object must contain these exact script values (Kotlin escaping may change only source spelling, not runtime bytes):

```text
STATUS_SCRIPT=echo enabled=$(settings get global adb_wifi_enabled 2>/dev/null); echo ip=$(ip -o -4 addr show wlan0 2>/dev/null | awk '{print $4}' | cut -d/ -f1 | head -n1); echo bssid=$(cmd wifi status 2>/dev/null | sed -n 's/.*BSSID: \([^,]*\).*/\1/p' | head -n1); echo raw=$(service call adb 10 2>/dev/null)
ENABLE_SCRIPT=bssid=$(cmd wifi status 2>/dev/null | sed -n 's/.*BSSID: \([^,]*\).*/\1/p' | head -n1); if [ -z "$bssid" ]; then echo error=no_wifi_bssid; exit 2; fi; service call adb 4 i32 1 s16 "$bssid" >/dev/null; settings put global adb_wifi_enabled 1; sleep 3; echo enabled_bssid=$bssid
DISABLE_SCRIPT=service call adb 5 >/dev/null 2>&1 || true; settings put global adb_wifi_enabled 0; sleep 1; echo disabled=1
BSSID_SCRIPT=cmd wifi status 2>/dev/null | sed -n 's/.*BSSID: \([^,]*\).*/bssid=\1/p' | head -n1
```

`WirelessAdbContractTest` compares each complete runtime String to the corresponding literal above.

- [ ] **Step 4: Run the characterization gate**

```bash
export JAVA_HOME=/opt/homebrew/opt/openjdk@21
export ANDROID_SDK_ROOT="$PWD/third_party/android-sdk"
./gradlew --no-daemon :apps:SmartisaxShell:testDebugUnitTest \
  --tests com.smartisax.browser.platform.WirelessAdbContractTest \
  --tests com.smartisax.browser.ShellBridgeCompatibilityTest \
  --tests com.smartisax.browser.controls.ShellJsonAdapterTest \
  | tee .superpowers/sdd/wadb-task-1-characterization.log
git diff --check
```

Expected: all named tests pass; `ShellBridge.java` is byte-identical to the task base and the new contract object has no call site.

- [ ] **Step 5: Commit and report**

```bash
git add \
  apps/SmartisaxShell/src/com/smartisax/browser/platform/WirelessAdbContract.kt \
  apps/SmartisaxShell/test/com/smartisax/browser/platform/WirelessAdbContractTest.kt
git commit -m "test(shell): characterize wireless adb contract"
```

Write `.superpowers/sdd/wadb-task-1-report.md` with base/head, changed files, exact test counts/output, production-diff check and explicit no-device statement. Generate the review package from the recorded base. Do not start Task 2 until both review verdicts are APPROVED and all Critical/Important findings are repaired and re-reviewed.

---

### Task 2: Extract Kotlin platform gateways and Wireless ADB controller

**Files:**

- Create: `apps/SmartisaxShell/src/com/smartisax/browser/platform/RootCommandExecutor.kt`
- Create: `apps/SmartisaxShell/src/com/smartisax/browser/platform/SettingsGateway.kt`
- Create: `apps/SmartisaxShell/src/com/smartisax/browser/platform/AdbBinderGateway.kt`
- Create: `apps/SmartisaxShell/src/com/smartisax/browser/platform/WirelessNetworkGateway.kt`
- Create: `apps/SmartisaxShell/src/com/smartisax/browser/controls/WirelessAdbController.kt`
- Modify: `apps/SmartisaxShell/src/com/smartisax/browser/ShellBridge.java`
- Create: `apps/SmartisaxShell/test/com/smartisax/browser/platform/RootCommandExecutorTest.kt`
- Create: `apps/SmartisaxShell/test/com/smartisax/browser/platform/AdbBinderGatewayTest.kt`
- Create: `apps/SmartisaxShell/test/com/smartisax/browser/controls/WirelessAdbControllerTest.kt`
- Create: `tests/test_r2_smartisax_wireless_adb_migration.py`
- Modify: `tests/test_r2_smartisax_kotlin_migration_baseline.py`
- Modify: `tools/r2-agent0-offline-tests.py`

**Interfaces:**

- `RootCommandExecutor.execute(script: String): ControlAction` returns backend `root` and exact exit/output semantics.
- `WirelessAdbContract` from Task 1 supplies all service/descriptor/key/sentinel/transaction/script/parser values; Task 2 does not duplicate them.
- `SettingsGateway.isWirelessAdbEnabled(): Boolean` and `setWirelessAdbEnabled(enabled: Boolean)` wrap only `Settings.Global`.
- `AdbBinderGateway.wirelessPort(): Int`, `allowWirelessDebugging(alwaysAllow: Boolean, bssid: String)`, and `denyWirelessDebugging()` preserve raw Binder details.
- `WirelessNetworkGateway.wlanIpv4(): String` and `currentBssid(): String` preserve lookup/filtering.
- `WirelessAdbController.status(): WirelessAdbState`, `enable(): WirelessAdbState`, and `disable(): WirelessAdbState` return typed states; `ShellBridge` serializes them through `ShellJsonAdapter.wirelessAdb`.

- [ ] **Step 1: Record base/brief and write source-contract RED**

```bash
git rev-parse HEAD | tee .superpowers/sdd/wadb-task-2-base.txt
${HOME}/.codex/plugins/cache/openai-curated-remote/superpowers/6.1.1/skills/subagent-driven-development/scripts/task-brief \
  docs/superpowers/plans/2026-07-22-smartisax-kotlin-wireless-adb-platform.md 2 \
  .superpowers/sdd/wadb-task-2-brief.md
```

Create `tests/test_r2_smartisax_wireless_adb_migration.py`. It must assert that all five Kotlin production files exist, `ShellBridge.java` contains one `WirelessAdbController` field and delegates the three JS methods, the controller uses `ShellJsonAdapter`, the platform files retain `adb_wifi_enabled`, service `adb`, descriptor, transaction codes `4/5/10`, sentinel, `/system/bin/kp`, and the three exact shell fragments. It must also assert `ShellBridge.java` no longer owns the Wireless ADB constants, status/action methods or parsers while its unrelated Quick Controls `runRootAction` remains.

Run before production changes:

```bash
python3 -m unittest tests.test_r2_smartisax_wireless_adb_migration -v \
  | tee .superpowers/sdd/wadb-task-2-red.log
```

Expected RED: missing Kotlin production files and non-delegating `ShellBridge.java`.

- [ ] **Step 2: Write controller tests and verify RED**

Use fakes recording ordered calls. Required cases:

```kotlin
@Test fun enableUsesPrivilegedOrderThenRequeriesStatus()
@Test fun enableFailureUsesExactRootFallbackAndComposesActionLog()
@Test fun disableUsesPrivilegedOrderThenRequeriesStatus()
@Test fun privilegedStatusFailureDiscardsPartialValuesAndUsesRootStatus()
@Test fun statusParsesFirstValuesAndOnlyFourHexDigitsAfter0000()
@Test fun enablePassesCurrentWifiSentinelDirectlyToPrivilegedBinder()
@Test fun statusBssidPlaceholderFallsBackToRootLookup()
@Test fun jsonParityKeepsNullEmptyAndTrimmedFields()
```

The enable test must assert `allowWirelessDebugging(true, "__smartisax_current_wifi__")`; it must not replace the sentinel with the BSSID returned by the network gateway. The separate status test drives null, empty and `REDACTED_WIFI_MAC` `WifiManager` results and proves only status lookup uses the root BSSID script. The fake sleeper records `3000L` and `1000L` without real waiting. Fallback tests compare complete script strings and exact composed output.

Create `AdbBinderGatewayTest.kt` with an injected `AdbServiceLookup` and a recording `Binder`/Parcel seam. It must prove service name `adb`; descriptor `android.debug.IAdbManager`; transaction codes `4`, `5`, `10`; flags `0`; allow payload order token, integer `1`, sentinel String; ignored `transact=false`; `reply.readException()`/port integer reading; and data/reply recycling from `finally` for success and exception. If direct Android `Parcel` recycle state is not observable under Robolectric, use an internal `ParcelHandle` factory whose production implementation wraps `Parcel.obtain()` and whose test implementation records `recycle()`; do not weaken this to a source-only assertion.

Run both missing-production suites before implementation:

```bash
export JAVA_HOME=/opt/homebrew/opt/openjdk@21
export ANDROID_SDK_ROOT="$PWD/third_party/android-sdk"
./gradlew --no-daemon :apps:SmartisaxShell:testDebugUnitTest \
  --tests com.smartisax.browser.controls.WirelessAdbControllerTest \
  --tests com.smartisax.browser.platform.AdbBinderGatewayTest \
  --tests com.smartisax.browser.platform.RootCommandExecutorTest \
  | tee .superpowers/sdd/wadb-task-2-controller-red.log
```

Expected RED: unresolved controller/gateway/root-executor references. This failure is required in addition to the Python source-contract RED.

- [ ] **Step 3: Implement the minimal Kotlin boundary**

Use the following shapes; keep implementations internal and Android-specific:

```kotlin
internal fun interface RootCommandExecutor {
    fun execute(script: String): ControlAction
}

internal class KpRootCommandExecutor(
    private val executable: String = "/system/bin/kp",
    private val timeoutSeconds: Long = 10,
) : RootCommandExecutor

internal interface SettingsGateway {
    fun isWirelessAdbEnabled(): Boolean
    fun setWirelessAdbEnabled(enabled: Boolean)
}

internal interface AdbBinderGateway {
    fun wirelessPort(): Int
    fun allowWirelessDebugging(alwaysAllow: Boolean, bssid: String)
    fun denyWirelessDebugging()
}

internal interface WirelessNetworkGateway {
    fun wlanIpv4(): String
    fun currentBssid(): String
}

class WirelessAdbController internal constructor(
    private val settings: SettingsGateway,
    private val adb: AdbBinderGateway,
    private val network: WirelessNetworkGateway,
    private val root: RootCommandExecutor,
    private val sleeper: (Long) -> Unit = { Thread.sleep(it) },
) {
    fun status(): WirelessAdbState
    fun enable(): WirelessAdbState
    fun disable(): WirelessAdbState

    companion object {
        @JvmStatic fun create(context: android.content.Context): WirelessAdbController
    }
}
```

The controller class and its three state methods are Java-visible; only its constructor and injected gateway types stay internal. The `@JvmStatic` factory must use `context.applicationContext`. `ShellBridge.java` itself is the compile-time Java call-site assertion: the focused Gradle GREEN must compile the exact `WirelessAdbController.create(context)` and instance method calls without reflection. `KpRootCommandExecutor` mirrors the current `ProcessBuilder(...).redirectErrorStream(true)`, wait/read/destroy and exception behavior; tests use a harmless test executable and never invoke `/system/bin/kp`.

In `ShellBridge` retain annotations and signatures exactly:

```java
@JavascriptInterface public String getWirelessAdbStatus() {
    return ShellJsonAdapter.wirelessAdb(wirelessAdbController.status());
}
@JavascriptInterface public String enableWirelessAdb() {
    return ShellJsonAdapter.wirelessAdb(wirelessAdbController.enable());
}
@JavascriptInterface public String disableWirelessAdb() {
    return ShellJsonAdapter.wirelessAdb(wirelessAdbController.disable());
}
```

Do not alter any other JS method. Remove only Wireless ADB-specific imports/constants/helpers/status types from Java; retain `runRootAction` and its dependencies for Quick Controls.

- [ ] **Step 4: Run GREEN and focused compatibility gates**

```bash
export JAVA_HOME=/opt/homebrew/opt/openjdk@21
export ANDROID_SDK_ROOT="$PWD/third_party/android-sdk"
./gradlew --no-daemon :apps:SmartisaxShell:testDebugUnitTest \
  --tests com.smartisax.browser.platform.RootCommandExecutorTest \
  --tests com.smartisax.browser.platform.AdbBinderGatewayTest \
  --tests com.smartisax.browser.controls.WirelessAdbControllerTest \
  --tests com.smartisax.browser.platform.WirelessAdbContractTest \
  --tests com.smartisax.browser.ShellBridgeCompatibilityTest \
  --tests com.smartisax.browser.controls.ShellJsonAdapterTest \
  | tee .superpowers/sdd/wadb-task-2-green.log
python3 -m unittest \
  tests.test_r2_smartisax_wireless_adb_migration \
  tests.test_r2_smartisax_kotlin_migration_baseline \
  tests.test_r2_smartisax_platform_controls_migration -v \
  | tee .superpowers/sdd/wadb-task-2-python.log
./gradlew --no-daemon :apps:SmartisaxShell:lintDebug
git diff --check
```

Expected: focused tests and Python contracts pass; 18 JS methods remain exact; lint has no active error.

- [ ] **Step 5: Commit and report**

```bash
git add \
  apps/SmartisaxShell/src/com/smartisax/browser/ShellBridge.java \
  apps/SmartisaxShell/src/com/smartisax/browser/controls/WirelessAdbController.kt \
  apps/SmartisaxShell/src/com/smartisax/browser/platform \
  apps/SmartisaxShell/test/com/smartisax/browser/controls/WirelessAdbControllerTest.kt \
  apps/SmartisaxShell/test/com/smartisax/browser/platform/RootCommandExecutorTest.kt \
  apps/SmartisaxShell/test/com/smartisax/browser/platform/AdbBinderGatewayTest.kt \
  tests/test_r2_smartisax_wireless_adb_migration.py \
  tests/test_r2_smartisax_kotlin_migration_baseline.py \
  tools/r2-agent0-offline-tests.py
git commit -m "refactor(shell): migrate wireless adb platform to Kotlin"
```

Write `.superpowers/sdd/wadb-task-2-report.md` including both genuine RED logs, GREEN, changed-file scope, exact `13 Java / 10 Kotlin` source counts, limitations and no-device statement. Generate the review package from Task 2's recorded base and require both verdicts before the slice gate.

---

## Slice Completion Gate

After Task 2 is review-approved, run from the committed tree:

```bash
export JAVA_HOME=/opt/homebrew/opt/openjdk@21
export ANDROID_SDK_ROOT="$PWD/third_party/android-sdk"
export AAPT2="$PWD/third_party/android-build-tools/build-tools_r35.0.1_macosx/android-15/aapt2"
python3 -m unittest discover -s tests -p 'test_r2_smartisax*.py' -v
./gradlew --no-daemon :apps:SmartisaxShell:testDebugUnitTest
./gradlew --no-daemon :apps:SmartisaxShell:lintDebug
tools/r2-build-smartisax-shell.sh
python3 tools/r2-agent0-offline-tests.py
python3 tools/r2-verify-smartisax-apk.py hard-rom/build/apk/SmartisaxShell.apk --aapt2 "$AAPT2"
python3 tools/r2-compare-smartisax-manifests.py \
  hard-rom/build/apk/SmartisaxShell-legacy.apk \
  hard-rom/build/apk/SmartisaxShell.apk --aapt2 "$AAPT2"
unzip -Z1 hard-rom/build/apk/SmartisaxShell.apk \
  | sed -n 's#^lib/\([^/]*\)/.*#\1#p' | sort -u \
  | diff -u <(printf '%s\n' arm64-v8a armeabi-v7a x86 x86_64) -
git diff --check 5d06855..HEAD
git status --short --branch
test "$(find apps/SmartisaxShell/src/com/smartisax/browser -name '*.java' | wc -l | tr -d ' ')" = 13
test "$(find apps/SmartisaxShell/src/com/smartisax/browser -name '*.kt' | wc -l | tr -d ' ')" = 10
test -z "$(git status --porcelain)"
available_kib="$(df -Pk ${HOME}/Documents/Smartisax | awk 'NR == 2 { print $4 }')"
test "$available_kib" -ge 52428800
```

Record APK hash, build-manifest hash, exact ABI set, Java/Kotlin source counts, test totals, clean status and explicit no-device statement in `.superpowers/sdd/wireless-adb-full-slice-verification.md`.

Generate one full-slice review package for `5d06855..HEAD`. A fresh most-capable reviewer must separately approve **Specification compliance** and **Code quality** with no open Critical/Important findings. Do not use `finishing-a-development-branch`: this branch continues next with `smartisax-kotlin-quick-controls`, then Theme/Heading and Input/Screen/Bridge. Do not flash or start device preflight in this slice.
