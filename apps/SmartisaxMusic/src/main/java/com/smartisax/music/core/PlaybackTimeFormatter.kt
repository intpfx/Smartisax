package com.smartisax.music.core

import kotlin.math.floor

object PlaybackTimeFormatter {
    fun format(seconds: Double): String {
        val wholeSeconds =
            if (seconds.isFinite()) {
                floor(seconds.coerceAtLeast(0.0)).toLong()
            } else {
                0L
            }
        val minutes = wholeSeconds / SECONDS_PER_MINUTE
        val remainder = wholeSeconds % SECONDS_PER_MINUTE
        return "${minutes.toString().padStart(2, '0')}:${remainder.toString().padStart(2, '0')}"
    }

    private const val SECONDS_PER_MINUTE = 60L
}
