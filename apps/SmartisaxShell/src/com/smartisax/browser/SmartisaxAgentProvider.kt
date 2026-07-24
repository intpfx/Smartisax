package com.smartisax.browser

import android.content.Context
import android.content.SharedPreferences
import android.graphics.Point
import android.os.SystemClock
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

internal class SmartisaxAgentConfig private constructor(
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
                    JSONObject().put("url", request.observation!!.jpegDataUrl())))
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

internal class SmartisaxScreenCapture private constructor() {
    private fun interface ClassResolver {
        @Throws(ReflectiveOperationException::class)
        fun resolve(className: String): Class<*>
    }

    private fun interface MethodInvoker {
        @Throws(ReflectiveOperationException::class)
        fun invoke(
            method: java.lang.reflect.Method,
            receiver: Any?,
            arguments: Array<out Any?>,
        ): Any?
    }

    private fun interface BitmapEncoder {
        @Throws(IOException::class)
        fun compress(
            bitmap: android.graphics.Bitmap,
            format: android.graphics.Bitmap.CompressFormat,
            quality: Int,
            output: java.io.OutputStream,
        ): Boolean
    }

    class AgentObservation(
        @JvmField val originalWidth: Int,
        @JvmField val originalHeight: Int,
        @JvmField val scaledWidth: Int,
        @JvmField val scaledHeight: Int,
        @JvmField val rotation: Int,
        private val jpegBytes: ByteArray,
        visualSignature: ByteArray?,
    ) {
        private val visualSignature = visualSignature?.clone() ?: ByteArray(0)
        private val fingerprint = sha256(jpegBytes)

        fun jpegDataUrl(): String =
            "data:image/jpeg;base64," +
                android.util.Base64.encodeToString(jpegBytes, android.util.Base64.NO_WRAP)

        fun fingerprint(): String = fingerprint

        fun canCompareVisual(other: AgentObservation?): Boolean =
            other != null &&
                visualSignature.isNotEmpty() &&
                visualSignature.size == other.visualSignature.size

        fun visualDistance(other: AgentObservation?): Double {
            if (!canCompareVisual(other)) {
                return -1.0
            }
            var total = 0
            for (index in visualSignature.indices) {
                total += kotlin.math.abs(
                    (visualSignature[index].toInt() and 0xff) -
                        (other!!.visualSignature[index].toInt() and 0xff),
                )
            }
            return total / visualSignature.size.toDouble()
        }

        fun visualChangedCells(other: AgentObservation?): Int {
            if (!canCompareVisual(other)) {
                return 0
            }
            var changed = 0
            for (index in visualSignature.indices) {
                val delta = kotlin.math.abs(
                    (visualSignature[index].toInt() and 0xff) -
                        (other!!.visualSignature[index].toInt() and 0xff),
                )
                if (delta >= MATERIAL_VISUAL_CELL_DELTA) {
                    changed++
                }
            }
            return changed
        }

        fun visualCellCount(): Int = visualSignature.size

        fun materiallyDifferent(other: AgentObservation?): Boolean =
            canCompareVisual(other) &&
                (
                    visualDistance(other) >= MATERIAL_VISUAL_DISTANCE ||
                        visualChangedCells(other) >= MATERIAL_VISUAL_CHANGED_CELLS
                )

        @Throws(JSONException::class)
        fun summaryJson(): JSONObject {
            val json = JSONObject()
            json.put("originalWidth", originalWidth)
            json.put("originalHeight", originalHeight)
            json.put("scaledWidth", scaledWidth)
            json.put("scaledHeight", scaledHeight)
            json.put("rotation", rotation)
            json.put("mime", "image/jpeg")
            json.put("jpegBytes", jpegBytes.size)
            json.put(
                "visualSignature",
                "$VISUAL_SIGNATURE_COLUMNS" + "x" + VISUAL_SIGNATURE_ROWS,
            )
            if (fingerprint.isNotEmpty()) {
                json.put("fingerprint", shortFingerprint(fingerprint))
            }
            json.put("stored", false)
            return json
        }

        companion object {
            private val HEX = "0123456789abcdef".toCharArray()
            private const val MATERIAL_VISUAL_DISTANCE = 14.0
            private const val MATERIAL_VISUAL_CELL_DELTA = 28
            private const val MATERIAL_VISUAL_CHANGED_CELLS = 18

            private fun sha256(bytes: ByteArray): String {
                return try {
                    val digest =
                        java.security.MessageDigest.getInstance("SHA-256")
                            .digest(bytes)
                    val builder = StringBuilder(digest.size * 2)
                    for (value in digest) {
                        builder.append(HEX[(value.toInt() shr 4) and 0x0f])
                        builder.append(HEX[value.toInt() and 0x0f])
                    }
                    builder.toString()
                } catch (_: java.security.NoSuchAlgorithmException) {
                    ""
                }
            }

            private fun shortFingerprint(value: String): String =
                if (value.length <= 16) value else value.substring(0, 16)
        }
    }

