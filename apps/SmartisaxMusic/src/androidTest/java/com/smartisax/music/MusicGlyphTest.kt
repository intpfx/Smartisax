package com.smartisax.music

import android.annotation.SuppressLint
import android.graphics.Bitmap
import android.graphics.Color
import android.os.Build
import android.os.SystemClock
import android.util.Log
import android.webkit.WebResourceRequest
import android.webkit.WebResourceResponse
import android.webkit.WebView
import android.webkit.WebViewClient
import android.webkit.ConsoleMessage
import android.webkit.WebChromeClient
import android.webkit.WebResourceError
import android.webkit.RenderProcessGoneDetail
import androidx.test.core.app.ActivityScenario
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import java.io.ByteArrayInputStream
import java.io.File
import java.security.MessageDigest
import java.util.concurrent.CountDownLatch
import java.util.concurrent.TimeUnit
import java.util.concurrent.atomic.AtomicReference
import java.util.concurrent.atomic.AtomicInteger
import java.util.concurrent.ConcurrentLinkedQueue
import kotlin.math.roundToInt
import org.json.JSONArray
import org.json.JSONObject
import org.json.JSONTokener
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith

/** Six actual Android WebView raster samples. This is font paint-box proof, not player parity. */
@RunWith(AndroidJUnit4::class)
class MusicGlyphTest {
    private val instrumentation = InstrumentationRegistry.getInstrumentation()
    private val target = instrumentation.targetContext
    private lateinit var webView: WebView
    private val browserEvents = ConcurrentLinkedQueue<String>()
    private val fontRequests = AtomicInteger()
    private var lastManifest = JSONObject()

