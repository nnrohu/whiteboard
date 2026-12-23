package com.chalkmate.feature.share.api

import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.viewModelScope
import com.chalkmate.core.domain.api.BoardReader
import com.chalkmate.core.domain.api.BoardSummary
import com.chalkmate.core.domain.api.BoardSummaryReader
import com.chalkmate.core.domain.api.CorruptOpLogException
import com.chalkmate.core.domain.api.ExportBoardPdfUseCase
import com.chalkmate.core.model.BoardId
import com.chalkmate.core.testing.api.BoardFixtureLogs
import com.chalkmate.core.testing.api.FakeBoardPdfExporter
import com.chalkmate.core.testing.api.FakeBoardRepository
import com.chalkmate.core.testing.api.FakeBoardTitleFormatter
import com.chalkmate.core.testing.api.FakeDispatcherProvider
import com.chalkmate.core.testing.api.PageBackgroundFixtures
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.cancel
import kotlinx.coroutines.test.TestCoroutineScheduler
import kotlinx.coroutines.test.advanceTimeBy
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import org.junit.jupiter.api.Test
import java.io.IOException
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue
import kotlin.time.Instant

@OptIn(ExperimentalCoroutinesApi::class)
class ShareViewModelTest {
    @Test
    fun `ready to exporting to share event emitted and cleared`() = runTest {
        val ops = PageBackgroundFixtures.multiBackgroundBoardOps()
        val boardId = ops.first().boardId
        val h = Harness(testScheduler, initialOps = ops)
        h.pdfExporter.delayMs = 500L

        val vm = h.createViewModel(boardId.value)
        advanceUntilIdle()

        val ready = vm.uiState.value
        assertFalse(ready.isLoading)
        assertEquals(boardId, ready.boardId)
        assertEquals("Paper Backgrounds", ready.boardTitle)
        assertEquals(4, ready.pageCount)
        assertNull(ready.errorKind)
        assertNull(ready.pendingShare)
        assertTrue(ready.canExport)

        vm.onExportClicked()
        runCurrent()
        assertTrue(vm.uiState.value.isExporting)
        assertFalse(vm.uiState.value.canExport)

        // Second tap while exporting is ignored.
        vm.onExportClicked()
        advanceTimeBy(500L)
        advanceUntilIdle()

        val emitted = assertNotNull(vm.uiState.value.pendingShare)
        assertFalse(vm.uiState.value.isExporting)
        assertEquals(4, emitted.pageCount)
        assertEquals("${boardId.value}.pdf", emitted.fileName)
        assertEquals(listOf(boardId), h.pdfExporter.exportedBoardIds)

        vm.onShareHandled()
        assertNull(vm.uiState.value.pendingShare)
        assertNull(vm.uiState.value.errorKind)
    }

    @Test
    fun `untitled board uses BoardTitleFormatter fallback without decoding full log`() = runTest {
        val ops = BoardFixtureLogs.untitledSprint2Board()
        val boardId = ops.first().boardId
        val h = Harness(testScheduler, initialOps = ops)

        val vm = h.createViewModel(boardId.value)
        advanceUntilIdle()

        assertEquals(
            h.titleFormatter.formatDefaultTitle(ops.first().createdAt),
            vm.uiState.value.boardTitle,
        )
        assertEquals(1, vm.uiState.value.pageCount)
        assertEquals(0, h.repository.fullReadCount)
    }

    @Test
    fun `retry after IOException during export clears error and emits PDF`() = runTest {
        val ops = BoardFixtureLogs.renamedBoard()
        val boardId = ops.first().boardId
        val h = Harness(testScheduler, initialOps = ops)
        h.pdfExporter.failNextWith(IOException("No space left on device"))

        val vm = h.createViewModel(boardId.value)
        advanceUntilIdle()

        vm.onExportClicked()
        advanceUntilIdle()

        val failed = vm.uiState.value
        assertFalse(failed.isExporting)
        assertEquals(ShareErrorKind.EXPORT_FAILED, failed.errorKind)
        assertNull(failed.pendingShare)
        assertTrue(failed.canExport)

        vm.onRetryClicked()
        advanceUntilIdle()

        val retried = vm.uiState.value
        assertNull(retried.errorKind)
        assertNotNull(retried.pendingShare)
        assertEquals(listOf(boardId), h.pdfExporter.exportedBoardIds)
    }

