package com.smartisax.browser.ui.shell

import com.smartisax.browser.controls.BrightnessState
import com.smartisax.browser.controls.AgentConfigState
import com.smartisax.browser.controls.AgentConfigUpdate
import com.smartisax.browser.controls.AgentState
import com.smartisax.browser.controls.AgentTranscriptEntry
import com.smartisax.browser.controls.ControlAction
import com.smartisax.browser.controls.LanguageState
import com.smartisax.browser.controls.PortalState
import com.smartisax.browser.controls.QuickControlsState
import com.smartisax.browser.controls.QuickToggleState
import com.smartisax.browser.controls.ThemeState
import com.smartisax.browser.controls.WirelessAdbState
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.advanceTimeBy
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

@OptIn(ExperimentalCoroutinesApi::class)
class ShellViewModelTest {
    @Test
    fun sheetIntentsReduceTheSingleRenderedSheetState() {
        val viewModel = ShellViewModel(FakeQuickControlsGateway())

        viewModel.dispatch(DockIntent.SheetStateChanged(NativeDockSheetState.COLLAPSED))
        viewModel.dispatch(DockIntent.SearchHeaderPressed)
        viewModel.dispatch(DockIntent.ExpandSheet)

        assertEquals(NativeDockSheetState.EXPANDED, viewModel.uiState.value.sheetState)
    }

    @Test
    fun savedSheetStateSeedsTheRecreatedViewModel() {
        val viewModel = ShellViewModel(
            quickControls = FakeQuickControlsGateway(),
            initialSheetState = NativeDockSheetState.COLLAPSED,
        )

        assertEquals(NativeDockSheetState.COLLAPSED, viewModel.uiState.value.sheetState)
    }

    @Test
    fun refreshPublishesTypedQuickControlsWithoutJsonAtTheUiBoundary() = runTest {
        val expected = quickControlsState("refresh")
        val gateway = FakeQuickControlsGateway(status = expected)
        val viewModel = ShellViewModel(gateway, StandardTestDispatcher(testScheduler))

        viewModel.dispatch(DockIntent.RefreshQuickControls)
        advanceUntilIdle()

        assertEquals(expected, viewModel.uiState.value.quickControls)
        assertTrue(viewModel.uiState.value.busyQuickControlKeys.isEmpty())
        assertEquals(1, gateway.statusCalls)
    }

    @Test
    fun togglePublishesTheControllerResultAndTracksTheAffectedKeyOnly() = runTest {
        val expected = quickControlsState("wifi")
        val gateway = FakeQuickControlsGateway(toggleResult = expected)
        val viewModel = ShellViewModel(gateway, StandardTestDispatcher(testScheduler))

        viewModel.dispatch(DockIntent.ToggleQuickControl("wifi"))
        advanceUntilIdle()

        assertEquals(expected, viewModel.uiState.value.quickControls)
        assertTrue(viewModel.uiState.value.busyQuickControlKeys.isEmpty())
        assertEquals(listOf("wifi"), gateway.toggleKeys)
    }

    @Test
    fun brightnessChangesCoalesceToTheLatestValueBeforeTheNextControllerWrite() = runTest {
        val gateway = FakeQuickControlsGateway()
        val viewModel = ShellViewModel(gateway, StandardTestDispatcher(testScheduler))

        viewModel.dispatch(DockIntent.SetQuickBrightness("30"))
        viewModel.dispatch(DockIntent.SetQuickBrightness("220"))
        advanceUntilIdle()

        assertEquals(listOf("220"), gateway.brightnessValues)
        assertEquals("brightness", viewModel.uiState.value.quickControls?.actionKey)
    }

    @Test
    fun wirelessAdbRefreshPublishesTheTypedControllerSnapshotWithoutJsonAtTheUiBoundary() = runTest {
        val expected = WirelessAdbState(
            ok = true,
            backend = "test",
            enabled = true,
            ip = "192.168.1.8",
            bssid = "aa:bb:cc:dd:ee:ff",
            port = 5555,
            rawPort = "5555",
            statusExit = 0,
            log = "",
        )
        val gateway = FakeWirelessAdbGateway(status = expected)
        val viewModel = ShellViewModel(
            quickControls = FakeQuickControlsGateway(),
            wirelessAdb = gateway,
            ioDispatcher = StandardTestDispatcher(testScheduler),
        )

        viewModel.dispatch(DockIntent.RefreshWirelessAdb)
        advanceUntilIdle()

        assertEquals(expected, viewModel.uiState.value.wirelessAdb)
        assertEquals(null, viewModel.uiState.value.wirelessAdbBusy)
        assertEquals(1, gateway.statusCalls)
    }

