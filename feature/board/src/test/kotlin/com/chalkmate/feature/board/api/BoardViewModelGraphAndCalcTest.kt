package com.chalkmate.feature.board.api

import androidx.lifecycle.SavedStateHandle
import com.chalkmate.core.domain.api.AddEquationUseCase
import com.chalkmate.core.domain.api.AddPageUseCase
import com.chalkmate.core.domain.api.AddStrokeUseCase
import com.chalkmate.core.domain.api.CommitGraphPlotUseCase
import com.chalkmate.core.domain.api.DeletePageUseCase
import com.chalkmate.core.domain.api.EraseStrokesUseCase
import com.chalkmate.core.domain.api.GraphPlotterState
import com.chalkmate.core.domain.api.ObserveBoardHistoryUseCase
import com.chalkmate.core.domain.api.OpenOrCreateBoardUseCase
import com.chalkmate.core.domain.api.RedoUseCase
import com.chalkmate.core.domain.api.UndoUseCase
import com.chalkmate.core.model.Element
import com.chalkmate.core.testing.api.FakeBoardRepository
import com.chalkmate.core.testing.api.FakeDispatcherProvider
import com.chalkmate.core.testing.api.FakeIdGenerator
import com.chalkmate.core.testing.api.FakeSessionSettingsRepository
import com.chalkmate.core.testing.api.FakeTeacherIdProvider
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import org.junit.jupiter.api.AfterEach
import org.junit.jupiter.api.BeforeEach
import org.junit.jupiter.api.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertIs
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue

@OptIn(ExperimentalCoroutinesApi::class)
class BoardViewModelGraphAndCalcTest {
    private val testDispatcher = StandardTestDispatcher()

    @BeforeEach
    fun setUp() = Dispatchers.setMain(testDispatcher)

    @AfterEach
    fun tearDown() = Dispatchers.resetMain()

    private fun createViewModel(): BoardViewModel {
        val ids = FakeIdGenerator()
        val repo = FakeBoardRepository()
        val teacher = FakeTeacherIdProvider()
        val settings = FakeSessionSettingsRepository()
        val dispatchers = FakeDispatcherProvider(testDispatcher)
        return BoardViewModel(
            savedStateHandle = SavedStateHandle(),
            openOrCreateBoard = OpenOrCreateBoardUseCase(repo, repo, ids),
            addStroke = AddStrokeUseCase(repo, teacher, ids),
            eraseStrokes = EraseStrokesUseCase(repo, teacher, ids),
            addPage = AddPageUseCase(repo, repo, teacher, ids),
            deletePage = DeletePageUseCase(repo, repo, teacher, ids),
            undo = UndoUseCase(repo, repo, ids, dispatchers, teacherIdProvider = teacher),
            redo = RedoUseCase(repo, repo, ids, dispatchers, teacherIdProvider = teacher),
            observeBoardHistory = ObserveBoardHistoryUseCase(repo, dispatchers),
            sessionSettingsRepository = settings,
            dispatchers = dispatchers,
            addEquation = AddEquationUseCase(repo, repo, teacher, ids),
            commitGraphPlot = CommitGraphPlotUseCase(repo, repo, teacher, ids),
        )
    }

    @Test
    fun `graph plotter commits single undoable group and prefills SymPy without auto-send`() = runTest(testDispatcher) {
        val vm = createViewModel()
        advanceUntilIdle()

        vm.onOpenGraphPlotter()
        assertTrue(vm.uiState.value.isGraphPlotterOpen)
        vm.onCloseGraphPlotter()
        assertFalse(vm.uiState.value.isGraphPlotterOpen)
        assertEquals(0, vm.uiState.value.itemCount)

        vm.onOpenGraphPlotter()
        val custom = GraphPlotterState(params = mapOf("a" to 2.0, "b" to 1.0, "c" to 0.0))
        vm.onInsertGraphPlot(custom)
        advanceUntilIdle()
        assertFalse(vm.uiState.value.isGraphPlotterOpen)
        assertTrue(vm.uiState.value.itemCount >= 4)
        vm.onUndo()
        advanceUntilIdle()
        assertEquals(0, vm.uiState.value.itemCount)

        vm.onOpenGraphPlotter()
        vm.onSolveGraphWithSymPy("x^2 - 4")
        advanceUntilIdle()
        assertFalse(vm.uiState.value.isGraphPlotterOpen)
        assertNotNull(vm.uiState.value.pendingEquationInsertBounds)
        assertEquals("x^2 - 4", vm.uiState.value.pendingEquationInitialLatex)
        assertNull(vm.uiState.value.equationSolver.result)
        assertFalse(vm.uiState.value.equationSolver.isSolving)
        assertEquals(0, vm.uiState.value.itemCount)
    }

    @Test
    fun `calculator inserts equation as one undoable step and closes cleanly`() = runTest(testDispatcher) {
        val vm = createViewModel()
        advanceUntilIdle()

        vm.onOpenCalculator()
        assertTrue(vm.uiState.value.isCalculatorOpen)
        vm.onCloseCalculator()
        assertFalse(vm.uiState.value.isCalculatorOpen)
        assertEquals(0, vm.uiState.value.itemCount)

        vm.onOpenCalculator()
        vm.onInsertCalculatorResult("sin(30) = 0.5")
        advanceUntilIdle()
        assertFalse(vm.uiState.value.isCalculatorOpen)
        assertEquals(1, vm.uiState.value.itemCount)
        val eq = assertIs<Element.Equation>(vm.uiState.value.currentElements.single())
        assertEquals("sin(30) = 0.5", eq.latex)
        vm.onUndo()
        advanceUntilIdle()
        assertEquals(0, vm.uiState.value.itemCount)
    }
}
