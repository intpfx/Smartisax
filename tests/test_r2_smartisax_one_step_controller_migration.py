import hashlib
import pathlib
import re
import unittest
import xml.etree.ElementTree as ET


ROOT = pathlib.Path(__file__).resolve().parents[1]
SRC = ROOT / "apps/SmartisaxShell/src/com/smartisax/browser"
TEST_SRC = ROOT / "apps/SmartisaxShell/test/com/smartisax/browser"
TARGET_JAVA = SRC / "SmartisaxOneStepController.java"
TARGET_KOTLIN = SRC / "SmartisaxOneStepController.kt"
COMPAT = TEST_SRC / "SmartisaxOneStepControllerCompatibilityTest.java"
BASELINE = ROOT / "apps/SmartisaxShell/lint-baseline.xml"
PLAN = ROOT / "docs/superpowers/plans/2026-07-23-smartisax-kotlin-one-step.md"
FROZEN = {
    SRC / "SmartisaxInputController.kt": "d049144c0ef78577d788d1927788972f5f4cb0ccd03e6b96473b0bbbc74d6b49",
    SRC / "SmartisaxAccessibilityService.kt": "de76a45235882874d7d7e84d8b48f32c2a6946ba932ecadd31487515323520e1",
    SRC / "DevicePortalService.kt": "df38046e5fe4a851187f70ea09b30cc53e6cb8dfbf8b353ffe17ef30cb93fac9",
    SRC / "SmartisaxProjectionCapture.kt": "90a31e59263d896fb3af40008339eb71c2cda127d5cea98cda09273e80b515b8",
    SRC / "SmartisaxTouchMarker.kt": "ff5d8cf4edd8c2e6e5af237de1fe0a135af944615de75cf0c20e69f4bb632b78",
    SRC / "SmartisaxWebRtcRuntime.kt": "ec5c994fd6077ba40df00ebb7fc7bdc249f729c9bef727a9244eca0722549d92",
    ROOT / "apps/SmartisaxShell/AndroidManifest.xml": "652b6b7493038815829a2f18f7402b3f168cd3ef98f9b9603f194ceb8d90a22a",
    ROOT / "apps/SmartisaxShell/build.gradle.kts": "b3e4c2edd38ad923b3237fe13842a2fdd60b8f6165fd0f5e03712d36e8a28327",
}
LEGACY_TEST_NAMES = {
    "outerAndStaticJavaAbiStayCompatible",
    "stateDefaultsAndOrderedShapeStayExact",
    "stateMatrixCoversLeftRightSwitchAndEnabled",
    "systemStateOmitsUnavailableForegroundAndKeepsOneStepFirst",
    "systemStateForegroundFlagsAndOrderStayExact",
    "operationSatisfiedAndFailureReasonsStayExact",
    "programmaticEnvelopeUsesExactModesReasonAndTransaction",
    "limitKeepsNullEqualAndPrefixExact",
    "fallbackGesturesKeepBackAndRightEdgeGeometry",
    "waitForOperationImmediateStatesKeepZeroPolls",
    "handleSatisfiedEnterAndExitKeepOrderedEnvelope",
    "sleepRestoresInterruptAndSafeInputNormalizesFailure",
}
SEAM_TEST_NAMES = {
    "seamStateValuesPreserveMatrixAndOrder",
    "seamSystemStateIncludesAndOmitsForeground",
    "seamWaitPollsUntilSatisfiedWithExactTiming",
    "seamHandleStopsAfterProgrammaticSuccess",
    "seamHandleRetriesBeforeRecovery",
    "seamRecoveryRunsHomeExitEnterInOrder",
    "seamEnterFallbackUsesClampedRightEdgeSwipe",
    "seamExitFallbackUsesBackKey",
    "seamSafeInputNormalizesAndTruncatesException",
    "seamForegroundBuildsExactFlags",
}


def sha256(path: pathlib.Path) -> str:
    return hashlib.sha256(path.read_bytes()).hexdigest()


