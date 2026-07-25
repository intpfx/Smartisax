package com.smartisax.browser.ui.shell

import androidx.lifecycle.ViewModel
import com.smartisax.browser.controls.AgentConfigUpdate
import com.smartisax.browser.controls.AgentState
import com.smartisax.browser.controls.QuickControlsController
import com.smartisax.browser.controls.QuickControlsState
import com.smartisax.browser.controls.ControlAction
import com.smartisax.browser.controls.LanguageController
import com.smartisax.browser.controls.LanguageState
import com.smartisax.browser.controls.PortalState
import com.smartisax.browser.controls.ThemeController
import com.smartisax.browser.controls.ThemeHeadingContract
import com.smartisax.browser.controls.ThemeState
import com.smartisax.browser.controls.WirelessAdbController
import com.smartisax.browser.controls.WirelessAdbState
import java.util.concurrent.ExecutionException
import java.util.concurrent.Executors
import java.util.concurrent.TimeUnit
import java.util.concurrent.TimeoutException
import java.util.concurrent.ConcurrentHashMap
import java.util.concurrent.atomic.AtomicBoolean
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update

internal data class DockUiState(
    val sheetState: NativeDockSheetState = NativeDockSheetState.HALF_EXPANDED,
    val quickControls: QuickControlsState? = null,
    val busyQuickControlKeys: Set<String> = emptySet(),
    val quickControlsError: String = "",
    val wirelessAdb: WirelessAdbState? = null,
    val wirelessAdbBusy: DockWirelessAdbAction? = null,
    val wirelessAdbStale: Boolean = false,
    val wirelessAdbActionSucceeded: Boolean? = null,
    val wirelessAdbError: String = "",
    val theme: ThemeState? = null,
    val themeBusy: Boolean = false,
    val themeStale: Boolean = false,
    val themeActionSucceeded: Boolean? = null,
    val themeError: String = "",
    val language: LanguageState? = null,
    val languageBusy: Boolean = false,
    val languageStale: Boolean = false,
    val languageActionSucceeded: Boolean? = null,
    val languageError: String = "",
    val portal: PortalState? = null,
    val portalBusy: DockPortalAction? = null,
    val portalStale: Boolean = false,
    val portalActionSucceeded: Boolean? = null,
    val portalError: String = "",
    val agent: AgentState? = null,
    val agentBusy: DockAgentAction? = null,
    val agentStale: Boolean = false,
    val agentKnownInactive: Boolean = false,
    val agentActionSucceeded: Boolean? = null,
    val agentError: String = "",
)

internal enum class DockWirelessAdbAction { REFRESH, ENABLE, DISABLE }
internal enum class DockThemeAction { REFRESH, SET_LIGHT, SET_DARK }
internal enum class DockLanguageAction { REFRESH, OPEN_SETTINGS }
internal enum class DockPortalAction { REFRESH, START, STOP, ENABLE_AUTO_START, DISABLE_AUTO_START }
internal enum class DockAgentAction { REFRESH, SAVE, START, STOP }

internal sealed interface DockIntent {
    data object SearchHeaderPressed : DockIntent
    data object CollapseSheet : DockIntent
    data object HalfExpandSheet : DockIntent
    data object ExpandSheet : DockIntent
    data class SheetStateChanged(val state: NativeDockSheetState) : DockIntent
    data object RefreshQuickControls : DockIntent
    data class ToggleQuickControl(val key: String) : DockIntent
    data class SetQuickBrightness(val value: String) : DockIntent
    data object RefreshWirelessAdb : DockIntent
    data class SetWirelessAdbEnabled(val enabled: Boolean) : DockIntent
    data object RefreshTheme : DockIntent
    data class SetThemeDark(val enabled: Boolean) : DockIntent
    data object RefreshLanguage : DockIntent
    data object OpenSystemLanguageSettings : DockIntent
    data object RefreshPortal : DockIntent
    data class SetPortalEnabled(val enabled: Boolean) : DockIntent
    data class SetPortalAutoStartEnabled(val enabled: Boolean) : DockIntent
    data object RefreshAgent : DockIntent
    data class SaveAgentConfig(val config: AgentConfigUpdate) : DockIntent
    data class StartAgent(val goal: String, val config: AgentConfigUpdate) : DockIntent
    data object StopAgent : DockIntent
}

