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
    def test_kotlin_activity_owns_shell_lifecycle_and_trusted_bridge_boundary(self) -> None:
        self.assertFalse(JAVA_ACTIVITY.exists())
        self.assertTrue(KOTLIN_ACTIVITY.is_file())
        source = KOTLIN_ACTIVITY.read_text(encoding="utf-8")

        for expected in (
            "class ShellActivity : Activity()",
            'private var homeUrl = "file:///android_asset/shell/index.html"',
            "private var webView: WebView? = null",
            "private var bridge: ShellBridge? = null",
            "private var nativeBridgeAttached = false",
            "bridge = ShellBridge(applicationContext)",
            "SmartisaxTouchMarker.attach(root)",
            "SmartisaxTouchMarker.detach()",
            "private fun isShellUrl(url: String?)",
            "url.startsWith(\"file:///android_asset/shell/\")",
            "private fun isShellOrigin(origin: String?)",
            "origin?.startsWith(\"file://\") == true",
            'addJavascriptInterface(nativeBridge, "SmartisaxNative")',
            'removeJavascriptInterface("SmartisaxNative")',
            "webView?.takeIf { isShellUrl(it.url) }?.evaluateJavascript",
        ):
            self.assertIn(expected, source)

        resume = method_body(source, "override fun onResume()")
        self.assertLess(resume.index("super.onResume()"), resume.index("bridge?.startHeadingProvider()"))
        self.assertLess(
            resume.index("bridge?.startHeadingProvider()"),
            resume.index("dispatchShellLifecycleEvent()"),
        )

        pause = method_body(source, "override fun onPause()")
        self.assertLess(pause.index("bridge?.stopHeadingProvider()"), pause.index("super.onPause()"))

        destroy = method_body(source, "override fun onDestroy()")
        self.assertLess(destroy.index('removeJavascriptInterface("SmartisaxNative")'), destroy.index("destroy()"))
        self.assertLess(destroy.index("destroy()"), destroy.index("SmartisaxTouchMarker.detach()"))

        back = method_body(source, "override fun onBackPressed()")
        for expected in ("canGoBack()", "goBack()", "loadUrl(homeUrl)", "moveTaskToBack(true)"):
            self.assertIn(expected, back)