    @Test
    fun themeRefreshPublishesTheTypedControllerSnapshotWithoutJsonAtTheUiBoundary() = runTest {
        val expected = ThemeState(ok = true, mode = "dark", nightMode = 2)
        val gateway = FakeThemeGateway(status = expected)
        val viewModel = ShellViewModel(
            quickControls = FakeQuickControlsGateway(),
            theme = gateway,
            ioDispatcher = StandardTestDispatcher(testScheduler),
        )

        viewModel.dispatch(DockIntent.RefreshTheme)
        advanceUntilIdle()

        assertEquals(expected, viewModel.uiState.value.theme)
        assertFalse(viewModel.uiState.value.themeBusy)
        assertEquals(1, gateway.statusCalls)
    }

    @Test
    fun languageRefreshAndSettingsLaunchPublishTypedSnapshotsWithoutChangingTheLocaleOptimistically() = runTest {
        val observed = LanguageState(ok = true, primaryTag = "zh-Hans-CN", localeTags = listOf("zh-Hans-CN", "en-US"))
        val opened = observed.copy(action = "open_system_language_settings")
        val gateway = FakeLanguageGateway(status = observed, openResult = opened)
        val viewModel = ShellViewModel(
            quickControls = FakeQuickControlsGateway(),
            language = gateway,
            ioDispatcher = StandardTestDispatcher(testScheduler),
        )

        viewModel.dispatch(DockIntent.RefreshLanguage)
        viewModel.dispatch(DockIntent.OpenSystemLanguageSettings)
        advanceUntilIdle()

        assertEquals(observed.primaryTag, viewModel.uiState.value.language?.primaryTag)
        assertEquals(true, viewModel.uiState.value.languageActionSucceeded)
        assertEquals(listOf("status", "open"), gateway.calls)
        assertFalse(viewModel.uiState.value.languageBusy)
    }

    @Test
    fun failedLanguageRefreshRetainsTheLastSuccessfulStateAndMarksItStale() = runTest {
        val successful = LanguageState(ok = true, primaryTag = "en-US", localeTags = listOf("en-US"))
        val gateway = FakeLanguageGateway(status = successful)
        val viewModel = ShellViewModel(
            quickControls = FakeQuickControlsGateway(),
            language = gateway,
            ioDispatcher = StandardTestDispatcher(testScheduler),
        )

        viewModel.dispatch(DockIntent.RefreshLanguage)
        advanceUntilIdle()
        gateway.statusResult = LanguageState(
            ok = false,
            primaryTag = "",
            localeTags = emptyList(),
            error = "sensitive platform detail",
        )
        viewModel.dispatch(DockIntent.RefreshLanguage)
        advanceUntilIdle()

        assertEquals(successful, viewModel.uiState.value.language)
        assertTrue(viewModel.uiState.value.languageStale)
        assertTrue(viewModel.uiState.value.languageError.isNotEmpty())
    }

    @Test
    fun acceptedThemeMutationPreservesTheTypedGatewaySnapshotUntilConfigurationRefresh() = runTest {
        val gateway = FakeThemeGateway(
            status = ThemeState(ok = true, mode = "light", nightMode = 1),
            setResult = ThemeState(ok = true, mode = "light", nightMode = 2, action = "set_system_theme"),
        )
        val viewModel = ShellViewModel(
            quickControls = FakeQuickControlsGateway(),
            theme = gateway,
            ioDispatcher = StandardTestDispatcher(testScheduler),
        )

        viewModel.dispatch(DockIntent.SetThemeDark(true))
        advanceUntilIdle()

        assertEquals(listOf("dark"), gateway.setModes)
        assertEquals("light", viewModel.uiState.value.theme?.mode)
        assertEquals(true, viewModel.uiState.value.themeActionSucceeded)
        assertFalse(viewModel.uiState.value.themeBusy)
    }