internal interface DockQuickControlsGateway {
    fun status(): QuickControlsState
    fun toggle(key: String): QuickControlsState
    fun setBrightness(value: String): QuickControlsState
}

internal class QuickControlsDockGateway(
    private val controller: QuickControlsController,
) : DockQuickControlsGateway {
    override fun status(): QuickControlsState = controller.status()

    override fun toggle(key: String): QuickControlsState = controller.toggle(key)

    override fun setBrightness(value: String): QuickControlsState = controller.setBrightness(value)
}

internal interface DockThemeGateway {
    fun status(): ThemeState
    fun setMode(mode: String): ThemeState
}

internal class ThemeDockGateway(
    private val controller: ThemeController,
) : DockThemeGateway {
    override fun status(): ThemeState = controller.status()

    override fun setMode(mode: String): ThemeState = controller.setMode(mode)
}

internal interface DockLanguageGateway {
    fun status(): LanguageState
    fun openSystemLanguageSettings(): LanguageState
}

internal interface DockPortalGateway {
    fun status(): PortalState
    fun start(): PortalState
    fun stop(): PortalState
    fun setAutoStartEnabled(enabled: Boolean): PortalState
}

internal interface DockAgentGateway {
    fun status(): AgentState
    fun save(config: AgentConfigUpdate): AgentState
    fun start(goal: String, config: AgentConfigUpdate): AgentState
    fun stop(): AgentState
}

internal class LanguageDockGateway(
    private val controller: LanguageController,
) : DockLanguageGateway {
    override fun status(): LanguageState = controller.status()

    override fun openSystemLanguageSettings(): LanguageState = controller.openSystemLanguageSettings()
}

internal interface DockWirelessAdbGateway {
    fun status(): WirelessAdbState
    fun enable(): WirelessAdbState
    fun disable(): WirelessAdbState
    fun close() = Unit
}

internal class WirelessAdbDockGateway(
    private val controller: WirelessAdbController,
) : DockWirelessAdbGateway {
    private val operationRunning = AtomicBoolean(false)
    private val executor = Executors.newSingleThreadExecutor { work ->
        Thread(work, "SmartisaxWirelessAdb").apply { isDaemon = true }
    }

    override fun status(): WirelessAdbState = request(null, controller::status)

    override fun enable(): WirelessAdbState = request("enable", controller::enable)

    override fun disable(): WirelessAdbState = request("disable", controller::disable)

    override fun close() {
        executor.shutdownNow()
    }

    private fun request(
        action: String?,
        operation: () -> WirelessAdbState,
    ): WirelessAdbState {
        if (!operationRunning.compareAndSet(false, true)) {
            return failedState(action, WIRELESS_ADB_BUSY_EXIT)
        }
        val future = try {
            executor.submit<WirelessAdbState> {
                try {
                    operation()
                } finally {
                    operationRunning.set(false)
                }
            }
        } catch (_: RuntimeException) {
            operationRunning.set(false)
            return failedState(action, WIRELESS_ADB_UNAVAILABLE_EXIT)
        }
        return try {
            future.get(WIRELESS_ADB_TIMEOUT_MILLIS, TimeUnit.MILLISECONDS)
        } catch (_: TimeoutException) {
            future.cancel(true)
            failedState(action, WIRELESS_ADB_TIMEOUT_EXIT)
        } catch (_: InterruptedException) {
            future.cancel(true)
            Thread.currentThread().interrupt()
            failedState(action, WIRELESS_ADB_UNAVAILABLE_EXIT)
        } catch (_: ExecutionException) {
            failedState(action, WIRELESS_ADB_UNAVAILABLE_EXIT)
        }
    }

    private fun failedState(action: String?, exitCode: Int): WirelessAdbState = WirelessAdbState(
        ok = false,
        backend = "serialized_gateway",
        enabled = false,
        ip = "",
        bssid = "",
        port = 0,
        rawPort = "",
        statusExit = exitCode,
        log = "",
        action = action?.let { ControlAction("serialized_gateway", exitCode, it) },
    )

    private companion object {
        const val WIRELESS_ADB_TIMEOUT_MILLIS = 35_000L
        const val WIRELESS_ADB_TIMEOUT_EXIT = 124
        const val WIRELESS_ADB_BUSY_EXIT = 75
        const val WIRELESS_ADB_UNAVAILABLE_EXIT = 125
    }
}

