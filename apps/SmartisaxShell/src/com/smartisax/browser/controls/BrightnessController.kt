package com.smartisax.browser.controls

internal interface BrightnessSettingsGateway {
    fun brightnessFloat(): Float
    fun putBrightnessFloat(value: Float): Boolean
    fun isAutoBrightnessEnabled(): Boolean
}

internal fun interface BrightnessHardwareGateway {
    fun setTemporaryBrightness(value: Float)
}

internal class BrightnessController(
    private val settings: BrightnessSettingsGateway,
    private val hardware: BrightnessHardwareGateway,
) {
    fun state(): BrightnessState {
        val rawValue = settings.brightnessFloat()
        val clampedValue = java.lang.Math.min(1f, java.lang.Math.max(0f, rawValue))
        val level = java.lang.Math.round(clampedValue * 255f).coerceIn(1, 255)
        return BrightnessState(level = level, automatic = settings.isAutoBrightnessEnabled())
    }

    fun set(rawValue: String?): ControlAction = try {
        val level = legacyTrim(rawValue).toInt().coerceIn(1, 255)
        val value = level / 255f
        settings.putBrightnessFloat(value)
        try {
            hardware.setTemporaryBrightness(value)
        } catch (_: Exception) {
            // The persistent write is the legacy source of truth.
        }
        ControlAction(
            QuickControlsContract.BACKEND_NATIVE_SETTINGS,
            QuickControlsContract.EXIT_SUCCESS,
            "brightness=$level",
        )
    } catch (error: Exception) {
        ControlAction(
            QuickControlsContract.BACKEND_NATIVE_SETTINGS,
            QuickControlsContract.EXIT_ERROR,
            error.toString(),
        )
    }
}

internal fun legacyTrim(value: String?): String {
    val source = value.orEmpty()
    var start = 0
    while (start < source.length && source[start].code <= 0x20) start += 1
    var end = source.length
    while (end > start && source[end - 1].code <= 0x20) end -= 1
    return source.substring(start, end)
}
