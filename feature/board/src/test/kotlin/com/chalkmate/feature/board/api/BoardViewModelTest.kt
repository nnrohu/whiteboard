package com.chalkmate.feature.board.api

import androidx.lifecycle.SavedStateHandle
import com.chalkmate.core.designsystem.ChalkmateStrokeTokens
import com.chalkmate.core.domain.api.AddPageUseCase
import com.chalkmate.core.domain.api.AddStrokeUseCase
import com.chalkmate.core.domain.api.DeletePageUseCase
import com.chalkmate.core.domain.api.DrawingTool
import com.chalkmate.core.domain.api.EraseStrokesUseCase
import com.chalkmate.core.domain.api.ObserveBoardHistoryUseCase
import com.chalkmate.core.domain.api.OpenOrCreateBoardUseCase
import com.chalkmate.core.domain.api.RedoUseCase
import com.chalkmate.core.domain.api.UndoUseCase
import com.chalkmate.core.model.Author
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
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.TestCoroutineScheduler
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.runTest
import org.junit.jupiter.api.Test
import java.io.IOException
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertIs
import kotlin.test.assertNotNull
import kotlin.test.assertTrue

@OptIn(ExperimentalCoroutinesApi::class)
class BoardViewModelTest {
    @Test
    fun `startup creates new board when empty and exposes defaults and page 1 of 1`() = runTest {
        val harness = Harness(testScheduler)
        val viewModel = harness.createViewModel()
        advanceUntilIdle()

        val state = viewModel.uiState.value
        assertTrue(state.isReady)
        val boardId = assertNotNull(state.boardId)
        assertEquals(1, state.pages.size)
        assertEquals(state.pages.single(), state.currentPage)
        assertEquals(1, state.pageNumber)
        assertEquals(1, state.pageCount)
        assertEquals(0, state.itemCount)
        assertEquals(emptyList(), state.currentStrokes)
        assertFalse(state.canGoPrevious)
        assertFalse(state.canGoNext)
        assertFalse(state.canUndo)
        assertFalse(state.canRedo)
        assertEquals(DrawingTool.PEN, state.selectedTool)
        assertEquals(DrawingTool.PEN, state.lastInkingTool)
        assertEquals(ColorToken(ChalkmateStrokeTokens.INK_DEFAULT), state.penColor)
        assertEquals(ColorToken(ChalkmateStrokeTokens.HIGHLIGHT_YELLOW), state.highlighterColor)
        assertEquals(DrawingTool.PEN, state.paletteTool)
        assertEquals(ColorToken(ChalkmateStrokeTokens.INK_DEFAULT), state.selectedColor)
        assertEquals(ChalkmateStrokeTokens.penTokens.map(::ColorToken), state.paletteColors)

        val settings = harness.settings.getSettings()
        assertEquals(boardId, settings.lastBoardId)
        assertEquals(state.currentPage?.id, settings.lastPageId)
    }

    @Test
    fun `reopening existing board loads saved page without writing template op`() = runTest {
        val harness = Harness(testScheduler)
        val boardId = harness.ids.nextBoardId()
        val page1 = harness.ids.nextPageId()
        val page2 = harness.ids.nextPageId()
        val strokeOnPage2 = harness.stroke()
        harness.repository.seedOps(
            listOf(
                CanvasOp.CreatePage(
                    opId = harness.ids.nextOpId(),
                    boardId = boardId,
                    pageId = page1,
                    author = Author.System(SystemReason.TEMPLATE),
                    page = PageSpec(index = 0, background = PageBackground.PLAIN),
                    createdAt = harness.clock.now(),
                ),
                CanvasOp.CreatePage(
                    opId = harness.ids.nextOpId(),
                    boardId = boardId,
                    pageId = page2,
                    author = Author.Teacher(harness.teacherIds.getOrCreateTeacherId()),
                    page = PageSpec(index = 1, background = PageBackground.PLAIN),
                    createdAt = harness.clock.now(),
                ),
                CanvasOp.AddElement(
                    opId = harness.ids.nextOpId(),
                    boardId = boardId,
                    pageId = page2,
                    author = Author.Teacher(harness.teacherIds.getOrCreateTeacherId()),
                    element = strokeOnPage2,
                    createdAt = harness.clock.now(),
                ),
            ),
        )
        harness.settings.updateSettings {
            it.withLastLocation(boardId, page2).withSelectedTool(DrawingTool.ERASER)
        }
        val initialOpsCount = harness.repository.allOps().size

        val viewModel = harness.createViewModel()
        advanceUntilIdle()

        val state = viewModel.uiState.value
        assertTrue(state.isReady)
        assertEquals(initialOpsCount, harness.repository.allOps().size)
        assertEquals(boardId, state.boardId)
        assertEquals(page2, state.currentPage?.id)
        assertEquals(2, state.pageNumber)
        assertEquals(2, state.pageCount)
        assertEquals(1, state.itemCount)
        assertEquals(listOf(strokeOnPage2), state.currentStrokes)
        assertTrue(state.canGoPrevious)
        assertFalse(state.canGoNext)
        assertTrue(state.canUndo)
        assertEquals(DrawingTool.ERASER, state.selectedTool)
    }

