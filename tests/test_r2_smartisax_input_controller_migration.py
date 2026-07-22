import hashlib
import pathlib
import re
import unittest


ROOT = pathlib.Path(__file__).resolve().parents[1]
SOURCE = ROOT / "apps/SmartisaxShell/src/com/smartisax/browser"
TEST_SOURCE = ROOT / "apps/SmartisaxShell/test/com/smartisax/browser"
INPUT_HASH = "8f7521d02d33527768ab8f497575eab27a9ec7da37b4ff91512ed298d59de62f"
FROZEN = {
    "ShellActivity.java": "9086655f3031c25647d64aee55540c96c8d0f225ad6610c3c2665cfb5585c478",
    "ShellBridge.kt": "b95a18ec3dcf9799bf3160bf1ed6c85c6a950e11ccad17db733415d19ad0cee1",
    "DevicePortalService.java": "7fd2bcc982e408759d97119b079521e2986d6fef32bbf81e66356d8dfaa863a3",
    "SmartisaxAgentRuntime.java": "9cb61ab450ddf463d856d376f85cd51712066ab98a459a185a67d205d48e208f",
    "SmartisaxOneStepController.java": "a5d1df9e1d5595543c398dd90bd81e4dd8ea5b3c18a296b0237b923b64ea17a7",
    "SmartisaxScreenCapture.java": "890a169837ea5eec20e76e22122f7a1df2b4446376a1fe97df099eac430c1d89",
    "SmartisaxProjectionCapture.java": "cd9111d2cbbe92504925dbd195bfa1eb39a866d1b42bb1311d11b6fc8f40417e",
    "SmartisaxTouchMarker.java": "7aacc6fea710fb5b9fe763cecbb3868d817dfb91d97d503246a696bf06e4af1e",
    "SmartisaxWebRtcRuntime.java": "0d5e03251d8f8d5af4971845ffcf75af9836ff33aaa027c908c11528df9b6daf",
}
TEST_NAMES = {
    "staticJavaHandleAbiAndPrivateConstructionStayCompatible",
    "tapClampsCoordinatesAndReturnsExactOrderedAck",
    "swipeClampsDurationInterpolatesAndAttemptsEverySample",
    "backAndHomeKeysKeepExactEventsAndUnsupportedKeyFailsEarly",
    "allMoveAliasesSharePointsInjectionButKeepResponseShape",
    "touchLockSerializesStreamsAndTwoChannelsShareGlobalState",
    "inactiveMismatchPointerDefaultsAndNumericConversionsStayExact",
    "moveBatchPreservesCountsTimingCoordinatesAndPartialState",
    "touchEndAndCancelSeparateFalseFromThrownCleanup",
    "clientTimingPrecedenceClampsNaNAndNeverRegresses",
    "injectLockOnlyInitializesAndConcurrentTapKeyInvocationsOverlap",
    "markerDefaultsOverridesStatusAndProcessDiagnosticsStayExact",
}


def method_body(source, signature):
    start = source.index(signature)
    brace = source.index("{", start)
    depth = 0
    for index in range(brace, len(source)):
        if source[index] == "{":
            depth += 1
        elif source[index] == "}":
            depth -= 1
            if depth == 0:
                return source[brace + 1:index]
    raise AssertionError(f"unbalanced method: {signature}")


def ordered(source, values):
    cursor = 0
    for value in values:
        cursor = source.index(value, cursor) + len(value)


