package com.chalkmate.feature.board.api

import androidx.lifecycle.SavedStateHandle
import com.chalkmate.core.designsystem.ChalkmateStrokeTokens
import com.chalkmate.core.domain.api.AddPageUseCase
import com.chalkmate.core.domain.api.AddStrokeUseCase
import com.chalkmate.core.domain.api.BoardReader
import com.chalkmate.core.domain.api.DeletePageUseCase
import com.chalkmate.core.domain.api.EraseStrokesUseCase
import com.chalkmate.core.domain.api.ObserveBoardHistoryUseCase
import com.chalkmate.core.domain.api.OpenOrCreateBoardUseCase
import com.chalkmate.core.domain.api.RedoUseCase
import com.chalkmate.core.domain.api.SessionSettings
import com.chalkmate.core.domain.api.UndoUseCase
import com.chalkmate.core.model.Author
import com.chalkmate.core.model.Board
import com.chalkmate.core.model.BoardId
import com.chalkmate.core.model.Bounds
import com.chalkmate.core.model.Brush
import com.chalkmate.core.model.BrushFamily
import com.chalkmate.core.model.CanvasOp
import com.chalkmate.core.model.ColorToken
import com.chalkmate.core.model.Element
import com.chalkmate.core.model.ElementId
import com.chalkmate.core.model.PageBackground
import com.chalkmate.core.model.PageId
import com.chalkmate.core.model.PageSpec
import com.chalkmate.core.model.StrokePoint
import com.chalkmate.core.model.SystemReason
import com.chalkmate.core.testing.api.FakeBoardRepository
import com.chalkmate.core.testing.api.FakeClock
import com.chalkmate.core.testing.api.FakeDispatcherProvider
import com.chalkmate.core.testing.api.FakeIdGenerator
import com.chalkmate.core.testing.api.FakeSessionSettingsRepository
import com.chalkmate.core.testing.api.FakeTeacherIdProvider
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
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue

@OptIn(ExperimentalCoroutinesApi::class)
class BoardViewModelSprint3Test {
    @Test
    fun `loading state exposes page revision before log decodes and blocks input until ready`() = runTest {
        val gate = CompletableDeferred<Unit>()
        val h = Harness(testScheduler, openGate = gate)
        val (boardId, pageId) = h.seedBoardWithOneStroke()
        val expectedRevision = assertNotNull(h.repository.getPageRevision(boardId, pageId)).lastSeq
        h.settings.updateSettings { it.withLastLocation(boardId, pageId) }

        val vm = h.createViewModel()
        runCurrent()

        val loadingState = vm.uiState.value
        assertFalse(loadingState.isReady)
        assertFalse(loadingState.strokesLoaded)
        assertEquals(boardId, loadingState.boardId)
        assertEquals(pageId, loadingState.pendingPageId)
        assertEquals(pageId, loadingState.activePageId)
        assertEquals(expectedRevision, loadingState.pageRevision)
        assertFalse(loadingState.canUndo)
        assertFalse(loadingState.canRedo)
        assertFalse(loadingState.canDeletePage)
        assertFalse(loadingState.canGoPrevious)
        assertFalse(loadingState.canGoNext)
        assertEquals(0, h.repository.fullReadCount)

        val writesBefore = h.repository.writeCount
        val extraStroke = h.stroke()
        vm.onStrokesFinished(pageId, listOf(extraStroke))
        vm.onEraseHits(listOf(extraStroke.id))
        vm.onAddPage()
        vm.onDeletePage()
        vm.onUndo()
        vm.onRedo()
        vm.onPreviousPage()
        vm.onNextPage()
        runCurrent()
        assertEquals(writesBefore, h.repository.writeCount)

        gate.complete(Unit)
        advanceUntilIdle()

        val readyState = vm.uiState.value
        assertTrue(readyState.isReady)
        assertTrue(readyState.strokesLoaded)
        assertNull(readyState.pendingPageId)
        assertEquals(pageId, readyState.currentPage?.id)
        assertEquals(expectedRevision, readyState.pageRevision)
        assertTrue(readyState.canUndo)

        vm.onStrokesFinished(pageId, listOf(extraStroke))
        advanceUntilIdle()
        val refreshedRevision = assertNotNull(h.repository.getPageRevision(boardId, pageId)).lastSeq
        assertTrue(refreshedRevision > expectedRevision)
        assertEquals(refreshedRevision, vm.uiState.value.pageRevision)
    }

    @Test
    fun `per-board last page restores from lastPageByBoard and falls back to page 0 when missing`() = runTest {
        val h = Harness(testScheduler)
        val (boardId, page1, page2) = h.seedBoardWithTwoPages()
        val deletedPageId = h.ids.nextPageId()

        h.settings.updateSettings {
            SessionSettings(
                lastBoardId = boardId,
                lastPageId = page1,
                lastPageByBoard = mapOf(boardId to page2),
            )
        }
        val vm = h.createViewModel()
        advanceUntilIdle()
        assertEquals(page2, vm.uiState.value.currentPage?.id)
        assertEquals(1, vm.uiState.value.currentPageIndex)

        // Switching back updates lastPageByBoard.
        vm.onPreviousPage()
        advanceUntilIdle()
        assertEquals(page1, h.settings.getSettings().lastPageFor(boardId))

        // Stale/missing page in lastPageByBoard falls back cleanly to page 0.
        h.settings.updateSettings {
            SessionSettings(
                lastBoardId = boardId,
                lastPageByBoard = mapOf(boardId to deletedPageId),
            )
        }
        val fallbackVm = h.createViewModel(SavedStateHandle())
        advanceUntilIdle()
        assertEquals(page1, fallbackVm.uiState.value.currentPage?.id)
        assertEquals(0, fallbackVm.uiState.value.currentPageIndex)
    }