    @Test
    fun `finished stroke writes to reported surface page even when current page differs`() = runTest {
        val harness = Harness(testScheduler)
        val viewModel = harness.createViewModel()
        advanceUntilIdle()

        val page1 = assertNotNull(viewModel.uiState.value.currentPage).id
        viewModel.onAddPage()
        advanceUntilIdle()
        val page2 = assertNotNull(viewModel.uiState.value.currentPage).id
        assertEquals(2, viewModel.uiState.value.pageNumber)
        assertEquals(2, viewModel.uiState.value.pageCount)

        val part1 = harness.stroke()
        val part2 = harness.stroke()
        // Surface reports that this stroke started on page1 while the ViewModel is now on page2.
        viewModel.onStrokesFinished(page1, listOf(part1, part2))
        advanceUntilIdle()

        val state = viewModel.uiState.value
        assertEquals(page2, state.currentPage?.id)
        assertEquals(0, state.itemCount)
        assertEquals(listOf(part1, part2), state.pages.first { it.id == page1 }.elements)
        assertTrue(state.canUndo)

        val addOps = harness.repository.allOps().filterIsInstance<CanvasOp.AddElement>()
        assertEquals(2, addOps.size)
        assertTrue(addOps.all { it.pageId == page1 })
        assertEquals(listOf(part1, part2), addOps.map { it.element })
    }

    @Test
    fun `eraser hits append one remove_element per distinct id on captured page even before next page`() = runTest {
        val harness = Harness(testScheduler)
        val viewModel = harness.createViewModel()
        advanceUntilIdle()

        val page1 = assertNotNull(viewModel.uiState.value.currentPage).id
        val s1 = harness.stroke()
        val s2 = harness.stroke()
        val s3 = harness.stroke()
        viewModel.onStrokesFinished(page1, listOf(s1, s2, s3))
        viewModel.onAddPage()
        viewModel.onPreviousPage()
        advanceUntilIdle()
        assertEquals(3, viewModel.uiState.value.itemCount)

        viewModel.onEraseHits(listOf(s1.id, s3.id, s1.id))
        viewModel.onNextPage()
        advanceUntilIdle()

        val state = viewModel.uiState.value
        assertEquals(2, state.pageNumber)
        assertEquals(listOf(s2), state.pages.first { it.id == page1 }.elements)
        val removes = harness.repository.allOps().filterIsInstance<CanvasOp.RemoveElement>()
        assertEquals(listOf(s1.id, s3.id), removes.map { it.elementId })
        assertTrue(removes.all { it.pageId == page1 })
    }

