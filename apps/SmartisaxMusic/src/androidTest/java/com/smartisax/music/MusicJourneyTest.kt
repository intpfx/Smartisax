package com.smartisax.music

import android.graphics.Bitmap
import android.content.ComponentName
import android.content.Context
import android.content.pm.ActivityInfo
import android.net.Uri
import android.os.Build
import android.os.SystemClock
import android.util.Log
import android.view.InputDevice
import android.view.MotionEvent
import android.view.View
import android.view.ViewGroup
import android.webkit.WebView
import androidx.test.core.app.ActivityScenario
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.lifecycle.Lifecycle
import androidx.media3.common.util.UnstableApi
import androidx.media3.datasource.DataSpec
import androidx.media3.session.MediaController
import androidx.media3.session.SessionToken
import androidx.test.platform.app.InstrumentationRegistry
import com.smartisax.music.cache.OfflineMusicCache
import com.smartisax.music.catalog.MusicRepository
import com.smartisax.music.catalog.GdMusicCatalog
import com.smartisax.music.network.SmartisaxNetwork
import com.smartisax.music.playback.GdPlaybackUri
import com.smartisax.music.playback.GdStreamUrlResolver
import com.smartisax.music.playback.PlaybackService
import com.smartisax.music.playback.PlaybackSessionStore
import com.google.common.util.concurrent.ListenableFuture
import java.io.File
import java.security.MessageDigest
import java.util.concurrent.CountDownLatch
import java.util.concurrent.TimeUnit
import java.util.concurrent.atomic.AtomicReference
import kotlin.math.abs
import org.json.JSONArray
import org.json.JSONObject
import org.json.JSONTokener
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.FixMethodOrder
import org.junit.runner.RunWith
import org.junit.runners.MethodSorters

/**
 * Opt-in connected journey. Run only against the explicitly authorized emulator or phone serial.
 * Uses the packaged page, native touch dispatch, Media3 and the public GD/NetEase source. It never
 * injects playback state, a synthetic audio file, a provider response, or a renderer substitute.
 * A missing WebGPU adapter is recorded as a rendering limitation, not as visual acceptance.
 */
@RunWith(AndroidJUnit4::class)
@FixMethodOrder(MethodSorters.NAME_ASCENDING)
@androidx.annotation.OptIn(UnstableApi::class)
class MusicJourneyTest {
    private val instrumentation = InstrumentationRegistry.getInstrumentation()
    private val context = instrumentation.targetContext
    private lateinit var scenario: ActivityScenario<MainActivity>
    private lateinit var webView: WebView
    private lateinit var output: File
    private val report = JSONObject()
    private val steps = JSONArray()

