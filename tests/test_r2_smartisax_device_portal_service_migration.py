from __future__ import annotations

import hashlib
import pathlib
import re
import unittest
import xml.etree.ElementTree as ET
import zipfile


ROOT = pathlib.Path(__file__).resolve().parents[1]
SRC = ROOT / "apps/SmartisaxShell/src/com/smartisax/browser"
TEST = (
    ROOT
    / "apps/SmartisaxShell/test/com/smartisax/browser"
    / "DevicePortalServiceCompatibilityTest.java"
)
JAVA_OWNER = SRC / "DevicePortalService.java"
KOTLIN_OWNER = SRC / "DevicePortalService.kt"
AGENT_PROVIDER = SRC / "SmartisaxAgentProvider.kt"
AGENT_CONFIG_TEST = (
    ROOT
    / "apps/SmartisaxShell/test/com/smartisax/browser"
    / "SmartisaxAgentConfigCompatibilityTest.java"
)
BASELINE = ROOT / "apps/SmartisaxShell/lint-baseline.xml"
AAR = (
    ROOT
    / "third_party/webrtc-sdk/android/125.6422.07"
    / "webrtc-sdk-android-125.6422.07.aar"
)
KEYSTORE = (
    ROOT
    / "hard-rom/keys/smartisax_apk.jks"
)
REVIEWED_APK = (
    ROOT
    / "hard-rom/build/apk/SmartisaxShell.apk"
)
BUILD_MANIFEST = ROOT / "hard-rom/build/apk/SmartisaxShell.SHA256SUMS.txt"

EXPECTED_LEGACY = [
    "outerAndSnapshotJavaAbiStayExact",
    "manifestBootReceiverShellBridgeAndActivityLinkageStayExact",
    "serviceLifecycleStartStopBindAndRestartPolicyStayExact",
    "snapshotFactoriesNullNormalizationUrlAndJsonOrderStayExact",
    "autoStartPreferencesAndStartIntentStayExact",
    "tokenPairingCodeAndWlanSelectionContractsStayExact",
    "portalServerConstructorClockAndSessionDefaultsStayExact",
    "portalServerStartStopSnapshotAndErrorStateStayExact",
    "acceptLoopClientThreadAndSocketClosePolicyStayExact",
    "routeMatrixAndHttpInputAbsenceStayExact",
    "optionsRootPairAndNotFoundResponsesStayExact",
    "protectedRoutesRequireExactBearerToken",
    "pairingJsonFormLockoutRotationAndSnapshotPublicationStayExact",
    "statusJsonOrderAliasesAndFailureFallbackStayExact",
    "sessionJsonOrderElapsedTimeAndRetryFieldsStayExact",
    "mediaCapabilitiesOrderDefaultsAndCodecFallbackStayExact",
    "webrtcOfferAdaptersSuccessAndThrowableEnvelopeStayExact",
    "webrtcConfigProbeSessionsUpdateAndCloseDelegationStayExact",
    "httpRequestParsingNormalizationQueryAndBodyLimitStayExact",
    "httpResponseHeadersBodyOrderingAndFlushStayExact",
    "queryFormClampAlignAndPreferredHeightStayExact",
    "displayAndScreenDelegationStayExact",
    "encoderCapabilitiesMimeProfileAndRangeShapeStayExact",
    "h264QueueDrainCsdAvccAnnexBAndEosStayExact",
    "mp4MuxerTrackSampleStopReleaseAndTempDeleteStayExact",
    "rtpPacketizationNalSplitFuASequenceTimestampAndMarkerStayExact",
    "bitmapHardwareCopyScaleRecycleAndYuvLayoutStayExact",
    "surfaceResultReflectionAndPngValidationStayExact",
    "boundedReadsFileLimitsAndAssetFallbackStayExact",
    "getpropProcessOutputTrimDestroyAndFailureStayExact",
    "errorJsonRootResultAndEncoderChoiceShapesStayExact",
    "closeQuietlySupportsOnlySocketsAndSwallowsIoFailuresStayExact",
]