class SmartisaxInputControllerMigrationTest(unittest.TestCase):
    def test_task1_java_owner_callers_and_nine_neighbors_are_frozen(self):
        java = SOURCE / "SmartisaxInputController.java"
        kotlin = SOURCE / "SmartisaxInputController.kt"
        self.assertTrue(java.is_file())
        self.assertFalse(kotlin.exists())
        self.assertEqual(INPUT_HASH, hashlib.sha256(java.read_bytes()).hexdigest())
        for name, expected in FROZEN.items():
            self.assertEqual(expected, hashlib.sha256((SOURCE / name).read_bytes()).hexdigest(), name)
        for caller in ("DevicePortalService.java", "SmartisaxAgentRuntime.java", "SmartisaxOneStepController.java"):
            text = (SOURCE / caller).read_text("utf-8")
            self.assertIn("SmartisaxInputController.handle(", text)
            self.assertNotIn("InputControllerGateway", text)
            self.assertNotIn("AlternateInputController", text)

    def test_task1_source_contract_freezes_actions_state_json_timing_and_errors(self):
        source = (SOURCE / "SmartisaxInputController.java").read_text("utf-8")
        for literal in (
            '"tap"', '"swipe"', '"key"', '"touchStart"', '"pointerDown"', '"down"',
            '"touchMove"', '"pointerMove"', '"move"', '"touchMoveBatch"', '"moveBatch"',
            '"touchEnd"', '"pointerUp"', '"up"', '"touchCancel"', '"pointerCancel"', '"cancel"',
            '"unsupported_input_type"', '"touch_stream_not_active"',
            '"touch_stream_pointer_mismatch"', '"input_injection_failed"',
            '"inputmanager_reflection_failed"', '"inputmanager_runtime_failed"',
            '"privileged-inputmanager"', '"webrtc-datachannel-input"',
            '"client-event-elapsed-relative-uptime"',
        ):
            self.assertIn(literal, source)
        for declaration in (
            "private static final Object TOUCH_LOCK", "private static final Object INJECT_LOCK",
            "private static Object inputManagerInstance", "private static Method injectInputEventMethod",
            "private static volatile long lastInjectedMotionEventTimeUptimeMs",
        ):
            self.assertIn(declaration, source)
        handle = method_body(source, "static JSONObject handle(JSONObject body)")
        ordered(handle, [
            'json.put("ok", true)', 'json.put("type", normalizedType)', 'json.put("requestType", type)',
            'json.put("backend", "privileged-inputmanager")',
            'json.put("transport", "webrtc-datachannel-input")', 'json.put("stream",',
            'json.put("eventTimeMode",', 'json.put("injectedEvents", injectedEvents)',
            'json.put("lastMotionEventTimeUptimeMs",', 'json.put("pointCount",',
            'json.put("inputReceiveElapsedMs",', 'json.put("injectionDoneElapsedMs",',
            'json.put("injectionElapsedMs",', 'json.put("seq",', 'json.put("clientElapsedMs",',
        ])
        for exact in (
            "MotionEvent.obtain(downTime, eventTime, action, x, y, 0)",
            "event.setSource(InputDevice.SOURCE_TOUCHSCREEN)",
            "inject.invoke(manager, event, 0)",
            "body.optInt(\"duration\", 240)", "body.optLong(\"pointerId\", streamPointerId)",
            "Math.round(clientEventElapsedMs - streamClientBaseElapsedMs)",
            "clampLong(deltaMs, 0L, 60000L)",
            'SmartisaxTouchMarker.flash(', 'requestInputFrameBoost("touch-marker-injected")',
            'requestInputFrameBoost("input-" + normalizedType)',
        ):
            self.assertIn(exact, source)
        ordered(handle, ["long receivedElapsedMs", "String type = body.optString"])
        ordered(handle, ["long injectionDoneElapsedMs", "if (!ok)", "new JSONObject()"])
        self.assertIn("return injectMotion(MotionEvent.ACTION_DOWN", method_body(source, "private static boolean injectTap"))
        self.assertIn("&& injectMotion(MotionEvent.ACTION_UP", method_body(source, "private static boolean injectTap"))
        key = method_body(source, "private static boolean injectKey")
        ordered(key, [
            "downTime,", "downTime,", "KeyEvent.ACTION_DOWN", "keyCode", "0,", "0,",
            "KeyCharacterMap.VIRTUAL_KEYBOARD", "0,", "KeyEvent.FLAG_FROM_SYSTEM",
            "InputDevice.SOURCE_KEYBOARD", "))", "&& injectInputEvent(new KeyEvent(",
            "KeyEvent.ACTION_UP", "keyCode", "KeyCharacterMap.VIRTUAL_KEYBOARD",
            "KeyEvent.FLAG_FROM_SYSTEM", "InputDevice.SOURCE_KEYBOARD",
        ])
        swipe = method_body(source, "private static int injectSwipe")
        self.assertIn("for (int i = 1; i < steps; i++)", swipe)
        self.assertIn("} else {\n                ok = false;", swipe)
        self.assertIn("if (injectMotion(MotionEvent.ACTION_UP", swipe)
        timing = method_body(source, "private static double clientEventElapsedMs")
        ordered(timing, [
            'body.has("clientEventElapsedMs")', 'body.optDouble("clientEventElapsedMs"',
            'body.has("eventElapsedMs")', 'body.optDouble("eventElapsedMs"',
            'body.has("e")', 'body.optDouble("e"', "return Double.NaN",
        ])
        end = method_body(source, "private static boolean injectTouchEnd")
        ordered(end, [
            "boolean ok = injectMotion", "streamLastX = x", "streamLastY = y",
            "streamActive = false", "streamPointerId = 0L", "streamDownTime = 0L",
            "streamClientTimingActive = false", "streamClientBaseElapsedMs = 0.0d",
            "streamDeviceBaseUptimeMs = 0L", "streamLastEventTimeUptimeMs = 0L",
        ])
        ordered(handle, [
            'json.put("marker", SmartisaxTouchMarker.flash(',
            'requestInputFrameBoost("touch-marker-injected")',
            'requestInputFrameBoost("input-" + normalizedType)',
            'body.optBoolean("markerStatus", false)',
            'json.put("marker", SmartisaxTouchMarker.statusJson())',
        ])

    def test_task1_counts_and_recording_suite_are_exact(self):
        compatibility = TEST_SOURCE / "SmartisaxInputControllerCompatibilityTest.java"
        text = compatibility.read_text("utf-8")
        methods = set(re.findall(r"@Test\s+public void\s+(\w+)\s*\(", text))
        self.assertEqual(TEST_NAMES, methods)
        self.assertEqual(12, text.count("@Test"))
        for expected in (
            '@Implements(className = "android.hardware.input.InputManager", isInAndroidSdk = false)',
            '@Config(sdk = 30, shadows = SmartisaxInputControllerCompatibilityTest.RecordingInputManagerShadow.class)',
            'Class.forName("android.hardware.input.InputManager")',
            "Shadow.newInstanceOf((Class) inputManagerClass())",
            'Class.forName("com.smartisax.browser.SmartisaxInputController$Companion")',
        ):
            self.assertIn(expected, text)
        self.assertNotIn("import android.hardware.input.InputManager", text)
        self.assertNotIn("Thread.sleep", text)
        coverage_tokens = (
            "assertMoveResponseShape(",
            "secondChannelAttempted",
            "assertEndStateCleared(",
            "assertEventTimingFallbacks(",
            "assertReflectionAndShortCircuitMappings(",
            "assertMarkerPolicy(",
            "assertExactTapAck(",
            "assertExactSwipeSamples(",
            "assertReplacementStartPartialState(",
            "awaitBlockedOnTouchLock(",
            'assertEquals(priorEventTime + 10, longState("streamLastEventTimeUptimeMs"))',
        )
        missing = [token for token in coverage_tokens if token not in text]
        self.assertEqual([], missing, f"missing reviewed coverage: {missing}")
        self.assertEqual(12, len(list(SOURCE.rglob("*.java"))))
        self.assertEqual(24, len(list(SOURCE.rglob("*.kt"))))
        self.assertEqual(8062, sum(len(path.read_text("utf-8").splitlines()) for path in SOURCE.rglob("*.java")))


if __name__ == "__main__":
    unittest.main()