    @Test(timeout = 300_000L)
    fun a_publicSongPlaybackPausedHoldAndCompleteCache() {
        output = File(requireNotNull(context.getExternalFilesDir(null)), "music-qa/journey-${System.currentTimeMillis()}")
        check(output.mkdirs() || output.isDirectory)
        report.put("source", "Android instrumentation: real WebView and Media3")
            .put("catalog", "https://music-api.gdstudio.xyz/api.php")
            .put("requestedSong", "名字 · 李荣浩 · 黑马")
            .put("expectedTrackID", TRACK_ID)
            .put("seekTargetSeconds", LYRIC_TIME)
            .put("fluidVisualVerified", false)
            .put("sdk", Build.VERSION.SDK_INT)
            .put("model", Build.MODEL)
            .put("fingerprint", Build.FINGERPRINT)
            .put("steps", steps)
        var failure: Throwable? = null
        try {
            scenario = ActivityScenario.launch(MainActivity::class.java)
            scenario.onActivity { activity ->
                webView = findWebView(activity.findViewById(android.R.id.content))
                    ?: error("The real player WebView is missing")
                val provider = WebView.getCurrentWebViewPackage()
                report.put("webViewPackage", provider?.packageName)
                    .put("webViewVersion", provider?.versionName)
            }
            awaitState("page-ready", 20_000) { it.optBoolean("ready") }
            checkpoint("00-entry")

            tap("document.getElementById('dot')")
            awaitState("search-open", 5_000) { state(it).optBoolean("searchOpen") }
            // Input text is the sole DOM mutation in this journey. Native moon gestures and cache
            // actions below pass through actual Android touch, never the JavaScript bridge.
            evaluateObject("""
                (() => {
                  const input = document.getElementById('query');
                  input.value = '名字 李荣浩';
                  input.dispatchEvent(new Event('input', {bubbles:true}));
                  input.dispatchEvent(new KeyboardEvent('keydown', {key:'Enter',code:'Enter',bubbles:true}));
                  return {submitted:input.value};
                })()
            """.trimIndent())
            awaitState("public-search-result", NETWORK_TIMEOUT) {
                it.optJSONArray("results")?.let { rows ->
                    (0 until rows.length()).any { index ->
                        rows.getString(index).startsWith("播放 名字，李荣浩")
                    }
                } == true
            }
            checkpoint("01-public-search")
            tap("Array.from(document.querySelectorAll('#results button')).find(b => (b.getAttribute('aria-label') || '').startsWith('播放 名字，李荣浩'))")
            val firstPlaying = awaitState("native-audio-started", NETWORK_TIMEOUT) {
                state(it).optString("trackID") == TRACK_ID && state(it).optBoolean("playing") &&
                    state(it).optDouble("duration") > 100.0
            }
            val firstTime = state(firstPlaying).getDouble("currentTime")
            awaitState("native-playback-clock-advances", 10_000) {
                state(it).optBoolean("playing") && state(it).optDouble("currentTime") > firstTime + 1.0
            }
            checkpoint("02-native-playing")

            val beforeRecreate = state(readState()).getDouble("currentTime")
            scenario.recreate()
            scenario.onActivity { activity ->
                webView = findWebView(activity.findViewById(android.R.id.content))
                    ?: error("Recreated player WebView is missing")
            }
            awaitState("activity-recreation-preserves-native-audio", 20_000) {
                state(it).optString("trackID") == TRACK_ID && state(it).optBoolean("playing") &&
                    state(it).optDouble("currentTime") >= beforeRecreate - 0.15
            }
            checkpoint("02b-playing-after-recreation")
            val beforeBackground = state(readState()).getDouble("currentTime")
            scenario.moveToState(Lifecycle.State.CREATED)
            SystemClock.sleep(1_200)
            scenario.moveToState(Lifecycle.State.RESUMED)
            awaitState("background-foreground-preserves-native-audio", 15_000) {
                state(it).optString("trackID") == TRACK_ID && state(it).optBoolean("playing") &&
                    state(it).optDouble("currentTime") > beforeBackground + 0.5
            }
            checkpoint("02c-playing-after-background")

            tap(MOON)
            awaitState("moon-tap-pauses", 5_000) { !state(it).optBoolean("playing") }
            dragMoonTo(LYRIC_TIME)
            val beforeHold = awaitState("real-drag-reaches-long-lyric", 8_000) {
                abs(state(it).optDouble("currentTime") - LYRIC_TIME) < 0.15 &&
                    it.optString("currentLyric").contains("因为害怕回忆")
            }
            assertFalse("Dragging and release must not play the paused song", state(beforeHold).getBoolean("playing"))
            awaitState("real-cover-loaded", NETWORK_TIMEOUT) { it.optBoolean("artworkDecoded") }
            checkpoint("03-paused-long-lyric")

            val initialSurface = state(readState()).getString("surface")
            val firstTarget = if (initialSurface == "fluid") "artwork" else "fluid"
            hold(MOON)
            val afterFirstHold = awaitState("paused-hold-first-surface", 5_000) {
                state(it).optString("surface") == firstTarget
            }
            assertPausedPresentationRetained(beforeHold, afterFirstHold)
            checkpoint("04-paused-hold-$firstTarget")
            hold(MOON)
            val afterSecondHold = awaitState("paused-hold-return-surface", 5_000) {
                state(it).optString("surface") == initialSurface
            }
            assertPausedPresentationRetained(beforeHold, afterSecondHold)
            checkpoint("05-paused-hold-$initialSurface")

            // Leave an inspectable album cover when the emulator has no WebGPU adapter.
            if (state(readState()).getString("surface") != "artwork") {
                hold(MOON)
                awaitState("cover-for-cache-evidence", 5_000) { state(it).optString("surface") == "artwork" }
            }
            val cache = MusicRepository.get(context)
            val priorPackageHashes = if (cache.contains(TRACK_ID)) cachePackageHashes() else null
            if (priorPackageHashes != null) {
                report.put("reusedExistingCompletePackage", true)
            } else {
                val cacheState = state(readState()).optString("cacheState")
                assertTrue("Only an absent cache may be saved; never toggle a saved package", cacheState == "available" || cacheState == "saving")
                report.put("reusedExistingCompletePackage", false)
                if (cacheState == "available") tap(TITLE)
                awaitState("complete-live-cache-committed", NETWORK_TIMEOUT) { state(it).optString("cacheState") == "saved" }
            }
            val audio = cache.audioFile(TRACK_ID) ?: error("Saved state has no private audio file")
            val artwork = cache.artworkFile(TRACK_ID) ?: error("Saved state has no private artwork file")
            val reopened = OfflineMusicCache(File(context.filesDir.canonicalFile, "music-cache-v1")).find(TRACK_ID)
                ?: error("A new cache reader cannot reopen the completed package")
            assertTrue("Real audio must contain more than a small header fixture", audio.length() > 1_000_000L)
            assertTrue("Real artwork must contain image data", artwork.length() > 1_000L)
            assertTrue("Offline package must retain the corresponding long lyric", reopened.lyrics.original.contains("因为害怕回忆"))
            report.put("cachedAudioBytes", audio.length()).put("cachedArtworkBytes", artwork.length())
                .put("cachedLyricCharacters", reopened.lyrics.original.length)
                .put("cacheReaderReopened", true)
            if (priorPackageHashes != null) {
                assertEquals("An existing complete cache must remain byte-for-byte unchanged", priorPackageHashes, cachePackageHashes())
                report.put("existingPackageHashes", JSONObject(priorPackageHashes)).put("existingPackageUnchanged", true)
            }
            checkpoint("06-complete-live-cache")

            val resumeTime = state(readState()).getDouble("currentTime")
            tap(MOON)
            awaitState("cover-tap-resumes-real-session", 10_000) {
                state(it).optBoolean("playing") && state(it).optDouble("currentTime") > resumeTime + 1.0
            }
            tap(MOON)
            awaitState("leave-song-paused", 5_000) { !state(it).optBoolean("playing") }
            checkpoint("07-final-paused-cached")
            report.put("result", "PASS_AUDIO_DOM_CACHE")
                .put("fluidVisualVerified", false)
                .put("remainingGate", "Actual fluid rendering and visual parity require a capable Android GPU/WebView; this journey does not certify them.")
        } catch (error: Throwable) {
            failure = error
            report.put("result", "FAIL").put("failure", "${error.javaClass.name}: ${error.message}")
            runCatching { checkpoint("failure") }.exceptionOrNull()?.let(error::addSuppressed)
        } finally {
            recordNativePauseCleanup()
            if (::webView.isInitialized) runCatching { report.put("finalDiagnostic", readState()) }
            File(output, "journey.json").writeText(report.toString(2))
            Log.i(TAG, "Evidence: ${output.absolutePath}; result=${report.optString("result")}")
            if (::scenario.isInitialized) scenario.close()
        }
        failure?.let { throw it }
    }

