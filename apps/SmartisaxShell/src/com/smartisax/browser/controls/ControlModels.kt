package com.smartisax.browser.controls

data class ControlAction(
    val backend: String,
    val exitCode: Int,
    val output: String,
)

data class BrightnessState(
    val level: Int,
    val min: Int = 1,
    val max: Int = 255,
    val automatic: Boolean,
)

data class QuickToggleState(
    val key: String,
    val enabled: Boolean,
    val available: Boolean,
    val momentary: Boolean,
    val detail: String = "",
    val error: String = "",
)

data class QuickControlsState(
    val brightness: BrightnessState,
    val toggles: List<QuickToggleState>,
    val actionKey: String = "",
    val action: ControlAction? = null,
)

data class WirelessAdbState(
    val ok: Boolean,
    val backend: String,
    val enabled: Boolean,
    val ip: String,
    val bssid: String,
    val port: Int,
    val rawPort: String,
    val statusExit: Int,
    val log: String,
    val action: ControlAction? = null,
) {
    val active: Boolean get() = enabled && port > 0 && ip.isNotEmpty()
}

data class ThemeState(
    val ok: Boolean,
    val mode: String,
    val nightMode: Int,
    val action: String = "",
    val error: String = "",
)

data class LanguageState(
    val ok: Boolean,
    val primaryTag: String,
    val localeTags: List<String>,
    val action: String = "",
    val error: String = "",
)

data class PortalState(
    val ok: Boolean,
    val running: Boolean,
    val autoStartEnabled: Boolean,
    val url: String,
    val action: String = "",
    val error: String = "",
)

data class HeadingState(
    val ok: Boolean,
    val available: Boolean,
    val active: Boolean,
    val source: String,
    val accuracy: Int,
    val samples: Int,
    val updatedAtMs: Long,
    val heading: Float?,
    val rawHeading: Float?,
    val error: String = "",
)
