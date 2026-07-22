package com.smartisax.browser.controls

internal object ThemeHeadingContract {
    const val BACKEND = "ui_mode_manager"
    const val DARK = "dark"
    const val LIGHT = "light"
    const val SET_ACTION = "set_system_theme"
    const val UI_MODE_MANAGER_UNAVAILABLE = "ui_mode_manager_unavailable"
    const val ROTATION_VECTOR_SOURCE = "rotation_vector"
    const val GEOMAGNETIC_ROTATION_VECTOR_SOURCE = "geomagnetic_rotation_vector"
    const val GAME_ROTATION_VECTOR_SOURCE = "game_rotation_vector"
    const val SENSOR_MANAGER_UNAVAILABLE_SOURCE = "sensor_manager_unavailable"
    const val UNAVAILABLE_SOURCE = "unavailable"
    const val SENSOR_MANAGER_UNAVAILABLE_ERROR = "sensor_manager_unavailable"
    const val HEADING_SENSOR_UNAVAILABLE_ERROR = "heading_sensor_unavailable"
    const val SMALL_DELTA_DEGREES = 0.7f
    const val NORMAL_SMOOTHING = 0.18f
    const val LARGE_DELTA_DEGREES = 45f
    const val LARGE_DELTA_SMOOTHING = 0.34f

    fun requestsDark(mode: String?): Boolean = mode == DARK

    fun normalizeHeading(value: Float): Float {
        val normalized = value % 360f
        return if (normalized < 0f) normalized + 360f else normalized
    }

    fun shortestHeadingDelta(from: Float, to: Float): Float {
        val delta = (to - from + 540f) % 360f - 180f
        return if (delta == -180f) 180f else delta
    }

    fun smoothHeading(current: Float, raw: Float): Float {
        val delta = shortestHeadingDelta(current, raw)
        val absolute = kotlin.math.abs(delta)
        if (absolute < SMALL_DELTA_DEGREES) return current
        val factor = if (absolute > LARGE_DELTA_DEGREES) {
            LARGE_DELTA_SMOOTHING
        } else {
            NORMAL_SMOOTHING
        }
        return normalizeHeading(current + delta * factor)
    }
}
