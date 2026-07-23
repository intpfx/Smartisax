import ast
import hashlib
import pathlib
import re
import unittest
import xml.etree.ElementTree as ET


ROOT = pathlib.Path(__file__).resolve().parents[1]
SRC = ROOT / "apps/SmartisaxShell/src/com/smartisax/browser"
TEST_SRC = ROOT / "apps/SmartisaxShell/test/com/smartisax/browser"
TARGET_JAVA = SRC / "SmartisaxAccessibilityService.java"
TARGET_KOTLIN = SRC / "SmartisaxAccessibilityService.kt"
COMPAT = TEST_SRC / "SmartisaxAccessibilityServiceCompatibilityTest.java"
PLAN = ROOT / "docs/superpowers/plans/2026-07-23-smartisax-kotlin-accessibility-service.md"
BASELINE = ROOT / "apps/SmartisaxShell/lint-baseline.xml"
LEGACY_TEST_NAMES = {
    "publicComponentLifecycleAndVolatileIdentityAbiStayExact",
    "fourStaticJavaEntriesHaveExactDescriptorsAndNoThrows",
    "containsServiceUsesExactColonSeparatedTokens",
    "settingsAppendAndEnableWritesStayExact",
    "disconnectedTreeKeepsOrderedBaseOnlyShape",
    "disconnectedSummaryTargetAndClickShapesStayExact",
    "trimClassWindowTypeAndShortReasonStayExact",
    "nodeJsonKeepsOrderOmissionTrimmingBoundsAndFlags",
    "nodeIdUsesExactUtf8Sha1TupleAndPath",
    "oneStepAndSettingsClassificationStayExact",
    "traversalBoundsUsefulRulesAndNoWindowRecycleContractStayExact",
    "eventInterruptAndJsonPutFailureBoundariesStayNoOp",
}
SEAM_TEST_NAMES = {
    "seamLifecyclePublishesIdentityBeforeInfoAndClearsByIdentity",
    "seamSettingsColonWritesSwallowExceptionButPropagateError",
    "seamTreeCombinesActiveAndWindowRootsIncludingDuplicates",
    "seamTraversalIncludesDepthEightCapsAt120AndRecyclesAcquisitions",
    "seamWindowNullAndRuntimeErrorsKeepExactJson",
    "seamFindReturnsCopyAndRecyclesSearchOwnership",
    "seamClickClimbsAncestorAndRecyclesEveryOwnedNode",
    "seamClickFailureEnvelopesAndWindowSearchErrorsStayExact",
    "seamTargetSummaryCountsSamplesOrdersAndOmitsBounds",
    "seamNodeWindowHashTrimAndErrorJsonStayExact",
}
FROZEN = {
    SRC / "SmartisaxAgentRuntime.java":
        "9cb61ab450ddf463d856d376f85cd51712066ab98a459a185a67d205d48e208f",
    ROOT / "apps/SmartisaxShell/AndroidManifest.xml":
        "652b6b7493038815829a2f18f7402b3f168cd3ef98f9b9603f194ceb8d90a22a",
    ROOT / "apps/SmartisaxShell/res/xml/smartisax_accessibility_service.xml":
        "3bb1b6decfed28d75376235e4b495ed6edf08bf74f1b91ab9d04d1ba65ac7699",
    ROOT / "apps/SmartisaxShell/build.gradle.kts":
        "b3e4c2edd38ad923b3237fe13842a2fdd60b8f6165fd0f5e03712d36e8a28327",
    BASELINE:
        "c0d1d0b4f6a00c09fa96f5e57561a67e2b3279e08286c11cff75817d77440942",
}


def sha256(path):
    return hashlib.sha256(path.read_bytes()).hexdigest()


def python_test_count():
    count = 0
    for path in (ROOT / "tests").glob("test_r2_smartisax_*.py"):
        tree = ast.parse(path.read_text("utf-8"))
        count += sum(
            isinstance(node, (ast.FunctionDef, ast.AsyncFunctionDef))
            and node.name.startswith("test_")
            for node in ast.walk(tree)
        )
    return count