    @Test
    fun `add page inserts after current page and previous next navigate with disabled ends and no ops`() = runTest {
        val harness = Harness(testScheduler)
        val viewModel = harness.createViewModel()
        advanceUntilIdle()

        val page1 = assertNotNull(viewModel.uiState.value.currentPage).id
        viewModel.onPreviousPage()
        advanceUntilIdle()
        assertEquals(page1, viewModel.uiState.value.currentPage?.id)

        viewModel.onAddPage()
        advanceUntilIdle()
        val page2 = assertNotNull(viewModel.uiState.value.currentPage).id
        assertEquals(2, viewModel.uiState.value.pageNumber)
        assertEquals(2, viewModel.uiState.value.pageCount)
        assertTrue(viewModel.uiState.value.canGoPrevious)
        assertFalse(viewModel.uiState.value.canGoNext)

        val opsAfterAdd = harness.repository.allOps().size
        viewModel.onPreviousPage()
        advanceUntilIdle()
        assertEquals(page1, viewModel.uiState.value.currentPage?.id)
        assertEquals(1, viewModel.uiState.value.pageNumber)
        assertFalse(viewModel.uiState.value.canGoPrevious)
        assertTrue(viewModel.uiState.value.canGoNext)

        // Adding while on page 1 inserts between page 1 and page 2.
        viewModel.onAddPage()
        advanceUntilIdle()
        val insertedPage = assertNotNull(viewModel.uiState.value.currentPage).id
        assertEquals(listOf(page1, insertedPage, page2), viewModel.uiState.value.pages.map { it.id })
        assertEquals(2, viewModel.uiState.value.pageNumber)
        assertEquals(3, viewModel.uiState.value.pageCount)

        val opsBeforeNav = harness.repository.allOps().size
        viewModel.onNextPage()
        advanceUntilIdle()
        assertEquals(page2, viewModel.uiState.value.currentPage?.id)
        viewModel.onNextPage()
        advanceUntilIdle()
        assertEquals(page2, viewModel.uiState.value.currentPage?.id)
        assertEquals(opsBeforeNav, harness.repository.allOps().size)
        assertEquals(opsAfterAdd + 1, opsBeforeNav)
        val lastOp = assertIs<CanvasOp.CreatePage>(harness.repository.allOps().last())
        assertEquals(insertedPage, lastOp.pageId)
    }

    @Test
    fun `tools remember their own colours and picking swatch with eraser selects that tool and colour`() = runTest {
        val harness = Harness(testScheduler)
        val viewModel = harness.createViewModel()
        advanceUntilIdle()

        val inkBlue = ColorToken(ChalkmateStrokeTokens.INK_BLUE)
        val inkRed = ColorToken(ChalkmateStrokeTokens.INK_RED)
        val highlightPink = ColorToken(ChalkmateStrokeTokens.HIGHLIGHT_PINK)
        val highlightGreen = ColorToken(ChalkmateStrokeTokens.HIGHLIGHT_GREEN)

        viewModel.onSelectColor(inkBlue)
        assertEquals(DrawingTool.PEN, viewModel.uiState.value.selectedTool)
        assertEquals(inkBlue, viewModel.uiState.value.selectedColor)

        viewModel.onSelectTool(DrawingTool.HIGHLIGHTER)
        assertEquals(DrawingTool.HIGHLIGHTER, viewModel.uiState.value.selectedTool)
        assertEquals(DrawingTool.HIGHLIGHTER, viewModel.uiState.value.paletteTool)
        assertEquals(
            ColorToken(ChalkmateStrokeTokens.HIGHLIGHT_YELLOW),
            viewModel.uiState.value.selectedColor,
        )
        assertEquals(
            ChalkmateStrokeTokens.highlighterTokens.map(::ColorToken),
            viewModel.uiState.value.paletteColors,
        )

        viewModel.onSelectColor(highlightPink)
        assertEquals(highlightPink, viewModel.uiState.value.selectedColor)

        viewModel.onSelectTool(DrawingTool.PEN)
        assertEquals(DrawingTool.PEN, viewModel.uiState.value.selectedTool)
        assertEquals(DrawingTool.PEN, viewModel.uiState.value.paletteTool)
        assertEquals(inkBlue, viewModel.uiState.value.selectedColor)
        assertEquals(highlightPink, viewModel.uiState.value.highlighterColor)
        assertEquals(ChalkmateStrokeTokens.penTokens.map(::ColorToken), viewModel.uiState.value.paletteColors)

        // Switching to eraser keeps the last inking tool's (PEN) palette; picking a swatch switches to PEN + colour.
        viewModel.onSelectTool(DrawingTool.ERASER)
        assertEquals(DrawingTool.ERASER, viewModel.uiState.value.selectedTool)
        assertEquals(DrawingTool.PEN, viewModel.uiState.value.paletteTool)
        assertEquals(inkBlue, viewModel.uiState.value.selectedColor)
        assertEquals(ChalkmateStrokeTokens.penTokens.map(::ColorToken), viewModel.uiState.value.paletteColors)

        viewModel.onSelectColor(inkRed)
        assertEquals(DrawingTool.PEN, viewModel.uiState.value.selectedTool)
        assertEquals(DrawingTool.PEN, viewModel.uiState.value.lastInkingTool)
        assertEquals(inkRed, viewModel.uiState.value.penColor)
        assertEquals(inkRed, viewModel.uiState.value.selectedColor)
        assertEquals(highlightPink, viewModel.uiState.value.highlighterColor)

        // With eraser after highlighter, picking a highlighter swatch switches back to HIGHLIGHTER + that colour.
        viewModel.onSelectTool(DrawingTool.HIGHLIGHTER)
        viewModel.onSelectTool(DrawingTool.ERASER)
        assertEquals(DrawingTool.HIGHLIGHTER, viewModel.uiState.value.paletteTool)
        assertEquals(highlightPink, viewModel.uiState.value.selectedColor)
        assertEquals(
            ChalkmateStrokeTokens.highlighterTokens.map(::ColorToken),
            viewModel.uiState.value.paletteColors,
        )

        viewModel.onSelectColor(highlightGreen)
        advanceUntilIdle()
        assertEquals(DrawingTool.HIGHLIGHTER, viewModel.uiState.value.selectedTool)
        assertEquals(highlightGreen, viewModel.uiState.value.highlighterColor)
        assertEquals(inkRed, viewModel.uiState.value.penColor)

        val persisted = harness.settings.getSettings()
        assertEquals(DrawingTool.HIGHLIGHTER, persisted.selectedTool)
        assertEquals(highlightGreen, persisted.highlighterColor)
        assertEquals(inkRed, persisted.penColor)
    }

