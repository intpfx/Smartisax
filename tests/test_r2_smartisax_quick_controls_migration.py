import pathlib
import re
import unittest


ROOT = pathlib.Path(__file__).resolve().parents[1]
SOURCE = ROOT / "apps/SmartisaxShell/src/com/smartisax/browser"


def shell_bridge_source(source):
    candidates = [source / "ShellBridge.java", source / "ShellBridge.kt"]
    existing = [path for path in candidates if path.is_file()]
    if len(existing) != 1:
        raise AssertionError(f"expected exactly one ShellBridge source, got {existing}")
    return existing[0]


SHELL_BRIDGE = shell_bridge_source(SOURCE)
QUICK_CONTROLS_CONTRACT = SOURCE / "controls/QuickControlsContract.kt"
BRIGHTNESS_CONTROLLER = SOURCE / "controls/BrightnessController.kt"
QUICK_CONTROLS_CONTROLLER = SOURCE / "controls/QuickControlsController.kt"
SETTINGS_GATEWAY = SOURCE / "platform/QuickControlsSettingsGateway.kt"
HARDWARE_GATEWAY = SOURCE / "platform/QuickControlsHardwareGateway.kt"
SYSTEM_GATEWAY = SOURCE / "platform/QuickControlsSystemGateway.kt"
ROOT_EXECUTOR = SOURCE / "platform/RootCommandExecutor.kt"
MOMENTARY_CONTROLS = SOURCE / "controls/MomentaryControls.kt"
MOMENTARY_GATEWAY = SOURCE / "platform/MomentaryControlsGateway.kt"


class SmartisaxQuickControlsMigrationTest(unittest.TestCase):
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
        self.assertEqual(10, len(list(SOURCE.rglob("*.java"))))
        self.assertEqual(24, len(list(SOURCE.rglob("*.kt"))))

    def test_quick_contract_only_classifies_momentary_keys(self):
        quick = QUICK_CONTROLS_CONTRACT.read_text("utf-8")
        self.assertIn('setOf("screenshot", "lockScreen")', quick)
        for owned_elsewhere in ("input keyevent 26", "SCREENSHOT_CHORD_DELAY_MS", "LOCK_SCREEN_DELAY_MS",
                                "screenshot_chord_scheduled", "lock_screen_scheduled", "goToSleep"):
            self.assertNotIn(owned_elsewhere, quick)


if __name__ == "__main__":
    unittest.main()