EXPECTED_SEAMS = [
    "serviceLifecycleRuntimeSeamKeepsLockSingletonSnapshotAndStopSelfOrder",
    "wlanSelectionAndStartFailureKeepExactSnapshotAndNoServerPublication",
    "clockRandomSeamKeepsTokenPairCodeSessionAndRotationSemantics",
    "serverSocketSeamKeepsReuseBindBacklogAndStartFailureCleanup",
    "threadSeamKeepsAcceptAndClientNamesOneThreadPerSocket",
    "acceptLoopSeamRecordsOnlyUnexpectedIoFailureWhileRunning",
    "clientSeamKeepsFiveSecondTimeoutSingleResponseAndFinallyClose",
    "routeDispatcherSeamKeepsExactMethodPathAuthAndContentTypes",
    "pairingSeamKeepsElapsedLockoutWallClockSuccessAndPublishOrder",
    "httpWriterSeamKeepsSecurityHeadersContentLengthFlushAndBodyOrder",
    "httpWriterEffectsHaveOneSocketPortOwnerAndNoDeadCompanionWriters",
    "dependencySeamKeepsStatusSessionCapabilitiesJsonOrderAndFallbacks",
    "webrtcSeamKeepsFrameInputAdaptersBodiesAndThrowableEnvelope",
    "screenCaptureSeamKeepsPngBitmapDisplayAndOwnershipBoundaries",
    "codecSeamKeepsEncoderSelectionConfigureQueueDrainEosAndRelease",
    "muxerSeamKeepsTrackStartSampleStopReleaseReadAndDeleteOrder",
    "annexbAvccRtpSeamKeepsPacketBytesSequenceTimestampAndMarker",
    "bitmapYuvSeamKeepsHardwareCopyScaleEvenBt601AndRecycleOrder",
    "processAssetSeamKeepsGetpropReadLimitsFallbackCloseAndDestroy",
    "resourceSeamIsolatesSocketCodecMuxerStreamAndFileCloseFailures",
    "privateSeamsAddNoPublicOrInternalAbiAndCallersStayCompanionFree",
]

ROUTES = [
    ("POST", "/api/pair"),
    ("GET", "/api/status"),
    ("GET", "/api/agent/status"),
    ("GET", "/api/media/capabilities"),
    ("GET", "/api/screen.png"),
    ("GET", "/api/video/h264"),
    ("GET", "/api/video/mp4"),
    ("GET", "/api/rtp/h264"),
    ("POST", "/api/webrtc/offer"),
    ("GET", "/api/webrtc/config"),
    ("GET", "/api/webrtc/capture/probe"),
    ("POST", "/api/webrtc/config"),
    ("GET", "/api/webrtc/sessions"),
    ("POST", "/api/webrtc/close"),
]

AGENT_CONFIG_STAGES = {
    "lane-core9": (
        "2fb9180a288aadab1d9b8478121c7781c1e815a5a32a651da452d371cfad0aab",
        "3afd99646667f218bea6e601721bc1933a6ce7e0f5b27f7854af4f5cdee6558a",
        False,
        False,
    ),
    "integrated27": (
        "972f07ec4007d06bf789f2eb8927002945a5b77989d5469c9ea9e81135b5a79d",
        "e5cd0965abf7f1e7d732cd5733b65ab80b68f91d0048a84073e065bd16027cd4",
        True,
        True,
    ),
}


def sha256(path: pathlib.Path) -> str:
    return hashlib.sha256(path.read_bytes()).hexdigest()


def agent_config_stage(
    provider_digest: str,
    config_test_digest: str,
    provider_is_internal: bool,
    config_test_expects_public: bool,
) -> str:
    signature = (
        provider_digest,
        config_test_digest,
        provider_is_internal,
        config_test_expects_public,
    )
    matches = [
        name for name, expected in AGENT_CONFIG_STAGES.items()
        if signature == expected
    ]
    assert len(matches) == 1, (
        "mixed or unknown AgentConfig stage",
        signature,
        AGENT_CONFIG_STAGES,
    )
    return matches[0]


