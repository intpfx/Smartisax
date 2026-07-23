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
TARGET_SHA = "a5d1df9e1d5595543c398dd90bd81e4dd8ea5b3c18a296b0237b923b64ea17a7"
FROZEN = {
    SRC / "SmartisaxAgentRuntime.java": "9cb61ab450ddf463d856d376f85cd51712066ab98a459a185a67d205d48e208f",
    SRC / "SmartisaxInputController.kt": "0c51a676a5a4806913c45ab59ba91c76a971d69e67d3c271f4647e73134ccfe2",
    SRC / "SmartisaxAccessibilityService.java": "07874a2b61b84fc3764964d8eda51aad0b34dcac0f4b5e39bad42e9b8f24cd1d",
    SRC / "SmartisaxAgentProvider.kt": "c8b035a7187458378310674c6736ffd72daaeef5d8e5ab36ade702e19af0d09a",
    SRC / "DevicePortalService.java": "7fd2bcc982e408759d97119b079521e2986d6fef32bbf81e66356d8dfaa863a3",
    SRC / "SmartisaxProjectionCapture.java": "cd9111d2cbbe92504925dbd195bfa1eb39a866d1b42bb1311d11b6fc8f40417e",
    SRC / "SmartisaxTouchMarker.java": "7aacc6fea710fb5b9fe763cecbb3868d817dfb91d97d503246a696bf06e4af1e",
    SRC / "SmartisaxWebRtcRuntime.java": "0d5e03251d8f8d5af4971845ffcf75af9836ff33aaa027c908c11528df9b6daf",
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


def sha256(path: pathlib.Path) -> str:
    return hashlib.sha256(path.read_bytes()).hexdigest()


class SmartisaxOneStepControllerMigrationTest(unittest.TestCase):
    def test_legacy_target_characterization_and_counts_are_exact(self):
        self.assertTrue(TARGET_JAVA.is_file())
        self.assertFalse(TARGET_KOTLIN.exists())
        self.assertEqual(TARGET_SHA, sha256(TARGET_JAVA))
        self.assertEqual(263, len(TARGET_JAVA.read_text("utf-8").splitlines()))
        compatibility = COMPAT.read_text("utf-8")
        methods = set(re.findall(r"@Test\s+public void\s+(\w+)\s*\(", compatibility))
        self.assertEqual(LEGACY_TEST_NAMES, methods)
        self.assertEqual(12, len(methods))
        for token in (
            'assertEquals(1, left.getInt("sideBarMode"));',
            'assertEquals(1, left.getInt("sideBarZoomType"));',
            'assertEquals(0, left.getInt("sidebarSwitchStatus"));',
            'assertEquals(0, right.getInt("sideBarMode"));',
            'assertEquals(2, right.getInt("sideBarZoomType"));',
            'assertEquals(0, right.getInt("sidebarSwitchStatus"));',
            'assertEquals(0, switched.getInt("sideBarMode"));',
            'assertEquals(0, switched.getInt("sideBarZoomType"));',
            'assertEquals(1, switched.getInt("sidebarSwitchStatus"));',
            'assertEquals(1, disabled.getInt("sideBarMode"));',
            'assertEquals(0, disabled.getInt("sideBarZoomType"));',
            'assertEquals(0, disabled.getInt("sidebarSwitchStatus"));',
            'SmartisaxOneStepController.handle(null, "exit", null)',
            "SmartisaxOneStepController.handle(CONTEXT, null, null)",
            'assertFalse(nullOperation.has("operation"));',
        ):
            self.assertIn(token, compatibility)
        self.assertEqual(9, len(list((ROOT / "apps/SmartisaxShell/src").rglob("*.java"))))
        self.assertEqual(6969, sum(
            len(path.read_text("utf-8").splitlines())
            for path in (ROOT / "apps/SmartisaxShell/src").rglob("*.java")
        ))
        self.assertEqual(24, len(list((ROOT / "apps/SmartisaxShell/src").rglob("*.kt"))))

    def test_runtime_input_and_ten_neighbors_are_frozen(self):
        for path, expected in FROZEN.items():
            self.assertEqual(expected, sha256(path), path)
        runtime = (SRC / "SmartisaxAgentRuntime.java").read_text("utf-8")
        self.assertEqual(2, runtime.count("SmartisaxOneStepController.systemStateJson(context)"))
        self.assertEqual(
            1,
            runtime.count(
                "SmartisaxOneStepController.handle(context, action.operation, display)"
            ),
        )
        target = TARGET_JAVA.read_text("utf-8")
        self.assertEqual(3, target.count("SmartisaxInputController.handle("))
        self.assertNotIn("Class.forName(\"com.smartisax.browser.SmartisaxOneStepController\")",
                         runtime)
        offline = (ROOT / "tools/r2-agent0-offline-tests.py").read_text("utf-8")
        self.assertIn(
            'one_step = (SRC / "SmartisaxOneStepController.java").read_text(encoding="utf-8")',
            offline,
        )
        plan = PLAN.read_text("utf-8")
        for token in (
            "boolean transactResult = true;",
            "return transactResult;",
            "falseResult.transactResult = false;",
            'assertTrue(successfulRequest.getBoolean("ok"));',
            'assertFalse(falseRequest.getBoolean("ok"));',
            'assertEquals("IWindowManager.transact(2001)", falseRequest.getString("method"));',
            "assertEquals(success.events, falseResult.events);",
            '"fun handle(context: Context?, operation: String?, display: JSONObject?): JSONObject",',
        ):
            self.assertIn(token, plan)

    def test_legacy_lint_lineage_is_exact(self):
        issues = ET.parse(BASELINE).getroot().findall("issue")
        self.assertEqual(60, len(issues))
        found = []
        for issue in issues:
            location = issue.find("location")
            if location is not None and location.attrib.get("file", "").endswith(
                    "SmartisaxOneStepController.java"):
                found.append((issue, location))
        self.assertEqual(2, len(found))
        by_id = {issue.attrib["id"]: (issue, location) for issue, location in found}
        discouraged, discouraged_location = by_id["DiscouragedPrivateApi"]
        private, private_location = by_id["PrivateApi"]
        self.assertEqual(
            ("135", "36"),
            (discouraged_location.attrib["line"], discouraged_location.attrib["column"]),
        )
        self.assertEqual(
            ("134", "36"),
            (private_location.attrib["line"], private_location.attrib["column"]),
        )
        self.assertIn("getWindowManagerService", discouraged.attrib["errorLine1"])
        self.assertIn("WindowManagerGlobal", private.attrib["errorLine1"])


if __name__ == "__main__":
    unittest.main()
