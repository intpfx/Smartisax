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
        self.assertEqual((7, 4276, 26), (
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
            SRC / "DevicePortalService.java":
                "7fd2bcc982e408759d97119b079521e2986d6fef32bbf81e66356d8dfaa863a3",
            SRC / "SmartisaxTouchMarker.java":
                "7aacc6fea710fb5b9fe763cecbb3868d817dfb91d97d503246a696bf06e4af1e",
            SRC / "SmartisaxInputController.kt":
                "0c51a676a5a4806913c45ab59ba91c76a971d69e67d3c271f4647e73134ccfe2",
            SRC / "ShellActivity.java":
                "9086655f3031c25647d64aee55540c96c8d0f225ad6610c3c2665cfb5585c478",
            SRC / "ShellBridge.kt":
                "b95a18ec3dcf9799bf3160bf1ed6c85c6a950e11ccad17db733415d19ad0cee1",
            SRC / "PortalBootReceiver.java":
                "7cced1c5e53a1172a5cc4f833c8fb226401af959dd3faec432b99f8d666c91a7",
            SRC / "SmartisaxAgentProvider.kt":
                "c8b035a7187458378310674c6736ffd72daaeef5d8e5ab36ade702e19af0d09a",
            ROOT / "apps/SmartisaxShell/AndroidManifest.xml":
                "652b6b7493038815829a2f18f7402b3f168cd3ef98f9b9603f194ceb8d90a22a",
            ROOT / "apps/SmartisaxShell/src/gradle/AndroidManifest.xml":
                "a72fd9425a30ce874154807977e6b346ac5c0de04467e13e0f73733b1ca9f846",
            ROOT / "apps/SmartisaxShell/privapp-permissions-com.smartisax.browser.xml":
                "971a662c26b1012b2fe6eaf14e1d4cd8e440835aca45b76d4a5d1874d78c1fb7",
            ROOT / "apps/SmartisaxShell/build.gradle.kts":
                "b3e4c2edd38ad923b3237fe13842a2fdd60b8f6165fd0f5e03712d36e8a28327",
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
            "e3e4cf3a43a27a2818409f3538622ad9ad9282890725831f278b7f07b5ef00ac",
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
            },
        )


if __name__ == "__main__":
    unittest.main()