    @Test
    fun `retry after summary load IOException reloads board metadata`() = runTest {
        val ops = BoardFixtureLogs.renamedBoard()
        val boardId = ops.first().boardId
        val h = Harness(testScheduler, initialOps = ops)
        h.nextSummaryFailure = IOException("Transient read error")

        val vm = h.createViewModel(boardId.value)
        advanceUntilIdle()

        assertFalse(vm.uiState.value.isLoading)
        assertEquals(ShareErrorKind.EXPORT_FAILED, vm.uiState.value.errorKind)
        assertNull(vm.uiState.value.boardTitle)

        vm.onRetryClicked()
        advanceUntilIdle()

        assertNull(vm.uiState.value.errorKind)
        assertEquals(BoardFixtureLogs.RENAMED_BOARD_TITLE, vm.uiState.value.boardTitle)
        assertTrue(vm.uiState.value.canExport)
    }

    @Test
    fun `corrupt op log during summary load sets CORRUPT_BOARD and blocks retry`() = runTest {
        val ops = BoardFixtureLogs.titledBoard()
        val boardId = ops.first().boardId
        val h = Harness(testScheduler, initialOps = ops)
        h.nextSummaryFailure = CorruptOpLogException(boardId, "Invalid JSON payload")

        val vm = h.createViewModel(boardId.value)
        advanceUntilIdle()

        val state = vm.uiState.value
        assertFalse(state.isLoading)
        assertEquals(ShareErrorKind.CORRUPT_BOARD, state.errorKind)
        assertFalse(state.canExport)

        vm.onExportClicked()
        vm.onRetryClicked()
        advanceUntilIdle()
        assertEquals(ShareErrorKind.CORRUPT_BOARD, vm.uiState.value.errorKind)
        assertTrue(h.pdfExporter.exportedBoardIds.isEmpty())
    }

    @Test
    fun `corrupt op log during export sets CORRUPT_BOARD and blocks retry`() = runTest {
        val ops = BoardFixtureLogs.titledBoard()
        val boardId = ops.first().boardId
        val h = Harness(testScheduler, initialOps = ops)
        h.nextBoardReadFailure = CorruptOpLogException(boardId, "Corrupt op row")

        val vm = h.createViewModel(boardId.value)
        advanceUntilIdle()
        assertTrue(vm.uiState.value.canExport)

        vm.onExportClicked()
        advanceUntilIdle()

        val state = vm.uiState.value
        assertFalse(state.isExporting)
        assertEquals(ShareErrorKind.CORRUPT_BOARD, state.errorKind)
        assertNull(state.pendingShare)
        assertFalse(state.canExport)

        vm.onRetryClicked()
        advanceUntilIdle()
        assertEquals(ShareErrorKind.CORRUPT_BOARD, vm.uiState.value.errorKind)
    }

