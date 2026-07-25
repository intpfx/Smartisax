package com.smartisax.browser.ui.shell

import com.smartisax.browser.controls.BrightnessState
import com.smartisax.browser.controls.ControlAction
import com.smartisax.browser.controls.QuickControlsState
import com.smartisax.browser.controls.QuickToggleState
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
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

    private companion object {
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
