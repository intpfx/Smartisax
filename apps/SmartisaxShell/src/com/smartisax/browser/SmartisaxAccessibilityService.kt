package com.smartisax.browser

import android.accessibilityservice.AccessibilityService
import android.accessibilityservice.AccessibilityServiceInfo
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.graphics.Rect
import android.provider.Settings
import android.view.accessibility.AccessibilityEvent
import android.view.accessibility.AccessibilityNodeInfo
import android.view.accessibility.AccessibilityWindowInfo
import java.security.MessageDigest
import java.util.Locale
import org.json.JSONArray
import org.json.JSONException
import org.json.JSONObject

@Suppress("DEPRECATION")
class SmartisaxAccessibilityService : AccessibilityService() {
    override fun onServiceConnected() {
        connect(this, AndroidLifecycleRuntime)
    }

    override fun onAccessibilityEvent(event: AccessibilityEvent?) = Unit

    override fun onInterrupt() = Unit

    override fun onUnbind(intent: Intent?): Boolean {
        clearActive(this)
        return super.onUnbind(intent)
    }

    private interface LifecycleRuntime {
        fun publish(
            service: SmartisaxAccessibilityService,
            info: AccessibilityServiceInfo,
        )
    }

    private interface Runtime {
        fun serviceToken(context: Context): String
        fun readEnabledServices(context: Context): String?
        fun writeEnabledServices(context: Context, value: String)
        fun writeAccessibilityEnabled(context: Context, value: Int)
        fun service(): ServiceHandle?
    }

    private interface ServiceHandle {
        fun activeRoot(): NodeHandle?
        fun windows(): List<WindowHandle?>?
    }

    private interface WindowHandle {
        fun id(): Int
        fun type(): Int
        fun active(): Boolean
        fun focused(): Boolean
        fun layer(): Int
        fun title(): CharSequence?
        fun bounds(out: Rect)
        fun root(): NodeHandle?
    }

    private interface NodeHandle {
        fun packageName(): CharSequence?
        fun className(): CharSequence?
        fun viewId(): String?
        fun text(): CharSequence?
        fun description(): CharSequence?
        fun bounds(out: Rect)
        fun clickable(): Boolean
        fun longClickable(): Boolean
        fun scrollable(): Boolean
        fun editable(): Boolean
        fun enabled(): Boolean
        fun focusable(): Boolean
        fun childCount(): Int
        fun child(index: Int): NodeHandle?
        fun parent(): NodeHandle?
        fun copy(): NodeHandle
        fun performClick(): Boolean
        fun recycle()
    }