    /** Cold reopen is arranged by the harness. This entry never changes global networking. */
    @Test(timeout = 120_000L)
    fun b_cachedSessionReopensAndPlays() {
        val orientationArgument = InstrumentationRegistry.getArguments().getString("orientation") ?: "false"
        require(orientationArgument in setOf("true", "false")) { "orientation must be true or false" }
        output = File(requireNotNull(context.getExternalFilesDir(null)), "music-qa/cache-reopen-${System.currentTimeMillis()}")
        check(output.mkdirs() || output.isDirectory)
        report.put("source", "Android instrumentation: existing real cache and native Media3")
            .put("expectedTrackID", TRACK_ID).put("fluidVisualVerified", false)
            .put("networkDisabledByThisTest", false)
            .put("orientationRequested", orientationArgument.toBoolean())
            .put("networkConditionsMustBeVerifiedByHarness", true).put("steps", steps)
        var failure: Throwable? = null
        try {
            val repository = MusicRepository.get(context)
            assertTrue("This entry requires an existing genuine song cache", repository.contains(TRACK_ID))
            val saved = PlaybackSessionStore(context.getSharedPreferences("music-playback", Context.MODE_PRIVATE)).restore()
                ?: error("This entry requires a real previously saved session")
            assertEquals("The saved session must select the cached test song", TRACK_ID, saved.selection.id)
            val savedSeconds = saved.positionMillis / 1000.0
            val packageHashes = cachePackageHashes()
            report.put("savedPositionMillis", saved.positionMillis).put("cachePackageHashes", JSONObject(packageHashes))
                .put("cacheSource", cachedSourceEvidence())
            scenario = ActivityScenario.launch(MainActivity::class.java)
            scenario.onActivity { activity ->
                webView = findWebView(activity.findViewById(android.R.id.content)) ?: error("Player WebView is missing")
                report.put("webViewVersion", WebView.getCurrentWebViewPackage()?.versionName)
            }
            val reopened = awaitState("cached-session-restored", 20_000) {
                state(it).optString("trackID") == TRACK_ID && state(it).optString("cacheState") == "saved" &&
                    state(it).optDouble("duration") > 100.0 && abs(state(it).optDouble("currentTime") - savedSeconds) <= 0.25
            }
            assertFalse("Process/session restoration must not start audio on its own", state(reopened).getBoolean("playing"))
            assertEquals("The actual saved position must survive reopening", savedSeconds, state(reopened).getDouble("currentTime"), 0.25)
            val time = state(reopened).getDouble("currentTime")
            tap(MOON)
            awaitState("cached-native-audio-clock-advances", 15_000) {
                state(it).optBoolean("playing") && state(it).optDouble("currentTime") > time + 1.0
            }
            report.put("playingController", nativeSessionSnapshot())
            checkpoint("cached-audio-playing")
            tap(MOON)
            awaitState("leave-cached-song-paused", 5_000) { !state(it).optBoolean("playing") }
            checkpoint("cached-audio-paused")
            if (orientationArgument.toBoolean()) verifyPausedOrientations()
            assertEquals("Reopening and rotating must preserve the complete cache", packageHashes, cachePackageHashes())
            report.put("cachePackageUnchanged", true)
            report.put("result", "PASS_CACHED_NATIVE_PLAYBACK")
        } catch (error: Throwable) {
            failure = error
            report.put("result", "FAIL").put("failure", "${error.javaClass.name}: ${error.message}")
            runCatching { checkpoint("failure") }.exceptionOrNull()?.let(error::addSuppressed)
        } finally {
            recordNativePauseCleanup()
            File(output, "journey.json").writeText(report.toString(2))
            Log.i(TAG, "Evidence: ${output.absolutePath}; result=${report.optString("result")}")
            if (::scenario.isInitialized) scenario.close()
        }
        failure?.let { throw it }
    }

