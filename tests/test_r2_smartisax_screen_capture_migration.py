import hashlib
import pathlib
import re
import subprocess
import unittest
import xml.etree.ElementTree as ET


ROOT = pathlib.Path(__file__).resolve().parents[1]
SRC = ROOT / "apps/SmartisaxShell/src/com/smartisax/browser"
TARGET_JAVA = SRC / "SmartisaxScreenCapture.java"
TARGET_KOTLIN = SRC / "SmartisaxScreenCapture.kt"
PROVIDER_KOTLIN = SRC / "SmartisaxAgentProvider.kt"
COMPAT = ROOT / "apps/SmartisaxShell/test/com/smartisax/browser/SmartisaxScreenCaptureCompatibilityTest.java"
BASELINE = ROOT / "apps/SmartisaxShell/lint-baseline.xml"
EXPECTED_LINT_LINE = "979"
EXPECTED_LINT_COLUMN = "29"
FROZEN = {
    SRC / "SmartisaxProjectionCapture.kt": "90a31e59263d896fb3af40008339eb71c2cda127d5cea98cda09273e80b515b8",
    SRC / "DevicePortalService.kt": "df38046e5fe4a851187f70ea09b30cc53e6cb8dfbf8b353ffe17ef30cb93fac9",
    SRC / "SmartisaxWebRtcRuntime.kt": "ec5c994fd6077ba40df00ebb7fc7bdc249f729c9bef727a9244eca0722549d92",
    ROOT / "apps/SmartisaxShell/AndroidManifest.xml": "652b6b7493038815829a2f18f7402b3f168cd3ef98f9b9603f194ceb8d90a22a",
    ROOT / "apps/SmartisaxShell/build.gradle.kts": "b3e4c2edd38ad923b3237fe13842a2fdd60b8f6165fd0f5e03712d36e8a28327",
}


def sha256(path: pathlib.Path) -> str:
    return hashlib.sha256(path.read_bytes()).hexdigest()