    companion object {
        const val AGENT_MAX_IMAGE_WIDTH = 720
        const val AGENT_JPEG_QUALITY = 72
        private const val VISUAL_SIGNATURE_COLUMNS = 12
        private const val VISUAL_SIGNATURE_ROWS = 12

        @JvmStatic
        @Throws(IOException::class)
        fun captureForAgent(context: Context?): AgentObservation =
            captureForAgent(context, null)

        @Throws(IOException::class)
        @android.annotation.SuppressLint("UseKtx") private fun captureForAgent(
            context: Context?,
            surfaceControlClass: Class<*>?,
        ): AgentObservation {
            val raw = captureBitmap(context, surfaceControlClass)
                ?: throw IOException("surfacecontrol_screenshot_returned_null")
            val readable = readableBitmap(raw)
            val originalWidth = Math.max(1, readable!!.width)
            val originalHeight = Math.max(1, readable.height)
            var scaledWidth = originalWidth
            var scaledHeight = originalHeight
            var scaled = readable
            if (originalWidth > AGENT_MAX_IMAGE_WIDTH) {
                scaledWidth = AGENT_MAX_IMAGE_WIDTH
                scaledHeight = Math.max(
                    1,
                    Math.round(
                        originalHeight * (AGENT_MAX_IMAGE_WIDTH / originalWidth.toFloat()),
                    ),
                )
                scaled = android.graphics.Bitmap.createScaledBitmap(
                    readable,
                    scaledWidth,
                    scaledHeight,
                    true,
                )
            }
            val visualSignature = visualSignature(scaled)
            val bytes = encodeJpeg(scaled)
            return AgentObservation(
                originalWidth,
                originalHeight,
                scaledWidth,
                scaledHeight,
                displayRotation(context),
                bytes,
                visualSignature,
            )
        }

        @JvmStatic
        @Throws(IOException::class)
        fun capturePng(context: Context?): ByteArray = capturePng(context, null)

        @Throws(IOException::class)
        private fun capturePng(
            context: Context?,
            surfaceControlClass: Class<*>?,
        ): ByteArray {
            val bitmap = captureBitmap(context, surfaceControlClass)
                ?: throw IOException("surfacecontrol_screenshot_returned_null")
            val pngBitmap = readableBitmap(bitmap)
            return encodePng(pngBitmap!!)
        }

        @JvmStatic
        @Throws(IOException::class)
        fun captureBitmap(context: Context?): android.graphics.Bitmap? =
            captureBitmap(context, null)

        @Throws(IOException::class)
        private fun captureBitmap(
            context: Context?,
            surfaceControlClass: Class<*>?,
        ): android.graphics.Bitmap? {
            try {
                val size = realDisplaySize(context)
                val rotation = displayRotation(context)
                val surfaceControl =
                    surfaceControlClass ?: Class.forName("android.view.SurfaceControl")
                return try {
                    val screenshot = surfaceControl.getDeclaredMethod(
                        "screenshot",
                        android.graphics.Rect::class.java,
                        Int::class.javaPrimitiveType,
                        Int::class.javaPrimitiveType,
                        Boolean::class.javaPrimitiveType,
                        Int::class.javaPrimitiveType,
                    )
                    bitmapFromSurfaceResult(
                        screenshot.invoke(
                            null,
                            android.graphics.Rect(),
                            size.x,
                            size.y,
                            false,
                            rotation,
                        ),
                    )
                } catch (_: NoSuchMethodException) {
                    val screenshot = surfaceControl.getDeclaredMethod(
                        "screenshot",
                        android.graphics.Rect::class.java,
                        Int::class.javaPrimitiveType,
                        Int::class.javaPrimitiveType,
                        Int::class.javaPrimitiveType,
                    )
                    bitmapFromSurfaceResult(
                        screenshot.invoke(
                            null,
                            android.graphics.Rect(),
                            size.x,
                            size.y,
                            rotation,
                        ),
                    )
                }
            } catch (error: ReflectiveOperationException) {
                throw IOException("surfacecontrol_screenshot_reflection_failed", error)
            } catch (error: RuntimeException) {
                throw IOException("surfacecontrol_screenshot_runtime_failed", error)
            }
        }

        @JvmStatic
        @Throws(JSONException::class)
        fun displayJson(context: Context?): JSONObject {
            val size = realDisplaySize(context)
            val json = JSONObject()
            json.put("width", size.x)
            json.put("height", size.y)
            json.put("rotation", displayRotation(context))
            return json
        }

        @JvmStatic
        @Suppress("DEPRECATION")
        fun realDisplaySize(context: Context?): android.graphics.Point {
            val size = android.graphics.Point()
            try {
                val windowManager =
                    context?.getSystemService(Context.WINDOW_SERVICE) as android.view.WindowManager?
                val display = windowManager?.defaultDisplay
                display?.getRealSize(size)
            } catch (_: RuntimeException) {
            }
            if (size.x <= 0 || size.y <= 0) {
                size.x = 1080
                size.y = 2340
            }
            return size
        }

        @JvmStatic
        @Suppress("DEPRECATION")
        fun displayRotation(context: Context?): Int {
            return try {
                val windowManager =
                    context?.getSystemService(Context.WINDOW_SERVICE) as android.view.WindowManager?
                windowManager?.defaultDisplay?.rotation ?: 0
            } catch (_: RuntimeException) {
                0
            }
        }

        private fun readableBitmap(
            bitmap: android.graphics.Bitmap,
        ): android.graphics.Bitmap? {
            return if (bitmap.config == android.graphics.Bitmap.Config.HARDWARE) {
                bitmap.copy(android.graphics.Bitmap.Config.ARGB_8888, false)
            } else {
                bitmap
            }
        }

        @Throws(IOException::class)
        private fun bitmapFromSurfaceResult(result: Any?): android.graphics.Bitmap? =
            bitmapFromSurfaceResult(
                result,
                android.graphics.Bitmap::class.java,
                ClassResolver { className ->
                    when (className) {
                        "android.graphics.GraphicBuffer" ->
                            Class.forName("android.graphics.GraphicBuffer")
                        "android.graphics.ColorSpace" ->
                            Class.forName("android.graphics.ColorSpace")
                        "android.hardware.HardwareBuffer" ->
                            Class.forName("android.hardware.HardwareBuffer")
                        else -> Class.forName(className)
                    }
                },
                MethodInvoker { method, receiver, arguments ->
                    method.invoke(receiver, *arguments)
                },
            )

        @Throws(IOException::class)
        private fun bitmapFromSurfaceResult(
            result: Any?,
            bitmapOwner: Class<*>,
            resolver: ClassResolver,
            invoker: MethodInvoker,
        ): android.graphics.Bitmap? {
            if (result == null) {
                return null
            }
            if (result is android.graphics.Bitmap) {
                return result
            }
            try {
                val resultClass = result.javaClass
                val getGraphicBuffer = resultClass.getDeclaredMethod("getGraphicBuffer")
                val getColorSpace = resultClass.getDeclaredMethod("getColorSpace")
                val graphicBuffer =
                    invoker.invoke(getGraphicBuffer, result, emptyArray<Any?>())
                val colorSpace =
                    invoker.invoke(getColorSpace, result, emptyArray<Any?>())
                if (graphicBuffer == null) {
                    return null
                }
                val graphicBufferClass = resolver.resolve("android.graphics.GraphicBuffer")
                val colorSpaceClass = resolver.resolve("android.graphics.ColorSpace")
                try {
                    val wrap = bitmapOwner.getDeclaredMethod(
                        "wrapHardwareBuffer",
                        graphicBufferClass,
                        colorSpaceClass,
                    )
                    val bitmap = invoker.invoke(
                        wrap,
                        null,
                        arrayOf(graphicBuffer, colorSpace),
                    )
                    if (bitmap is android.graphics.Bitmap) {
                        return bitmap
                    }
                } catch (_: NoSuchMethodException) {
                    val hardwareBufferClass =
                        resolver.resolve("android.hardware.HardwareBuffer")
                    val create = hardwareBufferClass.getDeclaredMethod(
                        "createFromGraphicBuffer",
                        graphicBufferClass,
                    )
                    val hardwareBuffer = invoker.invoke(
                        create,
                        null,
                        arrayOf(graphicBuffer),
                    )
                    val wrap = bitmapOwner.getDeclaredMethod(
                        "wrapHardwareBuffer",
                        hardwareBufferClass,
                        colorSpaceClass,
                    )
                    val bitmap = invoker.invoke(
                        wrap,
                        null,
                        arrayOf(hardwareBuffer, colorSpace),
                    )
                    if (bitmap is android.graphics.Bitmap) {
                        return bitmap
                    }
                }
                throw IOException("surfacecontrol_screenshot_unsupported_bitmap_result")
            } catch (error: ReflectiveOperationException) {
                throw IOException(
                    "surfacecontrol_screenshot_buffer_convert_failed class=" +
                        result.javaClass.name,
                    error,
                )
            }
        }

        @Throws(IOException::class)
        private fun encodePng(bitmap: android.graphics.Bitmap): ByteArray =
            encodePng(
                bitmap,
                BitmapEncoder { value, format, quality, output ->
                    value.compress(format, quality, output)
                },
            )

        @Throws(IOException::class)
        private fun encodePng(
            bitmap: android.graphics.Bitmap,
            encoder: BitmapEncoder,
        ): ByteArray {
            val output = java.io.ByteArrayOutputStream(1024 * 1024)
            if (!encoder.compress(
                    bitmap,
                    android.graphics.Bitmap.CompressFormat.PNG,
                    100,
                    output,
                )
            ) {
                throw IOException("bitmap_png_compress_failed")
            }
            val bytes = output.toByteArray()
            if (!isPng(bytes)) {
                throw IOException("surfacecontrol_screenshot_not_png size=${bytes.size}")
            }
            return bytes
        }

        @Throws(IOException::class)
        private fun encodeJpeg(bitmap: android.graphics.Bitmap): ByteArray =
            encodeJpeg(
                bitmap,
                BitmapEncoder { value, format, quality, output ->
                    value.compress(format, quality, output)
                },
            )

        @Throws(IOException::class)
        private fun encodeJpeg(
            bitmap: android.graphics.Bitmap,
            encoder: BitmapEncoder,
        ): ByteArray {
            val output = java.io.ByteArrayOutputStream(256 * 1024)
            if (!encoder.compress(
                    bitmap,
                    android.graphics.Bitmap.CompressFormat.JPEG,
                    AGENT_JPEG_QUALITY,
                    output,
                )
            ) {
                throw IOException("bitmap_jpeg_compress_failed")
            }
            val bytes = output.toByteArray()
            if (
                bytes.size < 4 ||
                bytes[0] != 0xff.toByte() ||
                bytes[1] != 0xd8.toByte()
            ) {
                throw IOException("agent_screenshot_not_jpeg size=${bytes.size}")
            }
            return bytes
        }

        private fun isPng(bytes: ByteArray): Boolean =
            bytes.size >= 8 &&
                bytes[0] == 0x89.toByte() &&
                bytes[1] == 0x50.toByte() &&
                bytes[2] == 0x4e.toByte() &&
                bytes[3] == 0x47.toByte() &&
                bytes[4] == 0x0d.toByte() &&
                bytes[5] == 0x0a.toByte() &&
                bytes[6] == 0x1a.toByte() &&
                bytes[7] == 0x0a.toByte()

        @android.annotation.SuppressLint("UseKtx") private fun visualSignature(bitmap: android.graphics.Bitmap): ByteArray {
            val signature = ByteArray(VISUAL_SIGNATURE_COLUMNS * VISUAL_SIGNATURE_ROWS)
            val width = Math.max(1, bitmap.width)
            val height = Math.max(1, bitmap.height)
            var index = 0
            for (row in 0 until VISUAL_SIGNATURE_ROWS) {
                val y = Math.min(
                    height - 1,
                    Math.max(
                        0,
                        Math.round(
                            ((row + 0.5f) / VISUAL_SIGNATURE_ROWS) * (height - 1),
                        ),
                    ),
                )
                for (column in 0 until VISUAL_SIGNATURE_COLUMNS) {
                    val x = Math.min(
                        width - 1,
                        Math.max(
                            0,
                            Math.round(
                                ((column + 0.5f) / VISUAL_SIGNATURE_COLUMNS) *
                                    (width - 1),
                            ),
                        ),
                    )
                    val pixel = bitmap.getPixel(x, y)
                    val red = (pixel shr 16) and 0xff
                    val green = (pixel shr 8) and 0xff
                    val blue = pixel and 0xff
                    signature[index++] =
                        ((red * 30 + green * 59 + blue * 11) / 100).toByte()
                }
            }
            return signature
        }
    }
}

