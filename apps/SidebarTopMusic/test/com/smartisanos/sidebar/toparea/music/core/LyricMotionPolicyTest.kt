package com.smartisanos.sidebar.toparea.music.core

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class LyricMotionPolicyTest {
    private val lines = listOf(
        TimedLyricLine(1_000L, "first"),
        TimedLyricLine(3_000L, "second"),
        TimedLyricLine(5_000L, "third"),
    )

    @Test
    fun lyricCenterAnticipatesAndSettlesAcrossTimestampBoundary() {
        assertEquals(0f, lyricMotionCenterIndex(lines, 2_700L) ?: -1f, 0f)

        val beforeBoundary = lyricMotionCenterIndex(lines, 2_940L) ?: -1f
        val atBoundary = lyricMotionCenterIndex(lines, 3_000L) ?: -1f
        val settled = lyricMotionCenterIndex(lines, 3_340L) ?: -1f

        assertTrue(beforeBoundary in 0f..1f)
        assertTrue(atBoundary > beforeBoundary)
        assertEquals(0.5f, atBoundary, 0.0001f)
        assertEquals(1f, settled, 0.0001f)
    }

    @Test
    fun lyricCenterRemainsContinuousWhenActiveIndexChanges() {
        val justBefore = lyricMotionCenterIndex(lines, 2_999L) ?: -1f
        val atBoundary = lyricMotionCenterIndex(lines, 3_000L) ?: -1f

        assertTrue(atBoundary - justBefore in 0f..0.02f)
    }

    @Test
    fun easingArrivesAndLeavesWithoutAnAbruptVelocityStep() {
        val justAfterStart = lyricMotionCenterIndex(lines, 2_750L) ?: -1f
        val justBeforeEnd = lyricMotionCenterIndex(lines, 3_250L) ?: -1f

        assertTrue(justAfterStart in 0f..0.01f)
        assertTrue(justBeforeEnd in 0.99f..1f)
    }

    @Test
    fun pausedPlaybackSettlesOnTheActiveLine() {
        val frame = planLyricMotion(lines, 3_000L, animateTransitions = false)
            ?: error("missing lyric frame")

        assertEquals(1f, frame.centerIndex, 0f)
    }

    @Test
    fun motionFrameCrossfadesAdjacentLinesDuringTravel() {
        val frame = planLyricMotion(lines, 3_000L) ?: error("missing lyric frame")
        val first = lyricLineMotion(0, frame.centerIndex)
        val second = lyricLineMotion(1, frame.centerIndex)
        val third = lyricLineMotion(2, frame.centerIndex)

        assertEquals(0, frame.firstLineIndex)
        assertEquals(2, frame.lastLineIndex)
        assertTrue(first.role < 0f)
        assertTrue(second.role > 0f)
        assertTrue(first.emphasis in 0f..1f)
        assertTrue(second.emphasis in 0f..1f)
        assertTrue(first.visibility > 0f)
        assertTrue(second.visibility > 0f)
        assertTrue(third.visibility > 0f)
    }
}
