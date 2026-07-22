# Smartisax Kotlin Theme and Heading Implementation Plan

> **For agentic workers:** REQUIRED SUB-SKILL: Use superpowers:subagent-driven-development to implement this plan task-by-task. Steps use checkbox (`- [ ]`) syntax for tracking.

**Goal:** Freeze and migrate the Smartisax system-theme and native-heading behavior from `ShellBridge.java` into typed Kotlin controllers and platform gateways without changing JavaScript ABI, JSON, lifecycle, sensor-thread, mathematical, or Smartisan runtime behavior.

**Architecture:** `ShellBridge` retains the same three synchronous Theme/Heading JavaScript methods and the same two public non-JavaScript heading lifecycle methods, but delegates to Java-visible Kotlin `ThemeController` and `HeadingController` instances. `SystemThemeGateway` performs dynamic UiModeManager/Configuration access, while `HeadingSensorGateway` caches SensorManager plus its main-Looper Handler and performs sensor/display conversion; `ThemeHeadingContract` and the controllers own exact compatibility rules and `ShellJsonAdapter` remains the sole JSON serializer.

**Tech Stack:** Gradle 8.13, AGP 8.13.2, Kotlin 2.3.21, JDK 21, compileSdk 35, minSdk/targetSdk 30, Robolectric 4.16.1, JUnit 4, Android UiModeManager/SensorManager/WindowManager, Python unittest.

## Global Constraints

- Work only in `${HOME}/Documents/Smartisax/.worktrees/smartisax-kotlin-platform-controls` on `codex/kotlin-platform-controls`.
- Source slice base is `c5046bcf8e1c6f7037a3d96d81f85d24b5366c9b`; the reviewed plan is committed before Task 1, so the actual Task 1 base is that later clean HEAD. Before Task 1, `git diff --name-only c5046bc..HEAD` must contain only this plan file. `main` and `origin/main` remain untouched.
- Approved design is `docs/superpowers/specs/2026-07-21-smartisax-kotlin-native-dock-design.md`; the preceding Quick Controls slice `820d51e..c5046bc` has independent full-slice approval for specification compliance and code quality.
- Preserve package `com.smartisax.browser`, versionName `0.7.19`, versionCode `70`, minSdk/targetSdk `30`, manifest, signing identity, WebRTC AAR, generated shell assets and exact packaged ABIs `arm64-v8a`, `armeabi-v7a`, `x86`, `x86_64`.
- Preserve all 18 `@JavascriptInterface` methods: `getWirelessAdbStatus`, `enableWirelessAdb`, `disableWirelessAdb`, `getPortalStatus`, `enablePortal`, `disablePortal`, `enablePortalAutoStart`, `disablePortalAutoStart`, `getAgentStatus`, `saveAgentConfig(String)`, `startAgent(String)`, `stopAgent`, `getSystemThemeStatus`, `getHeadingStatus`, `setSystemThemeMode(String)`, `getQuickToggleStatus`, `toggleQuickControl(String)`, `setQuickBrightness(String)`. Every method remains synchronous, public, non-static and String-returning.
- Preserve public, non-static, void, non-`@JavascriptInterface` `startHeadingProvider()` and `stopHeadingProvider()` wrappers. `ShellActivity.java` remains byte-for-byte unchanged in this slice, including start on `onResume`, stop on `onPause`, and safe repeated stop on `onDestroy`.
- Preserve the existing `ThemeState`, `HeadingState` and `ShellJsonAdapter.theme/heading` as the only JSON serializers. Do not introduce JSON into a controller or gateway.
- Keep the current Thread/Handler/lock behavior. Do not introduce coroutine, Flow, Dispatcher, background callback, observer, polling, or lifecycle redesign in this equivalence slice.
- `getHeadingStatus()` remains a start-then-snapshot operation, not a pure query. A JavaScript call after `onPause` may therefore restart the provider; changing this behavior requires a separate plan.
- SensorManager and the main-Looper Handler are cached when the gateway is constructed; UiModeManager and WindowManager/display rotation are fetched dynamically at each operation/sample as frozen below.
- Task 1 adds an initially unconnected `ThemeHeadingContract` and genuine JVM/Python RED then GREEN. Task 2 records genuine Python/JVM RED before production integration.
- Task 1 ends at exactly 13 Java / 17 Kotlin production files. Task 2 ends at exactly 13 Java / 21 Kotlin production files.
- Every task uses a fresh implementation subagent with explicit model `gpt-5.6-sol`; every per-task and full-slice reviewer is also dispatched with explicit model `gpt-5.6-sol`. Never run multiple shared-worktree implementers concurrently.
- Each task produces brief/base/RED/GREEN/report/review-package artifacts under `.superpowers/sdd/`. A fresh reviewer must separately conclude **Specification compliance** and **Code quality**. The task implementer repairs every Critical/Important finding and the same task is re-reviewed before the next task.
- Maintain `.superpowers/sdd/progress.md`; after any compaction reconcile it with `git log --oneline c5046bc..HEAD` and do not repeat an approved task.
- Stay offline. Do not invoke `adb` or `fastboot`, even without arguments; do not install an APK, run a device-facing script, query a phone, flash, reboot, erase, uninstall, clear data or otherwise touch a physical device.
- Require at least 50 GiB available before each task and the full-slice gate:

```bash
set -euo pipefail
available_kib="$(df -Pk ${HOME}/Documents/Smartisax | awk 'NR == 2 { print $4 }')"
test "$available_kib" -ge 52428800
```

## Frozen Theme Contract

- Only exact Java string `"dark"` requests night mode. `null`, `""`, `"Dark"`, `" dark "` and every other value request light mode; do not trim or fold case.
- `getSystemThemeStatus()` takes a snapshot without setting theme. It dynamically obtains UiModeManager, reads `nightMode` first (`-1` when the manager is absent), then reads `resources.configuration.uiMode`.
- Current mode is `"dark"` only when `(uiMode & Configuration.UI_MODE_NIGHT_MASK) == Configuration.UI_MODE_NIGHT_YES`; NO, UNDEFINED and every other masked value are `"light"`.
- A normal get with no UiModeManager is still `ok=true`, `nightMode=-1`, `action=""`, and has no error.
- Set dynamically obtains UiModeManager; an absent manager produces `ok=false`, error `ui_mode_manager_unavailable`, then the same immediate snapshot. A present manager synchronously receives `MODE_NIGHT_YES` or `MODE_NIGHT_NO`, then the controller snapshots current Configuration immediately without awaiting convergence and without substituting the requested mode.
- A set exception becomes `ok=false` with the untrimmed `Exception.toString()` as error, then takes the same snapshot. If snapshot/platform reads themselves throw, preserve the current propagation rather than inventing a fail-soft state.
- Theme JSON insertion order is exactly `ok`, `backend`, `mode`, `nightMode`, then `action` when ok or `error` when failed. Backend is always `ui_mode_manager`; get action is the empty string; action/error never pass through `trimForUi` or its 1,200-character clamp.

## Frozen Heading Contract

### Provider and lifecycle

- Sensor choice order is `TYPE_ROTATION_VECTOR` / `rotation_vector`, then `TYPE_GEOMAGNETIC_ROTATION_VECTOR` / `geomagnetic_rotation_vector`, then `TYPE_GAME_ROTATION_VECTOR` / `game_rotation_vector`.
- Missing SensorManager sets source `sensor_manager_unavailable`, active false and error `sensor_manager_unavailable`. No candidate sensor sets selected sensor null, source `unavailable`, active false and error `heading_sensor_unavailable`.
- Start is idempotent while active. Registration uses `SENSOR_DELAY_UI` and an explicit Handler bound to `Looper.getMainLooper()`.
- If `registerListener()` returns false, retain selected sensor/type/source: status is `available=true`, `ok=true`, `active=false`, with no error; the next start/get retries registration.
- Stop unregisters only while active and sets only active false. It retains selected sensor, source, accuracy, samples, update time, smoothed heading and raw heading.
- Start, stop, sample handling, accuracy handling and status snapshot use one controller lock. JS bridge queries may arrive on the WebView bridge thread while lifecycle/callback work arrives on the main thread.

### Samples, math and display

- Ignore a null event/sensor, a sensor type different from the selected type, or a non-finite converted raw heading. A rejected sample updates none of raw, accuracy, wall-clock time, smoothed heading or sample count.
- For an accepted sample, update raw heading, accuracy and `System.currentTimeMillis()` first. The first sample, or a sample after a non-finite old smoothed value, directly becomes the smoothed heading.
- Later samples use the shortest circular delta. `-180` ties become `+180`. Normalize with Java Float `% 360f` semantics into `[0, 360)`.
- `abs(delta) < 0.7f` leaves the smoothed heading unchanged but still updates raw/accuracy/time and increments samples. `abs(delta) >= 0.7f` smooths; exact `45f` uses `0.18f`, while strictly greater than `45f` uses `0.34f`.
- Every finite, selected-type sample increments sample count once. Accuracy callbacks change only accuracy: they do not filter again by sensor type and do not change time or samples.
- Rotation 0 uses the original matrix. Rotation 90 remaps `AXIS_Y / AXIS_MINUS_X`; 180 uses `AXIS_MINUS_X / AXIS_MINUS_Y`; 270 uses `AXIS_MINUS_Y / AXIS_X`. Missing WindowManager/display or a rotation-read exception falls back to rotation 0. A false `remapCoordinateSystem` result yields NaN and therefore rejects the entire sample.

### Heading JSON

- Insertion order is exactly `ok`, `available`, `active`, `source`, `accuracy`, `samples`, `updatedAtMs`, `heading`, `rawHeading`, then optional `error`.
- `ok` is true only when SensorManager exists and a sensor was selected. `available` reflects selected sensor presence, not registration success.
- Non-finite/null heading values are explicit JSON null, never omitted. Error appears only for the two actual unavailable states and is absent when empty.
- Preserve the existing Float-to-primitive-Double JSONObject serialization, including `-0.0`; retain the exact existing golden serializer test.

## File and Responsibility Map

Production:

- Create `apps/SmartisaxShell/src/com/smartisax/browser/controls/ThemeHeadingContract.kt` — exact strings, strict input predicate, circular math and smoothing thresholds.
- Create `apps/SmartisaxShell/src/com/smartisax/browser/controls/ThemeController.kt` — typed status/set orchestration, snapshot order and exception mapping.
- Create `apps/SmartisaxShell/src/com/smartisax/browser/controls/HeadingController.kt` — single lock, lifecycle, selected type/state, filtering and smoothing.
- Create `apps/SmartisaxShell/src/com/smartisax/browser/platform/SystemThemeGateway.kt` — dynamic UiModeManager and Configuration access.
- Create `apps/SmartisaxShell/src/com/smartisax/browser/platform/HeadingSensorGateway.kt` — cached SensorManager/main Handler, sensor selection/registration callback, rotation-vector conversion and per-sample display remap.
- Modify `apps/SmartisaxShell/src/com/smartisax/browser/ShellBridge.java` — construct and delegate to both controllers while retaining all ABI and Java-owned momentary/input code.
- Do not modify `ControlModels.kt`, `ShellJsonAdapter.kt`, `ShellActivity.java` or unrelated production files.

Tests and offline guards:

- Create `apps/SmartisaxShell/test/com/smartisax/browser/controls/ThemeHeadingContractTest.kt`.
- Create `apps/SmartisaxShell/test/com/smartisax/browser/controls/ThemeControllerTest.kt`.
- Create `apps/SmartisaxShell/test/com/smartisax/browser/controls/HeadingControllerTest.kt`.
- Create `apps/SmartisaxShell/test/com/smartisax/browser/platform/SystemThemeGatewayTest.kt`.
- Create `apps/SmartisaxShell/test/com/smartisax/browser/platform/HeadingSensorGatewayTest.kt`.
- Modify `apps/SmartisaxShell/test/com/smartisax/browser/controls/ShellJsonAdapterTest.kt` and `apps/SmartisaxShell/test/com/smartisax/browser/ShellBridgeCompatibilityTest.kt`.
- Create in Task 1 and extend in Task 2: `tests/test_r2_smartisax_theme_heading_migration.py`.
- Modify `tests/test_r2_smartisax_quick_controls_migration.py`, `tests/test_r2_smartisax_kotlin_migration_baseline.py` and `tools/r2-agent0-offline-tests.py` in Task 2.

---

### Task 1: Freeze Theme/Heading compatibility before integration

**Files:**

- Create: `apps/SmartisaxShell/src/com/smartisax/browser/controls/ThemeHeadingContract.kt`
- Create: `apps/SmartisaxShell/test/com/smartisax/browser/controls/ThemeHeadingContractTest.kt`
- Create: `tests/test_r2_smartisax_theme_heading_migration.py`
- Modify: `apps/SmartisaxShell/test/com/smartisax/browser/controls/ShellJsonAdapterTest.kt`