    /** Remove only this song's package through its real title control, then download it again. */
    @Test(timeout = 120_000L)
    fun c_titleRemovesOwnedCacheWithoutResettingPlayback() {
        output = File(requireNotNull(context.getExternalFilesDir(null)), "music-qa/cache-remove-${System.currentTimeMillis()}")
        check(output.mkdirs() || output.isDirectory)
        report.put("source", "Android instrumentation: actual title touch and private cache")
            .put("expectedTrackID", TRACK_ID).put("fluidVisualVerified", false).put("steps", steps)
        var failure: Throwable? = null
        try {
            val repository = MusicRepository.get(context)
            val audio = repository.audioFile(TRACK_ID) ?: error("This entry requires the preceding genuine song cache")
            val ownedPackage = requireNotNull(audio.parentFile)
            report.put("initialAudioBytes", audio.length())
            scenario = ActivityScenario.launch(MainActivity::class.java)
            scenario.onActivity { activity ->
                webView = findWebView(activity.findViewById(android.R.id.content)) ?: error("Player WebView is missing")
                report.put("webViewVersion", WebView.getCurrentWebViewPackage()?.versionName)
            }
            val before = awaitState("cached-song-ready-to-remove", 20_000) {
                state(it).optString("trackID") == TRACK_ID && state(it).optString("cacheState") == "saved" &&
                    state(it).optDouble("duration") > 100.0 && it.optString("currentLyric").isNotEmpty()
            }
            checkpoint("00-before-title-removal")
            tap(TITLE)
            val after = awaitState("title-removes-complete-private-package", 10_000) {
                state(it).optString("cacheState") == "available" && !ownedPackage.exists()
            }
            assertFalse("Removed package must disappear from the private cache catalog", repository.contains(TRACK_ID))
            assertEquals(TRACK_ID, state(after).getString("trackID"))
            assertEquals(state(before).getBoolean("playing"), state(after).getBoolean("playing"))
            assertTrue("Cache deletion must never restart the song", state(after).getDouble("currentTime") >= state(before).getDouble("currentTime") - 0.15)
            if (!state(before).getBoolean("playing")) {
                assertEquals(state(before).getDouble("currentTime"), state(after).getDouble("currentTime"), 0.15)
            }
            assertEquals(before.getString("currentLyric"), after.getString("currentLyric"))
            report.put("ownedPackageRemoved", true).put("playbackIdentityAndProgressRetained", true)
            checkpoint("01-after-title-removal")
            tap(TITLE)
            awaitState("title-downloads-real-package-again", NETWORK_TIMEOUT) { state(it).optString("cacheState") == "saved" }
            val replacement = repository.audioFile(TRACK_ID) ?: error("Recache did not publish real audio")
            assertTrue("Recache must retain full media bytes", replacement.length() > 1_000_000L)
            report.put("replacementAudioBytes", replacement.length()).put("result", "PASS_TITLE_REMOVE_AND_REAL_RECACHE")
            checkpoint("02-real-cache-restored")
        } catch (error: Throwable) {
            failure = error
            report.put("result", "FAIL").put("failure", "${error.javaClass.name}: ${error.message}")
            runCatching { checkpoint("failure") }.exceptionOrNull()?.let(error::addSuppressed)
        } finally {
            File(output, "journey.json").writeText(report.toString(2))
            Log.i(TAG, "Evidence: ${output.absolutePath}; result=${report.optString("result")}")
            if (::scenario.isInitialized) scenario.close()
        }
        failure?.let { throw it }
    }

