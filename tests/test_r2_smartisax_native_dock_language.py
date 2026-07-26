import pathlib
import unittest


ROOT = pathlib.Path(__file__).resolve().parents[1]
SOURCE = ROOT / "apps/SmartisaxShell/src/com/smartisax/browser"
SHELL_BRIDGE = SOURCE / "ShellBridge.kt"
SHELL_ACTIVITY = SOURCE / "ShellActivity.kt"
DOCK_VIEW_MODEL = SOURCE / "ui/shell/ShellViewModel.kt"
SYSTEM_LANGUAGE_GATEWAY = SOURCE / "platform/SystemLanguageGateway.kt"


class SmartisaxNativeDockLanguageTest(unittest.TestCase):
    def test_native_dock_reads_language_state_and_delegates_changes_to_the_public_system_settings_route(self):
        bridge = SHELL_BRIDGE.read_text("utf-8")
        activity = SHELL_ACTIVITY.read_text("utf-8")
        view_model = DOCK_VIEW_MODEL.read_text("utf-8")
        gateway = SYSTEM_LANGUAGE_GATEWAY.read_text("utf-8")

        self.assertIn("LanguageDockGateway(languageController)", bridge)
        self.assertIn("internal fun nativeDockLanguageGateway()", bridge)
        self.assertIn("language = nativeBridge.nativeDockLanguageGateway()", activity)
        self.assertIn("DockIntent.RefreshLanguage", activity)
        self.assertIn("interface DockLanguageGateway", view_model)
        self.assertIn("Settings.ACTION_LOCALE_SETTINGS", gateway)
        self.assertIn("configuration.locales", gateway)
        for forbidden in (
            "persist.sys.locale",
            "CHANGE_CONFIGURATION",
            "setDeviceLocales",
            "IActivityManager",
            "updatePersistentConfiguration",
            "Class.forName",
        ):
            self.assertNotIn(forbidden, gateway)


if __name__ == "__main__":
    unittest.main()
