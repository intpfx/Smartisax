package com.smartisax.browser

import android.content.Context
import android.content.SharedPreferences
import org.json.JSONArray
import org.json.JSONException
import org.json.JSONObject
import java.io.BufferedReader
import java.io.IOException
import java.io.InputStream
import java.io.InputStreamReader
import java.net.HttpURLConnection
import java.net.InetAddress
import java.net.SocketException
import java.net.SocketTimeoutException
import java.net.UnknownHostException
import java.net.URL
import java.nio.charset.StandardCharsets
import java.util.Locale
import kotlin.math.max
import kotlin.math.min

private class SmartisaxAgentConfig private constructor(
    @JvmField val providerPreference: String,
    @JvmField val mimoApiKey: String?,
    @JvmField val deepSeekApiKey: String?,
    @JvmField val mimoChatUrl: String,
    @JvmField val deepSeekBaseUrl: String,
    @JvmField val mimoModel: String,
    @JvmField val deepSeekModel: String,
) {
    fun selectedProviderId(): String = when {
        providerPreference != PROVIDER_AUTO -> providerPreference
        hasMimoKey() -> PROVIDER_MIMO
        hasDeepSeekKey() -> PROVIDER_DEEPSEEK
        else -> ""
    }

    fun hasMimoKey(): Boolean = mimoApiKey?.trimLegacy()?.isNotEmpty() == true

    fun hasDeepSeekKey(): Boolean = deepSeekApiKey?.trimLegacy()?.isNotEmpty() == true

    fun deepSeekChatUrl(): String {
        val base = trimTrailingSlash(deepSeekBaseUrl)
        return if (base.endsWith("/chat/completions")) base else "$base/chat/completions"
    }

    @Throws(JSONException::class)
    fun redactedJson(): JSONObject = JSONObject()
        .put("provider", providerPreference)
        .put("selectedProvider", selectedProviderId())
        .put("mimoKeySet", hasMimoKey())
        .put("deepSeekKeySet", hasDeepSeekKey())
        .put("mimoModel", mimoModel)
        .put("deepSeekModel", deepSeekModel)
        .put("mimoChatUrl", mimoChatUrl)
        .put("deepSeekBaseUrl", deepSeekBaseUrl)

    fun redact(value: String?): String {
        var result = value.orEmpty()
        if (hasMimoKey()) result = result.replace(mimoApiKey!!, "[mimo-api-key]")
        if (hasDeepSeekKey()) result = result.replace(deepSeekApiKey!!, "[deepseek-api-key]")
        return result
    }

    companion object {
        const val PROVIDER_AUTO = "auto"
        const val PROVIDER_MIMO = "mimo_v25_vision"
        const val PROVIDER_DEEPSEEK = "deepseek_text"
        const val PROVIDER_MOCK = "mock"
        const val DEFAULT_MIMO_MODEL = "mimo-v2.5"
        const val DEFAULT_DEEPSEEK_MODEL = "deepseek-v4-flash"
        const val DEFAULT_MIMO_CHAT_URL = "https://api.xiaomimimo.com/v1/chat/completions"
        const val DEFAULT_DEEPSEEK_BASE_URL = "https://api.deepseek.com"
        private const val PREFS = "smartisax_agent"
        private const val KEY_PROVIDER = "provider"
        private const val KEY_MIMO_API_KEY = "mimo_api_key"
        private const val KEY_DEEPSEEK_API_KEY = "deepseek_api_key"

        @JvmStatic
        fun load(context: Context): SmartisaxAgentConfig {
            val preferences = context.applicationContext.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
            return SmartisaxAgentConfig(
                normalizeProvider(preferences.getString(KEY_PROVIDER, PROVIDER_AUTO)),
                preferences.getString(KEY_MIMO_API_KEY, ""),
                preferences.getString(KEY_DEEPSEEK_API_KEY, ""),
                DEFAULT_MIMO_CHAT_URL,
                DEFAULT_DEEPSEEK_BASE_URL,
                DEFAULT_MIMO_MODEL,
                DEFAULT_DEEPSEEK_MODEL,
            )
        }

        @JvmStatic
        fun save(context: Context, json: JSONObject) {
            val preferences = context.applicationContext.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
            val editor = preferences.edit()
            editor.putString(KEY_PROVIDER, normalizeProvider(json.optString("provider", PROVIDER_AUTO)))
            updateSecret(editor, KEY_MIMO_API_KEY, optionalString(json, "mimoApiKey"))
            updateSecret(editor, KEY_DEEPSEEK_API_KEY, optionalString(json, "deepSeekApiKey"))
            editor.apply()
        }

        private fun optionalString(json: JSONObject, key: String): String? =
            if (json.has(key)) json.optString(key, "") else null

        private fun updateSecret(editor: SharedPreferences.Editor, key: String, value: String?) {
            if (value == null) return
            val trimmed = value.trimLegacy()
            if (trimmed == "__clear__") {
                editor.remove(key)
            } else if (trimmed.isNotEmpty()) {
                editor.putString(key, trimmed)
            }
        }

        private fun normalizeProvider(provider: String?): String {
            val value = provider?.trimLegacy() ?: PROVIDER_AUTO
            return if (value == PROVIDER_MIMO || value == PROVIDER_DEEPSEEK ||
                value == PROVIDER_MOCK || value == PROVIDER_AUTO
            ) value else PROVIDER_AUTO
        }

        private fun trimTrailingSlash(value: String?): String {
            var result = value?.trimLegacy().orEmpty()
            while (result.endsWith('/') && result.length > 1) result = result.dropLast(1)
            return result.ifEmpty { DEFAULT_DEEPSEEK_BASE_URL }
        }

        private fun String.trimLegacy(): String {
            var start = 0
            var end = length
            while (start < end && this[start].code <= 0x20) start += 1
            while (end > start && this[end - 1].code <= 0x20) end -= 1
            return substring(start, end)
        }
    }
}

