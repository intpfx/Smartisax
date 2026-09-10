package com.smartisax.music.core

import org.junit.Assert.assertEquals
import org.junit.Test

class PlaybackTimeFormatterTest {
    @Test
    fun `playback seconds render as a compact minute clock`() {
        assertEquals("00:00", PlaybackTimeFormatter.format(seconds = 0.0))
        assertEquals("01:18", PlaybackTimeFormatter.format(seconds = 78.9))
        assertEquals("60:00", PlaybackTimeFormatter.format(seconds = 3_600.0))
        assertEquals("00:00", PlaybackTimeFormatter.format(seconds = -4.0))
        assertEquals("00:00", PlaybackTimeFormatter.format(seconds = Double.NaN))
    }
}
