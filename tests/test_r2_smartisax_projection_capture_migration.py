import hashlib
import pathlib
import re
import unittest
import xml.etree.ElementTree as ET


ROOT = pathlib.Path(__file__).resolve().parents[1]
SRC = ROOT / "apps/SmartisaxShell/src/com/smartisax/browser"
TARGET_JAVA = SRC / "SmartisaxProjectionCapture.java"
TARGET_KOTLIN = SRC / "SmartisaxProjectionCapture.kt"
COMPAT = ROOT / (
    "apps/SmartisaxShell/test/com/smartisax/browser/"
    "SmartisaxProjectionCaptureCompatibilityTest.java"
)
BASELINE = ROOT / "apps/SmartisaxShell/lint-baseline.xml"
FROZEN = {
    TARGET_JAVA: "cd9111d2cbbe92504925dbd195bfa1eb39a866d1b42bb1311d11b6fc8f40417e",
    SRC / "SmartisaxWebRtcRuntime.java":
        "0d5e03251d8f8d5af4971845ffcf75af9836ff33aaa027c908c11528df9b6daf",
    SRC / "DevicePortalService.java":
        "7fd2bcc982e408759d97119b079521e2986d6fef32bbf81e66356d8dfaa863a3",
    SRC / "SmartisaxAgentProvider.kt":
        "c8b035a7187458378310674c6736ffd72daaeef5d8e5ab36ade702e19af0d09a",
    ROOT / "apps/SmartisaxShell/AndroidManifest.xml":
        "652b6b7493038815829a2f18f7402b3f168cd3ef98f9b9603f194ceb8d90a22a",
    ROOT / "apps/SmartisaxShell/privapp-permissions-com.smartisax.browser.xml":
        "971a662c26b1012b2fe6eaf14e1d4cd8e440835aca45b76d4a5d1874d78c1fb7",
    ROOT / "apps/SmartisaxShell/build.gradle.kts":
        "b3e4c2edd38ad923b3237fe13842a2fdd60b8f6165fd0f5e03712d36e8a28327",
    ROOT / "tools/r2-build-services-portal5j-projection-permissions-jar.sh":
        "7926eb9f806f7d90b0928314e029d63a495185661c0f45ddadbefc639b42388c",
}
LEGACY_TEST_NAMES = (
    "outerAndStaticJavaAbiStayCompatible",
    "probeMetadataAndTopLevelOrderStayExact",
    "probePermissionAndCreationFailuresRemainIndependent",
    "displayNullFallbackTargetsAndOrderStayExact",
    "displayScalingUsesFloatMathRoundAndEvenAdjustment",
    "classProbeKeepsSuccessAndFailurePairOrdering",
    "classesJsonKeepsAllSixNamesAndOrder",
    "projectionBinderAcceptsOnlyBinderAndKeepsExactError",
    "transactFalseUsesCodeSpecificErrorAndZeroFlags",
    "transactTrueReadsReplyException",
    "intentConversionSwallowsInvalidTokenAndNullContext",
    "serviceFailuresKeepPublicIOExceptionAndExceptionBoundaries",
)


class SmartisaxProjectionCaptureMigrationTest(unittest.TestCase):
    def test_legacy_owner_counts_and_frozen_hashes_match_reviewed_base(self):
        self.assertTrue(TARGET_JAVA.is_file())
        self.assertFalse(TARGET_KOTLIN.exists())
        self.assertEqual(9, len(list((ROOT / "apps/SmartisaxShell/src").rglob("*.java"))))
        self.assertEqual(
            6969,
            sum(
                len(path.read_text("utf-8").splitlines())
                for path in (ROOT / "apps/SmartisaxShell/src").rglob("*.java")
            ),
        )
        self.assertEqual(24, len(list((ROOT / "apps/SmartisaxShell/src").rglob("*.kt"))))
        for path, expected in FROZEN.items():
            self.assertEqual(expected, hashlib.sha256(path.read_bytes()).hexdigest(), path)

    def test_callers_binder_intent_probe_and_math_contract_are_frozen(self):
        owner = TARGET_JAVA.read_text("utf-8")
        webrtc = (SRC / "SmartisaxWebRtcRuntime.java").read_text("utf-8")
        self.assertEqual(1, webrtc.count("SmartisaxProjectionCapture.probe("))
        self.assertEqual(1, webrtc.count("SmartisaxProjectionCapture.createMediaProjection("))
        self.assertNotIn("SmartisaxProjectionCapture$Companion", webrtc)
        ordered_tokens = (
            "data.writeInterfaceToken(DESCRIPTOR);",
            "data.writeInt(Process.myUid());",
            "data.writeString(context.getPackageName());",
        )
        for token in ordered_tokens:
            self.assertIn(token, owner)
        self.assertIn("TRANSACTION_HAS_PROJECTION_PERMISSION = 1", owner)
        self.assertIn("TRANSACTION_CREATE_PROJECTION = 2", owner)
        self.assertIn("data.writeInt(TYPE_SCREEN_CAPTURE);", owner)
        self.assertIn("data.writeInt(1);", owner)
        self.assertIn("reply.readException();", owner)
        self.assertIn("reply.readInt() != 0", owner)
        self.assertIn("reply.readStrongBinder()", owner)
        self.assertIn("reply.recycle();\n            data.recycle();", owner)
        self.assertIn("Activity.RESULT_OK", owner)
        self.assertIn(
            '"android.media.projection.extra.EXTRA_MEDIA_PROJECTION"',
            owner,
        )
        self.assertIn(
            "return even(Math.round(width * (displayHeight / (float) displayWidth)));",
            owner,
        )
        self.assertIn('json.put("permission", permission);', owner)
        self.assertLess(
            owner.index('json.put("permission", permission);'),
            owner.index("MediaProjection projection = createMediaProjection(context);"),
        )

    def test_exact_legacy_suite_and_lint_lineage_are_frozen(self):
        test = COMPAT.read_text("utf-8")
        names = re.findall(r"@Test\s+public void\s+(\w+)\(", test)
        self.assertEqual(list(LEGACY_TEST_NAMES), names)
        self.assertEqual(12, len(names))
        issues = ET.parse(BASELINE).getroot().findall("issue")
        self.assertEqual(60, len(issues))
        projection = []
        for issue in issues:
            location = issue.find("location")
            if location is not None and location.attrib.get("file", "").endswith(
                "SmartisaxProjectionCapture.java"
            ):
                projection.append(
                    (issue.attrib["id"], issue.attrib["message"], location.attrib)
                )
        self.assertEqual(
            ["DiscouragedPrivateApi", "PrivateApi"],
            [issue_id for issue_id, _message, _location in projection],
        )
        self.assertEqual(
            ["122", "121"],
            [location["line"] for _, _, location in projection],
        )


if __name__ == "__main__":
    unittest.main()
