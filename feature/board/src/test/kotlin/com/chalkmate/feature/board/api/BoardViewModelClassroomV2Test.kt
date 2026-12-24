package com.chalkmate.feature.board.api

import androidx.lifecycle.SavedStateHandle
import com.chalkmate.core.domain.api.AddPageUseCase
import com.chalkmate.core.domain.api.AddShapeUseCase
import com.chalkmate.core.domain.api.AddStrokeUseCase
import com.chalkmate.core.domain.api.CorruptOpLogException
import com.chalkmate.core.domain.api.DEFAULT_PASTE_OFFSET
import com.chalkmate.core.domain.api.DeletePageUseCase
import com.chalkmate.core.domain.api.EraseStrokesUseCase
import com.chalkmate.core.domain.api.ImportPdfPagesUseCase
import com.chalkmate.core.domain.api.ImportedPdfResult
import com.chalkmate.core.domain.api.MAX_IMPORT_PDF_PAGES
import com.chalkmate.core.domain.api.ObserveBoardHistoryUseCase
import com.chalkmate.core.domain.api.OpenOrCreateBoardUseCase
import com.chalkmate.core.domain.api.PasteElementsUseCase
import com.chalkmate.core.domain.api.RedoUseCase
import com.chalkmate.core.domain.api.UndoUseCase
import com.chalkmate.core.model.Bounds
import com.chalkmate.core.model.Element
import com.chalkmate.core.model.ShapeKind
import com.chalkmate.core.testing.api.BetaPolishFixtures
import com.chalkmate.core.testing.api.FakeBoardRepository
import com.chalkmate.core.testing.api.FakeClock
import com.chalkmate.core.testing.api.FakeDispatcherProvider
import com.chalkmate.core.testing.api.FakeElementClipboard
import com.chalkmate.core.testing.api.FakeIdGenerator
import com.chalkmate.core.testing.api.FakeLocalImageAssetStore
import com.chalkmate.core.testing.api.FakePdfPageImporter
import com.chalkmate.core.testing.api.FakeSessionSettingsRepository
import com.chalkmate.core.testing.api.FakeTeacherIdProvider
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.TestCoroutineScheduler
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.runTest
import org.junit.jupiter.api.Test
import java.io.IOException
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertIs
import kotlin.test.assertNotEquals
import kotlin.test.assertNull
import kotlin.test.assertTrue
import kotlin.time.Instant

@OptIn(ExperimentalCoroutinesApi::class)
class BoardViewModelClassroomV2Test {
    private val t0 = Instant.parse("2026-12-24T10:00:00Z")

    @Test
    fun `copy and paste across pages clones elements, offsets same page, and undoes atomically`() = runTest {
        val h = newHarness(testScheduler)
        val vm = h.viewModel
        advanceUntilIdle()
        assertFalse(vm.uiState.value.hasClipboardItems)

        vm.onShapeCreated(ShapeKind.RECTANGLE, Bounds(20.0, 20.0, 120.0, 80.0))
        advanceUntilIdle()
        val original = assertIs<Element.Shape>(vm.uiState.value.currentElements.single())
        val sourcePageId = vm.uiState.value.activePageId

        vm.onSelectLasso()
        vm.onSelectionChanged(listOf(original.id))
        vm.onCopySelection()
        advanceUntilIdle()

        assertTrue(vm.uiState.value.hasClipboardItems)
        assertTrue(vm.uiState.value.canPaste)
        assertEquals(ClipboardFeedback.Copied(1), vm.uiState.value.clipboardFeedback)
        assertEquals(1, h.clipboard.copyCalls.size)
        vm.onClipboardFeedbackShown()
        assertNull(vm.uiState.value.clipboardFeedback)

        // Same-page paste offsets by (+24, +24) and selects the clone.
        vm.onPasteClipboard()
        advanceUntilIdle()
        assertEquals(2, vm.uiState.value.itemCount)
        val samePageCopy = assertIs<Element.Shape>(vm.uiState.value.currentElements.last())
        assertNotEquals(original.id, samePageCopy.id)
        assertEquals(original.bounds.x + DEFAULT_PASTE_OFFSET, samePageCopy.bounds.x)
        assertEquals(original.bounds.y + DEFAULT_PASTE_OFFSET, samePageCopy.bounds.y)
        assertEquals(listOf(samePageCopy.id), vm.uiState.value.selectedElementIds)
        assertEquals(ClipboardFeedback.Pasted(1), vm.uiState.value.clipboardFeedback)

        // Cross-page paste lands at exact original coordinates (0, 0) offset.
        vm.onAddPage()
        advanceUntilIdle()
        val secondPageId = vm.uiState.value.activePageId
        assertNotEquals(sourcePageId, secondPageId)
        vm.onPasteClipboard()
        advanceUntilIdle()
        assertEquals(1, vm.uiState.value.itemCount)
        val crossPageCopy = assertIs<Element.Shape>(vm.uiState.value.currentElements.single())
        assertEquals(original.bounds, crossPageCopy.bounds)

        // Single undo removes only the pasted element on page 2.
        vm.onUndo()
        advanceUntilIdle()
        assertEquals(0, vm.uiState.value.itemCount)
    }

