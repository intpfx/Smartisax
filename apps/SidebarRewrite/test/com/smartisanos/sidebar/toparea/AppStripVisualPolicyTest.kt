package com.smartisanos.sidebar.toparea

import org.junit.Assert.assertEquals
import org.junit.Test

class AppStripVisualPolicyTest {
    @Test
    fun r2DensityKeepsTheStockSlotButRestoresTheShadowCanvasContentSize() {
        val frame = AppStripVisualPolicy.forDensity(2.5f)

        assertEquals(113, frame.slotSizePx)
        assertEquals(103, frame.shadowFrameSizePx)
        assertEquals(80, frame.contentSizePx)
        assertEquals(16, frame.paddingLeftPx)
        assertEquals(17, frame.paddingRightPx)
    }

    @Test
    fun adjacentOpaqueIconsRecoverTheStockVisualGap() {
        val frame = AppStripVisualPolicy.forDensity(2.5f)

        assertEquals(33, frame.visualGapPx)
    }
}