    private fun cachePackageHashes(): Map<String, String> {
        val entry = OfflineMusicCache(File(context.filesDir.canonicalFile, "music-cache-v1")).find(TRACK_ID)
            ?: error("The complete cache package is missing")
        return requireNotNull(entry.audio.parentFile).listFiles().orEmpty().sortedBy { it.name }.associate { file ->
            val digest = MessageDigest.getInstance("SHA-256")
            file.inputStream().use { input ->
                val buffer = ByteArray(16 * 1024)
                while (true) {
                    val count = input.read(buffer)
                    if (count < 0) break
                    digest.update(buffer, 0, count)
                }
            }
            file.name to digest.digest().joinToString("") { "%02x".format(it) }
        }
    }

    private fun cachedSourceEvidence(): JSONObject {
        val repository = MusicRepository.get(context)
        val audio = repository.audioFile(TRACK_ID)?.canonicalFile ?: error("Cached audio is missing")
        val resolver = GdStreamUrlResolver(GdMusicCatalog(SmartisaxNetwork.catalogClient), offlineAudio = { id ->
            repository.audioFile(id)?.let(Uri::fromFile)
        })
        val resolved = resolver.resolveDataSpec(DataSpec.Builder().setUri(GdPlaybackUri.forTrack(TRACK_ID)).build())
        assertEquals("file", resolved.uri.scheme)
        assertEquals("The actual resolver must select this complete private package", audio, File(requireNotNull(resolved.uri.path)).canonicalFile)
        return JSONObject().put("audioFileUri", Uri.fromFile(audio).toString()).put("audioBytes", audio.length())
            .put("resolverUri", resolved.uri.toString()).put("resolverSelectsCachedFile", true)
            .put("actualPlaybackSourceObserved", false)
            .put("scope", "Real resolver and cache validation; a separate resolver instance does not observe the active ExoPlayer loader")
    }

    private fun nativeSessionSnapshot(pauseTestTrack: Boolean = false): JSONObject {
        val future = AtomicReference<ListenableFuture<MediaController>>()
        instrumentation.runOnMainSync {
            val token = SessionToken(context, ComponentName(context, PlaybackService::class.java))
            future.set(MediaController.Builder(context, token).buildAsync())
        }
        val controllerFuture = requireNotNull(future.get())
        try {
            val controller = controllerFuture.get(5, TimeUnit.SECONDS)
            val snapshot = AtomicReference<JSONObject>()
            instrumentation.runOnMainSync {
                val item = controller.currentMediaItem
                val pauseRequested = pauseTestTrack && item?.mediaId == TRACK_ID
                if (pauseRequested) controller.pause()
                snapshot.set(JSONObject().put("trackID", item?.mediaId.orEmpty())
                    .put("positionMillis", controller.currentPosition).put("playing", controller.isPlaying)
                    .put("controllerLocalConfigurationUri", item?.localConfiguration?.uri?.toString() ?: JSONObject.NULL)
                    .put("actualPlaybackSourceObserved", false)
                    .put("uriScope", "Controller MediaItem URI may be absent or logical; it is not an observation of the loader DataSpec")
                    .put("pauseRequestedForTestTrack", pauseRequested))
            }
            return requireNotNull(snapshot.get())
        } finally {
            instrumentation.runOnMainSync { MediaController.releaseFuture(controllerFuture) }
        }
    }

    private fun recordNativePauseCleanup() {
        if (!::scenario.isInitialized) return
        runCatching { nativeSessionSnapshot(pauseTestTrack = true) }
            .onSuccess { report.put("nativePauseCleanup", it) }
            .onFailure { report.put("nativePauseCleanupFailure", "${it.javaClass.name}: ${it.message}") }
    }

