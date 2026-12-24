package com.chalkmate.feature.board.api

import androidx.lifecycle.SavedStateHandle
import com.chalkmate.core.domain.api.AddPageUseCase
import com.chalkmate.core.domain.api.AddShapeUseCase
import com.chalkmate.core.domain.api.AddStrokeUseCase
import com.chalkmate.core.domain.api.AddTextUseCase
import com.chalkmate.core.domain.api.ClearPageUseCase
import com.chalkmate.core.domain.api.DeleteElementsUseCase
import com.chalkmate.core.domain.api.DeletePageUseCase
import com.chalkmate.core.domain.api.DrawingTool
import com.chalkmate.core.domain.api.DuplicateElementsUseCase
import com.chalkmate.core.domain.api.DuplicatePageUseCase
import com.chalkmate.core.domain.api.EraseStrokesUseCase
import com.chalkmate.core.domain.api.MoveElementsUseCase
import com.chalkmate.core.domain.api.ObserveBoardHistoryUseCase
import com.chalkmate.core.domain.api.OpenOrCreateBoardUseCase
import com.chalkmate.core.domain.api.RedoUseCase
import com.chalkmate.core.domain.api.ReorderElementsUseCase
import com.chalkmate.core.domain.api.UndoUseCase
import com.chalkmate.core.model.Bounds
import com.chalkmate.core.model.CanvasOp
import com.chalkmate.core.model.HighlighterWidthPreset
import com.chalkmate.core.model.PenWidthPreset
import com.chalkmate.core.model.ShapeKind
import com.chalkmate.core.testing.api.FakeBoardRepository
import com.chalkmate.core.testing.api.FakeClock
import com.chalkmate.core.testing.api.FakeDispatcherProvider
import com.chalkmate.core.testing.api.FakeIdGenerator
import com.chalkmate.core.testing.api.FakeSessionSettingsRepository
import com.chalkmate.core.testing.api.FakeTeacherIdProvider
import kotlinx.coroutines.test.TestCoroutineScheduler
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.runTest
import org.junit.jupiter.api.Test
import kotlin.test.assertEquals
import kotlin.test.assertIs
import kotlin.test.assertTrue
import kotlin.time.Instant

@OptIn(kotlinx.coroutines.ExperimentalCoroutinesApi::class)
class BoardViewModelPowerToolsTest {
    private val t0 = Instant.parse("2026-12-24T09:00:00Z")

    @Test
    fun `duplicate page, clear page, z-order reorder, and undo work end-to-end`() = runTest {
        val h = newHarness(testScheduler)
        val vm = h.viewModel
        advanceUntilIdle()
        assertTrue(vm.uiState.value.canDuplicatePage)

        vm.onShapeCreated(ShapeKind.RECTANGLE, Bounds(20.0, 20.0, 120.0, 80.0))
        advanceUntilIdle()
        vm.onShapeCreated(ShapeKind.ELLIPSE, Bounds(40.0, 40.0, 100.0, 80.0))
        advanceUntilIdle()
        val initialIds = vm.uiState.value.currentElements.map { it.id }
        assertEquals(2, initialIds.size)

        vm.onSelectLasso()
        vm.onSelectionChanged(listOf(initialIds.first()))
        assertTrue(vm.uiState.value.canReorderSelectedElements)
        vm.onBringSelectionToFront()
        advanceUntilIdle()
        assertEquals(initialIds.reversed(), vm.uiState.value.currentElements.map { it.id })
        assertIs<CanvasOp.ReorderElements>(h.repo.allOps().last())

        vm.onSendSelectionToBack()
        advanceUntilIdle()
        assertEquals(initialIds, vm.uiState.value.currentElements.map { it.id })

        val originalPageId = vm.uiState.value.activePageId
        vm.onDuplicatePage()
        advanceUntilIdle()
        assertEquals(2, vm.uiState.value.pageCount)
        assertTrue(vm.uiState.value.activePageId != originalPageId)
        assertEquals(2, vm.uiState.value.itemCount)

        vm.onClearPage()
        advanceUntilIdle()
        assertEquals(0, vm.uiState.value.itemCount)
        assertTrue(!vm.uiState.value.canClearPage)

        vm.onUndo()
        advanceUntilIdle()
        assertEquals(2, vm.uiState.value.itemCount)
    }

    @Test
    fun `pen and highlighter width presets persist independently and survive recreation`() = runTest {
        val h = newHarness(testScheduler)
        val vm = h.viewModel
        advanceUntilIdle()

        vm.onSelectTool(DrawingTool.PEN)
        vm.onSelectPenWidthPreset(PenWidthPreset.BOLD)
        vm.onSelectHighlighterWidthPreset(HighlighterWidthPreset.NARROW)
        advanceUntilIdle()

        assertEquals(PenWidthPreset.BOLD, h.settings.getSettings().penWidthPreset)
        assertEquals(HighlighterWidthPreset.NARROW, h.settings.getSettings().highlighterWidthPreset)
        assertEquals(PenWidthPreset.BOLD, vm.uiState.value.penWidthPreset)
        assertEquals(HighlighterWidthPreset.NARROW, vm.uiState.value.highlighterWidthPreset)
    }

    private fun newHarness(scheduler: TestCoroutineScheduler): Harness {
        val ids = FakeIdGenerator()
        val clock = FakeClock(t0)
        val dispatchers = FakeDispatcherProvider(scheduler)
        val repo = FakeBoardRepository()
        val settings = FakeSessionSettingsRepository()
        val teacherIds = FakeTeacherIdProvider()
        val vm = BoardViewModel(
            savedStateHandle = SavedStateHandle(),
            openOrCreateBoard = OpenOrCreateBoardUseCase(repo, repo, ids, clock),
            addStroke = AddStrokeUseCase(repo, teacherIds, ids, clock),
            eraseStrokes = EraseStrokesUseCase(repo, teacherIds, ids, clock),
            addPage = AddPageUseCase(repo, repo, teacherIds, ids, clock),
            deletePage = DeletePageUseCase(repo, repo, teacherIds, ids, clock),
            undo = UndoUseCase(repo, repo, ids, dispatchers, clock),
            redo = RedoUseCase(repo, repo, ids, dispatchers, clock),
            observeBoardHistory = ObserveBoardHistoryUseCase(repo, dispatchers),
            sessionSettingsRepository = settings,
            dispatchers = dispatchers,
            moveElements = MoveElementsUseCase(repo, repo, teacherIds, ids, clock),
            duplicateElements = DuplicateElementsUseCase(repo, repo, teacherIds, ids, clock),
            deleteElements = DeleteElementsUseCase(repo, repo, teacherIds, ids, clock),
            addShape = AddShapeUseCase(repo, repo, teacherIds, ids, clock),
            addText = AddTextUseCase(repo, repo, teacherIds, ids, clock),
            duplicatePage = DuplicatePageUseCase(repo, repo, teacherIds, ids, clock),
            clearPage = ClearPageUseCase(repo, repo, teacherIds, ids, clock),
            reorderElements = ReorderElementsUseCase(repo, repo, teacherIds, ids, clock),
        )
        return Harness(repo, settings, vm)
    }

    private class Harness(
        val repo: FakeBoardRepository,
        val settings: FakeSessionSettingsRepository,
        val viewModel: BoardViewModel,
    )
}