    @Test
    fun `rename written elsewhere does not alter board undo or redo state`() = runTest {
        val h = Harness(testScheduler)
        val (boardId, pageId) = h.seedBoardWithOneStroke()
        h.settings.updateSettings { it.withLastLocation(boardId, pageId) }

        val vm = h.createViewModel()
        advanceUntilIdle()
        assertTrue(vm.uiState.value.canUndo)
        assertFalse(vm.uiState.value.canRedo)
        assertEquals(1, vm.uiState.value.currentStrokes.size)

        h.repository.append(
            CanvasOp.SetBoardTitle(
                opId = h.ids.nextOpId(),
                boardId = boardId,
                author = Author.Teacher(h.teacherIds.getOrCreateTeacherId()),
                title = "Physics Period 2",
                createdAt = h.clock.now(),
                schemaVersion = CanvasOp.SCHEMA_VERSION_1_2,
            ),
        )
        advanceUntilIdle()

        assertTrue(vm.uiState.value.canUndo)
        assertFalse(vm.uiState.value.canRedo)
        assertEquals(1, vm.uiState.value.currentStrokes.size)

        vm.onUndo()
        advanceUntilIdle()
        assertTrue(vm.uiState.value.currentStrokes.isEmpty())
        assertEquals("Physics Period 2", h.repository.getBoard(boardId)?.title)
    }

    private class Harness(scheduler: TestCoroutineScheduler, private val openGate: CompletableDeferred<Unit>? = null) {
        val clock = FakeClock()
        val ids = FakeIdGenerator(clock)
        val dispatchers = FakeDispatcherProvider(scheduler)
        val repository = FakeBoardRepository()
        val settings = FakeSessionSettingsRepository()
        val teacherIds = FakeTeacherIdProvider(idGenerator = ids)

        private val gatedBoardReader = object : BoardReader {
            override fun observeBoardIds(): Flow<List<BoardId>> = repository.observeBoardIds()

            override fun observeBoard(boardId: BoardId): Flow<Board?> = repository.observeBoard(boardId)

            override suspend fun getBoard(boardId: BoardId): Board? {
                openGate?.await()
                return repository.getBoard(boardId)
            }
        }

        private val openOrCreateBoard = OpenOrCreateBoardUseCase(gatedBoardReader, repository, ids, clock)
        private val addStroke = AddStrokeUseCase(repository, teacherIds, ids, clock)
        private val eraseStrokes = EraseStrokesUseCase(repository, teacherIds, ids, clock)
        private val addPage = AddPageUseCase(repository, repository, teacherIds, ids, clock)
        private val deletePage = DeletePageUseCase(repository, repository, teacherIds, ids, clock)
        private val undo = UndoUseCase(repository, repository, ids, dispatchers, clock)
        private val redo = RedoUseCase(repository, repository, ids, dispatchers, clock)
        private val observeBoardHistory = ObserveBoardHistoryUseCase(repository, dispatchers)

        suspend fun seedBoardWithOneStroke(): Pair<BoardId, PageId> {
            val boardId = ids.nextBoardId()
            val pageId = ids.nextPageId()
            repository.appendAll(
                listOf(
                    CanvasOp.CreatePage(
                        opId = ids.nextOpId(),
                        boardId = boardId,
                        pageId = pageId,
                        author = Author.System(SystemReason.TEMPLATE),
                        page = PageSpec(0, PageBackground.PLAIN),
                        createdAt = clock.now(),
                    ),
                    CanvasOp.AddElement(
                        opId = ids.nextOpId(),
                        boardId = boardId,
                        pageId = pageId,
                        author = Author.Teacher(teacherIds.getOrCreateTeacherId()),
                        element = stroke(),
                        createdAt = clock.now(),
                    ),
                ),
            )
            return boardId to pageId
        }

        suspend fun seedBoardWithTwoPages(): Triple<BoardId, PageId, PageId> {
            val (boardId, page1) = seedBoardWithOneStroke()
            val page2 = addPage(boardId, afterPageId = page1).pageId
            return Triple(boardId, page1, page2)
        }

        fun createViewModel(savedStateHandle: SavedStateHandle = SavedStateHandle()): BoardViewModel = BoardViewModel(
            savedStateHandle = savedStateHandle,
            openOrCreateBoard = openOrCreateBoard,
            addStroke = addStroke,
            eraseStrokes = eraseStrokes,
            addPage = addPage,
            deletePage = deletePage,
            undo = undo,
            redo = redo,
            observeBoardHistory = observeBoardHistory,
            sessionSettingsRepository = settings,
            dispatchers = dispatchers,
            pageRevisionReader = repository,
        )

        fun stroke(id: ElementId = ids.nextElementId()): Element.Stroke = Element.Stroke(
            id = id,
            brush = Brush(BrushFamily.PEN, size = 4.0, color = ColorToken(ChalkmateStrokeTokens.INK_DEFAULT)),
            points = listOf(StrokePoint(0.0, 0.0, 0.5, 0L), StrokePoint(10.0, 10.0, 0.5, 16L)),
            bounds = Bounds(0.0, 0.0, 10.0, 10.0),
        )
    }
}