    @Test
    fun failedThemeRefreshRetainsTheLastSuccessfulStateAndMarksItStale() = runTest {
        val successful = ThemeState(ok = true, mode = "dark", nightMode = 2)
        val gateway = FakeThemeGateway(status = successful)
        val viewModel = ShellViewModel(
            quickControls = FakeQuickControlsGateway(),
            theme = gateway,
            ioDispatcher = StandardTestDispatcher(testScheduler),
        )

        viewModel.dispatch(DockIntent.RefreshTheme)
        advanceUntilIdle()
        gateway.statusResult = ThemeState(
            ok = false,
            mode = "light",
            nightMode = -1,
            error = "sensitive system service detail",
        )
        viewModel.dispatch(DockIntent.RefreshTheme)
        advanceUntilIdle()

        assertEquals(successful, viewModel.uiState.value.theme)
        assertTrue(viewModel.uiState.value.themeStale)
        assertTrue(viewModel.uiState.value.themeError.isNotEmpty())
    }

    @Test
    fun wirelessAdbMutationPublishesTheTypedControllerResult() = runTest {
        val disabled = wirelessAdbState(enabled = false)
        val enabled = wirelessAdbState(enabled = true)
        val gateway = FakeWirelessAdbGateway(status = disabled, enable = enabled)
        val viewModel = ShellViewModel(
            quickControls = FakeQuickControlsGateway(),
            wirelessAdb = gateway,
            ioDispatcher = StandardTestDispatcher(testScheduler),
        )

        viewModel.dispatch(DockIntent.SetWirelessAdbEnabled(true))
        advanceUntilIdle()

        assertEquals(enabled, viewModel.uiState.value.wirelessAdb)
        assertEquals(1, gateway.enableCalls)
        assertEquals(null, viewModel.uiState.value.wirelessAdbBusy)
    }

    @Test
    fun failedWirelessAdbRefreshRetainsTheLastSuccessfulStateAndMarksItStale() = runTest {
        val expected = wirelessAdbState(enabled = true)
        val failed = WirelessAdbState(
            ok = false,
            backend = "root",
            enabled = false,
            ip = "",
            bssid = "",
            port = 0,
            rawPort = "",
            statusExit = 125,
            log = "sensitive failure detail",
        )
        val gateway = FakeWirelessAdbGateway(status = expected)
        val viewModel = ShellViewModel(
            quickControls = FakeQuickControlsGateway(),
            wirelessAdb = gateway,
            ioDispatcher = StandardTestDispatcher(testScheduler),
        )

        viewModel.dispatch(DockIntent.RefreshWirelessAdb)
        advanceUntilIdle()
        gateway.statusResult = failed
        viewModel.dispatch(DockIntent.RefreshWirelessAdb)
        advanceUntilIdle()

        assertEquals(expected, viewModel.uiState.value.wirelessAdb)
        assertTrue(viewModel.uiState.value.wirelessAdbStale)
        assertTrue(viewModel.uiState.value.wirelessAdbError.isNotEmpty())
        assertEquals(2, gateway.statusCalls)
    }

    @Test
    fun firstWirelessAdbRefreshFailureShowsUnavailableStateWithoutClaimingStaleData() = runTest {
        val failed = WirelessAdbState(
            ok = false,
            backend = "root",
            enabled = false,
            ip = "",
            bssid = "",
            port = 0,
            rawPort = "",
            statusExit = 125,
            log = "sensitive failure detail",
        )
        val gateway = FakeWirelessAdbGateway(status = failed)
        val viewModel = ShellViewModel(
            quickControls = FakeQuickControlsGateway(),
            wirelessAdb = gateway,
            ioDispatcher = StandardTestDispatcher(testScheduler),
        )

        viewModel.dispatch(DockIntent.RefreshWirelessAdb)
        advanceUntilIdle()

        assertEquals(failed, viewModel.uiState.value.wirelessAdb)
        assertFalse(viewModel.uiState.value.wirelessAdbStale)
        assertEquals(null, viewModel.uiState.value.wirelessAdbActionSucceeded)
    }

