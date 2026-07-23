package com.smartisax.browser

import android.app.ActivityManager
import android.content.ComponentName
import android.content.Context
import android.os.IBinder
import android.os.IInterface
import android.os.Parcel
import android.os.SystemClock
import android.provider.Settings
import java.io.IOException
import org.json.JSONException
import org.json.JSONObject

private class SmartisaxOneStepController private constructor() {
    private interface Runtime {
        fun globalInt(context: Context?, key: String, fallback: Int): Int

        fun request(operation: String?): JSONObject

        @Throws(IOException::class, JSONException::class)
        fun input(body: JSONObject): JSONObject

        fun now(): Long

        fun sleep(ms: Long)

        fun foreground(context: Context?): JSONObject
    }

    private interface BinderParcelRuntime {
        fun windowManagerService(): Any?

        fun obtainParcel(): Any

        fun writeInterfaceToken(parcel: Any, token: String)

        fun writeInt(parcel: Any, value: Int)

        fun transact(binder: IBinder, code: Int, data: Any, reply: Any, flags: Int): Boolean

        fun readException(reply: Any)

        fun recycle(parcel: Any)
    }

    private interface InputInvoker {
        @Throws(Throwable::class)
        fun invoke(body: JSONObject): JSONObject
    }

    private object AndroidBinderParcelRuntime : BinderParcelRuntime {
        override fun windowManagerService(): Any? {
            val globalClass = Class.forName("android.view.WindowManagerGlobal")
            val serviceMethod = globalClass.getDeclaredMethod("getWindowManagerService")
            return serviceMethod.invoke(null)
        }

        override fun obtainParcel(): Any = Parcel.obtain()

        override fun writeInterfaceToken(parcel: Any, token: String) {
            (parcel as Parcel).writeInterfaceToken(token)
        }

        override fun writeInt(parcel: Any, value: Int) {
            (parcel as Parcel).writeInt(value)
        }

        override fun transact(
            binder: IBinder,
            code: Int,
            data: Any,
            reply: Any,
            flags: Int,
        ): Boolean {
            return binder.transact(code, data as Parcel, reply as Parcel, flags)
        }

        override fun readException(reply: Any) {
            (reply as Parcel).readException()
        }

        override fun recycle(parcel: Any) {
            (parcel as Parcel).recycle()
        }
    }

    private object ReflectiveInputInvoker : InputInvoker {
        override fun invoke(body: JSONObject): JSONObject {
            val controller =
                Class.forName("com.smartisax.browser.SmartisaxInputController")
            val method = controller.getDeclaredMethod("handle", JSONObject::class.java)
            method.setAccessible(true)
            return method.invoke(null, body) as JSONObject
        }
    }

    private object AndroidRuntime : Runtime {
        override fun globalInt(context: Context?, key: String, fallback: Int): Int {
            return try {
                Settings.Global.getInt(context!!.contentResolver, key, fallback)
            } catch (_: RuntimeException) {
                fallback
            }
        }

        override fun request(operation: String?): JSONObject {
            return requestProgrammaticWithRuntime(operation, AndroidBinderParcelRuntime)
        }

        override fun input(body: JSONObject): JSONObject {
            return invokeInput(body, ReflectiveInputInvoker)
        }

        override fun now(): Long = SystemClock.elapsedRealtime()

        override fun sleep(ms: Long) {
            try {
                Thread.sleep(maxOf(0L, ms))
            } catch (_: InterruptedException) {
                Thread.currentThread().interrupt()
            }
        }

        @Suppress("DEPRECATION")
        override fun foreground(context: Context?): JSONObject {
            return try {
                val activityManager =
                    context!!.getSystemService(Context.ACTIVITY_SERVICE) as ActivityManager?
                val tasks = activityManager?.getRunningTasks(1)
                val top = if (tasks.isNullOrEmpty()) null else tasks[0].topActivity
                foregroundFromTop(top)
            } catch (_: RuntimeException) {
                JSONObject()
            }
        }
    }

