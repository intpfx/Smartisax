package com.smartisanos.sidebar.core

import org.junit.Assert.assertEquals
import org.junit.Test

class WindowContractTest {
    private val metrics = SidebarWindowMetrics(
        screenWidthPx = 1080,
        screenHeightPx = 1920,
        sidebarWidthPx = 273,
        sidebarHeightPx = 1748,
        topHeightPx = 592,
    )

    @Test
    fun androidElevenStackVariantPreservesOemWindowContracts() {
        assertEquals(
            listOf(
                SidebarWindowSpec(
                    role = SidebarWindowRole.TOP,
                    title = "sidebar_top_area",
                    width = MATCH_PARENT,
                    height = 592,
                    type = 2052,
                    flags = 25_232_648,
                    gravity = 55,
                ),
                SidebarWindowSpec(
                    role = SidebarWindowRole.CONTENT,
                    title = "sidebar_content_area",
                    width = 807,
                    height = 1328,
                    type = 2052,
                    flags = 25_232_672,
                    gravity = 83,
                ),
                SidebarWindowSpec(
                    role = SidebarWindowRole.SIDE,
                    title = "sidebar_side_area_layout",
                    width = MATCH_PARENT,
                    height = 1748,
                    type = 2051,
                    flags = 25_232_648,
                    gravity = 85,
                ),
                SidebarWindowSpec(
                    role = SidebarWindowRole.TASK_SUCK,
                    title = "sidebar_side_area_suck_view",
                    width = MATCH_PARENT,
                    height = MATCH_PARENT,
                    type = 2052,
                    flags = 25_232_648,
                    gravity = 55,
                ),
            ),
            SidebarWindowContract.initial(metrics, activityStackEnabled = true),
        )
    }

    @Test
    fun visibleModeMovesContentAndSideGravityToOppositeScreenEdges() {
        val left = SidebarWindowContract.forMode(
            SidebarWindowContract.initial(metrics, activityStackEnabled = true),
            SidebarMode.LEFT,
        )
        val right = SidebarWindowContract.forMode(left, SidebarMode.RIGHT)

        assertEquals(85, left.single { it.role == SidebarWindowRole.CONTENT }.gravity)
        assertEquals(83, left.single { it.role == SidebarWindowRole.SIDE }.gravity)
        assertEquals(83, right.single { it.role == SidebarWindowRole.CONTENT }.gravity)
        assertEquals(85, right.single { it.role == SidebarWindowRole.SIDE }.gravity)
    }
}
