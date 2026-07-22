import pathlib
import re
import unittest


ROOT = pathlib.Path(__file__).resolve().parents[1]
SOURCE = ROOT / "apps/SmartisaxShell/src/com/smartisax/browser"
SHELL_BRIDGE = SOURCE / "ShellBridge.java"
QUICK_CONTROLS_CONTRACT = SOURCE / "controls/QuickControlsContract.kt"
BRIGHTNESS_CONTROLLER = SOURCE / "controls/BrightnessController.kt"
QUICK_CONTROLS_CONTROLLER = SOURCE / "controls/QuickControlsController.kt"
SETTINGS_GATEWAY = SOURCE / "platform/QuickControlsSettingsGateway.kt"
HARDWARE_GATEWAY = SOURCE / "platform/QuickControlsHardwareGateway.kt"
SYSTEM_GATEWAY = SOURCE / "platform/QuickControlsSystemGateway.kt"
ROOT_EXECUTOR = SOURCE / "platform/RootCommandExecutor.kt"


class SmartisaxQuickControlsMigrationTest(unittest.TestCase):
    def test_kotlin_owns_non_momentary_quick_controls_and_java_delegates(self):
        bridge = SHELL_BRIDGE.read_text("utf-8")
        for path in (
            QUICK_CONTROLS_CONTRACT,
            BRIGHTNESS_CONTROLLER,
            QUICK_CONTROLS_CONTROLLER,
            SETTINGS_GATEWAY,
            HARDWARE_GATEWAY,
            SYSTEM_GATEWAY,
        ):
            self.assertTrue(path.is_file(), path)

        self.assertEqual(bridge.count("private final QuickControlsController quickControlsController;"), 1)
        self.assertEqual(bridge.count("QuickControlsController.create("), 1)
        self.assertEqual(bridge.count("private final RootCommandRunner rootCommandRunner;"), 1)
        self.assertEqual(bridge.count("RootCommandRunner.create()"), 1)
        for expected in (
            "ShellJsonAdapter.quickControls(quickControlsController.status())",
            "ShellJsonAdapter.quickControls(quickControlsController.toggle(key))",
            "ShellJsonAdapter.quickControls(quickControlsController.setBrightness(value))",
            'rootCommandRunner.execute("input keyevent 26")',
        ):
            self.assertIn(expected, bridge)

        for migrated in (
            "QUICK_TOGGLE_KEYS",
            "QUICK_NOTIFICATION_CHANNEL",
            "quickToggleStatusJson(",
            "quickToggleState(",
            "performQuickToggle(",
            "setWifiEnabledQuick(",
            "setMobileDataEnabled(",
            "setBrightnessLevel(",
            "setPowerSaveEnabled(",
            "setRecordScreenEnabled(",
        ):
            self.assertNotIn(migrated, bridge)

    def test_java_keeps_momentary_delegates_theme_heading_and_not_root_process(self):
        bridge = SHELL_BRIDGE.read_text("utf-8")
        for retained in (
            "scheduleScreenshotChord()",
            "lockScreen()",
            "goToSleepForLockScreen()",
            "injectKeyEvent(",
            "SCREENSHOT_CHORD_DELAY_MS",
            "SCREENSHOT_KEYGUARD_DELAY_MS",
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
            'private static final String KP = "/system/bin/kp";',
            "new ProcessBuilder(",
            "runRootAction(",
            "readAll(",
            "ByteArrayOutputStream",
            "StandardCharsets",
            "TimeUnit",
            "implements SensorEventListener",
            "headingLock",
            "headingStatusJson(",
            "headingFromRotationVector(",
            "systemThemeJson(",
            "currentThemeMode(",
        ):
            self.assertNotIn(removed, bridge)

        root = ROOT_EXECUTOR.read_text("utf-8")
        self.assertIn("class RootCommandRunner private constructor", root)
        self.assertIn("fun execute(script: String): ControlAction", root)
        self.assertIn("@JvmStatic", root)
        self.assertIn("fun create(): RootCommandRunner", root)

    def test_source_counts_match_task_two_boundary(self):
        java_sources = list(SOURCE.rglob("*.java"))
        kotlin_sources = list(SOURCE.rglob("*.kt"))
        self.assertEqual(13, len(java_sources))
        self.assertEqual(21, len(kotlin_sources))

    def test_java_keeps_exact_momentary_input_and_sleep_contract(self):
        bridge = SHELL_BRIDGE.read_text("utf-8")

        for expected in (
            "private static final int SCREENSHOT_CHORD_DELAY_MS = 600;",
            "private static final int SCREENSHOT_KEYGUARD_DELAY_MS = 1500;",
            "private static final int LOCK_SCREEN_DELAY_MS = 120;",
            "KeyEvent.KEYCODE_VOLUME_DOWN",
            "KeyEvent.KEYCODE_MENU",
            "KeyEvent.KEYCODE_POWER",
            "KeyEvent.FLAG_CANCELED",
            "KeyEvent.FLAG_FROM_SYSTEM",
            "KeyEvent.FLAG_VIRTUAL_HARD_KEY",
            "injectKeyEvent(KeyEvent.ACTION_DOWN, KeyEvent.KEYCODE_VOLUME_DOWN, 0, downTime, downTime, true);",
            "injectKeyEvent(KeyEvent.ACTION_DOWN, KeyEvent.KEYCODE_MENU, 0, downTime, downTime, true);",
            "injectKeyEvent(KeyEvent.ACTION_UP, KeyEvent.KEYCODE_VOLUME_DOWN, KeyEvent.FLAG_CANCELED, downTime, upTime, true);",
            "injectKeyEvent(KeyEvent.ACTION_UP, KeyEvent.KEYCODE_MENU, KeyEvent.FLAG_CANCELED, downTime, upTime, true);",
            "injectKeyEvent(KeyEvent.ACTION_DOWN, KeyEvent.KEYCODE_POWER, 0, downTime, downTime, true);",
            "injectKeyEvent(KeyEvent.ACTION_UP, KeyEvent.KEYCODE_POWER, 0, downTime, SystemClock.uptimeMillis(), true);",
            "finalFlags |= KeyEvent.FLAG_FROM_SYSTEM | KeyEvent.FLAG_VIRTUAL_HARD_KEY;",
            "inject.invoke(manager, event, INPUT_INJECT_MODE_ASYNC);",
            'rootCommandRunner.execute("input keyevent 26")',
            'new ActionResult("native-inputmanager", 2, "user_locked")',
            'new ActionResult("native-inputmanager", 1, "screenshot_already_running")',
            '"screenshot_chord_scheduled delay_ms=" + chordDelayMs',
            '"lock_screen_scheduled delay_ms=" + LOCK_SCREEN_DELAY_MS',
            'new ActionResult("native-power", 0, "lock_screen=go_to_sleep")',
            '"SmartisaxScreenshotChord"',
            '"SmartisaxLockScreen"',
        ):
            self.assertIn(expected, bridge)

        self.assertRegex(
            bridge,
            r'method\(powerManager\.getClass\(\),\s*"goToSleep",\s*long\.class,\s*int\.class,\s*int\.class\)',
        )
        self.assertRegex(
            bridge,
            r'method\.invoke\(powerManager,\s*SystemClock\.uptimeMillis\(\),\s*8,\s*0\)',
        )

    def test_java_keeps_screenshot_busy_cleanup_and_private_momentary_methods(self):
        bridge = SHELL_BRIDGE.read_text("utf-8")

        self.assertIn("private volatile boolean screenshoting;", bridge)
        self.assertIn("screenshoting = true;", bridge)
        self.assertIn("sleep(chordDelayMs);", bridge)
        self.assertRegex(
            bridge,
            r"if \(screenshoting\)\s*\{\s*return new ActionResult\([^;]+;\s*\}",
        )
        self.assertRegex(
            bridge,
            r"finally\s*\{\s*screenshoting = false;\s*\}",
        )
        for signature in (
            "private ActionResult scheduleScreenshotChord()",
            "private ActionResult lockScreen()",
            "private ActionResult goToSleepForLockScreen()",
        ):
            self.assertEqual(bridge.count(signature), 1)

    def test_kotlin_contract_does_not_take_momentary_implementation_literals(self):
        if not QUICK_CONTROLS_CONTRACT.is_file():
            self.skipTest("QuickControlsContract is introduced after the Kotlin RED")
        contract = QUICK_CONTROLS_CONTRACT.read_text("utf-8")
        self.assertIn('setOf("screenshot", "lockScreen")', contract)
        for java_owned in (
            "input keyevent 26",
            "KEYCODE_VOLUME_DOWN",
            "KEYCODE_MENU",
            "KEYCODE_POWER",
            "SCREENSHOT_CHORD_DELAY_MS",
            "SCREENSHOT_KEYGUARD_DELAY_MS",
            "LOCK_SCREEN_DELAY_MS",
            "goToSleep",
            "screenshot_chord_scheduled",
            "lock_screen_scheduled",
        ):
            self.assertNotIn(java_owned, contract)


if __name__ == "__main__":
    unittest.main()