**Interfaces:**

- Produces the initially unconnected `ThemeHeadingContract` API used verbatim by Task 2:

```kotlin
internal object ThemeHeadingContract {
    const val BACKEND = "ui_mode_manager"
    const val DARK = "dark"
    const val LIGHT = "light"
    const val SET_ACTION = "set_system_theme"
    const val UI_MODE_MANAGER_UNAVAILABLE = "ui_mode_manager_unavailable"
    const val ROTATION_VECTOR_SOURCE = "rotation_vector"
    const val GEOMAGNETIC_ROTATION_VECTOR_SOURCE = "geomagnetic_rotation_vector"
    const val GAME_ROTATION_VECTOR_SOURCE = "game_rotation_vector"
    const val SENSOR_MANAGER_UNAVAILABLE_SOURCE = "sensor_manager_unavailable"
    const val UNAVAILABLE_SOURCE = "unavailable"
    const val SENSOR_MANAGER_UNAVAILABLE_ERROR = "sensor_manager_unavailable"
    const val HEADING_SENSOR_UNAVAILABLE_ERROR = "heading_sensor_unavailable"
    const val SMALL_DELTA_DEGREES = 0.7f
    const val NORMAL_SMOOTHING = 0.18f
    const val LARGE_DELTA_DEGREES = 45f
    const val LARGE_DELTA_SMOOTHING = 0.34f
    fun requestsDark(mode: String?): Boolean
    fun normalizeHeading(value: Float): Float
    fun shortestHeadingDelta(from: Float, to: Float): Float
    fun smoothHeading(current: Float, raw: Float): Float
}
```

- [ ] **Step 1: Record the exact clean base, disk gate and task brief**

```bash
set -euo pipefail
test "$(git diff --name-only c5046bcf8e1c6f7037a3d96d81f85d24b5366c9b..HEAD)" = \
  "docs/superpowers/plans/2026-07-22-smartisax-kotlin-theme-heading.md"
test -z "$(git status --porcelain)"
test "$(find apps/SmartisaxShell/src/com/smartisax/browser -name '*.java' | wc -l | tr -d ' ')" = 13
test "$(find apps/SmartisaxShell/src/com/smartisax/browser -name '*.kt' | wc -l | tr -d ' ')" = 16
available_kib="$(df -Pk ${HOME}/Documents/Smartisax | awk 'NR == 2 { print $4 }')"
test "$available_kib" -ge 52428800
git rev-parse HEAD > .superpowers/sdd/theme-heading-task-1-base.txt
cat .superpowers/sdd/theme-heading-task-1-base.txt
${HOME}/.codex/plugins/cache/openai-curated-remote/superpowers/6.1.1/skills/subagent-driven-development/scripts/task-brief \
  docs/superpowers/plans/2026-07-22-smartisax-kotlin-theme-heading.md 1 \
  .superpowers/sdd/theme-heading-task-1-brief.md
```

- [ ] **Step 2: Add the JVM golden contract test and observe genuine RED**

Create `ThemeHeadingContractTest.kt` with these named cases and exact boundaries:

```kotlin
@Test fun darkInputIsExactWithoutTrimOrCaseFold() {
    assertTrue(ThemeHeadingContract.requestsDark("dark"))
    listOf<String?>(null, "", "Dark", " dark ", "light").forEach {
        assertFalse(ThemeHeadingContract.requestsDark(it))
    }
}

@Test fun normalizeAndShortestDeltaKeepLegacyFloatBoundaries() {
    assertEquals(359f, ThemeHeadingContract.normalizeHeading(-1f), 0f)
    assertEquals(0f, ThemeHeadingContract.normalizeHeading(360f), 0f)
    assertEquals(20f, ThemeHeadingContract.shortestHeadingDelta(350f, 10f), 0f)
    assertEquals(-20f, ThemeHeadingContract.shortestHeadingDelta(10f, 350f), 0f)
    assertEquals(180f, ThemeHeadingContract.shortestHeadingDelta(0f, 180f), 0f)
    assertEquals(180f, ThemeHeadingContract.shortestHeadingDelta(180f, 0f), 0f)
}

@Test fun smoothingFreezesPointSevenAndFortyFiveDegreeEdges() {
    assertEquals(100f, ThemeHeadingContract.smoothHeading(100f, 100.699f), 0.0001f)
    assertEquals(100f + 0.7f * 0.18f, ThemeHeadingContract.smoothHeading(100f, 100.7f), 0.0001f)
    assertEquals(100f + 45f * 0.18f, ThemeHeadingContract.smoothHeading(100f, 145f), 0.0001f)
    assertEquals(ThemeHeadingContract.normalizeHeading(100f + 45.001f * 0.34f),
        ThemeHeadingContract.smoothHeading(100f, 145.001f), 0.0001f)
}
```

Run before the production object exists:

```bash
set -euo pipefail
export JAVA_HOME=/opt/homebrew/opt/openjdk@21
export ANDROID_SDK_ROOT="$PWD/third_party/android-sdk"
red_log=.superpowers/sdd/theme-heading-task-1-jvm-red.log
if ./gradlew --no-daemon :apps:SmartisaxShell:testDebugUnitTest \
  --tests com.smartisax.browser.controls.ThemeHeadingContractTest \
  2>&1 | tee "$red_log"; then
  echo "expected ThemeHeadingContractTest compilation RED" >&2
  exit 1
fi
rg -qi 'unresolved reference.*ThemeHeadingContract|ThemeHeadingContract.*unresolved reference' "$red_log"
```

Expected RED: unresolved `ThemeHeadingContract`.

- [ ] **Step 3: Add source characterization and observe genuine Python RED**

Create `tests/test_r2_smartisax_theme_heading_migration.py`. It first requires the not-yet-created contract file, then freezes current Java source ordering and ownership with the complete balanced-source helpers and assertions below:

```python
import pathlib
import re
import subprocess
import unittest

ROOT = pathlib.Path(__file__).resolve().parents[1]
SOURCE = ROOT / "apps/SmartisaxShell/src/com/smartisax/browser"
SHELL_BRIDGE = SOURCE / "ShellBridge.java"
SHELL_ACTIVITY = SOURCE / "ShellActivity.java"
THEME_HEADING_CONTRACT = SOURCE / "controls/ThemeHeadingContract.kt"

TOKEN = re.compile(
    r'"(?:\\.|[^"\\])*"|\'(?:\\.|[^\'\\])*\'|//[^\n]*|/\*[\s\S]*?\*/',
)

def code_mask(source: str) -> str:
    def blank(match: re.Match[str]) -> str:
        return "".join("\n" if char == "\n" else " " for char in match.group(0))
    return TOKEN.sub(blank, source)

def matching_brace(masked: str, opening: int) -> int:
    depth = 0
    for index in range(opening, len(masked)):
        if masked[index] == "{":
            depth += 1
        elif masked[index] == "}":
            depth -= 1
            if depth == 0:
                return index
    raise AssertionError(f"unclosed brace at {opening}")

def extract_method_body(source: str, signature: str) -> str:
    start = source.index(signature)
    masked = code_mask(source)
    opening = masked.index("{", start)
    closing = matching_brace(masked, opening)
    return source[opening + 1:closing]

def assert_entire_method_uses_lock(
    test: unittest.TestCase,
    source: str,
    signature: str,
) -> None:
    body = extract_method_body(source, signature)
    masked = code_mask(body)
    match = re.match(r"\s*(?:return\s+)?synchronized\s*\(\s*lock\s*\)\s*\{", masked)
    test.assertIsNotNone(match, signature)
    assert match is not None
    opening = masked.index("{", match.start())
    closing = matching_brace(masked, opening)
    test.assertIn(masked[closing + 1:].strip(), ("", ";"), signature)
    test.assertEqual(1, len(re.findall(r"\bsynchronized\s*\(\s*lock\s*\)", masked)), signature)

class SmartisaxThemeHeadingMigrationTest(unittest.TestCase):
    def test_contract_seam_exists_before_runtime_migration(self):
        self.assertTrue(THEME_HEADING_CONTRACT.is_file(), THEME_HEADING_CONTRACT)

    def test_java_characterization_freezes_theme_and_heading(self):
        bridge = SHELL_BRIDGE.read_text("utf-8")
        activity = SHELL_ACTIVITY.read_text("utf-8")
        self.assertLess(bridge.index('"dark".equals(mode)'), bridge.index('UiModeManager.MODE_NIGHT_YES'))
        self.assertLess(bridge.index('getDefaultSensor(Sensor.TYPE_ROTATION_VECTOR)'),
                        bridge.index('getDefaultSensor(Sensor.TYPE_GEOMAGNETIC_ROTATION_VECTOR)'))
        self.assertLess(bridge.index('getDefaultSensor(Sensor.TYPE_GEOMAGNETIC_ROTATION_VECTOR)'),
                        bridge.index('getDefaultSensor(Sensor.TYPE_GAME_ROTATION_VECTOR)'))
        self.assertIn('SensorManager.SENSOR_DELAY_UI', bridge)
        self.assertIn('new Handler(Looper.getMainLooper())', bridge)
        self.assertIn('if (absoluteDelta >= HEADING_SMALL_DELTA_DEGREES)', bridge)
        self.assertIn('absoluteDelta > 45f', bridge)
        self.assertIn('return delta == -180f ? 180f : delta;', bridge)
        self.assertIn('bridge.startHeadingProvider();', activity)
        self.assertGreaterEqual(activity.count('bridge.stopHeadingProvider();'), 2)

        for exact in (
            "private static final float HEADING_SMALL_DELTA_DEGREES = 0.7f;",
            "private static final float HEADING_NORMAL_SMOOTHING = 0.18f;",
            "private static final float HEADING_LARGE_DELTA_SMOOTHING = 0.34f;",
            "private final SensorManager sensorManager;",
            "private final Handler sensorHandler;",
            "private final Object headingLock = new Object();",
            "private Sensor headingSensor;",
            "private String headingSource = \"\";",
            "private float headingDegrees = Float.NaN;",
            "private float rawHeadingDegrees = Float.NaN;",
            "headingActive = sensorManager.registerListener(",
            "SensorManager.AXIS_Y;",
            "SensorManager.AXIS_MINUS_X;",
            "SensorManager.AXIS_MINUS_Y;",
        ):
            self.assertIn(exact, bridge)
        for signature in (
            "private String systemThemeJson(boolean ok, String actionOrError)",
            "private String currentThemeMode()",
            "private String headingStatusJson()",
            "private float headingFromRotationVector(float[] values)",
            "private int displayRotation()",
            "private static float normalizeHeading(float value)",
            "private static float shortestHeadingDelta(float from, float to)",
        ):
            self.assertIn(signature, bridge)

        start = extract_method_body(bridge, "public void startHeadingProvider()")
        self.assertRegex(
            start,
            r"headingSensor\s*=\s*sensor;\s*headingSource\s*=\s*source;\s*"
            r"headingActive\s*=\s*sensorManager\.registerListener\(\s*this,\s*sensor,\s*"
            r"SensorManager\.SENSOR_DELAY_UI,\s*sensorHandler\s*\);",
        )
        status = extract_method_body(bridge, "private String headingStatusJson()")
        self.assertIn("boolean available = headingSensor != null;", status)
        self.assertIn('json.put("ok", sensorManager != null && available);', status)
        self.assertNotIn("headingActive &&", status)
        for rotation_pattern in (
            r"rotation == Surface\.ROTATION_90\)\s*\{\s*"
            r"axisX = SensorManager\.AXIS_Y;\s*axisY = SensorManager\.AXIS_MINUS_X;",
            r"rotation == Surface\.ROTATION_180\)\s*\{\s*"
            r"axisX = SensorManager\.AXIS_MINUS_X;\s*axisY = SensorManager\.AXIS_MINUS_Y;",
            r"rotation == Surface\.ROTATION_270\)\s*\{\s*"
            r"axisX = SensorManager\.AXIS_MINUS_Y;\s*axisY = SensorManager\.AXIS_X;",
        ):
            self.assertRegex(bridge, rotation_pattern)

        stop = extract_method_body(bridge, "public void stopHeadingProvider()")
        self.assertIn("sensorManager.unregisterListener(this);", stop)
        self.assertIn("headingActive = false;", stop)
        for retained in (
            "headingSensor =", "headingSource =", "headingAccuracy =", "headingSamples =",
            "headingUpdatedAtMs =", "headingDegrees =", "rawHeadingDegrees =",
        ):
            self.assertNotIn(retained, stop)

        base_activity = subprocess.run(
            ["git", "show", "c5046bc:apps/SmartisaxShell/src/com/smartisax/browser/ShellActivity.java"],
            cwd=ROOT,
            check=True,
            text=True,
            stdout=subprocess.PIPE,
        ).stdout
        self.assertEqual(base_activity, activity)
        self.assertEqual(13, len(list(SOURCE.rglob("*.java"))))
        self.assertEqual(17, len(list(SOURCE.rglob("*.kt"))))
```

