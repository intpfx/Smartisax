package com.smartisax.browser.ui.shell

import android.content.Context
import android.graphics.Color
import android.view.View
import android.view.ViewGroup
import android.widget.Button
import android.widget.EditText
import android.widget.FrameLayout
import android.widget.TextView
import androidx.appcompat.widget.SwitchCompat
import androidx.core.view.ViewCompat
import androidx.test.core.app.ApplicationProvider
import com.smartisax.browser.R
import com.smartisax.browser.controls.BrightnessState
import com.smartisax.browser.controls.AgentConfigState
import com.smartisax.browser.controls.AgentState
import com.smartisax.browser.controls.AgentTranscriptEntry
import com.smartisax.browser.controls.ControlAction
import com.smartisax.browser.controls.LanguageState
import com.smartisax.browser.controls.PortalState
import com.smartisax.browser.controls.QuickControlsContract
import com.smartisax.browser.controls.QuickControlsState
import com.smartisax.browser.controls.QuickToggleState
import com.smartisax.browser.controls.ThemeState
import com.smartisax.browser.controls.WirelessAdbState
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner

@RunWith(RobolectricTestRunner::class)
class NativeQuickControlsAdapterTest {
    @Test
    fun presentationAlwaysUsesTheTypedContractOrderRatherThanSnapshotOrder() {
        val presentation = NativeQuickControlsPresentation.from(
            quickControls = QuickControlsState(
                brightness = BrightnessState(level = 140, automatic = false),
                toggles = listOf(
                    toggle("lockScreen", enabled = true, momentary = true),
                    toggle("wifi", enabled = true),
                ),
            ),
            busyKeys = emptySet(),
        )

        assertEquals(140, presentation.brightness?.level)
        assertEquals(QuickControlsContract.ORDERED_KEYS, presentation.toggles.map { it.key })
        assertTrue(presentation.toggles.first { it.key == "wifi" }.enabled)
        assertFalse(presentation.toggles.first { it.key == "bluetooth" }.available)
    }

    @Test
    fun presentationPreservesMomentaryAndPerControlBusySemantics() {
        val presentation = NativeQuickControlsPresentation.from(
            quickControls = QuickControlsState(
                brightness = BrightnessState(level = 40, automatic = true),
                toggles = listOf(
                    toggle("wifi", enabled = true),
                    toggle("screenshot", momentary = true),
                    toggle("lockScreen", momentary = true),
                ),
            ),
            busyKeys = setOf("wifi"),
        )

        val wifi = presentation.toggles.first { it.key == "wifi" }
        val screenshot = presentation.toggles.first { it.key == "screenshot" }
        val lockScreen = presentation.toggles.first { it.key == "lockScreen" }

        assertTrue(wifi.busy)
        assertFalse(screenshot.busy)
        assertTrue(screenshot.momentary)
        assertTrue(lockScreen.momentary)
        assertFalse(screenshot.enabled)
    }

    @Test
    fun adapterUsesSwitchesForStatefulControlsAndButtonsForMomentaryActions() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val intents = mutableListOf<DockIntent>()
        val adapter = NativeQuickControlsAdapter(intents::add)
        adapter.render(
            quickControls = QuickControlsState(
                brightness = BrightnessState(level = 40, automatic = false),
                toggles = listOf(
                    toggle("wifi", enabled = true),
                    toggle("screenshot", momentary = true),
                    toggle("lockScreen", momentary = true),
                ),
            ),
            busyKeys = emptySet(),
            error = "",
        )
        val parent = FrameLayout(context)

        assertEquals(26, adapter.itemCount)
        val wifi = adapter.bindAt(parent, 1)
        val screenshot = adapter.bindAt(parent, 19)

        val wifiSwitch = wifi.itemView.findFirst(SwitchCompat::class.java)
        assertTrue(wifiSwitch.isChecked)
        assertTrue(wifiSwitch.isEnabled)
        assertTrue(wifiSwitch.performClick())
        assertEquals(listOf(DockIntent.ToggleQuickControl("wifi")), intents)
        assertTrue(wifiSwitch.isChecked)

