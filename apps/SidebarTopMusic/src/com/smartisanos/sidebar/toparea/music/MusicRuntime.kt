package com.smartisanos.sidebar.toparea.music

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.graphics.Bitmap
import android.media.AudioManager
import android.media.MediaMetadata
import android.media.session.MediaController
import android.media.session.MediaSessionManager
import android.media.session.PlaybackState
import android.os.Handler
import android.os.SystemClock
import android.view.KeyEvent
import com.smartisanos.sidebar.toparea.music.core.MusicCapabilities
import com.smartisanos.sidebar.toparea.music.core.MusicSessionSnapshot
import com.smartisanos.sidebar.toparea.music.core.mergeCompatibleSession
import com.smartisanos.sidebar.toparea.music.core.selectPrimarySession

internal class MusicRuntime(
    context: Context,
    private val mainHandler: Handler,
    private val sessionCallback: SidebarMusicSessionCallback,
) : SidebarMusicRuntime {
    private val appContext = context.applicationContext
    private val sessionManager = appContext.getSystemService(MediaSessionManager::class.java)
    private val audioManager = appContext.getSystemService(Context.AUDIO_SERVICE) as AudioManager
    private val smartisanBridge = SmartisanMusicBridge(appContext, mainHandler) { snapshot, artwork ->
        onBinderSnapshot(snapshot, artwork)
    }
    private var selectedController: MediaController? = null
    private var fallbackSnapshot: MusicSessionSnapshot? = null
    private var fallbackArtwork: Bitmap? = null
    private var started = false

    private val activeSessionsListener = MediaSessionManager.OnActiveSessionsChangedListener { controllers ->
        refresh(controllers.orEmpty())
    }

    private val controllerCallback = object : MediaController.Callback() {
        override fun onPlaybackStateChanged(state: PlaybackState?) = refreshActiveSessions()
        override fun onMetadataChanged(metadata: MediaMetadata?) = refreshActiveSessions()
        override fun onSessionDestroyed() = refreshActiveSessions()
    }

    private val smartisanReceiver = object : BroadcastReceiver() {
        override fun onReceive(context: Context?, intent: Intent?) {
            if (intent == null) return
            fallbackSnapshot = mergeSmartisanBroadcast(fallbackSnapshot, intent)
            smartisanBridge.refresh()
            refreshActiveSessions()
        }
    }

    override fun start() {
        if (started) return
        started = true
        runCatching {
            sessionManager.addOnActiveSessionsChangedListener(activeSessionsListener, null, mainHandler)
        }
        val filter = IntentFilter().apply {
            addAction(ACTION_META_CHANGED)
            addAction(ACTION_PLAY_STATE_CHANGED)
            addAction(ACTION_ALBUM_ART_LOADED)
        }
        runCatching {
            @Suppress("DEPRECATION")
            appContext.registerReceiver(
                smartisanReceiver,
                filter,
                SMARTISAN_MUSIC_PERMISSION,
                mainHandler,
            )
        }
        smartisanBridge.start()
        refreshActiveSessions()
    }

    override fun stop() {
        if (!started) return
        started = false
        runCatching { sessionManager.removeOnActiveSessionsChangedListener(activeSessionsListener) }
        runCatching { appContext.unregisterReceiver(smartisanReceiver) }
        smartisanBridge.stop()
        replaceSelectedController(null)
        sessionCallback.onSessionChanged(null, null)
    }

    override fun close() {
        stop()
        smartisanBridge.close()
    }

    override fun previous() {
        val controller = selectedController
        if (controller != null) {
            controller.transportControls.skipToPrevious()
        } else if (!smartisanBridge.previous()) {
            dispatchMediaKey(KeyEvent.KEYCODE_MEDIA_PREVIOUS)
        }
    }

    override fun playPause() {
        val controller = selectedController
        if (controller != null) {
            if (controller.playbackState?.state == PlaybackState.STATE_PLAYING) {
                controller.transportControls.pause()
            } else {
                controller.transportControls.play()
            }
        } else {
            if (!smartisanBridge.playPause(fallbackSnapshot?.isPlaying == true)) {
                dispatchMediaKey(KeyEvent.KEYCODE_MEDIA_PLAY_PAUSE)
            }
        }
    }

    override fun next() {
        val controller = selectedController
        if (controller != null) {
            controller.transportControls.skipToNext()
        } else if (!smartisanBridge.next()) {
            dispatchMediaKey(KeyEvent.KEYCODE_MEDIA_NEXT)
        }
    }

    override fun seekTo(positionMs: Long) {
        val target = positionMs.coerceAtLeast(0L)
        val controller = selectedController
        if (controller?.packageName == SMARTISAN_MUSIC_PACKAGE && smartisanBridge.seekTo(target)) {
            return
        }
        if (controller != null) {
            controller.transportControls.seekTo(target)
        } else {
            smartisanBridge.seekTo(target)
        }
    }

    private fun onBinderSnapshot(snapshot: MusicSessionSnapshot?, artwork: Bitmap?) {
        fallbackSnapshot = snapshot
        fallbackArtwork = artwork?.takeIf { snapshot?.hasMetadata == true }
        refreshActiveSessions()
    }

    private fun refreshActiveSessions() {
        if (!started) return
        val controllers = runCatching { sessionManager.getActiveSessions(null) }.getOrElse { emptyList() }
        refresh(controllers)
    }

    private fun refresh(controllers: List<MediaController>) {
        if (!started) return
        val pairs = controllers.map { it to it.toSnapshot() }
        val selectedSnapshot = selectPrimarySession(pairs.map { it.second })
        val controller = pairs.firstOrNull { it.second.sourceId == selectedSnapshot?.sourceId }?.first
        replaceSelectedController(controller)
        if (selectedSnapshot != null && controller != null) {
            val mergedSnapshot = mergeCompatibleSession(selectedSnapshot, fallbackSnapshot)
            val selectedArtwork = artwork(controller.metadata)
                ?: fallbackArtwork.takeIf { fallback ->
                    fallback != null && mergedSnapshot !== selectedSnapshot
                }
            sessionCallback.onSessionChanged(mergedSnapshot, selectedArtwork)
        } else {
            sessionCallback.onSessionChanged(
                fallbackSnapshot?.takeIf { snapshot -> snapshot.hasMetadata },
                fallbackArtwork,
            )
        }
    }

    private fun replaceSelectedController(controller: MediaController?) {
        if (selectedController?.sessionToken == controller?.sessionToken) return
        selectedController?.unregisterCallback(controllerCallback)
        selectedController = controller
        controller?.registerCallback(controllerCallback, mainHandler)
    }

    private fun MediaController.toSnapshot(): MusicSessionSnapshot {
        val metadata = metadata
        val state = playbackState
        val actions = state?.actions ?: 0L
        val title = metadata.string(MediaMetadata.METADATA_KEY_TITLE)
            .ifBlank { metadata?.description?.title?.toString().orEmpty() }
        val artist = metadata.string(MediaMetadata.METADATA_KEY_ARTIST)
            .ifBlank { metadata.string(MediaMetadata.METADATA_KEY_ALBUM_ARTIST) }
            .ifBlank { metadata?.description?.subtitle?.toString().orEmpty() }
        return MusicSessionSnapshot(
            sourceId = sessionToken.toString(),
            packageName = packageName,
            title = title,
            artist = artist,
            album = metadata.string(MediaMetadata.METADATA_KEY_ALBUM),
            durationMs = (metadata?.getLong(MediaMetadata.METADATA_KEY_DURATION) ?: 0L).coerceAtLeast(0L),
            positionMs = (state?.position ?: 0L).coerceAtLeast(0L),
            updatedElapsedRealtimeMs = state?.lastPositionUpdateTime ?: SystemClock.elapsedRealtime(),
            lastActivityElapsedRealtimeMs = state?.lastPositionUpdateTime ?: 0L,
            isPlaying = state?.state == PlaybackState.STATE_PLAYING,
            capabilities = MusicCapabilities(
                canPrevious = actions has PlaybackState.ACTION_SKIP_TO_PREVIOUS,
                canPlayPause = actions hasAny (
                    PlaybackState.ACTION_PLAY or PlaybackState.ACTION_PAUSE or PlaybackState.ACTION_PLAY_PAUSE
                ),
                canNext = actions has PlaybackState.ACTION_SKIP_TO_NEXT,
                canSeek = actions has PlaybackState.ACTION_SEEK_TO,
            ),
        )
    }

    private fun mergeSmartisanBroadcast(
        previous: MusicSessionSnapshot?,
        intent: Intent,
    ): MusicSessionSnapshot {
        val title = intent.firstString("track", "title", "trackName") ?: previous?.title.orEmpty()
        val artist = intent.firstString("artist", "albumArtist") ?: previous?.artist.orEmpty()
        val album = intent.firstString("album", "albumName") ?: previous?.album.orEmpty()
        val now = SystemClock.elapsedRealtime()
        val updatedAt = intent.firstLong("timestamp") ?: now
        val playing = intent.firstBoolean("playing", "isPlaying")
            ?: if (intent.action == ACTION_PLAY_STATE_CHANGED) false else previous?.isPlaying
            ?: false
        return MusicSessionSnapshot(
            sourceId = SMARTISAN_MUSIC_PACKAGE,
            packageName = SMARTISAN_MUSIC_PACKAGE,
            title = title,
            artist = artist,
            album = album,
            durationMs = intent.firstLong("duration", "durationMs") ?: previous?.durationMs ?: 0L,
            positionMs = intent.firstLong("position", "positionMs") ?: previous?.positionMs ?: 0L,
            updatedElapsedRealtimeMs = updatedAt,
            lastActivityElapsedRealtimeMs = now,
            isPlaying = playing,
            capabilities = MusicCapabilities(
                canPrevious = true,
                canPlayPause = true,
                canNext = true,
                canSeek = false,
            ),
        )
    }

    private fun dispatchMediaKey(keyCode: Int) {
        audioManager.dispatchMediaKeyEvent(KeyEvent(KeyEvent.ACTION_DOWN, keyCode))
        audioManager.dispatchMediaKeyEvent(KeyEvent(KeyEvent.ACTION_UP, keyCode))
    }

    private fun MediaMetadata?.string(key: String): String = this?.getString(key).orEmpty().trim()

    private infix fun Long.has(action: Long): Boolean = this and action != 0L
    private infix fun Long.hasAny(actions: Long): Boolean = this and actions != 0L

    private fun Intent.firstString(vararg keys: String): String? = keys.firstNotNullOfOrNull { key ->
        getStringExtra(key)?.trim()?.takeIf { value -> value.isNotEmpty() }
    }

    private fun Intent.firstBoolean(vararg keys: String): Boolean? = keys.firstNotNullOfOrNull { key ->
        if (hasExtra(key)) getBooleanExtra(key, false) else null
    }

    private fun Intent.firstLong(vararg keys: String): Long? = keys.firstNotNullOfOrNull { key ->
        if (hasExtra(key)) getLongExtra(key, 0L).coerceAtLeast(0L) else null
    }

    @Suppress("DEPRECATION")
    private fun artwork(metadata: MediaMetadata?): Bitmap? =
        metadata?.getBitmap(MediaMetadata.METADATA_KEY_ALBUM_ART)
            ?: metadata?.getBitmap(MediaMetadata.METADATA_KEY_ART)
            ?: metadata?.getBitmap(MediaMetadata.METADATA_KEY_DISPLAY_ICON)

    companion object {
        private const val SMARTISAN_MUSIC_PACKAGE = "com.smartisanos.music"
        private const val SMARTISAN_MUSIC_PERMISSION = "com.smartisanos.music.permission"
        private const val ACTION_META_CHANGED = "com.smartisanos.music.metachanged"
        private const val ACTION_PLAY_STATE_CHANGED = "com.smartisanos.music.playstatechanged"
        private const val ACTION_ALBUM_ART_LOADED = "com.smartisanos.music.album_art_loaded"
    }
}