The Step 1 shell checks record the 13 Java / 16 Kotlin starting boundary; this post-seam Python GREEN records 13 Java / 17 Kotlin.

```bash
set -euo pipefail
red_log=.superpowers/sdd/theme-heading-task-1-python-red.log
if python3 -m unittest tests.test_r2_smartisax_theme_heading_migration -v \
  2>&1 | tee "$red_log"; then
  echo "expected missing ThemeHeadingContract Python RED" >&2
  exit 1
fi
rg -q 'FAIL: test_contract_seam_exists_before_runtime_migration' "$red_log"
rg -q 'ThemeHeadingContract.kt' "$red_log"
```

Expected RED: the required `ThemeHeadingContract.kt` file does not exist.

- [ ] **Step 4: Implement the minimal unconnected contract and strengthen serializer characterization**

Implement the exact interface from this task. The mathematical bodies remain intentionally small:

```kotlin
fun requestsDark(mode: String?): Boolean = mode == DARK

fun normalizeHeading(value: Float): Float {
    val normalized = value % 360f
    return if (normalized < 0f) normalized + 360f else normalized
}

fun shortestHeadingDelta(from: Float, to: Float): Float {
    val delta = (to - from + 540f) % 360f - 180f
    return if (delta == -180f) 180f else delta
}

fun smoothHeading(current: Float, raw: Float): Float {
    val delta = shortestHeadingDelta(current, raw)
    val absolute = kotlin.math.abs(delta)
    if (absolute < SMALL_DELTA_DEGREES) return current
    val factor = if (absolute > LARGE_DELTA_DEGREES) LARGE_DELTA_SMOOTHING else NORMAL_SMOOTHING
    return normalizeHeading(current + delta * factor)
}
```

Extend `ShellJsonAdapterTest.kt` with complete-string golden assertions, while retaining its existing primitive-Double and `-0.0` test:

```kotlin
assertEquals(
    "{\"ok\":true,\"backend\":\"ui_mode_manager\",\"mode\":\"dark\",\"nightMode\":2,\"action\":\"\"}",
    ShellJsonAdapter.theme(ThemeState(true, "dark", 2)),
)
assertEquals(
    "{\"ok\":false,\"backend\":\"ui_mode_manager\",\"mode\":\"light\",\"nightMode\":-1,\"error\":\"ui_mode_manager_unavailable\"}",
    ShellJsonAdapter.theme(ThemeState(false, "light", -1, error = "ui_mode_manager_unavailable")),
)
assertEquals(
    "{\"ok\":false,\"available\":false,\"active\":false,\"source\":\"unavailable\",\"accuracy\":0,\"samples\":0,\"updatedAtMs\":0,\"heading\":null,\"rawHeading\":null,\"error\":\"heading_sensor_unavailable\"}",
    ShellJsonAdapter.heading(HeadingState(false, false, false, "unavailable", 0, 0, 0, null, null,
        "heading_sensor_unavailable")),
)
```

- [ ] **Step 5: Run Task 1 GREEN, verify the unconnected seam, commit and review**

```bash
set -euo pipefail
export JAVA_HOME=/opt/homebrew/opt/openjdk@21
export ANDROID_SDK_ROOT="$PWD/third_party/android-sdk"
./gradlew --no-daemon :apps:SmartisaxShell:testDebugUnitTest \
  --tests com.smartisax.browser.controls.ThemeHeadingContractTest \
  --tests com.smartisax.browser.controls.ShellJsonAdapterTest \
  2>&1 | tee .superpowers/sdd/theme-heading-task-1-jvm-green.log
python3 -m unittest tests.test_r2_smartisax_theme_heading_migration -v \
  2>&1 | tee .superpowers/sdd/theme-heading-task-1-python-green.log
git diff --check
test "$(find apps/SmartisaxShell/src/com/smartisax/browser -name '*.java' | wc -l | tr -d ' ')" = 13
test "$(find apps/SmartisaxShell/src/com/smartisax/browser -name '*.kt' | wc -l | tr -d ' ')" = 17
test "$(rg -l 'ThemeHeadingContract' apps/SmartisaxShell/src/com/smartisax/browser --glob '*.java' --glob '*.kt' | wc -l | tr -d ' ')" = 1
git add apps/SmartisaxShell/src/com/smartisax/browser/controls/ThemeHeadingContract.kt \
  apps/SmartisaxShell/test/com/smartisax/browser/controls/ThemeHeadingContractTest.kt \
  apps/SmartisaxShell/test/com/smartisax/browser/controls/ShellJsonAdapterTest.kt \
  tests/test_r2_smartisax_theme_heading_migration.py
git commit -m "test(shell): characterize theme and heading contract"
```

Write `.superpowers/sdd/theme-heading-task-1-report.md` with RED/GREEN commands and outputs, commit, self-review, source counts, disk and explicit no-device-command audit. Generate the review package using the recorded base rather than `HEAD~1`:

```bash
set -euo pipefail
${HOME}/.codex/plugins/cache/openai-curated-remote/superpowers/6.1.1/skills/subagent-driven-development/scripts/review-package \
  "$(cat .superpowers/sdd/theme-heading-task-1-base.txt)" HEAD
```

Pass the printed package path, Task 1 brief and report to a fresh reviewer. Require explicit **Specification compliance: APPROVED** and **Code quality: APPROVED**; repair and re-review every Critical/Important issue before recording Task 1 complete in `.superpowers/sdd/progress.md`.

---

### Task 2: Migrate Theme/Heading runtime and thin ShellBridge

**Files:**

- Create: `apps/SmartisaxShell/src/com/smartisax/browser/controls/ThemeController.kt`
- Create: `apps/SmartisaxShell/src/com/smartisax/browser/controls/HeadingController.kt`
- Create: `apps/SmartisaxShell/src/com/smartisax/browser/platform/SystemThemeGateway.kt`
- Create: `apps/SmartisaxShell/src/com/smartisax/browser/platform/HeadingSensorGateway.kt`
- Create: `apps/SmartisaxShell/test/com/smartisax/browser/controls/ThemeControllerTest.kt`
- Create: `apps/SmartisaxShell/test/com/smartisax/browser/controls/HeadingControllerTest.kt`
- Create: `apps/SmartisaxShell/test/com/smartisax/browser/platform/SystemThemeGatewayTest.kt`
- Create: `apps/SmartisaxShell/test/com/smartisax/browser/platform/HeadingSensorGatewayTest.kt`
- Modify: `apps/SmartisaxShell/src/com/smartisax/browser/ShellBridge.java`
- Modify: `apps/SmartisaxShell/test/com/smartisax/browser/ShellBridgeCompatibilityTest.kt`
- Modify: `tests/test_r2_smartisax_theme_heading_migration.py`
- Modify: `tests/test_r2_smartisax_quick_controls_migration.py`
- Modify: `tests/test_r2_smartisax_kotlin_migration_baseline.py`
- Modify: `tools/r2-agent0-offline-tests.py`

**Interfaces:**

Use these exact typed seams; implementations must not return JSON:

```kotlin
// platform/SystemThemeGateway.kt
internal data class ThemeSnapshot(val mode: String, val nightMode: Int)
internal interface ThemeAndroidAccess {
    fun uiModeService(): Any?
    fun readNightMode(manager: UiModeManager): Int
    fun setNightMode(manager: UiModeManager, mode: Int)
    fun configurationUiMode(): Int
}
internal class ContextThemeAndroidAccess(context: Context) : ThemeAndroidAccess
internal interface SystemThemeGateway {
    fun requestNightMode(dark: Boolean): Boolean
    fun snapshot(): ThemeSnapshot
}
internal class AndroidSystemThemeGateway internal constructor(
    private val access: ThemeAndroidAccess,
) : SystemThemeGateway {
    internal constructor(context: Context) : this(ContextThemeAndroidAccess(context.applicationContext))
}

// platform/HeadingSensorGateway.kt
internal data class HeadingSensorSelection(
    val type: Int,
    val source: String,
    internal val token: Any,
)
interface HeadingSensorListener {
    fun onSensorChanged(sensorType: Int, values: FloatArray, accuracy: Int)
    fun onAccuracyChanged(accuracy: Int)
}
internal data class HeadingPlatformEvent(
    val sensor: Any?,
    val values: FloatArray,
    val accuracy: Int,
)
internal interface HeadingPlatformCallback {
    fun onSensorEvent(event: HeadingPlatformEvent?)
    fun onAccuracyEvent(sensor: Any?, accuracy: Int)
}
internal interface HeadingAndroidAccess {
    fun sensorManager(): Any?
    fun mainHandler(): Handler
    fun defaultSensor(manager: SensorManager, type: Int): Any?
    fun sensorType(sensor: Any): Int
    fun register(
        manager: SensorManager,
        callback: HeadingPlatformCallback,
        sensor: Any,
        delay: Int,
        handler: Handler,
    ): Boolean
    fun unregister(manager: SensorManager, callback: HeadingPlatformCallback)
    fun rotationMatrixFromVector(matrix: FloatArray, values: FloatArray)
    fun currentDisplayRotation(): Int
    fun remapCoordinateSystem(
        input: FloatArray,
        axisX: Int,
        axisY: Int,
        output: FloatArray,
    ): Boolean
    fun orientation(matrix: FloatArray, output: FloatArray)
}
internal class ContextHeadingAndroidAccess(context: Context) : HeadingAndroidAccess
internal interface HeadingSensorGateway {
    val hasSensorManager: Boolean
    fun selectSensor(): HeadingSensorSelection?
    fun register(selection: HeadingSensorSelection, listener: HeadingSensorListener): Boolean
    fun unregister()
    fun headingFromRotationVector(values: FloatArray): Float
}
internal class AndroidHeadingSensorGateway internal constructor(
    private val access: HeadingAndroidAccess,
) : HeadingSensorGateway {
    internal constructor(context: Context) : this(ContextHeadingAndroidAccess(context.applicationContext))
}

// controls/ThemeController.kt
class ThemeController internal constructor(private val gateway: SystemThemeGateway) {
    fun status(): ThemeState
    fun setMode(mode: String?): ThemeState
    companion object { @JvmStatic fun create(context: Context): ThemeController }
}

// controls/HeadingController.kt
class HeadingController internal constructor(
    private val gateway: HeadingSensorGateway,
    private val nowMs: () -> Long = { System.currentTimeMillis() },
) : HeadingSensorListener {
    fun start()
    fun stop()
    fun status(): HeadingState
    override fun onSensorChanged(sensorType: Int, values: FloatArray, accuracy: Int)
    override fun onAccuracyChanged(accuracy: Int)
    companion object { @JvmStatic fun create(context: Context): HeadingController }
}
```

- [ ] **Step 1: Record Task 2 base/brief, clean tree and disk gate**

```bash
set -euo pipefail
test -z "$(git status --porcelain)"
available_kib="$(df -Pk ${HOME}/Documents/Smartisax | awk 'NR == 2 { print $4 }')"
test "$available_kib" -ge 52428800
git rev-parse HEAD > .superpowers/sdd/theme-heading-task-2-base.txt
cat .superpowers/sdd/theme-heading-task-2-base.txt
${HOME}/.codex/plugins/cache/openai-curated-remote/superpowers/6.1.1/skills/subagent-driven-development/scripts/task-brief \
  docs/superpowers/plans/2026-07-22-smartisax-kotlin-theme-heading.md 2 \
  .superpowers/sdd/theme-heading-task-2-brief.md
```

- [ ] **Step 2: Extend the migration/source test and observe genuine Python RED**

Add the four path constants at module scope. Delete Task 1's `test_java_characterization_freezes_theme_and_heading` method and paste the shown replacement method inside the existing `SmartisaxThemeHeadingMigrationTest` class. Keep the shared balanced-brace helpers and existing `test_contract_seam_exists_before_runtime_migration` method unchanged.

```python
THEME_CONTROLLER = SOURCE / "controls/ThemeController.kt"
HEADING_CONTROLLER = SOURCE / "controls/HeadingController.kt"
SYSTEM_THEME_GATEWAY = SOURCE / "platform/SystemThemeGateway.kt"
HEADING_SENSOR_GATEWAY = SOURCE / "platform/HeadingSensorGateway.kt"
```