    @Test
    fun `missing, invalid, nonexistent, and empty-page boards produce MISSING_BOARD`() = runTest {
        val h = Harness(testScheduler)

        val missingArgVm = h.createViewModel(boardIdArg = null)
        advanceUntilIdle()
        assertEquals(ShareErrorKind.MISSING_BOARD, missingArgVm.uiState.value.errorKind)
        assertFalse(missingArgVm.uiState.value.canExport)

        val invalidArgVm = h.createViewModel(boardIdArg = "not-a-board-id")
        advanceUntilIdle()
        assertEquals(ShareErrorKind.MISSING_BOARD, invalidArgVm.uiState.value.errorKind)
        assertFalse(invalidArgVm.uiState.value.canExport)

        val nonexistentVm = h.createViewModel(boardIdArg = "b_missing01")
        advanceUntilIdle()
        assertEquals(ShareErrorKind.MISSING_BOARD, nonexistentVm.uiState.value.errorKind)
        assertFalse(nonexistentVm.uiState.value.canExport)

        val emptyBoardId = BoardId("b_empty01")
        h.overrideSummary = BoardSummary(
            id = emptyBoardId,
            title = "Empty",
            pageCount = 0,
            lastChangedAt = Instant.parse("2026-12-22T12:00:00Z"),
            lastSeq = 0L,
        )
        val zeroPageVm = h.createViewModel(boardIdArg = emptyBoardId.value)
        advanceUntilIdle()
        assertEquals(ShareErrorKind.MISSING_BOARD, zeroPageVm.uiState.value.errorKind)
        assertFalse(zeroPageVm.uiState.value.canExport)
    }

    @Test
    fun `cancellation during export resets exporting state without setting error`() = runTest {
        val ops = BoardFixtureLogs.renamedBoard()
        val boardId = ops.first().boardId
        val h = Harness(testScheduler, initialOps = ops)
        h.pdfExporter.failNextWith(CancellationException("export cancelled"))

        val vm = h.createViewModel(boardId.value)
        advanceUntilIdle()

        vm.onExportClicked()
        advanceUntilIdle()
        assertFalse(vm.uiState.value.isExporting)
        assertNull(vm.uiState.value.errorKind)
        assertNull(vm.uiState.value.pendingShare)
        assertTrue(vm.uiState.value.canExport)

        // Cancelling the ViewModel scope mid-delay also exits exporting cleanly without error.
        h.pdfExporter.delayMs = 5_000L
        vm.onExportClicked()
        runCurrent()
        assertTrue(vm.uiState.value.isExporting)

        vm.viewModelScope.cancel()
        advanceUntilIdle()
        assertFalse(vm.uiState.value.isExporting)
        assertNull(vm.uiState.value.errorKind)
        assertNull(vm.uiState.value.pendingShare)
    }

    private class Harness(
        scheduler: TestCoroutineScheduler,
        initialOps: List<com.chalkmate.core.model.CanvasOp> = emptyList(),
    ) {
        val repository = FakeBoardRepository(initialOps)
        val pdfExporter = FakeBoardPdfExporter()
        val titleFormatter = FakeBoardTitleFormatter()
        val dispatchers = FakeDispatcherProvider(scheduler)

        var nextSummaryFailure: Throwable? = null
        var nextBoardReadFailure: Throwable? = null
        var overrideSummary: BoardSummary? = null

        private val summaryReader: BoardSummaryReader = object : BoardSummaryReader by repository {
            override suspend fun getSummary(boardId: BoardId): BoardSummary? {
                nextSummaryFailure?.let { failure ->
                    nextSummaryFailure = null
                    throw failure
                }
                overrideSummary?.let { return it }
                return repository.getSummary(boardId)
            }
        }

        private val boardReader: BoardReader = object : BoardReader by repository {
            override suspend fun getBoard(boardId: BoardId): com.chalkmate.core.model.Board? {
                nextBoardReadFailure?.let { failure ->
                    nextBoardReadFailure = null
                    throw failure
                }
                return repository.getBoard(boardId)
            }
        }

        fun createViewModel(boardIdArg: String?): ShareViewModel {
            val handle = if (boardIdArg == null) {
                SavedStateHandle()
            } else {
                SavedStateHandle(mapOf(SHARE_BOARD_ID_ARG to boardIdArg))
            }
            return ShareViewModel(
                savedStateHandle = handle,
                boardSummaryReader = summaryReader,
                exportBoardPdf = ExportBoardPdfUseCase(boardReader, pdfExporter),
                boardTitleFormatter = titleFormatter,
                dispatchers = dispatchers,
            )
        }
    }
}
