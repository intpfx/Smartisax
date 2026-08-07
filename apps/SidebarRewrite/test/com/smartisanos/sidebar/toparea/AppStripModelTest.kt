package com.smartisanos.sidebar.toparea

import org.junit.Assert.assertEquals
import org.junit.Test

class AppStripModelTest {
    @Test
    fun buildsStableVisibleOrderFromLegacyRows() {
        val entries = AppStripModel.build(
            listOf(
                LegacyAppRow("pkg.low", "Low", weight = 1, userId = 0, deleted = false),
                LegacyAppRow("pkg.high", "High", weight = 9, userId = 10, deleted = false),
                LegacyAppRow("pkg.deleted", "Gone", weight = 99, userId = 0, deleted = true),
                LegacyAppRow("pkg.high", "High", weight = 8, userId = 10, deleted = false),
                LegacyAppRow("pkg.bad-user", "Normalized", weight = 4, userId = 42, deleted = false),
            ),
        )

        assertEquals(
            listOf(
                AppStripEntry("pkg.high", "High", weight = 9, userId = 10),
                AppStripEntry("pkg.bad-user", "Normalized", weight = 4, userId = 0),
                AppStripEntry("pkg.low", "Low", weight = 1, userId = 0),
            ),
            entries,
        )
    }

    @Test
    fun movingAnAppReordersTheStripAndReassignsStockCompatibleWeights() {
        val first = AppStripEntry("pkg.first", "First", weight = 9, userId = 0)
        val middle = AppStripEntry("pkg.middle", "Middle", weight = 5, userId = 0)
        val last = AppStripEntry("pkg.last", "Last", weight = 1, userId = 10)

        val reordered = AppStripModel.move(
            entries = listOf(first, middle, last),
            dragged = last,
            targetIndex = 0,
        )

        assertEquals(
            listOf(
                last.copy(weight = 2),
                first.copy(weight = 1),
                middle.copy(weight = 0),
            ),
            reordered,
        )
    }
}
