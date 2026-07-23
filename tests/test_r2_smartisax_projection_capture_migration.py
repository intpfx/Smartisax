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
SEAM_TEST_NAMES = (
    "permissionTransactionKeepsPayloadReplyAndRecycleOrder",
    "permissionFalseTransactKeepsExactErrorAndRecycleOrder",
    "createTransactionKeepsTypePermanentReplyAndRecycleOrder",
    "createNullBinderErrorsOnlyAfterBothParcelsRecycle",
    "replyExceptionRecyclesPermissionAndCreateParcels",
    "serviceLookupRejectsNullAndNonBinderWithExactNameAndError",
    "intentBridgeKeepsExtraResultServiceAndSwallowedFailures",
    "publicCreateSeamKeepsNullIoAndWrappedThrowableBoundaries",
    "probeSeamKeepsOrderIndependentFailuresAndStopPolicy",
    "classDisplayAndFloatRoundSeamsKeepExactOrderingAndFailures",
)


class SmartisaxProjectionCaptureMigrationTest(unittest.TestCase):
    def test_legacy_owner_counts_and_frozen_hashes_match_reviewed_base(self):
        self.assertFalse(TARGET_JAVA.exists())
        self.assertTrue(TARGET_KOTLIN.is_file())
        self.assertEqual(8, len(list((ROOT / "apps/SmartisaxShell/src").rglob("*.java"))))
        self.assertEqual(
            6755,
            sum(
                len(path.read_text("utf-8").splitlines())
                for path in (ROOT / "apps/SmartisaxShell/src").rglob("*.java")
            ),
        )
        self.assertEqual(25, len(list((ROOT / "apps/SmartisaxShell/src").rglob("*.kt"))))
        for path, expected in FROZEN.items():
            self.assertEqual(expected, hashlib.sha256(path.read_bytes()).hexdigest(), path)

    def test_callers_binder_intent_probe_and_math_contract_are_frozen(self):
        owner = TARGET_KOTLIN.read_text("utf-8")
        webrtc = (SRC / "SmartisaxWebRtcRuntime.java").read_text("utf-8")
        self.assertEqual(1, webrtc.count("SmartisaxProjectionCapture.probe("))
        self.assertEqual(1, webrtc.count("SmartisaxProjectionCapture.createMediaProjection("))
        self.assertNotIn("SmartisaxProjectionCapture$Companion", webrtc)
        self.assertNotIn("SmartisaxProjectionCapture.INSTANCE", webrtc)
        caller_bridges = re.findall(
            r"(?m)^        @JvmStatic\n"
            r"        @Throws\(([^)\n]+)\)\n"
            r"        fun (probe|createMediaProjection|hasProjectionPermission)\(",
            owner,
        )
        self.assertEqual(
            [
                ("JSONException::class", "probe"),
                ("IOException::class", "createMediaProjection"),
                ("Exception::class", "hasProjectionPermission"),
            ],
            caller_bridges,
        )
        private_bridges = re.findall(
            r"(?m)^        @JvmStatic\n"
            r"(?:        @Throws\([^)\n]+\)\n)?"
            r"        private fun (\w+)\(",
            owner,
        )
        self.assertEqual(
            [
                "transactOrThrow",
                "mediaProjectionFromIntent",
                "projectionBinder",
                "classesJson",
                "putClass",
                "displayJson",
                "heightFor",
                "even",
            ],
            private_bridges,
        )
        self.assertEqual(11, owner.count("@JvmStatic"))
        self.assertRegex(
            owner,
            r"fun probe\(context: Context\?, display: Point\?\): JSONObject",
        )
        self.assertRegex(
            owner,
            r"fun createMediaProjection\(context: Context\?\): MediaProjection",
        )
        self.assertRegex(
            owner,
            r"fun hasProjectionPermission\(context: Context\?\): Boolean",
        )
        self.assertEqual(
            1,
            owner.count("private class SmartisaxProjectionCapture private constructor()"),
        )
        self.assertEqual(1, owner.count("companion object"))
        for token in (
            'private const val SERVICE_NAME = "media_projection"',
            '"android.media.projection.IMediaProjectionManager"',
            "private const val TRANSACTION_HAS_PROJECTION_PERMISSION = 1",
            "private const val TRANSACTION_CREATE_PROJECTION = 2",
            "private const val TYPE_SCREEN_CAPTURE = 0",
            "data.writeInterfaceToken(DESCRIPTOR)",
            "data.writeInt(runtime.uid())",
            "data.writeString(runtime.packageName(context))",
            "data.writeInt(TYPE_SCREEN_CAPTURE)",
            "data.writeInt(1)",
            "reply.readException()",
            "reply.readInt() != 0",
            "reply.readStrongBinder()",
            '"media_projection_transact_${code}_returned_false"',
            '"media_projection_service_binder_unavailable"',
            '"createProjection_returned_null"',
            '"projection_token_is_not_binder"',
            '"media_projection_intent_returned_null"',
            '"create_media_projection_failed"',
        ):
            self.assertIn(token, owner)
        self.assertIn(
            '"android.media.projection.extra.EXTRA_MEDIA_PROJECTION"',
            owner,
        )
        self.assertIn("Activity.RESULT_OK", owner)
        self.assertLess(
            owner.index('json.put("permission", permission)'),
            owner.index("val projection = runtime.createMediaProjection(context)"),
        )
        class_names = (
            '"android.media.projection.MediaProjection"',
            '"android.media.projection.MediaProjectionManager"',
            '"android.media.projection.IMediaProjectionManager"',
            '"android.os.ServiceManager"',
            '"org.webrtc.ScreenCapturerAndroid"',
            '"org.webrtc.SurfaceTextureHelper"',
        )
        class_positions = [owner.index(name, owner.index("private fun classesJson")) for name in class_names]
        self.assertEqual(sorted(class_positions), class_positions)
        self.assertIn("java.lang.Math.round(", owner)
        self.assertIn("return if (value % 2 == 0) value else value + 1", owner)
        self.assertLess(
            owner.index("reply.recycle()"),
            owner.index('throw IOException("createProjection_returned_null")'),
        )

    def test_exact_legacy_suite_and_lint_lineage_are_frozen(self):
        test = COMPAT.read_text("utf-8")
        names = re.findall(r"@Test\s+public void\s+(\w+)\(", test)
        self.assertEqual(list(LEGACY_TEST_NAMES + SEAM_TEST_NAMES), names)
        self.assertEqual(22, len(names))
        issues = ET.parse(BASELINE).getroot().findall("issue")
        self.assertEqual(60, len(issues))
        projection = []
        for issue in issues:
            location = issue.find("location")
            if location is not None and "SmartisaxProjectionCapture." in location.attrib.get(
                "file", ""
            ):
                projection.append((issue, location))
        self.assertEqual(
            ["DiscouragedPrivateApi", "PrivateApi"],
            [issue.attrib["id"] for issue, _location in projection],
        )
        suffixes = [pathlib.Path(location.attrib["file"]).suffix for _, location in projection]
        self.assertIn(suffixes, [[".java", ".java"], [".kt", ".kt"]])
        if suffixes == [".java", ".java"]:
            self.assertEqual(
                ["122", "121"],
                [location.attrib["line"] for _, location in projection],
            )
        else:
            target_lines = TARGET_KOTLIN.read_text("utf-8").splitlines()
            for issue, location in projection:
                line = target_lines[int(location.attrib["line"]) - 1]
                self.assertEqual(line, issue.attrib["errorLine1"])
                self.assertIn("~", issue.attrib["errorLine2"])
                self.assertGreater(int(location.attrib["column"]), 0)


if __name__ == "__main__":
    unittest.main()