    @Test
    fun queuedWirelessAdbEnableRunsAfterAnAlreadyRequestedRefresh() = runTest {
        val disabled = wirelessAdbState(enabled = false)
        val enabled = wirelessAdbState(enabled = true)
        val gateway = FakeWirelessAdbGateway(status = disabled, enable = enabled)
        val viewModel = ShellViewModel(
            quickControls = FakeQuickControlsGateway(),
            wirelessAdb = gateway,
            ioDispatcher = StandardTestDispatcher(testScheduler),
        )

        viewModel.dispatch(DockIntent.RefreshWirelessAdb)
        viewModel.dispatch(DockIntent.SetWirelessAdbEnabled(true))
        advanceUntilIdle()

        assertEquals(1, gateway.statusCalls)
        assertEquals(1, gateway.enableCalls)
        assertEquals(enabled, viewModel.uiState.value.wirelessAdb)
    }

    @Test
    fun portalActionsPublishTypedSnapshotsInTheirExistingSerializedOrder() = runTest {
        val stopped = portalState(running = false, autoStartEnabled = false)
        val running = portalState(running = true, autoStartEnabled = true, action = "autostart_enabled")
        val gateway = FakePortalGateway(status = stopped, start = running, autoStart = running)
        val viewModel = ShellViewModel(
            quickControls = FakeQuickControlsGateway(),
            portal = gateway,
            ioDispatcher = StandardTestDispatcher(testScheduler),
        )

        viewModel.dispatch(DockIntent.RefreshPortal)
        viewModel.dispatch(DockIntent.SetPortalEnabled(true))
        viewModel.dispatch(DockIntent.SetPortalAutoStartEnabled(true))
        advanceUntilIdle()

        assertEquals(running, viewModel.uiState.value.portal)
        assertEquals(listOf("status", "start", "auto:true"), gateway.calls)
        assertEquals(null, viewModel.uiState.value.portalBusy)
        assertEquals(true, viewModel.uiState.value.portalActionSucceeded)
    }

    @Test
    fun failedPortalRefreshRetainsTheLastSuccessfulTypedStateAndKeepsDiagnosticsOutOfUiStateText() = runTest {
        val successful = portalState(running = true, autoStartEnabled = false)
        val gateway = FakePortalGateway(status = successful)
        val viewModel = ShellViewModel(
            quickControls = FakeQuickControlsGateway(),
            portal = gateway,
            ioDispatcher = StandardTestDispatcher(testScheduler),
        )

        viewModel.dispatch(DockIntent.RefreshPortal)
        advanceUntilIdle()
        gateway.statusResult = PortalState(
            ok = false,
            running = false,
            autoStartEnabled = false,
            url = "",
            error = "pairing code 123456 and service detail",
        )
        viewModel.dispatch(DockIntent.RefreshPortal)
        advanceUntilIdle()

        assertEquals(successful, viewModel.uiState.value.portal)
        assertTrue(viewModel.uiState.value.portalStale)
        assertTrue(viewModel.uiState.value.portalError.isNotEmpty())
    }

    @Test
    fun agentActionsPublishTypedSnapshotsWithoutStartingDuringARefresh() = runTest {
        val idle = agentState(state = "idle", running = false)
        val stopping = agentState(state = "stopping", running = true)
        val gateway = FakeAgentGateway(status = idle, save = idle, start = idle, stop = stopping)
        val viewModel = ShellViewModel(
            quickControls = FakeQuickControlsGateway(),
            agent = gateway,
            ioDispatcher = StandardTestDispatcher(testScheduler),
        )
        val config = AgentConfigUpdate(provider = "mock", mimoApiKey = "new-secret", deepSeekApiKey = null)

        viewModel.dispatch(DockIntent.RefreshAgent)
        viewModel.dispatch(DockIntent.SaveAgentConfig(config))
        viewModel.dispatch(DockIntent.StartAgent("inspect settings", config))
        viewModel.dispatch(DockIntent.StopAgent)
        advanceUntilIdle()

        assertEquals(stopping, viewModel.uiState.value.agent)
        assertEquals(listOf("status", "save", "start:inspect settings", "stop"), gateway.calls)
        assertEquals(null, viewModel.uiState.value.agentBusy)
        assertEquals(true, viewModel.uiState.value.agentActionSucceeded)
        viewModel.close()
    }

