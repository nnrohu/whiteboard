package com.chalkmate.feature.board.api

import androidx.lifecycle.SavedStateHandle
import com.chalkmate.core.domain.api.AddPageUseCase
import com.chalkmate.core.domain.api.AddStrokeUseCase
import com.chalkmate.core.domain.api.BoardReader
import com.chalkmate.core.domain.api.CorruptOpLogException
import com.chalkmate.core.domain.api.DeleteElementsUseCase
import com.chalkmate.core.domain.api.DeletePageUseCase
import com.chalkmate.core.domain.api.DrawingTool
import com.chalkmate.core.domain.api.DuplicateElementsUseCase
import com.chalkmate.core.domain.api.EraseStrokesUseCase
import com.chalkmate.core.domain.api.InvalidCanvasOpException
import com.chalkmate.core.domain.api.MoveElementsUseCase
import com.chalkmate.core.domain.api.ObserveBoardHistoryUseCase
import com.chalkmate.core.domain.api.OpenOrCreateBoardUseCase
import com.chalkmate.core.domain.api.RedoUseCase
import com.chalkmate.core.domain.api.SetPageBackgroundUseCase
import com.chalkmate.core.domain.api.SetPageTitleUseCase
import com.chalkmate.core.domain.api.UndoUseCase
import com.chalkmate.core.model.Author
import com.chalkmate.core.model.Board
import com.chalkmate.core.model.BoardId
import com.chalkmate.core.model.CanvasOp
import com.chalkmate.core.model.ColorToken
import com.chalkmate.core.model.Element
import com.chalkmate.core.model.ElementId
import com.chalkmate.core.model.LassoHitTest
import com.chalkmate.core.model.PageBackground
import com.chalkmate.core.model.PageSpec
import com.chalkmate.core.testing.api.FakeBoardRepository
import com.chalkmate.core.testing.api.FakeClock
import com.chalkmate.core.testing.api.FakeDispatcherProvider
import com.chalkmate.core.testing.api.FakeIdGenerator
import com.chalkmate.core.testing.api.FakeSessionSettingsRepository
import com.chalkmate.core.testing.api.FakeTeacherIdProvider
import com.chalkmate.core.testing.api.LassoFixtures
import com.chalkmate.core.testing.api.PageTitleFixtures
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.test.TestCoroutineScheduler
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import org.junit.jupiter.api.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertIs
import kotlin.test.assertNull
import kotlin.test.assertTrue
import kotlin.time.Instant

