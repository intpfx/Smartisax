package com.smartisax.browser.ui.shell

import android.content.Context
import android.content.res.ColorStateList
import android.graphics.Color
import android.graphics.Typeface
import android.graphics.drawable.GradientDrawable
import android.text.InputType
import android.util.TypedValue
import android.view.Gravity
import android.view.View
import android.view.ViewGroup
import android.widget.ArrayAdapter
import android.widget.Button
import android.widget.EditText
import android.widget.LinearLayout
import android.widget.SeekBar
import android.widget.Spinner
import android.widget.TextView
import androidx.annotation.StringRes
import androidx.appcompat.widget.SwitchCompat
import androidx.core.view.ViewCompat
import androidx.recyclerview.widget.RecyclerView
import com.smartisax.browser.R
import com.smartisax.browser.controls.BrightnessState
import com.smartisax.browser.controls.AgentConfigUpdate
import com.smartisax.browser.controls.AgentState
import com.smartisax.browser.controls.AgentTranscriptEntry
import com.smartisax.browser.controls.LanguageState
import com.smartisax.browser.controls.PortalState
import com.smartisax.browser.controls.QuickControlsContract
import com.smartisax.browser.controls.QuickControlsState
import com.smartisax.browser.controls.QuickToggleState
import com.smartisax.browser.controls.ThemeHeadingContract
import com.smartisax.browser.controls.ThemeState
import com.smartisax.browser.controls.WirelessAdbState

private const val NATIVE_DOCK_BRIGHTNESS_KEY = "brightness"

internal data class NativeQuickControlItem(
    val key: String,
    @param:StringRes val label: Int,
    val enabled: Boolean,
    val available: Boolean,
    val momentary: Boolean,
    val busy: Boolean,
    val detail: String,
    val error: String,
    val actionSucceeded: Boolean?,
)

internal data class NativeQuickTileStyle(
    val surface: Int,
    val stroke: Int,
    val symbolSurface: Int,
    val symbolText: Int,
)

internal fun nativeQuickTileStyle(
    enabled: Boolean,
    momentary: Boolean,
    available: Boolean,
    palette: NativeDockPalette,
): NativeQuickTileStyle = when {
    !available -> NativeQuickTileStyle(
        surface = palette.cardSurface,
        stroke = palette.line,
        symbolSurface = palette.iconSurface,
        symbolText = palette.secondaryText,
    )
    momentary -> NativeQuickTileStyle(
        surface = palette.cardSurface,
        stroke = palette.line,
        symbolSurface = palette.momentarySoft,
        symbolText = palette.momentary,
    )
    enabled -> NativeQuickTileStyle(
        surface = palette.accentSoft,
        stroke = palette.accent,
        symbolSurface = palette.accent,
        symbolText = Color.WHITE,
    )
    else -> NativeQuickTileStyle(
        surface = palette.cardSurface,
        stroke = palette.line,
        symbolSurface = palette.iconSurface,
        symbolText = palette.secondaryText,
    )
}

internal fun nativeQuickControlSymbol(key: String): String = when (key) {
    "wifi" -> "Wi"
    "mobileData" -> "4G"
    "bluetooth" -> "BT"
    "location" -> "GPS"
    "autoBrightness" -> "A"
    "keepScreenOn" -> "ON"
    "protectEyes" -> "NS"
    "readingMode" -> "RD"
    "hotspot" -> "AP"
    "wirelessTnt" -> "TNT"
    "autoRotate" -> "RT"
    "dnd" -> "DND"
    "powerSave" -> "PS"
    "vibrate" -> "VB"
    "mute" -> "MT"
    "flashlight" -> "FL"
    "airplane" -> "AIR"
    "recordScreen" -> "REC"
    "screenshot" -> "CAP"
    "lockScreen" -> "LCK"
    else -> "•"
}

private fun applyNativeDockCard(view: View, palette: NativeDockPalette) {
    val density = view.resources.displayMetrics.density
    view.background = GradientDrawable().apply {
        setColor(palette.cardSurface)
        cornerRadius = 12f * density
        setStroke((density).toInt().coerceAtLeast(1), palette.line)
    }
}

internal data class NativeQuickControlsPresentation(
    val brightness: BrightnessState?,
    val brightnessBusy: Boolean,
    val brightnessActionSucceeded: Boolean?,
    val toggles: List<NativeQuickControlItem>,
) {
    companion object {
        fun from(
            quickControls: QuickControlsState?,
            busyKeys: Set<String>,
        ): NativeQuickControlsPresentation {
            val togglesByKey = quickControls?.toggles.orEmpty().associateBy(QuickToggleState::key)
            return NativeQuickControlsPresentation(
                brightness = quickControls?.brightness,
                brightnessBusy = NATIVE_DOCK_BRIGHTNESS_KEY in busyKeys,
                brightnessActionSucceeded = quickControls
                    ?.takeIf { it.actionKey == NATIVE_DOCK_BRIGHTNESS_KEY }
                    ?.action
                    ?.let { it.exitCode == QuickControlsContract.EXIT_SUCCESS },
                toggles = QuickControlsContract.ORDERED_KEYS.map { key ->
                    val source = togglesByKey[key]
                    NativeQuickControlItem(
                        key = key,
                        label = labelFor(key),
                        enabled = source?.enabled == true,
                        available = source?.available == true,
                        momentary = key in QuickControlsContract.MOMENTARY_KEYS,
                        busy = key in busyKeys,
                        detail = source?.detail.orEmpty(),
                        error = source?.error.orEmpty(),
                        actionSucceeded = quickControls
                            ?.takeIf { it.actionKey == key }
                            ?.action
                            ?.let { it.exitCode == QuickControlsContract.EXIT_SUCCESS },
                    )
                },
            )
        }

        @StringRes
        private fun labelFor(key: String): Int = when (key) {
            "wifi" -> R.string.native_dock_quick_wifi
            "mobileData" -> R.string.native_dock_quick_mobile_data
            "bluetooth" -> R.string.native_dock_quick_bluetooth
            "location" -> R.string.native_dock_quick_location
            "autoBrightness" -> R.string.native_dock_quick_auto_brightness
            "keepScreenOn" -> R.string.native_dock_quick_keep_screen_on
            "protectEyes" -> R.string.native_dock_quick_protect_eyes
            "readingMode" -> R.string.native_dock_quick_reading_mode
            "hotspot" -> R.string.native_dock_quick_hotspot
            "wirelessTnt" -> R.string.native_dock_quick_wireless_tnt
            "autoRotate" -> R.string.native_dock_quick_auto_rotate
            "dnd" -> R.string.native_dock_quick_dnd
            "powerSave" -> R.string.native_dock_quick_power_save
            "vibrate" -> R.string.native_dock_quick_vibrate
            "mute" -> R.string.native_dock_quick_mute
            "flashlight" -> R.string.native_dock_quick_flashlight
            "airplane" -> R.string.native_dock_quick_airplane
            "recordScreen" -> R.string.native_dock_quick_record_screen
            "screenshot" -> R.string.native_dock_quick_screenshot
            "lockScreen" -> R.string.native_dock_quick_lock_screen
            else -> error("Unknown quick control key: $key")
        }
    }
}

private data class NativeWirelessAdbPresentation(
    val state: WirelessAdbState?,
    val busy: DockWirelessAdbAction?,
    val stale: Boolean,
    val actionSucceeded: Boolean?,
    val refreshFailed: Boolean,
)

private data class NativeThemePresentation(
    val state: ThemeState?,
    val busy: Boolean,
    val stale: Boolean,
    val actionSucceeded: Boolean?,
    val refreshFailed: Boolean,
)