internal class ShellViewModel(
    private val quickControls: DockQuickControlsGateway,
    private val ioDispatcher: CoroutineDispatcher = Dispatchers.IO,
    initialSheetState: NativeDockSheetState = NativeDockSheetState.HALF_EXPANDED,
    private val coroutineScope: CoroutineScope = CoroutineScope(SupervisorJob() + ioDispatcher),
    private val wirelessAdb: DockWirelessAdbGateway = UnavailableWirelessAdbGateway,
    private val theme: DockThemeGateway = UnavailableThemeGateway,
    private val language: DockLanguageGateway = UnavailableLanguageGateway,
    private val portal: DockPortalGateway = UnavailablePortalGateway,
    private val agent: DockAgentGateway = UnavailableAgentGateway,
    private val agentPollDispatcher: CoroutineDispatcher = Dispatchers.Default,
    private val agentPollIntervalMillis: Long = DEFAULT_AGENT_POLL_INTERVAL_MILLIS,
) : ViewModel(coroutineScope) {
    private val actionMutex = Mutex()
    private val scheduledQuickControlKeys = ConcurrentHashMap.newKeySet<String>()
    private val brightnessRequests = Channel<String>(Channel.CONFLATED)
    private val wirelessAdbRequests = Channel<DockWirelessAdbAction>(Channel.UNLIMITED)
    private val themeRequests = Channel<DockThemeAction>(Channel.UNLIMITED)
    private val languageRequests = Channel<DockLanguageAction>(Channel.UNLIMITED)
    private val portalRequests = Channel<DockPortalAction>(Channel.UNLIMITED)
    private val agentRequests = Channel<AgentRequest>(Channel.UNLIMITED)
    private var agentPollJob: Job? = null
    private val mutableUiState = MutableStateFlow(DockUiState(sheetState = initialSheetState))

    val uiState: StateFlow<DockUiState> = mutableUiState.asStateFlow()

    init {
        coroutineScope.launch {
            for (value in brightnessRequests) {
                executeQuickControls(BRIGHTNESS_KEY) {
                    quickControls.setBrightness(value)
                }
            }
        }
        coroutineScope.launch {
            for (action in wirelessAdbRequests) {
                executeWirelessAdb(action)
            }
        }
        coroutineScope.launch {
            for (action in themeRequests) {
                executeTheme(action)
            }
        }
        coroutineScope.launch {
            for (action in languageRequests) {
                executeLanguage(action)
            }
        }
        coroutineScope.launch {
            for (action in portalRequests) {
                executePortal(action)
            }
        }
        coroutineScope.launch {
            for (request in agentRequests) {
                executeAgent(request)
            }
        }
    }

    fun dispatch(intent: DockIntent) {
        when (intent) {
            DockIntent.SearchHeaderPressed -> reduceSheet(NativeDockSheetEvent.SEARCH_HEADER_REQUESTED)
            DockIntent.CollapseSheet -> reduceSheet(NativeDockSheetEvent.COLLAPSE_REQUESTED)
            DockIntent.HalfExpandSheet -> reduceSheet(NativeDockSheetEvent.HALF_EXPAND_REQUESTED)
            DockIntent.ExpandSheet -> reduceSheet(NativeDockSheetEvent.EXPAND_REQUESTED)
            is DockIntent.SheetStateChanged -> mutableUiState.update { it.copy(sheetState = intent.state) }
            DockIntent.RefreshQuickControls -> launchQuickControls(REFRESH_KEY, quickControls::status)
            is DockIntent.ToggleQuickControl -> launchQuickControls(intent.key) {
                quickControls.toggle(intent.key)
            }
            is DockIntent.SetQuickBrightness -> brightnessRequests.trySend(intent.value)
            DockIntent.RefreshWirelessAdb -> enqueueWirelessAdb(DockWirelessAdbAction.REFRESH)
            is DockIntent.SetWirelessAdbEnabled -> enqueueWirelessAdb(
                if (intent.enabled) DockWirelessAdbAction.ENABLE else DockWirelessAdbAction.DISABLE,
            )
            DockIntent.RefreshTheme -> enqueueTheme(DockThemeAction.REFRESH)
            is DockIntent.SetThemeDark -> enqueueTheme(
                if (intent.enabled) DockThemeAction.SET_DARK else DockThemeAction.SET_LIGHT,
            )
            DockIntent.RefreshLanguage -> enqueueLanguage(DockLanguageAction.REFRESH)
            DockIntent.OpenSystemLanguageSettings -> enqueueLanguage(DockLanguageAction.OPEN_SETTINGS)
            DockIntent.RefreshPortal -> enqueuePortal(DockPortalAction.REFRESH)
            is DockIntent.SetPortalEnabled -> enqueuePortal(
                if (intent.enabled) DockPortalAction.START else DockPortalAction.STOP,
            )
            is DockIntent.SetPortalAutoStartEnabled -> enqueuePortal(
                if (intent.enabled) DockPortalAction.ENABLE_AUTO_START else DockPortalAction.DISABLE_AUTO_START,
            )
            DockIntent.RefreshAgent -> enqueueAgent(AgentRequest(DockAgentAction.REFRESH))
            is DockIntent.SaveAgentConfig -> enqueueAgent(
                AgentRequest(DockAgentAction.SAVE, config = intent.config),
            )
            is DockIntent.StartAgent -> enqueueAgent(
                AgentRequest(DockAgentAction.START, goal = intent.goal, config = intent.config),
            )
            DockIntent.StopAgent -> enqueueAgent(AgentRequest(DockAgentAction.STOP))
        }
    }

    private fun enqueueWirelessAdb(action: DockWirelessAdbAction) {
        wirelessAdbRequests.trySend(action)
    }

    private fun enqueueTheme(action: DockThemeAction) {
        themeRequests.trySend(action)
    }

    private fun enqueueLanguage(action: DockLanguageAction) {
        languageRequests.trySend(action)
    }

    private fun enqueuePortal(action: DockPortalAction) {
        portalRequests.trySend(action)
    }

    private fun enqueueAgent(request: AgentRequest) {
        agentRequests.trySend(request)
    }

    private fun executeAgent(request: AgentRequest) {
        mutableUiState.update {
            it.copy(
                agentBusy = request.action,
                agentActionSucceeded = null,
                agentError = "",
            )
        }
        runCatching {
            when (request.action) {
                DockAgentAction.REFRESH -> agent.status()
                DockAgentAction.SAVE -> agent.save(requireNotNull(request.config))
                DockAgentAction.START -> agent.start(requireNotNull(request.goal), requireNotNull(request.config))
                DockAgentAction.STOP -> agent.stop()
            }
        }.fold(
            onSuccess = { state -> publishAgentResult(request.action, state) },
            onFailure = { publishAgentFailure(request.action) },
        )
    }

    private fun publishAgentResult(action: DockAgentAction, state: AgentState) {
        mutableUiState.update { current ->
            if (state.ok) {
                current.copy(
                    agent = state,
                    agentBusy = null,
                    agentStale = false,
                    agentKnownInactive = false,
                    agentActionSucceeded = action.takeIf { it != DockAgentAction.REFRESH }?.let { true },
                    agentError = "",
                )
            } else {
                val hasSuccessfulSnapshot = current.agent?.ok == true
                current.copy(
                    agent = if (hasSuccessfulSnapshot) current.agent else state,
                    agentBusy = null,
                    agentStale = hasSuccessfulSnapshot,
                    agentKnownInactive = !state.running,
                    agentActionSucceeded = action.takeIf { it != DockAgentAction.REFRESH }?.let { false },
                    agentError = if (action == DockAgentAction.REFRESH) {
                        AGENT_UNAVAILABLE
                    } else {
                        AGENT_ACTION_FAILED
                    },
                )
            }
        }
        updateAgentPolling(state)
    }

    private fun publishAgentFailure(action: DockAgentAction) {
        mutableUiState.update { current ->
            val hasSuccessfulSnapshot = current.agent?.ok == true
            current.copy(
                agentBusy = null,
                agentStale = hasSuccessfulSnapshot,
                agentKnownInactive = false,
                agentActionSucceeded = action.takeIf { it != DockAgentAction.REFRESH }?.let { false },
                agentError = if (action == DockAgentAction.REFRESH) {
                    AGENT_REQUEST_FAILED
                } else {
                    AGENT_ACTION_FAILED
                },
            )
        }
        updateAgentPolling(mutableUiState.value.agent)
    }

    private fun updateAgentPolling(state: AgentState?) {
        val active = state?.running == true && (state.state == "running" || state.state == "stopping")
        if (!active) {
            agentPollJob?.cancel()
            agentPollJob = null
            return
        }
        if (agentPollJob?.isActive == true) return
        agentPollJob = coroutineScope.launch(agentPollDispatcher) {
            while (isActive) {
                delay(agentPollIntervalMillis)
                agentRequests.trySend(AgentRequest(DockAgentAction.REFRESH))
            }
        }
    }

    private fun executePortal(action: DockPortalAction) {
        mutableUiState.update {
            it.copy(
                portalBusy = action,
                portalActionSucceeded = null,
                portalError = "",
            )
        }
        runCatching {
            when (action) {
                DockPortalAction.REFRESH -> portal.status()
                DockPortalAction.START -> portal.start()
                DockPortalAction.STOP -> portal.stop()
                DockPortalAction.ENABLE_AUTO_START -> portal.setAutoStartEnabled(true)
                DockPortalAction.DISABLE_AUTO_START -> portal.setAutoStartEnabled(false)
            }
        }.fold(
            onSuccess = { state -> publishPortalResult(action, state) },
            onFailure = { publishPortalFailure(action) },
        )
    }

    private fun publishPortalResult(action: DockPortalAction, state: PortalState) {
        mutableUiState.update { current ->
            if (state.ok) {
                current.copy(
                    portal = state,
                    portalBusy = null,
                    portalStale = false,
                    portalActionSucceeded = action.takeIf { it != DockPortalAction.REFRESH }?.let { true },
                    portalError = "",
                )
            } else {
                val hasSuccessfulSnapshot = current.portal?.ok == true
                current.copy(
                    portal = if (hasSuccessfulSnapshot) current.portal else state,
                    portalBusy = null,
                    portalStale = hasSuccessfulSnapshot,
                    portalActionSucceeded = action.takeIf { it != DockPortalAction.REFRESH }?.let { false },
                    portalError = if (action == DockPortalAction.REFRESH) {
                        PORTAL_UNAVAILABLE
                    } else {
                        PORTAL_ACTION_FAILED
                    },
                )
            }
        }
    }

    private fun publishPortalFailure(action: DockPortalAction) {
        mutableUiState.update { current ->
            val hasSuccessfulSnapshot = current.portal?.ok == true
            current.copy(
                portalBusy = null,
                portalStale = hasSuccessfulSnapshot,
                portalActionSucceeded = action.takeIf { it != DockPortalAction.REFRESH }?.let { false },
                portalError = if (action == DockPortalAction.REFRESH) {
                    PORTAL_REQUEST_FAILED
                } else {
                    PORTAL_ACTION_FAILED
                },
            )
        }
    }

    private fun executeLanguage(action: DockLanguageAction) {
        mutableUiState.update {
            it.copy(
                languageBusy = true,
                languageActionSucceeded = null,
                languageError = "",
            )
        }
        runCatching {
            when (action) {
                DockLanguageAction.REFRESH -> language.status()
                DockLanguageAction.OPEN_SETTINGS -> language.openSystemLanguageSettings()
            }
        }.fold(
            onSuccess = { state -> publishLanguageResult(action, state) },
            onFailure = { publishLanguageFailure(action) },
        )
    }

    private fun publishLanguageResult(
        action: DockLanguageAction,
        state: LanguageState,
    ) {
        mutableUiState.update { current ->
            if (state.ok) {
                current.copy(
                    language = state,
                    languageBusy = false,
                    languageStale = false,
                    languageActionSucceeded = action.takeIf { it != DockLanguageAction.REFRESH }?.let { true },
                    languageError = "",
                )
            } else {
                val hasSuccessfulSnapshot = current.language?.ok == true
                current.copy(
                    language = if (hasSuccessfulSnapshot) current.language else state,
                    languageBusy = false,
                    languageStale = hasSuccessfulSnapshot,
                    languageActionSucceeded = action.takeIf { it != DockLanguageAction.REFRESH }?.let { false },
                    languageError = if (action == DockLanguageAction.REFRESH) {
                        LANGUAGE_UNAVAILABLE
                    } else {
                        LANGUAGE_SETTINGS_FAILED
                    },
                )
            }
        }
    }

    private fun publishLanguageFailure(action: DockLanguageAction) {
        mutableUiState.update { current ->
            val hasSuccessfulSnapshot = current.language?.ok == true
            current.copy(
                languageBusy = false,
                languageStale = hasSuccessfulSnapshot,
                languageActionSucceeded = action.takeIf { it != DockLanguageAction.REFRESH }?.let { false },
                languageError = if (action == DockLanguageAction.REFRESH) {
                    LANGUAGE_REQUEST_FAILED
                } else {
                    LANGUAGE_SETTINGS_FAILED
                },
            )
        }
    }

    private fun executeTheme(action: DockThemeAction) {
        mutableUiState.update {
            it.copy(
                themeBusy = true,
                themeActionSucceeded = null,
                themeError = "",
            )
        }
        runCatching {
            when (action) {
                DockThemeAction.REFRESH -> theme.status()
                DockThemeAction.SET_LIGHT -> theme.setMode(ThemeHeadingContract.LIGHT)
                DockThemeAction.SET_DARK -> theme.setMode(ThemeHeadingContract.DARK)
            }
        }.fold(
            onSuccess = { state -> publishThemeResult(action, state) },
            onFailure = { publishThemeFailure(action) },
        )
    }

    private fun publishThemeResult(
        action: DockThemeAction,
        state: ThemeState,
    ) {
        mutableUiState.update { current ->
            if (state.ok) {
                current.copy(
                    theme = state,
                    themeBusy = false,
                    themeStale = false,
                    themeActionSucceeded = action.takeIf { it != DockThemeAction.REFRESH }?.let { true },
                    themeError = "",
                )
            } else {
                val hasSuccessfulSnapshot = current.theme?.ok == true
                current.copy(
                    theme = if (hasSuccessfulSnapshot) current.theme else state,
                    themeBusy = false,
                    themeStale = hasSuccessfulSnapshot,
                    themeActionSucceeded = action.takeIf { it != DockThemeAction.REFRESH }?.let { false },
                    themeError = if (action == DockThemeAction.REFRESH) {
                        THEME_UNAVAILABLE
                    } else {
                        THEME_ACTION_FAILED
                    },
                )
            }
        }
    }

    private fun publishThemeFailure(action: DockThemeAction) {
        mutableUiState.update { current ->
            val hasSuccessfulSnapshot = current.theme?.ok == true
            current.copy(
                themeBusy = false,
                themeStale = hasSuccessfulSnapshot,
                themeActionSucceeded = action.takeIf { it != DockThemeAction.REFRESH }?.let { false },
                themeError = if (action == DockThemeAction.REFRESH) {
                    THEME_REQUEST_FAILED
                } else {
                    THEME_ACTION_FAILED
                },
            )
        }
    }

    private fun executeWirelessAdb(action: DockWirelessAdbAction) {
        mutableUiState.update {
            it.copy(
                wirelessAdbBusy = action,
                wirelessAdbActionSucceeded = null,
                wirelessAdbError = "",
            )
        }
        runCatching {
            when (action) {
                DockWirelessAdbAction.REFRESH -> wirelessAdb.status()
                DockWirelessAdbAction.ENABLE -> wirelessAdb.enable()
                DockWirelessAdbAction.DISABLE -> wirelessAdb.disable()
            }
        }.fold(
            onSuccess = { state -> publishWirelessAdbResult(action, state) },
            onFailure = { publishWirelessAdbFailure(action) },
        )
    }

    private fun publishWirelessAdbResult(
        action: DockWirelessAdbAction,
        state: WirelessAdbState,
    ) {
        mutableUiState.update { current ->
            if (state.ok) {
                current.copy(
                    wirelessAdb = state,
                    wirelessAdbBusy = null,
                    wirelessAdbStale = false,
                    wirelessAdbActionSucceeded = state.action?.let { it.exitCode == 0 },
                    wirelessAdbError = "",
                )
            } else {
                val hasSuccessfulSnapshot = current.wirelessAdb?.ok == true
                current.copy(
                    wirelessAdb = if (hasSuccessfulSnapshot) current.wirelessAdb else state,
                    wirelessAdbBusy = null,
                    wirelessAdbStale = hasSuccessfulSnapshot,
                    wirelessAdbActionSucceeded = if (action == DockWirelessAdbAction.REFRESH) {
                        null
                    } else {
                        false
                    },
                    wirelessAdbError = if (action == DockWirelessAdbAction.REFRESH) {
                        WIRELESS_ADB_UNAVAILABLE
                    } else {
                        WIRELESS_ADB_ACTION_FAILED
                    },
                )
            }
        }
    }

    private fun publishWirelessAdbFailure(action: DockWirelessAdbAction) {
        mutableUiState.update { current ->
            val hasSuccessfulSnapshot = current.wirelessAdb?.ok == true
            current.copy(
                wirelessAdbBusy = null,
                wirelessAdbStale = hasSuccessfulSnapshot,
                wirelessAdbActionSucceeded = if (action == DockWirelessAdbAction.REFRESH) null else false,
                wirelessAdbError = if (action == DockWirelessAdbAction.REFRESH) {
                    WIRELESS_ADB_REQUEST_FAILED
                } else {
                    WIRELESS_ADB_ACTION_FAILED
                },
            )
        }
    }

    private fun reduceSheet(event: NativeDockSheetEvent) {
        mutableUiState.update { current ->
            current.copy(sheetState = NativeDockSheetReducer.reduce(current.sheetState, event))
        }
    }

    private fun launchQuickControls(
        key: String,
        request: () -> QuickControlsState,
    ) {
        if (!scheduledQuickControlKeys.add(key)) return
        coroutineScope.launch {
            try {
                executeQuickControls(key, request)
            } finally {
                scheduledQuickControlKeys.remove(key)
            }
        }
    }

    private suspend fun executeQuickControls(
        key: String,
        request: () -> QuickControlsState,
    ) {
        actionMutex.withLock {
            mutableUiState.update { current ->
                current.copy(
                    busyQuickControlKeys = current.busyQuickControlKeys + key,
                    quickControlsError = "",
                )
            }
            runCatching(request).fold(
                onSuccess = { state ->
                    mutableUiState.update { current ->
                        current.copy(
                            quickControls = state,
                            busyQuickControlKeys = current.busyQuickControlKeys - key,
                        )
                    }
                },
                onFailure = { error ->
                    mutableUiState.update { current ->
                        current.copy(
                            busyQuickControlKeys = current.busyQuickControlKeys - key,
                            quickControlsError = error.toString(),
                        )
                    }
                },
            )
        }
    }

    internal fun close() {
        brightnessRequests.close()
        wirelessAdbRequests.close()
        themeRequests.close()
        languageRequests.close()
        portalRequests.close()
        agentRequests.close()
        agentPollJob?.cancel()
        agentPollJob = null
        coroutineScope.cancel()
    }

    private companion object {
        const val REFRESH_KEY = "refresh"
        const val BRIGHTNESS_KEY = "brightness"
        const val WIRELESS_ADB_REQUEST_FAILED = "wireless_adb_request_failed"
        const val WIRELESS_ADB_UNAVAILABLE = "wireless_adb_unavailable"
        const val WIRELESS_ADB_ACTION_FAILED = "wireless_adb_action_failed"
        const val THEME_REQUEST_FAILED = "theme_request_failed"
        const val THEME_UNAVAILABLE = "theme_unavailable"
        const val THEME_ACTION_FAILED = "theme_action_failed"
        const val LANGUAGE_REQUEST_FAILED = "language_request_failed"
        const val LANGUAGE_UNAVAILABLE = "language_unavailable"
        const val LANGUAGE_SETTINGS_FAILED = "language_settings_failed"
        const val PORTAL_REQUEST_FAILED = "portal_request_failed"
        const val PORTAL_UNAVAILABLE = "portal_unavailable"
        const val PORTAL_ACTION_FAILED = "portal_action_failed"
        const val AGENT_REQUEST_FAILED = "agent_request_failed"
        const val AGENT_UNAVAILABLE = "agent_unavailable"
        const val AGENT_ACTION_FAILED = "agent_action_failed"
    }
}

