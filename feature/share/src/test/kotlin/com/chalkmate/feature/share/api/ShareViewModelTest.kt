package com.chalkmate.feature.share.api

import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.viewModelScope
import com.chalkmate.core.domain.api.BoardReader
import com.chalkmate.core.domain.api.BoardSummary
import com.chalkmate.core.domain.api.BoardSummaryReader
import com.chalkmate.core.domain.api.CorruptOpLogException
import com.chalkmate.core.domain.api.ExportBoardPdfUseCase
import com.chalkmate.core.domain.api.ExportPageImageUseCase
import com.chalkmate.core.model.BoardId
import com.chalkmate.core.model.PageId
import com.chalkmate.core.testing.api.BoardFixtureLogs
import com.chalkmate.core.testing.api.FakeBoardImageExporter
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

    @Test
    fun `PNG mode loads lazily, preselects initialPageId, steps pages, exports once and clears`() = runTest {
        val ops = PageBackgroundFixtures.multiBackgroundBoardOps()
        val boardId = ops.first().boardId
        val pageIds = ops.filterIsInstance<com.chalkmate.core.model.CanvasOp.CreatePage>().map { it.pageId }
        val h = Harness(testScheduler, initialOps = ops)
        h.imageExporter.delayMs = 500L

        val vm = h.createViewModel(boardId.value, pageIdArg = pageIds[2].value)
        advanceUntilIdle()
        assertEquals(ShareFormat.PDF, vm.uiState.value.format)
        assertEquals(0, h.repository.fullReadCount)

        vm.onFormatSelected(ShareFormat.PNG)
        advanceUntilIdle()

        val pngReady = vm.uiState.value
        assertEquals(ShareFormat.PNG, pngReady.format)
        assertEquals(1, h.repository.fullReadCount)
        assertEquals(pageIds[2], pngReady.selectedPageId)
        assertEquals(3, pngReady.selectedPageNumber)
        assertTrue(pngReady.canSelectPreviousPage)
        assertTrue(pngReady.canSelectNextPage)
        assertTrue(pngReady.canExport)

        vm.onPreviousPage()
        assertEquals(pageIds[1], vm.uiState.value.selectedPageId)
        assertEquals(2, vm.uiState.value.selectedPageNumber)

        vm.onNextPage()
        vm.onNextPage()
        assertEquals(pageIds[3], vm.uiState.value.selectedPageId)
        assertFalse(vm.uiState.value.canSelectNextPage)
        vm.onNextPage()
        assertEquals(pageIds[3], vm.uiState.value.selectedPageId)

        vm.onSelectPage(pageIds[0])
        assertEquals(pageIds[0], vm.uiState.value.selectedPageId)
        assertFalse(vm.uiState.value.canSelectPreviousPage)
        vm.onSelectPage(PageId("p_unknown01"))
        assertEquals(pageIds[0], vm.uiState.value.selectedPageId)

        vm.onExportClicked()
        runCurrent()
        assertTrue(vm.uiState.value.isExporting)
        assertFalse(vm.uiState.value.canExport)
        assertFalse(vm.uiState.value.canSelectNextPage)

        // Second tap while exporting is ignored.
        vm.onExportClicked()
        advanceTimeBy(500L)
        advanceUntilIdle()

        val emitted = assertNotNull(vm.uiState.value.pendingShareImage)
        assertNull(vm.uiState.value.pendingShare)
        assertFalse(vm.uiState.value.isExporting)
        assertEquals("${pageIds[0].value}.png", emitted.displayName)
        assertEquals(listOf(boardId to pageIds[0]), h.imageExporter.calls)

        vm.onShareImageHandled()
        assertNull(vm.uiState.value.pendingShareImage)

        // Switching PDF -> PNG preserves selection without reloading the full op log
        // (1 read for loadPages + 1 validation read inside ExportPageImageUseCase).
        vm.onFormatSelected(ShareFormat.PDF)
        vm.onFormatSelected(ShareFormat.PNG)
        advanceUntilIdle()
        assertEquals(2, h.repository.fullReadCount)
        assertEquals(pageIds[0], vm.uiState.value.selectedPageId)
    }

    @Test
    fun `PNG mode falls back to page 1 when initialPageId is missing invalid or absent`() = runTest {
        val ops = PageBackgroundFixtures.multiBackgroundBoardOps()
        val boardId = ops.first().boardId
        val firstPageId = ops.filterIsInstance<com.chalkmate.core.model.CanvasOp.CreatePage>().first().pageId
        val h = Harness(testScheduler, initialOps = ops)

        listOf(null, "not-a-page-id", "p_absent01").forEach { initialArg ->
            val vm = h.createViewModel(boardId.value, pageIdArg = initialArg)
            advanceUntilIdle()
            vm.onFormatSelected(ShareFormat.PNG)
            advanceUntilIdle()
            assertEquals(firstPageId, vm.uiState.value.selectedPageId)
            assertEquals(1, vm.uiState.value.selectedPageNumber)
        }
    }

    @Test
    fun `PNG export failure retries, corrupt log blocks retry, and cancellation resets`() = runTest {
        val ops = PageBackgroundFixtures.multiBackgroundBoardOps()
        val boardId = ops.first().boardId
        val h = Harness(testScheduler, initialOps = ops)

        val vm = h.createViewModel(boardId.value)
        advanceUntilIdle()
        vm.onFormatSelected(ShareFormat.PNG)
        advanceUntilIdle()

        h.imageExporter.failNextWith(IOException("Disk full"))
        vm.onExportClicked()
        advanceUntilIdle()
        assertEquals(ShareErrorKind.EXPORT_FAILED, vm.uiState.value.errorKind)
        assertNull(vm.uiState.value.pendingShareImage)
        assertTrue(vm.uiState.value.canExport)

        vm.onRetryClicked()
        advanceUntilIdle()
        assertNull(vm.uiState.value.errorKind)
        assertNotNull(vm.uiState.value.pendingShareImage)

        h.imageExporter.failNextWith(CancellationException("cancelled"))
        vm.onExportClicked()
        advanceUntilIdle()
        assertFalse(vm.uiState.value.isExporting)
        assertNull(vm.uiState.value.errorKind)

        h.nextBoardReadFailure = CorruptOpLogException(boardId, "Corrupt op")
        vm.onExportClicked()
        advanceUntilIdle()
        assertEquals(ShareErrorKind.CORRUPT_BOARD, vm.uiState.value.errorKind)
        assertFalse(vm.uiState.value.canExport)

        vm.onRetryClicked()
        advanceUntilIdle()
        assertEquals(ShareErrorKind.CORRUPT_BOARD, vm.uiState.value.errorKind)
    }

    @Test
    fun `PNG page load failure supports retry and corrupt log blocks retry`() = runTest {
        val ops = PageBackgroundFixtures.multiBackgroundBoardOps()
        val boardId = ops.first().boardId
        val h = Harness(testScheduler, initialOps = ops)

        val vm = h.createViewModel(boardId.value)
        advanceUntilIdle()

        h.nextBoardReadFailure = IOException("Read interrupted")
        vm.onFormatSelected(ShareFormat.PNG)
        advanceUntilIdle()
        assertEquals(ShareErrorKind.EXPORT_FAILED, vm.uiState.value.errorKind)
        assertTrue(vm.uiState.value.pages.isEmpty())
        assertFalse(vm.uiState.value.canExport)

        vm.onRetryClicked()
        advanceUntilIdle()
        assertNull(vm.uiState.value.errorKind)
        assertEquals(4, vm.uiState.value.pages.size)
        assertTrue(vm.uiState.value.canExport)

        val corruptVm = h.createViewModel(boardId.value)
        advanceUntilIdle()
        h.nextBoardReadFailure = CorruptOpLogException(boardId, "Bad row")
        corruptVm.onFormatSelected(ShareFormat.PNG)
        advanceUntilIdle()
        assertEquals(ShareErrorKind.CORRUPT_BOARD, corruptVm.uiState.value.errorKind)
        assertFalse(corruptVm.uiState.value.canExport)
    }

    private class Harness(
        scheduler: TestCoroutineScheduler,
        initialOps: List<com.chalkmate.core.model.CanvasOp> = emptyList(),
    ) {
        val repository = FakeBoardRepository(initialOps)
        val pdfExporter = FakeBoardPdfExporter()
        val imageExporter = FakeBoardImageExporter()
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

        fun createViewModel(boardIdArg: String?, pageIdArg: String? = null): ShareViewModel {
            val args = buildMap<String, Any> {
                if (boardIdArg != null) put(SHARE_BOARD_ID_ARG, boardIdArg)
                if (pageIdArg != null) put(SHARE_PAGE_ID_ARG, pageIdArg)
            }
            return ShareViewModel(
                savedStateHandle = SavedStateHandle(args),
                boardSummaryReader = summaryReader,
                boardReader = boardReader,
                exportBoardPdf = ExportBoardPdfUseCase(boardReader, pdfExporter),
                exportPageImage = ExportPageImageUseCase(boardReader, imageExporter),
                boardTitleFormatter = titleFormatter,
                dispatchers = dispatchers,
            )
        }
    }
}
