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
import com.chalkmate.core.domain.api.UndoUseCase
import com.chalkmate.core.model.Author
import com.chalkmate.core.model.BoardId
import com.chalkmate.core.model.Bounds
import com.chalkmate.core.model.Brush
import com.chalkmate.core.model.BrushFamily
import com.chalkmate.core.model.CanvasOp
import com.chalkmate.core.model.ColorToken
import com.chalkmate.core.model.Element
import com.chalkmate.core.model.PageBackground
import com.chalkmate.core.model.PageId
import com.chalkmate.core.model.PageSpec
import com.chalkmate.core.model.PanDirection
import com.chalkmate.core.model.StrokePoint
import com.chalkmate.core.model.SystemReason
import com.chalkmate.core.model.Viewport
import com.chalkmate.core.testing.api.FakeBoardRepository
import com.chalkmate.core.testing.api.FakeClock
import com.chalkmate.core.testing.api.FakeDispatcherProvider
import com.chalkmate.core.testing.api.FakeIdGenerator
import com.chalkmate.core.testing.api.FakeSessionSettingsRepository
import com.chalkmate.core.testing.api.FakeTeacherIdProvider
import com.chalkmate.core.testing.api.ViewportFixtures
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.TestCoroutineScheduler
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.runTest
import org.junit.jupiter.api.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

@OptIn(ExperimentalCoroutinesApi::class)
class BoardViewModelZoomTest {
    @Test
    fun `zoom buttons step through presets fit resets and never write settings or op log`() = runTest {
        val h = Harness(testScheduler)
        val (boardId, pageId) = h.seedBoard()
        h.settings.updateSettings { it.withLastLocation(boardId, pageId) }

        val vm = h.createViewModel()
        advanceUntilIdle()
        val settingsBefore = h.settings.getSettings()
        val writesBefore = h.repository.writeCount

        assertEquals(Viewport.FIT, vm.uiState.value.viewport)
        assertFalse(vm.uiState.value.viewport.canZoomOut)
        assertTrue(vm.uiState.value.viewport.canZoomIn)

        val expectedUp = listOf(150, 200, 300, 400, 400)
        expectedUp.forEach { expected ->
            vm.onZoomIn()
            assertEquals(expected, vm.uiState.value.viewport.zoomPercent)
        }
        assertFalse(vm.uiState.value.viewport.canZoomIn)

        val expectedDown = listOf(300, 200, 150, 100, 100)
        expectedDown.forEach { expected ->
            vm.onZoomOut()
            assertEquals(expected, vm.uiState.value.viewport.zoomPercent)
        }
        assertFalse(vm.uiState.value.viewport.canZoomOut)

        vm.onZoomIn()
        vm.onZoomIn()
        vm.onFitPage()
        assertEquals(Viewport.FIT, vm.uiState.value.viewport)
        assertEquals(writesBefore, h.repository.writeCount)
        assertEquals(settingsBefore, h.settings.getSettings())
    }

    @Test
    fun `move page steps half screen clamps at edges and ignores calls at fit`() = runTest {
        val h = Harness(testScheduler)
        val (boardId, pageId) = h.seedBoard()
        h.settings.updateSettings { it.withLastLocation(boardId, pageId) }

        val vm = h.createViewModel()
        advanceUntilIdle()
        vm.onMovePage(PanDirection.RIGHT)
        assertEquals(Viewport.FIT, vm.uiState.value.viewport)

        val zoomed = ViewportFixtures.ZOOM_2X_CENTERED
        vm.onViewportChange(zoomed)
        assertEquals(zoomed, vm.uiState.value.viewport)

        vm.onMovePage(PanDirection.RIGHT)
        assertEquals(zoomed.move(PanDirection.RIGHT), vm.uiState.value.viewport)
        assertFalse(vm.uiState.value.viewport.canMove(PanDirection.RIGHT))

        vm.onMovePage(PanDirection.UP)
        assertEquals(0.0, vm.uiState.value.viewport.originY)
        assertFalse(vm.uiState.value.viewport.canMove(PanDirection.UP))
    }

    @Test
    fun `switching pages keeps zoom level and resets origin to top left`() = runTest {
        val h = Harness(testScheduler)
        val (boardId, page1) = h.seedBoard()
        h.settings.updateSettings { it.withLastLocation(boardId, page1) }

        val vm = h.createViewModel()
        advanceUntilIdle()
        vm.onViewportChange(ViewportFixtures.ZOOM_4X_BOTTOM_RIGHT)
        assertTrue(vm.uiState.value.viewport.originX > 0.0)
        assertTrue(vm.uiState.value.viewport.originY > 0.0)

        vm.onAddPage()
        advanceUntilIdle()
        assertEquals(400, vm.uiState.value.viewport.zoomPercent)
        assertEquals(0.0, vm.uiState.value.viewport.originX)
        assertEquals(0.0, vm.uiState.value.viewport.originY)

        vm.onViewportChange(ViewportFixtures.ZOOM_4X_BOTTOM_RIGHT)
        vm.onPreviousPage()
        advanceUntilIdle()
        assertEquals(400, vm.uiState.value.viewport.zoomPercent)
        assertEquals(0.0, vm.uiState.value.viewport.originX)
        assertEquals(0.0, vm.uiState.value.viewport.originY)
    }