```python
    def test_kotlin_owns_theme_heading_and_java_is_thin(self):
        bridge = SHELL_BRIDGE.read_text("utf-8")
        activity = SHELL_ACTIVITY.read_text("utf-8")
        for path in (THEME_CONTROLLER, HEADING_CONTROLLER, SYSTEM_THEME_GATEWAY,
                     HEADING_SENSOR_GATEWAY):
            self.assertTrue(path.is_file(), path)
        for expected in (
            "private final ThemeController themeController;",
            "private final HeadingController headingController;",
            "ThemeController.create(context)",
            "HeadingController.create(context)",
            "ShellJsonAdapter.theme(themeController.status())",
            "ShellJsonAdapter.theme(themeController.setMode(mode))",
            "ShellJsonAdapter.heading(headingController.status())",
            "headingController.start();",
            "headingController.stop();",
        ):
            self.assertIn(expected, bridge)
        for removed in (
            "implements SensorEventListener", "SensorManager", "SensorEvent", "headingLock",
            "headingSensor", "headingStatusJson(", "headingFromRotationVector(", "displayRotation(",
            "systemThemeJson(", "currentThemeMode(", "normalizeHeading(", "shortestHeadingDelta(",
        ):
            self.assertNotIn(removed, bridge)
        self.assertEqual(13, len(list(SOURCE.rglob("*.java"))))
        self.assertEqual(21, len(list(SOURCE.rglob("*.kt"))))

        heading_status = extract_method_body(bridge, "public String getHeadingStatus()")
        self.assertRegex(
            heading_status,
            r"\A\s*headingController\.start\(\);\s*"
            r"return ShellJsonAdapter\.heading\(headingController\.status\(\)\);\s*\Z",
        )
        controller = HEADING_CONTROLLER.read_text("utf-8")
        for signature in (
            "fun start()", "fun stop()", "fun status(): HeadingState",
            "override fun onSensorChanged(", "override fun onAccuracyChanged(",
        ):
            assert_entire_method_uses_lock(self, controller, signature)

        base_activity = subprocess.run(
            ["git", "show", "c5046bc:apps/SmartisaxShell/src/com/smartisax/browser/ShellActivity.java"],
            cwd=ROOT,
            check=True,
            text=True,
            stdout=subprocess.PIPE,
        ).stdout
        self.assertEqual(base_activity, activity)
```

The balanced-brace helper masks strings/comments, proves each method's only top-level statement is its single `synchronized(lock)` wrapper, and rejects logic before or after the wrapper. The anchored `getHeadingStatus` assertion proves start happens before the only status snapshot.

Replace `test_java_keeps_theme_heading_and_momentary_but_not_root_process` in `tests/test_r2_smartisax_quick_controls_migration.py` with this complete final boundary test:

```python
    def test_java_keeps_momentary_delegates_theme_heading_and_not_root_process(self):
        bridge = SHELL_BRIDGE.read_text("utf-8")
        for retained in (
            "scheduleScreenshotChord()", "lockScreen()", "goToSleepForLockScreen()",
            "injectKeyEvent(", "SCREENSHOT_CHORD_DELAY_MS", "SCREENSHOT_KEYGUARD_DELAY_MS",
            "LOCK_SCREEN_DELAY_MS",
        ):
            self.assertIn(retained, bridge)
        for delegated in (
            "private final ThemeController themeController;",
            "private final HeadingController headingController;",
            "ShellJsonAdapter.theme(themeController.status())",
            "ShellJsonAdapter.theme(themeController.setMode(mode))",
            "headingController.start();",
            "ShellJsonAdapter.heading(headingController.status())",
            "headingController.stop();",
        ):
            self.assertIn(delegated, bridge)
        for removed in (
            'private static final String KP = "/system/bin/kp";', "new ProcessBuilder(",
            "runRootAction(", "readAll(", "ByteArrayOutputStream", "StandardCharsets", "TimeUnit",
            "implements SensorEventListener", "headingLock", "headingStatusJson(",
            "headingFromRotationVector(", "systemThemeJson(", "currentThemeMode(",
        ):
            self.assertNotIn(removed, bridge)
        root = ROOT_EXECUTOR.read_text("utf-8")
        self.assertIn("class RootCommandRunner private constructor", root)
        self.assertIn("fun execute(script: String): ControlAction", root)
        self.assertIn("@JvmStatic", root)
        self.assertIn("fun create(): RootCommandRunner", root)
```

Replace the existing Quick Controls source-count test as well; Task 2 adds five Kotlin production files on top of the 16-file Quick Controls boundary:

```python
    def test_source_counts_match_task_two_boundary(self):
        java_sources = list(SOURCE.rglob("*.java"))
        kotlin_sources = list(SOURCE.rglob("*.kt"))
        self.assertEqual(13, len(java_sources))
        self.assertEqual(21, len(kotlin_sources))
```

```bash
set -euo pipefail
red_log=.superpowers/sdd/theme-heading-task-2-python-red.log
if python3 -m unittest \
  tests.test_r2_smartisax_theme_heading_migration \
  tests.test_r2_smartisax_quick_controls_migration -v \
  2>&1 | tee "$red_log"; then
  echo "expected Theme/Heading migration Python RED" >&2
  exit 1
fi
rg -q 'FAIL: test_kotlin_owns_theme_heading_and_java_is_thin' "$red_log"
rg -q 'FAIL: test_java_keeps_momentary_delegates_theme_heading_and_not_root_process' "$red_log"
```

Expected RED: four production files and Java delegations do not exist.

- [ ] **Step 3: Add controller/gateway JVM tests and observe genuine compilation RED**

Use JUnit 4/Robolectric 30 scaffolding in every new Android-facing test file. Controller tests may omit the runner only when they instantiate no Android Context/service; all gateway tests use it:

```kotlin
import android.app.UiModeManager
import android.content.Context
import android.content.res.Configuration
import android.hardware.Sensor
import android.hardware.SensorManager
import android.os.Handler
import android.os.Looper
import android.view.Surface
import androidx.test.core.app.ApplicationProvider
import org.junit.Assert.*
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.util.concurrent.CountDownLatch
import java.util.concurrent.TimeUnit
import java.util.concurrent.atomic.AtomicReference
```

Declare both `SystemThemeGatewayTest` and `HeadingSensorGatewayTest` with the exact annotations `@RunWith(RobolectricTestRunner::class)` and `@Config(sdk = [30])`. Put each fixture and its test methods inside the corresponding class. `ThemeControllerTest` and `HeadingControllerTest` import only the types their shown fixtures/methods use.

`ThemeControllerTest` uses this recording fake, so controller tests require no Android static mocking:

```kotlin
private class RecordingThemeGateway(
    var requestResult: Boolean = true,
    var snapshotValue: ThemeSnapshot = ThemeSnapshot("light", 1),
) : SystemThemeGateway {
    val calls = mutableListOf<String>()
    var requestFailure: Exception? = null
    var snapshotFailure: Exception? = null
    val snapshotSteps = java.util.ArrayDeque<Result<ThemeSnapshot>>()

    override fun requestNightMode(dark: Boolean): Boolean {
        calls += "request:$dark"
        requestFailure?.let { throw it }
        return requestResult
    }

    override fun snapshot(): ThemeSnapshot {
        calls += "snapshot"
        if (snapshotSteps.isNotEmpty()) return snapshotSteps.removeFirst().getOrThrow()
        snapshotFailure?.let { throw it }
        return snapshotValue
    }
}

@Test fun getSnapshotsWithoutWritingAndManagerMissingStillSucceeds() {
    val fake = RecordingThemeGateway(snapshotValue = ThemeSnapshot("light", -1))
    assertEquals(ThemeState(true, "light", -1), ThemeController(fake).status())
    assertEquals(listOf("snapshot"), fake.calls)
}

@Test fun exactDarkRequestsDarkAndSetSnapshotsInsteadOfEchoingRequest() {
    val fake = RecordingThemeGateway(snapshotValue = ThemeSnapshot("light", 2))
    val result = ThemeController(fake).setMode("dark")
    assertEquals(listOf("request:true", "snapshot"), fake.calls)
    assertEquals(ThemeState(true, "light", 2, action = "set_system_theme"), result)
    listOf<String?>(null, "", "Dark", " dark ").forEach { raw ->
        val lightFake = RecordingThemeGateway()
        ThemeController(lightFake).setMode(raw)
        assertEquals("request:false", lightFake.calls.first())
    }
}

@Test fun missingManagerAndRequestExceptionTakeImmediateErrorSnapshot() {
    val missing = RecordingThemeGateway(requestResult = false, snapshotValue = ThemeSnapshot("light", -1))
    assertEquals("ui_mode_manager_unavailable", ThemeController(missing).setMode("dark").error)
    val failed = RecordingThemeGateway(snapshotValue = ThemeSnapshot("dark", 2)).apply {
        requestFailure = IllegalStateException(" untrimmed ")
    }
    assertEquals("java.lang.IllegalStateException:  untrimmed ", ThemeController(failed).setMode("dark").error)
    assertEquals(listOf("request:true", "snapshot"), failed.calls)
}

@Test fun secondSnapshotFailureFromCatchPropagates() {
    val second = IllegalArgumentException("second snapshot")
    val fake = object : SystemThemeGateway {
        override fun requestNightMode(dark: Boolean): Boolean = throw IllegalStateException("request")
        override fun snapshot(): ThemeSnapshot = throw second
    }
    assertSame(second, assertThrows(IllegalArgumentException::class.java) {
        ThemeController(fake).setMode("dark")
    })
}

@Test fun firstPostSetSnapshotFailureIsReportedFromSecondSnapshot() {
    val first = IllegalStateException("first snapshot")
    val fake = RecordingThemeGateway().apply {
        snapshotSteps.add(Result.failure(first))
        snapshotSteps.add(Result.success(ThemeSnapshot("dark", 2)))
    }
    val result = ThemeController(fake).setMode("dark")
    assertEquals(first.toString(), result.error)
    assertEquals(listOf("request:true", "snapshot", "snapshot"), fake.calls)
}

@Test fun statusSnapshotFailurePropagatesUnchanged() {
    val failure = IllegalStateException("status snapshot")
    val fake = RecordingThemeGateway().apply { snapshotFailure = failure }
    assertSame(failure, assertThrows(IllegalStateException::class.java) {
        ThemeController(fake).status()
    })
    assertEquals(listOf("snapshot"), fake.calls)
}
```

`SystemThemeGatewayTest` constructs `AndroidSystemThemeGateway(RecordingThemeAndroidAccess(manager, Configuration.UI_MODE_NIGHT_YES))`. The access fixture returns the Robolectric application UiModeManager but records every boundary call:

```kotlin
private val application = ApplicationProvider.getApplicationContext<Context>()

private class RecordingThemeAndroidAccess(
    var service: Any?,
    var uiMode: Int,
) : ThemeAndroidAccess {
    val calls = mutableListOf<String>()
    override fun uiModeService(): Any? = service.also { calls += "service" }
    override fun readNightMode(manager: UiModeManager): Int = manager.nightMode.also { calls += "nightMode" }
    override fun setNightMode(manager: UiModeManager, mode: Int) {
        calls += "set:$mode"
        manager.setNightMode(mode)
    }
    override fun configurationUiMode(): Int = uiMode.also { calls += "configuration" }
}

@Test fun snapshotReadsServiceNightModeThenConfigurationAndServiceIsDynamic() {
    val manager = application.getSystemService(Context.UI_MODE_SERVICE) as UiModeManager
    val access = RecordingThemeAndroidAccess(manager, Configuration.UI_MODE_NIGHT_YES)
    val gateway = AndroidSystemThemeGateway(access)
    assertEquals("dark", gateway.snapshot().mode)
    assertEquals(listOf("service", "nightMode", "configuration"), access.calls)
    access.calls.clear()
    access.service = null
    assertEquals(-1, gateway.snapshot().nightMode)
    assertEquals(listOf("service", "configuration"), access.calls)
    access.calls.clear()
    assertFalse(gateway.requestNightMode(true))
    assertEquals(listOf("service"), access.calls)
}

@Test fun configurationNightMaskHandlesYesWithOtherBitsAndEveryLightValue() {
    val manager = application.getSystemService(Context.UI_MODE_SERVICE) as UiModeManager
    val access = RecordingThemeAndroidAccess(manager, Configuration.UI_MODE_NIGHT_UNDEFINED)
    val gateway = AndroidSystemThemeGateway(access)
    val cases = listOf(
        (Configuration.UI_MODE_NIGHT_YES or Configuration.UI_MODE_TYPE_CAR) to "dark",
        (Configuration.UI_MODE_NIGHT_NO or Configuration.UI_MODE_TYPE_DESK) to "light",
        Configuration.UI_MODE_NIGHT_UNDEFINED to "light",
        (Configuration.UI_MODE_NIGHT_MASK or Configuration.UI_MODE_TYPE_TELEVISION) to "light",
    )
    cases.forEach { (uiMode, expectedMode) ->
        access.uiMode = uiMode
        access.calls.clear()
        val masked = uiMode and Configuration.UI_MODE_NIGHT_MASK
        assertEquals(expectedMode == "dark", masked == Configuration.UI_MODE_NIGHT_YES)
        assertEquals(expectedMode, gateway.snapshot().mode)
        assertEquals(listOf("service", "nightMode", "configuration"), access.calls)
    }
}

@Test fun wrongServiceTypePreservesClassCastException() {
    val gateway = AndroidSystemThemeGateway(
        RecordingThemeAndroidAccess(Any(), Configuration.UI_MODE_NIGHT_NO),
    )
    assertThrows(ClassCastException::class.java) { gateway.snapshot() }
    assertThrows(ClassCastException::class.java) { gateway.requestNightMode(true) }
    // request throws, controller catch retries snapshot, and that second wrong-type cast propagates.
    assertThrows(ClassCastException::class.java) { ThemeController(gateway).setMode("dark") }
}

@Test fun requestUsesExactAndroidYesAndNoConstants() {
    val manager = application.getSystemService(Context.UI_MODE_SERVICE) as UiModeManager
    val access = RecordingThemeAndroidAccess(manager, Configuration.UI_MODE_NIGHT_NO)
    val gateway = AndroidSystemThemeGateway(access)
    assertTrue(gateway.requestNightMode(true))
    assertTrue(gateway.requestNightMode(false))
    assertEquals(listOf("service", "set:${UiModeManager.MODE_NIGHT_YES}",
        "service", "set:${UiModeManager.MODE_NIGHT_NO}"), access.calls)
}
```

