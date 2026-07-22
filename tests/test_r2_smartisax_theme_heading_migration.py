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
    return source[opening + 1 : closing]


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
    test.assertIn(masked[closing + 1 :].strip(), ("", ";"), signature)
    test.assertEqual(
        1,
        len(re.findall(r"\bsynchronized\s*\(\s*lock\s*\)", masked)),
        signature,
    )


class SmartisaxThemeHeadingMigrationTest(unittest.TestCase):
    def test_contract_seam_exists_before_runtime_migration(self):
        self.assertTrue(THEME_HEADING_CONTRACT.is_file(), THEME_HEADING_CONTRACT)

    def test_java_characterization_freezes_theme_and_heading(self):
        bridge = SHELL_BRIDGE.read_text("utf-8")
        activity = SHELL_ACTIVITY.read_text("utf-8")
        self.assertLess(
            bridge.index('"dark".equals(mode)'),
            bridge.index("UiModeManager.MODE_NIGHT_YES"),
        )
        self.assertLess(
            bridge.index("getDefaultSensor(Sensor.TYPE_ROTATION_VECTOR)"),
            bridge.index("getDefaultSensor(Sensor.TYPE_GEOMAGNETIC_ROTATION_VECTOR)"),
        )
        self.assertLess(
            bridge.index("getDefaultSensor(Sensor.TYPE_GEOMAGNETIC_ROTATION_VECTOR)"),
            bridge.index("getDefaultSensor(Sensor.TYPE_GAME_ROTATION_VECTOR)"),
        )
        self.assertIn("SensorManager.SENSOR_DELAY_UI", bridge)
        self.assertIn("new Handler(Looper.getMainLooper())", bridge)
        self.assertIn(
            "if (absoluteDelta >= HEADING_SMALL_DELTA_DEGREES)",
            bridge,
        )
        self.assertIn("absoluteDelta > 45f", bridge)
        self.assertIn("return delta == -180f ? 180f : delta;", bridge)
        self.assertIn("bridge.startHeadingProvider();", activity)
        self.assertGreaterEqual(activity.count("bridge.stopHeadingProvider();"), 2)

        for exact in (
            "private static final float HEADING_SMALL_DELTA_DEGREES = 0.7f;",
            "private static final float HEADING_NORMAL_SMOOTHING = 0.18f;",
            "private static final float HEADING_LARGE_DELTA_SMOOTHING = 0.34f;",
            "private final SensorManager sensorManager;",
            "private final Handler sensorHandler;",
            "private final Object headingLock = new Object();",
            "private Sensor headingSensor;",
            'private String headingSource = "";',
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
        self.assertIn(
            'json.put("ok", sensorManager != null && available);',
            status,
        )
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
            "headingSensor =",
            "headingSource =",
            "headingAccuracy =",
            "headingSamples =",
            "headingUpdatedAtMs =",
            "headingDegrees =",
            "rawHeadingDegrees =",
        ):
            self.assertNotIn(retained, stop)

        base_activity = subprocess.run(
            [
                "git",
                "show",
                "c5046bc:apps/SmartisaxShell/src/com/smartisax/browser/ShellActivity.java",
            ],
            cwd=ROOT,
            check=True,
            text=True,
            stdout=subprocess.PIPE,
        ).stdout
        self.assertEqual(base_activity, activity)
        self.assertEqual(13, len(list(SOURCE.rglob("*.java"))))
        self.assertEqual(17, len(list(SOURCE.rglob("*.kt"))))