    companion object {
        private const val SIDEBAR_MODE_RIGHT = 2
        private const val SIDEBAR_MODE_EXIT = -1
        private const val SIDEBAR_REASON_AGENT = 0
        private const val IWINDOW_MANAGER_REQUEST_ZOOM = 2001
        private const val PROGRAMMATIC_WAIT_MS = 2800L
        private const val PROGRAMMATIC_RETRY_WAIT_MS = 1800L
        private const val RECOVERY_HOME_SETTLE_MS = 650L
        private const val RECOVERY_EXIT_WAIT_MS = 1000L
        private const val RECOVERY_ENTER_WAIT_MS = 3000L
        private const val FALLBACK_WAIT_MS = 1400L
        private const val STATE_POLL_MS = 120L

        @Throws(JSONException::class)
        private fun requestProgrammaticWithRuntime(
            operation: String?,
            runtime: BinderParcelRuntime,
        ): JSONObject {
            val json = JSONObject()
            val mode = if (operation == "exit") SIDEBAR_MODE_EXIT else SIDEBAR_MODE_RIGHT
            json.put("mode", mode)
            json.put("reason", SIDEBAR_REASON_AGENT)
            json.put("transactCode", IWINDOW_MANAGER_REQUEST_ZOOM)
            try {
                val service = runtime.windowManagerService()
                if (service !is IInterface) {
                    throw IOException("window_manager_service_not_iinterface")
                }
                val binder = service.asBinder()
                val data = runtime.obtainParcel()
                val reply = runtime.obtainParcel()
                try {
                    runtime.writeInterfaceToken(data, "android.view.IWindowManager")
                    runtime.writeInt(data, mode)
                    runtime.writeInt(data, SIDEBAR_REASON_AGENT)
                    val ok = runtime.transact(
                        binder,
                        IWINDOW_MANAGER_REQUEST_ZOOM,
                        data,
                        reply,
                        0,
                    )
                    runtime.readException(reply)
                    json.put("ok", ok)
                    json.put("method", "IWindowManager.transact(2001)")
                } finally {
                    runtime.recycle(reply)
                    runtime.recycle(data)
                }
            } catch (error: Exception) {
                json.put("ok", false)
                json.put(
                    "error",
                    error.javaClass.simpleName + ":" + limit(error.message, 120),
                )
            }
            return json
        }

        @Throws(IOException::class, JSONException::class)
        private fun invokeInput(body: JSONObject, invoker: InputInvoker): JSONObject {
            try {
                return invoker.invoke(body)
            } catch (error: java.lang.reflect.InvocationTargetException) {
                when (val cause = error.cause) {
                    is IOException -> throw cause
                    is JSONException -> throw cause
                    is RuntimeException -> throw cause
                    is Error -> throw cause
                    else -> throw IOException("input_controller_invoke_failed", cause)
                }
            } catch (error: ReflectiveOperationException) {
                throw IOException("input_controller_reflection_failed", error)
            }
        }

        @JvmStatic
        @Throws(JSONException::class, IOException::class)
        fun handle(context: Context?, operation: String?, display: JSONObject?): JSONObject {
            return handleWithRuntime(context, operation, display, AndroidRuntime)
        }

        @JvmStatic
        @Throws(JSONException::class)
        fun systemStateJson(context: Context?): JSONObject {
            return systemStateJsonWithRuntime(context, AndroidRuntime)
        }

        @JvmStatic
        @Throws(JSONException::class)
        fun stateJson(context: Context?): JSONObject {
            return stateJsonWithRuntime(context, AndroidRuntime)
        }

        @JvmStatic
        @Throws(JSONException::class)
        private fun requestProgrammatic(operation: String?): JSONObject {
            return AndroidRuntime.request(operation)
        }

        @JvmStatic
        @Throws(JSONException::class)
        private fun safeInput(body: JSONObject?): JSONObject {
            return safeInput(body, AndroidRuntime)
        }

        @JvmStatic
        @Throws(IOException::class, JSONException::class)
        private fun fallbackGesture(
            operation: String?,
            display: JSONObject?,
        ): JSONObject {
            return fallbackGesture(operation, display, AndroidRuntime)
        }

        @JvmStatic
        @Throws(JSONException::class)
        private fun waitForOperation(
            context: Context?,
            operation: String?,
            timeoutMs: Long,
        ): JSONObject {
            return waitForOperation(context, operation, timeoutMs, AndroidRuntime)
        }

        @JvmStatic
        private fun sleepQuietly(ms: Long) {
            AndroidRuntime.sleep(ms)
        }

        @Throws(JSONException::class, IOException::class)
        private fun handleWithRuntime(
            context: Context?,
            operation: String?,
            display: JSONObject?,
            runtime: Runtime,
        ): JSONObject {
            val result = JSONObject()
            result.put("operation", operation)
            result.put("before", stateJsonWithRuntime(context, runtime))
            val programmatic = runtime.request(operation)
            result.put("programmatic", programmatic)
            val afterProgrammatic =
                waitForOperation(context, operation, PROGRAMMATIC_WAIT_MS, runtime)
            result.put("afterProgrammatic", afterProgrammatic)
            if (!operationSatisfied(operation, afterProgrammatic)) {
                val retry = runtime.request(operation)
                result.put("programmaticRetry", retry)
                val afterRetry =
                    waitForOperation(context, operation, PROGRAMMATIC_RETRY_WAIT_MS, runtime)
                result.put("afterRetry", afterRetry)
            }
            val afterRetry = result.optJSONObject("afterRetry")
            var latest = afterRetry ?: afterProgrammatic
            if (!operationSatisfied(operation, latest) && operation == "enter") {
                val recovery = recoverEnterVisibility(context, runtime)
                result.put("visibilityRecovery", recovery)
                val afterRecovery = recovery.optJSONObject("afterEnter")
                if (afterRecovery != null) latest = afterRecovery
            }
            if (!operationSatisfied(operation, latest)) {
                val fallback = fallbackGesture(operation, display, runtime)
                result.put("fallback", fallback)
                result.put(
                    "afterFallback",
                    waitForOperation(context, operation, FALLBACK_WAIT_MS, runtime),
                )
            }
            val after = stateJsonWithRuntime(context, runtime)
            result.put("after", after)
            val satisfied = operationSatisfied(operation, after)
            result.put("satisfied", satisfied)
            if (!satisfied) result.put("failureReason", failureReason(operation, after))
            result.put("backend", "smartisan-one-step-window-manager")
            return result
        }

        @Throws(JSONException::class)
        private fun recoverEnterVisibility(context: Context?, runtime: Runtime): JSONObject {
            val json = JSONObject()
            json.put("strategy", "one_step_visibility_recovery_home_exit_enter")
            val home = JSONObject()
            home.put("type", "key")
            home.put("key", "HOME")
            home.put("marker", false)
            json.put("home", safeInput(home, runtime))
            runtime.sleep(RECOVERY_HOME_SETTLE_MS)
            json.put("afterHome", stateJsonWithRuntime(context, runtime))
            json.put("exit", runtime.request("exit"))
            json.put(
                "afterExit",
                waitForOperation(context, "exit", RECOVERY_EXIT_WAIT_MS, runtime),
            )
            json.put("enter", runtime.request("enter"))
            json.put(
                "afterEnter",
                waitForOperation(context, "enter", RECOVERY_ENTER_WAIT_MS, runtime),
            )
            return json
        }

        @Throws(JSONException::class)
        private fun safeInput(body: JSONObject?, runtime: Runtime): JSONObject {
            return try {
                runtime.input(body!!)
            } catch (error: Exception) {
                JSONObject()
                    .put("ok", false)
                    .put("error", error.javaClass.simpleName + ":" + limit(error.message, 120))
            }
        }

        @Throws(JSONException::class)
        private fun systemStateJsonWithRuntime(
            context: Context?,
            runtime: Runtime,
        ): JSONObject {
            val json = JSONObject()
            json.put("oneStep", stateJsonWithRuntime(context, runtime))
            val foreground = runtime.foreground(context)
            if (foreground.length() > 0) json.put("foreground", foreground)
            return json
        }

        @Throws(JSONException::class)
        private fun stateJsonWithRuntime(context: Context?, runtime: Runtime): JSONObject {
            val enabled = runtime.globalInt(context, "side_bar_mode", -1)
            val zoomType = runtime.globalInt(context, "side_bar_zoom_type", -1)
            val switchStatus = runtime.globalInt(context, "sidebar_switch_status", -1)
            val visible =
                zoomType == 1 || zoomType == SIDEBAR_MODE_RIGHT || switchStatus == 1
            val side = when (zoomType) {
                1 -> "left"
                SIDEBAR_MODE_RIGHT -> "right"
                else -> "none"
            }
            return JSONObject()
                .put("enabled", enabled == 1)
                .put("sideBarMode", enabled)
                .put("sideBarZoomType", zoomType)
                .put("sidebarSwitchStatus", switchStatus)
                .put("visible", visible)
                .put("side", side)
        }

        @Throws(IOException::class, JSONException::class)
        private fun fallbackGesture(
            operation: String?,
            display: JSONObject?,
            runtime: Runtime,
        ): JSONObject {
            if (operation == "exit") {
                val key = JSONObject()
                    .put("type", "key")
                    .put("key", "BACK")
                    .put("marker", false)
                return runtime.input(key).put("fallback", "back_key")
            }
            val width = maxOf(1, display!!.optInt("width", 1080))
            val height = maxOf(1, display.optInt("height", 2340))
            val y = maxOf(0, minOf(height - 1, java.lang.Math.round(height * 0.72f)))
            val swipe = JSONObject()
                .put("type", "swipe")
                .put("x1", maxOf(0, width - 2))
                .put("y1", y)
                .put("x2", maxOf(0, java.lang.Math.round(width * 0.42f)))
                .put("y2", y)
                .put("duration", 360)
                .put("marker", false)
            return runtime.input(swipe).put("fallback", "right_edge_swipe")
        }

        @JvmStatic
        private fun operationSatisfied(operation: String?, state: JSONObject): Boolean {
            val visible = state.optBoolean("visible", false)
            return if (operation == "exit") !visible else visible
        }

        @Throws(JSONException::class)
        private fun waitForOperation(
            context: Context?,
            operation: String?,
            timeoutMs: Long,
            runtime: Runtime,
        ): JSONObject {
            val start = runtime.now()
            var state = stateJsonWithRuntime(context, runtime)
            var polls = 0
            while (
                !operationSatisfied(operation, state) &&
                runtime.now() - start < timeoutMs
            ) {
                runtime.sleep(STATE_POLL_MS)
                polls += 1
                state = stateJsonWithRuntime(context, runtime)
            }
            val waited = maxOf(0L, runtime.now() - start)
            state.put("waitedMs", waited)
            state.put("polls", polls)
            state.put("satisfied", operationSatisfied(operation, state))
            return state
        }

        @JvmStatic
        private fun failureReason(operation: String?, state: JSONObject): String {
            if (operation == "exit") {
                return if (state.optBoolean("visible", false)) {
                    "one_step_exit_still_visible"
                } else {
                    "one_step_exit_not_confirmed"
                }
            }
            return if (state.optBoolean("visible", false)) {
                "one_step_enter_not_confirmed"
            } else {
                "one_step_enter_not_visible"
            }
        }

        private fun foregroundFromTop(top: ComponentName?): JSONObject {
            if (top == null) return JSONObject()
            return JSONObject()
                .put("package", top.packageName)
                .put("class", top.className)
                .put("isSmartisaxShell", top.packageName == "com.smartisax.browser")
                .put("isSettings", top.packageName == "com.android.settings")
        }

        @JvmStatic
        private fun limit(value: String?, max: Int): String {
            if (value == null) return ""
            return if (value.length <= max) value else value.substring(0, max)
        }
    }
}