    private fun verifyPausedOrientations() {
        val before = readState()
        assertFalse("Rotate only the paused native session", state(before).getBoolean("playing"))
        var original = ActivityInfo.SCREEN_ORIENTATION_UNSPECIFIED
        scenario.onActivity { original = it.requestedOrientation }
        report.put("originalActivityRequestedOrientation", original)
        try {
            for ((name, requested) in listOf(
                "portrait" to ActivityInfo.SCREEN_ORIENTATION_PORTRAIT,
                "landscape" to ActivityInfo.SCREEN_ORIENTATION_LANDSCAPE,
            )) {
                scenario.onActivity { it.requestedOrientation = requested }
                var previousGeometry = ""
                var stableObservations = 0
                val after = awaitState("paused-$name-layout-settled", 20_000) { snapshot ->
                    val viewport = snapshot.optJSONObject("viewport") ?: return@awaitState false
                    val native = snapshot.optJSONObject("nativeWebView") ?: return@awaitState false
                    val cssWidth = viewport.optDouble("width")
                    val cssHeight = viewport.optDouble("height")
                    val nativeWidth = native.optInt("width")
                    val nativeHeight = native.optInt("height")
                    val landscape = requested == ActivityInfo.SCREEN_ORIENTATION_LANDSCAPE
                    val matches = cssWidth > 0 && cssHeight > 0 && nativeWidth > 0 && nativeHeight > 0 &&
                        (cssWidth > cssHeight) == landscape && (nativeWidth > nativeHeight) == landscape
                    val geometry = "$cssWidth/$cssHeight/$nativeWidth/$nativeHeight"
                    stableObservations = if (matches && geometry == previousGeometry) stableObservations + 1 else 0
                    previousGeometry = geometry
                    matches && stableObservations >= 2
                }
                assertEquals(TRACK_ID, state(after).getString("trackID"))
                assertFalse(state(after).getBoolean("playing"))
                assertEquals(state(before).getDouble("currentTime"), state(after).getDouble("currentTime"), 0.15)
                assertEquals("saved", state(after).getString("cacheState"))
                assertEquals(before.getString("title"), after.getString("title"))
                assertEquals(before.getString("currentLyric"), after.getString("currentLyric"))
                assertEquals(before.getBoolean("lyricsVisible"), after.getBoolean("lyricsVisible"))
                checkpoint("cached-paused-$name")
            }
            report.put("pausedPortraitLandscapePreserved", true)
        } finally {
            scenario.onActivity { it.requestedOrientation = original }
            report.put("activityOrientationRequestRestored", true)
        }
    }

    private fun nativeGeometry(): JSONObject {
        val result = JSONObject()
        instrumentation.runOnMainSync {
            val offset = IntArray(2)
            webView.getLocationOnScreen(offset)
            result.put("x", offset[0]).put("y", offset[1]).put("width", webView.width).put("height", webView.height)
                .put("shown", webView.isShown).put("windowFocus", webView.hasWindowFocus())
        }
        return result
    }

    private fun assertPausedPresentationRetained(before: JSONObject, after: JSONObject) {
        assertEquals(TRACK_ID, state(after).getString("trackID"))
        assertFalse("Long press must not resume audio", state(after).getBoolean("playing"))
        assertEquals(state(before).getDouble("currentTime"), state(after).getDouble("currentTime"), 0.15)
        assertEquals(before.getString("title"), after.getString("title"))
        assertEquals(before.getString("currentLyric"), after.getString("currentLyric"))
        assertTrue("Long press must keep the lyric scene visible", after.getBoolean("lyricsVisible"))
    }

    private fun checkpoint(name: String) {
        val diagnostic = readState()
        diagnostic.put("step", name).put("elapsedRealtimeMillis", SystemClock.elapsedRealtime())
            .put("evidenceSurface", "Android emulator or device WebView; native Media3 playback")
            .put("fluidVisualVerified", false)
        File(output, "$name.json").writeText(diagnostic.toString(2))
        val screenshot = instrumentation.uiAutomation.takeScreenshot() ?: error("System screenshot unavailable")
        File(output, "$name.png").outputStream().use { stream ->
            check(screenshot.compress(Bitmap.CompressFormat.PNG, 100, stream))
        }
        screenshot.recycle()
        steps.put(JSONObject().put("name", name).put("state", diagnostic.optJSONObject("state")))
        Log.i(TAG, "CHECKPOINT $name ${diagnostic.optJSONObject("state")}")
    }

    private fun awaitState(label: String, timeoutMillis: Long, predicate: (JSONObject) -> Boolean): JSONObject {
        val end = SystemClock.elapsedRealtime() + timeoutMillis
        var latest: JSONObject
        do {
            latest = readState()
            if (predicate(latest)) {
                Log.i(TAG, "STEP PASS $label")
                return latest
            }
            SystemClock.sleep(200)
        } while (SystemClock.elapsedRealtime() < end)
        throw AssertionError("$label timed out after ${timeoutMillis}ms: $latest")
    }

