# Smartisax Kotlin Platform Controls Implementation Plan

> **For agentic workers:** REQUIRED SUB-SKILL: Use superpowers:subagent-driven-development to implement this plan task-by-task. Steps use checkbox (`- [ ]`) syntax for tracking.

**Goal:** Lock the Web bridge compatibility surface and establish the typed platform-control/legacy-JSON contracts that later migration slices will consume.

**Architecture:** This is the first independently executable contract slice of `smartisax-kotlin-platform-controls`: lock the current 18-method/two-lifecycle bridge ABI and add immutable control state plus a deterministic legacy JSON adapter. It deliberately leaves Agent models, Android services, private Binder/root/settings code and the 1,754-line Java bridge unchanged; each migration subsystem gets a smaller follow-on plan written against this slice's tested contracts.

**Tech Stack:** Gradle 8.13, AGP 8.13.2, Kotlin 2.3.21, JDK 21, compileSdk 35, minSdk/targetSdk 30, Android Views, Robolectric, JUnit 4, `org.json`, Python unittest, Bun, WebRTC AAR 125.6422.07.

## Global Constraints

- Work only in `${HOME}/Documents/Smartisax/.worktrees/smartisax-kotlin-platform-controls` on `codex/kotlin-platform-controls`.
- Base commit is `4f565fac5d4d1912d6ecd1831352931a528a4d08`; `main` and `origin/main` must remain untouched during implementation.
- Approved design: `docs/superpowers/specs/2026-07-21-smartisax-kotlin-native-dock-design.md`.
- Phase 1 foundation: `docs/superpowers/plans/2026-07-21-smartisax-kotlin-build-foundation.md`.
- Keep package `com.smartisax.browser`, versionName `0.7.19`, versionCode `70`, minSdk/targetSdk `30`, the existing manifest, signing identity, WebRTC AAR and four packaged ABIs unchanged.
- Preserve all 18 `SmartisaxNative` JavaScript method names, parameters, `String` return types, `@JavascriptInterface` annotations, and JSON field semantics.
- Keep the current Web Dock and `apps/SmartisaxShell/assets-src/shell.ts` behavior unchanged. Native Views, `BottomSheetBehavior`, map-only WebView, localization and Web Dock deletion belong to `smartisax-native-dock-map-shell`.
- Do not change Portal HTTP, Agent model/action, WebRTC SDP/DataChannel/input, screen-capture, projection or external JSON protocols.
- Preserve existing Thread/Handler/locking/timing behavior. This plan does not introduce coroutine scheduling or change timeout values.
- Keep private Binder transaction codes, root scripts, Smartisan broadcasts/settings keys, notification IDs and fallbacks byte-for-behavior equivalent.
- All device-mutating behavior is tested with fakes or Robolectric shadows. Do not run ADB, fastboot, install, flash, reboot, erase, uninstall, clear-data or any physical-device script.
- Production Java count remains exactly 15; this slice adds Kotlin contract/state files and does not delete or behavior-edit a Java production class.
- Do not migrate or behavior-edit `SmartisaxAgentAction`, `SmartisaxAgentConfig`, `SmartisaxAgentRuntime`, `ShellBridge`, `SmartisaxInputController`, `SmartisaxScreenCapture`, `SmartisaxProjectionCapture`, `DevicePortalService`, `PortalBootReceiver`, `ShellActivity`, `SmartisaxAccessibilityService`, `SmartisaxAgentProviders`, `SmartisaxOneStepController`, `SmartisaxTouchMarker` or `SmartisaxWebRtcRuntime` in this plan.
- Use TDD for every production change: focused RED, minimal GREEN, focused verification, full task gate, then commit.
- Every task uses a fresh implementation subagent with an explicitly selected model. Only one implementation subagent may write the shared worktree at a time.
- Every task produces `.superpowers/sdd/<task>-report.md` and a review package. An independent reviewer must return separate **specification compliance** and **code quality** conclusions. Repair and re-review every Critical or Important finding before the next task.
- Maintain `.superpowers/sdd/progress.md`; after compaction, reconcile it with `git log --oneline 4f565fa..HEAD` before dispatching another task.
- Before dispatching Task 1, and again at the slice completion gate, enforce at least 50 GiB of available space on the Smartisax volume:

```bash
available_kib="$(df -Pk ${HOME}/Documents/Smartisax | awk 'NR == 2 { print $4 }')"
test "$available_kib" -ge 52428800
```

## File and Responsibility Map

Production files created by this slice:

- `apps/SmartisaxShell/src/com/smartisax/browser/controls/ControlModels.kt` — typed action, brightness, quick-toggle, wireless-ADB, theme and heading state.
- `apps/SmartisaxShell/src/com/smartisax/browser/controls/ShellJsonAdapter.kt` — the only platform-control typed-state to legacy JSON compatibility adapter.

