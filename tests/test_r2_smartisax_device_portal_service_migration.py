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
    / ".superpowers/sdd/artifacts"
    / "SmartisaxShell-post-webrtc-13a8cfd.apk"
)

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


def sha256(path: pathlib.Path) -> str:
    return hashlib.sha256(path.read_bytes()).hexdigest()


class DevicePortalServiceMigrationTest(unittest.TestCase):
    def test_device_portal_owner_inventory_payload_and_counts_match_frozen_target(
        self,
    ) -> None:
        self.assertTrue(JAVA_OWNER.is_file())
        self.assertFalse(KOTLIN_OWNER.exists())
        self.assertEqual(
            "7fd2bcc982e408759d97119b079521e2986d6fef32bbf81e66356d8dfaa863a3",
            sha256(JAVA_OWNER),
        )
        source_root = ROOT / "apps/SmartisaxShell/src"
        java = sorted(source_root.rglob("*.java"))
        kotlin = sorted(source_root.rglob("*.kt"))
        self.assertEqual(
            (7, 4276, 26),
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
        self.assertEqual(EXPECTED_LEGACY, names)
        self.assertEqual(32, len(set(names)))
        self.assertEqual(
            "01e036d03b0bab07624376b35a57e9fa87ee125f6a61d648bf39dc1586230c1a",
            sha256(TEST),
        )

    def test_device_portal_callers_manifest_routes_and_http_input_absence_stay_frozen(
        self,
    ) -> None:
        expected = {
            SRC / "PortalBootReceiver.java":
                "7cced1c5e53a1172a5cc4f833c8fb226401af959dd3faec432b99f8d666c91a7",
            SRC / "ShellBridge.kt":
                "b95a18ec3dcf9799bf3160bf1ed6c85c6a950e11ccad17db733415d19ad0cee1",
            SRC / "ShellActivity.java":
                "9086655f3031c25647d64aee55540c96c8d0f225ad6610c3c2665cfb5585c478",
            SRC / "SmartisaxWebRtcRuntime.kt":
                "ec5c994fd6077ba40df00ebb7fc7bdc249f729c9bef727a9244eca0722549d92",
            SRC / "SmartisaxProjectionCapture.kt":
                "90a31e59263d896fb3af40008339eb71c2cda127d5cea98cda09273e80b515b8",
            SRC / "SmartisaxInputController.kt":
                "0c51a676a5a4806913c45ab59ba91c76a971d69e67d3c271f4647e73134ccfe2",
            SRC / "SmartisaxAgentRuntime.java":
                "9cb61ab450ddf463d856d376f85cd51712066ab98a459a185a67d205d48e208f",
            SRC / "SmartisaxAgentProvider.kt":
                "c8b035a7187458378310674c6736ffd72daaeef5d8e5ab36ade702e19af0d09a",
            SRC / "SmartisaxTouchMarker.java":
                "7aacc6fea710fb5b9fe763cecbb3868d817dfb91d97d503246a696bf06e4af1e",
            ROOT / "apps/SmartisaxShell/assets/portal/index.html":
                "f20374194317204b04ed4c07dcae892f727d5e7ccf6d5ddb1a5b9617ab3ca7bb",
            ROOT / "apps/SmartisaxShell/AndroidManifest.xml":
                "652b6b7493038815829a2f18f7402b3f168cd3ef98f9b9603f194ceb8d90a22a",
            ROOT / "apps/SmartisaxShell/build.gradle.kts":
                "b3e4c2edd38ad923b3237fe13842a2fdd60b8f6165fd0f5e03712d36e8a28327",
        }
        self.assertEqual(
            {str(path.relative_to(ROOT)): digest for path, digest in expected.items()},
            {str(path.relative_to(ROOT)): sha256(path) for path in expected},
        )
        source = JAVA_OWNER.read_text("utf-8")
        found = re.findall(
            r'if \("([A-Z]+)"\.equals\(request\.method\)'
            r' && "(/api/[^"]+)"\.equals\(request\.path\)\)',
            source,
        )
        self.assertEqual(ROUTES, found)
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
        self.assertIn(
            sha256(BASELINE),
            {
                "b9c488c0fa0d51d389a686673b2e141ad2ef56f7670ed0af1a3c637dd8e94fbe",
                "9a35538db0ab1fcd24422f6a500e9e4bd336f98539cd376d1c90cdcdffc98978",
            },
        )
        issues = ET.parse(BASELINE).getroot().findall("issue")
        self.assertEqual(60, len(issues))
        portal_locations = [
            location
            for issue in issues
            for location in issue.findall("location")
            if location.attrib.get("file", "").endswith("DevicePortalService.java")
        ]
        self.assertEqual(3, len(portal_locations))
        self.assertIn(
            sha256(ROOT / "tools/r2-agent0-offline-tests.py"),
            {
                "3550107d6ab8d96d488ef38b949c08da2f6e7dee0bd2478d29ff355cb2157bdd",
                "ea0dfaba04abb7157ccdb67d8e009fc296007a28c36cf4d12e4bc4f8d0a16143",
            },
        )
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
        self.assertEqual(33_458_871, REVIEWED_APK.stat().st_size)
        self.assertEqual(
            "13a8cfdc7f1752db6077ac79b2d61f71fbe33167b8af7cb37d1f6616714815da",
            sha256(REVIEWED_APK),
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


if __name__ == "__main__":
    unittest.main()