`HeadingControllerTest` uses this pure fake and a mutable deterministic clock (`var now = 10L; nowMs = { now }`):

```kotlin
private class RecordingHeadingGateway(
    override var hasSensorManager: Boolean = true,
    var selection: HeadingSensorSelection? = HeadingSensorSelection(
        Sensor.TYPE_ROTATION_VECTOR, "rotation_vector", Any(),
    ),
    var registerResult: Boolean = true,
    var convertedHeading: Float = 0f,
) : HeadingSensorGateway {
    var registerCalls = 0
    var unregisterCalls = 0
    var conversionCalls = 0
    var registerBlock: Pair<CountDownLatch, CountDownLatch>? = null
    var unregisterBlock: Pair<CountDownLatch, CountDownLatch>? = null
    var conversionBlock: Pair<CountDownLatch, CountDownLatch>? = null

    override fun selectSensor(): HeadingSensorSelection? = selection
    override fun register(
        selection: HeadingSensorSelection,
        listener: HeadingSensorListener,
    ): Boolean {
        registerCalls += 1
        registerBlock?.let { (entered, release) -> entered.countDown(); release.await() }
        return registerResult
    }
    override fun unregister() {
        unregisterCalls += 1
        unregisterBlock?.let { (entered, release) -> entered.countDown(); release.await() }
    }
    override fun headingFromRotationVector(values: FloatArray): Float {
        conversionCalls += 1
        conversionBlock?.let { (entered, release) -> entered.countDown(); release.await() }
        return convertedHeading
    }
}
```

Use these complete state and boundary tests:

```kotlin
@Test fun registerFalseRetainsAvailableOkStateAndRetries() {
    val fake = RecordingHeadingGateway(registerResult = false)
    val controller = HeadingController(fake) { 10L }
    controller.start()
    assertEquals(HeadingState(true, true, false, "rotation_vector", 0, 0, 0, null, null),
        controller.status())
    controller.start()
    assertEquals(2, fake.registerCalls)
}

@Test fun managerAndSensorAbsenceProduceExactErrors() {
    val noManager = HeadingController(
        RecordingHeadingGateway(hasSensorManager = false, selection = null),
    ) { 1L }
    noManager.start()
    assertEquals(
        HeadingState(false, false, false, "sensor_manager_unavailable", 0, 0, 0, null, null,
            "sensor_manager_unavailable"),
        noManager.status(),
    )
    val noSensor = HeadingController(RecordingHeadingGateway(selection = null)) { 1L }
    noSensor.start()
    assertEquals(
        HeadingState(false, false, false, "unavailable", 0, 0, 0, null, null,
            "heading_sensor_unavailable"),
        noSensor.status(),
    )
}

@Test fun activeStartIsIdempotent() {
    val fake = RecordingHeadingGateway(registerResult = true)
    val controller = HeadingController(fake) { 1L }
    controller.start()
    controller.start()
    assertEquals(1, fake.registerCalls)
    assertTrue(controller.status().active)
}

@Test fun stopRetainsStateAndUnregistersOnlyWhenActive() {
    val fake = RecordingHeadingGateway(registerResult = true, convertedHeading = 12f)
    val controller = HeadingController(fake) { 99L }
    controller.start()
    controller.onSensorChanged(Sensor.TYPE_ROTATION_VECTOR, floatArrayOf(1f), 3)
    controller.stop()
    assertEquals(HeadingState(true, true, false, "rotation_vector", 3, 1, 99, 12f, 12f),
        controller.status())
    controller.stop()
    assertEquals(1, fake.unregisterCalls)
}

@Test fun wrongTypeAndNonFiniteSamplesUpdateNothing() {
    val fake = RecordingHeadingGateway(registerResult = true, convertedHeading = Float.NaN)
    val controller = HeadingController(fake) { 44L }
    controller.start()
    val before = controller.status()
    controller.onSensorChanged(Sensor.TYPE_GAME_ROTATION_VECTOR, floatArrayOf(1f), 3)
    assertEquals(0, fake.conversionCalls)
    assertEquals(before, controller.status())
    controller.onSensorChanged(Sensor.TYPE_ROTATION_VECTOR, floatArrayOf(1f), 3)
    assertEquals(1, fake.conversionCalls)
    assertEquals(before, controller.status())
}

@Test fun firstFiniteSampleDirectlySetsAllAcceptedMetadata() {
    val fake = RecordingHeadingGateway(registerResult = true, convertedHeading = 271.25f)
    val controller = HeadingController(fake) { 77L }
    controller.start()
    controller.onSensorChanged(Sensor.TYPE_ROTATION_VECTOR, floatArrayOf(9f), 2)
    assertEquals(
        HeadingState(true, true, true, "rotation_vector", 2, 1, 77, 271.25f, 271.25f),
        controller.status(),
    )
}

@Test fun belowThresholdStillUpdatesMetadataAndCountWithoutMovingHeading() {
    val fake = RecordingHeadingGateway(registerResult = true, convertedHeading = 100f)
    var now = 10L
    val controller = HeadingController(fake) { now }
    controller.start()
    controller.onSensorChanged(Sensor.TYPE_ROTATION_VECTOR, floatArrayOf(1f), 2)
    fake.convertedHeading = 100.699f
    now = 11L
    controller.onSensorChanged(Sensor.TYPE_ROTATION_VECTOR, floatArrayOf(2f), 3)
    val state = controller.status()
    assertEquals(100f, state.heading!!, 0.0001f)
    assertEquals(100.699f, state.rawHeading!!, 0.0001f)
    assertEquals(3, state.accuracy)
    assertEquals(2, state.samples)
    assertEquals(11L, state.updatedAtMs)
}

private fun headingAfter(initial: Float, next: Float): HeadingState {
    val fake = RecordingHeadingGateway(registerResult = true, convertedHeading = initial)
    var now = 1L
    val controller = HeadingController(fake) { now }
    controller.start()
    controller.onSensorChanged(Sensor.TYPE_ROTATION_VECTOR, floatArrayOf(1f), 1)
    fake.convertedHeading = next
    now = 2L
    controller.onSensorChanged(Sensor.TYPE_ROTATION_VECTOR, floatArrayOf(2f), 2)
    return controller.status()
}

@Test fun exactPointSevenUsesNormalSmoothing() {
    assertEquals(100f + 0.7f * 0.18f, headingAfter(100f, 100.7f).heading!!, 0.0001f)
}

@Test fun exactFortyFiveUsesNormalAndAboveFortyFiveUsesLargeSmoothing() {
    assertEquals(100f + 45f * 0.18f, headingAfter(100f, 145f).heading!!, 0.0001f)
    assertEquals(100f + 45.001f * 0.34f, headingAfter(100f, 145.001f).heading!!, 0.0001f)
}

@Test fun wrapAndNegativeOneEightyTieTakePositiveShortestPath() {
    assertEquals(353.6f, headingAfter(350f, 10f).heading!!, 0.0001f)
    assertEquals(61.2f, headingAfter(0f, 180f).heading!!, 0.0001f)
}

@Test fun accuracyCallbackChangesOnlyAccuracyWithoutSensorFilter() {
    val fake = RecordingHeadingGateway(registerResult = true, convertedHeading = 20f)
    var now = 5L
    val controller = HeadingController(fake) { now }
    controller.start()
    controller.onSensorChanged(Sensor.TYPE_ROTATION_VECTOR, floatArrayOf(1f), 1)
    val before = controller.status()
    now = 99L
    controller.onAccuracyChanged(3)
    assertEquals(before.copy(accuracy = 3), controller.status())
}

private fun awaitBlockedOnControllerLock(thread: Thread) {
    val deadline = System.nanoTime() + TimeUnit.SECONDS.toNanos(5)
    while (thread.isAlive && thread.state != Thread.State.BLOCKED && System.nanoTime() < deadline) {
        Thread.sleep(1)
    }
    assertTrue("status thread never attempted the occupied controller monitor", thread.isAlive)
    assertEquals(Thread.State.BLOCKED, thread.state)
}

private fun joinCompleted(thread: Thread) {
    thread.join(TimeUnit.SECONDS.toMillis(5))
    assertFalse("thread did not complete: ${thread.name}", thread.isAlive)
}

@Test fun statusSharesTheStartLock() {
    val entered = CountDownLatch(1)
    val release = CountDownLatch(1)
    val fake = RecordingHeadingGateway(registerResult = true).apply {
        registerBlock = entered to release
    }
    val controller = HeadingController(fake) { 1L }
    val snapshot = AtomicReference<HeadingState?>()
    val statusStarted = CountDownLatch(1)
    val starting = Thread({ controller.start() }, "heading-start")
    val status = Thread({
        statusStarted.countDown()
        snapshot.set(controller.status())
    }, "heading-status-during-start")
    try {
        starting.start()
        assertTrue(entered.await(5, TimeUnit.SECONDS))
        status.start()
        assertTrue(statusStarted.await(5, TimeUnit.SECONDS))
        awaitBlockedOnControllerLock(status)
        release.countDown()
        joinCompleted(starting)
        joinCompleted(status)
        assertTrue(requireNotNull(snapshot.get()).active)
    } finally {
        release.countDown()
        starting.interrupt()
        status.interrupt()
        starting.join(TimeUnit.SECONDS.toMillis(5))
        status.join(TimeUnit.SECONDS.toMillis(5))
    }
}

@Test fun statusSharesTheStopLock() {
    val entered = CountDownLatch(1)
    val release = CountDownLatch(1)
    val fake = RecordingHeadingGateway(registerResult = true)
    val controller = HeadingController(fake) { 1L }
    controller.start()
    fake.unregisterBlock = entered to release
    val snapshot = AtomicReference<HeadingState?>()
    val statusStarted = CountDownLatch(1)
    val stopping = Thread({ controller.stop() }, "heading-stop")
    val status = Thread({
        statusStarted.countDown()
        snapshot.set(controller.status())
    }, "heading-status-during-stop")
    try {
        stopping.start()
        assertTrue(entered.await(5, TimeUnit.SECONDS))
        status.start()
        assertTrue(statusStarted.await(5, TimeUnit.SECONDS))
        awaitBlockedOnControllerLock(status)
        release.countDown()
        joinCompleted(stopping)
        joinCompleted(status)
        assertFalse(requireNotNull(snapshot.get()).active)
    } finally {
        release.countDown()
        stopping.interrupt()
        status.interrupt()
        stopping.join(TimeUnit.SECONDS.toMillis(5))
        status.join(TimeUnit.SECONDS.toMillis(5))
    }
}

@Test fun statusSharesTheSampleConversionLock() {
    val entered = CountDownLatch(1)
    val release = CountDownLatch(1)
    val fake = RecordingHeadingGateway(registerResult = true, convertedHeading = 42f).apply {
        conversionBlock = entered to release
    }
    val controller = HeadingController(fake) { 8L }
    controller.start()
    val snapshot = AtomicReference<HeadingState?>()
    val statusStarted = CountDownLatch(1)
    val sampling = Thread({
        controller.onSensorChanged(Sensor.TYPE_ROTATION_VECTOR, floatArrayOf(1f), 2)
    }, "heading-sample")
    val status = Thread({
        statusStarted.countDown()
        snapshot.set(controller.status())
    }, "heading-status-during-sample")
    try {
        sampling.start()
        assertTrue(entered.await(5, TimeUnit.SECONDS))
        status.start()
        assertTrue(statusStarted.await(5, TimeUnit.SECONDS))
        awaitBlockedOnControllerLock(status)
        release.countDown()
        joinCompleted(sampling)
        joinCompleted(status)
        assertEquals(42f, requireNotNull(snapshot.get()).heading!!, 0f)
    } finally {
        release.countDown()
        sampling.interrupt()
        status.interrupt()
        sampling.join(TimeUnit.SECONDS.toMillis(5))
        status.join(TimeUnit.SECONDS.toMillis(5))
    }
}
```

