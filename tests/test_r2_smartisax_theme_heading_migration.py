import pathlib
import re
import subprocess
import unittest

ROOT = pathlib.Path(__file__).resolve().parents[1]
SOURCE = ROOT / "apps/SmartisaxShell/src/com/smartisax/browser"
SHELL_BRIDGE = SOURCE / "ShellBridge.java"
SHELL_ACTIVITY = SOURCE / "ShellActivity.java"
THEME_HEADING_CONTRACT = SOURCE / "controls/ThemeHeadingContract.kt"
THEME_CONTROLLER = SOURCE / "controls/ThemeController.kt"
HEADING_CONTROLLER = SOURCE / "controls/HeadingController.kt"
SYSTEM_THEME_GATEWAY = SOURCE / "platform/SystemThemeGateway.kt"
HEADING_SENSOR_GATEWAY = SOURCE / "platform/HeadingSensorGateway.kt"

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

    def test_kotlin_owns_theme_heading_and_java_is_thin(self):
        bridge = SHELL_BRIDGE.read_text("utf-8")
        activity = SHELL_ACTIVITY.read_text("utf-8")
        for path in (
            THEME_CONTROLLER,
            HEADING_CONTROLLER,
            SYSTEM_THEME_GATEWAY,
            HEADING_SENSOR_GATEWAY,
        ):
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
            "implements SensorEventListener",
            "SensorManager",
            "SensorEvent",
            "headingLock",
            "headingSensor",
            "headingStatusJson(",
            "headingFromRotationVector(",
            "displayRotation(",
            "systemThemeJson(",
            "currentThemeMode(",
            "normalizeHeading(",
            "shortestHeadingDelta(",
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
            "fun start()",
            "fun stop()",
            "fun status(): HeadingState",
            "override fun onSensorChanged(",
            "override fun onAccuracyChanged(",
        ):
            assert_entire_method_uses_lock(self, controller, signature)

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
