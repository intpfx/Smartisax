package com.smartisanos.sidebar.toparea.music.core

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class ProgressVisualPolicyTest {
    @Test
    fun progressUsesAThickerThumbFreeVisualTrackWithoutShrinkingTheTouchTarget() {
        val style = sidebarProgressVisualStyle()

        assertEquals(8f, style.trackHeightDp, 0f)
        assertTrue(style.trackHeightDp > 4f)
        assertEquals(48f, style.touchHeightDp, 0f)
        assertTrue(style.touchHeightDp >= style.trackHeightDp * 6f)
        assertTrue(style.contrastVeilHeightDp > style.trackHeightDp)
        assertFalse(style.thumbVisible)
    }

    @Test
    fun referenceLayoutKeepsTheLargeSeekTargetAroundTheThickerTrack() {
        val layout = planMusicLayout(widthPx = 1080, heightPx = 437, density = 2.5f)

        assertEquals(20, layout.progressTrack.height)
        assertEquals(120, layout.progressTouchBounds.height)
        assertTrue(layout.progressTouchBounds.top < layout.progressTrack.top)
        assertEquals(layout.progressTrack.bottom, layout.progressTouchBounds.bottom)
    }
}
