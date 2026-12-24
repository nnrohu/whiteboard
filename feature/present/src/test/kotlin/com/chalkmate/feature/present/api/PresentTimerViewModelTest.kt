package com.chalkmate.feature.present.api

import androidx.lifecycle.SavedStateHandle
import com.chalkmate.core.model.Board
import com.chalkmate.core.model.BoardId
import com.chalkmate.core.model.Page
import com.chalkmate.core.model.PageBackground
import com.chalkmate.core.model.PageId
import com.chalkmate.core.testing.api.FakeBoardReader
import com.chalkmate.core.testing.api.FakeDispatcherProvider
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.advanceTimeBy
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import org.junit.jupiter.api.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

@OptIn(ExperimentalCoroutinesApi::class)
class PresentTimerViewModelTest {
    @Test
    fun `stopwatch starts, ticks, pauses, resumes, hides panel while ticking, and resets`() = runTest {
        val board = sampleBoard()
        val vm = PresentViewModel(
            savedStateHandle = SavedStateHandle(mapOf(PRESENT_BOARD_ID_ARG to board.id.value)),
            boardReader = FakeBoardReader(listOf(board)),
            dispatchers = FakeDispatcherProvider(testScheduler),
        )
        runCurrent()

        vm.onToggleTimerPanel()
        assertTrue(vm.uiState.value.timer.isPanelOpen)
        assertEquals(PresentTimerMode.STOPWATCH, vm.uiState.value.timer.mode)
        assertEquals("00:00", vm.uiState.value.timer.formattedTime)
        assertFalse(vm.uiState.value.timer.hasProgress)

        vm.onToggleTimerRunning()
        assertTrue(vm.uiState.value.timer.isRunning)
        advanceTimeBy(3_000L)
        runCurrent()
        assertEquals(3, vm.uiState.value.timer.elapsedSeconds)
        assertEquals("00:03", vm.uiState.value.timer.formattedTime)
        assertTrue(vm.uiState.value.timer.hasProgress)

        // Hide collapses panel while timer keeps ticking.
        vm.onHideTimerPanel()
        assertFalse(vm.uiState.value.timer.isPanelOpen)
        advanceTimeBy(2_000L)
        runCurrent()
        assertEquals(5, vm.uiState.value.timer.elapsedSeconds)
        assertTrue(vm.uiState.value.timer.isRunning)

        // Pause freezes elapsed time.
        vm.onToggleTimerRunning()
        assertFalse(vm.uiState.value.timer.isRunning)
        advanceTimeBy(4_000L)
        runCurrent()
        assertEquals(5, vm.uiState.value.timer.elapsedSeconds)

        // Resume continues from 5s.
        vm.onToggleTimerRunning()
        advanceTimeBy(1_000L)
        runCurrent()
        assertEquals(6, vm.uiState.value.timer.elapsedSeconds)

        // Reset stops and zeroes.
        vm.onResetTimer()
        assertFalse(vm.uiState.value.timer.isRunning)
        assertEquals(0, vm.uiState.value.timer.elapsedSeconds)
        assertFalse(vm.uiState.value.timer.hasProgress)
    }

    @Test
    fun `countdown presets switch cleanly, expire at zero with isExpired, and restart cleanly`() = runTest {
        val board = sampleBoard()
        val vm = PresentViewModel(
            savedStateHandle = SavedStateHandle(mapOf(PRESENT_BOARD_ID_ARG to board.id.value)),
            boardReader = FakeBoardReader(listOf(board)),
            dispatchers = FakeDispatcherProvider(testScheduler),
        )
        runCurrent()

        vm.onSelectTimerMode(PresentTimerMode.MIN_5)
        assertEquals(300, vm.uiState.value.timer.remainingSeconds)
        assertEquals("05:00", vm.uiState.value.timer.formattedTime)
        assertFalse(vm.uiState.value.timer.isRunning)

        vm.onToggleTimerRunning()
        advanceTimeBy(2_000L)
        runCurrent()
        assertEquals(298, vm.uiState.value.timer.remainingSeconds)
        assertEquals("04:58", vm.uiState.value.timer.formattedTime)

        // Switching mode stops and resets to the new preset.
        vm.onSelectTimerMode(PresentTimerMode.MIN_10)
        assertFalse(vm.uiState.value.timer.isRunning)
        assertEquals(600, vm.uiState.value.timer.remainingSeconds)

        vm.onSelectTimerMode(PresentTimerMode.MIN_15)
        assertEquals(900, vm.uiState.value.timer.remainingSeconds)

        vm.onSelectTimerMode(PresentTimerMode.MIN_30)
        assertEquals(1_800, vm.uiState.value.timer.remainingSeconds)

        // Drive 5-minute preset to expiry.
        vm.onSelectTimerMode(PresentTimerMode.MIN_5)
        vm.onToggleTimerRunning()
        advanceTimeBy(300_000L)
        runCurrent()
        val expired = vm.uiState.value.timer
        assertFalse(expired.isRunning)
        assertTrue(expired.isExpired)
        assertEquals(0, expired.remainingSeconds)
        assertEquals("00:00", expired.formattedTime)

        // Restarting after expiry reloads preset duration and ticks cleanly.
        vm.onToggleTimerRunning()
        assertTrue(vm.uiState.value.timer.isRunning)
        assertFalse(vm.uiState.value.timer.isExpired)
        assertEquals(300, vm.uiState.value.timer.remainingSeconds)
        advanceTimeBy(1_000L)
        runCurrent()
        assertEquals(299, vm.uiState.value.timer.remainingSeconds)
    }

    @Test
    fun `removing board cancels active timer and transitions cleanly to MISSING_BOARD`() = runTest {
        val board = sampleBoard()
        val reader = FakeBoardReader(listOf(board))
        val vm = PresentViewModel(
            savedStateHandle = SavedStateHandle(mapOf(PRESENT_BOARD_ID_ARG to board.id.value)),
            boardReader = reader,
            dispatchers = FakeDispatcherProvider(testScheduler),
        )
        runCurrent()

        vm.onToggleTimerRunning()
        advanceTimeBy(2_000L)
        runCurrent()
        assertEquals(2, vm.uiState.value.timer.elapsedSeconds)

        reader.removeBoard(board.id)
        runCurrent()
        assertEquals(PresentErrorKind.MISSING_BOARD, vm.uiState.value.errorKind)
        assertFalse(vm.uiState.value.timer.isRunning)
    }

    private fun sampleBoard() = Board(
        id = BoardId("b_present01"),
        title = "Physics",
        pages = listOf(Page(id = PageId("p_present01"), background = PageBackground.PLAIN)),
    )
}