Each runtime lock test first waits until the blocking gateway fake is executing while the controller monitor is occupied, then starts the status thread and requires its JVM state to reach `Thread.State.BLOCKED` before releasing the gateway. The Python source test shown in Task 2 Step 2 independently requires the entire body of `start`, `stop`, `status`, `onSensorChanged` and `onAccuracyChanged` to be wrapped by one top-level `synchronized(lock)`.

`HeadingSensorGatewayTest` constructs `AndroidHeadingSensorGateway(RecordingHeadingAndroidAccess(sensorManager))` with this complete narrow adapter fixture; it needs no static SensorManager mock:

```kotlin
private val application = ApplicationProvider.getApplicationContext<Context>()
private val sensorManager = application.getSystemService(Context.SENSOR_SERVICE) as SensorManager

private class RecordingHeadingAndroidAccess(
    var managerService: Any?,
) : HeadingAndroidAccess {
    val rotationToken = Any()
    val geomagneticToken = Any()
    val gameToken = Any()
    val sensors = mutableMapOf<Int, Any>()
    val requestedTypes = mutableListOf<Int>()
    val calls = mutableListOf<String>()
    var createdHandler: Handler? = null
    var managerRequests = 0
    var handlerRequests = 0
    var registerResult = true
    var registeredSensor: Any? = null
    var registeredDelay: Int? = null
    var registeredHandler: Handler? = null
    var callback: HeadingPlatformCallback? = null
    var unregisteredCallback: HeadingPlatformCallback? = null
    var rotation = Surface.ROTATION_0
    var rotationFailure: RuntimeException? = null
    var remapResult = true
    var lastAxes: Pair<Int, Int>? = null
    var remapCallsForLastConversion = 0
    var orientationRadians = 0f

    fun withRotationVector() = apply { sensors[Sensor.TYPE_ROTATION_VECTOR] = rotationToken }

    override fun sensorManager(): Any? = managerService.also {
        calls += "manager"
        managerRequests += 1
    }
    override fun mainHandler(): Handler = Handler(Looper.getMainLooper()).also {
        createdHandler = it
        calls += "handler"
        handlerRequests += 1
    }
    override fun defaultSensor(manager: SensorManager, type: Int): Any? {
        assertSame(managerService, manager)
        requestedTypes += type
        return sensors[type]
    }
    override fun sensorType(sensor: Any): Int = sensors.entries.single { it.value === sensor }.key
    override fun register(
        manager: SensorManager,
        callback: HeadingPlatformCallback,
        sensor: Any,
        delay: Int,
        handler: Handler,
    ): Boolean {
        assertSame(managerService, manager)
        this.callback = callback
        registeredSensor = sensor
        registeredDelay = delay
        registeredHandler = handler
        return registerResult
    }
    override fun unregister(manager: SensorManager, callback: HeadingPlatformCallback) {
        assertSame(managerService, manager)
        unregisteredCallback = callback
    }
    override fun rotationMatrixFromVector(matrix: FloatArray, values: FloatArray) {
        remapCallsForLastConversion = 0
        matrix[0] = 1f; matrix[4] = 1f; matrix[8] = 1f
    }
    override fun currentDisplayRotation(): Int {
        rotationFailure?.let { throw it }
        return rotation
    }
    override fun remapCoordinateSystem(
        input: FloatArray,
        axisX: Int,
        axisY: Int,
        output: FloatArray,
    ): Boolean {
        remapCallsForLastConversion += 1
        lastAxes = axisX to axisY
        input.copyInto(output)
        return remapResult
    }
    override fun orientation(matrix: FloatArray, output: FloatArray) {
        output[0] = orientationRadians
    }
}

private class RecordingHeadingListener : HeadingSensorListener {
    var sampleCount = 0
    var lastSensorType: Int? = null
    var lastValues: FloatArray? = null
    var lastAccuracy: Int? = null
    val accuracies = mutableListOf<Int>()
    override fun onSensorChanged(sensorType: Int, values: FloatArray, accuracy: Int) {
        sampleCount += 1
        lastSensorType = sensorType
        lastValues = values
        lastAccuracy = accuracy
    }
    override fun onAccuracyChanged(accuracy: Int) {
        accuracies += accuracy
    }
}
```

```kotlin
@Test fun constructorCachesManagerThenMainHandlerExactlyOnce() {
    val access = RecordingHeadingAndroidAccess(sensorManager)
    AndroidHeadingSensorGateway(access)
    assertEquals(listOf("manager", "handler"), access.calls)
    assertEquals(1, access.managerRequests)
    assertEquals(1, access.handlerRequests)
    assertSame(Looper.getMainLooper(), access.createdHandler!!.looper)
    val missing = RecordingHeadingAndroidAccess(null)
    val missingGateway = AndroidHeadingSensorGateway(missing)
    assertFalse(missingGateway.hasSensorManager)
    assertEquals(listOf("manager", "handler"), missing.calls)
}

@Test fun wrongManagerServiceTypeFailsBeforeHandlerConstruction() {
    val access = RecordingHeadingAndroidAccess(Any())
    assertThrows(ClassCastException::class.java) { AndroidHeadingSensorGateway(access) }
    assertEquals(listOf("manager"), access.calls)
    assertEquals(1, access.managerRequests)
    assertEquals(0, access.handlerRequests)
    assertNull(access.createdHandler)
}

@Test fun selectsExactSensorOrderAndRegistersExactTokenOnMainHandler() {
    val access = RecordingHeadingAndroidAccess(sensorManager).apply {
        sensors[Sensor.TYPE_GEOMAGNETIC_ROTATION_VECTOR] = geomagneticToken
    }
    val gateway = AndroidHeadingSensorGateway(access)
    val selection = requireNotNull(gateway.selectSensor())
    assertEquals(listOf(Sensor.TYPE_ROTATION_VECTOR,
        Sensor.TYPE_GEOMAGNETIC_ROTATION_VECTOR), access.requestedTypes)
    assertSame(access.geomagneticToken, selection.token)
    assertTrue(gateway.register(selection, RecordingHeadingListener()))
    assertSame(selection.token, access.registeredSensor)
    assertEquals(SensorManager.SENSOR_DELAY_UI, access.registeredDelay)
    assertSame(Looper.getMainLooper(), access.registeredHandler!!.looper)
}

@Test fun nullEventAndNullSensorAreIgnoredButAccuracyRemainsUnfiltered() {
    val access = RecordingHeadingAndroidAccess(sensorManager).withRotationVector()
    val listener = RecordingHeadingListener()
    val gateway = AndroidHeadingSensorGateway(access)
    gateway.register(requireNotNull(gateway.selectSensor()), listener)
    access.callback!!.onSensorEvent(null)
    access.callback!!.onSensorEvent(HeadingPlatformEvent(null, floatArrayOf(1f), 2))
    assertEquals(0, listener.sampleCount)
    access.callback!!.onAccuracyEvent(null, 3)
    assertEquals(listOf(3), listener.accuracies)
}

@Test fun rotationAxesAndRemapFailureAreExact() {
    val access = RecordingHeadingAndroidAccess(sensorManager)
    val gateway = AndroidHeadingSensorGateway(access)
    mapOf(
        Surface.ROTATION_90 to (SensorManager.AXIS_Y to SensorManager.AXIS_MINUS_X),
        Surface.ROTATION_180 to (SensorManager.AXIS_MINUS_X to SensorManager.AXIS_MINUS_Y),
        Surface.ROTATION_270 to (SensorManager.AXIS_MINUS_Y to SensorManager.AXIS_X),
    ).forEach { (rotation, axes) ->
        access.rotation = rotation
        gateway.headingFromRotationVector(floatArrayOf(1f))
        assertEquals(axes, access.lastAxes)
    }
    access.rotationFailure = IllegalStateException("display")
    gateway.headingFromRotationVector(floatArrayOf(1f))
    assertEquals(0, access.remapCallsForLastConversion)
    access.rotationFailure = null
    access.rotation = Surface.ROTATION_90
    access.remapResult = false
    assertTrue(gateway.headingFromRotationVector(floatArrayOf(1f)).isNaN())
}

@Test fun allSelectionFallbacksKeepSourcesAndCachedManager() {
    data class Case(val sensors: Map<Int, Any>, val type: Int?, val source: String?)
    val probe = RecordingHeadingAndroidAccess(sensorManager)
    val cases = listOf(
        Case(mapOf(Sensor.TYPE_ROTATION_VECTOR to probe.rotationToken),
            Sensor.TYPE_ROTATION_VECTOR, "rotation_vector"),
        Case(mapOf(Sensor.TYPE_GEOMAGNETIC_ROTATION_VECTOR to probe.geomagneticToken),
            Sensor.TYPE_GEOMAGNETIC_ROTATION_VECTOR, "geomagnetic_rotation_vector"),
        Case(mapOf(Sensor.TYPE_GAME_ROTATION_VECTOR to probe.gameToken),
            Sensor.TYPE_GAME_ROTATION_VECTOR, "game_rotation_vector"),
        Case(emptyMap(), null, null),
    )
    cases.forEach { case ->
        val access = RecordingHeadingAndroidAccess(sensorManager).apply { sensors.putAll(case.sensors) }
        val gateway = AndroidHeadingSensorGateway(access)
        val first = gateway.selectSensor()
        gateway.selectSensor()
        assertEquals(case.type, first?.type)
        assertEquals(case.source, first?.source)
        assertEquals(1, access.managerRequests)
    }
}

@Test fun registerFalseAndUnregisterPreserveExactCallbackAndForwardSample() {
    val access = RecordingHeadingAndroidAccess(sensorManager).withRotationVector().apply {
        registerResult = false
    }
    val listener = RecordingHeadingListener()
    val gateway = AndroidHeadingSensorGateway(access)
    val selection = requireNotNull(gateway.selectSensor())
    assertFalse(gateway.register(selection, listener))
    val callback = requireNotNull(access.callback)
    val values = floatArrayOf(1f, 2f, 3f)
    callback.onSensorEvent(HeadingPlatformEvent(access.rotationToken, values, 2))
    assertEquals(1, listener.sampleCount)
    assertEquals(Sensor.TYPE_ROTATION_VECTOR, listener.lastSensorType)
    assertSame(values, listener.lastValues)
    assertEquals(2, listener.lastAccuracy)
    gateway.unregister()
    assertSame(callback, access.unregisteredCallback)
}

@Test fun rotationZeroBypassesRemapAndRadiansConvertNormalizeToDegrees() {
    val access = RecordingHeadingAndroidAccess(sensorManager).apply {
        rotation = Surface.ROTATION_0
        orientationRadians = Math.toRadians(-10.0).toFloat()
    }
    val heading = AndroidHeadingSensorGateway(access)
        .headingFromRotationVector(floatArrayOf(1f))
    assertEquals(0, access.remapCallsForLastConversion)
    assertEquals(350f, heading, 0.0001f)
}
```

```bash
set -euo pipefail
export JAVA_HOME=/opt/homebrew/opt/openjdk@21
export ANDROID_SDK_ROOT="$PWD/third_party/android-sdk"
red_log=.superpowers/sdd/theme-heading-task-2-jvm-red.log
if ./gradlew --no-daemon :apps:SmartisaxShell:testDebugUnitTest \
  --tests com.smartisax.browser.controls.ThemeControllerTest \
  --tests com.smartisax.browser.controls.HeadingControllerTest \
  --tests com.smartisax.browser.platform.SystemThemeGatewayTest \
  --tests com.smartisax.browser.platform.HeadingSensorGatewayTest \
  2>&1 | tee "$red_log"; then
  echo "expected Theme/Heading controller and gateway compilation RED" >&2
  exit 1
fi
rg -qi 'unresolved reference.*(ThemeController|HeadingController|AndroidSystemThemeGateway|AndroidHeadingSensorGateway)|(ThemeController|HeadingController|AndroidSystemThemeGateway|AndroidHeadingSensorGateway).*unresolved reference' "$red_log"
```

