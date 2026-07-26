import pathlib
import unittest


ROOT = pathlib.Path(__file__).resolve().parents[1]
SOURCE = ROOT / "apps/SmartisaxShell/src/com/smartisax/browser"
JAVA_ACTIVITY = SOURCE / "ShellActivity.java"
KOTLIN_ACTIVITY = SOURCE / "ShellActivity.kt"


def method_body(source: str, signature: str) -> str:
    start = source.index(signature)
    opening = source.index("{", start)
    depth = 0
    for index in range(opening, len(source)):
        if source[index] == "{":
            depth += 1
        elif source[index] == "}":
            depth -= 1
            if depth == 0:
                return source[opening + 1 : index]
    raise AssertionError(f"unbalanced method: {signature}")


class SmartisaxShellActivityMigrationTest(unittest.TestCase):
    def test_kotlin_activity_owns_the_always_on_native_dock_and_map_only_bridge(self) -> None:
        self.assertFalse(JAVA_ACTIVITY.exists())
        self.assertTrue(KOTLIN_ACTIVITY.is_file())
        source = KOTLIN_ACTIVITY.read_text(encoding="utf-8")

        for expected in (
            "class ShellActivity : Activity()",
            'private val homeUrl = "file:///android_asset/shell/index.html"',
            "private var webView: WebView? = null",
            "private var bridge: ShellBridge? = null",
            "private var mapBridge: MapBridge? = null",
            "private var mapBridgeAttached = false",
            "bridge = ShellBridge(applicationContext)",
            "mapBridge = MapBridge(bridge!!)",
            "SmartisaxTouchMarker.attach(root)",
            "SmartisaxTouchMarker.detach()",
            "val content = CoordinatorLayout(this)",
            "val dock = NativeDockView(this, viewModel::dispatch)",
            "dock.attachTo(content)",
            "private fun isMapUrl(url: String?)",
            "url == homeUrl",
            "private fun isMapOrigin(origin: String?)",
            'origin == "file://"',
            'addJavascriptInterface(nativeMapBridge, "SmartisaxMap")',
            'removeJavascriptInterface("SmartisaxMap")',
        ):
            self.assertIn(expected, source)

        self.assertNotIn("NativeDockDiagnostic", source)
        self.assertNotIn("nativeDockEnabled", source)
        self.assertNotIn('"SmartisaxNative"', source)

        resume = method_body(source, "override fun onResume()")
        self.assertLess(resume.index("super.onResume()"), resume.index("mapBridge?.startHeadingProvider()"))

        pause = method_body(source, "override fun onPause()")
        self.assertLess(pause.index("mapBridge?.stopHeadingProvider()"), pause.index("super.onPause()"))

        destroy = method_body(source, "override fun onDestroy()")
        self.assertLess(destroy.index('removeJavascriptInterface("SmartisaxMap")'), destroy.index("destroy()"))
        self.assertLess(destroy.index("destroy()"), destroy.index("SmartisaxTouchMarker.detach()"))

        back = method_body(source, "override fun onBackPressed()")
        for expected in ("isMapUrl(view.url)", "loadMapHome()", "moveTaskToBack(true)"):
            self.assertIn(expected, back)
