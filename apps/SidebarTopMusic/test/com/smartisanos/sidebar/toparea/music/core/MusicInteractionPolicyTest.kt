package com.smartisanos.sidebar.toparea.music.core

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class MusicInteractionPolicyTest {
    private val snapshot = MusicSessionSnapshot(
        sourceId = "session",
        packageName = "player",
        title = "title",
        artist = "artist",
        durationMs = 256_000L,
        positionMs = 64_000L,
        updatedElapsedRealtimeMs = 10_000L,
        isPlaying = true,
    )

    @Test
    fun surfaceTapShowsControlsThenTimeoutReturnsToImmersiveMode() {
        val shown = reduceMusicInteraction(
            MusicInteractionState(),
            MusicInteractionEvent.SurfaceTapped(1_000L),
        )
        assertEquals(MusicPresentationMode.CONTROLS, shown.mode)
        assertEquals(5_200L, shown.controlsHideAtElapsedRealtimeMs)

        val early = reduceMusicInteraction(shown, MusicInteractionEvent.Timeout(5_199L))
        assertEquals(MusicPresentationMode.CONTROLS, early.mode)

        val hidden = reduceMusicInteraction(shown, MusicInteractionEvent.Timeout(5_200L))
        assertEquals(MusicInteractionState(), hidden)
    }

    @Test
    fun controlUseExtendsTheVisibilityDeadline() {
        val shown = MusicInteractionState(
            mode = MusicPresentationMode.CONTROLS,
            controlsHideAtElapsedRealtimeMs = 4_200L,
        )
        val extended = reduceMusicInteraction(shown, MusicInteractionEvent.ControlUsed(3_000L))
        assertEquals(7_200L, extended.controlsHideAtElapsedRealtimeMs)
    }

    @Test
    fun scrubbingClampsFractionAndPreventsTimeoutUntilFinished() {
        val shown = MusicInteractionState(
            mode = MusicPresentationMode.CONTROLS,
            controlsHideAtElapsedRealtimeMs = 4_200L,
        )
        val scrubbing = reduceMusicInteraction(shown, MusicInteractionEvent.ScrubStarted(1.4f))
        assertEquals(1f, scrubbing.scrubFraction ?: -1f, 0f)
        assertEquals(
            MusicPresentationMode.CONTROLS,
            reduceMusicInteraction(scrubbing, MusicInteractionEvent.Timeout(9_000L)).mode,
        )
        val finished = reduceMusicInteraction(scrubbing, MusicInteractionEvent.ScrubFinished)
        assertNull(finished.scrubFraction)
    }

    @Test
    fun projectedAndScrubbedProgressStayPureAndDeterministic() {
        assertEquals(0.265625f, progressFraction(snapshot, 14_000L, null), 0.0001f)
        assertEquals(0.75f, progressFraction(snapshot, 99_000L, 0.75f), 0f)
        assertEquals(192_000L, seekPositionMs(0.75f, snapshot.durationMs))
        assertEquals(0L, seekPositionMs(Float.NaN, snapshot.durationMs))
    }

    @Test
    fun lyricProgressUsesTheFollowingTimestampAsItsBoundary() {
        val lines = listOf(
            TimedLyricLine(1_000L, "a"),
            TimedLyricLine(3_000L, "b"),
        )
        assertEquals(0.5f, lyricProgressFraction(lines, 0, 2_000L, 10_000L), 0.0001f)
        assertTrue(lyricProgressFraction(lines, 1, 8_000L, 10_000L) > 0.7f)
    }
}
