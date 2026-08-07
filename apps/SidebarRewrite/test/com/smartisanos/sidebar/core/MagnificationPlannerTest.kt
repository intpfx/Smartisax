package com.smartisanos.sidebar.core

import org.junit.Assert.assertEquals
import org.junit.Test

class MagnificationPlannerTest {
    private val geometry = ScreenGeometry(
        widthPx = 1080,
        heightPx = 1920,
        sidebarWidthPx = 273,
    )

    @Test
    fun leftModeUsesRoundedSidebarRatioForScaleAndBothOffsets() {
        val plan = MagnificationPlanner.plan(geometry, SidebarMode.LEFT, animate = true)

        assertEquals(0.7472f, plan.scale, 0.00001f)
        assertEquals(273.024f, plan.offsetX, 0.001f)
        assertEquals(485.376f, plan.offsetY, 0.001f)
        assertEquals(300L, plan.durationMillis)
        assertEquals(ScreenCrop(0, 0, 1080, 1920), plan.crop)
    }

    @Test
    fun rightModeKeepsHorizontalOriginAndHiddenModeRestoresIdentity() {
        val right = MagnificationPlanner.plan(geometry, SidebarMode.RIGHT, animate = false)
        val hidden = MagnificationPlanner.plan(geometry, SidebarMode.HIDDEN, animate = true)

        assertEquals(0f, right.offsetX, 0f)
        assertEquals(485.376f, right.offsetY, 0.001f)
        assertEquals(0.7472f, right.scale, 0.00001f)
        assertEquals(false, right.animate)

        assertEquals(0f, hidden.offsetX, 0f)
        assertEquals(0f, hidden.offsetY, 0f)
        assertEquals(1f, hidden.scale, 0f)
        assertEquals(true, hidden.animate)
    }
}
