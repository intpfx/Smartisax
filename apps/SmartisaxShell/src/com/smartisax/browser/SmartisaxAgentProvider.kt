package com.smartisax.browser

import org.json.JSONException
import org.json.JSONObject
import java.io.IOException
import java.util.Locale
import kotlin.math.max
import kotlin.math.min

private interface SmartisaxAgentProvider {
    fun id(): String

    fun needsVision(): Boolean

    @Throws(Exception::class)
    fun plan(request: SmartisaxAgentRuntime.StepRequest): SmartisaxAgentAction
}

private class SmartisaxAgentAction private constructor(
    @JvmField val type: String,
    @JvmField val x: Int,
    @JvmField val y: Int,
    @JvmField val x1: Int,
    @JvmField val y1: Int,
    @JvmField val x2: Int,
    @JvmField val y2: Int,
    @JvmField val durationMs: Int,
    @JvmField val key: String,
    @JvmField val operation: String,
    @JvmField val nodeId: String,
    @JvmField val message: String,
    @JvmField val summary: String,
    @JvmField val confidence: Double,
) {
    fun isLowConfidence(): Boolean = confidence < LOW_CONFIDENCE_THRESHOLD

    @Throws(JSONException::class)
    fun toJson(): JSONObject {
        val json = JSONObject()
            .put("type", type)
            .put("confidence", confidence)
        if (summary.isNotEmpty()) {
            json.put("summary", summary)
        }
        when (type) {
            "tap" -> json.put("x", x).put("y", y)
            "swipe" -> json
                .put("x1", x1)
                .put("y1", y1)
                .put("x2", x2)
                .put("y2", y2)
                .put("durationMs", durationMs)
            "key" -> json.put("key", key)
            "wait" -> json.put("durationMs", durationMs)
            "one_step" -> json.put("operation", operation)
            "click_node" -> json.put("nodeId", nodeId)
            "ask_user", "finish" -> json.put("message", message)
        }
        return json
    }

    companion object {
        const val LOW_CONFIDENCE_THRESHOLD = 0.35

        @JvmStatic
        @Throws(IOException::class, JSONException::class)
        fun parseModelText(text: String?): SmartisaxAgentAction {
            val root = JSONObject(extractJsonObject(text))
            val actionValue = root.opt("action")
            val actionJson = if (actionValue is JSONObject) actionValue else root
            if (actionValue is String && !actionJson.has("type")) {
                actionJson.put("type", actionValue)
            }
            return fromJson(actionJson)
        }

        @JvmStatic
        @Throws(IOException::class)
        fun fromJson(json: JSONObject): SmartisaxAgentAction {
            val rawType = json.optString("type", json.optString("action", "")).trimLegacy()
            val type = when (val normalized = rawType.lowercase(Locale.US).replace('-', '_')) {
                "press_key" -> "key"
                "onestep", "one_step_mode", "sidebar" -> "one_step"
                "done", "complete" -> "finish"
                else -> normalized
            }
            val confidence = if (json.has("confidence")) json.optDouble("confidence", 0.0) else 0.5
            val summary = trimForModel(json.optString("summary", json.optString("reason", "")), 160)
            return when (type) {
                "tap" -> action(
                    type = type,
                    x = normalized(json, "x"),
                    y = normalized(json, "y"),
                    summary = summary,
                    confidence = confidence,
                )
                "swipe" -> action(
                    type = type,
                    x1 = normalized(json, "x1"),
                    y1 = normalized(json, "y1"),
                    x2 = normalized(json, "x2"),
                    y2 = normalized(json, "y2"),
                    durationMs = clamp(json.optInt("durationMs", json.optInt("duration", 240)), 50, 1500),
                    summary = summary,
                    confidence = confidence,
                )
                "key" -> {
                    val key = json.optString("key", "").trimLegacy().uppercase(Locale.US)
                    if (key != "BACK" && key != "HOME") {
                        throw IOException("unsupported_key_$key")
                    }
                    action(type = type, key = key, summary = summary, confidence = confidence)
                }
                "wait" -> action(
                    type = type,
                    durationMs = clamp(json.optInt("durationMs", json.optInt("duration", 750)), 250, 5000),
                    summary = summary,
                    confidence = confidence,
                )
                "one_step" -> action(
                    type = type,
                    operation = normalizedOperation(json),
                    summary = summary,
                    confidence = confidence,
                )
                "click_node", "node_click", "accessibility_click" -> action(
                    type = "click_node",
                    nodeId = normalizedNodeId(json),
                    summary = summary,
                    confidence = confidence,
                )
                "finish" -> action(
                    type = type,
                    message = trimForModel(json.optString("message", summary), 220),
                    summary = summary,
                    confidence = java.lang.Math.max(confidence, 0.5),
                )
                "ask_user" -> action(
                    type = type,
                    message = trimForModel(
                        json.optString("message", "Need user input before continuing."),
                        220,
                    ),
                    summary = summary,
                    confidence = confidence,
                )
                else -> throw IOException("unsupported_agent_action_$rawType")
            }
        }

        @JvmStatic
        fun schemaText(): String = "{" +
            "\"type\":\"click_node|tap|swipe|key|wait|one_step|finish|ask_user\"," +
            "\"confidence\":0.0-1.0," +
            "\"summary\":\"short reason\"," +
            "\"nodeId\":\"nodeId from accessibilityTree.nodes, for click_node\"," +
            "\"x\":0-10000,\"y\":0-10000," +
            "\"x1\":0-10000,\"y1\":0-10000,\"x2\":0-10000,\"y2\":0-10000," +
            "\"durationMs\":250-5000," +
            "\"key\":\"BACK|HOME\"," +
            "\"operation\":\"enter|exit\"," +
            "\"message\":\"only for finish or ask_user\"" +
            "}"

        private fun action(
            type: String,
            x: Int = -1,
            y: Int = -1,
            x1: Int = -1,
            y1: Int = -1,
            x2: Int = -1,
            y2: Int = -1,
            durationMs: Int = 0,
            key: String = "",
            operation: String = "",
            nodeId: String = "",
            message: String = "",
            summary: String,
            confidence: Double,
        ): SmartisaxAgentAction = SmartisaxAgentAction(
            type,
            x,
            y,
            x1,
            y1,
            x2,
            y2,
            durationMs,
            key,
            operation,
            nodeId,
            message,
            summary,
            confidence,
        )

        @Throws(IOException::class)
        private fun normalizedNodeId(json: JSONObject): String {
            val value = json.optString("nodeId", json.optString("node_id", "")).trimLegacy()
            if (!value.matches(Regex("n[0-9a-fA-F]{10}"))) {
                throw IOException("invalid_accessibility_node_id")
            }
            return value
        }

        @Throws(IOException::class)
        private fun normalizedOperation(json: JSONObject): String {
            val raw = json.optString(
                "operation",
                json.optString("mode", json.optString("state", "")),
            ).trimLegacy()
            return when (raw.lowercase(Locale.US).replace('-', '_')) {
                "open", "show", "right", "enter_right", "enter", "start" -> "enter"
                "close", "hide", "leave", "reset", "off", "exit", "stop" -> "exit"
                else -> throw IOException("unsupported_one_step_operation_$raw")
            }
        }

        @Throws(IOException::class)
        private fun normalized(json: JSONObject, key: String): Int {
            if (!json.has(key)) {
                throw IOException("missing_coordinate_$key")
            }
            val value = json.optInt(key, -1)
            if (value < 0 || value > 10000) {
                throw IOException("coordinate_out_of_range_$key")
            }
            return value
        }

        private fun clamp(value: Int, minimum: Int, maximum: Int): Int =
            max(minimum, min(maximum, value))

        private fun trimForModel(value: String?, maximum: Int): String {
            val trimmed = value.orEmpty().trimLegacy()
            return if (trimmed.length <= maximum) trimmed else trimmed.substring(0, maximum)
        }

        private fun String.trimLegacy(): String {
            var start = 0
            var end = length
            while (start < end && this[start].code <= 0x20) start += 1
            while (end > start && this[end - 1].code <= 0x20) end -= 1
            return substring(start, end)
        }

        @Throws(IOException::class)
        private fun extractJsonObject(text: String?): String {
            if (text == null) {
                throw IOException("empty_model_response")
            }
            val start = text.indexOf('{')
            if (start < 0) {
                throw IOException("model_response_missing_json_object")
            }
            var inString = false
            var escaped = false
            var depth = 0
            for (index in start until text.length) {
                val character = text[index]
                if (escaped) {
                    escaped = false
                    continue
                }
                if (character == '\\') {
                    escaped = inString
                    continue
                }
                if (character == '"') {
                    inString = !inString
                    continue
                }
                if (inString) continue
                if (character == '{') {
                    depth += 1
                } else if (character == '}') {
                    depth -= 1
                    if (depth == 0) {
                        return text.substring(start, index + 1)
                    }
                }
            }
            throw IOException("model_response_unclosed_json_object")
        }
    }
}