class DevicePortalServiceMigrationTest(unittest.TestCase):
    def test_device_portal_owner_inventory_payload_and_counts_match_frozen_target(
        self,
    ) -> None:
        self.assertFalse(
            JAVA_OWNER.exists(),
            "the Java owner must be deleted before final ownership GREEN",
        )
        self.assertTrue(KOTLIN_OWNER.is_file())
        source_root = ROOT / "apps/SmartisaxShell/src"
        java = sorted(source_root.rglob("*.java"))
        kotlin = sorted(source_root.rglob("*.kt"))
        self.assertEqual(
            (0, 0, 39),
            (
                len(java),
                sum(
                    len(path.read_text("utf-8").splitlines())
                    for path in java
                ),
                len(kotlin),
            ),
        )
        self.assertTrue(TEST.is_file())
        text = TEST.read_text("utf-8")
        names = re.findall(r"@Test\s+public void\s+(\w+)\(", text)
        self.assertEqual(EXPECTED_LEGACY + EXPECTED_SEAMS, names)
        self.assertEqual(53, len(set(names)))
        self.assertEqual(
            "04171b0ef406ec570a8ad03af4c7332d1dd5c0843ffd59d5245af5c67c00c04f",
            sha256(TEST),
        )
        for token in (
            "LinkOption.NOFOLLOW_LINKS",
            "isValidatedRepositoryRoot",
            "isCommonGitDirectory",
            "isLinkedWorktreeMarker",
            'startsWith("gitdir: ")',
            'gitDirectory.resolve("commondir")',
            'gitDirectory.resolve("gitdir")',
            "candidate.toRealPath()",
            "repository path escapes root",
            "assertRepositoryBoundaryValidation();",
            '"ordinary clone"',
            '"linked worktree"',
            '"empty .git marker"',
            '"empty .git directory"',
            '"symlinked .git marker"',
            '"symlinked settings marker"',
            '"source symlink escape"',
            '"parent path escape"',
            '"absolute path escape"',
        ):
            self.assertIn(token, text)
        self.assertNotIn('new File(candidate, ".git").exists()', text)
        source = KOTLIN_OWNER.read_text("utf-8")
        self.assertEqual(
            "df38046e5fe4a851187f70ea09b30cc53e6cb8dfbf8b353ffe17ef30cb93fac9",
            sha256(KOTLIN_OWNER),
        )
        for token in (
            "private enum class SharedState",
            "private val random = SecureRandom()",
            "SharedState.INSTANCE",
        ):
            self.assertIn(token, source)
        for token in (
            "private val RANDOM",
            "companion object {\n            @JvmStatic\n            private fun running",
        ):
            self.assertNotIn(token, source)
        self.assertEqual(1, source.count(".getOutputStream()"))
        self.assertEqual(1, source.count("private fun writeJson("))
        self.assertEqual(1, source.count("private fun writeBytes("))
        self.assertEqual(1, source.count("private fun writeText("))
        self.assertEqual(1, source.count("private fun writeSecurityHeaders("))
        self.assertIn("val output = socketPort.output(socket)", source)
        expected_ports = {
            "PortalRuntime": [
                "elapsedRealtime",
                "isAutoStartEnabled",
                "nextBytes",
                "nextInt",
                "setAutoStartEnabled",
                "sleep",
                "startService",
                "stopSelf",
                "wallTimeMillis",
                "wlanIpv4",
            ],
            "SocketPort": [
                "accept",
                "bind",
                "input",
                "newServerSocket",
                "output",
                "setReuseAddress",
                "setSoTimeout",
            ],
            "ThreadPort": ["start"],
            "MediaCodecPort": [
                "addMuxerTrack",
                "codecInfos",
                "configureCodec",
                "copyBitmap",
                "createCodec",
                "createMuxer",
                "createScaledBitmap",
                "createVideoFormat",
                "dequeueInputBuffer",
                "dequeueOutputBuffer",
                "formatByteBuffer",
                "getBitmapPixels",
                "inputBuffer",
                "newBufferInfo",
                "outputBuffer",
                "outputFormat",
                "queueInputBuffer",
                "recycleBitmap",
                "releaseMuxer",
                "releaseOutputBuffer",
                "setFormatInteger",
                "startCodec",
                "startMuxer",
                "stopMuxer",
                "writeMuxerSample",
            ],
            "ProcessAssetPort": [
                "cacheDirectory",
                "createTempFile",
                "destroyProcess",
                "fileLength",
                "openAsset",
                "openFile",
                "read",
                "startGetprop",
            ],
            "ResourceCloser": [
                "closeMuxer",
                "closeServerSocket",
                "closeSocket",
                "closeStream",
                "deleteFile",
                "stopAndReleaseCodec",
            ],
        }
        for name, expected_methods in expected_ports.items():
            match = re.search(
                rf"private interface {name}\s*\{{(.*?)\n    \}}",
                source,
                re.DOTALL,
            )
            self.assertIsNotNone(match, name)
            self.assertEqual(
                expected_methods,
                sorted(re.findall(r"\bfun\s+(\w+)\s*\(", match.group(1))),
                name,
            )
        routed_effects = [
            "runtime.isAutoStartEnabled(context)",
            "runtime.setAutoStartEnabled(context, enabled)",
            "runtime.startService(context, intent)",
            "portalRuntime.stopSelf(this)",
            "socketPort.newServerSocket",
            "socketPort.accept",
            "threadPort.start",
            "mediaCodecPort.createVideoFormat",
            "mediaCodecPort.configureCodec",
            "mediaCodecPort.dequeueInputBuffer",
            "mediaCodecPort.dequeueOutputBuffer",
            "mediaCodecPort.writeMuxerSample",
            "mediaCodecPort.getBitmapPixels",
            "processAssetPort.cacheDirectory",
            "processAssetPort.createTempFile",
            "processAssetPort.fileLength",
            "processAssetPort.openAsset",
            "processAssetPort.openFile",
            "processAssetPort.read",
            "processAssetPort.destroyProcess",
            "resourceCloser.closeServerSocket",
            "resourceCloser.closeSocket",
            "resourceCloser.closeStream",
            "resourceCloser.stopAndReleaseCodec",
            "resourceCloser.closeMuxer",
            "resourceCloser.deleteFile",
        ]
        for token in routed_effects:
            self.assertIn(token, source)

    def test_device_portal_callers_manifest_routes_and_http_input_absence_stay_frozen(
        self,
    ) -> None:
        self.assertTrue(
            KOTLIN_OWNER.is_file(),
            "the frozen DevicePortalService.kt payload is deliberately absent",
        )
        expected = {
            SRC / "PortalBootReceiver.kt":
                "8a9952e5485e439317461540d610403389089d4fed4606e9e09885ed79f414d7",
            SRC / "ShellBridge.kt":
                "35f72284e5b3e3ed191a489e30fab228ba6b1a7f41660fd199a6bd9aecf36eef",
            SRC / "SmartisaxWebRtcRuntime.kt":
                "ec5c994fd6077ba40df00ebb7fc7bdc249f729c9bef727a9244eca0722549d92",
            SRC / "SmartisaxProjectionCapture.kt":
                "90a31e59263d896fb3af40008339eb71c2cda127d5cea98cda09273e80b515b8",
            SRC / "SmartisaxInputController.kt":
                (
                    "d049144c0ef78577d788d1927788972f5f4cb0ccd03e6b96473b0bbbc74d6b49"
                    if KOTLIN_OWNER.is_file()
                    else
                    "0c51a676a5a4806913c45ab59ba91c76a971d69e67d3c271f4647e73134ccfe2"
                ),
            SRC / "SmartisaxAgentProvider.kt":
                "972f07ec4007d06bf789f2eb8927002945a5b77989d5469c9ea9e81135b5a79d",
            SRC / "SmartisaxTouchMarker.kt":
                "ff5d8cf4edd8c2e6e5af237de1fe0a135af944615de75cf0c20e69f4bb632b78",
            ROOT / "apps/SmartisaxShell/assets/portal/index.html":
                "f20374194317204b04ed4c07dcae892f727d5e7ccf6d5ddb1a5b9617ab3ca7bb",
            ROOT / "apps/SmartisaxShell/AndroidManifest.xml":
                "c13ccbac70130fdacbe1f267c63136f95dc31d171c35e09c72450370f8ace916",
            ROOT / "apps/SmartisaxShell/build.gradle.kts":
                "90a4c4079521a013321ecf87b6a3534d6bb4cd0406a6ba89e593ea8985759003",
        }
        self.assertEqual(
            {str(path.relative_to(ROOT)): digest for path, digest in expected.items()},
            {str(path.relative_to(ROOT)): sha256(path) for path in expected},
        )
        provider_text = AGENT_PROVIDER.read_text("utf-8")
        config_test_text = AGENT_CONFIG_TEST.read_text("utf-8")
        provider_private = (
            "private class SmartisaxAgentConfig private constructor("
            in provider_text
        )
        provider_internal = (
            "internal class SmartisaxAgentConfig private constructor("
            in provider_text
        )
        config_test_private = (
            "assertFalse(Modifier.isPublic(type.getModifiers()));"
            in config_test_text
        )
        config_test_public = (
            "assertTrue(Modifier.isPublic(type.getModifiers()));"
            in config_test_text
        )
        self.assertNotEqual(provider_private, provider_internal)
        self.assertNotEqual(config_test_private, config_test_public)
        actual_stage = agent_config_stage(
            sha256(AGENT_PROVIDER),
            sha256(AGENT_CONFIG_TEST),
            provider_internal,
            config_test_public,
        )
        self.assertIn(actual_stage, AGENT_CONFIG_STAGES)

        for provider_stage, provider_signature in AGENT_CONFIG_STAGES.items():
            for config_stage, config_signature in AGENT_CONFIG_STAGES.items():
                signature = (
                    provider_signature[0],
                    config_signature[1],
                    provider_signature[2],
                    config_signature[3],
                )
                if provider_stage == config_stage:
                    self.assertEqual(
                        provider_stage,
                        agent_config_stage(*signature),
                    )
                else:
                    with self.assertRaisesRegex(
                        AssertionError,
                        "mixed or unknown AgentConfig stage",
                    ):
                        agent_config_stage(*signature)
        source = KOTLIN_OWNER.read_text("utf-8")
        compact = re.sub(r"\s+", " ", source)
        for method, path in ROUTES:
            self.assertRegex(
                compact,
                rf'(?:"{method}".{{0,160}}"{re.escape(path)}"'
                rf'|"{re.escape(path)}".{{0,160}}"{method}")',
            )
        self.assertNotIn('"/api/input"', source)
        self.assertIn('"smartisax-input"', source)
        self.assertIn('"smartisax-input-move"', source)
        manifest = (
            ROOT / "apps/SmartisaxShell/AndroidManifest.xml"
        ).read_text("utf-8")
        self.assertIn('android:name=".DevicePortalService"', manifest)
        self.assertIn('android:exported="false"', manifest)

    def test_device_portal_shared_freezers_lint_and_release_contract_stay_frozen(
        self,
    ) -> None:
        baseline_sha = sha256(BASELINE)
        agent_sha = sha256(ROOT / "tools/r2-agent0-offline-tests.py")
        issues = ET.parse(BASELINE).getroot().findall("issue")
        self.assertEqual(53, len(issues))
        java_locations = [
            location
            for issue in issues
            for location in issue.findall("location")
            if location.attrib.get("file", "").endswith("DevicePortalService.java")
        ]
        kotlin_locations = [
            location
            for issue in issues
            for location in issue.findall("location")
            if location.attrib.get("file", "").endswith("DevicePortalService.kt")
        ]
        stage = (
            baseline_sha,
            agent_sha,
            len(java_locations),
            len(kotlin_locations),
        )
        stages = {
            (
                "b9c488c0fa0d51d389a686673b2e141ad2ef56f7670ed0af1a3c637dd8e94fbe",
                "3550107d6ab8d96d488ef38b949c08da2f6e7dee0bd2478d29ff355cb2157bdd",
                3,
                0,
            ): "lane",
            (
                "3b4f5b98e814ecb8391ec9944574274abfb5282ba0f15283fa35e45c5e716269",
                "e0161747b3b749f4801992c8794fd203849a064f2940fadf6f751a7ece5c8e21",
                0,
                4,
            ): "integrated",
            (
                "3b4f5b98e814ecb8391ec9944574274abfb5282ba0f15283fa35e45c5e716269",
                "7a1deaebe311bbb53a037c1da34fa48bee23a2021c8a438eecbb3046bfa5e6d1",
                0,
                4,
            ): "shell_activity_kotlin",
            (
                "3b4f5b98e814ecb8391ec9944574274abfb5282ba0f15283fa35e45c5e716269",
                "e687d4b6e9cc62f144d0b5f548317243d8789dacdd08b8162f5491f3f01f57d7",
                0,
                4,
            ): "shell_activity_kotlin_lifecycle_guard",
            (
                "3b4f5b98e814ecb8391ec9944574274abfb5282ba0f15283fa35e45c5e716269",
                "4a60b9b6bd55808280593589503a0ebae05bb09bb3f96aeb6c82f7ea41f14aed",
                0,
                4,
            ): "native_dock_source_baseline",
            (
                "3b4f5b98e814ecb8391ec9944574274abfb5282ba0f15283fa35e45c5e716269",
                "43f6c53dd34a5583fa85fb9c8eb6e7288a132b4b45b08ca94caf0cb3e4353a12",
                0,
                4,
            ): "native_dock_state_owner",
            (
                "3b4f5b98e814ecb8391ec9944574274abfb5282ba0f15283fa35e45c5e716269",
                "0560aad097d148af1b488519b4ba5b578504eb30f2a32f52f41fc2f286cea68a",
                0,
                4,
            ): "native_dock_quick_controls",
            (
                "505f317b65c8bf4e18f013c423708c8f4f215e743a0870cb9b09edf878416c2c",
                "0560aad097d148af1b488519b4ba5b578504eb30f2a32f52f41fc2f286cea68a",
                0,
                4,
            ): "native_dock_theme_privapp",
            (
                "505f317b65c8bf4e18f013c423708c8f4f215e743a0870cb9b09edf878416c2c",
                "4004383e25cb3753f5da8c80d4e5d88530d76c886040d7e44784b1a48d20f630",
                0,
                4,
            ): "native_dock_language_controls",
            (
                "505f317b65c8bf4e18f013c423708c8f4f215e743a0870cb9b09edf878416c2c",
                "88eb15f2a1e4823b0493e28fc2d3f4bcfa80905e2fd2a6f9cf4076ec0680eea0",
                0,
                4,
            ): "native_dock_production",
        }
        self.assertIn(stage, stages, f"mixed or unknown lint/tool stage: {stage}")
        self.assertEqual(
            "3ba37921134fa2bb9141e1a97cc59b408ffb90c7783f01b6d49ce2167bb9c69d",
            sha256(AAR),
        )
        self.assertEqual(
            "c5a6d568a14b57c45e1b8a076448b81f934349bb9e1f07160103e0469a8f031f",
            sha256(KEYSTORE),
        )
        self.assertTrue(REVIEWED_APK.is_file())
        self.assertFalse(REVIEWED_APK.is_symlink())
        self.assertTrue(BUILD_MANIFEST.is_file())
        build_manifest = dict(
            line.split("=", 1)
            for line in BUILD_MANIFEST.read_text("utf-8").splitlines()
            if line
        )
        self.assertEqual("smartisax-shell-build-v1", build_manifest["manifest.format"])
        self.assertEqual("gradle", build_manifest["identity.build-backend"])
        self.assertEqual("v1,v2,v3", build_manifest["identity.signing-schemes"])
        self.assertEqual(sha256(REVIEWED_APK), build_manifest["sha256.apk"])
        self.assertEqual(
            sha256(BASELINE),
            build_manifest["sha256.repo/apps/SmartisaxShell/lint-baseline.xml"],
        )
        self.assertEqual(
            sha256(AAR),
            build_manifest[
                "sha256.repo/third_party/webrtc-sdk/android/125.6422.07/"
                "webrtc-sdk-android-125.6422.07.aar"
            ],
        )
        with zipfile.ZipFile(AAR) as archive:
            abis = sorted(
                {
                    name.split("/")[1]
                    for name in archive.namelist()
                    if name.startswith("jni/") and name.endswith(".so")
                }
            )
        self.assertEqual(
            ["arm64-v8a", "armeabi-v7a", "x86", "x86_64"],
            abis,
        )
        with zipfile.ZipFile(REVIEWED_APK) as archive:
            apk_abis = sorted(
                {
                    name.split("/")[1]
                    for name in archive.namelist()
                    if name.startswith("lib/")
                    and name.endswith("/libjingle_peerconnection_so.so")
                }
            )
        self.assertEqual(["arm64-v8a", "armeabi-v7a", "x86", "x86_64"], apk_abis)


if __name__ == "__main__":
    unittest.main()