Expected RED: unresolved controller/gateway types.

- [ ] **Step 4: Implement the gateways and controllers with the frozen ownership**

`ContextThemeAndroidAccess` stores only `context.applicationContext`; every `uiModeService()` call dynamically executes `context.getSystemService(Context.UI_MODE_SERVICE)`. The gateway deliberately uses nullable explicit cast `as UiModeManager?`, not safe cast `as? UiModeManager`, so a wrong non-null service preserves legacy `ClassCastException`. `requestNightMode` returns false for null manager and otherwise calls YES/NO through the access seam. `snapshot` evaluates in this exact order:

```kotlin
val manager = access.uiModeService() as UiModeManager?
val nightMode = manager?.let(access::readNightMode) ?: -1
val masked = access.configurationUiMode() and Configuration.UI_MODE_NIGHT_MASK
val mode = if (masked == Configuration.UI_MODE_NIGHT_YES) ThemeHeadingContract.DARK
           else ThemeHeadingContract.LIGHT
return ThemeSnapshot(mode, nightMode)
```

`requestNightMode` uses the same cast on every call:

```kotlin
val manager = access.uiModeService() as UiModeManager? ?: return false
access.setNightMode(manager, if (dark) UiModeManager.MODE_NIGHT_YES else UiModeManager.MODE_NIGHT_NO)
return true
```

`ThemeController.status` does not catch gateway snapshot exceptions. `setMode` requests exact dark/light, takes an immediate snapshot, and creates exactly one success action or one failure error:

```kotlin
fun status(): ThemeState = gateway.snapshot().toState(ok = true, action = "")

fun setMode(mode: String?): ThemeState = try {
    val accepted = gateway.requestNightMode(ThemeHeadingContract.requestsDark(mode))
    val snapshot = gateway.snapshot()
    if (accepted) snapshot.toState(ok = true, action = ThemeHeadingContract.SET_ACTION)
    else snapshot.toState(ok = false, error = ThemeHeadingContract.UI_MODE_MANAGER_UNAVAILABLE)
} catch (error: Exception) {
    gateway.snapshot().toState(ok = false, error = error.toString())
}

private fun ThemeSnapshot.toState(
    ok: Boolean,
    action: String = "",
    error: String = "",
): ThemeState = ThemeState(ok, mode, nightMode, action, error)
```

Avoid catching the second snapshot inside the catch; this preserves current snapshot-read propagation.

`ContextHeadingAndroidAccess.sensorManager()` must execute the legacy hard cast itself:

```kotlin
override fun sensorManager(): Any? =
    context.getSystemService(Context.SENSOR_SERVICE) as SensorManager?

override fun mainHandler(): Handler = Handler(Looper.getMainLooper())
```

`AndroidHeadingSensorGateway` immediately obtains and hard-casts that result, then constructs/caches the main Handler in the next initializer. A wrong non-null service therefore throws before Handler construction; a null service still proceeds to Handler construction:

```kotlin
private val sensorManager: SensorManager? = access.sensorManager() as SensorManager?
private val sensorHandler: Handler = access.mainHandler()
private var listener: HeadingSensorListener? = null
private val platformCallback: HeadingPlatformCallback = object : HeadingPlatformCallback {
    override fun onSensorEvent(event: HeadingPlatformEvent?) {
        val sensor = event?.sensor ?: return
        listener?.onSensorChanged(access.sensorType(sensor), event.values, event.accuracy)
    }
    override fun onAccuracyEvent(sensor: Any?, accuracy: Int) {
        listener?.onAccuracyChanged(accuracy)
    }
}
```

The gateway maps and retains the exact Android Sensor object selected by `selectSensor()` alongside `HeadingSensorSelection`; `register` uses that retained object rather than looking the type up again. It calls access registration with `SENSOR_DELAY_UI` and the cached Handler, ignores null event/sensor, forwards event sensor type/values/accuracy, forwards accuracy without filtering, and unregisters through the same callback. It obtains WindowManager/default display on every `headingFromRotationVector` call and implements the exact axis table above.

```kotlin
override val hasSensorManager: Boolean get() = sensorManager != null

override fun selectSensor(): HeadingSensorSelection? {
    val manager = sensorManager ?: return null
    val candidates = listOf(
        Sensor.TYPE_ROTATION_VECTOR to ThemeHeadingContract.ROTATION_VECTOR_SOURCE,
        Sensor.TYPE_GEOMAGNETIC_ROTATION_VECTOR to ThemeHeadingContract.GEOMAGNETIC_ROTATION_VECTOR_SOURCE,
        Sensor.TYPE_GAME_ROTATION_VECTOR to ThemeHeadingContract.GAME_ROTATION_VECTOR_SOURCE,
    )
    for ((type, source) in candidates) {
        val token = access.defaultSensor(manager, type) ?: continue
        return HeadingSensorSelection(type, source, token)
    }
    return null
}

override fun register(
    selection: HeadingSensorSelection,
    listener: HeadingSensorListener,
): Boolean {
    val manager = sensorManager ?: return false
    this.listener = listener
    return access.register(
        manager, platformCallback, selection.token, SensorManager.SENSOR_DELAY_UI, sensorHandler,
    )
}

override fun unregister() {
    sensorManager?.let { access.unregister(it, platformCallback) }
}
```

Listener ownership is singular and fixed: `ContextHeadingAndroidAccess` owns the only platform `SensorEventListener`; `AndroidHeadingSensorGateway` owns the only `HeadingPlatformCallback`. Access `register` stores the supplied callback, then calls the cast SensorManager with its one platform listener, the cast Sensor, exact delay and supplied Handler. Access `unregister` calls `unregisterListener` with that same platform-listener instance. The access-owned listener is:

```kotlin
private var callback: HeadingPlatformCallback? = null
private val platformListener: SensorEventListener = object : SensorEventListener {
override fun onSensorChanged(event: SensorEvent?) {
    callback?.onSensorEvent(
        event?.let { HeadingPlatformEvent(it.sensor, it.values, it.accuracy) },
    )
}
override fun onAccuracyChanged(sensor: Sensor?, accuracy: Int) {
    callback?.onAccuracyEvent(sensor, accuracy)
}
}

override fun register(
    manager: SensorManager,
    callback: HeadingPlatformCallback,
    sensor: Any,
    delay: Int,
    handler: Handler,
): Boolean {
    this.callback = callback
    return manager.registerListener(platformListener, sensor as Sensor, delay, handler)
}

override fun unregister(manager: SensorManager, callback: HeadingPlatformCallback) {
    check(this.callback === callback)
    manager.unregisterListener(platformListener)
}

```

The gateway constructor executes `access.sensorManager()` and `access.mainHandler()` exactly once. `selectSensor` calls `defaultSensor` in the three frozen type/source pairs and returns the first token. Conversion calls `rotationMatrixFromVector`, catches any `currentDisplayRotation` exception as `ROTATION_0`, bypasses remap at rotation 0, returns NaN immediately when remap is false, then converts `orientation[0]` from radians to degrees and normalizes with the contract.

Implement the conversion with this complete body:

```kotlin
override fun headingFromRotationVector(values: FloatArray): Float {
    val rotationMatrix = FloatArray(9)
    val adjustedMatrix = FloatArray(9)
    val orientation = FloatArray(3)
    access.rotationMatrixFromVector(rotationMatrix, values)
    val rotation = try {
        access.currentDisplayRotation()
    } catch (_: Exception) {
        Surface.ROTATION_0
    }
    val matrix = if (rotation == Surface.ROTATION_0) {
        rotationMatrix
    } else {
        val axes = when (rotation) {
            Surface.ROTATION_90 -> SensorManager.AXIS_Y to SensorManager.AXIS_MINUS_X
            Surface.ROTATION_180 -> SensorManager.AXIS_MINUS_X to SensorManager.AXIS_MINUS_Y
            Surface.ROTATION_270 -> SensorManager.AXIS_MINUS_Y to SensorManager.AXIS_X
            else -> SensorManager.AXIS_X to SensorManager.AXIS_Y
        }
        if (!access.remapCoordinateSystem(rotationMatrix, axes.first, axes.second, adjustedMatrix)) {
            return Float.NaN
        }
        adjustedMatrix
    }
    access.orientation(matrix, orientation)
    return ThemeHeadingContract.normalizeHeading(Math.toDegrees(orientation[0].toDouble()).toFloat())
}
```

The Context access methods are direct Android calls; display service lookup remains per sample:

```kotlin
override fun defaultSensor(manager: SensorManager, type: Int): Any? = manager.getDefaultSensor(type)
override fun sensorType(sensor: Any): Int = (sensor as Sensor).type
override fun rotationMatrixFromVector(matrix: FloatArray, values: FloatArray) =
    SensorManager.getRotationMatrixFromVector(matrix, values)
override fun currentDisplayRotation(): Int {
    val windowManager = context.getSystemService(Context.WINDOW_SERVICE) as WindowManager?
    return windowManager?.defaultDisplay?.rotation ?: Surface.ROTATION_0
}
override fun remapCoordinateSystem(
    input: FloatArray,
    axisX: Int,
    axisY: Int,
    output: FloatArray,
): Boolean = SensorManager.remapCoordinateSystem(input, axisX, axisY, output)
override fun orientation(matrix: FloatArray, output: FloatArray) {
    SensorManager.getOrientation(matrix, output)
}
```

`HeadingController` owns a single `lock`, selected type, active/source, accuracy initialized to `SENSOR_STATUS_UNRELIABLE`, samples/time and nullable headings. All start/stop/callback/status state transitions occur inside `synchronized(lock)`. Use these compatibility-critical branches:

```kotlin
if (!gateway.hasSensorManager) {
    source = ThemeHeadingContract.SENSOR_MANAGER_UNAVAILABLE_SOURCE
    active = false
    return
}
if (active) return
val selection = gateway.selectSensor()
if (selection == null) {
    selectedType = null
    source = ThemeHeadingContract.UNAVAILABLE_SOURCE
    active = false
    return
}
selectedType = selection.type
source = selection.source
active = gateway.register(selection, this)
```

For samples, compare sensor type, compute raw, reject non-finite, then assign raw/accuracy/time. Directly assign the first smoothed value; otherwise call `ThemeHeadingContract.smoothHeading`. Increment samples even when smoothing holds the old value. `status()` uses selected type for availability and emits only the two unavailable errors.

Thin `ShellBridge.java` as follows:

```java
private final ThemeController themeController;
private final HeadingController headingController;

this.themeController = ThemeController.create(context);
this.headingController = HeadingController.create(context);

@JavascriptInterface public String getSystemThemeStatus() {
    return ShellJsonAdapter.theme(themeController.status());
}
@JavascriptInterface public String setSystemThemeMode(String mode) {
    return ShellJsonAdapter.theme(themeController.setMode(mode));
}
@JavascriptInterface public String getHeadingStatus() {
    headingController.start();
    return ShellJsonAdapter.heading(headingController.status());
}
public void startHeadingProvider() { headingController.start(); }
public void stopHeadingProvider() { headingController.stop(); }
```

Remove `implements SensorEventListener`, Theme/Heading Android imports, fields/constants/lock, callbacks and private Theme/Heading/math/display helpers. Retain all Wireless ADB, Portal, Agent, Quick Controls, screenshot/lock/input/root-runner code unchanged. Do not modify `ShellActivity.java`.

- [ ] **Step 5: Update compatibility, baseline and offline source guards**

Add this exact reflection test to `ShellBridgeCompatibilityTest.kt`; it complements the existing 18-method map rather than replacing it:

```kotlin
@Test fun themeHeadingInteropAndLifecycleWrappersStayExact() {
    val type = ShellBridge::class.java
    mapOf(
        "getSystemThemeStatus" to emptyArray<Class<*>>(),
        "getHeadingStatus" to emptyArray<Class<*>>(),
        "setSystemThemeMode" to arrayOf(String::class.java),
    ).forEach { (name, parameters) ->
        val method = type.getDeclaredMethod(name, *parameters)
        assertTrue(method.isAnnotationPresent(JavascriptInterface::class.java))
        assertEquals(String::class.java, method.returnType)
        assertTrue(Modifier.isPublic(method.modifiers))
        assertFalse(Modifier.isStatic(method.modifiers))
    }
    listOf("startHeadingProvider", "stopHeadingProvider").forEach { name ->
        val method = type.getDeclaredMethod(name)
        assertFalse(method.isAnnotationPresent(JavascriptInterface::class.java))
        assertEquals(Void.TYPE, method.returnType)
        assertTrue(Modifier.isPublic(method.modifiers))
        assertFalse(Modifier.isStatic(method.modifiers))
    }
}
```

