package com.smartisax.browser

import android.os.SystemClock
import android.view.InputDevice
import android.view.InputEvent
import android.view.KeyCharacterMap
import android.view.KeyEvent
import android.view.MotionEvent
import java.io.IOException
import java.lang.reflect.Method
import org.json.JSONArray
import org.json.JSONException
import org.json.JSONObject

internal class SmartisaxInputController private constructor() {
    companion object {
        private val TOUCH_LOCK = Any()
        private val INJECT_LOCK = Any()
        private var inputManagerInstance: Any? = null
        private var injectInputEventMethod: Method? = null
        private var streamActive = false
        private var streamDownTime = 0L
        private var streamPointerId = 0L
        private var streamLastX = 0
        private var streamLastY = 0
        private var streamClientBaseElapsedMs = 0.0
        private var streamDeviceBaseUptimeMs = 0L
        private var streamLastEventTimeUptimeMs = 0L
        private var streamClientTimingActive = false
        @Volatile private var lastInjectedMotionEventTimeUptimeMs = 0L

        @JvmStatic
        @Throws(IOException::class, JSONException::class)
        fun handle(body: JSONObject?): JSONObject {
            val receivedElapsedMs = SystemClock.elapsedRealtime()
            val request = body!!
            val type = request.optString("type", "")
            var normalizedType = type
            var ok = false
            var markerX = -1
            var markerY = -1
            var injectedEvents = 0
            if ("tap" == type) {
                val x = coordinate(request, "x")
                val y = coordinate(request, "y")
                ok = injectTap(x, y)
                injectedEvents = 2
                markerX = x
                markerY = y
            } else if ("swipe" == type) {
                val x1 = coordinate(request, "x1")
                val y1 = coordinate(request, "y1")
                val x2 = coordinate(request, "x2")
                val y2 = coordinate(request, "y2")
                val duration = clamp(request.optInt("duration", 240), 50, 1500)
                injectedEvents = injectSwipe(x1, y1, x2, y2, duration)
                ok = injectedEvents > 0
                markerX = x2
                markerY = y2
            } else if ("key" == type) {
                normalizedType = "key"
                ok = injectKey(keyCode(request.optString("key", "")))
                injectedEvents = 2
            } else if (isTouchStart(type)) {
                normalizedType = "touchStart"
                val x = coordinate(request, "x")
                val y = coordinate(request, "y")
                ok = injectTouchStart(
                    request.optLong("pointerId", 1L),
                    x,
                    y,
                    clientEventElapsedMs(request),
                )
                injectedEvents = 1
                markerX = x
                markerY = y
            } else if (isTouchMove(type)) {
                normalizedType = if (isTouchMoveBatch(type)) "touchMoveBatch" else "touchMove"
                val result = injectTouchMove(request)
                ok = result.injectedEvents > 0
                injectedEvents = result.injectedEvents
                markerX = result.lastX
                markerY = result.lastY
            } else if (isTouchEnd(type)) {
                normalizedType = "touchEnd"
                val x = coordinate(request, "x")
                val y = coordinate(request, "y")
                ok = injectTouchEnd(request.optLong("pointerId", 1L), x, y, false, request)
                injectedEvents = 1
                markerX = x
                markerY = y
            } else if (isTouchCancel(type)) {
                normalizedType = "touchCancel"
                val x = if (request.has("x")) coordinate(request, "x") else currentX()
                val y = if (request.has("y")) coordinate(request, "y") else currentY()
                ok = injectTouchEnd(request.optLong("pointerId", 1L), x, y, true, request)
                injectedEvents = 1
                markerX = x
                markerY = y
            } else {
                throw IOException("unsupported_input_type")
            }
            val injectionDoneElapsedMs = SystemClock.elapsedRealtime()
            if (!ok) {
                throw IOException("input_injection_failed")
            }
            val json = JSONObject()
            json.put("ok", true)
            json.put("type", normalizedType)
            json.put("requestType", type)
            json.put("backend", "privileged-inputmanager")
            json.put("transport", "webrtc-datachannel-input")
            json.put("stream", if (isStreamType(normalizedType)) "down-move-up" else "legacy-gesture")
            json.put("eventTimeMode", "client-event-elapsed-relative-uptime")
            json.put("injectedEvents", injectedEvents)
            json.put("lastMotionEventTimeUptimeMs", lastInjectedMotionEventTimeUptimeMs)
            if (isTouchMoveBatch(normalizedType) || isTouchMoveBatch(type)) {
                json.put("pointCount", pointCount(request))
            }
            json.put("inputReceiveElapsedMs", receivedElapsedMs)
            json.put("injectionDoneElapsedMs", injectionDoneElapsedMs)
            json.put(
                "injectionElapsedMs",
                java.lang.Math.max(0L, injectionDoneElapsedMs - receivedElapsedMs),
            )
            if (request.has("seq")) {
                json.put("seq", request.optLong("seq"))
            }
            if (request.has("clientElapsedMs")) {
                json.put("clientElapsedMs", request.optDouble("clientElapsedMs"))
            }
            val flashMarker = shouldFlashMarker(request, normalizedType)
            if (flashMarker) {
                json.put(
                    "marker",
                    SmartisaxTouchMarker.flash(
                        normalizedType,
                        if (request.has("seq")) request.optLong("seq") else -1L,
                        markerX,
                        markerY,
                    ),
                )
                SmartisaxWebRtcRuntime.requestInputFrameBoost("touch-marker-injected")
            } else {
                SmartisaxWebRtcRuntime.requestInputFrameBoost("input-" + normalizedType)
            }
            if (!flashMarker && request.optBoolean("markerStatus", false)) {
                json.put("marker", SmartisaxTouchMarker.statusJson())
            }
            return json
        }

        private fun isTouchStart(type: String): Boolean {
            return "touchStart" == type || "pointerDown" == type || "down" == type
        }

        private fun isTouchMove(type: String): Boolean {
            return "touchMove" == type || "pointerMove" == type || "move" == type ||
                "touchMoveBatch" == type || "moveBatch" == type
        }

        private fun isTouchMoveBatch(type: String): Boolean {
            return "touchMoveBatch" == type || "moveBatch" == type
        }

        private fun isTouchEnd(type: String): Boolean {
            return "touchEnd" == type || "pointerUp" == type || "up" == type
        }

        private fun isTouchCancel(type: String): Boolean {
            return "touchCancel" == type || "pointerCancel" == type || "cancel" == type
        }

        private fun isStreamType(type: String): Boolean {
            return "touchStart" == type || "touchMove" == type || "touchMoveBatch" == type ||
                "touchEnd" == type || "touchCancel" == type
        }

        private fun shouldFlashMarker(body: JSONObject, normalizedType: String): Boolean {
            if ("key" == normalizedType) {
                return false
            }
            val defaultValue = "touchMove" != normalizedType && "touchMoveBatch" != normalizedType
            return body.optBoolean("marker", defaultValue)
        }

        @Throws(IOException::class)
        private fun keyCode(key: String): Int {
            if ("BACK".equals(key, ignoreCase = true)) {
                return KeyEvent.KEYCODE_BACK
            }
            if ("HOME".equals(key, ignoreCase = true)) {
                return KeyEvent.KEYCODE_HOME
            }
            throw IOException("unsupported_key_" + key)
        }

        private fun pointCount(body: JSONObject): Int {
            val points = body.optJSONArray("points")
            return points?.length() ?: 0
        }

        @Throws(IOException::class)
        private fun coordinate(body: JSONObject, key: String): Int {
            if (!body.has(key)) {
                throw IOException("missing_coordinate_" + key)
            }
            return clamp(body.optInt(key, -1), 0, 10000)
        }

        private fun clamp(value: Int, min: Int, max: Int): Int {
            return java.lang.Math.max(min, java.lang.Math.min(max, value))
        }

        @Throws(IOException::class)
        private fun injectTap(x: Int, y: Int): Boolean {
            val now = SystemClock.uptimeMillis()
            return injectMotion(MotionEvent.ACTION_DOWN, now, now, x, y) &&
                injectMotion(MotionEvent.ACTION_UP, now, now + 40, x, y)
        }

        @Throws(IOException::class)
        private fun injectKey(keyCode: Int): Boolean {
            val downTime = SystemClock.uptimeMillis()
            return injectInputEvent(
                KeyEvent(
                    downTime,
                    downTime,
                    KeyEvent.ACTION_DOWN,
                    keyCode,
                    0,
                    0,
                    KeyCharacterMap.VIRTUAL_KEYBOARD,
                    0,
                    KeyEvent.FLAG_FROM_SYSTEM,
                    InputDevice.SOURCE_KEYBOARD,
                ),
            ) && injectInputEvent(
                KeyEvent(
                    downTime,
                    downTime + 40,
                    KeyEvent.ACTION_UP,
                    keyCode,
                    0,
                    0,
                    KeyCharacterMap.VIRTUAL_KEYBOARD,
                    0,
                    KeyEvent.FLAG_FROM_SYSTEM,
                    InputDevice.SOURCE_KEYBOARD,
                ),
            )
        }

        @Throws(IOException::class)
        private fun injectSwipe(x1: Int, y1: Int, x2: Int, y2: Int, duration: Int): Int {
            val downTime = SystemClock.uptimeMillis()
            var ok = injectMotion(MotionEvent.ACTION_DOWN, downTime, downTime, x1, y1)
            var injected = if (ok) 1 else 0
            val steps = java.lang.Math.max(2, java.lang.Math.min(12, duration / 50))
            for (i in 1 until steps) {
                val fraction = i / steps.toFloat()
                val x = java.lang.Math.round(x1 + (x2 - x1) * fraction)
                val y = java.lang.Math.round(y1 + (y2 - y1) * fraction)
                if (injectMotion(
                        MotionEvent.ACTION_MOVE,
                        downTime,
                        downTime + duration * i / steps,
                        x,
                        y,
                    )
                ) {
                    injected += 1
                } else {
                    ok = false
                }
            }
            if (injectMotion(MotionEvent.ACTION_UP, downTime, downTime + duration, x2, y2)) {
                injected += 1
            } else {
                ok = false
            }
            return if (ok) injected else 0
        }

        @Throws(IOException::class)
        private fun injectTouchStart(
            pointerId: Long,
            x: Int,
            y: Int,
            clientEventElapsedMs: Double,
        ): Boolean {
            synchronized(TOUCH_LOCK) {
                if (streamActive) {
                    injectMotion(
                        MotionEvent.ACTION_CANCEL,
                        streamDownTime,
                        SystemClock.uptimeMillis(),
                        streamLastX,
                        streamLastY,
                    )
                    streamActive = false
                }
                streamDownTime = SystemClock.uptimeMillis()
                streamPointerId = pointerId
                streamLastX = x
                streamLastY = y
                streamClientBaseElapsedMs = clientEventElapsedMs
                streamDeviceBaseUptimeMs = streamDownTime
                streamLastEventTimeUptimeMs = streamDownTime
                streamClientTimingActive = isFinite(clientEventElapsedMs)
                streamActive = injectMotion(
                    MotionEvent.ACTION_DOWN,
                    streamDownTime,
                    streamDownTime,
                    x,
                    y,
                )
                return streamActive
            }
        }

        @Throws(IOException::class, JSONException::class)
        private fun injectTouchMove(body: JSONObject): MoveResult {
            synchronized(TOUCH_LOCK) {
                if (!streamActive) {
                    throw IOException("touch_stream_not_active")
                }
                val pointerId = body.optLong("pointerId", streamPointerId)
                if (pointerId != streamPointerId) {
                    throw IOException("touch_stream_pointer_mismatch")
                }
                val points = body.optJSONArray("points")
                if (points != null && points.length() > 0) {
                    var injected = 0
                    var lastX = streamLastX
                    var lastY = streamLastY
                    for (i in 0 until points.length()) {
                        val point = points.optJSONObject(i) ?: continue
                        val x = coordinate(point, "x")
                        val y = coordinate(point, "y")
                        val eventTime = streamEventTime(point)
                        if (injectMotion(MotionEvent.ACTION_MOVE, streamDownTime, eventTime, x, y)) {
                            injected += 1
                            lastX = x
                            lastY = y
                        }
                    }
                    streamLastX = lastX
                    streamLastY = lastY
                    return MoveResult(injected, lastX, lastY)
                }
                val x = coordinate(body, "x")
                val y = coordinate(body, "y")
                val ok = injectMotion(
                    MotionEvent.ACTION_MOVE,
                    streamDownTime,
                    streamEventTime(body),
                    x,
                    y,
                )
                if (ok) {
                    streamLastX = x
                    streamLastY = y
                }
                return MoveResult(if (ok) 1 else 0, streamLastX, streamLastY)
            }
        }

        @Throws(IOException::class)
        private fun injectTouchEnd(
            pointerId: Long,
            x: Int,
            y: Int,
            cancel: Boolean,
            body: JSONObject,
        ): Boolean {
            synchronized(TOUCH_LOCK) {
                if (!streamActive) {
                    throw IOException("touch_stream_not_active")
                }
                if (pointerId != streamPointerId) {
                    throw IOException("touch_stream_pointer_mismatch")
                }
                val eventTime = streamEventTime(body)
                val ok = injectMotion(
                    if (cancel) MotionEvent.ACTION_CANCEL else MotionEvent.ACTION_UP,
                    streamDownTime,
                    eventTime,
                    x,
                    y,
                )
                streamLastX = x
                streamLastY = y
                streamActive = false
                streamPointerId = 0L
                streamDownTime = 0L
                streamClientTimingActive = false
                streamClientBaseElapsedMs = 0.0
                streamDeviceBaseUptimeMs = 0L
                streamLastEventTimeUptimeMs = 0L
                return ok
            }
        }

        private fun streamEventTime(body: JSONObject): Long {
            val now = SystemClock.uptimeMillis()
            var eventTime = now
            val clientEventElapsedMs = clientEventElapsedMs(body)
            if (streamClientTimingActive && isFinite(clientEventElapsedMs)) {
                var deltaMs = java.lang.Math.round(clientEventElapsedMs - streamClientBaseElapsedMs)
                deltaMs = clampLong(deltaMs, 0L, 60000L)
                eventTime = streamDeviceBaseUptimeMs + deltaMs
            }
            eventTime = clampLong(eventTime, streamDownTime, now)
            if (eventTime < streamLastEventTimeUptimeMs) {
                eventTime = streamLastEventTimeUptimeMs
            }
            streamLastEventTimeUptimeMs = eventTime
            return eventTime
        }

        private fun clientEventElapsedMs(body: JSONObject?): Double {
            if (body == null) {
                return Double.NaN
            }
            if (body.has("clientEventElapsedMs")) {
                return body.optDouble("clientEventElapsedMs", Double.NaN)
            }
            if (body.has("eventElapsedMs")) {
                return body.optDouble("eventElapsedMs", Double.NaN)
            }
            if (body.has("e")) {
                return body.optDouble("e", Double.NaN)
            }
            return Double.NaN
        }

        private fun isFinite(value: Double): Boolean {
            return !value.isNaN() && !value.isInfinite()
        }

        private fun clampLong(value: Long, min: Long, max: Long): Long {
            return java.lang.Math.max(min, java.lang.Math.min(max, value))
        }

        private fun currentX(): Int {
            synchronized(TOUCH_LOCK) {
                return streamLastX
            }
        }

        private fun currentY(): Int {
            synchronized(TOUCH_LOCK) {
                return streamLastY
            }
        }

        @Throws(IOException::class)
        private fun injectMotion(
            action: Int,
            downTime: Long,
            eventTime: Long,
            x: Int,
            y: Int,
        ): Boolean {
            val event = MotionEvent.obtain(downTime, eventTime, action, x.toFloat(), y.toFloat(), 0)
            event.setSource(InputDevice.SOURCE_TOUCHSCREEN)
            try {
                val ok = injectInputEvent(event)
                if (ok) {
                    lastInjectedMotionEventTimeUptimeMs = eventTime
                }
                return ok
            } finally {
                event.recycle()
            }
        }

        @Throws(IOException::class)
        private fun injectInputEvent(event: InputEvent): Boolean {
            try {
                val manager: Any
                val inject: Method
                synchronized(INJECT_LOCK) {
                    if (inputManagerInstance == null || injectInputEventMethod == null) {
                        val inputManager = Class.forName("android.hardware.input.InputManager")
                        val getInstance = inputManager.getDeclaredMethod("getInstance")
                        inputManagerInstance = getInstance.invoke(null)
                        injectInputEventMethod = inputManager.getDeclaredMethod("injectInputEvent", InputEvent::class.java, Int::class.javaPrimitiveType)
                    }
                    manager = inputManagerInstance!!
                    inject = injectInputEventMethod!!
                }
                val result = inject.invoke(manager, event, 0)
                return java.lang.Boolean.TRUE == result
            } catch (error: ReflectiveOperationException) {
                throw IOException("inputmanager_reflection_failed", error)
            } catch (error: RuntimeException) {
                throw IOException("inputmanager_runtime_failed", error)
            }
        }
    }

    private class MoveResult(
        val injectedEvents: Int,
        val lastX: Int,
        val lastY: Int,
    )
}
