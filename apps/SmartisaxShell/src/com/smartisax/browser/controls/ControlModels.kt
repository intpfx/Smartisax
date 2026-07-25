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

/**
 * A deliberately redacted projection of the persisted Agent configuration.
 *
 * The native Dock only needs to know whether a credential exists; it must never
 * render or retain the credential itself.
 */
data class AgentConfigState(
    val provider: String = "auto",
    val selectedProvider: String = "",
    val mimoKeySet: Boolean = false,
    val deepSeekKeySet: Boolean = false,
    val mimoModel: String = "",
    val deepSeekModel: String = "",
)

/** A typed, one-shot configuration update submitted from the native Dock. */
data class AgentConfigUpdate(
    val provider: String,
    val mimoApiKey: String?,
    val deepSeekApiKey: String?,
)

/** A limited, non-sensitive activity record from the current Agent run. */
data class AgentTranscriptEntry(
    val step: Int,
    val status: String,
    val action: String = "",
)

/**
 * The safe Agent snapshot suitable for the native UI and accessibility tree.
 * Runtime goals, error details, observations and actions remain inside the
 * pre-existing runtime boundary.
 */
data class AgentState(
    val ok: Boolean,
    val state: String,
    val running: Boolean,
    val provider: String,
    val step: Int,
    val maxSteps: Int,
    val config: AgentConfigState,
    val transcript: List<AgentTranscriptEntry> = emptyList(),
    val messageKind: String = "",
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