    @Test
    fun `clipboard observation updates hasClipboardItems when clipboard changes externally`() = runTest {
        val h = newHarness(testScheduler)
        val vm = h.viewModel
        advanceUntilIdle()
        vm.onShapeCreated(ShapeKind.ELLIPSE, Bounds(10.0, 10.0, 60.0, 40.0))
        advanceUntilIdle()
        val boardId = requireNotNull(vm.uiState.value.boardId)
        val pageId = requireNotNull(vm.uiState.value.activePageId)

        h.clipboard.copy(boardId, pageId, vm.uiState.value.currentElements)
        advanceUntilIdle()
        assertTrue(vm.uiState.value.hasClipboardItems)

        h.clipboard.clear()
        advanceUntilIdle()
        assertFalse(vm.uiState.value.hasClipboardItems)
    }

    @Test
    fun `import PDF appends pages, navigates to first imported page, and reports truncation`() = runTest {
        val h = newHarness(testScheduler)
        val vm = h.viewModel
        advanceUntilIdle()
        val png = BetaPolishFixtures.sampleThumbnailPngBytes()
        h.pdfImporter.succeedNextWith(
            ImportedPdfResult(
                pagePngs = List(MAX_IMPORT_PDF_PAGES) { png },
                totalSourcePages = 25,
                truncated = true,
            ),
        )

        vm.onPdfPicked("content://docs/deck.pdf")
        advanceUntilIdle()

        assertFalse(vm.uiState.value.isImportingPdf)
        assertEquals(1 + MAX_IMPORT_PDF_PAGES, vm.uiState.value.pageCount)
        assertEquals(2, vm.uiState.value.pageNumber)
        assertEquals(
            PdfImportFeedback.Imported(
                importedCount = MAX_IMPORT_PDF_PAGES,
                totalSourcePages = 25,
                truncated = true,
            ),
            vm.uiState.value.pdfImportFeedback,
        )
        assertEquals(MAX_IMPORT_PDF_PAGES, h.assetStore.listAssetIds().size)
        vm.onPdfImportFeedbackShown()
        assertNull(vm.uiState.value.pdfImportFeedback)
    }

    @Test
    fun `import PDF surfaces failure cleanly and marks board corrupt on CorruptOpLogException`() = runTest {
        val h = newHarness(testScheduler)
        val vm = h.viewModel
        advanceUntilIdle()
        h.pdfImporter.failNextWith(IOException("Password protected PDF"))

        vm.onPdfPicked("content://docs/locked.pdf")
        advanceUntilIdle()
        assertFalse(vm.uiState.value.isImportingPdf)
        assertEquals(PdfImportFeedback.Failed, vm.uiState.value.pdfImportFeedback)
        assertEquals(1, vm.uiState.value.pageCount)

        val boardId = requireNotNull(vm.uiState.value.boardId)
        h.pdfImporter.failNextWith(CorruptOpLogException(boardId, "Corrupt"))
        vm.onPdfPicked("content://docs/corrupt.pdf")
        advanceUntilIdle()
        assertTrue(vm.uiState.value.isCorrupt)
    }

    private fun newHarness(scheduler: TestCoroutineScheduler): Harness {
        val ids = FakeIdGenerator()
        val clock = FakeClock(t0)
        val dispatchers = FakeDispatcherProvider(scheduler)
        val repo = FakeBoardRepository()
        val settings = FakeSessionSettingsRepository()
        val teacherIds = FakeTeacherIdProvider()
        val assetStore = FakeLocalImageAssetStore()
        val pdfImporter = FakePdfPageImporter()
        val clipboard = FakeElementClipboard()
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
            addShape = AddShapeUseCase(repo, repo, teacherIds, ids, clock),
            importPdfPages = ImportPdfPagesUseCase(repo, repo, assetStore, pdfImporter, teacherIds, ids, clock),
            elementClipboard = clipboard,
            pasteElements = PasteElementsUseCase(repo, repo, clipboard, teacherIds, ids, clock),
        )
        return Harness(assetStore, pdfImporter, clipboard, vm)
    }

    private class Harness(
        val assetStore: FakeLocalImageAssetStore,
        val pdfImporter: FakePdfPageImporter,
        val clipboard: FakeElementClipboard,
        val viewModel: BoardViewModel,
    )
}