internal class SmartisaxAgentRuntime private constructor(
    context: Context,
    private val runtime: Runtime,
) {
    private interface Worker {
        fun start()
        fun isAlive(): Boolean
        fun interrupt()
    }

    private interface Runtime {
        fun applicationContext(context: Context): Context
        fun currentTimeMillis(): Long
        fun elapsedRealtime(): Long
        fun sleep(ms: Long)
        fun newWorker(block: () -> Unit, name: String): Worker
        fun loadConfig(context: Context): SmartisaxAgentConfig
        @Throws(IOException::class)
        fun createProvider(id: String?): SmartisaxAgentProvider
        @Throws(IOException::class)
        fun capture(context: Context): SmartisaxScreenCapture.AgentObservation
        @Throws(JSONException::class)
        fun display(context: Context): JSONObject
        @Throws(JSONException::class)
        fun oneStepState(context: Context): JSONObject
        @Throws(JSONException::class)
        fun accessibilityTree(context: Context): JSONObject
        @Throws(IOException::class, JSONException::class)
        fun input(body: JSONObject): JSONObject
        @Throws(IOException::class, JSONException::class)
        fun oneStep(context: Context, operation: String, display: JSONObject): JSONObject
        fun clickNode(context: Context, nodeId: String): JSONObject
        fun displaySize(context: Context): Point
        fun accessibilitySummary(context: Context): JSONObject
        fun accessibilityTargetSummary(context: Context): JSONObject
    }

    private class ThreadWorker(
        private val thread: Thread,
    ) : Worker {
        override fun start() = thread.start()
        override fun isAlive(): Boolean = thread.isAlive
        override fun interrupt() = thread.interrupt()
    }

    private object AndroidRuntime : Runtime {
        override fun applicationContext(context: Context): Context =
            context.applicationContext

        override fun currentTimeMillis(): Long = System.currentTimeMillis()
        override fun elapsedRealtime(): Long = SystemClock.elapsedRealtime()
        override fun sleep(ms: Long) = Thread.sleep(ms)
        override fun newWorker(block: () -> Unit, name: String): Worker =
            ThreadWorker(Thread(block, name))

        override fun loadConfig(context: Context): SmartisaxAgentConfig =
            SmartisaxAgentConfig.load(context)

        override fun createProvider(id: String?): SmartisaxAgentProvider =
            SmartisaxAgentProviders.create(id)

        override fun capture(context: Context): SmartisaxScreenCapture.AgentObservation =
            SmartisaxScreenCapture.captureForAgent(context)

        override fun display(context: Context): JSONObject =
            SmartisaxScreenCapture.displayJson(context)

        override fun oneStepState(context: Context): JSONObject =
            invokePrivateStatic(
                "com.smartisax.browser.SmartisaxOneStepController",
                "systemStateJson",
                arrayOf(Context::class.java),
                arrayOf(context),
            )

        override fun accessibilityTree(context: Context): JSONObject =
            SmartisaxAccessibilityService.treeJson(context)

        override fun input(body: JSONObject): JSONObject =
            invokePrivateStatic(
                "com.smartisax.browser.SmartisaxInputController",
                "handle",
                arrayOf(JSONObject::class.java),
                arrayOf(body),
            )

        override fun oneStep(
            context: Context,
            operation: String,
            display: JSONObject,
        ): JSONObject =
            invokePrivateStatic(
                "com.smartisax.browser.SmartisaxOneStepController",
                "handle",
                arrayOf(
                    Context::class.java,
                    String::class.java,
                    JSONObject::class.java,
                ),
                arrayOf(context, operation, display),
            )

        override fun clickNode(context: Context, nodeId: String): JSONObject =
            SmartisaxAccessibilityService.clickNode(context, nodeId)

        override fun displaySize(context: Context): Point =
            SmartisaxScreenCapture.realDisplaySize(context)

        override fun accessibilitySummary(context: Context): JSONObject =
            SmartisaxAccessibilityService.summaryJson(context)

        override fun accessibilityTargetSummary(context: Context): JSONObject =
            SmartisaxAccessibilityService.targetSummaryJson(context)

        private fun invokePrivateStatic(
            owner: String,
            name: String,
            parameterTypes: Array<Class<*>>,
            arguments: Array<Any?>,
        ): JSONObject {
            try {
                val type = Class.forName(owner)
                val method = type.getDeclaredMethod(name, *parameterTypes)
                method.isAccessible = true
                return method.invoke(null, *arguments) as JSONObject
            } catch (error: java.lang.reflect.InvocationTargetException) {
                when (val cause = error.cause) {
                    is IOException -> throw cause
                    is JSONException -> throw cause
                    is RuntimeException -> throw cause
                    is Error -> throw cause
                    else -> throw IOException("agent_runtime_reflection_invoke_failed", cause)
                }
            } catch (error: ReflectiveOperationException) {
                throw IOException("agent_runtime_reflection_failed", error)
            }
        }
    }

    private val context = runtime.applicationContext(context)
    private val lock = Any()
    private var worker: Worker? = null
    private var stopRequested = false
    private var state = "idle"
    private var goal = ""
    private var providerId = ""
    private var lastError = ""
    private var step = 0
    private var startedAtMs = 0L
    private var updatedAtMs = 0L
    private val transcript = JSONArray()

    fun start(requestedGoal: String?): JSONObject {
        var cleanGoal = trimLegacy(requestedGoal.orEmpty())
        synchronized(lock) {
            if (worker?.isAlive() == true) {
                return statusWithErrorLocked("agent_already_running")
            }
            if (cleanGoal.isEmpty()) {
                return statusWithErrorLocked("missing_goal")
            }
            if (cleanGoal.length > 600) {
                cleanGoal = cleanGoal.substring(0, 600)
            }
            val config = runtime.loadConfig(context)
            val selected = config.selectedProviderId()
            if (selected.isEmpty()) {
                return statusWithErrorLocked("missing_model_api_key")
            }
            if (selected == SmartisaxAgentConfig.PROVIDER_MIMO && !config.hasMimoKey()) {
                return statusWithErrorLocked("missing_mimo_api_key")
            }
            if (selected == SmartisaxAgentConfig.PROVIDER_DEEPSEEK && !config.hasDeepSeekKey()) {
                return statusWithErrorLocked("missing_deepseek_api_key")
            }
            stopRequested = false
            state = "running"
            goal = cleanGoal
            providerId = selected
            lastError = ""
            step = 0
            startedAtMs = runtime.currentTimeMillis()
            updatedAtMs = startedAtMs
            clearTranscriptLocked()
            val runGoal = cleanGoal
            worker = runtime.newWorker(
                { runLoop(runGoal, config) },
                "SmartisaxAgentRuntime",
            )
            worker!!.start()
            return statusJsonLocked()
        }
    }

    fun stop(): JSONObject {
        synchronized(lock) {
            stopRequested = true
            if (state == "running") {
                state = "stopping"
            }
            worker?.interrupt()
            updatedAtMs = runtime.currentTimeMillis()
            return statusJsonLocked()
        }
    }

    fun statusJson(): JSONObject {
        synchronized(lock) {
            return statusJsonLocked()
        }
    }

    private fun runLoop(runGoal: String, config: SmartisaxAgentConfig) {
        var previousResult = ""
        var previousTap: SmartisaxAgentAction? = null
        var previousKey: SmartisaxAgentAction? = null
        var previousNode: SmartisaxAgentAction? = null
        var previousTapHadVisualCheck = false
        var previousTapChanged = true
        var previousKeyHadVisualCheck = false
        var previousKeyChanged = true
        var previousNodeHadVisualCheck = false
        var previousNodeChanged = true
        var uiActionAttempted = false
        var lastUiActionVerifiedChange = false
        var previousObservedScreenChanged = false
        var reobserveSkips = 0
        try {
            val provider = runtime.createProvider(config.selectedProviderId())
            for (index in 1..MAX_STEPS) {
                if (isStopRequested()) {
                    finishState("stopped", "stop_requested")
                    return
                }
                updateStep(index, provider.id())
                val observation =
                    if (provider.needsVision()) runtime.capture(context) else null
                val display = runtime.display(context)
                val systemState = runtime.oneStepState(context)
                val accessibilityTree = runtime.accessibilityTree(context)
                val request = StepRequest(
                    runGoal,
                    index,
                    provider.id(),
                    config,
                    observation,
                    display,
                    systemState,
                    accessibilityTree,
                    transcriptSnapshot(),
                    previousResult,
                )
                recordStep(
                    index,
                    provider.id(),
                    observation,
                    null,
                    0L,
                    "planning",
                    planningResult(display, systemState, accessibilityTree),
                )
                val planStart = runtime.elapsedRealtime()
                val action: SmartisaxAgentAction
                var planMs: Long
                try {
                    action = provider.plan(request)
                    planMs = maxOf(0L, runtime.elapsedRealtime() - planStart)
                } catch (error: Exception) {
                    planMs = maxOf(0L, runtime.elapsedRealtime() - planStart)
                    val failure = providerFailureResult(error, config, planMs)
                    previousResult = failure.toString()
                    recordStep(
                        index,
                        provider.id(),
                        observation,
                        null,
                        planMs,
                        "paused_provider_error",
                        failure,
                    )
                    finishState(
                        "paused",
                        failure.optString("reason", "provider_request_failed"),
                    )
                    return
                }
                if (action.isLowConfidence()) {
                    recordStep(
                        index,
                        provider.id(),
                        observation,
                        action,
                        planMs,
                        "paused_low_confidence",
                        null,
                    )
                    finishState("paused", "low_confidence")
                    return
                }
                val freshnessCheck = preActionFreshnessGuard(provider, observation, action)
                if (freshnessCheck.shouldReobserve) {
                    previousResult = freshnessCheck.result!!.toString()
                    reobserveSkips++
                    val status =
                        if (reobserveSkips > MAX_REOBSERVE_SKIPS) {
                            "paused_screen_changed_before_action"
                        } else {
                            "skipped_reobserve_screen_changed"
                        }
                    recordStep(
                        index,
                        provider.id(),
                        observation,
                        action,
                        planMs,
                        status,
                        freshnessCheck.result,
                    )
                    if (reobserveSkips > MAX_REOBSERVE_SKIPS) {
                        finishState(
                            "paused",
                            "screen_changed_before_action_reobserve_limit",
                        )
                        return
                    }
                    sleepInterruptibly(REOBSERVE_SETTLE_DELAY_MS)
                    continue
                }
                val guard = coordinateGuard(action, display)
                if (guard != null) {
                    if (
                        shouldReobserveCoordinateGuard(
                            provider,
                            previousObservedScreenChanged,
                            reobserveSkips,
                        )
                    ) {
                        val reobserveResult = coordinateReobserveResult(guard)
                        previousResult = reobserveResult.toString()
                        reobserveSkips++
                        recordStep(
                            index,
                            provider.id(),
                            observation,
                            action,
                            planMs,
                            "skipped_coordinate_guard_reobserve",
                            reobserveResult,
                        )
                        sleepInterruptibly(REOBSERVE_SETTLE_DELAY_MS)
                        continue
                    }
                    recordStep(
                        index,
                        provider.id(),
                        observation,
                        action,
                        planMs,
                        "paused_coordinate_guard",
                        guard,
                    )
                    finishState("paused", guard.optString("reason", "coordinate_guard"))
                    return
                }
                val result = executeAction(action, display)
                if (action.type == "finish") {
                    val finishGate = finishGate(
                        runGoal,
                        action,
                        uiActionAttempted,
                        lastUiActionVerifiedChange,
                        systemState,
                        accessibilityTree,
                    )
                    result.put("finishGate", finishGate)
                    if (!finishGate.optBoolean("accepted", false)) {
                        recordStep(
                            index,
                            provider.id(),
                            observation,
                            action,
                            planMs,
                            "paused_finish_unverified",
                            result,
                        )
                        finishState(
                            "paused",
                            finishGate.optString(
                                "reason",
                                "finish_requires_verified_screen_change",
                            ),
                        )
                        return
                    }
                    previousResult = result.toString()
                    recordStep(
                        index,
                        provider.id(),
                        observation,
                        action,
                        planMs,
                        "executed",
                        result,
                    )
                    finishState(
                        "complete",
                        if (action.message.isNotEmpty()) action.message else "finished",
                    )
                    return
                }
                if (action.type == "ask_user") {
                    previousResult = result.toString()
                    recordStep(
                        index,
                        provider.id(),
                        observation,
                        action,
                        planMs,
                        "executed",
                        result,
                    )
                    finishState("paused", action.message)
                    return
                }
                val actionFailure = actionFailure(action, result)
                if (actionFailure != null) {
                    previousResult = result.toString()
                    recordStep(
                        index,
                        provider.id(),
                        observation,
                        action,
                        planMs,
                        "paused_action_not_satisfied",
                        result,
                    )
                    finishState(
                        "paused",
                        actionFailure.optString("reason", "action_not_satisfied"),
                    )
                    return
                }
                val postActionCheck =
                    observeAfterAction(provider, observation, action, result)
                if (postActionCheck.uiAction) {
                    uiActionAttempted = true
                    lastUiActionVerifiedChange =
                        postActionCheck.comparable && postActionCheck.screenChanged
                }
                if (postActionCheck.comparable) {
                    previousObservedScreenChanged = postActionCheck.screenChanged
                }
                val repeatedTapNoChange =
                    action.type == "tap" &&
                        previousTap != null &&
                        sameTap(action, previousTap) &&
                        previousTapHadVisualCheck &&
                        !previousTapChanged &&
                        postActionCheck.comparable &&
                        !postActionCheck.screenChanged
                val repeatedKeyNoChange =
                    action.type == "key" &&
                        previousKey != null &&
                        sameKey(action, previousKey) &&
                        previousKeyHadVisualCheck &&
                        !previousKeyChanged &&
                        postActionCheck.comparable &&
                        !postActionCheck.screenChanged
                val repeatedNodeNoChange =
                    action.type == "click_node" &&
                        previousNode != null &&
                        sameNode(action, previousNode) &&
                        previousNodeHadVisualCheck &&
                        !previousNodeChanged &&
                        postActionCheck.comparable &&
                        !postActionCheck.screenChanged
                if (action.type == "tap") {
                    previousTap = action
                    previousTapHadVisualCheck = postActionCheck.comparable
                    previousTapChanged = postActionCheck.screenChanged
                }
                if (action.type == "key") {
                    previousKey = action
                    previousKeyHadVisualCheck = postActionCheck.comparable
                    previousKeyChanged = postActionCheck.screenChanged
                }
                if (action.type == "click_node") {
                    previousNode = action
                    previousNodeHadVisualCheck = postActionCheck.comparable
                    previousNodeChanged = postActionCheck.screenChanged
                }
                reobserveSkips = 0
                previousResult = result.toString()
                val status =
                    when {
                        repeatedTapNoChange -> "paused_repeated_tap_no_screen_change"
                        repeatedKeyNoChange -> "paused_repeated_key_no_screen_change"
                        repeatedNodeNoChange -> "paused_repeated_node_no_screen_change"
                        else -> "executed"
                    }
                recordStep(
                    index,
                    provider.id(),
                    observation,
                    action,
                    planMs,
                    status,
                    result,
                )
                if (repeatedTapNoChange) {
                    finishState("paused", "repeated_tap_no_screen_change")
                    return
                }
                if (repeatedKeyNoChange) {
                    finishState("paused", "repeated_key_no_screen_change")
                    return
                }
                if (repeatedNodeNoChange) {
                    finishState("paused", "repeated_node_no_screen_change")
                    return
                }
                sleepInterruptibly(250L)
            }
            finishState("paused", "max_steps_reached")
        } catch (_: InterruptedException) {
            finishState("stopped", "interrupted")
        } catch (error: Exception) {
            finishState("error", config.redact(error.toString()))
        } catch (error: Throwable) {
            finishState("error", config.redact(error.toString()))
        }
    }

    @Throws(JSONException::class)
    private fun planningResult(
        display: JSONObject,
        systemState: JSONObject,
        accessibilityTree: JSONObject,
    ): JSONObject {
        val result = JSONObject()
        result.put("type", "provider_planning")
        result.put("message", "Provider request started.")
        result.put("display", display)
        result.put("oneStep", systemState.optJSONObject("oneStep"))
        val accessibility = JSONObject()
        accessibility.put("hasRoot", accessibilityTree.optBoolean("hasRoot", false))
        accessibility.put("rootCount", accessibilityTree.optInt("rootCount", 0))
        accessibility.put("windowCount", accessibilityTree.optInt("windowCount", 0))
        accessibility.put("nodeCount", accessibilityTree.optInt("nodeCount", 0))
        accessibility.put("truncated", accessibilityTree.optBoolean("truncated", false))
        result.put("accessibility", accessibility)
        return result
    }

    @Throws(JSONException::class)
    private fun providerFailureResult(
        error: Exception?,
        config: SmartisaxAgentConfig,
        planMs: Long,
    ): JSONObject {
        val redacted = config.redact(error?.toString().orEmpty())
        val reason = providerFailureReason(redacted)
        val result = JSONObject()
        result.put("type", "provider_error")
        result.put(
            "guard",
            if (reason.startsWith("provider_network") || reason.endsWith("_timeout")) {
                "provider_network_guard"
            } else {
                "provider_error_guard"
            },
        )
        result.put("reason", reason)
        result.put("planMs", planMs)
        result.put("message", "Provider did not return a safe action; paused.")
        result.put("error", redacted)
        return result
    }

    @Suppress("DEPRECATION", "DEPRECATION_ERROR")
    private fun providerFailureReason(error: String?): String {
        val value = error.orEmpty().toLowerCase()
        if (
            value.contains("provider_network_dns_unavailable") ||
            value.contains("unknownhost") ||
            value.contains("unknown host") ||
            value.contains("no address associated")
        ) {
            return "provider_network_dns_unavailable"
        }
        if (
            value.contains("provider_network_unavailable") ||
            value.contains("network is unreachable") ||
            value.contains("failed to connect") ||
            value.contains("connectexception")
        ) {
            return "provider_network_unavailable"
        }
        if (
            value.contains("provider_request_timeout") ||
            value.contains("sockettimeoutexception") ||
            value.contains("timed out") ||
            value.contains("timeout")
        ) {
            return "provider_request_timeout"
        }
        if (
            value.contains("missing_mimo_api_key") ||
            value.contains("missing_deepseek_api_key")
        ) {
            return "provider_missing_api_key"
        }
        return "provider_request_failed"
    }

    @Throws(IOException::class, JSONException::class, InterruptedException::class)
    private fun preActionFreshnessGuard(
        provider: SmartisaxAgentProvider,
        plannedObservation: SmartisaxScreenCapture.AgentObservation?,
        action: SmartisaxAgentAction,
    ): PreActionCheck {
        if (
            !provider.needsVision() ||
            plannedObservation == null ||
            !requiresFreshVision(action.type)
        ) {
            return PreActionCheck.none()
        }
        sleepInterruptibly(PRE_ACTION_OBSERVE_DELAY_MS)
        val freshObservation = runtime.capture(context)
        val check = screenDiffJson(plannedObservation, freshObservation)
        if (!check.optBoolean("screenChanged", false)) {
            return PreActionCheck.none()
        }
        val result = JSONObject()
        result.put("type", "runtime_guard")
        result.put("guard", "screen_freshness_guard")
        result.put("reason", "screen_changed_before_action")
        result.put("actionSkipped", true)
        result.put(
            "message",
            "Screen changed materially after planning; skipped stale action and will reobserve.",
        )
        result.put("preActionCheck", check)
        result.put("freshObservation", freshObservation.summaryJson())
        return PreActionCheck(true, result)
    }

    private fun requiresFreshVision(actionType: String): Boolean =
        isUiAction(actionType) || actionType == "finish"

    private fun shouldReobserveCoordinateGuard(
        provider: SmartisaxAgentProvider,
        previousObservedScreenChanged: Boolean,
        reobserveSkips: Int,
    ): Boolean =
        provider.needsVision() &&
            previousObservedScreenChanged &&
            reobserveSkips < MAX_REOBSERVE_SKIPS

    @Throws(JSONException::class)
    private fun coordinateReobserveResult(guard: JSONObject): JSONObject {
        val result = JSONObject()
        result.put("type", "runtime_guard")
        result.put("guard", "coordinate_edge_guard")
        result.put("reason", "coordinate_guard_after_screen_change_reobserve")
        result.put("actionSkipped", true)
        result.put("screenChangedAfterPreviousAction", true)
        result.put("coordinateGuard", guard)
        result.put(
            "message",
            "Previous action materially changed the screen; reobserve before trusting this edge coordinate.",
        )
        return result
    }

    @Throws(JSONException::class)
    private fun coordinateGuard(
        action: SmartisaxAgentAction,
        display: JSONObject,
    ): JSONObject? {
        if (action.type != "tap") {
            return null
        }
        if (action.y in MIN_SAFE_TAP_Y..MAX_SAFE_TAP_Y) {
            return null
        }
        val guard = JSONObject()
        guard.put("type", "runtime_guard")
        guard.put("guard", "coordinate_edge_guard")
        guard.put("reason", "tap_coordinate_in_screen_edge_band")
        guard.put("minSafeY", MIN_SAFE_TAP_Y)
        guard.put("maxSafeY", MAX_SAFE_TAP_Y)
        guard.put("normalizedX", action.x)
        guard.put("normalizedY", action.y)
        guard.put("mappedX", mapX(action.x, display))
        guard.put("mappedY", mapY(action.y, display))
        guard.put(
            "message",
            "Tap coordinate is too close to the top or bottom edge; paused for a new plan.",
        )
        return guard
    }

    @Throws(JSONException::class)
    private fun finishGate(
        runGoal: String,
        action: SmartisaxAgentAction,
        uiActionAttempted: Boolean,
        lastUiActionVerifiedChange: Boolean,
        systemState: JSONObject,
        accessibilityTree: JSONObject,
    ): JSONObject {
        val gate = JSONObject()
        gate.put("requiresPostActionObservation", uiActionAttempted)
        gate.put("lastUiActionVerifiedScreenChange", lastUiActionVerifiedChange)
        val target =
            finishTargetVerification(runGoal, action, systemState, accessibilityTree)
        gate.put("targetVerification", target)
        val targetVerified = target.optBoolean("accepted", false)
        val accepted =
            !uiActionAttempted || lastUiActionVerifiedChange || targetVerified
        gate.put("accepted", accepted)
        if (!accepted) {
            gate.put("reason", "finish_requires_verified_screen_change")
        } else if (targetVerified) {
            gate.put("reason", "finish_target_verified")
        }
        return gate
    }

    @Throws(JSONException::class)
    private fun finishTargetVerification(
        runGoal: String?,
        action: SmartisaxAgentAction?,
        systemState: JSONObject?,
        accessibilityTree: JSONObject?,
    ): JSONObject {
        val target = JSONObject()
        val intentText =
            (runGoal.orEmpty() + " " + (action?.message ?: "")).lowercase(Locale.US)
        if (!mentionsSettings(intentText)) {
            target.put("enabled", false)
            target.put("accepted", false)
            target.put("reason", "no_known_finish_target")
            return target
        }
        target.put("enabled", true)
        target.put("target", "settings_app")
        val foreground = systemState?.optJSONObject("foreground")
        val foregroundPackage = foreground?.optString("package", "").orEmpty()
        val foregroundClass = foreground?.optString("class", "").orEmpty()
        val foregroundSettings = foregroundPackage == "com.android.settings"
        val windowSettings = accessibilityHasSettingsWindow(accessibilityTree)
        val packageNodeSettings =
            accessibilityHasSettingsPackageNode(accessibilityTree)
        target.put("foregroundPackage", foregroundPackage)
        target.put("foregroundClass", foregroundClass)
        target.put("foregroundPackageMatched", foregroundSettings)
        target.put("accessibilityWindowMatched", windowSettings)
        target.put("accessibilityPackageNodeMatched", packageNodeSettings)
        val accepted =
            foregroundSettings || windowSettings || packageNodeSettings
        target.put("accepted", accepted)
        target.put(
            "reason",
            if (accepted) "settings_target_visible" else "settings_target_not_visible",
        )
        return target
    }

    private fun mentionsSettings(value: String?): Boolean =
        value != null &&
            (
                value.contains("settings") ||
                    value.contains("com.android.settings") ||
                    value.contains("设置")
            )

    private fun accessibilityHasSettingsWindow(
        accessibilityTree: JSONObject?,
    ): Boolean {
        val windows = accessibilityTree?.optJSONArray("windows") ?: return false
        for (index in 0 until windows.length()) {
            val window = windows.optJSONObject(index) ?: continue
            val title = window.optString("title", "").lowercase(Locale.US)
            val type = window.optString("type", "")
            if (type == "APPLICATION" && mentionsSettings(title)) {
                return true
            }
        }
        return false
    }

    private fun accessibilityHasSettingsPackageNode(
        accessibilityTree: JSONObject?,
    ): Boolean {
        val nodes = accessibilityTree?.optJSONArray("nodes") ?: return false
        for (index in 0 until nodes.length()) {
            val node = nodes.optJSONObject(index) ?: continue
            if (node.optString("package", "") == "com.android.settings") {
                return true
            }
        }
        return false
    }

    @Throws(JSONException::class)
    private fun actionFailure(
        action: SmartisaxAgentAction,
        result: JSONObject,
    ): JSONObject? {
        if (action.type != "one_step") {
            if (action.type != "click_node") {
                return null
            }
            val accessibility = result.optJSONObject("accessibility")
            if (accessibility?.optBoolean("ok", false) == true) {
                return null
            }
            val guard = JSONObject()
            guard.put("type", "runtime_guard")
            guard.put("guard", "accessibility_action_guard")
            guard.put(
                "reason",
                accessibility?.optString("reason", "accessibility_click_failed")
                    ?: "accessibility_missing_result",
            )
            guard.put("message", "Accessibility click did not complete; paused.")
            result.put("actionFailure", guard)
            return guard
        }
        val oneStep = result.optJSONObject("oneStep")
        if (oneStep?.optBoolean("satisfied", false) == true) {
            return null
        }
        val guard = JSONObject()
        guard.put("type", "runtime_guard")
        guard.put("guard", "one_step_state_guard")
        guard.put(
            "reason",
            oneStep?.optString("failureReason", "one_step_not_satisfied")
                ?: "one_step_missing_result",
        )
        guard.put("message", "One Step action did not reach the requested visible state; paused.")
        result.put("actionFailure", guard)
        return guard
    }

    @Throws(IOException::class, JSONException::class, InterruptedException::class)
    private fun observeAfterAction(
        provider: SmartisaxAgentProvider,
        before: SmartisaxScreenCapture.AgentObservation?,
        action: SmartisaxAgentAction,
        result: JSONObject,
    ): PostActionCheck {
        if (!isObservedAction(action.type)) {
            return PostActionCheck.none()
        }
        val uiAction = isUiAction(action.type)
        sleepInterruptibly(POST_ACTION_OBSERVE_DELAY_MS)
        val check = JSONObject()
        check.put("delayMs", POST_ACTION_OBSERVE_DELAY_MS)
        check.put("visionProvider", provider.needsVision())
        if (!provider.needsVision()) {
            check.put("comparable", false)
            check.put("screenChanged", JSONObject.NULL)
            check.put("reason", "post_action_vision_not_available")
            result.put("postActionCheck", check)
            return PostActionCheck(uiAction, false, false)
        }
        val after = runtime.capture(context)
        val diff = screenDiffJson(before, after)
        check.put("comparable", diff.optBoolean("comparable", false))
        for (
            key in listOf(
                "screenChanged",
                "visualDistance",
                "changedCells",
                "cellCount",
                "exactFingerprintChanged",
                "beforeFingerprint",
                "afterFingerprint",
            )
        ) {
            if (diff.has(key)) {
                check.put(key, diff.opt(key))
            }
        }
        val comparable = check.optBoolean("comparable", false)
        val changed = check.optBoolean("screenChanged", false)
        result.put("postObservation", after.summaryJson())
        result.put("postActionCheck", check)
        return PostActionCheck(uiAction, comparable, changed)
    }

    @Throws(JSONException::class)
    private fun screenDiffJson(
        before: SmartisaxScreenCapture.AgentObservation?,
        after: SmartisaxScreenCapture.AgentObservation?,
    ): JSONObject {
        val diff = JSONObject()
        val comparable = before != null && after != null && before.canCompareVisual(after)
        diff.put("comparable", comparable)
        if (!comparable) {
            diff.put("screenChanged", JSONObject.NULL)
            diff.put("reason", "visual_signature_not_comparable")
            return diff
        }
        val visualDistance = before.visualDistance(after)
        val changedCells = before.visualChangedCells(after)
        val screenChanged = before.materiallyDifferent(after)
        val beforeFingerprint = before.fingerprint()
        val afterFingerprint = after.fingerprint()
        diff.put("screenChanged", screenChanged)
        diff.put("visualDistance", roundToTenth(visualDistance))
        diff.put("changedCells", changedCells)
        diff.put("cellCount", before.visualCellCount())
        diff.put(
            "exactFingerprintChanged",
            beforeFingerprint.isNotEmpty() &&
                afterFingerprint.isNotEmpty() &&
                beforeFingerprint != afterFingerprint,
        )
        if (beforeFingerprint.isNotEmpty()) {
            diff.put("beforeFingerprint", shortFingerprint(beforeFingerprint))
        }
        if (afterFingerprint.isNotEmpty()) {
            diff.put("afterFingerprint", shortFingerprint(afterFingerprint))
        }
        return diff
    }

    private fun roundToTenth(value: Double): Double =
        Math.round(value * 10.0) / 10.0

    private fun sameTap(
        current: SmartisaxAgentAction,
        previous: SmartisaxAgentAction,
    ): Boolean =
        kotlin.math.abs(current.x - previous.x) <= SAME_TAP_TOLERANCE &&
            kotlin.math.abs(current.y - previous.y) <= SAME_TAP_TOLERANCE

    private fun sameKey(
        current: SmartisaxAgentAction,
        previous: SmartisaxAgentAction,
    ): Boolean = current.key == previous.key

    private fun sameNode(
        current: SmartisaxAgentAction,
        previous: SmartisaxAgentAction,
    ): Boolean = current.nodeId == previous.nodeId

    private fun isUiAction(type: String): Boolean =
        type == "tap" ||
            type == "swipe" ||
            type == "key" ||
            type == "one_step" ||
            type == "click_node"

    private fun isObservedAction(type: String): Boolean =
        isUiAction(type) || type == "wait"

    private fun shortFingerprint(value: String?): String? =
        if (value == null || value.length <= 16) value else value.substring(0, 16)

    @Throws(IOException::class, JSONException::class, InterruptedException::class)
    private fun executeAction(
        action: SmartisaxAgentAction,
        display: JSONObject,
    ): JSONObject {
        val result = JSONObject()
        result.put("type", action.type)
        when (action.type) {
            "tap" -> {
                val input = JSONObject()
                input.put("type", "tap")
                input.put("x", mapX(action.x, display))
                input.put("y", mapY(action.y, display))
                input.put("marker", false)
                result.put("input", runtime.input(input))
            }
            "swipe" -> {
                val input = JSONObject()
                input.put("type", "swipe")
                input.put("x1", mapX(action.x1, display))
                input.put("y1", mapY(action.y1, display))
                input.put("x2", mapX(action.x2, display))
                input.put("y2", mapY(action.y2, display))
                input.put("duration", action.durationMs)
                input.put("marker", false)
                result.put("input", runtime.input(input))
            }
            "key" -> {
                val input = JSONObject()
                input.put("type", "key")
                input.put("key", action.key)
                input.put("marker", false)
                result.put("input", runtime.input(input))
            }
            "wait" -> {
                sleepInterruptibly(action.durationMs.toLong())
                result.put("waitedMs", action.durationMs)
            }
            "one_step" -> {
                result.put(
                    "oneStep",
                    runtime.oneStep(context, action.operation, display),
                )
            }
            "click_node" -> {
                result.put(
                    "accessibility",
                    runtime.clickNode(context, action.nodeId),
                )
            }
            "finish", "ask_user" -> result.put("message", action.message)
            else -> throw IOException("unsupported_runtime_action_${action.type}")
        }
        return result
    }

    private fun mapX(normalized: Int, display: JSONObject): Int =
        mapCoordinate(normalized, display.optInt("width", 1080))

    private fun mapY(normalized: Int, display: JSONObject): Int =
        mapCoordinate(normalized, display.optInt("height", 2340))

    private fun mapCoordinate(normalized: Int, size: Int): Int {
        val maximum = maxOf(0, size - 1)
        val mapped = Math.round((normalized / 10000.0f) * maximum)
        return maxOf(0, minOf(maximum, mapped))
    }

    private fun updateStep(nextStep: Int, nextProviderId: String) {
        synchronized(lock) {
            step = nextStep
            providerId = nextProviderId
            state = "running"
            updatedAtMs = runtime.currentTimeMillis()
        }
    }

    @Throws(JSONException::class)
    private fun recordStep(
        index: Int,
        provider: String,
        observation: SmartisaxScreenCapture.AgentObservation?,
        action: SmartisaxAgentAction?,
        planMs: Long,
        status: String,
        result: JSONObject?,
    ) {
        val entry = JSONObject()
        entry.put("step", index)
        entry.put("provider", provider)
        entry.put("status", status)
        entry.put("planMs", planMs)
        if (action != null) {
            entry.put("action", action.toJson())
        }
        if (observation != null) {
            entry.put("observation", observation.summaryJson())
        } else {
            val size = runtime.displaySize(context)
            entry.put(
                "observation",
                JSONObject()
                    .put("vision", "not_sent")
                    .put("displayWidth", size.x)
                    .put("displayHeight", size.y),
            )
        }
        if (result != null) {
            entry.put("result", result)
        }
        entry.put("atMs", runtime.currentTimeMillis())
        synchronized(lock) {
            transcript.put(entry)
            updatedAtMs = runtime.currentTimeMillis()
        }
    }

    private fun transcriptSnapshot(): JSONArray {
        synchronized(lock) {
            return try {
                JSONArray(transcript.toString())
            } catch (_: JSONException) {
                JSONArray()
            }
        }
    }

    private fun isStopRequested(): Boolean {
        synchronized(lock) {
            return stopRequested
        }
    }

    private fun finishState(nextState: String, message: String?) {
        synchronized(lock) {
            state = nextState
            lastError = message.orEmpty()
            stopRequested = false
            updatedAtMs = runtime.currentTimeMillis()
        }
    }

    @Throws(InterruptedException::class)
    private fun sleepInterruptibly(ms: Long) {
        val end = runtime.elapsedRealtime() + maxOf(0L, ms)
        while (runtime.elapsedRealtime() < end) {
            if (isStopRequested()) {
                throw InterruptedException("stop_requested")
            }
            runtime.sleep(minOf(100L, end - runtime.elapsedRealtime()))
        }
    }

    private fun trimLegacy(value: String): String {
        var start = 0
        var end = value.length
        while (start < end && value[start] <= ' ') {
            start += 1
        }
        while (start < end && value[end - 1] <= ' ') {
            end -= 1
        }
        return value.substring(start, end)
    }

    private fun statusWithErrorLocked(error: String): JSONObject {
        lastError = error
        updatedAtMs = runtime.currentTimeMillis()
        return statusJsonLocked()
    }

    private fun statusJsonLocked(): JSONObject {
        reconcileWorkerStateLocked()
        val json = JSONObject()
        try {
            json.put("ok", lastError.isEmpty() || state != "error")
            json.put("agentVersion", "v0.agent0.10-finish-target-verify")
            json.put("state", state)
            json.put("running", worker?.isAlive() == true)
            json.put("stopRequested", stopRequested)
            json.put("goal", goal)
            json.put("provider", providerId)
            json.put("step", step)
            json.put("maxSteps", MAX_STEPS)
            json.put("lastMessage", lastError)
            json.put("startedAtMs", startedAtMs)
            json.put("updatedAtMs", updatedAtMs)
            json.put("systemState", runtime.oneStepState(context))
            json.put("accessibility", runtime.accessibilitySummary(context))
            json.put(
                "accessibilityTargets",
                runtime.accessibilityTargetSummary(context),
            )
            json.put(
                "policy",
                JSONObject()
                    .put("runtime", "on-device-r2")
                    .put("visionFirst", true)
                    .put("uploadsScreenOnlyAfterManualStart", true)
                    .put("storesScreenshots", false)
                    .put("postActionObservation", true)
                    .put(
                        "screenChangeReobserve",
                        JSONObject()
                            .put("visualSignature", "12x12")
                            .put(
                                "preActionFreshnessDelayMs",
                                PRE_ACTION_OBSERVE_DELAY_MS,
                            )
                            .put("settleDelayMs", REOBSERVE_SETTLE_DELAY_MS)
                            .put("maxSkips", MAX_REOBSERVE_SKIPS),
                    )
                    .put(
                        "finishRequiresVerifiedScreenChangeAfterUiAction",
                        true,
                    )
                    .put(
                        "finishTargetVerification",
                        "known app-open goals can complete when foreground/accessibility confirms the target app",
                    )
                    .put(
                        "oneStepAction",
                        "programmatic IWindowManager transact with HOME/exit/enter visibility recovery and touch fallback",
                    )
                    .put(
                        "accessibilityTree",
                        "compact active and interactive-window nodes sent only during manual Agent runs",
                    )
                    .put(
                        "providerRequestGuard",
                        "planning transcript plus normalized network and timeout pauses",
                    )
                    .put(
                        "coordinateEdgeGuard",
                        JSONObject()
                            .put("tapMinY", MIN_SAFE_TAP_Y)
                            .put("tapMaxY", MAX_SAFE_TAP_Y),
                    )
                    .put(
                        "allowedActions",
                        JSONArray()
                            .put("tap")
                            .put("swipe")
                            .put("key")
                            .put("wait")
                            .put("one_step")
                            .put("click_node")
                            .put("finish")
                            .put("ask_user"),
                    )
                    .put(
                        "forbidden",
                        "shell,root,adb,fastboot,erase,delete,clear-data",
                    ),
            )
            json.put("config", runtime.loadConfig(context).redactedJson())
            json.put("transcript", JSONArray(transcript.toString()))
        } catch (_: JSONException) {
        }
        return json
    }

    private fun reconcileWorkerStateLocked() {
        if (
            (state == "running" || state == "stopping") &&
            worker != null &&
            worker?.isAlive() == false
        ) {
            state = "error"
            lastError = "agent_worker_not_alive"
            stopRequested = false
            updatedAtMs = runtime.currentTimeMillis()
        }
    }

    private fun clearTranscriptLocked() {
        while (transcript.length() > 0) {
            transcript.remove(0)
        }
    }

    private class PreActionCheck(
        val shouldReobserve: Boolean,
        val result: JSONObject?,
    ) {
        companion object {
            fun none(): PreActionCheck = PreActionCheck(false, null)
        }
    }

    private class PostActionCheck(
        val uiAction: Boolean,
        val comparable: Boolean,
        val screenChanged: Boolean,
    ) {
        companion object {
            fun none(): PostActionCheck = PostActionCheck(false, false, false)
        }
    }

    internal class StepRequest internal constructor(
        @JvmField val goal: String,
        @JvmField val stepIndex: Int,
        @JvmField val providerId: String,
        @JvmField val config: SmartisaxAgentConfig,
        @JvmField val observation: SmartisaxScreenCapture.AgentObservation?,
        @JvmField val displayJson: JSONObject,
        @JvmField val systemState: JSONObject,
        @JvmField val accessibilityTree: JSONObject,
        @JvmField val history: JSONArray,
        @JvmField val lastResult: String,
    )

    companion object {
        const val MAX_STEPS = 5
        private const val MIN_SAFE_TAP_Y = 1000
        private const val MAX_SAFE_TAP_Y = 9700
        private const val SAME_TAP_TOLERANCE = 250
        private const val MAX_REOBSERVE_SKIPS = 2
        private const val PRE_ACTION_OBSERVE_DELAY_MS = 120L
        private const val POST_ACTION_OBSERVE_DELAY_MS = 650L
        private const val REOBSERVE_SETTLE_DELAY_MS = 300L
        private val INSTANCE_LOCK = Any()
        @android.annotation.SuppressLint("StaticFieldLeak")
        private var instance: SmartisaxAgentRuntime? = null

        @JvmStatic
        fun get(context: Context): SmartisaxAgentRuntime {
            synchronized(INSTANCE_LOCK) {
                var current = instance
                if (current == null) {
                    current = SmartisaxAgentRuntime(context, AndroidRuntime)
                    instance = current
                }
                return current
            }
        }
    }
}
