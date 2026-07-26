import pathlib
import unittest


ROOT = pathlib.Path(__file__).resolve().parents[1]
APP = ROOT / "apps/SmartisaxShell"
SOURCE = APP / "src/com/smartisax/browser"
ACTIVITY = SOURCE / "ShellActivity.kt"
MAP_BRIDGE = SOURCE / "MapBridge.kt"
DIAGNOSTIC = SOURCE / "ui/shell/NativeDockDiagnostic.kt"
DIAGNOSTIC_TEST = APP / "test/com/smartisax/browser/ui/shell/NativeDockDiagnosticTest.kt"
ADAPTER = SOURCE / "ui/shell/NativeQuickControlsAdapter.kt"
BUILD = APP / "build.gradle.kts"
MANIFEST = APP / "AndroidManifest.xml"
SHELL_HTML = APP / "assets/shell/index.html"
SHELL_TS = APP / "assets-src/shell.ts"
SHELL_CSS = APP / "assets/shell/shell.css"


class NativeDockV74ProductionContractTest(unittest.TestCase):
    def test_v74_advances_past_the_live_v73_package(self):
        self.assertIn("versionCode = 74", BUILD.read_text(encoding="utf-8"))
        self.assertIn('versionName = "0.7.23"', BUILD.read_text(encoding="utf-8"))
        self.assertIn('android:versionCode="74"', MANIFEST.read_text(encoding="utf-8"))
        self.assertIn('android:versionName="0.7.23"', MANIFEST.read_text(encoding="utf-8"))

    def test_native_dock_is_the_production_shell_and_not_a_debug_preview(self):
        activity = ACTIVITY.read_text(encoding="utf-8")

        self.assertFalse(DIAGNOSTIC.exists())
        self.assertFalse(DIAGNOSTIC_TEST.exists())
        self.assertNotIn("NativeDockDiagnostic", activity)
        self.assertNotIn("nativeDockEnabled", activity)
        self.assertIn("val dock = NativeDockView(this, viewModel::dispatch)", activity)
        self.assertIn("dock.attachTo(content)", activity)

    def test_webview_is_reduced_to_the_map_heading_surface(self):
        activity = ACTIVITY.read_text(encoding="utf-8")
        bridge = MAP_BRIDGE.read_text(encoding="utf-8")
        assets = "\n".join(
            path.read_text(encoding="utf-8")
            for path in (SHELL_HTML, SHELL_TS, SHELL_CSS)
        )

        self.assertIn("mapBridge = MapBridge(bridge!!)", activity)
        self.assertIn('addJavascriptInterface(nativeMapBridge, "SmartisaxMap")', activity)
        self.assertNotIn('"SmartisaxNative"', activity)
        self.assertIn("@JavascriptInterface", bridge)
        self.assertIn("fun getHeadingStatus()", bridge)
        self.assertIn('id="mapCanvas"', assets)
        self.assertIn("new maplibregl.Map", assets)
        for legacy in (
            "toolDock",
            "dockHandle",
            "getQuickToggleStatus",
            "getPortalStatus",
            "getAgentStatus",
            "SmartisaxNative",
        ):
            self.assertNotIn(legacy, assets)

    def test_all_native_switches_disable_r2_platform_on_off_text(self):
        source = ADAPTER.read_text(encoding="utf-8")

        self.assertEqual(5, source.count("SwitchCompat(viewContext).apply {"))
        self.assertEqual(5, source.count("showText = false"))


if __name__ == "__main__":
    unittest.main()
