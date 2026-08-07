package com.smartisanos.sidebar.dictionary

import android.content.Context
import android.content.Intent
import android.graphics.Color
import android.graphics.PixelFormat
import android.graphics.Rect
import android.graphics.Typeface
import android.os.Handler
import android.os.Looper
import android.util.Log
import android.view.FooDisplayResultInfo
import android.view.Gravity
import android.view.LayoutInflater
import android.view.MotionEvent
import android.view.View
import android.view.ViewGroup
import android.view.WindowManager
import android.widget.LinearLayout
import android.widget.RelativeLayout
import android.widget.TextView
import org.json.JSONObject
import java.net.HttpURLConnection
import java.net.URL
import java.net.URLEncoder
import java.nio.charset.StandardCharsets
import java.security.MessageDigest

/** Thin WindowManager shell for framework dictionary results. */
internal class DictionaryResultWindow(context: Context) {
    private val appContext = context.applicationContext
    private val windowManager = appContext.getSystemService(WindowManager::class.java)
    private val mainHandler = Handler(Looper.getMainLooper())
    private val client = LegacyDictionaryClient()
    private var attachedView: View? = null
    private var generation = 0

    fun show(result: FooDisplayResultInfo?) {
        if (Looper.myLooper() != Looper.getMainLooper()) {
            mainHandler.post { show(result) }
            return
        }
        val rect = result?.rect ?: return
        val request = DictionaryResultPolicy.popupFor(
            DictionarySelection(
                valid = result.valid,
                text = result.result?.toString().orEmpty(),
                left = rect.left,
                top = rect.top,
                right = rect.right,
                bottom = rect.bottom,
                displayId = result.displayId,
            ),
        ) ?: return
        dismiss()
        val popup = createPopup(request.text)
        val word = popup.findNamedView<TextView>("word")
        val translation = popup.findNamedView<TextView>("translation")
        word?.text = request.text
        translation?.apply {
            text = "正在查询…"
            visibility = View.VISIBLE
        }
        popup.findNamedView<View>("layout_phonetic")?.visibility = View.GONE
        popup.findNamedView<View>("chinese_translation")?.visibility = View.GONE
        popup.setOnTouchListener { _, event ->
            if (event.action == MotionEvent.ACTION_OUTSIDE) {
                appContext.sendBroadcast(Intent(ACTION_FOO_RESULT_DISMISS))
                dismiss()
                true
            } else {
                false
            }
        }

        val params = createLayoutParams(popup, request)
        val added = runCatching { windowManager.addView(popup, params) }
            .onFailure { Log.e(TAG, "Unable to attach dictionary result", it) }
            .isSuccess
        if (!added) return
        attachedView = popup
        val requestGeneration = ++generation
        client.translate(request.text) { resultText ->
            mainHandler.post {
                if (generation != requestGeneration || attachedView !== popup) return@post
                translation?.text = resultText ?: "未找到释义"
            }
        }
    }

    fun dismiss() {
        if (Looper.myLooper() != Looper.getMainLooper()) {
            mainHandler.post(::dismiss)
            return
        }
        generation += 1
        attachedView?.let { view -> runCatching { windowManager.removeViewImmediate(view) } }
        attachedView = null
    }