internal object SmartisaxAgentConfigFacade {
    fun save(context: Context, json: JSONObject) = SmartisaxAgentConfig.save(context, json)
}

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

private class SmartisaxAgentProviders private constructor() {
    private fun interface HostResolver {
        @Throws(UnknownHostException::class)
        fun resolve(host: String)
    }

    companion object {
        private val systemHostResolver = HostResolver { host -> InetAddress.getByName(host) }
        @Volatile private var hostResolver = systemHostResolver

        private fun setHostResolverForTests(resolver: HostResolver?) {
            hostResolver = resolver ?: systemHostResolver
        }

        @JvmStatic
        @Throws(IOException::class)
        fun create(id: String?): SmartisaxAgentProvider = when (id) {
            SmartisaxAgentConfig.PROVIDER_MIMO -> MimoVisionProvider()
            SmartisaxAgentConfig.PROVIDER_DEEPSEEK -> DeepSeekTextProvider()
            SmartisaxAgentConfig.PROVIDER_MOCK -> MockProvider()
            else -> throw IOException("unknown_agent_provider_$id")
        }

        private class MimoVisionProvider : SmartisaxAgentProvider {
            override fun id() = SmartisaxAgentConfig.PROVIDER_MIMO
            override fun needsVision() = true
            override fun plan(request: SmartisaxAgentRuntime.StepRequest): SmartisaxAgentAction {
                if (!request.config.hasMimoKey()) throw IOException("missing_mimo_api_key")
                networkPreflight(request.config.mimoChatUrl)
                val body = chatEnvelope(request.config.mimoModel)
                val messages = JSONArray()
                messages.put(systemMessage(true))
                val content = JSONArray()
                content.put(JSONObject().put("type", "text").put("text", stepPrompt(request, true)))
                content.put(JSONObject().put("type", "image_url").put("image_url",
                    JSONObject().put("url", request.observation.jpegDataUrl())))
                messages.put(JSONObject().put("role", "user").put("content", content))
                body.put("messages", messages)
                return actionFromChatResponse(postJson(
                    request.config.mimoChatUrl, request.config.mimoApiKey!!, body))
            }
        }

        private class DeepSeekTextProvider : SmartisaxAgentProvider {
            override fun id() = SmartisaxAgentConfig.PROVIDER_DEEPSEEK
            override fun needsVision() = false
            override fun plan(request: SmartisaxAgentRuntime.StepRequest): SmartisaxAgentAction {
                if (!request.config.hasDeepSeekKey()) throw IOException("missing_deepseek_api_key")
                networkPreflight(request.config.deepSeekChatUrl())
                val body = chatEnvelope(request.config.deepSeekModel)
                val messages = JSONArray()
                messages.put(systemMessage(false))
                messages.put(JSONObject().put("role", "user").put("content", stepPrompt(request, false)))
                body.put("messages", messages)
                return actionFromChatResponse(postJson(
                    request.config.deepSeekChatUrl(), request.config.deepSeekApiKey!!, body))
            }
        }

        private class MockProvider : SmartisaxAgentProvider {
            override fun id() = SmartisaxAgentConfig.PROVIDER_MOCK
            override fun needsVision() = false
            override fun plan(request: SmartisaxAgentRuntime.StepRequest): SmartisaxAgentAction {
                val json = JSONObject()
                if (request.stepIndex <= 1 &&
                    !request.goal.lowercase(Locale.getDefault()).contains("finish")
                ) {
                    json.put("type", "wait")
                    json.put("durationMs", 500)
                    json.put("confidence", 0.8)
                    json.put("summary", "mock first step")
                } else {
                    json.put("type", "finish")
                    json.put("confidence", 0.9)
                    json.put("message", "Mock provider completed the task.")
                    json.put("summary", "mock finish")
                }
                return SmartisaxAgentAction.fromJson(json)
            }
        }

        @Throws(JSONException::class)
        private fun chatEnvelope(model: String): JSONObject {
            val body = JSONObject()
            body.put("model", model)
            body.put("temperature", 0.1)
            body.put("max_tokens", 600)
            body.put("response_format", JSONObject().put("type", "json_object"))
            return body
        }

        @Throws(JSONException::class)
        private fun systemMessage(hasVision: Boolean): JSONObject {
            val vision = if (hasVision) {
                "You can inspect the attached phone screenshot directly."
            } else {
                "You cannot see the screen image. If the next action requires visual context, return ask_user."
            }
            return JSONObject().put("role", "system").put("content",
                "You are Smartisax Agent running on a Smartisan R2 phone. " + vision +
                    " Return exactly one strict JSON object and no markdown. " +
                    "Allowed action schema: " + SmartisaxAgentAction.schemaText() + ". " +
                    "If accessibilityTree has a suitable enabled clickable node, prefer click_node with that nodeId over tap. " +
                    "Only use tap when no reliable accessibility node exists for the target. " +
                    "Coordinates are normalized integers from 0 to 10000 over the whole phone screen. " +
                    "When tapping a visible icon or control, choose the visual center of that target. " +
                    "Avoid tap y coordinates in the top or bottom 10 percent unless the goal explicitly targets a system edge. " +
                    "Use one_step with operation enter to open Smartisan One Step/right sidebar; " +
                    "use one_step with operation exit to close it. Prefer this semantic action over guessing edge swipes. " +
                    "If systemState.oneStep.visible is true and the goal does not need One Step, exit it before normal app taps. " +
                    "Smartisax Shell may be the phone HOME app; if foreground.isSmartisaxShell is true, pressing HOME can keep the same Shell screen. " +
                    "If foreground.isSettings is true for a Settings goal, the target app is already visible and finish is allowed. " +
                    "For goals that open the Settings app from Smartisax Shell, use a Settings accessibility node if present; otherwise use one_step enter and then tap the gear-shaped Settings icon in the One Step top app strip. " +
                    "After any tap, swipe, key, one_step, or click_node action, wait for the next screenshot observation before returning finish, unless the latest foreground/accessibility state already confirms the target app is visible. " +
                    "Never request shell, root, adb, fastboot, file deletion, data clearing, or privileged commands.")
        }

        @Throws(JSONException::class)
        private fun stepPrompt(request: SmartisaxAgentRuntime.StepRequest, hasVision: Boolean): String {
            val json = JSONObject()
            json.put("goal", request.goal)
            json.put("step", request.stepIndex)
            json.put("maxSteps", SmartisaxAgentRuntime.MAX_STEPS)
            json.put("provider", request.providerId)
            json.put("vision", if (hasVision) "screenshot_attached" else "not_available")
            json.put("display", request.displayJson)
            json.put("systemState", request.systemState)
            json.put("accessibilityTree", request.accessibilityTree)
            json.put("lastResult", request.lastResult)
            json.put("history", request.history)
            json.put("actionSchema", SmartisaxAgentAction.schemaText())
            json.put("instruction",
                "Choose exactly one safe next action. Prefer finish when the goal is already satisfied. " +
                    "Prefer click_node for enabled clickable accessibilityTree.nodes that match the intended target. " +
                    "Use tap only when the target has no reliable accessibility node. " +
                    "Use one_step enter/exit for Smartisan One Step mode instead of inventing screen-edge coordinates. " +
                    "If systemState.oneStep.visible=true and the goal is unrelated to One Step, use one_step exit first. " +
                    "If the goal is to open Settings and foreground.isSmartisaxShell=true, do not press HOME repeatedly; " +
                    "if foreground.isSettings=true, return finish. " +
                    "use a Settings accessibility node if present, otherwise enter One Step and tap the gear-shaped Settings icon in the top app strip. " +
                    "If history shows key(HOME) with postActionCheck.screenChanged=false, never return HOME again. " +
                    "If history shows a tap/swipe/key/one_step/click_node action without postActionCheck.screenChanged=true, do not finish; " +
                    "try a better grounded action or ask_user, unless systemState.foreground or accessibilityTree confirms the target app is already visible. " +
                    "Use ask_user when the safe next step is ambiguous.")
            return json.toString()
        }

        @Throws(IOException::class, JSONException::class)
        private fun actionFromChatResponse(response: String): SmartisaxAgentAction {
            val root = JSONObject(response)
            val choices = root.optJSONArray("choices")
            if (choices == null || choices.length() == 0) throw IOException("provider_response_missing_choices")
            val choice = choices.optJSONObject(0)
            val message = choice?.optJSONObject("message")
                ?: throw IOException("provider_response_missing_message")
            var content = message.optString("content", "")
            if (content.isEmpty()) {
                val toolCalls = message.optJSONArray("tool_calls")
                if (toolCalls != null && toolCalls.length() > 0) {
                    val function = toolCalls.optJSONObject(0)!!.optJSONObject("function")
                    content = function?.optString("arguments", "") ?: ""
                }
            }
            return SmartisaxAgentAction.parseModelText(content)
        }

        @Throws(IOException::class)
        private fun postJson(url: String, apiKey: String, body: JSONObject): String {
            var connection: HttpURLConnection? = null
            val host = hostOf(url)
            try {
                connection = URL(url).openConnection() as HttpURLConnection
                connection.requestMethod = "POST"
                connection.connectTimeout = 6000
                connection.readTimeout = 20000
                connection.doOutput = true
                connection.setRequestProperty("Authorization", "Bearer $apiKey")
                connection.setRequestProperty("Content-Type", "application/json; charset=utf-8")
                val data = body.toString().toByteArray(StandardCharsets.UTF_8)
                connection.setFixedLengthStreamingMode(data.size)
                val out = connection.outputStream
                try { out.write(data) } finally { out.close() }
                val code = connection.responseCode
                val response = readBody(if (code in 200..299) connection.inputStream else connection.errorStream)
                if (code !in 200..299) throw IOException("provider_http_$code ${limit(response, 280)}")
                return response
            } catch (error: UnknownHostException) {
                throw IOException("provider_network_dns_unavailable host=$host", error)
            } catch (error: SocketTimeoutException) {
                throw IOException("provider_request_timeout host=$host", error)
            } catch (error: SocketException) {
                throw IOException("provider_network_unavailable host=$host error=${limit(error.message, 120)}", error)
            } finally { connection?.disconnect() }
        }

        @Throws(IOException::class)
        private fun networkPreflight(url: String) {
            val host = hostOf(url)
            if (host.isEmpty()) throw IOException("provider_network_invalid_host")
            try { hostResolver.resolve(host) }
            catch (error: UnknownHostException) {
                throw IOException("provider_network_dns_unavailable host=$host", error)
            }
        }

        @Throws(IOException::class)
        private fun hostOf(url: String): String = try { URL(url).host }
        catch (error: Exception) { throw IOException("provider_network_invalid_url", error) }

        @Throws(IOException::class)
        private fun readBody(stream: InputStream?): String {
            if (stream == null) return ""
            val reader = BufferedReader(InputStreamReader(stream, StandardCharsets.UTF_8))
            val builder = StringBuilder()
            try {
                while (true) {
                    val line = reader.readLine() ?: break
                    if (builder.length + line.length > 128 * 1024) {
                        throw IOException("provider_response_too_large")
                    }
                    builder.append(line)
                }
            } finally { reader.close() }
            return builder.toString()
        }

        private fun limit(value: String?, maximum: Int): String = when {
            value == null -> ""
            value.length <= maximum -> value
            else -> value.substring(0, maximum)
        }
    }
}