Test files created by this plan:

- `apps/SmartisaxShell/test/com/smartisax/browser/ShellBridgeCompatibilityTest.kt`
- `apps/SmartisaxShell/test/com/smartisax/browser/controls/ShellJsonAdapterTest.kt`
- `tests/test_r2_smartisax_platform_controls_migration.py`

## Follow-on Plan Boundaries

After this slice is implemented and independently approved, write and review these plans one at a time against the preceding tested commit:

1. `smartisax-kotlin-agent-action` — same-package Java characterization and complete Action/Provider Kotlin migration.
2. `smartisax-kotlin-agent-config` — SharedPreferences/config behavior and package-private Kotlin migration.
3. `smartisax-kotlin-wireless-adb-platform` — Root executor, settings/ADB Binder gateways and Wireless ADB controller.
4. `smartisax-kotlin-quick-controls` — Brightness, the ordered 20 controls and the dedicated Android/Smartisan platform implementation.
5. `smartisax-kotlin-theme-heading` — Theme and sensor/heading lifecycle.
6. `smartisax-kotlin-input-screen-bridge` — Input and screen-capture language migration, then the minimal Kotlin Web facade.

All six use the same branch/worktree sequentially; the first two complete design Phase 2 before the four platform-control slices begin. `SmartisaxProjectionCapture` stays in the later Portal/projection/WebRTC stage. Do not draft or execute a follow-on implementation from this plan.

## Execution and Review Loop

For each task:

1. The controller writes a task brief with the exact starting commit and only that task's scope.
2. Dispatch one fresh implementation subagent with model `gpt-5.6-sol` explicitly selected and TDD required.
3. Verify the commit and disk diff locally; do not trust the implementation report alone.
4. Generate a review package containing task requirements, commit range, diff, tests and known limits.
5. Dispatch a fresh read-only reviewer. Its report must state `Specification compliance: APPROVED|CHANGES_REQUIRED` and `Code quality: APPROVED|CHANGES_REQUIRED` independently.
6. Return all Critical/Important findings to the same implementer, require a non-amended repair commit, regenerate the package and re-review.
7. Record commits, RED/GREEN evidence, verification and review conclusions in `.superpowers/sdd/progress.md` before continuing.

---

### Task 1: Lock the Kotlin bridge and migration-tool contracts

**Files:**

- Modify: `tools/r2-smartisax-kotlin-migration-baseline.py:9-42`
- Modify: `tests/test_r2_smartisax_kotlin_migration_baseline.py:37-68`
- Create: `tests/test_r2_smartisax_platform_controls_migration.py`
- Create: `apps/SmartisaxShell/test/com/smartisax/browser/ShellBridgeCompatibilityTest.kt`

**Interfaces:**

- Consumes: current Java `ShellBridge` and its exact 18 `@JavascriptInterface` methods.
- Produces: source scanners that accept exactly one of `ShellBridge.java` or `ShellBridge.kt`, plus a compiled JVM contract test reused by the later bridge follow-on plan.

- [ ] **Step 1: Write the failing Kotlin-source scanner test**

Add this test to `tests/test_r2_smartisax_platform_controls_migration.py`:

```python
import importlib.util
import pathlib
import tempfile
import unittest


ROOT = pathlib.Path(__file__).resolve().parents[1]
SCRIPT = ROOT / "tools/r2-smartisax-kotlin-migration-baseline.py"


def load_module():
    spec = importlib.util.spec_from_file_location("smartisax_baseline", SCRIPT)
    module = importlib.util.module_from_spec(spec)
    assert spec.loader is not None
    spec.loader.exec_module(module)
    return module


class SmartisaxPlatformControlsMigrationTest(unittest.TestCase):
    def test_javascript_interface_scanner_accepts_kotlin(self):
        module = load_module()
        source = '''
            @JavascriptInterface
            fun getWirelessAdbStatus(): String = "{}"
            @JavascriptInterface
            fun saveAgentConfig(rawConfig: String): String = rawConfig
        '''
        self.assertEqual(
            module.javascript_interfaces(source),
            ["getWirelessAdbStatus", "saveAgentConfig"],
        )

    def test_javascript_interface_scanner_does_not_hide_duplicates(self):
        module = load_module()
        source = """
            @JavascriptInterface fun getPortalStatus(): String = "{}"
            @JavascriptInterface fun getPortalStatus(raw: String): String = raw
        """
        self.assertEqual(
            module.javascript_interfaces(source),
            ["getPortalStatus", "getPortalStatus"],
        )

    def test_exactly_one_source_accepts_each_language_and_rejects_zero_or_both(self):
        module = load_module()
        with tempfile.TemporaryDirectory() as raw:
            directory = pathlib.Path(raw)
            java = directory / "ShellBridge.java"
            kotlin = directory / "ShellBridge.kt"
            with self.assertRaisesRegex(ValueError, "expected exactly one source"):
                module.exactly_one_source(directory, "ShellBridge")
            java.write_text("final class ShellBridge {}", "utf-8")
            self.assertEqual(java, module.exactly_one_source(directory, "ShellBridge"))
            java.unlink()
            kotlin.write_text("class ShellBridge", "utf-8")
            self.assertEqual(kotlin, module.exactly_one_source(directory, "ShellBridge"))
            java.write_text("final class ShellBridge {}", "utf-8")
            with self.assertRaisesRegex(ValueError, "expected exactly one source"):
                module.exactly_one_source(directory, "ShellBridge")

    def test_baseline_hashes_kotlin_production_sources(self):
        baseline = load_module().collect_baseline(ROOT)
        self.assertIn("kotlin", baseline)
        self.assertGreaterEqual(baseline["kotlin"]["file_count"], 1)
        provider = "apps/SmartisaxShell/src/com/smartisax/browser/SmartisaxAgentProvider.kt"
        self.assertIn(provider, baseline["sha256"])
```

