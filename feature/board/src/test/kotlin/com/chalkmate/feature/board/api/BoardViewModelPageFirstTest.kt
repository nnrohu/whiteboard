package com.chalkmate.feature.board.api

import androidx.lifecycle.SavedStateHandle
import com.chalkmate.core.domain.api.AddPageUseCase
import com.chalkmate.core.domain.api.AddStrokeUseCase
import com.chalkmate.core.domain.api.BoardReader
import com.chalkmate.core.domain.api.CorruptOpLogException
import com.chalkmate.core.domain.api.DeletePageUseCase
import com.chalkmate.core.domain.api.EraseStrokesUseCase
import com.chalkmate.core.domain.api.ObserveBoardHistoryUseCase
import com.chalkmate.core.domain.api.OpenOrCreateBoardUseCase
import com.chalkmate.core.domain.api.PageOpReader
import com.chalkmate.core.domain.api.RedoUseCase
import com.chalkmate.core.domain.api.UndoUseCase
import com.chalkmate.core.model.Board
import com.chalkmate.core.model.BoardId
import com.chalkmate.core.model.BoardReducer
import com.chalkmate.core.model.CanvasOp
import com.chalkmate.core.model.PageId
import com.chalkmate.core.testing.api.FakeBoardRepository
import com.chalkmate.core.testing.api.FakeClock
import com.chalkmate.core.testing.api.FakeDispatcherProvider
import com.chalkmate.core.testing.api.FakeIdGenerator
import com.chalkmate.core.testing.api.FakeSessionSettingsRepository
import com.chalkmate.core.testing.api.FakeTeacherIdProvider
import com.chalkmate.core.testing.api.PageFirstFixtureLogs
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
class BoardViewModelPageFirstTest {
    @Test
    fun `page first preview shows before full log disables input and matches final page`() = runTest {
        val gate = CompletableDeferred<Unit>()
        val ops = PageFirstFixtureLogs.crossPageUndoRedoBoard()
        val boardId = ops.first().boardId
        val targetPageId = ops.filterIsInstance<CanvasOp.CreatePage>()[1].pageId
        val h = Harness(testScheduler, openGate = gate)
        h.repository.appendAll(ops)
        val expectedRevision = assertNotNull(h.repository.getPageRevision(boardId, targetPageId)).lastSeq
        h.settings.updateSettings { it.withLastLocation(boardId, targetPageId) }

        val vm = h.createViewModel()
        runCurrent()

        val preview = vm.uiState.value
        assertFalse(preview.isReady)
        assertTrue(preview.strokesLoaded)
        assertEquals(targetPageId, preview.currentPage?.id)
        assertEquals(targetPageId, preview.activePageId)
        assertEquals(expectedRevision, preview.pageRevision)
        assertEquals(1, h.repository.pageReadCount)
        assertEquals(0, h.repository.fullReadCount)
        assertFalse(preview.canUndo)
        assertFalse(preview.canRedo)
        assertFalse(preview.canDeletePage)
        assertFalse(preview.canGoPrevious)
        assertFalse(preview.canGoNext)

        val writesBefore = h.repository.writeCount
        vm.onAddPage()
        vm.onUndo()
        vm.onRedo()
        vm.onPreviousPage()
        vm.onNextPage()
        runCurrent()
        assertEquals(writesBefore, h.repository.writeCount)

        gate.complete(Unit)
        advanceUntilIdle()

        val ready = vm.uiState.value
        assertTrue(ready.isReady)
        assertTrue(ready.strokesLoaded)
        assertEquals(BoardReducer.reduce(boardId, ops).pages.first { it.id == targetPageId }, ready.currentPage)
        assertEquals(preview.currentPage?.elements, ready.currentPage?.elements)
        assertEquals(preview.currentPage?.id, ready.currentPage?.id)
    }

    @Test
    fun `grouped page ops preview matches full replay`() = runTest {
        val gate = CompletableDeferred<Unit>()
        val ops = PageFirstFixtureLogs.groupedPageOpsBoard()
        val boardId = ops.first().boardId
        val targetPageId = ops.filterIsInstance<CanvasOp.CreatePage>()[1].pageId
        val h = Harness(testScheduler, openGate = gate)
        h.repository.appendAll(ops)
        h.settings.updateSettings { it.withLastLocation(boardId, targetPageId) }

        val vm = h.createViewModel()
        runCurrent()
        val preview = vm.uiState.value
        assertTrue(preview.strokesLoaded)
        assertFalse(preview.isReady)

        gate.complete(Unit)
        advanceUntilIdle()
        assertEquals(preview.currentPage?.elements, vm.uiState.value.currentPage?.elements)
    }

    @Test
    fun `deleted page missing ops or corrupt page first result fall back to full load`() = runTest {
        val deletedOps = PageFirstFixtureLogs.deletedPageBoard()
        val deletedBoardId = deletedOps.first().boardId
        val deletedPageId = deletedOps.filterIsInstance<CanvasOp.CreatePage>()[1].pageId
        val gate = CompletableDeferred<Unit>()
        val deletedHarness = Harness(testScheduler, openGate = gate)
        deletedHarness.repository.appendAll(deletedOps)
        deletedHarness.settings.updateSettings { it.withLastLocation(deletedBoardId, deletedPageId) }

        val deletedVm = deletedHarness.createViewModel()
        runCurrent()
        assertFalse(deletedVm.uiState.value.isReady)
        assertFalse(deletedVm.uiState.value.strokesLoaded)
        assertNull(deletedVm.uiState.value.currentPage)
        gate.complete(Unit)
        advanceUntilIdle()
        assertTrue(deletedVm.uiState.value.isReady)

        val corruptGate = CompletableDeferred<Unit>()
        val corruptOps = PageFirstFixtureLogs.groupedPageOpsBoard()
        val corruptBoardId = corruptOps.first().boardId
        val corruptPageId = corruptOps.filterIsInstance<CanvasOp.CreatePage>()[1].pageId
        val corruptReader = object : PageOpReader {
            override suspend fun getPageOps(boardId: BoardId, pageId: PageId): List<CanvasOp> =
                throw CorruptOpLogException(boardId, "Corrupt preview row")
        }
        val corruptHarness = Harness(testScheduler, openGate = corruptGate, pageOpReaderOverride = corruptReader)
        corruptHarness.repository.appendAll(corruptOps)
        corruptHarness.settings.updateSettings { it.withLastLocation(corruptBoardId, corruptPageId) }

        val corruptVm = corruptHarness.createViewModel()
        runCurrent()
        assertFalse(corruptVm.uiState.value.isReady)
        assertFalse(corruptVm.uiState.value.strokesLoaded)
        assertFalse(corruptVm.uiState.value.isCorrupt)
        corruptGate.complete(Unit)
        advanceUntilIdle()
        assertTrue(corruptVm.uiState.value.isReady)
        assertEquals(corruptPageId, corruptVm.uiState.value.currentPage?.id)
    }

    private class Harness(
        scheduler: TestCoroutineScheduler,
        private val openGate: CompletableDeferred<Unit>,
        private val pageOpReaderOverride: PageOpReader? = null,
    ) {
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
                openGate.await()
                return repository.getBoard(boardId)
            }
        }

        fun createViewModel(): BoardViewModel = BoardViewModel(
            savedStateHandle = SavedStateHandle(),
            openOrCreateBoard = OpenOrCreateBoardUseCase(gatedBoardReader, repository, ids, clock),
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
            pageOpReader = pageOpReaderOverride ?: repository,
        )
    }
}
