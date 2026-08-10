package com.smartisanos.sidebar.toparea.music.core

data class MusicCapabilities(
    val canPrevious: Boolean = false,
    val canPlayPause: Boolean = false,
    val canNext: Boolean = false,
    val canSeek: Boolean = false,
)

data class MusicSessionSnapshot(
    val sourceId: String,
    val packageName: String,
    val title: String,
    val artist: String,
    val album: String = "",
    val durationMs: Long = 0L,
    val positionMs: Long = 0L,
    val updatedElapsedRealtimeMs: Long = 0L,
    val lastActivityElapsedRealtimeMs: Long = 0L,
    val isPlaying: Boolean = false,
    val capabilities: MusicCapabilities = MusicCapabilities(),
) {
    val hasMetadata: Boolean
        get() = title.isNotBlank() || artist.isNotBlank()
}

data class TimedLyricLine(
    val startMs: Long,
    val text: String,
)

data class MusicUiState(
    val attached: Boolean = false,
    val visible: Boolean = false,
    val snapshot: MusicSessionSnapshot? = null,
    val lyrics: List<TimedLyricLine> = emptyList(),
    val lyricsTrackId: String? = null,
    val nowElapsedRealtimeMs: Long = 0L,
)

sealed interface MusicEvent {
    data object Attached : MusicEvent
    data object Detached : MusicEvent
    data class VisibilityChanged(val visible: Boolean) : MusicEvent
    data class SessionChanged(val snapshot: MusicSessionSnapshot?) : MusicEvent
    data class LyricsChanged(
        val trackId: String,
        val lyrics: List<TimedLyricLine>,
    ) : MusicEvent
    data class ClockTick(val elapsedRealtimeMs: Long) : MusicEvent
}

fun trackId(snapshot: MusicSessionSnapshot): String =
    listOf(snapshot.packageName, snapshot.title, snapshot.artist, snapshot.album).joinToString("\u0000")

fun reduceMusicState(state: MusicUiState, event: MusicEvent): MusicUiState = when (event) {
    MusicEvent.Attached -> state.copy(attached = true)
    MusicEvent.Detached -> MusicUiState()
    is MusicEvent.VisibilityChanged -> state.copy(visible = event.visible)
    is MusicEvent.ClockTick -> state.copy(nowElapsedRealtimeMs = event.elapsedRealtimeMs)
    is MusicEvent.SessionChanged -> {
        val oldTrackId = state.snapshot?.let { snapshot -> trackId(snapshot) }
        val newTrackId = event.snapshot?.let { snapshot -> trackId(snapshot) }
        if (oldTrackId == newTrackId) {
            state.copy(snapshot = event.snapshot)
        } else {
            state.copy(snapshot = event.snapshot, lyrics = emptyList(), lyricsTrackId = null)
        }
    }
    is MusicEvent.LyricsChanged -> {
        val currentTrackId = state.snapshot?.let { snapshot -> trackId(snapshot) }
        if (event.trackId == currentTrackId) {
            state.copy(lyrics = event.lyrics, lyricsTrackId = event.trackId)
        } else {
            state
        }
    }
}