    companion object {
        private const val MAX_NODES = 120
        private const val MAX_DEPTH = 8

        @Volatile
        private var activeService: SmartisaxAccessibilityService? = null

        @JvmStatic
        fun treeJson(context: Context?): JSONObject = treeJson(context, AndroidRuntime)

        @JvmStatic
        fun summaryJson(context: Context?): JSONObject =
            summaryJson(context, AndroidRuntime)

        @JvmStatic
        fun targetSummaryJson(context: Context?): JSONObject =
            targetSummaryJson(context, AndroidRuntime)

        @JvmStatic
        fun clickNode(context: Context?, nodeId: String?): JSONObject =
            clickNode(context, nodeId, AndroidRuntime)

        private fun connect(
            service: SmartisaxAccessibilityService,
            runtime: LifecycleRuntime,
        ) {
            activeService = service
            val info = AccessibilityServiceInfo()
            info.eventTypes =
                AccessibilityEvent.TYPE_WINDOW_STATE_CHANGED or
                    AccessibilityEvent.TYPE_WINDOW_CONTENT_CHANGED or
                    AccessibilityEvent.TYPE_WINDOWS_CHANGED
            info.feedbackType = AccessibilityServiceInfo.FEEDBACK_GENERIC
            info.flags =
                AccessibilityServiceInfo.FLAG_REPORT_VIEW_IDS or
                    AccessibilityServiceInfo.FLAG_RETRIEVE_INTERACTIVE_WINDOWS or
                    AccessibilityServiceInfo.FLAG_INCLUDE_NOT_IMPORTANT_VIEWS
            info.notificationTimeout = 80L
            runtime.publish(service, info)
        }

        private fun clearActive(service: SmartisaxAccessibilityService) {
            if (activeService === service) {
                activeService = null
            }
        }

        private fun treeJson(context: Context?, runtime: Runtime): JSONObject {
            ensureEnabled(context, runtime)
            val service = runtime.service()
            val json = baseStatus(context, service, runtime)
            if (service == null) {
                return json
            }
            val nodes = JSONArray()
            val windows = JSONArray()
            val count = intArrayOf(0)
            var rootCount = 0
            val root = service.activeRoot()
            if (root != null) {
                try {
                    collectNode(root, "0", 0, "active", nodes, count)
                    rootCount++
                    put(json, "hasActiveRoot", true)
                } finally {
                    root.recycle()
                }
            } else {
                put(json, "hasActiveRoot", false)
            }
            rootCount += collectWindowRoots(service, windows, nodes, count)
            put(json, "hasRoot", rootCount > 0)
            put(json, "rootCount", rootCount)
            put(json, "windowCount", windows.length())
            put(json, "windows", windows)
            put(json, "nodeCount", nodes.length())
            put(json, "truncated", count[0] >= MAX_NODES)
            put(json, "source", "android_accessibility_active_plus_windows")
            put(json, "nodes", nodes)
            return json
        }

        private fun collectWindowRoots(
            service: ServiceHandle,
            windows: JSONArray,
            nodes: JSONArray,
            count: IntArray,
        ): Int {
            val allWindows = try {
                service.windows()
            } catch (_: Exception) {
                return 0
            } ?: return 0
            var roots = 0
            for (window in allWindows) {
                if (window == null) {
                    continue
                }
                val windowJson = windowJson(window)
                var windowRoot: NodeHandle? = null
                try {
                    windowRoot = window.root()
                    put(windowJson, "hasRoot", windowRoot != null)
                    if (windowRoot != null) {
                        val windowKey = "w${window.id()}"
                        put(windowJson, "rootPath", "$windowKey:0")
                        collectNode(
                            windowRoot,
                            "$windowKey:0",
                            0,
                            windowKey,
                            nodes,
                            count,
                        )
                        roots++
                    }
                } catch (error: Exception) {
                    put(windowJson, "rootError", shortReason(error))
                } finally {
                    windowRoot?.recycle()
                }
                windows.put(windowJson)
            }
            return roots
        }

        private fun summaryJson(context: Context?, runtime: Runtime): JSONObject {
            val tree = treeJson(context, runtime)
            val summary = JSONObject()
            put(summary, "enabledSetting", tree.optBoolean("enabledSetting", false))
            put(summary, "connected", tree.optBoolean("connected", false))
            put(summary, "hasRoot", tree.optBoolean("hasRoot", false))
            put(summary, "rootCount", tree.optInt("rootCount", 0))
            put(summary, "windowCount", tree.optInt("windowCount", 0))
            put(summary, "nodeCount", tree.optInt("nodeCount", 0))
            put(summary, "truncated", tree.optBoolean("truncated", false))
            return summary
        }

        private fun targetSummaryJson(
            context: Context?,
            runtime: Runtime,
        ): JSONObject = targetSummary(treeJson(context, runtime))

        private fun targetSummary(tree: JSONObject): JSONObject {
            val summary = JSONObject()
            put(summary, "enabledSetting", tree.optBoolean("enabledSetting", false))
            put(summary, "connected", tree.optBoolean("connected", false))
            put(summary, "rootCount", tree.optInt("rootCount", 0))
            put(summary, "windowCount", tree.optInt("windowCount", 0))
            put(summary, "nodeCount", tree.optInt("nodeCount", 0))
            put(summary, "truncated", tree.optBoolean("truncated", false))
            val nodes = tree.optJSONArray("nodes")
            val samples = JSONArray()
            var oneStepAppNodes = 0
            var settingsNodes = 0
            if (nodes != null) {
                for (index in 0 until nodes.length()) {
                    val node = nodes.optJSONObject(index) ?: continue
                    val oneStepApp = isOneStepAppNode(node)
                    val settings = isSettingsNode(node)
                    if (oneStepApp) {
                        oneStepAppNodes++
                    }
                    if (settings) {
                        settingsNodes++
                    }
                    if ((oneStepApp || settings) && samples.length() < 5) {
                        val sample = JSONObject()
                        put(sample, "nodeId", node.optString("nodeId", ""))
                        put(
                            sample,
                            "description",
                            trim(node.optString("description", ""), 120),
                        )
                        put(sample, "text", trim(node.optString("text", ""), 80))
                        put(sample, "package", trim(node.optString("package", ""), 80))
                        put(sample, "clickable", node.optBoolean("clickable", false))
                        put(sample, "enabled", node.optBoolean("enabled", false))
                        val bounds = node.optJSONObject("bounds")
                        if (bounds != null) {
                            put(sample, "bounds", bounds)
                        }
                        samples.put(sample)
                    }
                }
            }
            put(summary, "oneStepAppNodeCount", oneStepAppNodes)
            put(summary, "settingsNodeCount", settingsNodes)
            put(summary, "sample", samples)
            return summary
        }

        private fun clickNode(
            context: Context?,
            nodeId: String?,
            runtime: Runtime,
        ): JSONObject {
            ensureEnabled(context, runtime)
            val result = JSONObject()
            put(result, "nodeId", nodeId)
            val service = runtime.service()
            if (service == null) {
                put(result, "ok", false)
                put(result, "reason", "accessibility_service_not_connected")
                return result
            }
            var target: NodeHandle? = null
            val root = service.activeRoot()
            try {
                if (root != null) {
                    target = findNode(root, "0", nodeId)
                    if (target != null) {
                        put(result, "source", "active")
                    }
                }
                if (target == null) {
                    target = findNodeInWindows(service, nodeId, result)
                }
                if (target == null) {
                    put(result, "ok", false)
                    put(result, "reason", "accessibility_node_not_found")
                    return result
                }
                put(
                    result,
                    "node",
                    nodeJson(
                        target,
                        "target",
                        0,
                        result.optString("source", ""),
                    ),
                )
                var clickable: NodeHandle? = target
                while (clickable != null && !clickable.clickable()) {
                    val parent = clickable.parent()
                    if (clickable !== target) {
                        clickable.recycle()
                    }
                    clickable = parent
                }
                if (clickable == null) {
                    put(result, "ok", false)
                    put(result, "reason", "accessibility_node_not_clickable")
                    return result
                }
                val performed = clickable.performClick()
                put(result, "ok", performed)
                put(result, "performed", performed)
                put(result, "clickedAncestor", clickable !== target)
                if (!performed) {
                    put(result, "reason", "accessibility_click_rejected")
                }
                if (clickable !== target) {
                    clickable.recycle()
                }
                return result
            } finally {
                target?.recycle()
                root?.recycle()
            }
        }

        private fun ensureEnabled(context: Context?, runtime: Runtime) {
            if (context == null) {
                return
            }
            try {
                val flattened = runtime.serviceToken(context)
                val enabled = runtime.readEnabledServices(context)
                if (enabled == null || !containsService(enabled, flattened)) {
                    val next =
                        if (enabled.isNullOrEmpty()) flattened else "$enabled:$flattened"
                    runtime.writeEnabledServices(context, next)
                }
                runtime.writeAccessibilityEnabled(context, 1)
            } catch (_: Exception) {
                // Preserve the Java Exception-not-Error boundary.
            }
        }

        private fun containsService(enabled: String?, service: String?): Boolean {
            if (enabled == null || service == null) {
                return false
            }
            for (part in enabled.split(":")) {
                if (service == part) {
                    return true
                }
            }
            return false
        }

        private fun baseStatus(
            context: Context?,
            service: ServiceHandle?,
            runtime: Runtime,
        ): JSONObject {
            val json = JSONObject()
            put(json, "enabledSetting", isEnabledSetting(context, runtime))
            put(json, "connected", service != null)
            put(json, "source", "android_accessibility")
            return json
        }

        private fun isEnabledSetting(context: Context?, runtime: Runtime): Boolean {
            if (context == null) {
                return false
            }
            return try {
                containsService(
                    runtime.readEnabledServices(context),
                    runtime.serviceToken(context),
                )
            } catch (_: Exception) {
                false
            }
        }

        private fun collectNode(
            node: NodeHandle?,
            path: String,
            depth: Int,
            source: String,
            nodes: JSONArray,
            count: IntArray,
        ) {
            if (node == null || depth > MAX_DEPTH || count[0] >= MAX_NODES) {
                return
            }
            if (isUseful(node)) {
                nodes.put(nodeJson(node, path, depth, source))
                count[0]++
            }
            val children = node.childCount()
            var index = 0
            while (index < children && count[0] < MAX_NODES) {
                val child = node.child(index)
                if (child != null) {
                    try {
                        collectNode(
                            child,
                            "$path.$index",
                            depth + 1,
                            source,
                            nodes,
                            count,
                        )
                    } finally {
                        child.recycle()
                    }
                }
                index++
            }
        }

        private fun findNode(
            node: NodeHandle?,
            path: String,
            wantedId: String?,
        ): NodeHandle? {
            if (node == null) {
                return null
            }
            if (nodeId(node, path) == wantedId) {
                return node.copy()
            }
            val children = node.childCount()
            for (index in 0 until children) {
                val child = node.child(index) ?: continue
                try {
                    val found = findNode(child, "$path.$index", wantedId)
                    if (found != null) {
                        return found
                    }
                } finally {
                    child.recycle()
                }
            }
            return null
        }

        private fun findNodeInWindows(
            service: ServiceHandle,
            wantedId: String?,
            result: JSONObject,
        ): NodeHandle? {
            val allWindows = try {
                service.windows()
            } catch (error: Exception) {
                put(result, "windowSearchError", shortReason(error))
                return null
            }
            if (allWindows == null) {
                put(result, "windowSearch", "unavailable")
                return null
            }
            for (window in allWindows) {
                if (window == null) {
                    continue
                }
                var root: NodeHandle? = null
                try {
                    root = window.root()
                    if (root == null) {
                        continue
                    }
                    val windowKey = "w${window.id()}"
                    val found = findNode(root, "$windowKey:0", wantedId)
                    if (found != null) {
                        put(result, "source", windowKey)
                        put(result, "windowId", window.id())
                        put(result, "windowType", windowTypeName(window.type()))
                        return found
                    }
                } catch (error: Exception) {
                    put(result, "windowSearchError", shortReason(error))
                } finally {
                    root?.recycle()
                }
            }
            return null
        }

        private fun isUseful(node: NodeHandle): Boolean =
            node.clickable() ||
                node.longClickable() ||
                node.scrollable() ||
                node.editable() ||
                hasText(node) ||
                safeString(node.viewId()).isNotEmpty()

        private fun hasText(node: NodeHandle): Boolean =
            safeString(node.text()).isNotEmpty() ||
                safeString(node.description()).isNotEmpty()

        private fun isOneStepAppNode(node: JSONObject): Boolean =
            node.optString("description", "").startsWith("smartisax:onestep:app|")

        private fun isSettingsNode(node: JSONObject): Boolean {
            val value =
                (
                    node.optString("package", "") + "|" +
                        node.optString("text", "") + "|" +
                        node.optString("description", "") + "|" +
                        node.optString("viewId", "")
                ).lowercase(Locale.US)
            return value.contains("com.android.settings") ||
                value.contains("package=com.android.settings") ||
                value.contains("settings") ||
                value.contains("设置")
        }

        private fun nodeJson(
            node: NodeHandle,
            path: String,
            depth: Int,
            source: String?,
        ): JSONObject {
            val json = JSONObject()
            val bounds = Rect()
            node.bounds(bounds)
            put(json, "nodeId", nodeId(node, path))
            put(json, "path", path)
            put(json, "depth", depth)
            if (!source.isNullOrEmpty()) {
                put(json, "source", source)
            }
            put(json, "package", safeString(node.packageName()))
            put(json, "class", shortClassName(safeString(node.className())))
            put(json, "text", trim(safeString(node.text()), 80))
            put(json, "description", trim(safeString(node.description()), 80))
            put(json, "viewId", trim(safeString(node.viewId()), 120))
            val boundsJson = JSONObject()
            put(boundsJson, "left", bounds.left)
            put(boundsJson, "top", bounds.top)
            put(boundsJson, "right", bounds.right)
            put(boundsJson, "bottom", bounds.bottom)
            put(json, "bounds", boundsJson)
            put(json, "clickable", node.clickable())
            put(json, "enabled", node.enabled())
            put(json, "focusable", node.focusable())
            put(json, "scrollable", node.scrollable())
            put(json, "editable", node.editable())
            return json
        }

        private fun windowJson(window: WindowHandle): JSONObject {
            val json = JSONObject()
            val bounds = Rect()
            try {
                window.bounds(bounds)
            } catch (_: Exception) {
                // Preserve Java's zero-bounds fallback.
            }
            put(json, "id", window.id())
            put(json, "type", windowTypeName(window.type()))
            put(json, "active", window.active())
            put(json, "focused", window.focused())
            put(json, "layer", window.layer())
            put(json, "title", trim(safeString(window.title()), 80))
            val boundsJson = JSONObject()
            put(boundsJson, "left", bounds.left)
            put(boundsJson, "top", bounds.top)
            put(boundsJson, "right", bounds.right)
            put(boundsJson, "bottom", bounds.bottom)
            put(json, "bounds", boundsJson)
            return json
        }

        private fun windowTypeName(type: Int): String =
            when (type) {
                AccessibilityWindowInfo.TYPE_APPLICATION -> "APPLICATION"
                AccessibilityWindowInfo.TYPE_INPUT_METHOD -> "INPUT_METHOD"
                AccessibilityWindowInfo.TYPE_SYSTEM -> "SYSTEM"
                AccessibilityWindowInfo.TYPE_ACCESSIBILITY_OVERLAY ->
                    "ACCESSIBILITY_OVERLAY"
                AccessibilityWindowInfo.TYPE_SPLIT_SCREEN_DIVIDER ->
                    "SPLIT_SCREEN_DIVIDER"
                else -> "UNKNOWN_$type"
            }

        private fun shortReason(error: Exception?): String {
            if (error == null) {
                return ""
            }
            val name = error.javaClass.simpleName
            val message = error.message
            return if (message.isNullOrEmpty()) name else trim("$name:$message", 120)
        }

        private fun nodeId(node: NodeHandle, path: String): String {
            val bounds = Rect()
            node.bounds(bounds)
            val raw =
                safeString(node.packageName()) + "|" +
                    safeString(node.className()) + "|" +
                    safeString(node.viewId()) + "|" +
                    safeString(node.text()) + "|" +
                    safeString(node.description()) + "|" +
                    bounds.flattenToString() + "|" +
                    path
            return "n${sha1(raw).substring(0, 10)}"
        }

        private fun sha1(value: String): String =
            try {
                val bytes =
                    MessageDigest.getInstance("SHA-1")
                        .digest(value.toByteArray(Charsets.UTF_8))
                buildString {
                    for (byte in bytes) {
                        append(String.format(Locale.US, "%02x", byte.toInt() and 0xff))
                    }
                }
            } catch (_: Exception) {
                Integer.toHexString(value.hashCode()) + "0000000000"
            }

        private fun shortClassName(value: String): String {
            val dot = value.lastIndexOf('.')
            return if (dot >= 0 && dot + 1 < value.length) {
                value.substring(dot + 1)
            } else {
                value
            }
        }

        private fun trim(value: String?, max: Int): String {
            if (value == null) {
                return ""
            }
            val clean =
                value.replace('\n', ' ').replace('\r', ' ').trim { it <= ' ' }
            return if (clean.length <= max) clean else clean.substring(0, max)
        }

        private fun safeString(value: CharSequence?): String = value?.toString() ?: ""

        private fun put(json: JSONObject, key: String, value: Any?) {
            try {
                json.put(key, value)
            } catch (_: JSONException) {
                // Preserve best-effort JSON assembly.
            }
        }

        private object AndroidLifecycleRuntime : LifecycleRuntime {
            override fun publish(
                service: SmartisaxAccessibilityService,
                info: AccessibilityServiceInfo,
            ) {
                service.serviceInfo = info
            }
        }

        private object AndroidRuntime : Runtime {
            override fun serviceToken(context: Context): String =
                ComponentName(
                    context.packageName,
                    SmartisaxAccessibilityService::class.java.name,
                ).flattenToString()

            override fun readEnabledServices(context: Context): String? =
                Settings.Secure.getString(
                    context.contentResolver,
                    Settings.Secure.ENABLED_ACCESSIBILITY_SERVICES,
                )

            override fun writeEnabledServices(context: Context, value: String) {
                Settings.Secure.putString(
                    context.contentResolver,
                    Settings.Secure.ENABLED_ACCESSIBILITY_SERVICES,
                    value,
                )
            }

            override fun writeAccessibilityEnabled(context: Context, value: Int) {
                Settings.Secure.putInt(
                    context.contentResolver,
                    Settings.Secure.ACCESSIBILITY_ENABLED,
                    value,
                )
            }

            override fun service(): ServiceHandle? =
                activeService?.let(::AndroidServiceHandle)
        }

        private class AndroidServiceHandle(
            private val service: SmartisaxAccessibilityService,
        ) : ServiceHandle {
            override fun activeRoot(): NodeHandle? =
                service.rootInActiveWindow?.let(::AndroidNodeHandle)

            override fun windows(): List<WindowHandle?>? =
                adaptWindows(service.windows)
        }

        private fun adaptWindows(
            windows: List<AccessibilityWindowInfo?>?,
        ): List<WindowHandle?>? =
            windows?.mapNotNull { window ->
                window?.let(::AndroidWindowHandle)
            }

        private class AndroidWindowHandle(
            private val window: AccessibilityWindowInfo,
        ) : WindowHandle {
            override fun id(): Int = window.id
            override fun type(): Int = window.type
            override fun active(): Boolean = window.isActive
            override fun focused(): Boolean = window.isFocused
            override fun layer(): Int = window.layer
            override fun title(): CharSequence? = window.title
            override fun bounds(out: Rect) = window.getBoundsInScreen(out)
            override fun root(): NodeHandle? = window.root?.let(::AndroidNodeHandle)
        }

        private class AndroidNodeHandle(
            private val node: AccessibilityNodeInfo,
        ) : NodeHandle {
            override fun packageName(): CharSequence? = node.packageName
            override fun className(): CharSequence? = node.className
            override fun viewId(): String? = node.viewIdResourceName
            override fun text(): CharSequence? = node.text
            override fun description(): CharSequence? = node.contentDescription
            override fun bounds(out: Rect) = node.getBoundsInScreen(out)
            override fun clickable(): Boolean = node.isClickable
            override fun longClickable(): Boolean = node.isLongClickable
            override fun scrollable(): Boolean = node.isScrollable
            override fun editable(): Boolean = node.isEditable
            override fun enabled(): Boolean = node.isEnabled
            override fun focusable(): Boolean = node.isFocusable
            override fun childCount(): Int = node.childCount
            override fun child(index: Int): NodeHandle? =
                node.getChild(index)?.let(::AndroidNodeHandle)

            override fun parent(): NodeHandle? = node.parent?.let(::AndroidNodeHandle)

            override fun copy(): NodeHandle =
                AndroidNodeHandle(AccessibilityNodeInfo.obtain(node))

            override fun performClick(): Boolean =
                node.performAction(AccessibilityNodeInfo.ACTION_CLICK)

            override fun recycle() = node.recycle()
        }
    }
}