    @SuppressLint("SetJavaScriptEnabled")
    @Test(timeout = 90_000L)
    fun xiaodouPaintBoxesAt35And48Pixels() {
        val paintPadding = InstrumentationRegistry.getArguments().getString("paintPadding") ?: "0.5"
        require(paintPadding in setOf("0.25", "0.3", "0.5")) { "paintPadding must be 0.25, 0.3 or 0.5 em" }
        val output = File(requireNotNull(target.getExternalFilesDir(null)), "music-qa/glyph-${System.currentTimeMillis()}-pad-$paintPadding")
        check(output.mkdirs() || output.isDirectory)
        val report = JSONObject().put("scope", "Actual Android WebView font paint-box comparison only")
            .put("fullPlayerVisualVerified", false).put("fluidVisualVerified", false)
            .put("sdk", Build.VERSION.SDK_INT).put("model", Build.MODEL)
            .put("paintPaddingEm", paintPadding.toDouble())
            .put("productionPaintPaddingEm", 0.5)
            .put("paddingControlExperiment", paintPadding != "0.5")
        val captures = JSONArray()
        report.put("captures", captures)
        val font = target.assets.open(FONT_ASSET).use { it.readBytes() }
        val digest = MessageDigest.getInstance("SHA-256").digest(font).joinToString("") { "%02x".format(it) }
        report.put("actualFontSha256", digest).put("actualFontBytes", font.size)
        assertEquals("The fixture must use the current packaged Xiaodou font", EXPECTED_FONT_SHA256, digest)
        val html = instrumentation.context.assets.open("glyph-proof.html").bufferedReader().use { it.readText() }
        val htmlBytes = html.toByteArray(Charsets.UTF_8)
        val scenario = ActivityScenario.launch(MainActivity::class.java)
        var failure: Throwable? = null
        try {
            scenario.onActivity { activity ->
                webView = WebView(activity).apply {
                    setBackgroundColor(Color.BLACK)
                    settings.javaScriptEnabled = true
                    settings.allowFileAccess = false
                    settings.allowContentAccess = false
                    isVerticalScrollBarEnabled = false
                    isHorizontalScrollBarEnabled = false
                    webChromeClient = object : WebChromeClient() {
                        override fun onConsoleMessage(message: ConsoleMessage): Boolean {
                            record("console ${message.messageLevel()} ${message.message()} @${message.lineNumber()}")
                            return true
                        }
                    }
                    webViewClient = object : WebViewClient() {
                        override fun shouldOverrideUrlLoading(view: WebView, request: WebResourceRequest): Boolean = true
                        override fun shouldInterceptRequest(view: WebView, request: WebResourceRequest): WebResourceResponse {
                            record("request ${request.url}")
                            return when (request.url.toString()) {
                                ENTRY_URL -> WebResourceResponse("text/html", "utf-8", 200, "OK", mapOf(
                                    "Content-Security-Policy" to "default-src 'none'; script-src 'unsafe-inline'; style-src 'unsafe-inline'; font-src 'self'; base-uri 'none'; frame-src 'none'",
                                    "Cache-Control" to "no-store",
                                ), ByteArrayInputStream(htmlBytes))
                                FONT_URL -> {
                                    fontRequests.incrementAndGet()
                                    record("font bytes served ${font.size}")
                                    WebResourceResponse("font/woff2", null, ByteArrayInputStream(font))
                                }
                                else -> WebResourceResponse("text/plain", "utf-8", 404, "Not Found", emptyMap(), ByteArrayInputStream(ByteArray(0)))
                            }
                        }
                        override fun onPageFinished(view: WebView, url: String) {
                            record("page finished $url shown=${view.isShown} focus=${view.hasWindowFocus()}")
                        }
                        override fun onReceivedError(view: WebView, request: WebResourceRequest, error: WebResourceError) {
                            record("resource error ${request.url}: ${error.errorCode} ${error.description}")
                        }
                        override fun onRenderProcessGone(view: WebView, detail: RenderProcessGoneDetail): Boolean {
                            record("renderer gone didCrash=${detail.didCrash()}")
                            return true
                        }
                    }
                }
                activity.setContentView(webView)
                val provider = WebView.getCurrentWebViewPackage()
                report.put("webViewPackage", provider?.packageName).put("webViewVersion", provider?.versionName)
                webView.loadUrl(ENTRY_URL)
            }
            awaitManifest("actual font and two frames", 20_000) { it.optBoolean("ready") }
            val loadedFont = evaluateObject("""
                (() => {
                  const text='因为害怕回忆之中该死的承诺';
                  return {check35:document.fonts.check('35px "Glyph Proof Xiaodou"',text),
                    check48:document.fonts.check('48px "Glyph Proof Xiaodou"',text),
                    loadedFace:Array.from(document.fonts).some(face=>face.family.replace(/^["']|["']$/g,'')==='Glyph Proof Xiaodou' && face.status==='loaded')};
                })()
            """.trimIndent())
            report.put("fontChecks", loadedFont)
            assertTrue("FontFaceSet must contain the loaded explicit face", loadedFont.getBoolean("loadedFace"))
            assertTrue(loadedFont.getBoolean("check35") && loadedFont.getBoolean("check48"))
            assertTrue("The packaged font URL must actually be requested", fontRequests.get() > 0)
            for (size in listOf(35, 48)) for (variant in listOf("solid", "old", "patched")) {
                val token = "$size-$variant"
                evaluateObject("""
                    (() => {
                      window.androidGlyphSelection=null;
                      glyphProof.paint('mask');
                      glyphProof.select($size,'$variant').then(async () => {
                        if ('$variant' === 'patched') {
                          const panel=document.querySelector('section[data-size="$size"][data-variant="patched"]');
                          panel.querySelectorAll('.glyph').forEach(glyph => {
                            glyph.style.padding='$paintPadding'+'em'; glyph.style.margin='-$paintPadding'+'em';
                          });
                          panel.querySelector('h2').textContent=panel.querySelector('h2').textContent.replaceAll('.5em','$paintPadding'+'em');
                        }
                        await new Promise(resolve => requestAnimationFrame(() => requestAnimationFrame(resolve)));
                        const manifest=glyphProof.manifest();
                        manifest.paintPaddingEm='$variant'==='patched' ? Number('$paintPadding') : 0;
                        manifest.productionPaintPaddingEm=0.5;
                        manifest.paddingControlExperiment='$paintPadding'!=='0.5';
                        window.androidGlyphSelection={token:'$token',manifest};
                      })
                        .catch(error => window.androidGlyphSelection={error:String(error)});
                      return {requested:'$token'};
                    })()
                """.trimIndent())
                val selection = awaitSelection(token)
                val manifest = selection.getJSONObject("manifest")
                val samples = manifest.getJSONArray("samples")
                assertEquals(1, samples.length())
                val sample = samples.getJSONObject(0)
                assertEquals(size, sample.getInt("size"))
                assertEquals(variant, sample.getString("variant"))
                val geometry = nativeGeometry()
                val screenshot = instrumentation.uiAutomation.takeScreenshot() ?: error("Actual Android screenshot unavailable")
                val crop = sample.getJSONObject("cropCss")
                val environment = manifest.getJSONObject("environment")
                val scaleX = geometry.getDouble("width") / environment.getDouble("innerWidth")
                val scaleY = geometry.getDouble("height") / environment.getDouble("innerHeight")
                val x = (geometry.getDouble("x") + crop.getDouble("x") * scaleX).roundToInt()
                val y = (geometry.getDouble("y") + crop.getDouble("y") * scaleY).roundToInt()
                val width = (crop.getDouble("width") * scaleX).roundToInt()
                val height = (crop.getDouble("height") * scaleY).roundToInt()
                assertTrue("Font capture must fit inside the actual screenshot", x >= 0 && y >= 0 && width > 0 && height > 0 && x + width <= screenshot.width && y + height <= screenshot.height)
                File(output, "$token-screen.png").outputStream().use { screenshot.compress(Bitmap.CompressFormat.PNG, 100, it) }
                val raster = Bitmap.createBitmap(screenshot, x, y, width, height)
                File(output, "$token-crop.png").outputStream().use { raster.compress(Bitmap.CompressFormat.PNG, 100, it) }
                manifest.put("nativeWebView", geometry).put("screenshotWidth", screenshot.width)
                    .put("screenshotHeight", screenshot.height)
                    .put("cropPixels", JSONObject().put("x", x).put("y", y).put("width", width).put("height", height))
                    .put("scope", "Android raster font clipping comparison; no audio or full-player visual claim")
                File(output, "$token.json").writeText(manifest.toString(2))
                captures.put(JSONObject().put("token", token).put("cropPixels", manifest.getJSONObject("cropPixels")))
                raster.recycle()
                screenshot.recycle()
                Log.i(TAG, "CAPTURE $token crop=${manifest.getJSONObject("cropPixels")}")
            }
            report.put("result", "PASS_SIX_ANDROID_RASTER_CAPTURES")
                .put("pixelRetentionAnalysisPending", true)
        } catch (error: Throwable) {
            failure = error
            report.put("result", "FAIL").put("failure", "${error.javaClass.name}: ${error.message}")
            runCatching {
                instrumentation.uiAutomation.takeScreenshot()?.let { screenshot ->
                    File(output, "failure-screen.png").outputStream().use { screenshot.compress(Bitmap.CompressFormat.PNG, 100, it) }
                    screenshot.recycle()
                }
            }
        } finally {
            report.put("lastManifest", lastManifest).put("browserEvents", JSONArray(browserEvents.toList()))
                .put("fontRequests", fontRequests.get())
            if (::webView.isInitialized) report.put("nativeWebView", nativeGeometry())
            File(output, "glyph-captures.json").writeText(report.toString(2))
            Log.i(TAG, "Evidence: ${output.absolutePath}; ${report.optString("result")}")
            if (::webView.isInitialized) instrumentation.runOnMainSync { webView.stopLoading(); webView.destroy() }
            scenario.close()
        }
        failure?.let { throw it }
    }

