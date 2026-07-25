import pathlib
import unittest


ROOT = pathlib.Path(__file__).resolve().parents[1]
SOURCE = ROOT / "apps/SmartisaxShell/src/com/smartisax/browser"
SHELL_BRIDGE = SOURCE / "ShellBridge.kt"
SHELL_ACTIVITY = SOURCE / "ShellActivity.kt"
DOCK_VIEW_MODEL = SOURCE / "ui/shell/ShellViewModel.kt"
SYSTEM_THEME_GATEWAY = SOURCE / "platform/SystemThemeGateway.kt"
MANIFEST = ROOT / "apps/SmartisaxShell/AndroidManifest.xml"
PRIVAPP_ALLOWLIST = ROOT / "apps/SmartisaxShell/privapp-permissions-com.smartisax.browser.xml"
LINT_BASELINE = ROOT / "apps/SmartisaxShell/lint-baseline.xml"
DAY_THEME = ROOT / "apps/SmartisaxShell/res/values/styles.xml"
NIGHT_THEME = ROOT / "apps/SmartisaxShell/res/values-night/styles.xml"


class SmartisaxNativeDockThemeTest(unittest.TestCase):
    def test_native_dock_reuses_the_existing_typed_theme_controller_and_refreshes_on_ui_mode_change(self):
        bridge = SHELL_BRIDGE.read_text("utf-8")
        activity = SHELL_ACTIVITY.read_text("utf-8")
        view_model = DOCK_VIEW_MODEL.read_text("utf-8")

        self.assertIn("ThemeDockGateway(themeController)", bridge)
        self.assertIn("internal fun nativeDockThemeGateway()", bridge)
        self.assertIn("theme = bridge!!.nativeDockThemeGateway()", activity)
        self.assertIn("override fun onConfigurationChanged(newConfig: Configuration)", activity)
        config_body = activity.split(
            "override fun onConfigurationChanged(newConfig: Configuration)", 1
        )[1].split("override fun onWindowFocusChanged", 1)[0]
        self.assertIn("DockIntent.RefreshTheme", config_body)
        self.assertIn("dispatchShellLifecycleEvent()", config_body)
        self.assertIn("interface DockThemeGateway", view_model)
        self.assertNotIn("JSONObject", view_model)
        self.assertNotIn("ShellJsonAdapter", view_model)
        theme_gateway = SYSTEM_THEME_GATEWAY.read_text("utf-8")
        self.assertIn("setNightMode(manager: UiModeManager, mode: Int)", theme_gateway)
        self.assertIn("manager.setNightMode(mode)", theme_gateway)
        self.assertNotIn("setNightModeActivated", theme_gateway)
        permission = "android.permission.MODIFY_DAY_NIGHT_MODE"
        self.assertIn(permission, MANIFEST.read_text("utf-8"))
        self.assertIn(permission, PRIVAPP_ALLOWLIST.read_text("utf-8"))
        self.assertIn(permission, LINT_BASELINE.read_text("utf-8"))
        self.assertIn("Theme.Material.Light.NoActionBar", DAY_THEME.read_text("utf-8"))
        self.assertIn("Theme.Material.NoActionBar", NIGHT_THEME.read_text("utf-8"))


if __name__ == "__main__":
    unittest.main()