    @Test
    fun `saved state restores viewport on same board and resets to fit on different board`() = runTest {
        val h = Harness(testScheduler)
        val (board1, page1) = h.seedBoard()
        val (board2, page2) = h.seedBoard()
        h.settings.updateSettings { it.withLastLocation(board1, page1) }

        val handle = SavedStateHandle()
        val firstVm = h.createViewModel(handle)
        advanceUntilIdle()
        firstVm.onViewportChange(ViewportFixtures.ZOOM_2X_CENTERED)

        val restoredSameBoard = h.createViewModel(handle)
        advanceUntilIdle()
        assertEquals(ViewportFixtures.ZOOM_2X_CENTERED, restoredSameBoard.uiState.value.viewport)

        // Fresh handle simulating opening another board from Home starts at 100%.
        h.settings.updateSettings { it.withLastLocation(board2, page2) }
        val differentBoardVm = h.createViewModel(SavedStateHandle())
        advanceUntilIdle()
        assertEquals(board2, differentBoardVm.uiState.value.boardId)
        assertEquals(Viewport.FIT, differentBoardVm.uiState.value.viewport)

        // When saved board_id differs from the board returned by OpenOrCreateBoardUseCase, reset to 100%.
        val mismatchedHandle = SavedStateHandle(
            mapOf(
                "board_id" to board1.value,
                "viewport_zoom" to ViewportFixtures.ZOOM_2X_CENTERED.zoom,
                "viewport_origin_x" to ViewportFixtures.ZOOM_2X_CENTERED.originX,
                "viewport_origin_y" to ViewportFixtures.ZOOM_2X_CENTERED.originY,
            ),
        )
        val fallbackBoardVm = h.createViewModel(mismatchedHandle, redirectOpenedBoardTo = board2)
        advanceUntilIdle()
        assertEquals(board2, fallbackBoardVm.uiState.value.boardId)
        assertEquals(Viewport.FIT, fallbackBoardVm.uiState.value.viewport)
    }

    private class Harness(scheduler: TestCoroutineScheduler) {
        val clock = FakeClock()
        val ids = FakeIdGenerator(clock)
        val dispatchers = FakeDispatcherProvider(scheduler)
        val repository = FakeBoardRepository()
        val settings = FakeSessionSettingsRepository()
        val teacherIds = FakeTeacherIdProvider(idGenerator = ids)

        private val addStroke = AddStrokeUseCase(repository, teacherIds, ids, clock)
        private val eraseStrokes = EraseStrokesUseCase(repository, teacherIds, ids, clock)
        private val addPage = AddPageUseCase(repository, repository, teacherIds, ids, clock)
        private val deletePage = DeletePageUseCase(repository, repository, teacherIds, ids, clock)
        private val undo = UndoUseCase(repository, repository, ids, dispatchers, clock)
        private val redo = RedoUseCase(repository, repository, ids, dispatchers, clock)
        private val observeBoardHistory = ObserveBoardHistoryUseCase(repository, dispatchers)

        suspend fun seedBoard(): Pair<BoardId, PageId> {
            val boardId = ids.nextBoardId()
            val pageId = ids.nextPageId()
            val stroke = Element.Stroke(
                id = ids.nextElementId(),
                brush = Brush(BrushFamily.PEN, size = 4.0, color = ColorToken(ChalkmateStrokeTokens.INK_DEFAULT)),
                points = listOf(StrokePoint(0.0, 0.0, 0.5, 0L), StrokePoint(10.0, 10.0, 0.5, 16L)),
                bounds = Bounds(0.0, 0.0, 10.0, 10.0),
            )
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
                        element = stroke,
                        createdAt = clock.now(),
                    ),
                ),
            )
            return boardId to pageId
        }

        fun createViewModel(
            savedStateHandle: SavedStateHandle = SavedStateHandle(),
            redirectOpenedBoardTo: BoardId? = null,
        ): BoardViewModel {
            val reader = if (redirectOpenedBoardTo == null) {
                repository
            } else {
                object : BoardReader by repository {
                    override suspend fun getBoard(boardId: BoardId) = repository.getBoard(redirectOpenedBoardTo)
                }
            }
            return BoardViewModel(
                savedStateHandle = savedStateHandle,
                openOrCreateBoard = OpenOrCreateBoardUseCase(reader, repository, ids, clock),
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
        }
    }
}