Update `tests/test_r2_smartisax_kotlin_migration_baseline.py` to 13 Java / 21 Kotlin and replace its Java line count with the exact post-migration result from:

```bash
set -euo pipefail
find apps/SmartisaxShell/src/com/smartisax/browser -name '*.java' -print0 | xargs -0 wc -l
```

Update `tools/r2-agent0-offline-tests.py` with these reads and fail-closed checks, leaving every existing Agent, Portal, Quick Controls, root, assets and ROM assertion intact:

```python
theme_heading_contract = (SRC / "controls" / "ThemeHeadingContract.kt").read_text(encoding="utf-8")
theme_controller = (SRC / "controls" / "ThemeController.kt").read_text(encoding="utf-8")
heading_controller = (SRC / "controls" / "HeadingController.kt").read_text(encoding="utf-8")
system_theme_gateway = (SRC / "platform" / "SystemThemeGateway.kt").read_text(encoding="utf-8")
heading_sensor_gateway = (SRC / "platform" / "HeadingSensorGateway.kt").read_text(encoding="utf-8")

require(
    shell_bridge.count("ShellJsonAdapter.theme(") == 2
    and "ShellJsonAdapter.theme(themeController.status())" in shell_bridge
    and "ShellJsonAdapter.theme(themeController.setMode(mode))" in shell_bridge
    and shell_bridge.count("ShellJsonAdapter.heading(") == 1
    and re.search(
        r"public String getHeadingStatus\(\)\s*\{\s*headingController\.start\(\);\s*"
        r"return ShellJsonAdapter\.heading\(headingController\.status\(\)\);\s*\}",
        shell_bridge,
    ),
    "Theme and Heading controller delegation/order",
)
require(
    'fun requestsDark(mode: String?): Boolean = mode == DARK' in theme_heading_contract
    and "const val SMALL_DELTA_DEGREES = 0.7f" in theme_heading_contract
    and "const val NORMAL_SMOOTHING = 0.18f" in theme_heading_contract
    and "const val LARGE_DELTA_DEGREES = 45f" in theme_heading_contract
    and "const val LARGE_DELTA_SMOOTHING = 0.34f" in theme_heading_contract
    and "if (delta == -180f) 180f else delta" in theme_heading_contract,
    "Theme Heading frozen strict-input and circular-math contract",
)
require(
    "gateway.requestNightMode(ThemeHeadingContract.requestsDark(mode))" in theme_controller
    and theme_controller.count("gateway.snapshot()") >= 3
    and "gateway.snapshot().toState(ok = false, error = error.toString())" in theme_controller,
    "Theme immediate snapshot and second-snapshot error semantics",
)
require(
    "private val lock = Any()" in heading_controller
    and heading_controller.count("synchronized(lock)") == 5
    and "gateway.headingFromRotationVector(values)" in heading_controller
    and "ThemeHeadingContract.smoothHeading" in heading_controller
    and "samples += 1" in heading_controller,
    "Heading single-lock sample/state ownership",
)
require(
    "access.uiModeService() as UiModeManager?" in system_theme_gateway
    and system_theme_gateway.index("access::readNightMode")
        < system_theme_gateway.index("access.configurationUiMode()"),
    "Theme legacy cast and snapshot read order",
)
require(
    "context.getSystemService(Context.SENSOR_SERVICE) as SensorManager?" in heading_sensor_gateway
    and heading_sensor_gateway.index("access.sensorManager() as SensorManager?")
        < heading_sensor_gateway.index("access.mainHandler()")
    and "SensorManager.SENSOR_DELAY_UI" in heading_sensor_gateway
    and "Sensor.TYPE_ROTATION_VECTOR" in heading_sensor_gateway
    and "Sensor.TYPE_GEOMAGNETIC_ROTATION_VECTOR" in heading_sensor_gateway
    and "Sensor.TYPE_GAME_ROTATION_VECTOR" in heading_sensor_gateway
    and "SensorManager.AXIS_Y" in heading_sensor_gateway
    and "SensorManager.AXIS_MINUS_X" in heading_sensor_gateway
    and "SensorManager.AXIS_MINUS_Y" in heading_sensor_gateway,
    "Heading cached manager-handler order sensor order delay and display remap",
)
for migrated_owner in (
    "implements SensorEventListener", "SensorManager", "SensorEvent", "headingLock",
    "headingSensor", "headingStatusJson(", "headingFromRotationVector(", "displayRotation(",
    "systemThemeJson(", "currentThemeMode(", "normalizeHeading(", "shortestHeadingDelta(",
):
    require(migrated_owner not in shell_bridge, f"ShellBridge no longer owns {migrated_owner}")
```

- [ ] **Step 6: Run Task 2 GREEN, offline checks, commit and independent review**

```bash
set -euo pipefail
export JAVA_HOME=/opt/homebrew/opt/openjdk@21
export ANDROID_SDK_ROOT="$PWD/third_party/android-sdk"
./gradlew --no-daemon :apps:SmartisaxShell:testDebugUnitTest \
  --tests com.smartisax.browser.controls.ThemeHeadingContractTest \
  --tests com.smartisax.browser.controls.ThemeControllerTest \
  --tests com.smartisax.browser.controls.HeadingControllerTest \
  --tests com.smartisax.browser.platform.SystemThemeGatewayTest \
  --tests com.smartisax.browser.platform.HeadingSensorGatewayTest \
  --tests com.smartisax.browser.controls.ShellJsonAdapterTest \
  --tests com.smartisax.browser.ShellBridgeCompatibilityTest \
  2>&1 | tee .superpowers/sdd/theme-heading-task-2-jvm-green.log
python3 -m unittest \
  tests.test_r2_smartisax_theme_heading_migration \
  tests.test_r2_smartisax_quick_controls_migration \
  tests.test_r2_smartisax_kotlin_migration_baseline \
  tests.test_r2_smartisax_platform_controls_migration \
  tests.test_r2_smartisax_wireless_adb_migration -v \
  2>&1 | tee .superpowers/sdd/theme-heading-task-2-python-green.log
./gradlew --no-daemon :apps:SmartisaxShell:lintDebug \
  2>&1 | tee .superpowers/sdd/theme-heading-task-2-lint.log
python3 tools/r2-agent0-offline-tests.py \
  2>&1 | tee .superpowers/sdd/theme-heading-task-2-agent-offline.log
git diff --check
test "$(find apps/SmartisaxShell/src/com/smartisax/browser -name '*.java' | wc -l | tr -d ' ')" = 13
test "$(find apps/SmartisaxShell/src/com/smartisax/browser -name '*.kt' | wc -l | tr -d ' ')" = 21
```

```bash
set -euo pipefail
git add apps/SmartisaxShell/src/com/smartisax/browser/ShellBridge.java \
  apps/SmartisaxShell/src/com/smartisax/browser/controls/ThemeController.kt \
  apps/SmartisaxShell/src/com/smartisax/browser/controls/HeadingController.kt \
  apps/SmartisaxShell/src/com/smartisax/browser/platform/SystemThemeGateway.kt \
  apps/SmartisaxShell/src/com/smartisax/browser/platform/HeadingSensorGateway.kt \
  apps/SmartisaxShell/test/com/smartisax/browser/ShellBridgeCompatibilityTest.kt \
  apps/SmartisaxShell/test/com/smartisax/browser/controls/ThemeControllerTest.kt \
  apps/SmartisaxShell/test/com/smartisax/browser/controls/HeadingControllerTest.kt \
  apps/SmartisaxShell/test/com/smartisax/browser/platform/SystemThemeGatewayTest.kt \
  apps/SmartisaxShell/test/com/smartisax/browser/platform/HeadingSensorGatewayTest.kt \
  tests/test_r2_smartisax_theme_heading_migration.py \
  tests/test_r2_smartisax_quick_controls_migration.py \
  tests/test_r2_smartisax_kotlin_migration_baseline.py \
  tools/r2-agent0-offline-tests.py
git commit -m "refactor(shell): migrate theme and heading to Kotlin"
```

Write `.superpowers/sdd/theme-heading-task-2-report.md` with both REDs, GREEN, lint/offline evidence, commit, self-review, counts, disk and explicit no-device-command audit. Generate a package from the recorded Task 2 base through its full HEAD:

```bash
set -euo pipefail
${HOME}/.codex/plugins/cache/openai-curated-remote/superpowers/6.1.1/skills/subagent-driven-development/scripts/review-package \
  "$(cat .superpowers/sdd/theme-heading-task-2-base.txt)" HEAD
```

Pass the printed package path, Task 2 brief and report to a fresh reviewer, and require separate APPROVED verdicts. Repair and re-review every Critical/Important issue before updating the progress ledger.

---

## Full-Slice Completion Gate

After Task 2 is independently approved, run the authoritative offline release gate from a clean tree:

```bash
set -euo pipefail
export JAVA_HOME=/opt/homebrew/opt/openjdk@21
export ANDROID_SDK_ROOT="$PWD/third_party/android-sdk"
export AAPT2="$PWD/third_party/android-build-tools/build-tools_r35.0.1_macosx/android-15/aapt2"
available_kib="$(df -Pk ${HOME}/Documents/Smartisax | awk 'NR == 2 { print $4 }')"
test "$available_kib" -ge 52428800
python3 -m unittest discover -s tests -p 'test_r2_smartisax*.py' -v \
  2>&1 | tee .superpowers/sdd/theme-heading-full-python.log
./gradlew --no-daemon :apps:SmartisaxShell:testDebugUnitTest \
  2>&1 | tee .superpowers/sdd/theme-heading-full-jvm.log
./gradlew --no-daemon :apps:SmartisaxShell:lintDebug \
  2>&1 | tee .superpowers/sdd/theme-heading-full-lint.log
tools/r2-build-smartisax-shell.sh \
  2>&1 | tee .superpowers/sdd/theme-heading-full-build.log
python3 tools/r2-agent0-offline-tests.py \
  2>&1 | tee .superpowers/sdd/theme-heading-full-agent-offline.log
python3 tools/r2-verify-smartisax-apk.py hard-rom/build/apk/SmartisaxShell.apk --aapt2 "$AAPT2" \
  2>&1 | tee .superpowers/sdd/theme-heading-full-apk-verify.log
python3 tools/r2-compare-smartisax-manifests.py \
  hard-rom/build/apk/SmartisaxShell-legacy.apk hard-rom/build/apk/SmartisaxShell.apk --aapt2 "$AAPT2" \
  2>&1 | tee .superpowers/sdd/theme-heading-full-manifest-compare.log
unzip -Z1 hard-rom/build/apk/SmartisaxShell.apk \
  | sed -n 's#^lib/\([^/]*\)/.*#\1#p' | sort -u \
  | diff -u <(printf '%s\n' arm64-v8a armeabi-v7a x86 x86_64) -
git diff --check c5046bc..HEAD
test "$(find apps/SmartisaxShell/src/com/smartisax/browser -name '*.java' | wc -l | tr -d ' ')" = 13
test "$(find apps/SmartisaxShell/src/com/smartisax/browser -name '*.kt' | wc -l | tr -d ' ')" = 21
test -z "$(git status --porcelain)"
apk_sha="$(shasum -a 256 hard-rom/build/apk/SmartisaxShell.apk | awk '{print $1}')"
manifest_sha="$(sed -n 's/^sha256\.apk=//p' hard-rom/build/apk/SmartisaxShell.SHA256SUMS.txt)"
test -n "$manifest_sha"
test "$apk_sha" = "$manifest_sha"
printf 'apk_sha=%s\n' "$apk_sha"
shasum -a 256 hard-rom/build/apk/SmartisaxShell.SHA256SUMS.txt
```

Record complete Python/JVM/lint/release/offline results, APK and checksum-manifest hashes, manifest equivalence, exact ABI set, 18 JS ABI, 13 Java / 21 Kotlin counts, clean state, disk and explicit device-command audit in `.superpowers/sdd/theme-heading-full-slice-verification.md`. Generate `review-package c5046bc HEAD`; a fresh most-capable reviewer must independently approve **Specification compliance** and **Code quality**, with every Critical/Important finding fixed and re-reviewed.

The only accepted remaining limitation is offline scope: this slice cannot prove which sensor the R2 selects, physical rotation/accuracy/calibration/drift, Smartisan theme propagation or Activity recreation, WebView/lifecycle races, map-puck visual stability, power/90 Hz behavior, APK installation, flashing or live-device function. Do not use `finishing-a-development-branch`; after full-slice approval continue only with the separately planned next Kotlin migration slice.
