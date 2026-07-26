from __future__ import annotations

import hashlib
import pathlib
import re
import unittest
import zipfile


ROOT = pathlib.Path(__file__).resolve().parents[1]
SRC = ROOT / "apps/SmartisaxShell/src/com/smartisax/browser"
TEST = (
    ROOT
    / "apps/SmartisaxShell/test/com/smartisax/browser"
    / "SmartisaxWebRtcRuntimeCompatibilityTest.java"
)
JAVA_OWNER = SRC / "SmartisaxWebRtcRuntime.java"
KOTLIN_OWNER = SRC / "SmartisaxWebRtcRuntime.kt"
PROJECTION = SRC / "SmartisaxProjectionCapture.kt"
AAR = (
    ROOT
    / "third_party/webrtc-sdk/android/125.6422.07"
    / "webrtc-sdk-android-125.6422.07.aar"
)

EXPECTED_LEGACY = [
    "outerAndNestedJavaAbiStayCompatible",
    "callerSitesStayOuterInvokestatic",
    "statusJsonOrderAndDefaultsStayExact",
    "configJsonEnvelopeOrderAndDefaultsStayExact",
    "updateConfigEnvelopeAliasesAndChangedFlagStayExact",
    "updateConfigClampsWidthsFpsBitratesAndBackend",
    "closeSessionsAllMissingAndEmptySemanticsStayExact",
    "missingOfferReturnsExactJsonWithoutInitialization",
    "runtimeConfigDefaultsLimitsAndJsonOrderStayExact",
    "runtimeConfigPacingBurstAndMediaTailPoliciesStayExact",
    "runtimeConfigTargetSizingKeepsFloatRoundAndEvenFloor",
    "selectedVideoCodecUsesFirstVideoPayloadAndMissingFallback",
    "candidatesJsonPreservesOrderAndFieldShape",
    "peerObserverIceCompletionAndCandidateCollectionStayExact",
    "peerObserverInputStatusDefaultsAndClosedStateStayExact",
    "awaitSdpObserverSuccessFailureTimeoutAndInterruptBoundaries",
    "projectionDisplayGuardUnavailableReleaseAndJsonStayExact",
    "capturePumpInterfaceAndBackendMetadataStayExact",
    "screenFramePumpLifecycleAndFallbackMetadataStayExact",
    "projectionPumpInitialDimensionsAndCadenceMathStayExact",
    "frameBoostBeforeStartIsNoOp",
    "readableArgb8888KeepsOrCopiesExactConfig",
    "bitmapToI420KeepsEvenCropBt601AndReleaseOwnership",
    "cleanupAndSessionJsonOrderStayExact",
]

EXPECTED_SEAMS = [
    "factoryInitializationIsOnceAndKeepsExactOptions",
    "peerConnectionConfigurationKeepsHostOnlyUnifiedPlanPolicy",
    "answerOrdersRemoteCreateLocalIceGuardPumpAndJson",
    "answerFailureClosesPartialResourcesBeforeRethrow",
    "sdpWaitMapsTimeoutFailureAndInterruptExactly",
    "iceCandidateAggregationKeepsOrderAndJsonShape",
    "dataChannelClassificationUsesMoveLabelAndRegistersObserver",
    "pingAckKeepsTimingSeqClientAndResultOrder",
    "inputHandlerAndThrowableAckEnvelopesStayExact",
    "dataChannelCloseOrdersCloseThenUnregisterAndSwallowsRuntime",
    "runtimeSessionCloseKeepsPumpGuardChannelPeerTrackSourceOrder",
    "projectionPumpStartKeepsProjectionTextureDisplayCallbackOrder",
    "projectionPumpStartFailureCleansPartialResourcesAndWrapsCause",
    "projectionFrameRetainFreshTimestampReleaseAndDropSpacingStayExact",
    "projectionStopKeepsTickerListenerDisplaySurfaceProjectionHelperObserverOrder",
    "continuityTickerCoalescesPendingAndKeepsFullFrameSpacing",
    "normalUrgentAndBurstBoostSchedulingKeepsTokensAndCounters",
    "bitmapPumpCaptureScaleConvertFrameReleaseAndRecycleStayExact",
]


