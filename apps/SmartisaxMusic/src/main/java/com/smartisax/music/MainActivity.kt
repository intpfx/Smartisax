package com.smartisax.music

import android.content.ComponentName
import android.os.Bundle
import android.view.ViewGroup
import androidx.appcompat.app.AppCompatActivity
import androidx.activity.OnBackPressedCallback
import androidx.core.content.ContextCompat
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.WindowInsetsControllerCompat
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.lifecycleScope
import androidx.lifecycle.repeatOnLifecycle
import androidx.media3.common.C
import androidx.media3.common.MediaItem
import androidx.media3.common.PlaybackException
import androidx.media3.common.Player
import androidx.media3.session.MediaController
import androidx.media3.session.SessionToken
import com.google.common.util.concurrent.ListenableFuture
import com.smartisax.music.catalog.CatalogTrack
import com.smartisax.music.catalog.MusicRepository
import com.smartisax.music.core.SynchronizedLyricLine
import com.smartisax.music.core.SynchronizedLyrics
import com.smartisax.music.playback.OnlinePlaybackSelection
import com.smartisax.music.playback.PlaybackMediaItemFactory
import com.smartisax.music.playback.PlaybackService
import com.smartisax.music.ui.MusicWebView
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Job
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import org.json.JSONArray
import org.json.JSONObject

/** The page is a presentation client; MediaSessionService exclusively owns playback. */
class MainActivity : AppCompatActivity() {
    private lateinit var page: MusicWebView
    private val repository by lazy { MusicRepository.get(this) }
    private var controllerFuture: ListenableFuture<MediaController>? = null
    private var controller: MediaController? = null
    private var currentTrack: CatalogTrack? = null
    private var lyrics: List<SynchronizedLyricLine> = emptyList()
    private var artwork = ""
    private var artworkTrackId = ""
    private var artworkSource: String? = null
    private var cachedIds: Set<String> = emptySet()
    private var cachedArtwork: Map<String, String> = emptyMap()
    private var query = ""
    private var results: List<CatalogTrack> = emptyList()
    private var message = ""
    private var searching = false
    private var loading = false
    private var visible = false
    private var searchOpen = false
    private var surface = "fluid"
    private var cacheState = "available"
    private var cacheProgress = 0.0
    private var searchJob: Job? = null
    private var selectionJob: Job? = null
    private var cacheJob: Job? = null
    private var searchGeneration = 0L
    private var selectionGeneration = 0L
    private var cacheGeneration = 0L

    private val playerListener = object : Player.Listener {
        override fun onMediaItemTransition(mediaItem: MediaItem?, reason: Int) {
            mediaItem?.let(::restoreNowPlaying)
        }
        override fun onEvents(player: Player, events: Player.Events) {
            if (player.playbackState == Player.STATE_READY) loading = false
            render()
        }
        override fun onPlayerError(error: PlaybackException) {
            loading = false
            message = "暂时无法播放，轻触月面重试"
            render()
        }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        surface = savedInstanceState?.getString("surface") ?: "fluid"
        WindowCompat.setDecorFitsSystemWindows(window, false)
        WindowInsetsControllerCompat(window, window.decorView).apply {
            hide(WindowInsetsCompat.Type.systemBars())
            systemBarsBehavior = WindowInsetsControllerCompat.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE
        }
        createPage()
        onBackPressedDispatcher.addCallback(this, object : OnBackPressedCallback(true) {
            override fun handleOnBackPressed() {
                if (searchOpen) {
                    searchOpen = false
                    page.evaluateJavascript("window.smartisaxCloseSearch && window.smartisaxCloseSearch()", null)
                } else {
                    isEnabled = false
                    onBackPressedDispatcher.onBackPressed()
                    isEnabled = true
                }
            }
        })
        lifecycleScope.launch {
            repeatOnLifecycle(Lifecycle.State.STARTED) {
                while (true) {
                    render()
                    delay(100)
                }
            }
        }
    }

    private fun createPage() {
        page = MusicWebView(this, ::handleCommand)
        page.onReady = ::render
        val currentPage = page
        page.onRendererGone = rendererGone@{
            if (page !== currentPage) return@rendererGone
            // The crashed renderer owns no audio. Replace only its presentation client.
            (page.parent as? ViewGroup)?.removeView(page)
            page.destroy()
            createPage()
        }
        if (artworkTrackId.isNotEmpty()) artwork = page.registerArtwork(artworkTrackId, artworkSource)
        setContentView(page)
        if (visible) page.onResume()
    }

    override fun onStart() {
        super.onStart()
        visible = true
        searching = false
        page.onResume()
        connectController()
        render()
    }

    override fun onStop() {
        visible = false
        searchGeneration++
        selectionGeneration++
        searchJob?.cancel()
        selectionJob?.cancel()
        cacheGeneration++
        cacheJob?.cancel()
        searching = false
        render()
        page.onPause()
        controller?.removeListener(playerListener)
        controller = null
        controllerFuture?.let(MediaController::releaseFuture)
        controllerFuture = null
        super.onStop()
    }

