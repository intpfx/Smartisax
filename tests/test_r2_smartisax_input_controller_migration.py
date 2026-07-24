import hashlib
import pathlib
import re
import unittest
import xml.etree.ElementTree as ET


ROOT = pathlib.Path(__file__).resolve().parents[1]
SOURCE = ROOT / "apps/SmartisaxShell/src/com/smartisax/browser"
TEST_SOURCE = ROOT / "apps/SmartisaxShell/test/com/smartisax/browser"
FROZEN = {
    "ShellActivity.java": "9086655f3031c25647d64aee55540c96c8d0f225ad6610c3c2665cfb5585c478",
    "ShellBridge.kt": "b95a18ec3dcf9799bf3160bf1ed6c85c6a950e11ccad17db733415d19ad0cee1",
    "DevicePortalService.java": "7fd2bcc982e408759d97119b079521e2986d6fef32bbf81e66356d8dfaa863a3",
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
    def test_task2_kotlin_owner_callers_and_nine_neighbors_are_frozen(self):
        java = SOURCE / "SmartisaxInputController.java"
        kotlin = SOURCE / "SmartisaxInputController.kt"
        self.assertFalse(java.exists())
        self.assertTrue(kotlin.is_file())
        for name, expected in FROZEN.items():
            self.assertEqual(expected, hashlib.sha256((SOURCE / name).read_bytes()).hexdigest(), name)
        for caller in ("DevicePortalService.java",):
            text = (SOURCE / caller).read_text("utf-8")
            self.assertIn("SmartisaxInputController.handle(", text)
            self.assertNotIn("InputControllerGateway", text)
            self.assertNotIn("AlternateInputController", text)
        runtime = (SOURCE / "SmartisaxAgentProvider.kt").read_text("utf-8")
        runtime = runtime[runtime.index("internal class SmartisaxAgentRuntime private constructor("):]
        self.assertEqual(
            1,
            runtime.count('"com.smartisax.browser.SmartisaxInputController"'),
        )
        self.assertEqual(2, runtime.count('"handle"'))
        self.assertEqual(1, runtime.count("Class.forName(owner)"))
        self.assertNotIn("SmartisaxInputController.handle(", runtime)
        one_step = (SOURCE / "SmartisaxOneStepController.kt").read_text("utf-8")
        self.assertIn(
            'Class.forName("com.smartisax.browser.SmartisaxInputController")',
            one_step,
        )
        self.assertIn(
            'getDeclaredMethod("handle", JSONObject::class.java)',
            one_step,
        )
        self.assertNotIn("SmartisaxInputController.handle(", one_step)
        self.assertNotIn("InputControllerGateway", one_step)
        self.assertNotIn("AlternateInputController", one_step)

    def test_task2_source_contract_freezes_actions_state_json_timing_and_errors(self):
        source = (SOURCE / "SmartisaxInputController.kt").read_text("utf-8")
        self.assertEqual(1, len(re.findall(r"(?m)^private class SmartisaxInputController private constructor\(\)", source)))
        self.assertEqual(1, len(re.findall(r"(?m)^\s*companion object\s*\{", source)))
        self.assertEqual(1, source.count("private class MoveResult"))
        self.assertEqual(1, source.count("@JvmStatic"))
        self.assertIn("@Throws(IOException::class, JSONException::class)", source)
        self.assertRegex(source, r"fun handle\(body: JSONObject\?\): JSONObject")
        handle = method_body(source, "fun handle(body: JSONObject?): JSONObject")
        ordered(handle, [
            "val receivedElapsedMs = SystemClock.elapsedRealtime()",
            "val request = body!!",
            'val type = request.optString("type", "")',
        ])
        self.assertEqual(1, handle.count("body!!"))
        self.assertNotRegex(handle.replace("body!!", ""), r"\bbody\b")
        self.assertNotIn("fun handle(body: JSONObject): JSONObject", source)
        self.assertNotIn("handle$default", source)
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
            "private val TOUCH_LOCK = Any()", "private val INJECT_LOCK = Any()",
            "private var inputManagerInstance", "private var injectInputEventMethod",
            "@Volatile private var lastInjectedMotionEventTimeUptimeMs",
        ):
            self.assertIn(declaration, source)
        ordered(handle, [
            'json.put("ok", true)', 'json.put("type", normalizedType)', 'json.put("requestType", type)',
            'json.put("backend", "privileged-inputmanager")',
            'json.put("transport", "webrtc-datachannel-input")', 'json.put("stream",',
            'json.put("eventTimeMode",', 'json.put("injectedEvents", injectedEvents)',
            'json.put("lastMotionEventTimeUptimeMs",', 'json.put("pointCount",',
            'json.put("inputReceiveElapsedMs",', 'json.put("injectionDoneElapsedMs",',
            '"injectionElapsedMs",', 'json.put("seq",', 'json.put("clientElapsedMs",',
        ])
        for exact in (
            "MotionEvent.obtain(downTime, eventTime, action, x.toFloat(), y.toFloat(), 0)",
            "event.setSource(InputDevice.SOURCE_TOUCHSCREEN)",
            "inject.invoke(manager, event, 0)",
            "request.optInt(\"duration\", 240)", "request.optLong(\"pointerId\", 1L)",
            "java.lang.Math.round(clientEventElapsedMs - streamClientBaseElapsedMs)",
            "clampLong(deltaMs, 0L, 60000L)",
            'SmartisaxTouchMarker.flash(', 'requestInputFrameBoost("touch-marker-injected")',
            'requestInputFrameBoost("input-" + normalizedType)',
        ):
            self.assertIn(exact, source)
        ordered(handle, ["val receivedElapsedMs", "val request = body!!", "val type = request.optString"])
        ordered(handle, ["val injectionDoneElapsedMs", "if (!ok)", "JSONObject()"])
        tap = method_body(source, "private fun injectTap")
        ordered(tap, ["return injectMotion(MotionEvent.ACTION_DOWN", "&&", "injectMotion(MotionEvent.ACTION_UP"])
        key = method_body(source, "private fun injectKey")
        ordered(key, [
            "downTime,", "downTime,", "KeyEvent.ACTION_DOWN", "keyCode", "0,", "0,",
            "KeyCharacterMap.VIRTUAL_KEYBOARD", "0,", "KeyEvent.FLAG_FROM_SYSTEM",
            "InputDevice.SOURCE_KEYBOARD", "),", ") && injectInputEvent(", "KeyEvent(",
            "KeyEvent.ACTION_UP", "keyCode", "KeyCharacterMap.VIRTUAL_KEYBOARD",
            "KeyEvent.FLAG_FROM_SYSTEM", "InputDevice.SOURCE_KEYBOARD",
        ])
        swipe = method_body(source, "private fun injectSwipe")
        self.assertIn("for (i in 1 until steps)", swipe)
        self.assertIn("} else {\n                    ok = false", swipe)
        self.assertIn("if (injectMotion(MotionEvent.ACTION_UP", swipe)
        timing = method_body(source, "private fun clientEventElapsedMs")
        ordered(timing, [
            'body.has("clientEventElapsedMs")', 'body.optDouble("clientEventElapsedMs"',
            'body.has("eventElapsedMs")', 'body.optDouble("eventElapsedMs"',
            'body.has("e")', 'body.optDouble("e"', "return Double.NaN",
        ])
        end = method_body(source, "private fun injectTouchEnd")
        ordered(end, [
            "val ok = injectMotion", "streamLastX = x", "streamLastY = y",
            "streamActive = false", "streamPointerId = 0L", "streamDownTime = 0L",
            "streamClientTimingActive = false", "streamClientBaseElapsedMs = 0.0",
            "streamDeviceBaseUptimeMs = 0L", "streamLastEventTimeUptimeMs = 0L",
        ])
        ordered(handle, [
            '"marker",', 'SmartisaxTouchMarker.flash(',
            'requestInputFrameBoost("touch-marker-injected")',
            'requestInputFrameBoost("input-" + normalizedType)',
            'request.optBoolean("markerStatus", false)',
            'json.put("marker", SmartisaxTouchMarker.statusJson())',
        ])

    def test_task2_counts_lint_and_recording_suite_are_exact(self):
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
            "awaitBlockedOnInjectLock(",
            'assertEquals(priorEventTime + 10, longState("streamLastEventTimeUptimeMs"))',
        )
        missing = [token for token in coverage_tokens if token not in text]
        self.assertEqual([], missing, f"missing reviewed coverage: {missing}")
        observer_timeout = re.search(
            r"OBSERVER_TIMEOUT_SECONDS\s*=\s*(\d+)", text
        )
        holder_timeout = re.search(
            r"HOLDER_TIMEOUT_SECONDS\s*=\s*(\d+)", text
        )
        self.assertIsNotNone(observer_timeout)
        self.assertIsNotNone(holder_timeout)
        self.assertGreaterEqual(
            int(holder_timeout.group(1)),
            int(observer_timeout.group(1)) * 4,
            "holder deadline must be materially longer than the observer deadline",
        )
        inject_lock_test = method_body(
            text,
            "public void injectLockOnlyInitializesAndConcurrentTapKeyInvocationsOverlap()",
        )
        ordered(inject_lock_test, [
            'secondTapResult.set(call(new JSONObject().put("type", "tap")',
            "finally {",
            "release(RecordingInputManagerShadow.releaseGetInstance)",
            "release(RecordingInputManagerShadow.releaseInject)",
            "initializerThread.join(",
            "pool.shutdownNow()",
            "pool.awaitTermination(",
        ])
        self.assertIn("thread.join(1)", text)
        lint = ROOT / "apps/SmartisaxShell/lint-baseline.xml"
        lint_text = lint.read_text("utf-8")
        self.assertEqual(60, len(ET.parse(lint).getroot().findall("issue")))
        controller_issues = re.findall(
            r'<issue\s+id="DiscouragedPrivateApi"(?:(?!</issue>).)*SmartisaxInputController\.(?:java|kt)(?:(?!</issue>).)*</issue>',
            lint_text,
            re.S,
        )
        self.assertEqual(2, len(controller_issues))
        for issue in controller_issues:
            self.assertIn("SmartisaxInputController.kt", issue)
            self.assertNotIn("SmartisaxInputController.java", issue)
            error_line2 = re.search(r'errorLine2="([^"]+)"', issue)
            self.assertIsNotNone(error_line2)
            self.assertIn("~", error_line2.group(1))
        messages = "\n".join(controller_issues)
        self.assertIn("Reflective access to getInstance", messages)
        self.assertIn("Reflective access to injectInputEvent", messages)
        self.assertEqual(6, len(list(SOURCE.rglob("*.java"))))
        self.assertEqual(26, len(list(SOURCE.rglob("*.kt"))))
        self.assertEqual(5133, sum(len(path.read_text("utf-8").splitlines()) for path in SOURCE.rglob("*.java")))


if __name__ == "__main__":
    unittest.main()