    @Test
    fun failedAgentRefreshRetainsTheLastSuccessfulTypedSnapshotAndMarksItStale() = runTest {
        val successful = agentState(state = "idle", running = false)
        val gateway = FakeAgentGateway(status = successful)
        val viewModel = ShellViewModel(
            quickControls = FakeQuickControlsGateway(),
            agent = gateway,
            ioDispatcher = StandardTestDispatcher(testScheduler),
        )

        viewModel.dispatch(DockIntent.RefreshAgent)
        advanceUntilIdle()
        gateway.statusResult = AgentState(
            ok = false,
            state = "error",
            running = false,
            provider = "",
            step = 0,
            maxSteps = 5,
            config = AgentConfigState(),
            messageKind = "request_failed",
        )
        viewModel.dispatch(DockIntent.RefreshAgent)
        advanceUntilIdle()

        assertEquals(successful, viewModel.uiState.value.agent)
        assertTrue(viewModel.uiState.value.agentStale)
        assertTrue(viewModel.uiState.value.agentError.isNotEmpty())
        viewModel.close()
    }

    @Test
    fun activeAgentPollsOnlyUntilTheTypedStatusStops() = runTest {
        val running = agentState(state = "running", running = true)
        val stopped = agentState(state = "stopped", running = false)
        val gateway = FakeAgentGateway(status = running)
        val viewModel = ShellViewModel(
            quickControls = FakeQuickControlsGateway(),
            agent = gateway,
            ioDispatcher = StandardTestDispatcher(testScheduler),
            agentPollDispatcher = StandardTestDispatcher(testScheduler),
            agentPollIntervalMillis = 100L,
        )

        viewModel.dispatch(DockIntent.RefreshAgent)
        runCurrent()
        gateway.statusResult = stopped
        advanceTimeBy(100L)
        runCurrent()

        assertEquals(listOf("status", "status"), gateway.calls)
        assertEquals(stopped, viewModel.uiState.value.agent)
        viewModel.close()
    }

    @Test
    fun typedInactiveAgentFailureStopsPollingEvenWhenTheLastSnapshotIsKeptStale() = runTest {
        val running = agentState(state = "running", running = true)
        val unavailable = running.copy(ok = false, state = "error", running = false)
        val gateway = FakeAgentGateway(status = running)
        val viewModel = ShellViewModel(
            quickControls = FakeQuickControlsGateway(),
            agent = gateway,
            ioDispatcher = StandardTestDispatcher(testScheduler),
            agentPollDispatcher = StandardTestDispatcher(testScheduler),
            agentPollIntervalMillis = 100L,
        )

        viewModel.dispatch(DockIntent.RefreshAgent)
        runCurrent()
        gateway.statusResult = unavailable
        advanceTimeBy(100L)
        runCurrent()
        advanceTimeBy(100L)
        runCurrent()

        assertEquals(listOf("status", "status"), gateway.calls)
        assertEquals(running, viewModel.uiState.value.agent)
        assertTrue(viewModel.uiState.value.agentStale)
        assertTrue(viewModel.uiState.value.agentKnownInactive)
        viewModel.close()
    }

    @Test
    fun typedAgentStartRejectionShowsActionFailureWithoutDiscardingTheSafeSnapshot() = runTest {
        val idle = agentState(state = "idle", running = false)
        val rejected = idle.copy(ok = false, messageKind = "missing_credentials")
        val gateway = FakeAgentGateway(status = idle, start = rejected)
        val viewModel = ShellViewModel(
            quickControls = FakeQuickControlsGateway(),
            agent = gateway,
            ioDispatcher = StandardTestDispatcher(testScheduler),
        )

        viewModel.dispatch(DockIntent.RefreshAgent)
        viewModel.dispatch(
            DockIntent.StartAgent("inspect settings", AgentConfigUpdate("mimo_v25_vision", null, null)),
        )
        advanceUntilIdle()

        assertEquals(idle, viewModel.uiState.value.agent)
        assertEquals(false, viewModel.uiState.value.agentActionSucceeded)
        assertTrue(viewModel.uiState.value.agentError.isNotEmpty())
        viewModel.close()
    }

    private class FakeQuickControlsGateway(
        private val status: QuickControlsState = quickControlsState(""),
        private val toggleResult: QuickControlsState = quickControlsState(""),
    ) : DockQuickControlsGateway {
        var statusCalls = 0
        val toggleKeys = mutableListOf<String>()
        val brightnessValues = mutableListOf<String>()

        override fun status(): QuickControlsState {
            statusCalls += 1
            return status
        }

        override fun toggle(key: String): QuickControlsState {
            toggleKeys += key
            return toggleResult
        }

        override fun setBrightness(value: String): QuickControlsState {
            brightnessValues += value
            return quickControlsState("brightness")
        }
    }