    override fun onSaveInstanceState(outState: Bundle) {
        outState.putString("surface", surface)
        super.onSaveInstanceState(outState)
    }

    override fun onDestroy() {
        (page.parent as? ViewGroup)?.removeView(page)
        page.destroy()
        super.onDestroy()
    }

    private fun handleCommand(command: JSONObject) {
        val action = command.optString("action")
        val currentId = currentTrack?.id.orEmpty()
        val commandId = command.optString("trackID")
        when (action) {
            "ready" -> render()
            "query" -> {
                query = command.optString("query").take(160)
                searchGeneration++
                searchJob?.cancel()
                searching = false
                results = emptyList()
                message = ""
            }
            "search" -> startSearch(command.optString("query").take(160))
            "select" -> results.firstOrNull { it.id == command.optString("id") }?.let(::selectTrack)
            "search-visibility" -> {
                searchOpen = command.optBoolean("open")
                if (searchOpen) startSearch(query)
            }
            "surface" -> if (commandId == currentId && artworkTrackId == currentId && artwork.isNotEmpty()) {
                surface = if (command.optString("surface") == "artwork") "artwork" else "fluid"
            }
            "toggle" -> if (commandId == currentId && currentId.isNotEmpty()) controller?.let { player ->
                message = ""
                if (player.playWhenReady && player.playbackState != Player.STATE_ENDED) player.pause()
                else {
                    if (player.playbackState == Player.STATE_IDLE) player.prepare()
                    if (player.playbackState == Player.STATE_ENDED) player.seekTo(0)
                    player.play()
                }
            }
            "seek" -> if (commandId == currentId) {
                val seconds = command.optDouble("seconds", Double.NaN)
                controller?.let { player ->
                    if (seconds.isFinite() && player.duration > 0 && player.duration != C.TIME_UNSET) {
                        player.seekTo((seconds * 1000).toLong().coerceIn(0, player.duration))
                    }
                }
            }
            "cache" -> if (commandId == currentId) toggleCache()
        }
        render()
    }

    private fun connectController() {
        if (controllerFuture != null) return
        val token = SessionToken(this, ComponentName(this, PlaybackService::class.java))
        controllerFuture = MediaController.Builder(this, token).buildAsync().also { future ->
            future.addListener({
                runCatching { future.get() }.onSuccess { connected ->
                    if (controllerFuture !== future || !visible) {
                        MediaController.releaseFuture(future)
                        return@onSuccess
                    }
                    controller = connected
                    connected.addListener(playerListener)
                    connected.currentMediaItem?.let(::restoreNowPlaying)
                    render()
                }.onFailure {
                    if (controllerFuture === future) {
                        MediaController.releaseFuture(future)
                        controllerFuture = null
                        message = "播放器连接失败，请重新打开"
                        render()
                    }
                }
            }, ContextCompat.getMainExecutor(this))
        }
    }

    private fun startSearch(nextQuery: String) {
        query = nextQuery
        val generation = ++searchGeneration
        searchJob?.cancel()
        searching = true
        message = ""
        searchJob = lifecycleScope.launch {
            try {
                if (nextQuery.isNotBlank()) delay(250)
                val found = repository.search(nextQuery)
                if (generation == searchGeneration) {
                    results = found
                    refreshCachedPresentation()
                    if (found.isEmpty() && nextQuery.isNotBlank()) message = "未找到歌曲"
                }
            } catch (cancelled: CancellationException) { throw cancelled
            } catch (_: Exception) {
                if (generation == searchGeneration) {
                    results = emptyList()
                    message = "网络暂不可用"
                }
            } finally {
                if (generation == searchGeneration) {
                    searching = false
                    render()
                }
            }
        }
    }

    private fun selectTrack(track: CatalogTrack) {
        val player = controller ?: return
        cacheGeneration++
        cacheJob?.cancel()
        message = ""
        loading = true
        searchOpen = false
        // Stop the old item immediately. Metadata completion never restarts this new item.
        val selection = OnlinePlaybackSelection(track.id, track.name, track.artists, track.album,
            track.pictureId, track.lyricId, null)
        player.setMediaItem(PlaybackMediaItemFactory.create(selection))
        player.prepare()
        player.play()
    }