- [ ] **Step 2: Run the focused RED**

Run:

```bash
python3 -m unittest \
  tests.test_r2_smartisax_platform_controls_migration.SmartisaxPlatformControlsMigrationTest -v
```

Expected: `ERROR`/`FAIL` because `javascript_interfaces` and `exactly_one_source` do not exist and the baseline has no `kotlin` section/hash.

- [ ] **Step 3: Make the scanner language-neutral without weakening exact-one-source checks**

Replace `tools/r2-smartisax-kotlin-migration-baseline.py` with this complete implementation:

```python
#!/usr/bin/env python3
import argparse
import hashlib
import json
import pathlib
import re
import xml.etree.ElementTree as ET


ANDROID = "{http://schemas.android.com/apk/res/android}"
JAVA_INTERFACE = re.compile(
    r"@JavascriptInterface\s+public\s+(?:String|void)\s+(\w+)\s*\("
)
KOTLIN_INTERFACE = re.compile(
    r"@JavascriptInterface\s+(?:public\s+)?fun\s+(\w+)\s*\("
)


def javascript_interfaces(source: str) -> list[str]:
    return sorted(JAVA_INTERFACE.findall(source) + KOTLIN_INTERFACE.findall(source))


def exactly_one_source(directory: pathlib.Path, stem: str) -> pathlib.Path:
    candidates = [directory / f"{stem}.java", directory / f"{stem}.kt"]
    existing = [path for path in candidates if path.is_file()]
    if len(existing) != 1:
        raise ValueError(f"expected exactly one source for {stem}, found {existing}")
    return existing[0]


def sha256(path: pathlib.Path) -> str:
    digest = hashlib.sha256()
    with path.open("rb") as stream:
        for chunk in iter(lambda: stream.read(1024 * 1024), b""):
            digest.update(chunk)
    return digest.hexdigest()


def collect_baseline(repo: pathlib.Path) -> dict[str, object]:
    app = repo / "apps/SmartisaxShell"
    source = app / "src"
    manifest_path = app / "AndroidManifest.xml"
    manifest = ET.parse(manifest_path).getroot()
    sdk = manifest.find("uses-sdk")
    if sdk is None:
        raise ValueError("manifest missing uses-sdk")
    java = sorted(source.rglob("*.java"))
    kotlin = sorted(source.rglob("*.kt"))
    bridge_path = exactly_one_source(source / "com/smartisax/browser", "ShellBridge")
    bridge = bridge_path.read_text("utf-8")
    inputs = [
        manifest_path,
        app / "assets-src/shell.ts",
        app / "assets/shell/index.html",
        app / "assets/shell/shell.css",
        *java,
        *kotlin,
    ]
    return {
        "manifest": {
            "package": manifest.attrib["package"],
            "version_name": manifest.attrib[ANDROID + "versionName"],
            "version_code": int(manifest.attrib[ANDROID + "versionCode"]),
            "min_sdk": int(sdk.attrib[ANDROID + "minSdkVersion"]),
            "target_sdk": int(sdk.attrib[ANDROID + "targetSdkVersion"]),
        },
        "java": {
            "file_count": len(java),
            "line_count": sum(len(path.read_text("utf-8").splitlines()) for path in java),
        },
        "kotlin": {
            "file_count": len(kotlin),
            "line_count": sum(len(path.read_text("utf-8").splitlines()) for path in kotlin),
        },
        "javascript_interfaces": javascript_interfaces(bridge),
        "sha256": {str(path.relative_to(repo)): sha256(path) for path in inputs},
    }


def main() -> int:
    parser = argparse.ArgumentParser()
    parser.add_argument("--repo", type=pathlib.Path, default=pathlib.Path(__file__).parents[1])
    parser.add_argument("--output", type=pathlib.Path)
    args = parser.parse_args()
    text = json.dumps(collect_baseline(args.repo.resolve()), indent=2, sort_keys=True) + "\n"
    if args.output:
        args.output.parent.mkdir(parents=True, exist_ok=True)
        args.output.write_text(text, "utf-8")
    else:
        print(text, end="")
    return 0


if __name__ == "__main__":
    raise SystemExit(main())
```