@OptIn(ExperimentalCoroutinesApi::class)
class BoardViewModelLassoAndTitleTest {
    @Test
    fun `onSetPageTitle writes 1_4 op skips no-ops clears with null and supports undo redo`() = runTest {
        val h = Harness(testScheduler)
        val initialOps = PageTitleFixtures.setRenameClearUndoRedoOps().take(1)
        val boardId = PageTitleFixtures.BOARD_ID
        val pageId = PageTitleFixtures.PAGE_ID
        h.repository.appendAll(initialOps)
        h.settings.updateSettings { it.withLastLocation(boardId, pageId) }

        val vm = h.createViewModel()
        advanceUntilIdle()
        assertNull(vm.uiState.value.currentPage?.title)
        val writesBefore = h.repository.writeCount

        // Blank / unchanged clear is skipped.
        vm.onSetPageTitle(pageId, "   ")
        advanceUntilIdle()
        assertEquals(writesBefore, h.repository.writeCount)

        // Setting trims whitespace and emits canvas-ops 1.4.
        vm.onSetPageTitle(pageId, "  ${PageTitleFixtures.INITIAL_TITLE}  ")
        advanceUntilIdle()
        assertEquals(PageTitleFixtures.INITIAL_TITLE, vm.uiState.value.currentPage?.title)
        val setOp = assertIs<CanvasOp.SetPageTitle>(h.repository.allOps().last())
        assertEquals(CanvasOp.SCHEMA_VERSION_1_4, setOp.schemaVersion)
        assertEquals(PageTitleFixtures.INITIAL_TITLE, setOp.title)
        val writesAfterSet = h.repository.writeCount

        // Unchanged normalized title skips write.
        vm.onSetPageTitle(pageId, "  ${PageTitleFixtures.INITIAL_TITLE}  ")
        advanceUntilIdle()
        assertEquals(writesAfterSet, h.repository.writeCount)

        // Rename, clear, undo, redo.
        vm.onSetPageTitle(pageId, PageTitleFixtures.RENAMED_TITLE)
        advanceUntilIdle()
        assertEquals(PageTitleFixtures.RENAMED_TITLE, vm.uiState.value.currentPage?.title)

        vm.onSetPageTitle(pageId, null)
        advanceUntilIdle()
        assertNull(vm.uiState.value.currentPage?.title)

        vm.onUndo()
        advanceUntilIdle()
        assertEquals(PageTitleFixtures.RENAMED_TITLE, vm.uiState.value.currentPage?.title)

        vm.onUndo()
        advanceUntilIdle()
        assertEquals(PageTitleFixtures.INITIAL_TITLE, vm.uiState.value.currentPage?.title)

        vm.onRedo()
        advanceUntilIdle()
        assertEquals(PageTitleFixtures.RENAMED_TITLE, vm.uiState.value.currentPage?.title)

        // Invalid >80 char title is dropped safely without crashing.
        val writesBeforeInvalid = h.repository.writeCount
        vm.onSetPageTitle(pageId, "a".repeat(CanvasOp.BOARD_TITLE_MAX_CODE_POINTS + 1))
        advanceUntilIdle()
        assertEquals(writesBeforeInvalid, h.repository.writeCount)
        assertEquals(PageTitleFixtures.RENAMED_TITLE, vm.uiState.value.currentPage?.title)
    }

    @Test
    fun `lasso mode leaves SessionSettings untouched and clears on tool color page zoom and explicit clear`() =
        runTest {
            val h = Harness(testScheduler)
            val ops = LassoFixtures.multiStrokePageOps()
            val boardId = LassoFixtures.BOARD_ID
            val page1 = LassoFixtures.PAGE_ID
            val page2 = h.ids.nextPageId()
            h.repository.appendAll(ops)
            h.repository.append(
                CanvasOp.CreatePage(
                    opId = h.ids.nextOpId(),
                    boardId = boardId,
                    pageId = page2,
                    author = Author.Teacher(h.teacherIds.getOrCreateTeacherId()),
                    page = PageSpec(index = 1, background = PageBackground.PLAIN),
                    createdAt = h.clock.now(),
                ),
            )
            h.settings.updateSettings {
                it.withLastLocation(boardId, page1).withSelectedTool(DrawingTool.HIGHLIGHTER)
            }

            val vm = h.createViewModel()
            advanceUntilIdle()

            val strokes = vm.uiState.value.currentStrokes
            val hitIds = LassoHitTest.selectStrokes(strokes, LassoFixtures.lassoPolygon())
            assertEquals(2, hitIds.size)

            vm.onSelectLasso()
            assertTrue(vm.uiState.value.isLassoActive)
            assertEquals(DrawingTool.HIGHLIGHTER, vm.uiState.value.selectedTool)
            assertEquals(DrawingTool.HIGHLIGHTER, h.settings.getSettings().selectedTool)

            // Unknown IDs are ignored and duplicates are deduplicated.
            vm.onSelectionChanged(hitIds + listOf(hitIds.first(), ElementId("e_missing")))
            assertEquals(hitIds, vm.uiState.value.selectedElementIds)

            // Clear selection keeps Lasso active.
            vm.onClearSelection()
            assertTrue(vm.uiState.value.isLassoActive)
            assertTrue(vm.uiState.value.selectedElementIds.isEmpty())

            // Zoom clears selection.
            vm.onSelectionChanged(hitIds)
            vm.onZoomIn()
            assertTrue(vm.uiState.value.selectedElementIds.isEmpty())

            // Page switch clears selection.
            vm.onSelectionChanged(hitIds)
            vm.onNextPage()
            advanceUntilIdle()
            assertTrue(vm.uiState.value.selectedElementIds.isEmpty())

            // Switching to Pen exits Lasso and clears selection.
            vm.onPreviousPage()
            advanceUntilIdle()
            vm.onSelectionChanged(hitIds)
            vm.onSelectTool(DrawingTool.PEN)
            advanceUntilIdle()
            assertFalse(vm.uiState.value.isLassoActive)
            assertTrue(vm.uiState.value.selectedElementIds.isEmpty())
            assertEquals(DrawingTool.PEN, vm.uiState.value.selectedTool)

            // Picking a colour exits Lasso and clears selection.
            vm.onSelectLasso()
            vm.onSelectionChanged(hitIds)
            vm.onSelectColor(ColorToken("ink.blue"))
            advanceUntilIdle()
            assertFalse(vm.uiState.value.isLassoActive)
            assertTrue(vm.uiState.value.selectedElementIds.isEmpty())
        }

