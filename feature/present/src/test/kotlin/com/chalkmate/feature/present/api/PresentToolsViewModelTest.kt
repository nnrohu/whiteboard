package com.chalkmate.feature.present.api

import androidx.lifecycle.SavedStateHandle
import com.chalkmate.core.model.Board
import com.chalkmate.core.model.BoardId
import com.chalkmate.core.model.Page
import com.chalkmate.core.model.PageBackground
import com.chalkmate.core.model.PageId
import com.chalkmate.core.testing.api.FakeBoardReader
import com.chalkmate.core.testing.api.FakeDispatcherProvider
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import org.junit.After
import org.junit.Before
import org.junit.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

@OptIn(ExperimentalCoroutinesApi::class)
class PresentToolsViewModelTest {
    private val testDispatcher = StandardTestDispatcher()

    @Before
    fun setUp() {
        Dispatchers.setMain(testDispatcher)
    }

    @After
    fun tearDown() {
        Dispatchers.resetMain()
    }

    @Test
    fun `focus tools panel toggles exclusively with timer and tools switch cleanly with laser`() =
        runTest(testDispatcher) {
            val board = Board(
                id = BoardId("b_tools1"),
                title = "Physics",
                pages = listOf(Page(id = PageId("p_tools1"), background = PageBackground.PLAIN)),
            )
            val vm = PresentViewModel(
                savedStateHandle = SavedStateHandle(mapOf(PRESENT_BOARD_ID_ARG to board.id.value)),
                boardReader = FakeBoardReader(listOf(board)),
                dispatchers = FakeDispatcherProvider(testScheduler),
            )
            advanceUntilIdle()

            vm.onToggleTimerPanel()
            assertTrue(vm.uiState.value.timer.isPanelOpen)

            vm.onToggleToolsPanel()
            assertTrue(vm.uiState.value.focusTools.isPanelOpen)
            assertFalse(vm.uiState.value.timer.isPanelOpen)

            vm.onToggleLaser()
            assertTrue(vm.uiState.value.isLaserEnabled)

            vm.onToggleSpotlight()
            assertTrue(vm.uiState.value.focusTools.spotlightEnabled)
            assertFalse(vm.uiState.value.isLaserEnabled)

            vm.onToggleCurtain()
            assertTrue(vm.uiState.value.focusTools.curtainEnabled)
            assertFalse(vm.uiState.value.focusTools.spotlightEnabled)

            vm.onToggleQuickMarkup()
            assertTrue(vm.uiState.value.focusTools.quickMarkupEnabled)
            assertFalse(vm.uiState.value.focusTools.curtainEnabled)

            vm.onClearQuickMarkup()
            assertEquals(1, vm.uiState.value.focusTools.quickMarkupClearToken)

            vm.onToggleLaser()
            assertTrue(vm.uiState.value.isLaserEnabled)
            assertFalse(vm.uiState.value.focusTools.hasActiveTool)

            vm.onHideToolsPanel()
            assertFalse(vm.uiState.value.focusTools.isPanelOpen)
        }
}