This slice does not edit Java production sources, so retain both exact assertions `java.file_count == 15` and `java.line_count == 10306`. Add these Kotlin/source-manifest checks without weakening either Java assertion:

```python
self.assertEqual(baseline["java"]["file_count"], 15)
self.assertEqual(baseline["java"]["line_count"], 10306)
self.assertGreaterEqual(baseline["kotlin"]["file_count"], 1)
self.assertGreater(baseline["kotlin"]["line_count"], 0)
production = sorted(
    path.relative_to(ROOT).as_posix()
    for suffix in ("*.java", "*.kt")
    for path in (ROOT / "apps/SmartisaxShell/src").rglob(suffix)
)
self.assertTrue(all(path in baseline["sha256"] for path in production))
```

The exact Java total remains unchanged in this plan. A later follow-on may update it only in the same commit that intentionally converts/deletes a Java production source.

- [ ] **Step 4: Add the compiled compatibility contract**

Create `ShellBridgeCompatibilityTest.kt` with the exact method table:

```kotlin
package com.smartisax.browser

import android.webkit.JavascriptInterface
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.lang.reflect.Modifier

class ShellBridgeCompatibilityTest {
    @Test
    fun bridgeKeepsExactJavascriptContract() {
        val expected: Map<String, Array<Class<*>>> = mapOf(
            "getWirelessAdbStatus" to emptyArray<Class<*>>(),
            "enableWirelessAdb" to emptyArray<Class<*>>(),
            "disableWirelessAdb" to emptyArray<Class<*>>(),
            "getPortalStatus" to emptyArray<Class<*>>(),
            "enablePortal" to emptyArray<Class<*>>(),
            "disablePortal" to emptyArray<Class<*>>(),
            "enablePortalAutoStart" to emptyArray<Class<*>>(),
            "disablePortalAutoStart" to emptyArray<Class<*>>(),
            "getAgentStatus" to emptyArray<Class<*>>(),
            "saveAgentConfig" to arrayOf(String::class.java),
            "startAgent" to arrayOf(String::class.java),
            "stopAgent" to emptyArray<Class<*>>(),
            "getSystemThemeStatus" to emptyArray<Class<*>>(),
            "getHeadingStatus" to emptyArray<Class<*>>(),
            "setSystemThemeMode" to arrayOf(String::class.java),
            "getQuickToggleStatus" to emptyArray<Class<*>>(),
            "toggleQuickControl" to arrayOf(String::class.java),
            "setQuickBrightness" to arrayOf(String::class.java),
        )
        val type = ShellBridge::class.java
        assertTrue(Modifier.isPublic(type.modifiers))
        assertTrue(Modifier.isFinal(type.modifiers))
        val annotated = type.declaredMethods
            .filter { it.isAnnotationPresent(JavascriptInterface::class.java) }
        assertEquals(18, annotated.size)
        assertEquals(18, annotated.map { it.name }.toSet().size)
        val actual = annotated.associateBy { it.name }
        assertEquals(expected.keys, actual.keys)
        expected.forEach { (name, parameters) ->
            val method = type.getDeclaredMethod(name, *parameters)
            assertEquals(String::class.java, method.returnType)
            assertTrue(Modifier.isPublic(method.modifiers))
            assertFalse(Modifier.isStatic(method.modifiers))
        }
        listOf("startHeadingProvider", "stopHeadingProvider").forEach { name ->
            val lifecycle = type.getDeclaredMethod(name)
            assertEquals(Void.TYPE, lifecycle.returnType)
            assertTrue(Modifier.isPublic(lifecycle.modifiers))
            assertFalse(Modifier.isStatic(lifecycle.modifiers))
        }
    }
}
```

- [ ] **Step 5: Run focused and baseline GREEN**

Run:

```bash
python3 -m unittest \
  tests.test_r2_smartisax_platform_controls_migration \
  tests.test_r2_smartisax_kotlin_migration_baseline -v
./gradlew --no-daemon :apps:SmartisaxShell:testDebugUnitTest \
  --tests com.smartisax.browser.ShellBridgeCompatibilityTest
git diff --check
```

Expected: Python tests pass, the compiled Java bridge satisfies all 18 signatures, and the diff check is clean.

- [ ] **Step 6: Commit**

```bash
git add \
  tools/r2-smartisax-kotlin-migration-baseline.py \
  tests/test_r2_smartisax_kotlin_migration_baseline.py \
  tests/test_r2_smartisax_platform_controls_migration.py \
  apps/SmartisaxShell/test/com/smartisax/browser/ShellBridgeCompatibilityTest.kt
git commit -m "test(shell): lock platform migration contracts"
```