    @Test
    fun `move duplicate and delete commit as single undoable groups preserving order and selection rules`() = runTest {
        val h = Harness(testScheduler)
        h.repository.appendAll(LassoFixtures.multiStrokePageOps())
        h.settings.updateSettings { it.withLastLocation(LassoFixtures.BOARD_ID, LassoFixtures.PAGE_ID) }

        val vm = h.createViewModel()
        advanceUntilIdle()

        val initialStrokes = vm.uiState.value.currentStrokes
        val initialOrder = initialStrokes.map { it.id }
        val hitIds = LassoHitTest.selectStrokes(initialStrokes, LassoFixtures.lassoPolygon())
        vm.onSelectLasso()
        vm.onSelectionChanged(hitIds)

        // Move keeps selection and writes grouped 1.1 update_element ops.
        vm.onMoveSelectionCommit(hitIds, LassoFixtures.MOVE_DELTA.dx, LassoFixtures.MOVE_DELTA.dy)
        advanceUntilIdle()
        assertEquals(hitIds, vm.uiState.value.selectedElementIds)
        val movedFirst = vm.uiState.value.currentStrokes.first { it.id == hitIds.first() }
        assertEquals(initialStrokes.first().points.first().x + LassoFixtures.MOVE_DELTA.dx, movedFirst.points.first().x)

        vm.onUndo()
        advanceUntilIdle()
        val revertedFirst = vm.uiState.value.currentStrokes.first { it.id == hitIds.first() }
        assertEquals(initialStrokes.first().points.first().x, revertedFirst.points.first().x)

        // Duplicate selects the newly created copy IDs; Undo removes copies and clears selection.
        vm.onDuplicateSelection()
        advanceUntilIdle()
        assertEquals(5, vm.uiState.value.currentStrokes.size)
        val copyIds = vm.uiState.value.selectedElementIds
        assertEquals(2, copyIds.size)
        assertTrue(copyIds.none { it in initialOrder })

        vm.onUndo()
        advanceUntilIdle()
        assertEquals(3, vm.uiState.value.currentStrokes.size)
        assertTrue(vm.uiState.value.selectedElementIds.isEmpty())

        // Delete removes selected strokes; Undo restores exact stacking order.
        vm.onSelectionChanged(hitIds)
        vm.onDeleteSelection()
        advanceUntilIdle()
        assertEquals(1, vm.uiState.value.currentStrokes.size)
        assertTrue(vm.uiState.value.selectedElementIds.isEmpty())

        vm.onUndo()
        advanceUntilIdle()
        assertEquals(initialOrder, vm.uiState.value.currentStrokes.map(Element.Stroke::id))
    }