        assertTrue(screenshot.itemView.findVisibleButton().isEnabled)
        assertFalse(screenshot.itemView.findFirst(SwitchCompat::class.java).visibility == View.VISIBLE)
        screenshot.itemView.findVisibleButton().performClick()
        assertEquals(
            listOf(
                DockIntent.ToggleQuickControl("wifi"),
                DockIntent.ToggleQuickControl("screenshot"),
            ),
            intents,
        )
    }

    @Test
    fun quickControlTilesRestoreTheWebDockSymbolHierarchyAndSelectedSurface() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val adapter = NativeQuickControlsAdapter { }
        adapter.render(
            quickControls = QuickControlsState(
                brightness = BrightnessState(level = 40, automatic = false),
                toggles = listOf(toggle("wifi", enabled = true)),
            ),
            busyKeys = emptySet(),
            error = "",
            theme = ThemeState(ok = true, mode = "light", nightMode = 1),
        )

        val wifi = adapter.bindAt(FrameLayout(context), 1)
        val symbol = wifi.itemView.findViewById<TextView>(R.id.native_dock_toggle_symbol)
        val density = context.resources.displayMetrics.density
        val style = nativeQuickTileStyle(
            enabled = true,
            momentary = false,
            available = true,
            palette = nativeDockPalette("light"),
        )

        assertEquals("Wi", symbol.text)
        assertEquals(32f, symbol.layoutParams.width / density, 0.01f)
        assertEquals(Color.rgb(47, 125, 225), symbol.backgroundColor())
        assertEquals(Color.rgb(255, 255, 255), symbol.currentTextColor)
        assertEquals(Color.rgb(47, 125, 225), style.stroke)
        assertEquals(Color.rgb(220, 233, 248), style.surface)
    }

    @Test
    fun dockSwitchesUseVisibleLabelsWithoutR2PlatformOnOffText() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val adapter = NativeQuickControlsAdapter { }
        adapter.render(
            quickControls = QuickControlsState(
                brightness = BrightnessState(level = 40, automatic = false),
                toggles = listOf(toggle("wifi", enabled = true)),
            ),
            busyKeys = emptySet(),
            error = "",
        )
        val parent = FrameLayout(context)
        val switches = listOf(1, 21, 23, 24)
            .flatMap { position -> adapter.bindAt(parent, position).itemView.visibleSwitches() }

        assertEquals(5, switches.size)
        assertTrue(switches.all { !it.showText })
    }

    @Test
    fun momentaryRejectionUsesLocalizedFeedbackWithoutExposingBackendOutputToTalkBack() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val adapter = NativeQuickControlsAdapter { }
        adapter.render(
            quickControls = QuickControlsState(
                brightness = BrightnessState(level = 40, automatic = false),
                toggles = listOf(toggle("screenshot", momentary = true)),
                actionKey = "screenshot",
                action = ControlAction("test", 1, "user_locked"),
            ),
            busyKeys = emptySet(),
            error = "",
        )

        val screenshot = adapter.bindAt(FrameLayout(context), 19)
        val action = screenshot.itemView.findVisibleButton()
        val expectedFeedback = context.getString(
            R.string.native_dock_quick_action_failed,
            context.getString(R.string.native_dock_quick_screenshot),
        )

        assertEquals(
            context.getString(R.string.native_dock_quick_state_momentary),
            ViewCompat.getStateDescription(action),
        )
        assertEquals(context.getString(R.string.native_dock_quick_screenshot), action.contentDescription)
        assertTrue(screenshot.itemView.hasText(expectedFeedback))
        assertFalse(action.contentDescription.toString().contains("user_locked"))
    }

    @Test
    fun wirelessAdbCardUsesTypedStateWithoutExposingControllerDiagnostics() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val intents = mutableListOf<DockIntent>()
        val adapter = NativeQuickControlsAdapter(intents::add)
        adapter.render(
            quickControls = QuickControlsState(
                brightness = BrightnessState(level = 40, automatic = false),
                toggles = emptyList(),
            ),
            busyKeys = emptySet(),
            error = "",
            wirelessAdb = WirelessAdbState(
                ok = true,
                backend = "root_backend",
                enabled = true,
                ip = "192.168.1.8",
                bssid = "aa:bb:cc:dd:ee:ff",
                port = 5555,
                rawPort = "5555",
                statusExit = 0,
                log = "sensitive controller log",
            ),
            wirelessAdbBusy = null,
            wirelessAdbStale = true,
            wirelessAdbError = "sensitive refresh exception",
        )
        val parent = FrameLayout(context)

        assertEquals(26, adapter.itemCount)
        assertTrue(adapter.isFullWidth(23))
        val card = adapter.bindAt(parent, 23)
        val wirelessSwitch = card.itemView.findFirst(SwitchCompat::class.java)
        val refresh = card.itemView.findVisibleButton()

        assertTrue(wirelessSwitch.isChecked)
        assertTrue(wirelessSwitch.isEnabled)
        assertEquals(context.getString(R.string.native_dock_wireless_adb), wirelessSwitch.contentDescription)
        assertTrue(card.itemView.hasTextFragment("192.168.1.8:5555"))
        assertTrue(card.itemView.hasTextFragment(context.getString(R.string.native_dock_state_stale)))
        assertTrue(card.itemView.hasText(context.getString(R.string.native_dock_wireless_adb_refresh_failed)))
        assertFalse(card.itemView.hasTextFragment("root_backend"))
        assertFalse(card.itemView.hasTextFragment("sensitive controller log"))
        assertFalse(card.itemView.hasTextFragment("sensitive refresh exception"))

        assertTrue(wirelessSwitch.performClick())
        assertTrue(wirelessSwitch.isChecked)
        assertTrue(refresh.performClick())
        assertEquals(
            listOf(
                DockIntent.SetWirelessAdbEnabled(false),
                DockIntent.RefreshWirelessAdb,
            ),
            intents,
        )
    }

    @Test
    fun themeCardUsesTypedStateBeforeQuickControlsLoadWithoutExposingControllerDiagnostics() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val intents = mutableListOf<DockIntent>()
        val adapter = NativeQuickControlsAdapter(intents::add)
        adapter.render(
            quickControls = null,
            busyKeys = emptySet(),
            error = "quick controls unavailable",
            theme = ThemeState(
                ok = true,
                mode = "dark",
                nightMode = 2,
                error = "sensitive theme controller detail",
            ),
            themeBusy = false,
            themeError = "sensitive theme request failure",
        )

        assertEquals(6, adapter.itemCount)
        assertTrue(adapter.isFullWidth(1))
        val card = adapter.bindAt(FrameLayout(context), 1)
        val themeSwitch = card.itemView.findFirst(SwitchCompat::class.java)
        val refresh = card.itemView.findVisibleButton()

        assertTrue(themeSwitch.isChecked)
        assertTrue(themeSwitch.isEnabled)
        assertEquals(context.getString(R.string.native_dock_theme), themeSwitch.contentDescription)
        assertTrue(card.itemView.hasText(context.getString(R.string.native_dock_theme_dark)))
        assertTrue(card.itemView.hasText(context.getString(R.string.native_dock_theme_refresh_failed)))
        assertFalse(card.itemView.hasTextFragment("sensitive theme controller detail"))
        assertFalse(card.itemView.hasTextFragment("sensitive theme request failure"))

        assertTrue(themeSwitch.performClick())
        assertTrue(themeSwitch.isChecked)
        assertTrue(refresh.performClick())
        assertEquals(
            listOf(DockIntent.SetThemeDark(false), DockIntent.RefreshTheme),
            intents,
        )
    }

    @Test
    fun languageCardUsesTheObservedSystemLocaleAndPublicSettingsIntentWithoutExposingDiagnostics() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val intents = mutableListOf<DockIntent>()
        val adapter = NativeQuickControlsAdapter(intents::add)
        adapter.render(
            quickControls = null,
            busyKeys = emptySet(),
            error = "quick controls unavailable",
            language = LanguageState(
                ok = true,
                primaryTag = "zh-Hans-CN",
                localeTags = listOf("zh-Hans-CN", "en-US"),
                error = "sensitive locale backend detail",
            ),
            languageError = "sensitive locale request failure",
        )

        assertEquals(6, adapter.itemCount)
        assertTrue(adapter.isFullWidth(2))
        val card = adapter.bindAt(FrameLayout(context), 2)
        val buttons = card.itemView.visibleButtons()

        assertTrue(card.itemView.hasTextFragment("zh-Hans-CN"))
        assertTrue(card.itemView.hasText(context.getString(R.string.native_dock_language_refresh_failed)))
        assertFalse(card.itemView.hasTextFragment("sensitive locale backend detail"))
        assertFalse(card.itemView.hasTextFragment("sensitive locale request failure"))

        assertTrue(buttons[0].performClick())
        assertTrue(buttons[1].performClick())
        assertEquals(
            listOf(DockIntent.OpenSystemLanguageSettings, DockIntent.RefreshLanguage),
            intents,
        )
    }

    @Test
    fun wirelessAdbCardShowsAnEndpointOnlyForTheTypedActiveState() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val adapter = NativeQuickControlsAdapter { }
        adapter.render(
            quickControls = QuickControlsState(
                brightness = BrightnessState(level = 40, automatic = false),
                toggles = emptyList(),
            ),
            busyKeys = emptySet(),
            error = "",
            wirelessAdb = WirelessAdbState(
                ok = true,
                backend = "test",
                enabled = true,
                ip = "192.168.1.8",
                bssid = "",
                port = 0,
                rawPort = "",
                statusExit = 0,
                log = "",
            ),
            wirelessAdbBusy = DockWirelessAdbAction.ENABLE,
            wirelessAdbError = "",
        )

        val card = adapter.bindAt(FrameLayout(context), 23)
        val wirelessSwitch = card.itemView.findFirst(SwitchCompat::class.java)
        val refresh = card.itemView.findVisibleButton()

        assertFalse(card.itemView.hasTextFragment("192.168.1.8:0"))
        assertEquals(
            context.getString(R.string.native_dock_quick_state_busy),
            ViewCompat.getStateDescription(wirelessSwitch),
        )
        assertFalse(wirelessSwitch.isEnabled)
        assertFalse(refresh.isEnabled)
    }

    @Test
    fun wirelessAdbCardRemainsAvailableWhenQuickControlsAreStillLoading() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val adapter = NativeQuickControlsAdapter { }
        adapter.render(
            quickControls = null,
            busyKeys = emptySet(),
            error = "quick controls unavailable",
            wirelessAdb = WirelessAdbState(
                ok = true,
                backend = "test",
                enabled = true,
                ip = "192.168.1.8",
                bssid = "",
                port = 5555,
                rawPort = "5555",
                statusExit = 0,
                log = "",
            ),
            wirelessAdbBusy = null,
            wirelessAdbError = "",
        )

        assertEquals(6, adapter.itemCount)
        assertTrue(adapter.isFullWidth(3))
        val card = adapter.bindAt(FrameLayout(context), 3)

        assertTrue(card.itemView.findFirst(SwitchCompat::class.java).isChecked)
        assertTrue(card.itemView.hasTextFragment("192.168.1.8:5555"))
    }

    @Test
    fun wirelessAdbActionFailureUsesLocalizedActionFeedbackInsteadOfRefreshFeedback() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val adapter = NativeQuickControlsAdapter { }
        adapter.render(
            quickControls = QuickControlsState(
                brightness = BrightnessState(level = 40, automatic = false),
                toggles = emptyList(),
            ),
            busyKeys = emptySet(),
            error = "",
            wirelessAdb = WirelessAdbState(
                ok = false,
                backend = "root",
                enabled = false,
                ip = "",
                bssid = "",
                port = 0,
                rawPort = "",
                statusExit = 125,
                log = "sensitive action failure",
            ),
            wirelessAdbBusy = null,
            wirelessAdbActionSucceeded = false,
            wirelessAdbError = "wireless_adb_action_failed",
        )

        val card = adapter.bindAt(FrameLayout(context), 23)
        val expected = context.getString(
            R.string.native_dock_quick_action_failed,
            context.getString(R.string.native_dock_wireless_adb),
        )

        assertTrue(card.itemView.hasText(expected))
        assertFalse(card.itemView.hasText(context.getString(R.string.native_dock_wireless_adb_refresh_failed)))
        assertFalse(card.itemView.hasTextFragment("sensitive action failure"))
    }

    @Test
    fun portalCardUsesOnlyTheSafeTypedEndpointAndNeverRendersPairingOrBackendDiagnostics() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val intents = mutableListOf<DockIntent>()
        val adapter = NativeQuickControlsAdapter(intents::add)
        adapter.render(
            quickControls = QuickControlsState(
                brightness = BrightnessState(level = 40, automatic = false),
                toggles = emptyList(),
            ),
            busyKeys = emptySet(),
            error = "",
            portal = PortalState(
                ok = true,
                running = true,
                autoStartEnabled = true,
                url = "http://192.0.2.2:37601/",
                error = "pairing code 123456; internal service detail",
            ),
            portalStale = true,
            portalError = "sensitive native request failure",
        )

        assertEquals(26, adapter.itemCount)
        assertTrue(adapter.isFullWidth(24))
        val card = adapter.bindAt(FrameLayout(context), 24)
        val switches = card.itemView.visibleSwitches()
        val refresh = card.itemView.findVisibleButton()

        assertEquals(2, switches.size)
        assertTrue(switches[0].isChecked)
        assertTrue(switches[1].isChecked)
        assertTrue(card.itemView.hasTextFragment("http://192.0.2.2:37601/"))
        assertTrue(card.itemView.hasTextFragment(context.getString(R.string.native_dock_state_stale)))
        assertTrue(card.itemView.hasText(context.getString(R.string.native_dock_portal_refresh_failed)))
        assertFalse(card.itemView.hasTextFragment("123456"))
        assertFalse(card.itemView.hasTextFragment("internal service detail"))
        assertFalse(card.itemView.hasTextFragment("sensitive native request failure"))

        assertTrue(switches[0].performClick())
        assertTrue(switches[1].performClick())
        assertTrue(refresh.performClick())
        assertEquals(
            listOf(
                DockIntent.SetPortalEnabled(false),
                DockIntent.SetPortalAutoStartEnabled(false),
                DockIntent.RefreshPortal,
            ),
            intents,
        )
    }

    @Test
    fun agentCardUsesStablePlacementTypedActionsAndClearsCredentialInputsImmediately() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val intents = mutableListOf<DockIntent>()
        val adapter = NativeQuickControlsAdapter(intents::add)
        adapter.render(
            quickControls = QuickControlsState(
                brightness = BrightnessState(level = 40, automatic = false),
                toggles = emptyList(),
            ),
            busyKeys = emptySet(),
            error = "",
            agent = agentState(running = false),
            agentStale = true,
            agentError = "sensitive runtime failure and request context",
        )

        assertEquals(26, adapter.itemCount)
        assertTrue(adapter.isFullWidth(25))
        assertEquals(Long.MIN_VALUE + 6, adapter.getItemId(25))
        val card = adapter.bindAt(FrameLayout(context), 25)
        val fields = card.itemView.visibleEditTexts()
        val buttons = card.itemView.visibleButtons()

        assertEquals(3, fields.size)
        assertEquals(4, buttons.size)
        assertTrue(card.itemView.hasTextFragment(context.getString(R.string.native_dock_agent_credentials_mimo_saved)))
        assertTrue(card.itemView.hasTextFragment(context.getString(R.string.native_dock_state_stale)))
        assertTrue(card.itemView.hasTextFragment(context.getString(
            R.string.native_dock_agent_activity,
            1,
            context.getString(R.string.native_dock_agent_activity_executed),
            context.getString(R.string.native_dock_agent_action_tap),
        ).trim()))
        assertFalse(card.itemView.hasTextFragment("sensitive runtime failure"))
        assertFalse(card.itemView.hasTextFragment("request context"))

        assertTrue(fields[1].requestFocus())
        assertTrue(fields[2].requestFocus())
        assertEquals(listOf(DockIntent.ExpandSheet, DockIntent.ExpandSheet), intents)
        intents.clear()

        fields[1].setText("first-secret")
        fields[2].setText("second-secret")
        assertTrue(buttons[0].performClick())
        val save = intents.removeAt(0) as DockIntent.SaveAgentConfig
        assertEquals("mimo_v25_vision", save.config.provider)
        assertEquals("first-secret", save.config.mimoApiKey)
        assertEquals("second-secret", save.config.deepSeekApiKey)
        assertTrue(fields[1].text.isEmpty())
        assertTrue(fields[2].text.isEmpty())

        fields[0].setText("inspect settings")
        fields[1].setText("replacement-secret")
        assertTrue(buttons[1].performClick())
        val start = intents.removeAt(0) as DockIntent.StartAgent
        assertEquals("inspect settings", start.goal)
        assertEquals("replacement-secret", start.config.mimoApiKey)
        assertTrue(fields[1].text.isEmpty())

        adapter.render(
            quickControls = QuickControlsState(
                brightness = BrightnessState(level = 40, automatic = false),
                toggles = emptyList(),
            ),
            busyKeys = emptySet(),
            error = "",
            agent = agentState(running = true),
        )
        val runningCard = adapter.bindAt(FrameLayout(context), 25)
        val runningButtons = runningCard.itemView.visibleButtons()
        assertTrue(runningButtons[2].isEnabled)
        assertTrue(runningButtons[2].performClick())
        assertTrue(runningButtons[3].performClick())
        assertEquals(listOf(DockIntent.StopAgent, DockIntent.RefreshAgent), intents)

        adapter.render(
            quickControls = QuickControlsState(
                brightness = BrightnessState(level = 40, automatic = false),
                toggles = emptyList(),
            ),
            busyKeys = emptySet(),
            error = "",
            agent = agentState(running = true),
            agentStale = true,
        )
        assertTrue(adapter.bindAt(FrameLayout(context), 25).itemView.visibleButtons()[2].isEnabled)

        adapter.render(
            quickControls = QuickControlsState(
                brightness = BrightnessState(level = 40, automatic = false),
                toggles = emptyList(),
            ),
            busyKeys = emptySet(),
            error = "",
            agent = agentState(running = true),
            agentStale = true,
            agentKnownInactive = true,
        )
        assertFalse(adapter.bindAt(FrameLayout(context), 25).itemView.visibleButtons()[2].isEnabled)
    }

    private fun NativeQuickControlsAdapter.bindAt(
        parent: ViewGroup,
        position: Int,
    ): androidx.recyclerview.widget.RecyclerView.ViewHolder =
        onCreateViewHolder(parent, getItemViewType(position)).also { holder ->
            onBindViewHolder(holder, position)
        }

    private fun <T : View> View.findFirst(type: Class<T>): T =
        findFirstOrNull(type) ?: error("No ${type.simpleName} found")

    private fun <T : View> View.findFirstOrNull(type: Class<T>): T? = when {
        type.isInstance(this) -> type.cast(this)
        this is ViewGroup -> (0 until childCount)
            .asSequence()
            .mapNotNull { getChildAt(it).findFirstOrNull(type) }
            .firstOrNull()
        else -> null
    }

    private fun View.findVisibleButton(): Button = when {
        this is Button && this !is SwitchCompat && visibility == View.VISIBLE -> this
        this is ViewGroup -> (0 until childCount)
            .asSequence()
            .mapNotNull { getChildAt(it).findVisibleButtonOrNull() }
            .firstOrNull()
            ?: error("No visible Button found")
        else -> error("No visible Button found")
    }

    private fun View.findVisibleButtonOrNull(): Button? = when {
        this is Button && this !is SwitchCompat && visibility == View.VISIBLE -> this
        this is ViewGroup -> (0 until childCount)
            .asSequence()
            .mapNotNull { getChildAt(it).findVisibleButtonOrNull() }
            .firstOrNull()
        else -> null
    }

    private fun View.visibleButtons(): List<Button> = when {
        this is Button && this !is SwitchCompat && visibility == View.VISIBLE -> listOf(this)
        this is ViewGroup -> (0 until childCount).flatMap { getChildAt(it).visibleButtons() }
        else -> emptyList()
    }

    private fun View.visibleSwitches(): List<SwitchCompat> = when {
        this is SwitchCompat && visibility == View.VISIBLE -> listOf(this)
        this is ViewGroup -> (0 until childCount).flatMap { getChildAt(it).visibleSwitches() }
        else -> emptyList()
    }

    private fun View.visibleEditTexts(): List<EditText> = when {
        this is EditText && visibility == View.VISIBLE -> listOf(this)
        this is ViewGroup -> (0 until childCount).flatMap { getChildAt(it).visibleEditTexts() }
        else -> emptyList()
    }

    private fun View.hasText(expected: String): Boolean = when {
        this is android.widget.TextView && text == expected -> true
        this is ViewGroup -> (0 until childCount).any { getChildAt(it).hasText(expected) }
        else -> false
    }

    private fun View.hasTextFragment(expected: String): Boolean = when {
        this is android.widget.TextView && text.contains(expected) -> true
        this is ViewGroup -> (0 until childCount).any { getChildAt(it).hasTextFragment(expected) }
        else -> false
    }

    private fun View.backgroundColor(): Int =
        requireNotNull((background as android.graphics.drawable.GradientDrawable).color).defaultColor

    private fun toggle(
        key: String,
        enabled: Boolean = false,
        available: Boolean = true,
        momentary: Boolean = false,
    ): QuickToggleState = QuickToggleState(
        key = key,
        enabled = enabled,
        available = available,
        momentary = momentary,
    )

    private fun agentState(running: Boolean): AgentState = AgentState(
        ok = true,
        state = if (running) "running" else "idle",
        running = running,
        provider = "mimo_v25_vision",
        step = 1,
        maxSteps = 5,
        config = AgentConfigState(
            provider = "mimo_v25_vision",
            selectedProvider = "mimo_v25_vision",
            mimoKeySet = true,
        ),
        transcript = listOf(AgentTranscriptEntry(1, "executed", "tap")),
        messageKind = "untrusted runtime content",
    )
}