### Task 2: Introduce typed control state and the exact legacy JSON adapter

**Files:**

- Create: `apps/SmartisaxShell/src/com/smartisax/browser/controls/ControlModels.kt`
- Create: `apps/SmartisaxShell/src/com/smartisax/browser/controls/ShellJsonAdapter.kt`
- Create: `apps/SmartisaxShell/test/com/smartisax/browser/controls/ShellJsonAdapterTest.kt`

**Interfaces:**

- Consumes: JSON shapes currently built at `ShellBridge.java:422-609`, `1349-1434` and `1684-1752`.
- Produces: typed states and deterministic legacy JSON serialization for later controllers/facade.

- [ ] **Step 1: Write golden JSON RED tests**

Create `ShellJsonAdapterTest.kt` with this complete golden test. It covers wireless ADB, quick controls/brightness, theme and heading, including all 20 keys in exact order, absence versus JSON null and the 1,200-character clamp:

```kotlin
package com.smartisax.browser.controls

import org.json.JSONObject
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class ShellJsonAdapterTest {
    private val quickKeys = listOf(
        "wifi", "mobileData", "bluetooth", "location", "autoBrightness",
        "keepScreenOn", "protectEyes", "readingMode", "hotspot", "wirelessTnt",
        "autoRotate", "dnd", "powerSave", "vibrate", "mute", "flashlight",
        "airplane", "recordScreen", "screenshot", "lockScreen",
    )

@Test
fun legacyJsonFieldsNullsOrderAndClampsStayExact() {
    val toggles = quickKeys.map { key ->
        QuickToggleState(
            key = key,
            enabled = false,
            available = key != "flashlight",
            momentary = key == "screenshot" || key == "lockScreen",
            error = if (key == "flashlight") "camera_unavailable" else "",
        )
    }
    val quick = org.json.JSONObject(
        ShellJsonAdapter.quickControls(
            QuickControlsState(
                brightness = BrightnessState(128, automatic = true),
                toggles = toggles,
            ),
        ),
    )
    assertTrue(quick.getBoolean("ok"))
    assertEquals("", quick.getString("actionKey"))
    assertTrue(quick.isNull("actionExit"))
    assertEquals("native-settings", quick.getString("backend"))
    assertEquals("", quick.getString("action"))
    assertEquals(128, quick.getJSONObject("brightness").getInt("level"))
    assertEquals(1, quick.getJSONObject("brightness").getInt("min"))
    assertEquals(255, quick.getJSONObject("brightness").getInt("max"))
    assertTrue(quick.getJSONObject("brightness").getBoolean("auto"))
    val actualKeys = (0 until quick.getJSONArray("toggles").length()).map { index ->
        quick.getJSONArray("toggles").getJSONObject(index).getString("key")
    }
    assertEquals(quickKeys, actualKeys)
    toggles.forEachIndexed { index, expected ->
        val actual = quick.getJSONArray("toggles").getJSONObject(index)
        assertEquals(expected.key, actual.getString("key"))
        assertEquals(expected.enabled, actual.getBoolean("enabled"))
        assertEquals(expected.available, actual.getBoolean("available"))
        assertEquals(expected.momentary, actual.getBoolean("momentary"))
        assertEquals(expected.detail, actual.getString("detail"))
        assertEquals(expected.error, actual.getString("error"))
    }
    assertTrue(quick.getJSONArray("toggles").getJSONObject(18).getBoolean("momentary"))
    assertTrue(quick.getJSONArray("toggles").getJSONObject(19).getBoolean("momentary"))
    val flashlight = quick.getJSONArray("toggles").getJSONObject(15)
    assertEquals("flashlight", flashlight.getString("key"))
    assertFalse(flashlight.getBoolean("enabled"))
    assertFalse(flashlight.getBoolean("available"))
    assertFalse(flashlight.getBoolean("momentary"))
    assertEquals("", flashlight.getString("detail"))
    assertEquals("camera_unavailable", flashlight.getString("error"))

    val wirelessState = WirelessAdbState(
        ok = true,
        backend = "binder",
        enabled = true,
        ip = "192.0.2.10",
        bssid = "aa:bb:cc:dd:ee:ff",
        port = 37099,
        rawPort = "raw",
        statusExit = 0,
        log = " x".repeat(1_300),
    )
    val wireless = org.json.JSONObject(ShellJsonAdapter.wirelessAdb(wirelessState))
    assertTrue(wireless.getBoolean("ok"))
    assertEquals("binder", wireless.getString("backend"))
    assertTrue(wireless.getBoolean("enabled"))
    assertTrue(wireless.getBoolean("active"))
    assertEquals("192.0.2.10", wireless.getString("ip"))
    assertEquals("aa:bb:cc:dd:ee:ff", wireless.getString("bssid"))
    assertEquals(37099, wireless.getInt("port"))
    assertEquals("192.0.2.10:37099", wireless.getString("connect"))
    assertEquals("raw", wireless.getString("rawPort"))
    assertEquals(0, wireless.getInt("statusExit"))
    assertTrue(wireless.isNull("actionExit"))
    assertEquals("", wireless.getString("actionBackend"))
    assertEquals("", wireless.getString("action"))
    assertEquals(1_200, wireless.getString("log").length)
    val wirelessAction = JSONObject(
        ShellJsonAdapter.wirelessAdb(
            wirelessState.copy(action = ControlAction("root", 7, " applied ")),
        ),
    )
    assertEquals(7, wirelessAction.getInt("actionExit"))
    assertEquals("root", wirelessAction.getString("actionBackend"))
    assertEquals("applied", wirelessAction.getString("action"))
    val inactiveWireless = JSONObject(
        ShellJsonAdapter.wirelessAdb(wirelessState.copy(enabled = false)),
    )
    assertFalse(inactiveWireless.getBoolean("active"))
    assertEquals("", inactiveWireless.getString("connect"))

    val heading = org.json.JSONObject(
        ShellJsonAdapter.heading(
            HeadingState(true, true, true, "rotation_vector", 3, 1, 10L, Float.NaN, null),
        ),
    )
    assertTrue(heading.getBoolean("ok"))
    assertTrue(heading.getBoolean("available"))
    assertTrue(heading.getBoolean("active"))
    assertEquals("rotation_vector", heading.getString("source"))
    assertEquals(3, heading.getInt("accuracy"))
    assertEquals(1, heading.getInt("samples"))
    assertEquals(10L, heading.getLong("updatedAtMs"))
    assertTrue(heading.isNull("heading"))
    assertTrue(heading.isNull("rawHeading"))
    assertFalse(heading.has("error"))
    val headingError = JSONObject(
        ShellJsonAdapter.heading(
            HeadingState(false, false, false, "unavailable", 0, 0, 0L, null, null, "missing"),
        ),
    )
    assertEquals("missing", headingError.getString("error"))

    val actionQuick = org.json.JSONObject(
        ShellJsonAdapter.quickControls(
            QuickControlsState(
                brightness = BrightnessState(10, automatic = false),
                toggles = toggles,
                actionKey = "wifi",
                action = ControlAction("root", 2, " failed "),
            ),
        ),
    )
    assertFalse(actionQuick.getBoolean("ok"))
    assertEquals("wifi", actionQuick.getString("actionKey"))
    assertEquals("root", actionQuick.getString("backend"))
    assertEquals(2, actionQuick.getInt("actionExit"))
    assertEquals("failed", actionQuick.getString("action"))

    val themeOk = org.json.JSONObject(
        ShellJsonAdapter.theme(ThemeState(true, "dark", 2, action = "set_system_theme")),
    )
    assertEquals("ui_mode_manager", themeOk.getString("backend"))
    assertTrue(themeOk.getBoolean("ok"))
    assertEquals("dark", themeOk.getString("mode"))
    assertEquals(2, themeOk.getInt("nightMode"))
    assertEquals("set_system_theme", themeOk.getString("action"))
    assertFalse(themeOk.has("error"))
    val themeError = org.json.JSONObject(
        ShellJsonAdapter.theme(ThemeState(false, "light", -1, error = "missing")),
    )
    assertEquals("missing", themeError.getString("error"))
    assertFalse(themeError.getBoolean("ok"))
    assertEquals("light", themeError.getString("mode"))
    assertEquals(-1, themeError.getInt("nightMode"))
    assertFalse(themeError.has("action"))

    assertEquals("", ShellJsonAdapter.trimForUi(null))
    assertEquals("trimmed", ShellJsonAdapter.trimForUi("  trimmed  "))
    assertEquals(1_200, ShellJsonAdapter.trimForUi("x".repeat(1_201)).length)
}
}
```

