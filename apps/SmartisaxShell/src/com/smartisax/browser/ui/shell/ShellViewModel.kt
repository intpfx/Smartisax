package com.smartisax.browser.ui.shell

import androidx.lifecycle.ViewModel
import com.smartisax.browser.controls.QuickControlsController
import com.smartisax.browser.controls.QuickControlsState
import java.util.concurrent.ConcurrentHashMap
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.channels.Channel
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
)

internal sealed interface DockIntent {
    data object SearchHeaderPressed : DockIntent
    data object CollapseSheet : DockIntent
    data object HalfExpandSheet : DockIntent
    data object ExpandSheet : DockIntent
    data class SheetStateChanged(val state: NativeDockSheetState) : DockIntent
    data object RefreshQuickControls : DockIntent
    data class ToggleQuickControl(val key: String) : DockIntent
    data class SetQuickBrightness(val value: String) : DockIntent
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

internal class ShellViewModel(
    private val quickControls: DockQuickControlsGateway,
    private val ioDispatcher: CoroutineDispatcher = Dispatchers.IO,
    initialSheetState: NativeDockSheetState = NativeDockSheetState.HALF_EXPANDED,
    private val coroutineScope: CoroutineScope = CoroutineScope(SupervisorJob() + ioDispatcher),
) : ViewModel(coroutineScope) {
    private val actionMutex = Mutex()
    private val scheduledQuickControlKeys = ConcurrentHashMap.newKeySet<String>()
    private val brightnessRequests = Channel<String>(Channel.CONFLATED)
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
        coroutineScope.cancel()
    }

    private companion object {
        const val REFRESH_KEY = "refresh"
        const val BRIGHTNESS_KEY = "brightness"
    }
}