    @Test
    fun `undo and redo switch to another page before changing elements`() = runTest {
        val harness = Harness(testScheduler)
        val viewModel = harness.createViewModel()
        advanceUntilIdle()

        val page1 = assertNotNull(viewModel.uiState.value.currentPage).id
        val stroke1 = harness.stroke()
        viewModel.onStrokesFinished(page1, listOf(stroke1))
        viewModel.onAddPage()
        advanceUntilIdle()

        val page2 = assertNotNull(viewModel.uiState.value.currentPage).id
        val stroke2 = harness.stroke()
        viewModel.onStrokesFinished(page2, listOf(stroke2))
        viewModel.onPreviousPage()
        advanceUntilIdle()
        assertEquals(page1, viewModel.uiState.value.currentPage?.id)

        val timeline = mutableListOf<PageObservation>()
        val collectorJob = backgroundScope.launch(UnconfinedTestDispatcher(testScheduler)) {
            viewModel.uiState.collect { state ->
                timeline += PageObservation(
                    pageId = state.currentPage?.id,
                    pageCount = state.pageCount,
                    itemCount = state.itemCount,
                    canUndo = state.canUndo,
                    canRedo = state.canRedo,
                )
            }
        }

        // Cross-page undo must first show page2 (still containing stroke2), then remove stroke2 on page2.
        timeline.clear()
        viewModel.onUndo()
        advanceUntilIdle()
        assertEquals(
            listOf(
                PageObservation(page2, pageCount = 2, itemCount = 1, canUndo = true, canRedo = false),
                // G9: undo and redo stay disabled while the group write and snapshot update run.
                PageObservation(page2, pageCount = 2, itemCount = 1, canUndo = false, canRedo = false),
                PageObservation(page2, pageCount = 2, itemCount = 0, canUndo = false, canRedo = false),
                PageObservation(page2, pageCount = 2, itemCount = 0, canUndo = true, canRedo = true),
            ),
            timeline,
        )

        // Move back to page1 and redo: must first show page2 (empty), then restore stroke2 on page2.
        viewModel.onPreviousPage()
        advanceUntilIdle()
        timeline.clear()
        viewModel.onRedo()
        advanceUntilIdle()
        assertEquals(
            listOf(
                PageObservation(page2, pageCount = 2, itemCount = 0, canUndo = true, canRedo = true),
                PageObservation(page2, pageCount = 2, itemCount = 0, canUndo = false, canRedo = false),
                PageObservation(page2, pageCount = 2, itemCount = 1, canUndo = false, canRedo = false),
                PageObservation(page2, pageCount = 2, itemCount = 1, canUndo = true, canRedo = false),
            ),
            timeline,
        )

        collectorJob.cancel()
    }