Run:

```bash
./gradlew --no-daemon :apps:SmartisaxShell:testDebugUnitTest \
  --tests com.smartisax.browser.controls.ShellJsonAdapterTest
```

Expected: compilation fails because the state and adapter types do not exist.

- [ ] **Step 2: Add immutable typed state**

Create these exact public model shapes in `ControlModels.kt`:

```kotlin
package com.smartisax.browser.controls

data class ControlAction(
    val backend: String,
    val exitCode: Int,
    val output: String,
)

data class BrightnessState(
    val level: Int,
    val min: Int = 1,
    val max: Int = 255,
    val automatic: Boolean,
)

data class QuickToggleState(
    val key: String,
    val enabled: Boolean,
    val available: Boolean,
    val momentary: Boolean,
    val detail: String = "",
    val error: String = "",
)

data class QuickControlsState(
    val brightness: BrightnessState,
    val toggles: List<QuickToggleState>,
    val actionKey: String = "",
    val action: ControlAction? = null,
)

data class WirelessAdbState(
    val ok: Boolean,
    val backend: String,
    val enabled: Boolean,
    val ip: String,
    val bssid: String,
    val port: Int,
    val rawPort: String,
    val statusExit: Int,
    val log: String,
    val action: ControlAction? = null,
) {
    val active: Boolean get() = enabled && port > 0 && ip.isNotEmpty()
}

data class ThemeState(
    val ok: Boolean,
    val mode: String,
    val nightMode: Int,
    val action: String = "",
    val error: String = "",
)

data class HeadingState(
    val ok: Boolean,
    val available: Boolean,
    val active: Boolean,
    val source: String,
    val accuracy: Int,
    val samples: Int,
    val updatedAtMs: Long,
    val heading: Float?,
    val rawHeading: Float?,
    val error: String = "",
)
```