def sha256(path: pathlib.Path) -> str:
    return hashlib.sha256(path.read_bytes()).hexdigest()


class SmartisaxWebRtcRuntimeMigrationTest(unittest.TestCase):
    def test_legacy_owner_counts_and_frozen_hashes_match_reviewed_head(self) -> None:
        self.assertFalse(JAVA_OWNER.exists())
        self.assertTrue(KOTLIN_OWNER.is_file())
        self.assertEqual(
            "ec5c994fd6077ba40df00ebb7fc7bdc249f729c9bef727a9244eca0722549d92",
            sha256(KOTLIN_OWNER),
        )
        self.assertEqual(
            "90a31e59263d896fb3af40008339eb71c2cda127d5cea98cda09273e80b515b8",
            sha256(PROJECTION),
        )
        source_root = ROOT / "apps/SmartisaxShell/src"
        java = sorted(source_root.rglob("*.java"))
        kotlin = sorted(source_root.rglob("*.kt"))
        self.assertEqual((0, 0, 39), (
            len(java),
            sum(len(path.read_text("utf-8").splitlines()) for path in java),
            len(kotlin),
        ))
        source = KOTLIN_OWNER.read_text("utf-8")
        self.assertIn("internal class SmartisaxWebRtcRuntime private constructor()", source)
        self.assertEqual(9, source.count("@JvmStatic"))
        for seam in (
            "FactoryRuntime",
            "PeerConnectionRuntime",
            "SdpWaitRuntime",
            "DataChannelRuntime",
            "SessionRuntime",
            "BitmapRuntime",
            "ProjectionRuntime",
        ):
            self.assertIn(f"private interface {seam}", source)
        self.assertNotIn("kotlinx.coroutines", source)
        self.assertNotIn("GlobalScope", source)

    def test_portal_projection_touch_activity_manifest_sdk_callers_are_frozen(self) -> None:
        expected = {
            SRC / "DevicePortalService.kt":
                "df38046e5fe4a851187f70ea09b30cc53e6cb8dfbf8b353ffe17ef30cb93fac9",
            SRC / "SmartisaxTouchMarker.kt":
                "ff5d8cf4edd8c2e6e5af237de1fe0a135af944615de75cf0c20e69f4bb632b78",
            SRC / "SmartisaxInputController.kt":
                "d049144c0ef78577d788d1927788972f5f4cb0ccd03e6b96473b0bbbc74d6b49",
            SRC / "ShellBridge.kt":
                "35f72284e5b3e3ed191a489e30fab228ba6b1a7f41660fd199a6bd9aecf36eef",
            SRC / "PortalBootReceiver.kt":
                "8a9952e5485e439317461540d610403389089d4fed4606e9e09885ed79f414d7",
            SRC / "SmartisaxAgentProvider.kt":
                "972f07ec4007d06bf789f2eb8927002945a5b77989d5469c9ea9e81135b5a79d",
            ROOT / "apps/SmartisaxShell/AndroidManifest.xml":
                "c13ccbac70130fdacbe1f267c63136f95dc31d171c35e09c72450370f8ace916",
            ROOT / "apps/SmartisaxShell/src/gradle/AndroidManifest.xml":
                "a72fd9425a30ce874154807977e6b346ac5c0de04467e13e0f73733b1ca9f846",
            ROOT / "apps/SmartisaxShell/privapp-permissions-com.smartisax.browser.xml":
                "d9aef451755ab12b8065d9b1e8ac696705421146e76f3ba09b60e37534870d6f",
            ROOT / "apps/SmartisaxShell/build.gradle.kts":
                "90a4c4079521a013321ecf87b6a3534d6bb4cd0406a6ba89e593ea8985759003",
        }
        self.assertEqual(
            {str(path.relative_to(ROOT)): digest for path, digest in expected.items()},
            {str(path.relative_to(ROOT)): sha256(path) for path in expected},
        )
        self.assertIn(
            sha256(ROOT / "tools/r2-agent0-offline-tests.py"),
            {
                "3550107d6ab8d96d488ef38b949c08da2f6e7dee0bd2478d29ff355cb2157bdd",
                "d4fac4acf262565de428ca304d8d3bd6e7d421c1a522da8d5c7c0cd942fa7c83",
                "ea0dfaba04abb7157ccdb67d8e009fc296007a28c36cf4d12e4bc4f8d0a16143",
                "e0161747b3b749f4801992c8794fd203849a064f2940fadf6f751a7ece5c8e21",
                "7a1deaebe311bbb53a037c1da34fa48bee23a2021c8a438eecbb3046bfa5e6d1",
                "e687d4b6e9cc62f144d0b5f548317243d8789dacdd08b8162f5491f3f01f57d7",
                "4a60b9b6bd55808280593589503a0ebae05bb09bb3f96aeb6c82f7ea41f14aed",
                "43f6c53dd34a5583fa85fb9c8eb6e7288a132b4b45b08ca94caf0cb3e4353a12",
                "0560aad097d148af1b488519b4ba5b578504eb30f2a32f52f41fc2f286cea68a",
                "4004383e25cb3753f5da8c80d4e5d88530d76c886040d7e44784b1a48d20f630",
                "88eb15f2a1e4823b0493e28fc2d3f4bcfa80905e2fd2a6f9cf4076ec0680eea0",
            },
        )
        self.assertEqual(
            "3ba37921134fa2bb9141e1a97cc59b408ffb90c7783f01b6d49ce2167bb9c69d",
            sha256(AAR),
        )
        with zipfile.ZipFile(AAR) as archive:
            abis = sorted({
                name.split("/")[1]
                for name in archive.namelist()
                if name.startswith("jni/") and name.endswith("/libjingle_peerconnection_so.so")
            })
        self.assertEqual(["arm64-v8a", "armeabi-v7a", "x86", "x86_64"], abis)

    def test_exact_legacy_suite_abi_and_lint_lineage_are_frozen(self) -> None:
        text = TEST.read_text("utf-8")
        names = re.findall(r"@Test\s+public void\s+(\w+)\(", text)
        self.assertEqual(EXPECTED_LEGACY + EXPECTED_SEAMS, names)
        self.assertEqual(42, len(set(names)))
        self.assertEqual(
            "1c1b3c30b6f4e1f412b2a330788cee470bf20c9326bd5252c17381c26bd1ee6e",
            sha256(TEST),
        )
        source = KOTLIN_OWNER.read_text("utf-8")
        for bridge in (
            "statusJson",
            "requestInputFrameBoost",
            "requestUrgentInputFrameBoost",
            "requestInputFrameBoostBurst",
            "configJson",
            "captureProbeJson",
            "updateConfig",
            "closeSessions",
            "answer",
        ):
            self.assertRegex(source, rf"@JvmStatic[\s\S]{{0,160}}\bfun {bridge}\(")
        self.assertIn("internal interface FrameProvider", source)
        self.assertIn("internal fun interface InputHandler", source)
        baseline = (ROOT / "apps/SmartisaxShell/lint-baseline.xml").read_text("utf-8")
        legacy_lint = (
            'file="src/com/smartisax/browser/SmartisaxWebRtcRuntime.java"\n'
            '            line="931"\n'
            '            column="43"'
        )
        integrated_lint = (
            'file="src/com/smartisax/browser/SmartisaxWebRtcRuntime.kt"\n'
            '            line="1232"\n'
            '            column="39"'
        )
        self.assertEqual(1, int(legacy_lint in baseline) + int(integrated_lint in baseline))
        self.assertIn(
            sha256(ROOT / "apps/SmartisaxShell/lint-baseline.xml"),
            {
                "b9c488c0fa0d51d389a686673b2e141ad2ef56f7670ed0af1a3c637dd8e94fbe",
                "9a35538db0ab1fcd24422f6a500e9e4bd336f98539cd376d1c90cdcdffc98978",
                "3b4f5b98e814ecb8391ec9944574274abfb5282ba0f15283fa35e45c5e716269",
                "505f317b65c8bf4e18f013c423708c8f4f215e743a0870cb9b09edf878416c2c",
            },
        )


if __name__ == "__main__":
    unittest.main()