class SmartisaxOneStepControllerMigrationTest(unittest.TestCase):
    def test_kotlin_target_characterization_and_counts_are_exact(self):
        self.assertFalse(
            TARGET_JAVA.exists(), f"deleted Java owner still present: {TARGET_JAVA}"
        )
        self.assertTrue(TARGET_KOTLIN.is_file())
        methods = set(re.findall(
            r"@Test\s+public void\s+(\w+)\s*\(", COMPAT.read_text("utf-8")
        ))
        self.assertEqual(LEGACY_TEST_NAMES | SEAM_TEST_NAMES, methods)
        self.assertEqual(22, len(methods))
        self.assertEqual(1, len(list((ROOT / "apps/SmartisaxShell/src").rglob("*.java"))))
        self.assertEqual(217, sum(
            len(path.read_text("utf-8").splitlines())
            for path in (ROOT / "apps/SmartisaxShell/src").rglob("*.java")
        ))
        self.assertEqual(31, len(list((ROOT / "apps/SmartisaxShell/src").rglob("*.kt"))))

    def test_runtime_input_and_ten_neighbors_are_frozen(self):
        for path, expected in FROZEN.items():
            self.assertEqual(expected, sha256(path), path)
        runtime = (SRC / "SmartisaxAgentProvider.kt").read_text("utf-8")
        runtime = runtime[runtime.index("internal class SmartisaxAgentRuntime private constructor("):]
        self.assertEqual(
            2,
            runtime.count(
                '"com.smartisax.browser.SmartisaxOneStepController"'
            ),
        )
        self.assertEqual(
            1,
            runtime.count('"systemStateJson"'),
        )
        self.assertEqual(2, runtime.count('"handle"'))
        self.assertNotIn("SmartisaxOneStepController.systemStateJson(", runtime)
        self.assertNotIn("SmartisaxOneStepController.handle(", runtime)
        target = TARGET_KOTLIN.read_text("utf-8")
        self.assertEqual(0, target.count("SmartisaxInputController.handle("))
        self.assertEqual(
            1,
            target.count(
                'Class.forName("com.smartisax.browser.SmartisaxInputController")'
            ),
        )
        self.assertEqual(1, target.count("private interface Runtime"))
        self.assertEqual(1, target.count("private object AndroidRuntime : Runtime"))
        self.assertEqual(1, target.count("private interface BinderParcelRuntime"))
        self.assertEqual(1, target.count(
            "private object AndroidBinderParcelRuntime : BinderParcelRuntime"
        ))
        self.assertEqual(1, target.count("private interface InputInvoker"))
        self.assertEqual(1, target.count(
            "private object ReflectiveInputInvoker : InputInvoker"
        ))
        self.assertEqual(11, target.count("@JvmStatic"))
        for token in (
            'Settings.Global.getInt(context!!.contentResolver, key, fallback)',
            'Class.forName("android.view.WindowManagerGlobal")',
            'getDeclaredMethod("handle", JSONObject::class.java)',
            "method.setAccessible(true)",
            "method.invoke(null, body) as JSONObject",
            "java.lang.reflect.InvocationTargetException",
            'IOException("input_controller_reflection_failed", error)',
            'getDeclaredMethod("getWindowManagerService")',
            'runtime.writeInterfaceToken(data, "android.view.IWindowManager")',
            "runtime.writeInt(data, mode)",
            "runtime.writeInt(data, SIDEBAR_REASON_AGENT)",
            "val ok = runtime.transact(",
            'json.put("ok", ok)',
            "runtime.readException(reply)",
            "runtime.recycle(reply)",
            "runtime.recycle(data)",
            "fun handle(context: Context?, operation: String?, display: JSONObject?): JSONObject",
            "one_step_visibility_recovery_home_exit_enter",
            "PROGRAMMATIC_WAIT_MS = 2800L",
            "PROGRAMMATIC_RETRY_WAIT_MS = 1800L",
            "RECOVERY_EXIT_WAIT_MS = 1000L",
            "RECOVERY_ENTER_WAIT_MS = 3000L",
            "FALLBACK_WAIT_MS = 1400L",
            "STATE_POLL_MS = 120L",
            'put("key", "BACK")',
            'put("key", "HOME")',
            'put("duration", 360)',
            "Thread.currentThread().interrupt()",
            '@Suppress("DEPRECATION")',
        ):
            self.assertIn(token, target)
        compatibility = COMPAT.read_text("utf-8")
        for token in (
            "transact:2001:0:data:reply",
            "readException:reply",
            "recycle:reply",
            "recycle:data",
            "new InvocationTargetException(cause)",
            "input_controller_invoke_failed",
            "safe_input_must_not_catch_error",
            "1120L",
            "3120L",
            "1400L",
            '"failureReason", "backend"',
        ):
            self.assertIn(token, compatibility)
        offline = (ROOT / "tools/r2-agent0-offline-tests.py").read_text("utf-8")
        self.assertIn(
            'one_step_path = exactly_one_source(SRC, "SmartisaxOneStepController")',
            offline,
        )
        self.assertIn(
            'require(one_step_path.suffix == ".kt", "Kotlin SmartisaxOneStepController owner")',
            offline,
        )
    def test_kotlin_lint_lineage_is_exact(self):
        issues = ET.parse(BASELINE).getroot().findall("issue")
        self.assertEqual(52, len(issues))
        found = []
        for issue in issues:
            location = issue.find("location")
            if location is not None and location.attrib.get("file", "").endswith(
                    "SmartisaxOneStepController.kt"):
                found.append((issue, location))
        self.assertEqual(2, len(found))
        by_id = {issue.attrib["id"]: (issue, location) for issue, location in found}
        discouraged, discouraged_location = by_id["DiscouragedPrivateApi"]
        private, private_location = by_id["PrivateApi"]
        self.assertEqual(
            ("55", "33"),
            (discouraged_location.attrib["line"], discouraged_location.attrib["column"]),
        )
        self.assertEqual(
            ("54", "31"),
            (private_location.attrib["line"], private_location.attrib["column"]),
        )
        self.assertIn("getWindowManagerService", discouraged.attrib["errorLine1"])
        self.assertIn("WindowManagerGlobal", private.attrib["errorLine1"])
        baseline_text = BASELINE.read_text("utf-8")
        self.assertNotIn("SmartisaxOneStepController.java", baseline_text)
        self.assertEqual(2, baseline_text.count("SmartisaxOneStepController.kt"))


if __name__ == "__main__":
    unittest.main()