    private fun createPopup(word: String): View {
        val retainedLayout = appContext.resources.getIdentifier(
            "foo_result_display",
            "layout",
            appContext.packageName,
        )
        if (retainedLayout != 0) {
            val root = RelativeLayout(appContext)
            val inflated = runCatching {
                LayoutInflater.from(appContext).inflate(retainedLayout, root, true)
                root
            }.getOrNull()
            if (inflated != null) return inflated
        }
        return LinearLayout(appContext).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(dp(18), dp(14), dp(18), dp(14))
            setNamedBackground("dict_pop_up_bg", Color.WHITE)
            addView(TextView(appContext).apply {
                id = namedId("word")
                text = word
                textSize = 20f
                setTextColor(namedColor("foo_result_display_text_color", Color.rgb(111, 73, 48)))
                setTypeface(typeface, Typeface.BOLD)
            })
            addView(TextView(appContext).apply {
                id = namedId("translation")
                textSize = 13.5f
                setTextColor(namedColor("foo_result_display_text_color", Color.rgb(111, 73, 48)))
                setPadding(0, dp(6), 0, 0)
            })
        }
    }

    private fun createLayoutParams(
        popup: View,
        request: DictionaryPopupRequest,
    ): WindowManager.LayoutParams {
        val width = appContext.resources.displayMetrics.widthPixels
        popup.measure(
            View.MeasureSpec.makeMeasureSpec(width, View.MeasureSpec.EXACTLY),
            View.MeasureSpec.makeMeasureSpec(0, View.MeasureSpec.UNSPECIFIED),
        )
        val above = request.top - popup.measuredHeight + dp(10)
        val params = WindowManager.LayoutParams(
            ViewGroup.LayoutParams.MATCH_PARENT,
            ViewGroup.LayoutParams.WRAP_CONTENT,
            STOCK_WINDOW_TYPE,
            STOCK_WINDOW_FLAGS,
            PixelFormat.TRANSLUCENT,
        )
        params.gravity = Gravity.TOP or Gravity.START
        params.y = if (above >= 0) above else request.bottom
        params.setTitle(FOO_RESULT_WINDOW_TITLE)
        params.packageName = appContext.packageName
        popup.findNamedView<View>("arrow_bottom")?.visibility = if (above >= 0) View.VISIBLE else View.GONE
        popup.findNamedView<View>("arrow_top")?.visibility = if (above >= 0) View.GONE else View.VISIBLE
        return params
    }

    private inline fun <reified T : View> View.findNamedView(name: String): T? {
        val id = namedId(name)
        if (id == 0) return null
        return findViewById(id)
    }

    private fun namedId(name: String): Int = appContext.resources.getIdentifier(
        name,
        "id",
        appContext.packageName,
    )

    @Suppress("DEPRECATION")
    private fun namedColor(name: String, fallback: Int): Int {
        val id = appContext.resources.getIdentifier(name, "color", appContext.packageName)
        return if (id == 0) fallback else appContext.resources.getColor(id)
    }

    private fun View.setNamedBackground(name: String, fallback: Int) {
        val id = appContext.resources.getIdentifier(name, "drawable", appContext.packageName)
        if (id == 0) setBackgroundColor(fallback) else setBackgroundResource(id)
    }

    private fun dp(value: Int): Int =
        (value * appContext.resources.displayMetrics.density + 0.5f).toInt()

    private companion object {
        const val TAG = "SidebarDictionary"
        const val ACTION_FOO_RESULT_DISMISS = "smartisanos.intent.action.FOORESULT_DISMISS"
        const val FOO_RESULT_WINDOW_TITLE = "FooResultDisplay"
        const val STOCK_WINDOW_TYPE = 2010
        const val STOCK_WINDOW_FLAGS = 25_494_824
    }
}

/** Small compatibility client for the same retained Youdao v3 endpoint. */
private class LegacyDictionaryClient {
    fun translate(text: String, callback: (String?) -> Unit) {
        Thread(
            {
                callback(runCatching { request(text) }.getOrNull())
            },
            "SidebarDictionaryLookup",
        ).start()
    }

    private fun request(text: String): String? {
        val salt = System.currentTimeMillis().toString()
        val currentTime = (System.currentTimeMillis() / 1000L).toString()
        val signature = sha256(APP_KEY + truncate(text) + salt + currentTime + APP_SECRET)
        val form = linkedMapOf(
            "from" to "auto",
            "to" to "auto",
            "signType" to "v3",
            "curtime" to currentTime,
            "appKey" to APP_KEY,
            "q" to text,
            "salt" to salt,
            "sign" to signature,
        ).entries.joinToString("&") { (key, value) ->
            "${encode(key)}=${encode(value)}"
        }
        val connection = URL(ENDPOINT).openConnection() as HttpURLConnection
        return try {
            connection.requestMethod = "POST"
            connection.connectTimeout = TIMEOUT_MILLIS
            connection.readTimeout = TIMEOUT_MILLIS
            connection.doOutput = true
            connection.setRequestProperty(
                "Content-Type",
                "application/x-www-form-urlencoded; charset=UTF-8",
            )
            connection.outputStream.use { output ->
                output.write(form.toByteArray(StandardCharsets.UTF_8))
            }
            if (connection.responseCode !in 200..299) return null
            val body = connection.inputStream.bufferedReader(StandardCharsets.UTF_8).use { it.readText() }
            parse(body)
        } finally {
            connection.disconnect()
        }
    }

    private fun parse(body: String): String? {
        val json = JSONObject(body)
        if (json.optString("errorCode") != "0") return null
        val basic = json.optJSONObject("basic")
        val explains = basic?.optJSONArray("explains")
        if (explains != null && explains.length() > 0) {
            return buildList {
                repeat(explains.length()) { index ->
                    explains.optString(index).takeIf(String::isNotBlank)?.let(::add)
                }
            }.joinToString("\n").ifBlank { null }
        }
        val translations = json.optJSONArray("translation") ?: return null
        return buildList {
            repeat(translations.length()) { index ->
                translations.optString(index).takeIf(String::isNotBlank)?.let(::add)
            }
        }.joinToString("\n").ifBlank { null }
    }

    private fun sha256(value: String): String = MessageDigest.getInstance("SHA-256")
        .digest(value.toByteArray(StandardCharsets.UTF_8))
        .joinToString("") { byte -> "%02X".format(byte) }

    private fun truncate(value: String): String = if (value.length <= 20) {
        value
    } else {
        value.take(10) + value.length + value.takeLast(10)
    }

    private fun encode(value: String): String = URLEncoder.encode(value, "UTF-8")

    private companion object {
        const val ENDPOINT = "https://openapi.youdao.com/api"
        const val APP_KEY = "REDACTED_VENDOR_CREDENTIAL"
        const val APP_SECRET = "REDACTED_VENDOR_CREDENTIAL"
        const val TIMEOUT_MILLIS = 6_000
    }
}
