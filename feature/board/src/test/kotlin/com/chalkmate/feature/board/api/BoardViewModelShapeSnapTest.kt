package com.chalkmate.feature.board.api

import androidx.lifecycle.SavedStateHandle
import com.chalkmate.core.domain.api.AddPageUseCase
import com.chalkmate.core.domain.api.AddStrokeUseCase
import com.chalkmate.core.domain.api.DeletePageUseCase
import com.chalkmate.core.domain.api.EraseStrokesUseCase
import com.chalkmate.core.domain.api.ObserveBoardHistoryUseCase
import com.chalkmate.core.domain.api.OpenOrCreateBoardUseCase
import com.chalkmate.core.domain.api.RedoUseCase
import com.chalkmate.core.domain.api.SnapSelectionToShapeUseCase
import com.chalkmate.core.domain.api.UndoUseCase
import com.chalkmate.core.model.Element
import com.chalkmate.core.model.ShapeKind
import com.chalkmate.core.testing.api.ClassroomV3Fixtures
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
import kotlin.test.assertIs
import kotlin.test.assertNull
import kotlin.test.assertTrue

@OptIn(ExperimentalCoroutinesApi::class)
class BoardViewModelShapeSnapTest {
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
    fun `snapping single stroke replaces with shape, selects it, announces, and undoes in one step`() =
        runTest(testDispatcher) {
            val vm = createViewModel(this)
            advanceUntilIdle()
            val pageId = vm.uiState.value.currentPage!!.id
            val rectStroke = ClassroomV3Fixtures.rectangleStroke()
            vm.onStrokesFinished(pageId, listOf(rectStroke))
            advanceUntilIdle()

            vm.onSelectLasso()
            vm.onSelectionChanged(listOf(rectStroke.id))
            advanceUntilIdle()
            assertEquals(rectStroke.id, vm.uiState.value.singleSelectedStrokeId)
            assertTrue(vm.uiState.value.canSnapSelectedStroke)

            vm.onSnapSelectionToShape()
            advanceUntilIdle()
            val snappedElement = assertIs<Element.Shape>(vm.uiState.value.currentElements.single())
            assertEquals(ShapeKind.RECTANGLE, snappedElement.shape)
            assertEquals(listOf(snappedElement.id), vm.uiState.value.selectedElementIds)
            assertEquals(ShapeSnapFeedback.Snapped(ShapeKind.RECTANGLE), vm.uiState.value.shapeSnapFeedback)

            vm.onShapeSnapFeedbackShown()
            assertNull(vm.uiState.value.shapeSnapFeedback)

            vm.onUndo()
            advanceUntilIdle()
            assertEquals(listOf(rectStroke), vm.uiState.value.currentElements)
        }

    @Test
    fun `ambiguous stroke stays untouched and reports unrecognized feedback`() = runTest(testDispatcher) {
        val vm = createViewModel(this)
        advanceUntilIdle()
        val pageId = vm.uiState.value.currentPage!!.id
        val scribble = ClassroomV3Fixtures.ambiguousScribbleStroke()
        vm.onStrokesFinished(pageId, listOf(scribble))
        advanceUntilIdle()

        vm.onSelectLasso()
        vm.onSelectionChanged(listOf(scribble.id))
        vm.onSnapSelectionToShape()
        advanceUntilIdle()

        assertEquals(listOf(scribble), vm.uiState.value.currentElements)
        assertEquals(ShapeSnapFeedback.Unrecognized, vm.uiState.value.shapeSnapFeedback)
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
            snapSelectionToShape = SnapSelectionToShapeUseCase(repo, repo, teacher, ids, clock = clock),
        )
    }
}
