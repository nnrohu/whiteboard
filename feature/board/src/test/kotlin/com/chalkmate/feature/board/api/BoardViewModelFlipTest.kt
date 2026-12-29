package com.chalkmate.feature.board.api

import androidx.lifecycle.SavedStateHandle
import com.chalkmate.core.domain.api.AddPageUseCase
import com.chalkmate.core.domain.api.AddShapeUseCase
import com.chalkmate.core.domain.api.AddStrokeUseCase
import com.chalkmate.core.domain.api.DeletePageUseCase
import com.chalkmate.core.domain.api.EraseStrokesUseCase
import com.chalkmate.core.domain.api.FlipAxis
import com.chalkmate.core.domain.api.FlipSelectionUseCase
import com.chalkmate.core.domain.api.ObserveBoardHistoryUseCase
import com.chalkmate.core.domain.api.OpenOrCreateBoardUseCase
import com.chalkmate.core.domain.api.RedoUseCase
import com.chalkmate.core.domain.api.UndoUseCase
import com.chalkmate.core.model.Bounds
import com.chalkmate.core.model.Brush
import com.chalkmate.core.model.BrushFamily
import com.chalkmate.core.model.ColorToken
import com.chalkmate.core.model.Element
import com.chalkmate.core.model.ElementId
import com.chalkmate.core.model.ShapeKind
import com.chalkmate.core.model.StrokePoint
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
import kotlin.test.assertTrue

@OptIn(ExperimentalCoroutinesApi::class)
class BoardViewModelFlipTest {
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
    fun `flipping single stroke horizontally and vertically mirrors points and undoes cleanly`() =
        runTest(testDispatcher) {
            val vm = createViewModel(this)
            advanceUntilIdle()
            val pageId = vm.uiState.value.activePageId!!
            val stroke = sampleStroke(FakeIdGenerator().nextElementId(), x0 = 100.0, y0 = 100.0, x1 = 300.0, y1 = 220.0)
            vm.onStrokesFinished(pageId, listOf(stroke))
            advanceUntilIdle()
            val original = vm.uiState.value.currentElements.single() as Element.Stroke

            vm.onSelectLasso()
            vm.onSelectionChanged(listOf(original.id))
            advanceUntilIdle()
            assertTrue(vm.uiState.value.canFlipSelectedElements)

            vm.onFlipSelection(FlipAxis.HORIZONTAL)
            advanceUntilIdle()
            val flippedH = vm.uiState.value.currentElements.single() as Element.Stroke
            assertEquals(300.0, flippedH.points.first().x)
            assertEquals(100.0, flippedH.points.last().x)
            assertEquals(100.0, flippedH.points.first().y)

            vm.onFlipSelection(FlipAxis.VERTICAL)
            advanceUntilIdle()
            val flippedHV = vm.uiState.value.currentElements.single() as Element.Stroke
            assertEquals(220.0, flippedHV.points.first().y)
            assertEquals(100.0, flippedHV.points.last().y)

            vm.onUndo()
            advanceUntilIdle()
            assertEquals(flippedH, vm.uiState.value.currentElements.single())
            vm.onUndo()
            advanceUntilIdle()
            assertEquals(original, vm.uiState.value.currentElements.single())
            vm.onRedo()
            advanceUntilIdle()
            assertEquals(flippedH, vm.uiState.value.currentElements.single())
        }

    @Test
    fun `lone shape disables flip and acts as a no-op`() = runTest(testDispatcher) {
        val vm = createViewModel(this)
        advanceUntilIdle()
        vm.onSelectShape(ShapeKind.RECTANGLE)
        vm.onShapeCreated(ShapeKind.RECTANGLE, Bounds(100.0, 120.0, 200.0, 150.0))
        advanceUntilIdle()
        val shape = vm.uiState.value.currentElements.single()

        vm.onSelectLasso()
        vm.onSelectionChanged(listOf(shape.id))
        advanceUntilIdle()
        assertFalse(vm.uiState.value.canFlipSelectedElements)

        vm.onFlipSelection(FlipAxis.HORIZONTAL)
        advanceUntilIdle()
        assertEquals(shape, vm.uiState.value.currentElements.single())
    }

    @Test
    fun `flipping multi-element selection reflects positions in one undoable group`() = runTest(testDispatcher) {
        val vm = createViewModel(this)
        advanceUntilIdle()
        val pageId = vm.uiState.value.activePageId!!
        val stroke = sampleStroke(FakeIdGenerator().nextElementId(), x0 = 100.0, y0 = 100.0, x1 = 200.0, y1 = 160.0)
        vm.onStrokesFinished(pageId, listOf(stroke))
        advanceUntilIdle()
        vm.onSelectShape(ShapeKind.RECTANGLE)
        vm.onShapeCreated(ShapeKind.RECTANGLE, Bounds(400.0, 100.0, 100.0, 60.0))
        advanceUntilIdle()
        val originals = vm.uiState.value.currentElements
        val shape = originals.first { it is Element.Shape }
        val addedStroke = originals.first { it is Element.Stroke }

        vm.onSelectLasso()
        vm.onSelectionChanged(listOf(addedStroke.id, shape.id))
        advanceUntilIdle()
        assertTrue(vm.uiState.value.canFlipSelectedElements)

        vm.onFlipSelection(FlipAxis.HORIZONTAL)
        advanceUntilIdle()
        val afterShape = vm.uiState.value.currentElements.first { it.id == shape.id }
        assertEquals(100.0, afterShape.bounds.x)

        vm.onUndo()
        advanceUntilIdle()
        assertEquals(originals, vm.uiState.value.currentElements)
    }

    private fun sampleStroke(id: ElementId, x0: Double, y0: Double, x1: Double, y1: Double): Element.Stroke =
        Element.Stroke(
            id = id,
            bounds = Bounds(x0, y0, x1 - x0, y1 - y0),
            brush = Brush(BrushFamily.PEN, 4.0, ColorToken("ink.default")),
            points = listOf(StrokePoint(x0, y0, 0.5, 0L), StrokePoint(x1, y1, 0.5, 10L)),
        )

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
            flipSelection = FlipSelectionUseCase(repo, repo, teacher, ids, clock),
        )
    }
}