    private fun restoreNowPlaying(item: MediaItem) {
        val metadata = item.mediaMetadata
        val track = CatalogTrack(item.mediaId, metadata.title?.toString().orEmpty(),
            metadata.extras?.getStringArrayList(PlaybackMediaItemFactory.METADATA_ARTISTS)
                ?: listOf(metadata.artist?.toString().orEmpty()), metadata.albumTitle?.toString().orEmpty(),
            metadata.extras?.getString(PlaybackMediaItemFactory.METADATA_PICTURE_ID) ?: item.mediaId,
            metadata.extras?.getString(PlaybackMediaItemFactory.METADATA_LYRIC_ID) ?: item.mediaId)
        currentTrack = track
        lyrics = emptyList()
        cacheState = if (repository.contains(track.id)) "saved" else "available"
        cacheProgress = if (cacheState == "saved") 1.0 else 0.0
        val generation = ++selectionGeneration
        selectionJob?.cancel()
        selectionJob = lifecycleScope.launch {
            try {
                val resolved = repository.resolve(track)
                if (generation != selectionGeneration || currentTrack?.id != track.id) return@launch
                artworkSource = resolved.selection.artworkUrl
                artwork = page.registerArtwork(track.id, artworkSource)
                artworkTrackId = track.id
                lyrics = resolved.lyrics?.let { SynchronizedLyrics.parse(it.original, it.translated) } ?: emptyList()
                render()
            } catch (cancelled: CancellationException) { throw cancelled
            } catch (_: Exception) {
                if (generation == selectionGeneration) {
                    artworkSource = null
                    artwork = ""
                    artworkTrackId = track.id
                    render()
                }
            }
        }
        render()
    }

    private fun toggleCache() {
        val track = currentTrack ?: return
        if (cacheJob?.isActive == true) {
            cacheGeneration++
            cacheJob?.cancel()
            cacheJob = null
            cacheState = if (repository.contains(track.id)) "saved" else "available"
            cacheProgress = if (cacheState == "saved") 1.0 else 0.0
            return
        }
        val generation = ++cacheGeneration
        val removing = repository.contains(track.id)
        cacheState = if (removing) "removing" else "saving"
        cacheProgress = if (removing) 1.0 else 0.0
        message = ""
        cacheJob = lifecycleScope.launch {
            try {
                if (removing) repository.remove(track.id)
                else repository.cache(track) { fraction ->
                    runOnUiThread {
                        if (generation == cacheGeneration && currentTrack?.id == track.id) {
                            cacheProgress = fraction
                            render()
                        }
                    }
                }
            } catch (cancelled: CancellationException) { throw cancelled
            } catch (_: Exception) {
                if (generation == cacheGeneration && currentTrack?.id == track.id) message = if (removing) "清理失败，请重试" else "缓存未完成，点歌名重试"
            } finally {
                if (generation == cacheGeneration && currentTrack?.id == track.id) {
                    cacheState = if (repository.contains(track.id)) "saved" else "available"
                    cacheProgress = if (cacheState == "saved") 1.0 else 0.0
                    refreshCachedPresentation()
                    if (removing && cacheState == "available") {
                        selectionJob?.cancel()
                        val resolveGeneration = ++selectionGeneration
                        selectionJob = lifecycleScope.launch {
                            val resolved = try { repository.resolve(track) }
                            catch (cancelled: CancellationException) { throw cancelled }
                            catch (_: Exception) { return@launch }
                            if (resolveGeneration == selectionGeneration && currentTrack?.id == track.id) {
                                artworkSource = resolved.selection.artworkUrl
                                artwork = page.registerArtwork(track.id, artworkSource)
                                artworkTrackId = track.id
                                render()
                            }
                        }
                    }
                    render()
                }
            }
        }
    }

    private suspend fun refreshCachedPresentation() {
        val records = withContext(Dispatchers.IO) {
            repository.cachedTracks().map { track ->
                track.id to repository.artworkFile(track.id)?.let { android.net.Uri.fromFile(it).toString() }
            }
        }
        cachedIds = records.map { it.first }.toSet()
        cachedArtwork = records.mapNotNull { (id, source) -> source?.let { id to page.registerArtwork(id, it) } }.toMap()
    }

    private fun render() {
        if (!::page.isInitialized) return
        val player = controller
        val track = currentTrack
        val duration = player?.duration?.takeIf { it > 0 && it != C.TIME_UNSET } ?: 0
        val position = player?.currentPosition?.coerceAtLeast(0) ?: 0
        val state = JSONObject().put("visible", visible).put("playing", player?.isPlaying == true)
            .put("loading", loading).put("trackID", track?.id.orEmpty()).put("title", track?.name.orEmpty())
            .put("artist", track?.artists?.joinToString(" / ").orEmpty()).put("album", track?.album.orEmpty())
            .put("artwork", artwork).put("artworkTrackID", artworkTrackId).put("currentTime", position / 1000.0).put("duration", duration / 1000.0)
            .put("progress", if (duration > 0) position.toDouble() / duration else 0.0)
            .put("surface", surface).put("cacheState", cacheState).put("cacheProgress", cacheProgress)
            .put("query", query).put("searching", searching).put("message", message)
            .put("results", JSONArray(results.map { result -> JSONObject()
                .put("id", result.id).put("name", result.name).put("artists", JSONArray(result.artists))
                .put("album", result.album).put("cached", result.id in cachedIds)
                .put("artwork", cachedArtwork[result.id].orEmpty()) }))
            .put("lines", JSONArray(lyrics.map { line -> JSONObject().put("time", line.timeSeconds)
                .put("text", line.text).put("translation", line.translation) }))
        page.render(state)
    }
}