private data class NativeLanguagePresentation(
    val state: LanguageState?,
    val busy: Boolean,
    val stale: Boolean,
    val actionSucceeded: Boolean?,
    val refreshFailed: Boolean,
)

private data class NativePortalPresentation(
    val state: PortalState?,
    val busy: DockPortalAction?,
    val stale: Boolean,
    val actionSucceeded: Boolean?,
    val refreshFailed: Boolean,
)

private data class NativeAgentPresentation(
    val state: AgentState?,
    val busy: DockAgentAction?,
    val stale: Boolean,
    val knownInactive: Boolean,
    val actionSucceeded: Boolean?,
    val refreshFailed: Boolean,
)

internal class NativeQuickControlsAdapter(
    private val onIntent: (DockIntent) -> Unit,
) : RecyclerView.Adapter<RecyclerView.ViewHolder>() {
    private var presentation = NativeQuickControlsPresentation.from(null, emptySet())
    private var quickControlsRefreshFailed = false
    private var palette = nativeDockPalette(null)
    private var themePresentation = NativeThemePresentation(null, false, false, null, false)
    private var languagePresentation = NativeLanguagePresentation(null, false, false, null, false)
    private var wirelessAdbPresentation = NativeWirelessAdbPresentation(null, null, false, null, false)
    private var portalPresentation = NativePortalPresentation(null, null, false, null, false)
    private var agentPresentation = NativeAgentPresentation(null, null, false, false, null, false)

    init {
        setHasStableIds(true)
    }

    fun render(
        quickControls: QuickControlsState?,
        busyKeys: Set<String>,
        error: String,
        theme: ThemeState? = null,
        themeBusy: Boolean = false,
        themeStale: Boolean = false,
        themeActionSucceeded: Boolean? = null,
        themeError: String = "",
        language: LanguageState? = null,
        languageBusy: Boolean = false,
        languageStale: Boolean = false,
        languageActionSucceeded: Boolean? = null,
        languageError: String = "",
        wirelessAdb: WirelessAdbState? = null,
        wirelessAdbBusy: DockWirelessAdbAction? = null,
        wirelessAdbStale: Boolean = false,
        wirelessAdbActionSucceeded: Boolean? = null,
        wirelessAdbError: String = "",
        portal: PortalState? = null,
        portalBusy: DockPortalAction? = null,
        portalStale: Boolean = false,
        portalActionSucceeded: Boolean? = null,
        portalError: String = "",
        agent: AgentState? = null,
        agentBusy: DockAgentAction? = null,
        agentStale: Boolean = false,
        agentKnownInactive: Boolean = false,
        agentActionSucceeded: Boolean? = null,
        agentError: String = "",
        palette: NativeDockPalette = nativeDockPalette(theme?.mode),
    ) {
        val oldItemCount = itemCount
        presentation = NativeQuickControlsPresentation.from(quickControls, busyKeys)
        quickControlsRefreshFailed = error.isNotEmpty()
        this.palette = palette
        themePresentation = NativeThemePresentation(
            state = theme,
            busy = themeBusy,
            stale = themeStale,
            actionSucceeded = themeActionSucceeded,
            refreshFailed = themeError.isNotEmpty(),
        )
        languagePresentation = NativeLanguagePresentation(
            state = language,
            busy = languageBusy,
            stale = languageStale,
            actionSucceeded = languageActionSucceeded,
            refreshFailed = languageError.isNotEmpty(),
        )
        wirelessAdbPresentation = NativeWirelessAdbPresentation(
            state = wirelessAdb,
            busy = wirelessAdbBusy,
            stale = wirelessAdbStale,
            actionSucceeded = wirelessAdbActionSucceeded,
            refreshFailed = wirelessAdbError.isNotEmpty(),
        )
        portalPresentation = NativePortalPresentation(
            state = portal,
            busy = portalBusy,
            stale = portalStale,
            actionSucceeded = portalActionSucceeded,
            refreshFailed = portalError.isNotEmpty(),
        )
        agentPresentation = NativeAgentPresentation(
            state = agent,
            busy = agentBusy,
            stale = agentStale,
            knownInactive = agentKnownInactive,
            actionSucceeded = agentActionSucceeded,
            refreshFailed = agentError.isNotEmpty(),
        )
        val newItemCount = itemCount
        when {
            oldItemCount == newItemCount -> notifyItemRangeChanged(0, newItemCount)
            else -> {
                notifyItemRangeRemoved(0, oldItemCount)
                notifyItemRangeInserted(0, newItemCount)
            }
        }
    }

    fun isFullWidth(position: Int): Boolean =
        quickControlsAreLoaded().not() || position == BRIGHTNESS_POSITION ||
            position == themePosition() || position == languagePosition() ||
                position == wirelessAdbPosition() || position == portalPosition()
                || position == agentPosition()

    override fun getItemId(position: Int): Long = when {
        !quickControlsAreLoaded() && position == SKELETON_POSITION -> SKELETON_ID
        position == themePosition() -> THEME_ID
        position == languagePosition() -> LANGUAGE_ID
        position == portalPosition() -> PORTAL_ID
        position == agentPosition() -> AGENT_ID
        !quickControlsAreLoaded() -> WIRELESS_ADB_ID
        position == BRIGHTNESS_POSITION -> BRIGHTNESS_ID
        position == wirelessAdbPosition() -> WIRELESS_ADB_ID
        else -> presentation.toggles[position - TOGGLE_OFFSET].key.hashCode().toLong()
    }

    override fun getItemCount(): Int = if (quickControlsAreLoaded()) {
        TOGGLE_OFFSET + presentation.toggles.size + 5
    } else {
        INITIAL_ITEM_COUNT
    }

    override fun getItemViewType(position: Int): Int = when {
        !quickControlsAreLoaded() && position == SKELETON_POSITION -> VIEW_TYPE_SKELETON
        position == themePosition() -> VIEW_TYPE_THEME
        position == languagePosition() -> VIEW_TYPE_LANGUAGE
        position == portalPosition() -> VIEW_TYPE_PORTAL
        position == agentPosition() -> VIEW_TYPE_AGENT
        !quickControlsAreLoaded() -> VIEW_TYPE_WIRELESS_ADB
        position == BRIGHTNESS_POSITION -> VIEW_TYPE_BRIGHTNESS
        position == wirelessAdbPosition() -> VIEW_TYPE_WIRELESS_ADB
        else -> VIEW_TYPE_TOGGLE
    }

    override fun onCreateViewHolder(parent: ViewGroup, viewType: Int): RecyclerView.ViewHolder = when (viewType) {
        VIEW_TYPE_SKELETON -> SkeletonViewHolder(parent.context)
        VIEW_TYPE_BRIGHTNESS -> BrightnessViewHolder(parent.context, onIntent)
        VIEW_TYPE_TOGGLE -> ToggleViewHolder(parent.context, onIntent)
        VIEW_TYPE_THEME -> ThemeViewHolder(parent.context, onIntent)
        VIEW_TYPE_LANGUAGE -> LanguageViewHolder(parent.context, onIntent)
        VIEW_TYPE_WIRELESS_ADB -> WirelessAdbViewHolder(parent.context, onIntent)
        VIEW_TYPE_PORTAL -> PortalViewHolder(parent.context, onIntent)
        VIEW_TYPE_AGENT -> AgentViewHolder(parent.context, onIntent)
        else -> error("Unknown native quick controls view type: $viewType")
    }

    override fun onBindViewHolder(holder: RecyclerView.ViewHolder, position: Int) {
        when (holder) {
            is SkeletonViewHolder -> holder.bind(palette)
            is BrightnessViewHolder -> holder.bind(
                brightness = requireNotNull(presentation.brightness),
                busy = presentation.brightnessBusy,
                actionSucceeded = presentation.brightnessActionSucceeded,
                refreshFailed = quickControlsRefreshFailed,
                palette = palette,
            )
            is ToggleViewHolder -> holder.bind(presentation.toggles[position - TOGGLE_OFFSET], palette)
            is ThemeViewHolder -> holder.bind(themePresentation, palette)
            is LanguageViewHolder -> holder.bind(languagePresentation, palette)
            is WirelessAdbViewHolder -> holder.bind(wirelessAdbPresentation, palette)
            is PortalViewHolder -> holder.bind(portalPresentation, palette)
            is AgentViewHolder -> holder.bind(agentPresentation, palette)
        }
    }

    private fun quickControlsAreLoaded(): Boolean = presentation.brightness != null

    private fun themePosition(): Int = if (quickControlsAreLoaded()) {
        TOGGLE_OFFSET + presentation.toggles.size
    } else {
        INITIAL_THEME_POSITION
    }

    private fun languagePosition(): Int = themePosition() + 1

    private fun wirelessAdbPosition(): Int = languagePosition() + 1

    private fun portalPosition(): Int = wirelessAdbPosition() + 1

    private fun agentPosition(): Int = portalPosition() + 1

    private class SkeletonViewHolder(context: Context) : RecyclerView.ViewHolder(
        TextView(context).apply {
            gravity = Gravity.CENTER_VERTICAL
            minimumHeight = dp(context, SKELETON_MIN_HEIGHT_DP)
            text = context.getString(R.string.native_dock_loading)
            setPadding(dp(context, HORIZONTAL_PADDING_DP), 0, dp(context, HORIZONTAL_PADDING_DP), 0)
            setTextColor(Color.LTGRAY)
        },
    ) {
        fun bind(palette: NativeDockPalette) {
            (itemView as TextView).setTextColor(palette.secondaryText)
        }
    }

    private class BrightnessViewHolder(
        private val viewContext: Context,
        private val onIntent: (DockIntent) -> Unit,
    ) : RecyclerView.ViewHolder(LinearLayout(viewContext).apply {
        orientation = LinearLayout.VERTICAL
        setPadding(
            dp(viewContext, HORIZONTAL_PADDING_DP),
            dp(viewContext, 8),
            dp(viewContext, HORIZONTAL_PADDING_DP),
            dp(viewContext, 8),
        )
    }) {
        private val root = itemView as LinearLayout
        private val label = TextView(viewContext).apply {
            text = viewContext.getString(R.string.native_dock_quick_brightness)
            setTextColor(Color.WHITE)
        }
        private val slider = SeekBar(viewContext)
        private val mode = TextView(viewContext).apply { setTextColor(Color.LTGRAY) }
        private val action = TextView(viewContext).apply { setTextColor(Color.LTGRAY) }
        private var bound = false

        init {
            root.addView(label)
            root.addView(
                slider,
                LinearLayout.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT,
                    dp(viewContext, BRIGHTNESS_MIN_HEIGHT_DP),
                ),
            )
            root.addView(mode)
            root.addView(action)
            slider.setOnSeekBarChangeListener(object : SeekBar.OnSeekBarChangeListener {
                override fun onProgressChanged(seekBar: SeekBar, progress: Int, fromUser: Boolean) = Unit

                override fun onStartTrackingTouch(seekBar: SeekBar) = Unit

                override fun onStopTrackingTouch(seekBar: SeekBar) {
                    if (bound) onIntent(DockIntent.SetQuickBrightness(seekBar.progress.toString()))
                }
            })
        }

        fun bind(
            brightness: BrightnessState,
            busy: Boolean,
            actionSucceeded: Boolean?,
            refreshFailed: Boolean,
            palette: NativeDockPalette,
        ) {
            applyNativeDockCard(root, palette)
            bound = false
            slider.min = brightness.min
            slider.max = brightness.max
            slider.progress = brightness.level.coerceIn(brightness.min, brightness.max)
            slider.isEnabled = !busy
            label.setTextColor(palette.primaryText)
            mode.setTextColor(palette.secondaryText)
            action.setTextColor(palette.secondaryText)
            slider.progressTintList = ColorStateList.valueOf(palette.primaryText)
            slider.thumbTintList = ColorStateList.valueOf(palette.primaryText)
            val modeText = viewContext.getString(
                if (brightness.automatic) {
                    R.string.native_dock_quick_brightness_auto
                } else {
                    R.string.native_dock_quick_brightness_manual
                },
            )
            mode.text = modeText
            slider.contentDescription = viewContext.getString(R.string.native_dock_quick_brightness)
            ViewCompat.setStateDescription(
                slider,
                viewContext.getString(
                    R.string.native_dock_quick_brightness_status,
                    slider.progress,
                    modeText,
                ),
            )
            val feedback = actionFeedback(
                context = viewContext,
                label = viewContext.getString(R.string.native_dock_quick_brightness),
                momentary = false,
                succeeded = actionSucceeded,
            )
            action.text = if (feedback.isNotEmpty()) {
                feedback
            } else if (refreshFailed) {
                viewContext.getString(R.string.native_dock_quick_refresh_failed)
            } else {
                ""
            }
            action.visibility = if (action.text.isEmpty()) View.GONE else View.VISIBLE
            action.accessibilityLiveRegion = View.ACCESSIBILITY_LIVE_REGION_POLITE
            bound = true
        }
    }

    private class ToggleViewHolder(
        private val viewContext: Context,
        private val onIntent: (DockIntent) -> Unit,
    ) : RecyclerView.ViewHolder(LinearLayout(viewContext).apply {
        orientation = LinearLayout.VERTICAL
        gravity = Gravity.CENTER_HORIZONTAL
        minimumHeight = dp(viewContext, TOGGLE_MIN_HEIGHT_DP)
        setPadding(dp(viewContext, 6), dp(viewContext, 8), dp(viewContext, 6), dp(viewContext, 7))
    }) {
        private val root = itemView as LinearLayout
        private val symbol = TextView(viewContext).apply {
            id = R.id.native_dock_toggle_symbol
            gravity = Gravity.CENTER
            setTextSize(TypedValue.COMPLEX_UNIT_SP, 10f)
            setTypeface(typeface, Typeface.BOLD)
            importantForAccessibility = View.IMPORTANT_FOR_ACCESSIBILITY_NO
        }
        private val toggle = SwitchCompat(viewContext).apply {
            isAllCaps = false
            minimumHeight = dp(viewContext, CONTROL_TARGET_MIN_HEIGHT_DP)
            gravity = Gravity.CENTER
            setTextSize(TypedValue.COMPLEX_UNIT_SP, 11f)
            setTypeface(typeface, Typeface.BOLD)
            showText = false
            switchMinWidth = 0
            thumbDrawable = null
            trackDrawable = null
        }
        private val momentary = Button(viewContext).apply {
            isAllCaps = false
            minimumHeight = dp(viewContext, CONTROL_TARGET_MIN_HEIGHT_DP)
            gravity = Gravity.CENTER
            setTextSize(TypedValue.COMPLEX_UNIT_SP, 11f)
            setTypeface(typeface, Typeface.BOLD)
            backgroundTintList = ColorStateList.valueOf(Color.TRANSPARENT)
            stateListAnimator = null
        }
        private val state = TextView(viewContext).apply {
            gravity = Gravity.CENTER_HORIZONTAL
            setTextColor(Color.LTGRAY)
            setTextSize(TypedValue.COMPLEX_UNIT_SP, 9.5f)
            maxLines = 2
            importantForAccessibility = View.IMPORTANT_FOR_ACCESSIBILITY_NO
        }
        private val action = TextView(viewContext).apply {
            gravity = Gravity.CENTER_HORIZONTAL
            setTextSize(TypedValue.COMPLEX_UNIT_SP, 9.5f)
            setTextColor(Color.LTGRAY)
        }

        init {
            root.addView(
                symbol,
                LinearLayout.LayoutParams(
                    dp(viewContext, TOGGLE_SYMBOL_SIZE_DP),
                    dp(viewContext, TOGGLE_SYMBOL_SIZE_DP),
                ),
            )
            root.addView(toggle, LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT))
            root.addView(momentary, LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT))
            root.addView(state, LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT))
            root.addView(action, LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT))
        }

        fun bind(item: NativeQuickControlItem, palette: NativeDockPalette) {
            val control = if (item.momentary) momentary else toggle
            val inactiveControl = if (item.momentary) toggle else momentary
            inactiveControl.visibility = View.GONE
            control.visibility = View.VISIBLE
            control.text = viewContext.getString(item.label)
            control.isEnabled = item.available && !item.busy
            toggle.setTextColor(palette.primaryText)
            momentary.setTextColor(palette.primaryText)
            state.setTextColor(palette.secondaryText)
            action.setTextColor(palette.secondaryText)
            val style = nativeQuickTileStyle(
                enabled = item.enabled,
                momentary = item.momentary,
                available = item.available,
                palette = palette,
            )
            root.background = GradientDrawable().apply {
                setColor(style.surface)
                cornerRadius = dp(viewContext, TOGGLE_RADIUS_DP).toFloat()
                setStroke(dp(viewContext, 1), style.stroke)
            }
            root.alpha = if (item.available) 1f else UNAVAILABLE_ALPHA
            symbol.text = nativeQuickControlSymbol(item.key)
            symbol.setTextColor(style.symbolText)
            symbol.background = GradientDrawable().apply {
                shape = GradientDrawable.OVAL
                setColor(style.symbolSurface)
            }
            if (control is SwitchCompat) {
                control.isChecked = item.enabled
            }
            control.setOnClickListener {
                if (control is SwitchCompat) {
                    control.isChecked = item.enabled
                }
                onIntent(DockIntent.ToggleQuickControl(item.key))
            }
            val stateText = stateText(item)
            state.text = listOf(stateText, item.detail, item.error)
                .filter { it.isNotEmpty() }
                .joinToString("\n")
            ViewCompat.setStateDescription(control, stateText)
            control.contentDescription = viewContext.getString(item.label)
            action.text = actionFeedback(
                context = viewContext,
                label = viewContext.getString(item.label),
                momentary = item.momentary,
                succeeded = item.actionSucceeded,
            )
            action.visibility = if (action.text.isEmpty()) View.GONE else View.VISIBLE
            action.accessibilityLiveRegion = View.ACCESSIBILITY_LIVE_REGION_POLITE
        }

        private fun stateText(item: NativeQuickControlItem): String = when {
            item.busy -> viewContext.getString(R.string.native_dock_quick_state_busy)
            !item.available -> viewContext.getString(R.string.native_dock_quick_state_unavailable)
            item.momentary -> viewContext.getString(R.string.native_dock_quick_state_momentary)
            item.enabled -> viewContext.getString(R.string.native_dock_quick_state_on)
            else -> viewContext.getString(R.string.native_dock_quick_state_off)
        }
    }

    private class WirelessAdbViewHolder(
        private val viewContext: Context,
        private val onIntent: (DockIntent) -> Unit,
    ) : RecyclerView.ViewHolder(LinearLayout(viewContext).apply {
        orientation = LinearLayout.VERTICAL
        setPadding(
            dp(viewContext, HORIZONTAL_PADDING_DP),
            dp(viewContext, 8),
            dp(viewContext, HORIZONTAL_PADDING_DP),
            dp(viewContext, 8),
        )
    }) {
        private val root = itemView as LinearLayout
        private val title = TextView(viewContext).apply {
            text = viewContext.getString(R.string.native_dock_wireless_adb)
            setTextColor(Color.WHITE)
            importantForAccessibility = View.IMPORTANT_FOR_ACCESSIBILITY_NO
        }
        private val toggle = SwitchCompat(viewContext).apply {
            showText = false
            text = viewContext.getString(R.string.native_dock_wireless_adb)
            isAllCaps = false
            minimumHeight = dp(viewContext, CONTROL_TARGET_MIN_HEIGHT_DP)
        }
        private val state = TextView(viewContext).apply {
            setTextColor(Color.LTGRAY)
            importantForAccessibility = View.IMPORTANT_FOR_ACCESSIBILITY_NO
        }
        private val refresh = Button(viewContext).apply {
            text = viewContext.getString(R.string.native_dock_wireless_adb_refresh)
            isAllCaps = false
            minimumHeight = dp(viewContext, CONTROL_TARGET_MIN_HEIGHT_DP)
        }
        private val action = TextView(viewContext).apply { setTextColor(Color.LTGRAY) }

        init {
            root.addView(title)
            root.addView(toggle, LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT))
            root.addView(state, LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT))
            root.addView(refresh, LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT))
            root.addView(action, LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT))
        }

        fun bind(item: NativeWirelessAdbPresentation, palette: NativeDockPalette) {
            applyNativeDockCard(root, palette)
            val source = item.state
            val stateText = stateText(source, item.busy)
            val endpoint = source?.takeIf { it.active }?.let { "${it.ip}:${it.port}" }
            val bssid = source?.bssid?.takeIf(String::isNotEmpty)?.let {
                viewContext.getString(R.string.native_dock_wireless_adb_bssid, it)
            }
            val stateDescription = listOfNotNull(
                stateText,
                item.stale.takeIf { it }?.let { viewContext.getString(R.string.native_dock_state_stale) },
                endpoint,
                bssid,
            ).joinToString(", ")
            toggle.isChecked = source?.enabled == true
            toggle.isEnabled = source?.ok == true && item.busy == null
            title.setTextColor(palette.primaryText)
            toggle.setTextColor(palette.primaryText)
            state.setTextColor(palette.secondaryText)
            refresh.setTextColor(palette.primaryText)
            action.setTextColor(palette.secondaryText)
            toggle.contentDescription = viewContext.getString(R.string.native_dock_wireless_adb)
            ViewCompat.setStateDescription(toggle, stateDescription)
            toggle.setOnClickListener {
                toggle.isChecked = source?.enabled == true
                onIntent(DockIntent.SetWirelessAdbEnabled(source?.enabled != true))
            }
            refresh.isEnabled = item.busy == null
            refresh.contentDescription = viewContext.getString(R.string.native_dock_wireless_adb_refresh)
            refresh.setOnClickListener { onIntent(DockIntent.RefreshWirelessAdb) }
            state.text = listOfNotNull(
                stateText,
                item.stale.takeIf { it }?.let { viewContext.getString(R.string.native_dock_state_stale) },
                endpoint,
                bssid,
            ).joinToString("\n")
            action.text = when {
                item.busy != null -> ""
                item.actionSucceeded != null -> actionFeedback(
                    context = viewContext,
                    label = viewContext.getString(R.string.native_dock_wireless_adb),
                    momentary = false,
                    succeeded = item.actionSucceeded,
                )
                item.refreshFailed -> viewContext.getString(R.string.native_dock_wireless_adb_refresh_failed)
                else -> ""
            }
            action.visibility = if (action.text.isEmpty()) View.GONE else View.VISIBLE
            action.accessibilityLiveRegion = View.ACCESSIBILITY_LIVE_REGION_POLITE
        }

        private fun stateText(
            state: WirelessAdbState?,
            busy: DockWirelessAdbAction?,
        ): String = when {
            busy != null -> viewContext.getString(R.string.native_dock_quick_state_busy)
            state == null -> viewContext.getString(R.string.native_dock_wireless_adb_state_loading)
            !state.ok -> viewContext.getString(R.string.native_dock_quick_state_unavailable)
            state.active -> viewContext.getString(R.string.native_dock_wireless_adb_state_active)
            state.enabled -> viewContext.getString(R.string.native_dock_wireless_adb_state_waiting)
            else -> viewContext.getString(R.string.native_dock_quick_state_off)
        }
    }

    private class PortalViewHolder(
        private val viewContext: Context,
        private val onIntent: (DockIntent) -> Unit,
    ) : RecyclerView.ViewHolder(LinearLayout(viewContext).apply {
        orientation = LinearLayout.VERTICAL
        setPadding(
            dp(viewContext, HORIZONTAL_PADDING_DP),
            dp(viewContext, 8),
            dp(viewContext, HORIZONTAL_PADDING_DP),
            dp(viewContext, 8),
        )
    }) {
        private val root = itemView as LinearLayout
        private val title = TextView(viewContext).apply {
            text = viewContext.getString(R.string.native_dock_portal)
            setTextColor(Color.WHITE)
            importantForAccessibility = View.IMPORTANT_FOR_ACCESSIBILITY_NO
        }
        private val portalToggle = SwitchCompat(viewContext).apply {
            showText = false
            text = viewContext.getString(R.string.native_dock_portal_toggle)
            isAllCaps = false
            minimumHeight = dp(viewContext, CONTROL_TARGET_MIN_HEIGHT_DP)
        }
        private val autoStartToggle = SwitchCompat(viewContext).apply {
            showText = false
            text = viewContext.getString(R.string.native_dock_portal_auto_start)
            isAllCaps = false
            minimumHeight = dp(viewContext, CONTROL_TARGET_MIN_HEIGHT_DP)
        }
        private val state = TextView(viewContext).apply {
            setTextColor(Color.LTGRAY)
            importantForAccessibility = View.IMPORTANT_FOR_ACCESSIBILITY_NO
        }
        private val refresh = Button(viewContext).apply {
            text = viewContext.getString(R.string.native_dock_portal_refresh)
            isAllCaps = false
            minimumHeight = dp(viewContext, CONTROL_TARGET_MIN_HEIGHT_DP)
        }
        private val action = TextView(viewContext).apply { setTextColor(Color.LTGRAY) }

        init {
            root.addView(title)
            root.addView(portalToggle, LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT))
            root.addView(autoStartToggle, LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT))
            root.addView(state, LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT))
            root.addView(refresh, LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT))
            root.addView(action, LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT))
        }

        fun bind(item: NativePortalPresentation, palette: NativeDockPalette) {
            applyNativeDockCard(root, palette)
            val source = item.state
            val stateText = stateText(source, item.busy)
            val endpoint = source?.takeIf { it.running }?.url?.takeIf(String::isNotEmpty)
            val stateDescription = listOfNotNull(
                stateText,
                item.stale.takeIf { it }?.let { viewContext.getString(R.string.native_dock_state_stale) },
                endpoint,
            ).joinToString(", ")
            val controlsEnabled = source?.ok == true && item.busy == null
            portalToggle.isChecked = source?.running == true
            portalToggle.isEnabled = controlsEnabled
            autoStartToggle.isChecked = source?.autoStartEnabled == true
            autoStartToggle.isEnabled = controlsEnabled
            title.setTextColor(palette.primaryText)
            portalToggle.setTextColor(palette.primaryText)
            autoStartToggle.setTextColor(palette.primaryText)
            state.setTextColor(palette.secondaryText)
            refresh.setTextColor(palette.primaryText)
            action.setTextColor(palette.secondaryText)
            portalToggle.contentDescription = viewContext.getString(R.string.native_dock_portal_toggle)
            autoStartToggle.contentDescription = viewContext.getString(R.string.native_dock_portal_auto_start)
            ViewCompat.setStateDescription(portalToggle, stateDescription)
            ViewCompat.setStateDescription(autoStartToggle, stateDescription)
            portalToggle.setOnClickListener {
                portalToggle.isChecked = source?.running == true
                onIntent(DockIntent.SetPortalEnabled(source?.running != true))
            }
            autoStartToggle.setOnClickListener {
                autoStartToggle.isChecked = source?.autoStartEnabled == true
                onIntent(DockIntent.SetPortalAutoStartEnabled(source?.autoStartEnabled != true))
            }
            refresh.isEnabled = item.busy == null
            refresh.contentDescription = viewContext.getString(R.string.native_dock_portal_refresh)
            refresh.setOnClickListener { onIntent(DockIntent.RefreshPortal) }
            state.text = listOfNotNull(
                stateText,
                item.stale.takeIf { it }?.let { viewContext.getString(R.string.native_dock_state_stale) },
                endpoint,
            ).joinToString("\n")
            action.text = when {
                item.busy != null -> ""
                item.actionSucceeded == true -> viewContext.getString(R.string.native_dock_portal_action_requested)
                item.actionSucceeded == false -> actionFeedback(
                    context = viewContext,
                    label = viewContext.getString(R.string.native_dock_portal),
                    momentary = false,
                    succeeded = false,
                )
                item.refreshFailed -> viewContext.getString(R.string.native_dock_portal_refresh_failed)
                else -> ""
            }
            action.visibility = if (action.text.isEmpty()) View.GONE else View.VISIBLE
            action.accessibilityLiveRegion = View.ACCESSIBILITY_LIVE_REGION_POLITE
        }

        private fun stateText(state: PortalState?, busy: DockPortalAction?): String = when {
            busy != null -> viewContext.getString(R.string.native_dock_quick_state_busy)
            state == null -> viewContext.getString(R.string.native_dock_portal_state_loading)
            !state.ok -> viewContext.getString(R.string.native_dock_quick_state_unavailable)
            state.running -> viewContext.getString(R.string.native_dock_portal_state_running)
            else -> viewContext.getString(R.string.native_dock_quick_state_off)
        }
    }

    private class AgentViewHolder(
        private val viewContext: Context,
        private val onIntent: (DockIntent) -> Unit,
    ) : RecyclerView.ViewHolder(LinearLayout(viewContext).apply {
        orientation = LinearLayout.VERTICAL
        setPadding(
            dp(viewContext, HORIZONTAL_PADDING_DP),
            dp(viewContext, 8),
            dp(viewContext, HORIZONTAL_PADDING_DP),
            dp(viewContext, 8),
        )
    }) {
        private val root = itemView as LinearLayout
        private val title = TextView(viewContext).apply {
            text = viewContext.getString(R.string.native_dock_agent)
            setTextColor(Color.WHITE)
            importantForAccessibility = View.IMPORTANT_FOR_ACCESSIBILITY_NO
        }
        private val state = TextView(viewContext).apply {
            setTextColor(Color.LTGRAY)
            importantForAccessibility = View.IMPORTANT_FOR_ACCESSIBILITY_NO
        }
        private val provider = Spinner(viewContext).apply {
            contentDescription = viewContext.getString(R.string.native_dock_agent_provider)
            adapter = ArrayAdapter(
                viewContext,
                android.R.layout.simple_spinner_item,
                listOf(
                    viewContext.getString(R.string.native_dock_agent_provider_auto),
                    viewContext.getString(R.string.native_dock_agent_provider_mimo),
                    viewContext.getString(R.string.native_dock_agent_provider_deepseek),
                    viewContext.getString(R.string.native_dock_agent_provider_mock),
                ),
            ).also { it.setDropDownViewResource(android.R.layout.simple_spinner_dropdown_item) }
            minimumHeight = dp(viewContext, CONTROL_TARGET_MIN_HEIGHT_DP)
        }
        private val goal = EditText(viewContext).apply {
            hint = viewContext.getString(R.string.native_dock_agent_goal)
            contentDescription = viewContext.getString(R.string.native_dock_agent_goal)
            inputType = InputType.TYPE_CLASS_TEXT or InputType.TYPE_TEXT_FLAG_CAP_SENTENCES
            minimumHeight = dp(viewContext, CONTROL_TARGET_MIN_HEIGHT_DP)
            setOnFocusChangeListener { _, focused ->
                if (focused) onIntent(DockIntent.ExpandSheet)
            }
        }
        private val mimoSecret = secretInput(R.string.native_dock_agent_mimo_secret)
        private val deepSeekSecret = secretInput(R.string.native_dock_agent_deepseek_secret)
        private val activity = LinearLayout(viewContext).apply {
            orientation = LinearLayout.VERTICAL
        }
        private val save = Button(viewContext).apply {
            text = viewContext.getString(R.string.native_dock_agent_save)
            isAllCaps = false
            minimumHeight = dp(viewContext, CONTROL_TARGET_MIN_HEIGHT_DP)
        }
        private val start = Button(viewContext).apply {
            text = viewContext.getString(R.string.native_dock_agent_start)
            isAllCaps = false
            minimumHeight = dp(viewContext, CONTROL_TARGET_MIN_HEIGHT_DP)
        }
        private val stop = Button(viewContext).apply {
            text = viewContext.getString(R.string.native_dock_agent_stop)
            isAllCaps = false
            minimumHeight = dp(viewContext, CONTROL_TARGET_MIN_HEIGHT_DP)
        }
        private val refresh = Button(viewContext).apply {
            text = viewContext.getString(R.string.native_dock_agent_refresh)
            isAllCaps = false
            minimumHeight = dp(viewContext, CONTROL_TARGET_MIN_HEIGHT_DP)
        }
        private val action = TextView(viewContext).apply { setTextColor(Color.LTGRAY) }

        init {
            root.addView(title)
            root.addView(state, LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT))
            root.addView(provider, LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT))
            root.addView(goal, LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT))
            root.addView(mimoSecret, LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT))
            root.addView(deepSeekSecret, LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT))
            root.addView(activity, LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT))
            root.addView(save, LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT))
            root.addView(start, LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT))
            root.addView(stop, LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT))
            root.addView(refresh, LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT))
            root.addView(action, LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT))
        }

        fun bind(item: NativeAgentPresentation, palette: NativeDockPalette) {
            applyNativeDockCard(root, palette)
            val source = item.state
            val busy = item.busy != null
            val sourceConfig = source?.config
            if (!provider.hasFocus()) {
                provider.setSelection(providerIndex(sourceConfig?.provider.orEmpty()))
            }
            title.setTextColor(palette.primaryText)
            state.setTextColor(palette.secondaryText)
            provider.isEnabled = !busy
            provider.setBackgroundColor(Color.TRANSPARENT)
            goal.isEnabled = !busy
            mimoSecret.isEnabled = !busy
            deepSeekSecret.isEnabled = !busy
            save.isEnabled = !busy
            start.isEnabled = source?.ok == true && !source.running && !busy
            stop.isEnabled = source?.running == true && !busy && !item.knownInactive
            refresh.isEnabled = !busy
            save.setTextColor(palette.primaryText)
            start.setTextColor(palette.primaryText)
            stop.setTextColor(palette.primaryText)
            refresh.setTextColor(palette.primaryText)
            val stateDescription = listOfNotNull(
                stateText(source, item.busy),
                item.stale.takeIf { it }?.let { viewContext.getString(R.string.native_dock_state_stale) },
                source?.let(::providerLabel),
                source?.takeIf { it.maxSteps > 0 }?.let {
                    viewContext.getString(R.string.native_dock_agent_step, it.step, it.maxSteps)
                },
            ).joinToString(", ")
            ViewCompat.setStateDescription(start, stateDescription)
            ViewCompat.setStateDescription(stop, stateDescription)
            save.contentDescription = viewContext.getString(R.string.native_dock_agent_save)
            start.contentDescription = viewContext.getString(R.string.native_dock_agent_start)
            stop.contentDescription = viewContext.getString(R.string.native_dock_agent_stop)
            refresh.contentDescription = viewContext.getString(R.string.native_dock_agent_refresh)
            save.setOnClickListener {
                onIntent(DockIntent.SaveAgentConfig(takeConfig()))
            }
            start.setOnClickListener {
                val requestedGoal = goal.text.toString().trim()
                if (requestedGoal.isEmpty()) {
                    goal.error = viewContext.getString(R.string.native_dock_agent_goal_required)
                } else {
                    onIntent(DockIntent.StartAgent(requestedGoal, takeConfig()))
                }
            }
            stop.setOnClickListener { onIntent(DockIntent.StopAgent) }
            refresh.setOnClickListener { onIntent(DockIntent.RefreshAgent) }
            state.text = listOfNotNull(
                stateText(source, item.busy),
                item.stale.takeIf { it }?.let { viewContext.getString(R.string.native_dock_state_stale) },
                source?.let(::providerLabel),
                source?.takeIf { it.maxSteps > 0 }?.let {
                    viewContext.getString(R.string.native_dock_agent_step, it.step, it.maxSteps)
                },
                sourceConfig?.let(::credentialStatus),
            ).joinToString("\n")
            renderActivity(source?.transcript.orEmpty(), palette)
            action.text = when {
                busy -> ""
                item.actionSucceeded == true -> viewContext.getString(R.string.native_dock_agent_action_requested)
                item.actionSucceeded == false -> actionFeedback(
                    context = viewContext,
                    label = viewContext.getString(R.string.native_dock_agent),
                    momentary = false,
                    succeeded = false,
                )
                item.refreshFailed -> viewContext.getString(R.string.native_dock_agent_refresh_failed)
                else -> ""
            }
            action.visibility = if (action.text.isEmpty()) View.GONE else View.VISIBLE
            action.accessibilityLiveRegion = View.ACCESSIBILITY_LIVE_REGION_POLITE
        }

        private fun takeConfig(): AgentConfigUpdate {
            val firstSecret = mimoSecret.text.toString().takeIf { it.isNotBlank() }
            val secondSecret = deepSeekSecret.text.toString().takeIf { it.isNotBlank() }
            mimoSecret.text?.clear()
            deepSeekSecret.text?.clear()
            return AgentConfigUpdate(providerId(), firstSecret, secondSecret)
        }

        private fun secretInput(@StringRes label: Int): EditText = EditText(viewContext).apply {
            hint = viewContext.getString(label)
            contentDescription = viewContext.getString(label)
            inputType = InputType.TYPE_CLASS_TEXT or InputType.TYPE_TEXT_VARIATION_PASSWORD
            importantForAutofill = View.IMPORTANT_FOR_AUTOFILL_NO
            minimumHeight = dp(viewContext, CONTROL_TARGET_MIN_HEIGHT_DP)
            setOnFocusChangeListener { _, focused ->
                if (focused) onIntent(DockIntent.ExpandSheet)
            }
        }

        private fun renderActivity(entries: List<AgentTranscriptEntry>, palette: NativeDockPalette) {
            activity.removeAllViews()
            entries.forEach { entry ->
                activity.addView(TextView(viewContext).apply {
                    text = viewContext.getString(
                        R.string.native_dock_agent_activity,
                        entry.step,
                        activityStatusLabel(entry.status),
                        activityActionLabel(entry.action),
                    ).trim()
                    setTextColor(palette.secondaryText)
                })
            }
        }

        private fun activityStatusLabel(status: String): String = when (status) {
            "planning" -> viewContext.getString(R.string.native_dock_agent_activity_planning)
            "executed" -> viewContext.getString(R.string.native_dock_agent_activity_executed)
            "paused" -> viewContext.getString(R.string.native_dock_agent_activity_paused)
            "rechecking" -> viewContext.getString(R.string.native_dock_agent_activity_rechecking)
            else -> viewContext.getString(R.string.native_dock_agent_activity_processing)
        }

        private fun activityActionLabel(action: String): String = when (action) {
            "tap" -> viewContext.getString(R.string.native_dock_agent_action_tap)
            "swipe" -> viewContext.getString(R.string.native_dock_agent_action_swipe)
            "key" -> viewContext.getString(R.string.native_dock_agent_action_key)
            "wait" -> viewContext.getString(R.string.native_dock_agent_action_wait)
            "one_step" -> viewContext.getString(R.string.native_dock_agent_action_one_step)
            "node_action" -> viewContext.getString(R.string.native_dock_agent_action_node)
            "finish" -> viewContext.getString(R.string.native_dock_agent_action_finish)
            "ask_user" -> viewContext.getString(R.string.native_dock_agent_action_ask_user)
            else -> ""
        }

        private fun providerId(): String = when (provider.selectedItemPosition) {
            1 -> "mimo_v25_vision"
            2 -> "deepseek_text"
            3 -> "mock"
            else -> "auto"
        }

        private fun providerIndex(value: String): Int = when (value) {
            "mimo_v25_vision" -> 1
            "deepseek_text" -> 2
            "mock" -> 3
            else -> 0
        }

        private fun providerLabel(state: AgentState): String = when (
            state.config.selectedProvider.ifEmpty { state.config.provider }.ifEmpty { state.provider }
        ) {
            "mimo_v25_vision" -> viewContext.getString(R.string.native_dock_agent_provider_mimo)
            "deepseek_text" -> viewContext.getString(R.string.native_dock_agent_provider_deepseek)
            "mock" -> viewContext.getString(R.string.native_dock_agent_provider_mock)
            else -> viewContext.getString(R.string.native_dock_agent_provider_auto)
        }

        private fun credentialStatus(config: com.smartisax.browser.controls.AgentConfigState): String = when {
            config.mimoKeySet && config.deepSeekKeySet ->
                viewContext.getString(R.string.native_dock_agent_credentials_both_saved)
            config.mimoKeySet -> viewContext.getString(R.string.native_dock_agent_credentials_mimo_saved)
            config.deepSeekKeySet -> viewContext.getString(R.string.native_dock_agent_credentials_deepseek_saved)
            else -> viewContext.getString(R.string.native_dock_agent_credentials_none_saved)
        }

        private fun stateText(state: AgentState?, busy: DockAgentAction?): String = when {
            busy != null -> viewContext.getString(R.string.native_dock_quick_state_busy)
            state == null -> viewContext.getString(R.string.native_dock_agent_state_loading)
            !state.ok -> viewContext.getString(R.string.native_dock_quick_state_unavailable)
            state.state == "running" -> viewContext.getString(R.string.native_dock_agent_state_running)
            state.state == "stopping" -> viewContext.getString(R.string.native_dock_agent_state_stopping)
            state.state == "completed" -> viewContext.getString(R.string.native_dock_agent_state_completed)
            state.state == "paused" -> viewContext.getString(R.string.native_dock_agent_state_paused)
            else -> viewContext.getString(R.string.native_dock_quick_state_off)
        }
    }

    private class LanguageViewHolder(
        private val viewContext: Context,
        private val onIntent: (DockIntent) -> Unit,
    ) : RecyclerView.ViewHolder(LinearLayout(viewContext).apply {
        orientation = LinearLayout.VERTICAL
        setPadding(
            dp(viewContext, HORIZONTAL_PADDING_DP),
            dp(viewContext, 8),
            dp(viewContext, HORIZONTAL_PADDING_DP),
            dp(viewContext, 8),
        )
    }) {
        private val root = itemView as LinearLayout
        private val title = TextView(viewContext).apply {
            text = viewContext.getString(R.string.native_dock_language)
            setTextColor(Color.WHITE)
            importantForAccessibility = View.IMPORTANT_FOR_ACCESSIBILITY_NO
        }
        private val state = TextView(viewContext).apply {
            setTextColor(Color.LTGRAY)
            importantForAccessibility = View.IMPORTANT_FOR_ACCESSIBILITY_NO
        }
        private val openSettings = Button(viewContext).apply {
            text = viewContext.getString(R.string.native_dock_language_open_settings)
            isAllCaps = false
            minimumHeight = dp(viewContext, CONTROL_TARGET_MIN_HEIGHT_DP)
        }
        private val refresh = Button(viewContext).apply {
            text = viewContext.getString(R.string.native_dock_language_refresh)
            isAllCaps = false
            minimumHeight = dp(viewContext, CONTROL_TARGET_MIN_HEIGHT_DP)
        }
        private val action = TextView(viewContext).apply { setTextColor(Color.LTGRAY) }

        init {
            root.addView(title)
            root.addView(state, LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT))
            root.addView(openSettings, LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT))
            root.addView(refresh, LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT))
            root.addView(action, LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT))
        }

        fun bind(item: NativeLanguagePresentation, palette: NativeDockPalette) {
            applyNativeDockCard(root, palette)
            val source = item.state
            val stateText = stateText(source, item.busy)
            val stateDescription = listOfNotNull(
                stateText,
                item.stale.takeIf { it }?.let { viewContext.getString(R.string.native_dock_state_stale) },
            ).joinToString(", ")
            title.setTextColor(palette.primaryText)
            state.setTextColor(palette.secondaryText)
            openSettings.setTextColor(palette.primaryText)
            refresh.setTextColor(palette.primaryText)
            action.setTextColor(palette.secondaryText)
            openSettings.isEnabled = source?.ok == true && !item.busy
            openSettings.contentDescription = viewContext.getString(R.string.native_dock_language_open_settings)
            ViewCompat.setStateDescription(openSettings, stateDescription)
            openSettings.setOnClickListener { onIntent(DockIntent.OpenSystemLanguageSettings) }
            refresh.isEnabled = !item.busy
            refresh.contentDescription = viewContext.getString(R.string.native_dock_language_refresh)
            refresh.setOnClickListener { onIntent(DockIntent.RefreshLanguage) }
            state.text = listOfNotNull(
                stateText,
                item.stale.takeIf { it }?.let { viewContext.getString(R.string.native_dock_state_stale) },
            ).joinToString("\n")
            action.text = when {
                item.busy -> ""
                item.actionSucceeded == true -> viewContext.getString(R.string.native_dock_language_action_requested)
                item.actionSucceeded == false -> actionFeedback(
                    context = viewContext,
                    label = viewContext.getString(R.string.native_dock_language),
                    momentary = false,
                    succeeded = false,
                )
                item.refreshFailed -> viewContext.getString(R.string.native_dock_language_refresh_failed)
                else -> ""
            }
            action.visibility = if (action.text.isEmpty()) View.GONE else View.VISIBLE
            action.accessibilityLiveRegion = View.ACCESSIBILITY_LIVE_REGION_POLITE
        }

        private fun stateText(state: LanguageState?, busy: Boolean): String = when {
            busy -> viewContext.getString(R.string.native_dock_quick_state_busy)
            state == null -> viewContext.getString(R.string.native_dock_language_state_loading)
            !state.ok -> viewContext.getString(R.string.native_dock_quick_state_unavailable)
            state.primaryTag.isEmpty() -> viewContext.getString(R.string.native_dock_quick_state_unavailable)
            else -> state.primaryTag
        }
    }

    private class ThemeViewHolder(
        private val viewContext: Context,
        private val onIntent: (DockIntent) -> Unit,
    ) : RecyclerView.ViewHolder(LinearLayout(viewContext).apply {
        orientation = LinearLayout.VERTICAL
        setPadding(
            dp(viewContext, HORIZONTAL_PADDING_DP),
            dp(viewContext, 8),
            dp(viewContext, HORIZONTAL_PADDING_DP),
            dp(viewContext, 8),
        )
    }) {
        private val root = itemView as LinearLayout
        private val title = TextView(viewContext).apply {
            text = viewContext.getString(R.string.native_dock_theme)
            setTextColor(Color.WHITE)
            importantForAccessibility = View.IMPORTANT_FOR_ACCESSIBILITY_NO
        }
        private val toggle = SwitchCompat(viewContext).apply {
            showText = false
            text = viewContext.getString(R.string.native_dock_theme_dark)
            isAllCaps = false
            minimumHeight = dp(viewContext, CONTROL_TARGET_MIN_HEIGHT_DP)
        }
        private val state = TextView(viewContext).apply {
            setTextColor(Color.LTGRAY)
            importantForAccessibility = View.IMPORTANT_FOR_ACCESSIBILITY_NO
        }
        private val refresh = Button(viewContext).apply {
            text = viewContext.getString(R.string.native_dock_theme_refresh)
            isAllCaps = false
            minimumHeight = dp(viewContext, CONTROL_TARGET_MIN_HEIGHT_DP)
        }
        private val action = TextView(viewContext).apply { setTextColor(Color.LTGRAY) }

        init {
            root.addView(title)
            root.addView(toggle, LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT))
            root.addView(state, LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT))
            root.addView(refresh, LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT))
            root.addView(action, LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT))
        }

        fun bind(item: NativeThemePresentation, palette: NativeDockPalette) {
            applyNativeDockCard(root, palette)
            val source = item.state
            val stateText = stateText(source, item.busy)
            val stateDescription = listOfNotNull(
                stateText,
                item.stale.takeIf { it }?.let { viewContext.getString(R.string.native_dock_state_stale) },
            ).joinToString(", ")
            toggle.isChecked = source?.mode == ThemeHeadingContract.DARK
            toggle.isEnabled = source?.ok == true && !item.busy
            title.setTextColor(palette.primaryText)
            toggle.setTextColor(palette.primaryText)
            state.setTextColor(palette.secondaryText)
            refresh.setTextColor(palette.primaryText)
            action.setTextColor(palette.secondaryText)
            toggle.contentDescription = viewContext.getString(R.string.native_dock_theme)
            ViewCompat.setStateDescription(toggle, stateDescription)
            toggle.setOnClickListener {
                toggle.isChecked = source?.mode == ThemeHeadingContract.DARK
                onIntent(DockIntent.SetThemeDark(source?.mode != ThemeHeadingContract.DARK))
            }
            refresh.isEnabled = !item.busy
            refresh.contentDescription = viewContext.getString(R.string.native_dock_theme_refresh)
            refresh.setOnClickListener { onIntent(DockIntent.RefreshTheme) }
            state.text = listOfNotNull(
                stateText,
                item.stale.takeIf { it }?.let { viewContext.getString(R.string.native_dock_state_stale) },
            ).joinToString("\n")
            action.text = when {
                item.busy -> ""
                item.actionSucceeded != null -> actionFeedback(
                    context = viewContext,
                    label = viewContext.getString(R.string.native_dock_theme),
                    momentary = false,
                    succeeded = item.actionSucceeded,
                ).takeIf { !item.actionSucceeded }
                    ?: viewContext.getString(R.string.native_dock_theme_action_requested)
                item.refreshFailed -> viewContext.getString(R.string.native_dock_theme_refresh_failed)
                else -> ""
            }
            action.visibility = if (action.text.isEmpty()) View.GONE else View.VISIBLE
            action.accessibilityLiveRegion = View.ACCESSIBILITY_LIVE_REGION_POLITE
        }

        private fun stateText(state: ThemeState?, busy: Boolean): String = when {
            busy -> viewContext.getString(R.string.native_dock_quick_state_busy)
            state == null -> viewContext.getString(R.string.native_dock_theme_state_loading)
            !state.ok -> viewContext.getString(R.string.native_dock_quick_state_unavailable)
            state.mode == ThemeHeadingContract.DARK -> viewContext.getString(R.string.native_dock_theme_dark)
            else -> viewContext.getString(R.string.native_dock_theme_light)
        }
    }

    private companion object {
        const val SKELETON_POSITION = 0
        const val BRIGHTNESS_POSITION = 0
        const val TOGGLE_OFFSET = 1
        const val INITIAL_THEME_POSITION = 1
        const val INITIAL_ITEM_COUNT = 6
        const val VIEW_TYPE_SKELETON = 0
        const val VIEW_TYPE_BRIGHTNESS = 1
        const val VIEW_TYPE_TOGGLE = 2
        const val VIEW_TYPE_THEME = 3
        const val VIEW_TYPE_LANGUAGE = 4
        const val VIEW_TYPE_WIRELESS_ADB = 5
        const val VIEW_TYPE_PORTAL = 6
        const val VIEW_TYPE_AGENT = 7
        const val SKELETON_ID = Long.MIN_VALUE
        const val BRIGHTNESS_ID = Long.MIN_VALUE + 1
        const val THEME_ID = Long.MIN_VALUE + 2
        const val WIRELESS_ADB_ID = Long.MIN_VALUE + 3
        const val LANGUAGE_ID = Long.MIN_VALUE + 4
        const val PORTAL_ID = Long.MIN_VALUE + 5
        const val AGENT_ID = Long.MIN_VALUE + 6
        const val SKELETON_MIN_HEIGHT_DP = 160
        const val BRIGHTNESS_MIN_HEIGHT_DP = 48
        const val CONTROL_TARGET_MIN_HEIGHT_DP = 48
        const val TOGGLE_MIN_HEIGHT_DP = 112
        const val TOGGLE_SYMBOL_SIZE_DP = 32
        const val TOGGLE_RADIUS_DP = 8
        const val UNAVAILABLE_ALPHA = 0.55f
        const val HORIZONTAL_PADDING_DP = 20

        fun dp(context: Context, value: Int): Int =
            (value * context.resources.displayMetrics.density).toInt()
    }
}

private fun actionFeedback(
    context: Context,
    label: String,
    momentary: Boolean,
    succeeded: Boolean?,
): String = when (succeeded) {
    true -> context.getString(
        if (momentary) {
            R.string.native_dock_quick_action_requested
        } else {
            R.string.native_dock_quick_action_updated
        },
        label,
    )
    false -> context.getString(R.string.native_dock_quick_action_failed, label)
    null -> ""
}