    @Test
    fun `undo and redo add page switch to page before and restored page respectively until template`() = runTest {
        val harness = Harness(testScheduler)
        val viewModel = harness.createViewModel()
        advanceUntilIdle()

        val page1 = assertNotNull(viewModel.uiState.value.currentPage).id
        viewModel.onStrokesFinished(page1, listOf(harness.stroke()))
        viewModel.onAddPage()
        advanceUntilIdle()
        val page2 = assertNotNull(viewModel.uiState.value.currentPage).id

        val timeline = mutableListOf<PageObservation>()
        val collectorJob = backgroundScope.launch(UnconfinedTestDispatcher(testScheduler)) {
            viewModel.uiState.collect { state ->
                timeline += PageObservation(
                    pageId = state.currentPage?.id,
                    pageCount = state.pageCount,
                    itemCount = state.itemCount,
                    canUndo = state.canUndo,
                    canRedo = state.canRedo,
                )
            }
        }

        // Undoing add-page switches to page1 (page before) and removes page2.
        timeline.clear()
        viewModel.onUndo()
        advanceUntilIdle()
        assertEquals(
            listOf(
                PageObservation(page1, pageCount = 2, itemCount = 1, canUndo = true, canRedo = false),
                // G9: undo and redo stay disabled while the group write and snapshot update run.
                PageObservation(page1, pageCount = 2, itemCount = 1, canUndo = false, canRedo = false),
                PageObservation(page1, pageCount = 1, itemCount = 1, canUndo = false, canRedo = false),
                PageObservation(page1, pageCount = 1, itemCount = 1, canUndo = true, canRedo = true),
            ),
            timeline,
        )

        // Redoing add-page applies create_page and switches to the restored page2.
        timeline.clear()
        viewModel.onRedo()
        advanceUntilIdle()
        assertEquals(page2, viewModel.uiState.value.currentPage?.id)
        assertEquals(2, viewModel.uiState.value.pageNumber)
        assertEquals(2, viewModel.uiState.value.pageCount)
        assertTrue(timeline.any { it.pageCount == 2 })
        assertEquals(page2, timeline.last().pageId)

        // Undoing remaining ops stops cleanly at the system template page with undo disabled.
        viewModel.onUndo()
        viewModel.onUndo()
        advanceUntilIdle()
        assertFalse(viewModel.uiState.value.canUndo)
        assertEquals(0, viewModel.uiState.value.itemCount)
        viewModel.onUndo()
        advanceUntilIdle()
        assertFalse(viewModel.uiState.value.canUndo)

        collectorJob.cancel()
    }

    @Test
    fun `undoing and redoing middle-inserted page returns to page just before it then restores it`() = runTest {
        val harness = Harness(testScheduler)
        val viewModel = harness.createViewModel()
        advanceUntilIdle()

        val page1 = assertNotNull(viewModel.uiState.value.currentPage).id
        viewModel.onAddPage()
        advanceUntilIdle()
        val page2 = assertNotNull(viewModel.uiState.value.currentPage).id

        // Navigate to page1, insert page3 between page1 and page2, then navigate away to page2.
        viewModel.onPreviousPage()
        viewModel.onAddPage()
        advanceUntilIdle()
        val page3 = assertNotNull(viewModel.uiState.value.currentPage).id
        assertEquals(listOf(page1, page3, page2), viewModel.uiState.value.pages.map { it.id })
        viewModel.onNextPage()
        advanceUntilIdle()
        assertEquals(page2, viewModel.uiState.value.currentPage?.id)

        // Undoing page3 from page2 shows page1 (just before page3) and removes page3.
        viewModel.onUndo()
        advanceUntilIdle()
        assertEquals(listOf(page1, page2), viewModel.uiState.value.pages.map { it.id })
        assertEquals(page1, viewModel.uiState.value.currentPage?.id)
        assertEquals(1, viewModel.uiState.value.pageNumber)

        // Redoing recreates page3 at index 1 and shows page3 again.
        viewModel.onRedo()
        advanceUntilIdle()
        assertEquals(listOf(page1, page3, page2), viewModel.uiState.value.pages.map { it.id })
        assertEquals(page3, viewModel.uiState.value.currentPage?.id)
        assertEquals(2, viewModel.uiState.value.pageNumber)
    }