    private fun readState(): JSONObject = evaluateObject("""
        (() => {
          if (typeof window.smartisaxDiagnostics !== 'function') return {ready:false};
          const lyrics=document.getElementById('lyrics'), scene=lyrics.querySelector('.music-lyric-scene');
          const current=scene?.querySelector('[aria-label]'), image=document.querySelector('#disc .is-current img');
          const style=getComputedStyle(lyrics), bounds=lyrics.getBoundingClientRect();
          const glyph=current?.querySelector('.music-lyric-glyph'), glyphStyle=getComputedStyle(glyph || current || lyrics);
          return {ready:true,state:window.smartisaxDiagnostics(),title:document.getElementById('title-ink').textContent,
            artist:document.getElementById('artist').textContent,status:document.getElementById('status').textContent,
            currentLyric:current?.getAttribute('aria-label') || '',lyricStage:lyrics.dataset.lyricStage || '',
            lyricsVisible:!!scene && style.display!=='none' && style.visibility!=='hidden' && Number(style.opacity)>0 && bounds.width>0,
            artworkDecoded:!!image && image.complete && image.naturalWidth>0,
            results:Array.from(document.querySelectorAll('#results button')).map(b=>b.getAttribute('aria-label') || ''),
            viewport:{width:innerWidth,height:innerHeight,dpr:devicePixelRatio},
            lyricComputedStyle:{fontFamily:glyphStyle.fontFamily,fontSize:glyphStyle.fontSize,lineHeight:glyphStyle.lineHeight,
              padding:glyphStyle.padding,margin:glyphStyle.margin},
            secureContext:isSecureContext,userAgent:navigator.userAgent,fontsReady:document.fonts.status,
            moon:{surface:document.getElementById('moon').dataset.surface,hold:document.getElementById('moon').dataset.holdState}};
        })()
    """.trimIndent()).apply { put("nativeWebView", nativeGeometry()) }

    private fun evaluateObject(expression: String): JSONObject {
        val result = AtomicReference<String>()
        val completed = CountDownLatch(1)
        instrumentation.runOnMainSync {
            webView.evaluateJavascript("JSON.stringify($expression)") { value -> result.set(value); completed.countDown() }
        }
        check(completed.await(5, TimeUnit.SECONDS)) { "WebView JavaScript callback timed out" }
        val raw = JSONTokener(result.get() ?: "null").nextValue()
        check(raw is String) { "Unexpected JavaScript result: $raw" }
        return JSONObject(raw)
    }

    private fun tap(element: String) = touch(hitPoint(element), 70L)
    private fun hold(element: String) = touch(hitPoint(element), 700L)

    private fun hitPoint(element: String): JSONObject = evaluateObject("""
        (() => {
          const element=$element;
          if (!element) throw new Error('Requested control is absent');
          const r=element.getBoundingClientRect(),left=Math.max(12,r.left),right=Math.min(innerWidth-12,r.right),
            top=Math.max(12,r.top),bottom=Math.min(innerHeight-12,r.bottom);
          for(const fy of [.5,.25,.75,.1,.9]) for(const fx of [.5,.25,.75,.1,.9]) {
            const x=left+(right-left)*fx,y=top+(bottom-top)*fy,hit=document.elementFromPoint(x,y);
            if(hit && (hit===element || element.contains(hit))) return {x,y,width:innerWidth,height:innerHeight};
          }
          throw new Error('Control has no visible Android touch target');
        })()
    """.trimIndent())

    private fun touch(point: JSONObject, holdMillis: Long) {
        val mapped = screenPoint(point.getDouble("x"), point.getDouble("y"), point.getDouble("width"), point.getDouble("height"))
        val down = SystemClock.uptimeMillis()
        inject(MotionEvent.ACTION_DOWN, down, mapped)
        SystemClock.sleep(holdMillis)
        inject(MotionEvent.ACTION_UP, down, mapped)
    }

