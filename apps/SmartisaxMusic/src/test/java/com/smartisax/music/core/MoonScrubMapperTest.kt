package com.smartisax.music.core

import kotlin.math.PI
import org.junit.Assert.assertEquals
import org.junit.Test

class MoonScrubMapperTest {
    @Test
    fun `rotation delta stays continuous across both pi boundaries`() {
        assertEquals(
            0.083185,
            MoonScrubMapper.unwrapDeltaRadians(currentAngle = -3.1, previousAngle = 3.1),
            0.00001,
        )
        assertEquals(
            -0.083185,
            MoonScrubMapper.unwrapDeltaRadians(currentAngle = 3.1, previousAngle = -3.1),
            0.00001,
        )
    }

    @Test
    fun `one full moon turn seeks one full track and clamps at both ends`() {
        assertEquals(
            240.0,
            MoonScrubMapper.seekTimeFromRotation(
                startTimeSeconds = 0.0,
                accumulatedAngleRadians = PI * 2.0,
                durationSeconds = 240.0,
            ),
            0.0,
        )
        assertEquals(
            0.0,
            MoonScrubMapper.seekTimeFromRotation(
                startTimeSeconds = 240.0,
                accumulatedAngleRadians = -PI * 2.0,
                durationSeconds = 240.0,
            ),
            0.0,
        )
        assertEquals(
            180.0,
            MoonScrubMapper.seekTimeFromRotation(
                startTimeSeconds = 60.0,
                accumulatedAngleRadians = PI,
                durationSeconds = 240.0,
            ),
            0.0,
        )
    }

    @Test
    fun `degree based moon progress maps one turn to the whole track`() {
        assertEquals(
            1.0f,
            MoonScrubMapper.progressForRotation(
                startProgress = 0.0f,
                cumulativeDegrees = 360.0f,
            ),
            0.0f,
        )
        assertEquals(
            0.75f,
            MoonScrubMapper.progressForRotation(
                startProgress = 0.25f,
                cumulativeDegrees = 180.0f,
            ),
            0.0f,
        )
        assertEquals(
            0.0f,
            MoonScrubMapper.progressForRotation(
                startProgress = 0.25f,
                cumulativeDegrees = -180.0f,
            ),
            0.0f,
        )
    }
}