    @Test
    fun `rejected duplicate keeps board usable and corrupt write clears lasso state`() = runTest {
        val gate = CompletableDeferred<Unit>()
        val h = Harness(testScheduler, openGate = gate)
        h.repository.appendAll(LassoFixtures.multiStrokePageOps())
        h.settings.updateSettings { it.withLastLocation(LassoFixtures.BOARD_ID, LassoFixtures.PAGE_ID) }

        val vm = h.createViewModel()
        runCurrent()
        assertFalse(vm.uiState.value.canEditPageTitle)

        gate.complete(Unit)
        advanceUntilIdle()
        assertTrue(vm.uiState.value.canEditPageTitle)

        val hitIds = LassoHitTest.selectStrokes(vm.uiState.value.currentStrokes, LassoFixtures.lassoPolygon())
        vm.onSelectLasso()
        vm.onSelectionChanged(hitIds)

        h.repository.failNextWriteWith(InvalidCanvasOpException("rejected"))
        vm.onDuplicateSelection()
        advanceUntilIdle()
        assertFalse(vm.uiState.value.isCorrupt)
        assertEquals(hitIds, vm.uiState.value.selectedElementIds)

        h.repository.failNextWriteWith(CorruptOpLogException(LassoFixtures.BOARD_ID, "corrupt"))
        vm.onDuplicateSelection()
        advanceUntilIdle()
        assertTrue(vm.uiState.value.isCorrupt)
        assertFalse(vm.uiState.value.isLassoActive)
        assertTrue(vm.uiState.value.selectedElementIds.isEmpty())
    }

    private class Harness(scheduler: TestCoroutineScheduler, private val openGate: CompletableDeferred<Unit>? = null) {
        val clock = FakeClock(Instant.parse("2026-12-23T12:00:00Z"))
        val ids = FakeIdGenerator(clock)
        val dispatchers = FakeDispatcherProvider(scheduler)
        val repository = FakeBoardRepository()
        val settings = FakeSessionSettingsRepository()
        val teacherIds = FakeTeacherIdProvider(idGenerator = ids)

        private val boardReader = object : BoardReader {
            override fun observeBoardIds(): Flow<List<BoardId>> = repository.observeBoardIds()

            override fun observeBoard(boardId: BoardId): Flow<Board?> = repository.observeBoard(boardId)

            override suspend fun getBoard(boardId: BoardId): Board? {
                openGate?.await()
                return repository.getBoard(boardId)
            }
        }

        fun createViewModel(savedStateHandle: SavedStateHandle = SavedStateHandle()): BoardViewModel = BoardViewModel(
            savedStateHandle = savedStateHandle,
            openOrCreateBoard = OpenOrCreateBoardUseCase(boardReader, repository, ids, clock),
            addStroke = AddStrokeUseCase(repository, teacherIds, ids, clock),
            eraseStrokes = EraseStrokesUseCase(repository, teacherIds, ids, clock),
            addPage = AddPageUseCase(repository, repository, teacherIds, ids, clock),
            deletePage = DeletePageUseCase(repository, repository, teacherIds, ids, clock),
            undo = UndoUseCase(repository, repository, ids, dispatchers, clock),
            redo = RedoUseCase(repository, repository, ids, dispatchers, clock),
            observeBoardHistory = ObserveBoardHistoryUseCase(repository, dispatchers),
            sessionSettingsRepository = settings,
            dispatchers = dispatchers,
            pageRevisionReader = repository,
            pageOpReader = repository,
            setPageBackground = SetPageBackgroundUseCase(repository, repository, teacherIds, ids, clock),
            setPageTitle = SetPageTitleUseCase(repository, repository, teacherIds, ids, clock),
            moveElements = MoveElementsUseCase(repository, repository, teacherIds, ids, clock),
            duplicateElements = DuplicateElementsUseCase(repository, repository, teacherIds, ids, clock),
            deleteElements = DeleteElementsUseCase(repository, repository, teacherIds, ids, clock),
        )
    }
}
