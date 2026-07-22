package com.smartisax.browser.controls

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class ThemeHeadingContractTest {
    @Test
    fun darkInputIsExactWithoutTrimOrCaseFold() {
        assertTrue(ThemeHeadingContract.requestsDark("dark"))
        listOf<String?>(null, "", "Dark", " dark ", "light").forEach {
            assertFalse(ThemeHeadingContract.requestsDark(it))
        }
    }

    @Test
    fun normalizeAndShortestDeltaKeepLegacyFloatBoundaries() {
        assertEquals(359f, ThemeHeadingContract.normalizeHeading(-1f), 0f)
        assertEquals(0f, ThemeHeadingContract.normalizeHeading(360f), 0f)
        assertEquals(20f, ThemeHeadingContract.shortestHeadingDelta(350f, 10f), 0f)
        assertEquals(-20f, ThemeHeadingContract.shortestHeadingDelta(10f, 350f), 0f)
        assertEquals(180f, ThemeHeadingContract.shortestHeadingDelta(0f, 180f), 0f)
        assertEquals(180f, ThemeHeadingContract.shortestHeadingDelta(180f, 0f), 0f)
    }

    @Test
    fun smoothingFreezesPointSevenAndFortyFiveDegreeEdges() {
        assertEquals(100f, ThemeHeadingContract.smoothHeading(100f, 100.699f), 0.0001f)
        assertEquals(
            100f + 0.7f * 0.18f,
            ThemeHeadingContract.smoothHeading(100f, 100.7f),
            0.0001f,
        )
        assertEquals(
            100f + 45f * 0.18f,
            ThemeHeadingContract.smoothHeading(100f, 145f),
            0.0001f,
        )
        assertEquals(
            ThemeHeadingContract.normalizeHeading(100f + 45.001f * 0.34f),
            ThemeHeadingContract.smoothHeading(100f, 145.001f),
            0.0001f,
        )
    }
}