- [ ] **Step 3: Implement the compatibility adapter**

`ShellJsonAdapter` exposes:

```kotlin
object ShellJsonAdapter {
    @JvmStatic
    fun wirelessAdb(state: WirelessAdbState): String = org.json.JSONObject()
        .put("ok", state.ok)
        .put("backend", state.backend)
        .put("enabled", state.enabled)
        .put("active", state.active)
        .put("ip", state.ip)
        .put("bssid", state.bssid)
        .put("port", state.port)
        .put("connect", if (state.active) "${state.ip}:${state.port}" else "")
        .put("rawPort", state.rawPort)
        .put("statusExit", state.statusExit)
        .put("actionExit", state.action?.exitCode ?: org.json.JSONObject.NULL)
        .put("actionBackend", state.action?.backend ?: "")
        .put("action", trimForUi(state.action?.output))
        .put("log", trimForUi(state.log))
        .toString()

    @JvmStatic
    fun quickControls(state: QuickControlsState): String {
        val toggles = org.json.JSONArray()
        state.toggles.forEach { toggle ->
            toggles.put(
                org.json.JSONObject()
                    .put("key", toggle.key)
                    .put("enabled", toggle.enabled)
                    .put("available", toggle.available)
                    .put("momentary", toggle.momentary)
                    .put("detail", toggle.detail)
                    .put("error", toggle.error),
            )
        }
        val brightness = org.json.JSONObject()
            .put("level", state.brightness.level)
            .put("min", state.brightness.min)
            .put("max", state.brightness.max)
            .put("auto", state.brightness.automatic)
        return org.json.JSONObject()
            .put("ok", state.action == null || state.action.exitCode == 0)
            .put("actionKey", state.actionKey)
            .put("backend", state.action?.backend ?: "native-settings")
            .put("actionExit", state.action?.exitCode ?: org.json.JSONObject.NULL)
            .put("action", trimForUi(state.action?.output))
            .put("brightness", brightness)
            .put("toggles", toggles)
            .toString()
    }

    @JvmStatic
    fun theme(state: ThemeState): String {
        val json = org.json.JSONObject()
            .put("ok", state.ok)
            .put("backend", "ui_mode_manager")
            .put("mode", state.mode)
            .put("nightMode", state.nightMode)
        if (state.ok) json.put("action", state.action) else json.put("error", state.error)
        return json.toString()
    }

    @JvmStatic
    fun heading(state: HeadingState): String {
        val json = org.json.JSONObject()
            .put("ok", state.ok)
            .put("available", state.available)
            .put("active", state.active)
            .put("source", state.source)
            .put("accuracy", state.accuracy)
            .put("samples", state.samples)
            .put("updatedAtMs", state.updatedAtMs)
            .put("heading", state.heading?.takeIf { it.isFinite() } ?: org.json.JSONObject.NULL)
            .put("rawHeading", state.rawHeading?.takeIf { it.isFinite() } ?: org.json.JSONObject.NULL)
        if (state.error.isNotEmpty()) json.put("error", state.error)
        return json.toString()
    }

    @JvmStatic
    fun trimForUi(value: String?): String {
        val trimmed = value?.trim().orEmpty()
        return if (trimmed.length <= 1_200) trimmed else trimmed.substring(0, 1_200)
    }
}
```

The `@JvmStatic` methods keep the later transitional Java-bridge follow-ons callable. Implement the adapter with this complete mapping; do not add model property names that are absent from the legacy JSON:

