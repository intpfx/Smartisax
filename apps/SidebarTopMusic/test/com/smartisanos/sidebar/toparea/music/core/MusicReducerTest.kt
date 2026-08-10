package com.smartisanos.sidebar.toparea.music.core

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class MusicReducerTest {
    private val track = MusicSessionSnapshot(
        sourceId = "session-1",
        packageName = "com.smartisanos.music",
        title = "去见你",
        artist = "房东的猫",
        durationMs = 256_000L,
        positionMs = 128_000L,
        updatedElapsedRealtimeMs = 1_000L,
        isPlaying = true,
    )

    @Test
    fun attachVisibilityAndDetachAreExplicitLifecycleTransitions() {
        var state = MusicUiState()
        state = reduceMusicState(state, MusicEvent.Attached)
        state = reduceMusicState(state, MusicEvent.VisibilityChanged(true))
        assertTrue(state.attached)
        assertTrue(state.visible)

        state = reduceMusicState(state, MusicEvent.Detached)
        assertEquals(MusicUiState(), state)
    }

    @Test
    fun changingTrackClearsStaleLyrics() {
        var state = MusicUiState(snapshot = track)
        state = reduceMusicState(
            state,
            MusicEvent.LyricsChanged(trackId(track), listOf(TimedLyricLine(0, "旧歌词"))),
        )
        assertEquals(1, state.lyrics.size)

        state = reduceMusicState(state, MusicEvent.SessionChanged(track.copy(title = "下一首")))
        assertTrue(state.lyrics.isEmpty())
        assertEquals(null, state.lyricsTrackId)
    }

    @Test
    fun lateLyricsFromReplacedTrackAreRejected() {
        val next = track.copy(title = "下一首")
        val state = reduceMusicState(
            MusicUiState(snapshot = next),
            MusicEvent.LyricsChanged(trackId(track), listOf(TimedLyricLine(0, "过期"))),
        )
        assertTrue(state.lyrics.isEmpty())
        assertFalse(state.lyricsTrackId == trackId(track))
    }
}