class SmartisaxAccessibilityServiceMigrationTest(unittest.TestCase):
    def test_kotlin_owner_fixture_and_publication_contract_are_exact(self):
        self.assertFalse(
            TARGET_JAVA.exists(), f"deleted Java owner still present: {TARGET_JAVA}"
        )
        self.assertTrue(TARGET_KOTLIN.is_file())
        self.assertTrue(COMPAT.is_file())
        methods = set(re.findall(
            r"@Test\s+public void\s+(\w+)\s*\(", COMPAT.read_text("utf-8")
        ))
        self.assertEqual(LEGACY_TEST_NAMES | SEAM_TEST_NAMES, methods)
        self.assertEqual(22, len(methods))
        target = TARGET_KOTLIN.read_text("utf-8")
        self.assertEqual(4, target.count("@JvmStatic"))
        self.assertNotIn("@Throws", target)
        for token in (
            "class SmartisaxAccessibilityService : AccessibilityService()",
            "@Volatile",
            "private var activeService: SmartisaxAccessibilityService? = null",
            "private interface Runtime",
            "private interface ServiceHandle",
            "private interface WindowHandle",
            "private interface NodeHandle",
            "private interface LifecycleRuntime",
            "private object AndroidRuntime : Runtime",
            "private object AndroidLifecycleRuntime : LifecycleRuntime",
            "private fun adaptWindows(",
            "windows?.mapNotNull",
            "trim { it <= ' ' }",
            "MAX_NODES = 120",
            "MAX_DEPTH = 8",
            "android_accessibility_active_plus_windows",
            "accessibility_service_not_connected",
            "accessibility_node_not_found",
            "accessibility_node_not_clickable",
            "accessibility_click_rejected",
        ):
            self.assertIn(token, target)

    def test_final_counts_and_repository_totals_are_exact(self):
        production = ROOT / "apps/SmartisaxShell/src"
        self.assertEqual(7, len(list(production.rglob("*.java"))))
        self.assertEqual(
            6125,
            sum(len(path.read_text("utf-8").splitlines())
                for path in production.rglob("*.java")),
        )
        self.assertEqual(26, len(list(production.rglob("*.kt"))))
        self.assertEqual(49, python_test_count())
        files = list(
            (ROOT / "apps/SmartisaxShell/build/test-results/testDebugUnitTest")
            .glob("TEST-*.xml")
        )
        self.assertEqual(31, len(files))

    def test_kotlin_abi_runtime_manifest_xml_lint_and_frozen_files_are_exact(self):
        self.assertTrue(TARGET_KOTLIN.is_file())
        for path, expected in FROZEN.items():
            self.assertEqual(expected, sha256(path), path)
        runtime = (SRC / "SmartisaxAgentRuntime.java").read_text("utf-8")
        self.assertEqual(
            1, runtime.count("SmartisaxAccessibilityService.treeJson(context)")
        )
        self.assertEqual(
            1, runtime.count("SmartisaxAccessibilityService.clickNode(context, action.nodeId)")
        )
        self.assertEqual(
            1, runtime.count("SmartisaxAccessibilityService.summaryJson(context)")
        )
        self.assertEqual(
            1, runtime.count("SmartisaxAccessibilityService.targetSummaryJson(context)")
        )
        self.assertEqual(60, len(ET.parse(BASELINE).getroot().findall("issue")))
        self.assertNotIn("SmartisaxAccessibilityService", BASELINE.read_text("utf-8"))
        manifest = (ROOT / "apps/SmartisaxShell/AndroidManifest.xml").read_text("utf-8")
        config = (
            ROOT / "apps/SmartisaxShell/res/xml/smartisax_accessibility_service.xml"
        ).read_text("utf-8")
        self.assertIn('android:name=".SmartisaxAccessibilityService"', manifest)
        self.assertIn(
            'android:permission="android.permission.BIND_ACCESSIBILITY_SERVICE"',
            manifest,
        )
        for token in (
            'android:accessibilityEventTypes="typeWindowStateChanged|'
            'typeWindowContentChanged|typeWindowsChanged"',
            'android:accessibilityFeedbackType="feedbackGeneric"',
            'android:accessibilityFlags="flagReportViewIds|'
            'flagRetrieveInteractiveWindows|flagIncludeNotImportantViews"',
            'android:notificationTimeout="80"',
            'android:canRetrieveWindowContent="true"',
            'android:canPerformGestures="false"',
        ):
            self.assertIn(token, config)


if __name__ == "__main__":
    unittest.main()
