package com.smartisanos.sidebar.visual

import com.smartisanos.sidebar.core.SidebarMode
import org.junit.Assert.assertEquals
import org.junit.Test

class SidebarVisualPlannerTest {
    private val metrics = SidebarVisualMetrics(
        screenWidthPx = 1080,
        screenHeightPx = 2340,
        topAreaHeightPx = 592,
        topStripHeightPx = 150,
        topContentBottomPaddingPx = 5,
        sideAreaWidthPx = 273,
        sideAreaHeightPx = 1748,
        taskItemWidthPx = 267,
        taskItemHeightPx = 579,
        taskItemSpacingPx = 6,
        taskCount = 3,
    )

    @Test
    fun rightModeMatchesTheRetainedR2TopStripAndThreeTaskCells() {
        val layout = SidebarVisualPlanner.plan(metrics, SidebarMode.RIGHT)

        assertEquals(PixelRect(0, 0, 1080, 437), layout.topReserved)
        assertEquals(PixelRect(0, 437, 1080, 587), layout.topStrip)
        assertEquals(PixelRect(807, 592, 1080, 2340), layout.sideArea)
        assertEquals(
            listOf(
                PixelRect(813, 592, 1080, 1171),
                PixelRect(813, 1177, 1080, 1756),
                PixelRect(813, 1762, 1080, 2341),
            ),
            layout.taskCells,
        )
    }

    @Test
    fun leftModeMirrorsOnlyTheHorizontalSideInsets() {
        val layout = SidebarVisualPlanner.plan(metrics, SidebarMode.LEFT)

        assertEquals(PixelRect(0, 437, 1080, 587), layout.topStrip)
        assertEquals(PixelRect(0, 592, 273, 2340), layout.sideArea)
        assertEquals(
            listOf(
                PixelRect(0, 592, 267, 1171),
                PixelRect(0, 1177, 267, 1756),
                PixelRect(0, 1762, 267, 2341),
            ),
            layout.taskCells,
        )
    }
}
