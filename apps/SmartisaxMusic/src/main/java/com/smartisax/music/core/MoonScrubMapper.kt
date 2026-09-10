package com.smartisax.music.core

import kotlin.math.PI

object MoonScrubMapper {
    fun unwrapDeltaRadians(
        currentAngle: Double,
        previousAngle: Double,
    ): Double {
        var delta = currentAngle - previousAngle
        while (delta > PI) delta -= FULL_TURN_RADIANS
        while (delta < -PI) delta += FULL_TURN_RADIANS
        return delta
    }

    fun seekTimeFromRotation(
        startTimeSeconds: Double,
        accumulatedAngleRadians: Double,
        durationSeconds: Double,
    ): Double {
        if (!durationSeconds.isFinite() || durationSeconds <= 0.0) return 0.0

        val candidate =
            startTimeSeconds + accumulatedAngleRadians / FULL_TURN_RADIANS * durationSeconds
        return candidate.coerceIn(0.0, durationSeconds)
    }

    fun progressForRotation(
        startProgress: Float,
        cumulativeDegrees: Float,
    ): Float =
        (startProgress + cumulativeDegrees / FULL_TURN_DEGREES).coerceIn(
            minimumValue = 0.0f,
            maximumValue = 1.0f,
        )

    private const val FULL_TURN_RADIANS = PI * 2.0
    private const val FULL_TURN_DEGREES = 360.0f
}
