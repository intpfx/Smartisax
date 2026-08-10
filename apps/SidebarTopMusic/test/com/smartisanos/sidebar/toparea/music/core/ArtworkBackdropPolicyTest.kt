package com.smartisanos.sidebar.toparea.music.core

import org.junit.Assert.assertArrayEquals
import org.junit.Test

class ArtworkBackdropPolicyTest {
    @Test
    fun boxBlurSpreadsArtworkColorWhileKeepingOpaqueAlpha() {
        val blurred = blurArgb(
            pixels = intArrayOf(
                0xFF000000.toInt(),
                0xFFFFFFFF.toInt(),
                0xFF000000.toInt(),
            ),
            width = 3,
            height = 1,
            radius = 1,
            passes = 1,
        )

        assertArrayEquals(
            intArrayOf(0xFF555555.toInt(), 0xFF555555.toInt(), 0xFF555555.toInt()),
            blurred,
        )
    }
}
