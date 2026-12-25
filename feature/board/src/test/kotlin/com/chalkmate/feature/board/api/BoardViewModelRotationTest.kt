package com.chalkmate.feature.board.api

import androidx.lifecycle.SavedStateHandle
import com.chalkmate.core.domain.api.AddPageUseCase
import com.chalkmate.core.domain.api.AddShapeUseCase
import com.chalkmate.core.domain.api.AddStrokeUseCase
import com.chalkmate.core.domain.api.DeletePageUseCase
import com.chalkmate.core.domain.api.EraseStrokesUseCase
import com.chalkmate.core.domain.api.ObserveBoardHistoryUseCase
import com.chalkmate.core.domain.api.OpenOrCreateBoardUseCase
import com.chalkmate.core.domain.api.RedoUseCase
import com.chalkmate.core.domain.api.RotateSelectionUseCase
import com.chalkmate.core.domain.api.UndoUseCase
import com.chalkmate.core.model.Bounds
import com.chalkmate.core.model.ColorToken
import com.chalkmate.core.model.Element
import com.chalkmate.core.model.ShapeKind
import com.chalkmate.core.testing.api.FakeBoardRepository
import com.chalkmate.core.testing.api.FakeClock
import com.chalkmate.core.testing.api.FakeDispatcherProvider
import com.chalkmate.core.testing.api.FakeIdGenerator
import com.chalkmate.core.testing.api.FakeSessionSettingsRepository
import com.chalkmate.core.testing.api.FakeTeacherIdProvider
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import org.junit.jupiter.api.AfterEach
import org.junit.jupiter.api.BeforeEach
import org.junit.jupiter.api.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertTrue

@OptIn(ExperimentalCoroutinesApi::class)
class BoardViewModelRotationTest {
    private val testDispatcher = StandardTestDispatcher()

    @BeforeEach
    fun setUp() {
        Dispatchers.setMain(testDispatcher)
    }

    @AfterEach
    fun tearDown() {
        Dispatchers.resetMain()
    }

    @Test
    fun `rotating single shape updates selection id announces angle resets and undoes cleanly`() =
        runTest(testDispatcher) {
            val vm = createViewModel(this)
            advanceUntilIdle()
            vm.onSelectShape(ShapeKind.RECTANGLE)
            vm.onShapeCreated(ShapeKind.RECTANGLE, Bounds(100.0, 120.0, 260.0, 180.0))
            advanceUntilIdle()
            val original = vm.uiState.value.currentElements.single() as Element.Shape

            vm.onSelectLasso()
            vm.onSelectionChanged(listOf(original.id))
            advanceUntilIdle()
            assertEquals(original.id, vm.uiState.value.singleSelectedElementId)
            assertTrue(vm.uiState.value.canRotateSelectedElement)
            assertFalse(vm.uiState.value.canResetSelectedElementRotation)

            vm.onRotateSelection(15.0)
            advanceUntilIdle()
            val rotated15 = vm.uiState.value.currentElements.single() as Element.Shape
            assertEquals(15.0, rotated15.rotation)
            assertEquals(listOf(rotated15.id), vm.uiState.value.selectedElementIds)
            assertTrue(vm.uiState.value.canResetSelectedElementRotation)
            assertEquals(RotationFeedback.Rotated(15), vm.uiState.value.rotationFeedback)

            vm.onRotationFeedbackShown()
            assertNull(vm.uiState.value.rotationFeedback)

            vm.onRotateSelection(90.0)
            advanceUntilIdle()
            val rotated105 = vm.uiState.value.currentElements.single() as Element.Shape
            assertEquals(rotated15.id, rotated105.id)
            assertEquals(105.0, rotated105.rotation)
            assertEquals(RotationFeedback.Rotated(105), vm.uiState.value.rotationFeedback)

            vm.onResetSelectionRotation()
            advanceUntilIdle()
            val reset = vm.uiState.value.currentElements.single() as Element.Shape
            assertEquals(0.0, reset.rotation)
            assertFalse(vm.uiState.value.canResetSelectedElementRotation)
            assertEquals(RotationFeedback.Reset, vm.uiState.value.rotationFeedback)

            // Resetting again when already at zero is a no-op and does not stall.
            vm.onRotationFeedbackShown()
            vm.onResetSelectionRotation()
            advanceUntilIdle()
            assertNull(vm.uiState.value.rotationFeedback)

            // Undo reset -> 105°, undo +90° -> 15°, undo +15° -> original unset rotation.
            vm.onUndo()
            advanceUntilIdle()
            assertEquals(105.0, vm.uiState.value.currentElements.single().rotation)
            vm.onUndo()
            advanceUntilIdle()
            assertEquals(15.0, vm.uiState.value.currentElements.single().rotation)
            vm.onUndo()
            advanceUntilIdle()
            assertEquals(original, vm.uiState.value.currentElements.single())

            // Redo restores first rotation cleanly.
            vm.onRedo()
            advanceUntilIdle()
            assertEquals(15.0, vm.uiState.value.currentElements.single().rotation)
        }

    @Test
    fun `rotating negative delta normalizes angle into minus 180 to 180 range`() = runTest(testDispatcher) {
        val vm = createViewModel(this)
        advanceUntilIdle()
        vm.onSelectShape(ShapeKind.LINE)
        vm.onShapeCreated(ShapeKind.LINE, Bounds(50.0, 50.0, 200.0, 80.0))
        advanceUntilIdle()
        val line = vm.uiState.value.currentElements.single()

        vm.onSelectLasso()
        vm.onSelectionChanged(listOf(line.id))
        vm.onRotateSelection(-15.0)
        advanceUntilIdle()
        val rotated = vm.uiState.value.currentElements.single()
        assertEquals(-15.0, rotated.rotation)
        assertEquals(RotationFeedback.Rotated(-15), vm.uiState.value.rotationFeedback)
        assertEquals(ColorToken("ink.default"), (rotated as Element.Shape).style.stroke)
    }

    private fun createViewModel(scope: TestScope): BoardViewModel {
        val repo = FakeBoardRepository()
        val settings = FakeSessionSettingsRepository()
        val teacher = FakeTeacherIdProvider()
        val ids = FakeIdGenerator()
        val clock = FakeClock()
        val dispatchers = FakeDispatcherProvider(scope.testScheduler)
        return BoardViewModel(
            savedStateHandle = SavedStateHandle(),
            openOrCreateBoard = OpenOrCreateBoardUseCase(repo, repo, ids, clock),
            addStroke = AddStrokeUseCase(repo, teacher, ids, clock),
            eraseStrokes = EraseStrokesUseCase(repo, teacher, ids, clock),
            addPage = AddPageUseCase(repo, repo, teacher, ids, clock),
            deletePage = DeletePageUseCase(repo, repo, teacher, ids, clock),
            undo = UndoUseCase(repo, repo, ids, dispatchers, clock),
            redo = RedoUseCase(repo, repo, ids, dispatchers, clock),
            observeBoardHistory = ObserveBoardHistoryUseCase(repo, dispatchers),
            sessionSettingsRepository = settings,
            dispatchers = dispatchers,
            addShape = AddShapeUseCase(repo, repo, teacher, ids, clock),
            rotateSelection = RotateSelectionUseCase(repo, repo, teacher, ids, clock),
        )
    }
}