class SmartisaxScreenCaptureMigrationTest(unittest.TestCase):
    def test_java_owner_counts_and_frozen_hashes_match_reviewed_base(self):
        self.assertFalse(TARGET_JAVA.exists(), f"deleted Java owner still present: {TARGET_JAVA}")
        self.assertFalse(TARGET_KOTLIN.exists(), f"standalone Kotlin owner is forbidden: {TARGET_KOTLIN}")
        self.assertTrue(PROVIDER_KOTLIN.is_file(), f"co-located Kotlin container missing: {PROVIDER_KOTLIN}")
        self.assertEqual(1, len(list((ROOT / "apps/SmartisaxShell/src").rglob("*.java"))))
        self.assertEqual(
            217,
            sum(len(path.read_text("utf-8").splitlines())
                for path in (ROOT / "apps/SmartisaxShell/src").rglob("*.java")),
        )
        self.assertEqual(31, len(list((ROOT / "apps/SmartisaxShell/src").rglob("*.kt"))))
        for path, expected in FROZEN.items():
            self.assertEqual(expected, sha256(path), path)

    def test_direct_call_graph_projection_split_and_no_reflection_caller_are_frozen(self):
        runtime = PROVIDER_KOTLIN.read_text("utf-8")
        runtime = runtime[runtime.index("internal class SmartisaxAgentRuntime private constructor("):]
        portal = (SRC / "DevicePortalService.kt").read_text("utf-8")
        webrtc = (SRC / "SmartisaxWebRtcRuntime.kt").read_text("utf-8")
        projection = (SRC / "SmartisaxProjectionCapture.kt").read_text("utf-8")
        owner = PROVIDER_KOTLIN.read_text("utf-8")
        for token in (
            "SmartisaxScreenCapture.captureForAgent(context)",
            "SmartisaxScreenCapture.displayJson(context)",
            "SmartisaxScreenCapture.realDisplaySize(context)",
            "SmartisaxScreenCapture.AgentObservation",
        ):
            self.assertIn(token, runtime)
        for token in (
            "SmartisaxScreenCapture.displayJson(service)",
            "SmartisaxScreenCapture.realDisplaySize(service)",
            "SmartisaxScreenCapture.displayRotation(service)",
            "SmartisaxScreenCapture.capturePng(service)",
            "SmartisaxScreenCapture.captureBitmap(service)",
            "object : SmartisaxWebRtcRuntime.FrameProvider",
            "override fun capture(): Bitmap = screenshotBitmap()",
        ):
            self.assertIn(token, portal)
        self.assertIn("ScreenFramePump(frameProvider", webrtc)
        self.assertIn("SmartisaxProjectionCapture.createMediaProjection(context)", webrtc)
        self.assertIn('CAPTURE_BACKEND_AUTO = "projection-auto"', webrtc)
        self.assertIn('CAPTURE_BACKEND_BITMAP = "bitmap-i420"', webrtc)
        self.assertIn("fun createMediaProjection(context: Context?): MediaProjection", projection)
        self.assertNotIn("SmartisaxScreenCapture", projection)
        self.assertNotIn("PixelCopy", owner)
        self.assertNotIn("MediaProjection", owner)
        reflection_needles = (
            'Class.forName("com.smartisax.browser.SmartisaxScreenCapture")',
            'loadClass("com.smartisax.browser.SmartisaxScreenCapture")',
        )
        for path in (ROOT / "apps/SmartisaxShell/src").rglob("*"):
            if path.suffix not in {".java", ".kt"} or path in {TARGET_JAVA, TARGET_KOTLIN}:
                continue
            text = path.read_text("utf-8")
            for needle in reflection_needles:
                self.assertNotIn(needle, text, path)

    def test_complete_characterization_and_java_lint_lineage_are_exact(self):
        test = COMPAT.read_text("utf-8")
        self.assertEqual(22, len(re.findall(r"(?m)^    @Test$", test)))
        for name in (
            "outerAndNestedJavaAbiStayCompatible",
            "displaySuccessAndJsonPreserveValuesAndOrder",
            "displayFallbackCoversNullInvalidAndRuntimeService",
            "bitmapResultNullDirectAndNullGraphicBufferStayExact",
            "missingResultAccessorsMapConversionErrorAndCause",
            "throwingResultAccessorPreservesInvocationCause",
            "readableBitmapKeepsSoftwareAndCopiesHardware",
            "pngMagicRequiresAllEightBytes",
            "visualSignatureUsesTwelveByTwelveLumaSampling",
            "observationFingerprintSummaryCloneAndJpegAliasStayExact",
            "visualComparisonUsesUnsignedDistanceAndSentinels",
            "materialThresholdsRemainFourteenTwentyEightAndEighteen",
        ):
            self.assertIn(f"void {name}(", test)
        for name in (
            "fiveArgumentSurfacePathExercisesPngAndAgentPipeline",
            "missingFiveArgumentSurfaceMethodFallsBackToFour",
            "fiveArgumentInvokeFailureNeverFallsBackToFour",
            "preferredGraphicBufferWrapReturnsBitmap",
            "missingGraphicBufferWrapUsesHardwareBufferFallback",
            "nonBitmapGraphicBufferWrapIsUnsupported",
            "pngCompressFalsePreservesExactError",
            "pngBadMagicPreservesExactError",
            "jpegCompressFalsePreservesExactError",
            "jpegBadMagicPreservesExactError",
        ):
            self.assertIn("public void " + name + "(", test)

        required_coverage = (
            "assertEquals(76, redSignature[0] & 0xff);",
            "assertEquals(150, greenSignature[0] & 0xff);",
            "assertEquals(28, blueSignature[0] & 0xff);",
            "int[] expectedXs = {1, 3, 5, 7, 9, 11, 13, 15, 17, 19, 21, 23};",
            "int[] expectedYs = {1, 2, 4, 5, 7, 8, 10, 11, 13, 14, 16, 17};",
            "assertFalse(Modifier.isStatic(method.getModifiers()));",
            "assertArrayEquals(exceptionTypes, method.getExceptionTypes());",
            "assertObservationMethod(\"summaryJson\", JSONObject.class, new Class<?>[] {}, JSONException.class);",
        )
        missing = [token for token in required_coverage if token not in test]
        self.assertEqual([], missing, "screen_capture_characterization_coverage_missing")

        owner = PROVIDER_KOTLIN.read_text("utf-8")
        normalized_owner = re.sub(r"\s+", " ", owner)
        base_provider = subprocess.check_output(
            ["git", "show", "e92a5d4234b8053b8113f32411cadd6266b824b1:"
             "apps/SmartisaxShell/src/com/smartisax/browser/SmartisaxAgentProvider.kt"],
            cwd=ROOT,
        )
        provider_source = PROVIDER_KOTLIN.read_text("utf-8")
        self.assertEqual(29747, len(base_provider))
        self.assertEqual(
            "0c08a0990080e42e77e4a904d1233d763479134e599cc7c2c06beb813a73193f",
            hashlib.sha256(base_provider).hexdigest(),
        )
        legacy_source = provider_source
        for migrated, original in (
            ("import android.graphics.Point\n", ""),
            ("import android.os.SystemClock\n", ""),
            ("internal class SmartisaxAgentConfig private constructor(",
             "private class SmartisaxAgentConfig private constructor("),
            ("request.observation!!.jpegDataUrl()", "request.observation.jpegDataUrl()"),
            ("internal class SmartisaxScreenCapture private constructor()",
             "private class SmartisaxScreenCapture private constructor()"),
        ):
            self.assertEqual(1, legacy_source.count(migrated), migrated)
            legacy_source = legacy_source.replace(migrated, original, 1)
        self.assertTrue(legacy_source.encode("utf-8").startswith(base_provider))
        self.assertEqual(
            1,
            provider_source.count(
                "internal class SmartisaxScreenCapture private constructor()"
            ),
        )
        five = '"screenshot", android.graphics.Rect::class.java, Int::class.javaPrimitiveType, ' \
               'Int::class.javaPrimitiveType, Boolean::class.javaPrimitiveType, ' \
               'Int::class.javaPrimitiveType'
        four = '"screenshot", android.graphics.Rect::class.java, Int::class.javaPrimitiveType, ' \
               'Int::class.javaPrimitiveType, Int::class.javaPrimitiveType'
        self.assertEqual(1, normalized_owner.count(five))
        self.assertEqual(1, normalized_owner.count(four))
        self.assertLess(
            normalized_owner.index(five),
            normalized_owner.index("catch (_: NoSuchMethodException)"),
        )
        self.assertLess(
            normalized_owner.index("catch (_: NoSuchMethodException)"),
            normalized_owner.index(four),
        )
        for token in (
            'Class.forName("android.graphics.GraphicBuffer")',
            '"wrapHardwareBuffer", graphicBufferClass, colorSpaceClass',
            '"createFromGraphicBuffer", graphicBufferClass',
            "surfacecontrol_screenshot_reflection_failed",
            "surfacecontrol_screenshot_runtime_failed",
            "surfacecontrol_screenshot_unsupported_bitmap_result",
            "surfacecontrol_screenshot_buffer_convert_failed class=",
            "Bitmap.Config.HARDWARE",
            "Bitmap.Config.ARGB_8888",
            "Bitmap.CompressFormat.PNG, 100",
            "Bitmap.CompressFormat.JPEG, AGENT_JPEG_QUALITY",
            "AGENT_MAX_IMAGE_WIDTH = 720",
            "AGENT_JPEG_QUALITY = 72",
            "VISUAL_SIGNATURE_COLUMNS = 12",
            "VISUAL_SIGNATURE_ROWS = 12",
            "MATERIAL_VISUAL_DISTANCE = 14.0",
            "MATERIAL_VISUAL_CELL_DELTA = 28",
            "MATERIAL_VISUAL_CHANGED_CELLS = 18",
            "fun captureForAgent(context: Context?): AgentObservation",
            "fun capturePng(context: Context?): ByteArray",
            "fun captureBitmap(context: Context?): android.graphics.Bitmap?",
            "fun displayJson(context: Context?): JSONObject",
            "fun realDisplaySize(context: Context?): android.graphics.Point",
            "fun displayRotation(context: Context?): Int",
            'context?.getSystemService(Context.WINDOW_SERVICE)',
        ):
            self.assertIn(token, normalized_owner)
        self.assertEqual(2, owner.count('@android.annotation.SuppressLint("UseKtx")'))
        self.assertNotIn('@android.annotation.SuppressLint("PrivateApi")', owner)
        self.assertIn(
            '@android.annotation.SuppressLint("UseKtx") private fun captureForAgent(',
            owner,
        )
        self.assertIn(
            '@android.annotation.SuppressLint("UseKtx") private fun visualSignature(',
            owner,
        )

        issues = ET.parse(BASELINE).getroot().findall("issue")
        self.assertEqual(52, len(issues))
        screen = []
        for issue in issues:
            location = issue.find("location")
            if issue.attrib.get("id") == "PrivateApi" and location is not None \
                    and location.attrib.get("file", "").endswith("SmartisaxAgentProvider.kt"):
                screen.append((issue, location))
        self.assertEqual(1, len(screen))
        issue, location = screen[0]
        self.assertEqual((EXPECTED_LINT_LINE, EXPECTED_LINT_COLUMN),
                         (location.attrib["line"], location.attrib["column"]))
        self.assertEqual(
            "Accessing internal APIs via reflection is not supported and may not work "
            "on all devices or in the future",
            issue.attrib["message"],
        )
        self.assertIn('Class.forName("android.graphics.GraphicBuffer")', issue.attrib["errorLine1"])
        self.assertNotIn("SmartisaxScreenCapture.java", BASELINE.read_text("utf-8"))
        self.assertNotIn("SmartisaxScreenCapture.kt", BASELINE.read_text("utf-8"))


if __name__ == "__main__":
    unittest.main()