    private fun dragMoonTo(seconds: Double) {
        var lastPausedTime = Double.NaN
        var stablePausedObservations = 0
        awaitState("paused-clock-settled-before-drag", 5_000) { snapshot ->
            val playback = state(snapshot)
            val time = playback.optDouble("currentTime")
            val paused = playback.optString("trackID") == TRACK_ID && !playback.optBoolean("playing")
            stablePausedObservations = if (paused && abs(time - lastPausedTime) <= 0.001) stablePausedObservations + 1 else 0
            lastPausedTime = time
            paused && stablePausedObservations >= 2
        }
        val nativeBeforeTouch = nativeSessionSnapshot()
        assertFalse("Native controller must be paused before calculating the drag", nativeBeforeTouch.getBoolean("playing"))
        report.put("nativeControllerBeforeSeekTouch", nativeBeforeTouch)
        val route = evaluateObject("""
            (() => {
              const state=window.smartisaxDiagnostics(),g=state.renderer.geometry,element=document.getElementById('moon-control');
              const delta=($seconds-state.currentTime)/state.duration*Math.PI*2;
              const margin=48;
              for(const ratio of [.35,.45,.55,.65,.75,.85]) {
                const radius=g.r*ratio;
                for(let start=-Math.PI;start<Math.PI;start+=.025) {
                  const points=Array.from({length:33},(_,i)=>({x:g.centerX+Math.cos(start+delta*i/32)*radius,y:g.centerY+Math.sin(start+delta*i/32)*radius}));
                  if(!points.every(p=>p.x>margin && p.x<innerWidth-margin && p.y>margin && p.y<innerHeight-margin)) continue;
                  const hit=document.elementFromPoint(points[0].x,points[0].y);
                  if(hit && (hit===element || element.contains(hit))) return {points,width:innerWidth,height:innerHeight,delta,marginCssPx:margin,
                    sourceTime:state.currentTime,sourceDuration:state.duration,sourceGeometry:{...g}};
                }
              }
              return {error:'No circular touch arc reaches target '+$seconds+'s from '+state.currentTime+'s with '+margin+' CSSpx edge margin at '+innerWidth+'x'+innerHeight+'; delta='+delta,marginCssPx:margin};
            })()
        """.trimIndent())
        check(!route.has("error")) { route.getString("error") }
        val points = route.getJSONArray("points")
        val down = SystemClock.uptimeMillis()
        for (index in 0 until points.length()) {
            val point = points.getJSONObject(index)
            inject(if (index == 0) MotionEvent.ACTION_DOWN else MotionEvent.ACTION_MOVE, down,
                screenPoint(point.getDouble("x"), point.getDouble("y"), route.getDouble("width"), route.getDouble("height")))
            SystemClock.sleep(12)
        }
        val last = points.getJSONObject(points.length() - 1)
        inject(MotionEvent.ACTION_UP, down,
            screenPoint(last.getDouble("x"), last.getDouble("y"), route.getDouble("width"), route.getDouble("height")))
        report.put("seekTouchRoute", route)
    }

    private fun screenPoint(x: Double, y: Double, cssWidth: Double, cssHeight: Double): Pair<Float, Float> {
        var result = 0f to 0f
        instrumentation.runOnMainSync {
            val offset = IntArray(2)
            webView.getLocationOnScreen(offset)
            result = (offset[0] + x * webView.width / cssWidth).toFloat() to
                (offset[1] + y * webView.height / cssHeight).toFloat()
        }
        return result
    }

    private fun inject(action: Int, downTime: Long, point: Pair<Float, Float>) {
        // The short obtain overload supplies size=1, which means a maximum-area contact and
        // triggers Smartisan's PressGestureDetector. Model an ordinary small finger contact.
        val pointer = MotionEvent.PointerProperties().apply {
            id = 0
            toolType = MotionEvent.TOOL_TYPE_FINGER
        }
        val coordinates = MotionEvent.PointerCoords().apply {
            x = point.first
            y = point.second
            pressure = if (action == MotionEvent.ACTION_UP || action == MotionEvent.ACTION_CANCEL) 0f else 1f
            size = 0.01f
            touchMajor = 8f
            touchMinor = 8f
            toolMajor = 8f
            toolMinor = 8f
        }
        val event = MotionEvent.obtain(
            downTime, SystemClock.uptimeMillis(), action, 1, arrayOf(pointer), arrayOf(coordinates),
            0, 0, 1f, 1f, 0, 0, InputDevice.SOURCE_TOUCHSCREEN, 0,
        )
        if (action != MotionEvent.ACTION_MOVE) {
            val inputs = report.optJSONArray("nativeTouchEvents") ?: JSONArray().also { report.put("nativeTouchEvents", it) }
            inputs.put(JSONObject().put("action", MotionEvent.actionToString(action))
                .put("downTime", event.downTime).put("eventTime", event.eventTime)
                .put("x", event.x).put("y", event.y).put("source", event.source)
                .put("toolType", event.getToolType(0)).put("size", event.size).put("pressure", event.pressure)
                .put("touchMajorPhysicalPx", event.touchMajor).put("touchMinorPhysicalPx", event.touchMinor))
        }
        try { assertTrue("Android rejected touch action $action", instrumentation.uiAutomation.injectInputEvent(event, true)) }
        finally { event.recycle() }
    }

    private fun findWebView(view: View): WebView? {
        if (view is WebView) return view
        if (view is ViewGroup) for (index in 0 until view.childCount) {
            findWebView(view.getChildAt(index))?.let { return it }
        }
        return null
    }

    private fun state(snapshot: JSONObject): JSONObject = snapshot.optJSONObject("state") ?: JSONObject()

    private companion object {
        const val TAG = "SmartisaxMusicJourney"
        const val TRACK_ID = "2143283731"
        const val LYRIC_TIME = 55.10
        const val NETWORK_TIMEOUT = 60_000L
        const val MOON = "document.getElementById('moon-control')"
        const val TITLE = "document.getElementById('title')"
    }
}