private const val DEFAULT_AGENT_POLL_INTERVAL_MILLIS = 1_500L

private data class AgentRequest(
    val action: DockAgentAction,
    val goal: String? = null,
    val config: AgentConfigUpdate? = null,
)

private object UnavailableWirelessAdbGateway : DockWirelessAdbGateway {
    private fun unavailable(): Nothing = error("Wireless ADB gateway was not configured")
    override fun status(): WirelessAdbState = unavailable()
    override fun enable(): WirelessAdbState = unavailable()
    override fun disable(): WirelessAdbState = unavailable()
}

private object UnavailableThemeGateway : DockThemeGateway {
    private fun unavailable(): Nothing = error("Theme gateway was not configured")
    override fun status(): ThemeState = unavailable()
    override fun setMode(mode: String): ThemeState = unavailable()
}

private object UnavailableLanguageGateway : DockLanguageGateway {
    private fun unavailable(): Nothing = error("Language gateway was not configured")
    override fun status(): LanguageState = unavailable()
    override fun openSystemLanguageSettings(): LanguageState = unavailable()
}

private object UnavailablePortalGateway : DockPortalGateway {
    private fun unavailable(): Nothing = error("Portal gateway was not configured")
    override fun status(): PortalState = unavailable()
    override fun start(): PortalState = unavailable()
    override fun stop(): PortalState = unavailable()
    override fun setAutoStartEnabled(enabled: Boolean): PortalState = unavailable()
}

private object UnavailableAgentGateway : DockAgentGateway {
    private fun unavailable(): Nothing = error("Agent gateway was not configured")
    override fun status(): AgentState = unavailable()
    override fun save(config: AgentConfigUpdate): AgentState = unavailable()
    override fun start(goal: String, config: AgentConfigUpdate): AgentState = unavailable()
    override fun stop(): AgentState = unavailable()
}