    private fun nativeGeometry(): JSONObject {
        val geometry = JSONObject()
        instrumentation.runOnMainSync {
            val offset = IntArray(2)
            webView.getLocationOnScreen(offset)
            geometry.put("x", offset[0]).put("y", offset[1]).put("width", webView.width).put("height", webView.height)
                .put("shown", webView.isShown).put("windowFocus", webView.hasWindowFocus())
                .put("attached", webView.isAttachedToWindow).put("visibility", webView.visibility)
        }
        return geometry
    }

    private fun awaitManifest(label: String, timeout: Long, predicate: (JSONObject) -> Boolean): JSONObject {
        val until = SystemClock.elapsedRealtime() + timeout
        do {
            val value = evaluateObject("""
                (() => ({...(window.glyphProof ? glyphProof.manifest() : {ready:false}),
                  harness:{href:location.href,origin:location.origin,readyState:document.readyState,
                    visibility:document.visibilityState,focused:document.hasFocus(),fontStatus:document.fonts.status,
                    faces:Array.from(document.fonts).map(face=>({family:face.family,status:face.status})),
                    fixture:window.glyphFixtureDiagnostics || null,errors:window.glyphPageErrors || []}}))()
            """.trimIndent())
            lastManifest = value
            if (predicate(value)) return value
            if (value.optString("error").isNotEmpty()) throw AssertionError(value.toString())
            SystemClock.sleep(100)
        } while (SystemClock.elapsedRealtime() < until)
        throw AssertionError("Timed out waiting for $label; fontRequests=${fontRequests.get()}; lastManifest=$lastManifest; browserEvents=$browserEvents")
    }

    private fun record(message: String) {
        browserEvents.add(message)
        Log.i(TAG, message)
    }

    private fun awaitSelection(token: String): JSONObject {
        val until = SystemClock.elapsedRealtime() + 5_000
        do {
            val value = evaluateObject("window.androidGlyphSelection || {}")
            if (value.optString("token") == token) return value
            if (value.optString("error").isNotEmpty()) throw AssertionError(value.getString("error"))
            SystemClock.sleep(100)
        } while (SystemClock.elapsedRealtime() < until)
        throw AssertionError("Glyph sample $token did not settle after two animation frames")
    }

    private fun evaluateObject(expression: String): JSONObject {
        val result = AtomicReference<String>()
        val completed = CountDownLatch(1)
        instrumentation.runOnMainSync {
            webView.evaluateJavascript("JSON.stringify($expression)") { value -> result.set(value); completed.countDown() }
        }
        check(completed.await(5, TimeUnit.SECONDS)) { "Font WebView callback timed out" }
        val raw = JSONTokener(result.get() ?: "null").nextValue()
        check(raw is String) { "Unexpected font JavaScript result: $raw" }
        return JSONObject(raw)
    }

    private companion object {
        const val TAG = "SmartisaxMusicGlyph"
        const val ORIGIN = "https://appassets.androidplatform.net/"
        const val ENTRY_URL = "${ORIGIN}assets/music-qa/glyph-proof.html"
        const val FONT_ASSET = "music/fonts/xiaodou-utopia-handwriting.woff2"
        const val FONT_URL = "${ORIGIN}assets/$FONT_ASSET"
        const val EXPECTED_FONT_SHA256 = "9cfbd87db67538f9b011e015a78048788830f5e1c894cd1ed4211c21c14ade21"
    }
}
