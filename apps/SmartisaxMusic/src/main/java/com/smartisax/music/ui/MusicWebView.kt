package com.smartisax.music.ui

import android.annotation.SuppressLint
import android.content.Context
import android.content.pm.ApplicationInfo
import android.graphics.Color
import android.net.Uri
import android.webkit.ConsoleMessage
import android.webkit.RenderProcessGoneDetail
import android.webkit.JavascriptInterface
import android.webkit.WebChromeClient
import android.webkit.WebResourceRequest
import android.webkit.WebResourceResponse
import android.webkit.WebSettings
import android.webkit.WebView
import android.webkit.WebViewClient
import android.util.Log
import com.smartisax.music.catalog.MusicRepository
import com.smartisax.music.network.SmartisaxNetwork
import com.smartisax.music.network.isAllowedMusicCdnUrl
import java.io.ByteArrayInputStream
import java.io.ByteArrayOutputStream
import java.util.concurrent.ConcurrentHashMap
import okhttp3.HttpUrl.Companion.toHttpUrlOrNull
import okhttp3.Request
import org.json.JSONObject

/** An HTTPS asset origin with no remote document/frame navigation and no Web audio owner. */
@SuppressLint("SetJavaScriptEnabled", "ViewConstructor")
class MusicWebView(context: Context, private val onCommand: (JSONObject) -> Unit) : WebView(context) {
    private val artwork = ConcurrentHashMap<String, String>()
    var ready = false
        private set
    var onReady: () -> Unit = {}
    var onRendererGone: () -> Unit = {}

    init {
        setBackgroundColor(Color.rgb(2, 3, 8))
        settings.javaScriptEnabled = true
        settings.domStorageEnabled = false
        settings.allowFileAccess = false
        settings.allowContentAccess = false
        settings.mixedContentMode = WebSettings.MIXED_CONTENT_NEVER_ALLOW
        settings.setSupportMultipleWindows(false)
        settings.mediaPlaybackRequiresUserGesture = true
        if (context.applicationInfo.flags and ApplicationInfo.FLAG_DEBUGGABLE != 0) {
            setWebContentsDebuggingEnabled(true)
        }
        addJavascriptInterface(Bridge(), "SmartisaxNative")
        webChromeClient = object : WebChromeClient() {
            override fun onConsoleMessage(message: ConsoleMessage): Boolean {
                Log.d("SmartisaxMusicWeb", "${message.messageLevel()}: ${message.message()} @${message.lineNumber()}")
                return true
            }
        }
        webViewClient = object : WebViewClient() {
            override fun shouldOverrideUrlLoading(view: WebView, request: WebResourceRequest): Boolean = true
            override fun shouldInterceptRequest(view: WebView, request: WebResourceRequest): WebResourceResponse =
                serve(request.url)
            override fun onPageStarted(view: WebView, url: String, favicon: android.graphics.Bitmap?) {
                ready = false
            }
            override fun onRenderProcessGone(view: WebView, detail: RenderProcessGoneDetail): Boolean {
                ready = false
                post { onRendererGone() }
                return true
            }
            override fun onPageFinished(view: WebView, url: String) {
                if (MusicPagePolicy.isEntry(url)) {
                    ready = true
                    onReady()
                }
            }
        }
        loadUrl(MusicPagePolicy.ENTRY)
    }

    fun registerArtwork(id: String, source: String?): String {
        if (source.isNullOrEmpty()) {
            artwork.remove(id)
            return ""
        }
        artwork[id] = source
        return "${MusicPagePolicy.ORIGIN}/artwork/${Uri.encode(id)}?v=${source.hashCode()}"
    }

    fun render(state: JSONObject) {
        if (ready) evaluateJavascript("window.smartisaxRender && window.smartisaxRender($state)", null)
    }

    private fun serve(uri: Uri): WebResourceResponse {
        if (uri.scheme != "https" || uri.host != "appassets.androidplatform.net" || uri.port != -1) return missing()
        val path = uri.path ?: return missing()
        return try {
            if (MusicPagePolicy.isAssetPath(path)) {
                val mime = when (path.substringAfterLast('.')) {
                    "html" -> "text/html"
                    "js", "mjs" -> "text/javascript"
                    "css" -> "text/css"
                    "wgsl" -> "text/plain"
                    "woff2" -> "font/woff2"
                    else -> return missing()
                }
                WebResourceResponse(mime, "utf-8", 200, "OK", mapOf(
                    "Content-Security-Policy" to "default-src 'none'; script-src 'self'; style-src 'self' 'unsafe-inline'; img-src 'self' data:; font-src 'self'; connect-src 'self'; frame-src 'none'; media-src 'none'; base-uri 'none'; form-action 'none'",
                    "Cache-Control" to "no-store",
                    "X-Content-Type-Options" to "nosniff",
                ), context.assets.open(path.removePrefix("/assets/")))
            } else if (path.startsWith("/artwork/")) {
                val id = path.removePrefix("/artwork/")
                if (!id.matches(Regex("[A-Za-z0-9_-]{1,40}"))) return missing()
                val cached = MusicRepository.get(context).artworkFile(id)
                if (cached != null) return WebResourceResponse("image/jpeg", null, cached.inputStream())
                val url = artwork[id]?.toHttpUrlOrNull() ?: return missing()
                if (!isAllowedMusicCdnUrl(url)) return missing()
                SmartisaxNetwork.streamingClient.newCall(Request.Builder().url(url).build()).execute().use { response ->
                    val body = response.body
                    if (!response.isSuccessful || body.contentLength() > MAX_ARTWORK_BYTES) return missing()
                    val input = body.byteStream()
                    val output = ByteArrayOutputStream()
                    val buffer = ByteArray(8192)
                    while (output.size() <= MAX_ARTWORK_BYTES) {
                        val count = input.read(buffer, 0, minOf(buffer.size, MAX_ARTWORK_BYTES + 1 - output.size()))
                        if (count < 0) break
                        output.write(buffer, 0, count)
                    }
                    val bytes = output.toByteArray()
                    if (bytes.isEmpty() || bytes.size > MAX_ARTWORK_BYTES) return missing()
                    WebResourceResponse("image/jpeg", null, ByteArrayInputStream(bytes))
                }
            } else missing()
        } catch (_: Exception) { missing() }
    }

    private fun missing() = WebResourceResponse("text/plain", "utf-8", 404, "Not Found", emptyMap(), ByteArrayInputStream(ByteArray(0)))

    private inner class Bridge {
        @JavascriptInterface fun postMessage(message: String) {
            if (message.length > 8192) return
            val command = runCatching { JSONObject(message) }.getOrNull() ?: return
            post { if (ready && MusicPagePolicy.isEntry(url)) onCommand(command) }
        }
    }

    override fun destroy() {
        ready = false
        removeJavascriptInterface("SmartisaxNative")
        stopLoading()
        super.destroy()
    }

    companion object { private const val MAX_ARTWORK_BYTES = 8 * 1024 * 1024 }
}