    @Test
    fun `state survives configuration change via SavedStateHandle and cold restart via settings repo`() = runTest {
        val harness = Harness(testScheduler)
        val savedStateHandle = SavedStateHandle()
        val firstVm = harness.createViewModel(savedStateHandle)
        advanceUntilIdle()

        val page1 = assertNotNull(firstVm.uiState.value.currentPage).id
        val stroke1 = harness.stroke()
        firstVm.onStrokesFinished(page1, listOf(stroke1))
        firstVm.onAddPage()
        advanceUntilIdle()

        val page2 = assertNotNull(firstVm.uiState.value.currentPage).id
        val stroke2 = harness.stroke()
        firstVm.onStrokesFinished(page2, listOf(stroke2))
        firstVm.onSelectColor(ColorToken(ChalkmateStrokeTokens.INK_BLUE))
        firstVm.onSelectTool(DrawingTool.HIGHLIGHTER)
        firstVm.onSelectColor(ColorToken(ChalkmateStrokeTokens.HIGHLIGHT_PINK))
        firstVm.onUndo()
        advanceUntilIdle()

        // Even if the next settings write fails before rotation, SavedStateHandle preserves the newest UI state.
        harness.settings.failNextUpdateWith(IOException("disk busy"))
        firstVm.onSelectTool(DrawingTool.ERASER)
        advanceUntilIdle()
        assertEquals(DrawingTool.HIGHLIGHTER, harness.settings.getSettings().selectedTool)

        val expectedBoardId = firstVm.uiState.value.boardId

        // Simulate configuration change: same SavedStateHandle, new ViewModel instance.
        val afterRotation = harness.createViewModel(savedStateHandle)
        // Tool & colour already match synchronously before startup I/O runs.
        assertEquals(DrawingTool.ERASER, afterRotation.uiState.value.selectedTool)
        assertEquals(DrawingTool.HIGHLIGHTER, afterRotation.uiState.value.lastInkingTool)
        assertEquals(ColorToken(ChalkmateStrokeTokens.INK_BLUE), afterRotation.uiState.value.penColor)
        assertEquals(ColorToken(ChalkmateStrokeTokens.HIGHLIGHT_PINK), afterRotation.uiState.value.highlighterColor)

        advanceUntilIdle()
        val rotatedState = afterRotation.uiState.value
        assertTrue(rotatedState.isReady)
        assertEquals(expectedBoardId, rotatedState.boardId)
        assertEquals(page2, rotatedState.currentPage?.id)
        assertEquals(2, rotatedState.pageNumber)
        assertEquals(2, rotatedState.pageCount)
        assertEquals(0, rotatedState.itemCount)
        assertTrue(rotatedState.canUndo)
        assertTrue(rotatedState.canRedo)
        assertEquals(DrawingTool.ERASER, rotatedState.selectedTool)
        assertEquals(DrawingTool.HIGHLIGHTER, rotatedState.paletteTool)
        assertEquals(DrawingTool.ERASER, harness.settings.getSettings().selectedTool)

        // Cold restart: fresh empty SavedStateHandle, restored from SessionSettingsRepository + op log.
        val afterRestart = harness.createViewModel(SavedStateHandle())
        advanceUntilIdle()
        val restartedState = afterRestart.uiState.value
        assertTrue(restartedState.isReady)
        assertEquals(expectedBoardId, restartedState.boardId)
        assertEquals(page2, restartedState.currentPage?.id)
        assertEquals(DrawingTool.ERASER, restartedState.selectedTool)
        assertEquals(DrawingTool.HIGHLIGHTER, restartedState.lastInkingTool)
        assertEquals(ColorToken(ChalkmateStrokeTokens.INK_BLUE), restartedState.penColor)
        assertEquals(ColorToken(ChalkmateStrokeTokens.HIGHLIGHT_PINK), restartedState.highlighterColor)
        assertTrue(restartedState.canUndo)
        assertTrue(restartedState.canRedo)
    }

    @Test
    fun `reopening with stale removed page id falls back safely to first page`() = runTest {
        val harness = Harness(testScheduler)
        val firstVm = harness.createViewModel()
        advanceUntilIdle()
        val page1 = assertNotNull(firstVm.uiState.value.currentPage).id
        firstVm.onAddPage()
        advanceUntilIdle()
        val deletedPage = assertNotNull(firstVm.uiState.value.currentPage).id
        val staleHandle = SavedStateHandle(
            mapOf(
                "board_id" to assertNotNull(firstVm.uiState.value.boardId).value,
                "page_id" to deletedPage.value,
            ),
        )
        firstVm.onUndo()
        advanceUntilIdle()
        assertEquals(1, firstVm.uiState.value.pageCount)

        val recovered = harness.createViewModel(staleHandle)
        advanceUntilIdle()
        assertEquals(page1, recovered.uiState.value.currentPage?.id)
        assertEquals(1, recovered.uiState.value.pageNumber)
        assertEquals(1, recovered.uiState.value.pageCount)
    }