    private class FakeWirelessAdbGateway(
        private val status: WirelessAdbState,
        private val enable: WirelessAdbState = status,
        private val disable: WirelessAdbState = status,
    ) : DockWirelessAdbGateway {
        var statusCalls = 0
        var enableCalls = 0
        var disableCalls = 0
        var statusResult = status

        override fun status(): WirelessAdbState {
            statusCalls += 1
            return statusResult
        }

        override fun enable(): WirelessAdbState {
            enableCalls += 1
            return enable
        }

        override fun disable(): WirelessAdbState {
            disableCalls += 1
            return disable
        }
    }

    private class FakeThemeGateway(
        private val status: ThemeState,
        private val setResult: ThemeState = status,
    ) : DockThemeGateway {
        var statusCalls = 0
        var statusResult = status
        val setModes = mutableListOf<String>()

        override fun status(): ThemeState {
            statusCalls += 1
            return statusResult
        }

        override fun setMode(mode: String): ThemeState {
            setModes += mode
            return setResult
        }
    }

    private class FakeLanguageGateway(
        private val status: LanguageState,
        private val openResult: LanguageState = status,
    ) : DockLanguageGateway {
        val calls = mutableListOf<String>()
        var statusResult = status

        override fun status(): LanguageState = statusResult.also { calls += "status" }

        override fun openSystemLanguageSettings(): LanguageState = openResult.also { calls += "open" }
    }

    private class FakePortalGateway(
        private val status: PortalState,
        private val start: PortalState = status,
        private val stop: PortalState = status,
        private val autoStart: PortalState = status,
    ) : DockPortalGateway {
        val calls = mutableListOf<String>()
        var statusResult = status

        override fun status(): PortalState = statusResult.also { calls += "status" }
        override fun start(): PortalState = start.also { calls += "start" }
        override fun stop(): PortalState = stop.also { calls += "stop" }
        override fun setAutoStartEnabled(enabled: Boolean): PortalState =
            autoStart.also { calls += "auto:$enabled" }
    }

    private class FakeAgentGateway(
        private val status: AgentState,
        private val save: AgentState = status,
        private val start: AgentState = status,
        private val stop: AgentState = status,
    ) : DockAgentGateway {
        val calls = mutableListOf<String>()
        var statusResult = status

        override fun status(): AgentState = statusResult.also { calls += "status" }
        override fun save(config: AgentConfigUpdate): AgentState = save.also { calls += "save" }
        override fun start(goal: String, config: AgentConfigUpdate): AgentState =
            start.also { calls += "start:$goal" }
        override fun stop(): AgentState = stop.also { calls += "stop" }
    }

    private companion object {
        fun wirelessAdbState(enabled: Boolean): WirelessAdbState = WirelessAdbState(
            ok = true,
            backend = "test",
            enabled = enabled,
            ip = if (enabled) "192.168.1.8" else "",
            bssid = "",
            port = if (enabled) 5555 else 0,
            rawPort = if (enabled) "5555" else "",
            statusExit = 0,
            log = "",
        )

        fun portalState(
            running: Boolean,
            autoStartEnabled: Boolean,
            action: String = "",
        ): PortalState = PortalState(
            ok = true,
            running = running,
            autoStartEnabled = autoStartEnabled,
            url = if (running) "http://192.0.2.2:37601/" else "",
            action = action,
        )

        fun agentState(state: String, running: Boolean): AgentState = AgentState(
            ok = true,
            state = state,
            running = running,
            provider = "mock",
            step = 1,
            maxSteps = 5,
            config = AgentConfigState(provider = "mock", selectedProvider = "mock"),
            transcript = listOf(AgentTranscriptEntry(1, "executed", "tap")),
        )

        fun quickControlsState(actionKey: String): QuickControlsState = QuickControlsState(
            brightness = BrightnessState(level = 128, automatic = false),
            toggles = listOf(
                QuickToggleState(
                    key = "wifi",
                    enabled = true,
                    available = true,
                    momentary = false,
                ),
            ),
            actionKey = actionKey,
            action = ControlAction("test", 0, actionKey),
        )
    }
}