| Method | Required JSON fields and derivation |
| --- | --- |
| `wirelessAdb` | `ok`, `backend`, `enabled`, computed `active`, `ip`, `bssid`, `port`, computed `connect` (`ip:port` only when active), `rawPort`, `statusExit`, nullable `actionExit`, `actionBackend`, trimmed `action`, trimmed `log` |
| `quickControls` | `ok` (`action == null || exitCode == 0`), `actionKey`, `backend` (default `native-settings`), nullable `actionExit`, trimmed `action`, `brightness`, `toggles` |
| quick brightness object | `level`, `min`, `max`, and legacy key `auto` from `BrightnessState.automatic` |
| each quick toggle | `key`, `enabled`, `available`, `momentary`, `detail`, `error`, preserving list order |
| `theme` | `ok`, constant `backend=ui_mode_manager`, `mode`, `nightMode`, then `action` only when ok or `error` only when not ok |
| `heading` | `ok`, `available`, `active`, `source`, `accuracy`, `samples`, `updatedAtMs`, nullable `heading`, nullable `rawHeading`, and `error` only when non-empty |
| `trimForUi` | null becomes empty, surrounding whitespace is trimmed, values of at most 1,200 characters are unchanged, longer values use the first 1,200 characters |

Golden tests assert every field in this table, including absence versus JSON null. The implementation uses only `JSONObject`/`JSONArray` and the typed state; it does not read Android services.

- [ ] **Step 4: Run GREEN and full unit/lint gate**

```bash
./gradlew --no-daemon :apps:SmartisaxShell:testDebugUnitTest \
  --tests com.smartisax.browser.controls.ShellJsonAdapterTest
./gradlew --no-daemon :apps:SmartisaxShell:testDebugUnitTest \
  :apps:SmartisaxShell:lintDebug
python3 -m unittest \
  tests.test_r2_smartisax_kotlin_migration_baseline \
  tests.test_r2_smartisax_platform_controls_migration -v
git diff --check
```

- [ ] **Step 5: Commit**

```bash
git add \
  apps/SmartisaxShell/src/com/smartisax/browser/controls/ControlModels.kt \
  apps/SmartisaxShell/src/com/smartisax/browser/controls/ShellJsonAdapter.kt \
  apps/SmartisaxShell/test/com/smartisax/browser/controls/ShellJsonAdapterTest.kt
git commit -m "refactor(shell): add typed platform control state"
```

---

## Slice Completion Gate

After Task 2 is committed, run the complete contract-foundation gate from the committed tree:

```bash
export JAVA_HOME=/opt/homebrew/opt/openjdk@21
export ANDROID_SDK_ROOT="$PWD/third_party/android-sdk"
export AAPT2="$PWD/third_party/android-build-tools/build-tools_r35.0.1_macosx/android-15/aapt2"
python3 -m unittest \
  tests.test_r2_smartisax_kotlin_migration_baseline \
  tests.test_r2_smartisax_platform_controls_migration \
  tests.test_r2_verify_smartisax_apk \
  tests.test_r2_compare_smartisax_manifests \
  tests.test_r2_smartisax_build_manifest -v
./gradlew --no-daemon :apps:SmartisaxShell:testDebugUnitTest
./gradlew --no-daemon :apps:SmartisaxShell:lintDebug
tools/r2-build-smartisax-shell.sh
python3 tools/r2-agent0-offline-tests.py
python3 tools/r2-verify-smartisax-apk.py \
  hard-rom/build/apk/SmartisaxShell.apk \
  --aapt2 "$AAPT2"
python3 tools/r2-compare-smartisax-manifests.py \
  hard-rom/build/apk/SmartisaxShell-legacy.apk \
  hard-rom/build/apk/SmartisaxShell.apk \
  --aapt2 "$AAPT2"
test "$(find apps/SmartisaxShell/src/com/smartisax/browser -maxdepth 1 -name '*.java' | wc -l | tr -d ' ')" = 15
git diff --check 4f565fa..HEAD
git status --short --branch
available_kib="$(df -Pk ${HOME}/Documents/Smartisax | awk 'NR == 2 { print $4 }')"
test "$available_kib" -ge 52428800
df -Pk ${HOME}/Documents/Smartisax
```

Expected:

- all Python and JVM tests pass;
- lint reports no active errors;
- canonical APK/package/version/signing/ZIP/alignment/ABI/assets checks pass;
- compiled manifest semantics remain equal to the retained legacy APK;
- `PASS_AGENT0_OFFLINE_TESTS` is printed;
- production Java count remains exactly 15 because this slice adds contracts without deleting Java production classes;
- the branch is clean and available space remains at least 50 GiB;
- no device command has run.

Generate one full-slice review package for `4f565fa..HEAD`. The independent reviewer must return separate `Specification compliance` and `Code quality` conclusions and approve both before this slice is considered complete. Retain the exact 18-method/two-lifecycle reflection output, JSON golden-test output, APK/build-manifest hashes, manifest comparison, Java/Kotlin source counts, final clean status and explicit no-device statement.

Do not use `finishing-a-development-branch` yet: the branch intentionally continues through the six independently planned migration follow-ons above. Stop after the review-approved slice and write the next plan against its tested commit; do not begin that implementation from this plan.
