package com.chalkmate.feature.board.api

import androidx.lifecycle.SavedStateHandle
import com.chalkmate.core.domain.api.AddEquationUseCase
import com.chalkmate.core.domain.api.AddPageUseCase
import com.chalkmate.core.domain.api.AddStrokeUseCase
import com.chalkmate.core.domain.api.DeletePageUseCase
import com.chalkmate.core.domain.api.EraseStrokesUseCase
import com.chalkmate.core.domain.api.InsertSolvedStepsUseCase
import com.chalkmate.core.domain.api.MathOperation
import com.chalkmate.core.domain.api.MathSolveResult
import com.chalkmate.core.domain.api.ObserveBoardHistoryUseCase
import com.chalkmate.core.domain.api.OpenOrCreateBoardUseCase
import com.chalkmate.core.domain.api.RedoUseCase
import com.chalkmate.core.domain.api.UndoUseCase
import com.chalkmate.core.domain.api.UpdateEquationUseCase
import com.chalkmate.core.model.ColorToken
import com.chalkmate.core.testing.api.FakeBoardRepository
import com.chalkmate.core.testing.api.FakeDispatcherProvider
import com.chalkmate.core.testing.api.FakeIdGenerator
import com.chalkmate.core.testing.api.FakeMathSolver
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
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue

@OptIn(ExperimentalCoroutinesApi::class)
class BoardViewModelEquationSolverTest {
    private val testDispatcher = StandardTestDispatcher()

    @BeforeEach
    fun setUp() = Dispatchers.setMain(testDispatcher)

    @AfterEach
    fun tearDown() = Dispatchers.resetMain()

    @Test
    fun `solves expression inserts grouped result and steps and undoes in one step`() = runTest(testDispatcher) {
        val ids = FakeIdGenerator()
        val repo = FakeBoardRepository()
        val teacher = FakeTeacherIdProvider()
        val settings = FakeSessionSettingsRepository()
        val dispatchers = FakeDispatcherProvider(testDispatcher)
        val solver = FakeMathSolver {
            Result.success(
                MathSolveResult(
                    operation = MathOperation.SOLVE,
                    variable = "x",
                    result = "x = 6",
                    latex = "x = 6",
                    steps = listOf("Start", "Subtract 5", "Divide by 2"),
                ),
            )
        }
        val vm = BoardViewModel(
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
            updateEquation = UpdateEquationUseCase(repo, repo, teacher, ids),
            mathSolver = solver,
            insertSolvedSteps = InsertSolvedStepsUseCase(repo, repo, teacher, ids),
        )
        advanceUntilIdle()
        vm.onInsertEquationClick()
        vm.onSelectSolverOperation(MathOperation.SOLVE)
        vm.onSolveEquation("2*x + 5 = 17")
        advanceUntilIdle()
        assertEquals("x = 6", vm.uiState.value.equationSolver.result?.result)

        vm.onInsertSolvedSteps(ColorToken("ink.blue"), 48.0)
        advanceUntilIdle()
        assertNull(vm.uiState.value.pendingEquationInsertBounds)
        assertEquals(2, vm.uiState.value.itemCount)

        vm.onUndo()
        advanceUntilIdle()
        assertEquals(0, vm.uiState.value.itemCount)

        solver.setHandler { Result.failure(IllegalStateException("Offline")) }
        vm.onInsertEquationClick()
        vm.onSolveEquation("2*x + 5 = 17")
        advanceUntilIdle()
        assertNotNull(vm.uiState.value.equationSolver.errorMessage)
        assertTrue(vm.uiState.value.equationSolver.errorMessage!!.contains("Offline"))
    }
}