    private data class PageObservation(
        val pageId: PageId?,
        val pageCount: Int,
        val itemCount: Int,
        val canUndo: Boolean,
        val canRedo: Boolean,
    )

    @Test
    fun `a rejected erase drops only that command and the board keeps working`() = runTest {
        val harness = Harness(testScheduler)
        val viewModel = harness.createViewModel()
        advanceUntilIdle()
        val page1 = assertNotNull(viewModel.uiState.value.currentPage).id
        val s1 = harness.stroke()
        viewModel.onStrokesFinished(page1, listOf(s1))
        advanceUntilIdle()
        viewModel.onUndo()
        advanceUntilIdle()
        assertEquals(0, viewModel.uiState.value.itemCount)

        // The eraser reports s1 after an undo already removed it: the op log rejects this erase.
        viewModel.onEraseHits(listOf(s1.id))
        advanceUntilIdle()
        assertTrue(harness.repository.allOps().none { it is CanvasOp.RemoveElement && !it.isRevert() })

        val s2 = harness.stroke()
        viewModel.onStrokesFinished(page1, listOf(s2))
        advanceUntilIdle()
        val state = viewModel.uiState.value
        assertEquals(listOf(s2), state.currentStrokes)
        assertTrue(state.canUndo)
    }

    @Test
    fun `a tool picked before startup finishes keeps the remembered colours`() = runTest {
        val harness = Harness(testScheduler)
        harness.settings.updateSettings {
            it.copy(
                penColor = ColorToken(ChalkmateStrokeTokens.INK_BLUE),
                highlighterColor = ColorToken(ChalkmateStrokeTokens.HIGHLIGHT_PINK),
            )
        }
        val viewModel = harness.createViewModel()

        // Tapped before initialize() has read the saved settings.
        viewModel.onSelectTool(DrawingTool.HIGHLIGHTER)
        advanceUntilIdle()

        val state = viewModel.uiState.value
        assertTrue(state.isReady)
        assertEquals(DrawingTool.HIGHLIGHTER, state.selectedTool)
        assertEquals(ColorToken(ChalkmateStrokeTokens.INK_BLUE), state.penColor)
        assertEquals(ColorToken(ChalkmateStrokeTokens.HIGHLIGHT_PINK), state.highlighterColor)
        val persisted = harness.settings.getSettings()
        assertEquals(DrawingTool.HIGHLIGHTER, persisted.selectedTool)
        assertEquals(ColorToken(ChalkmateStrokeTokens.INK_BLUE), persisted.penColor)
        assertEquals(ColorToken(ChalkmateStrokeTokens.HIGHLIGHT_PINK), persisted.highlighterColor)
    }

    private fun CanvasOp.isRevert(): Boolean = revertsOpId != null

    private class Harness(scheduler: TestCoroutineScheduler) {
        val clock = FakeClock()
        val ids = FakeIdGenerator(clock)
        val dispatchers = FakeDispatcherProvider(scheduler)
        val repository = FakeBoardRepository()
        val settings = FakeSessionSettingsRepository()
        val teacherIds = FakeTeacherIdProvider(idGenerator = ids)

        private val openOrCreateBoard = OpenOrCreateBoardUseCase(repository, repository, ids, clock)
        private val addStroke = AddStrokeUseCase(repository, teacherIds, ids, clock)
        private val eraseStrokes = EraseStrokesUseCase(repository, teacherIds, ids, clock)
        private val addPage = AddPageUseCase(repository, repository, teacherIds, ids, clock)
        private val deletePage = DeletePageUseCase(repository, repository, teacherIds, ids, clock)
        private val undo = UndoUseCase(repository, repository, ids, dispatchers, clock)
        private val redo = RedoUseCase(repository, repository, ids, dispatchers, clock)
        private val observeBoardHistory = ObserveBoardHistoryUseCase(repository, dispatchers)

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
        )

        fun stroke(id: ElementId = ids.nextElementId()): Element.Stroke = Element.Stroke(
            id = id,
            brush = Brush(BrushFamily.PEN, size = 4.0, color = ColorToken(ChalkmateStrokeTokens.INK_DEFAULT)),
            points = listOf(StrokePoint(0.0, 0.0, 0.5, 0L), StrokePoint(10.0, 10.0, 0.5, 16L)),
            bounds = Bounds(0.0, 0.0, 10.0, 10.0),
        )
    }
}
