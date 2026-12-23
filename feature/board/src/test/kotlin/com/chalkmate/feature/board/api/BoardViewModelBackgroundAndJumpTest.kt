package com.chalkmate.feature.board.api

import androidx.lifecycle.SavedStateHandle
import com.chalkmate.core.domain.api.AddPageUseCase
import com.chalkmate.core.domain.api.AddStrokeUseCase
import com.chalkmate.core.domain.api.BoardReader
import com.chalkmate.core.domain.api.DeletePageUseCase
import com.chalkmate.core.domain.api.EraseStrokesUseCase
import com.chalkmate.core.domain.api.InvalidCanvasOpException
import com.chalkmate.core.domain.api.ObserveBoardHistoryUseCase
import com.chalkmate.core.domain.api.OpenOrCreateBoardUseCase
import com.chalkmate.core.domain.api.RedoUseCase
import com.chalkmate.core.domain.api.SetPageBackgroundUseCase
import com.chalkmate.core.domain.api.ThemeMode
import com.chalkmate.core.domain.api.UndoUseCase
import com.chalkmate.core.model.Board
import com.chalkmate.core.model.BoardId
import com.chalkmate.core.model.CanvasOp
import com.chalkmate.core.model.PageBackground
import com.chalkmate.core.model.PageId
import com.chalkmate.core.testing.api.FakeBoardRepository
import com.chalkmate.core.testing.api.FakeClock
import com.chalkmate.core.testing.api.FakeDispatcherProvider
import com.chalkmate.core.testing.api.FakeIdGenerator
import com.chalkmate.core.testing.api.FakeSessionSettingsRepository
import com.chalkmate.core.testing.api.FakeTeacherIdProvider
import com.chalkmate.core.testing.api.PageBackgroundFixtures
import com.chalkmate.core.testing.api.ViewportFixtures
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
import kotlin.test.assertNotNull
import kotlin.test.assertTrue

@OptIn(ExperimentalCoroutinesApi::class)
class BoardViewModelBackgroundAndJumpTest {
    @Test
    fun `onPageBackgroundSelected writes 1_3 op supports undo redo and skips unchanged choice`() = runTest {
        val h = Harness(testScheduler)
        val vm = h.createViewModel()
        advanceUntilIdle()

        val pageId = assertNotNull(vm.uiState.value.currentPage).id
        assertEquals(PageBackground.PLAIN, vm.uiState.value.currentPageBackground)
        val writesInitial = h.repository.writeCount

        vm.onPageBackgroundSelected(PageBackground.PLAIN)
        advanceUntilIdle()
        assertEquals(writesInitial, h.repository.writeCount)

        vm.onPageBackgroundSelected(PageBackground.RULED)
        advanceUntilIdle()
        assertEquals(PageBackground.RULED, vm.uiState.value.currentPageBackground)
        val ruledOp = assertIs<CanvasOp.SetPageBackground>(h.repository.allOps().last())
        assertEquals(CanvasOp.SCHEMA_VERSION_1_3, ruledOp.schemaVersion)
        assertEquals(pageId, ruledOp.pageId)
        assertEquals(PageBackground.RULED, ruledOp.background)

        vm.onPageBackgroundSelected(PageBackground.GRID)
        advanceUntilIdle()
        assertEquals(PageBackground.GRID, vm.uiState.value.currentPageBackground)
        val writesAfterGrid = h.repository.writeCount

        vm.onPageBackgroundSelected(PageBackground.GRID)
        advanceUntilIdle()
        assertEquals(writesAfterGrid, h.repository.writeCount)

        vm.onUndo()
        advanceUntilIdle()
        assertEquals(PageBackground.RULED, vm.uiState.value.currentPageBackground)

        vm.onUndo()
        advanceUntilIdle()
        assertEquals(PageBackground.PLAIN, vm.uiState.value.currentPageBackground)

        vm.onRedo()
        advanceUntilIdle()
        assertEquals(PageBackground.RULED, vm.uiState.value.currentPageBackground)

        vm.onRedo()
        advanceUntilIdle()
        assertEquals(PageBackground.GRID, vm.uiState.value.currentPageBackground)
    }

    @Test
    fun `rejected background write drops only that command and board keeps working`() = runTest {
        val h = Harness(testScheduler)
        val vm = h.createViewModel()
        advanceUntilIdle()

        h.repository.failNextWriteWith(InvalidCanvasOpException("rejected"))
        vm.onPageBackgroundSelected(PageBackground.DOTS)
        advanceUntilIdle()
        assertEquals(PageBackground.PLAIN, vm.uiState.value.currentPageBackground)
        assertFalse(vm.uiState.value.isCorrupt)

        vm.onPageBackgroundSelected(PageBackground.RULED)
        advanceUntilIdle()
        assertEquals(PageBackground.RULED, vm.uiState.value.currentPageBackground)
    }

    @Test
    fun `background selection and page jump are disabled while loading or corrupt`() = runTest {
        val gate = CompletableDeferred<Unit>()
        val h = Harness(testScheduler, openGate = gate)
        val ops = PageBackgroundFixtures.multiBackgroundBoardOps()
        val boardId = ops.first().boardId
        val page1 = ops.filterIsInstance<CanvasOp.CreatePage>().first().pageId
        val page2 = ops.filterIsInstance<CanvasOp.CreatePage>()[1].pageId
        h.repository.appendAll(ops)
        h.settings.updateSettings { it.withLastLocation(boardId, page1) }

        val vm = h.createViewModel()
        runCurrent()
        assertFalse(vm.uiState.value.isReady)
        assertFalse(vm.uiState.value.canChangeBackground)
        assertFalse(vm.uiState.value.canJumpToPage)
        val writesBefore = h.repository.writeCount

        vm.onPageBackgroundSelected(PageBackground.DOTS)
        vm.onJumpToPage(page2)
        runCurrent()
        assertEquals(writesBefore, h.repository.writeCount)
        assertFalse(vm.uiState.value.showPageJumpAnnouncement)

        gate.complete(Unit)
        advanceUntilIdle()
        assertTrue(vm.uiState.value.canChangeBackground)
        assertTrue(vm.uiState.value.canJumpToPage)

        h.repository.failNextWriteWith(com.chalkmate.core.domain.api.CorruptOpLogException(boardId, "corrupt"))
        vm.onPageBackgroundSelected(PageBackground.DOTS)
        advanceUntilIdle()
        assertTrue(vm.uiState.value.isCorrupt)
        assertFalse(vm.uiState.value.canChangeBackground)
        assertFalse(vm.uiState.value.canJumpToPage)
        val writesAtCorrupt = h.repository.writeCount
        vm.onPageBackgroundSelected(PageBackground.PLAIN)
        vm.onJumpToPage(page2)
        advanceUntilIdle()
        assertEquals(writesAtCorrupt, h.repository.writeCount)
        assertEquals(page1, vm.uiState.value.currentPage?.id)
    }

    @Test
    fun `onAddPage uses defaultPageBackground and reacts to external settings updates without clobbering`() = runTest {
        val h = Harness(testScheduler)
        h.settings.updateSettings {
            it.withDefaultPageBackground(PageBackground.RULED).withThemeMode(ThemeMode.DARK)
        }
        val vm = h.createViewModel()
        advanceUntilIdle()

        assertEquals(PageBackground.RULED, vm.uiState.value.defaultPageBackground)
        vm.onAddPage()
        advanceUntilIdle()
        assertEquals(PageBackground.RULED, vm.uiState.value.currentPageBackground)
        val ruledPage = assertIs<CanvasOp.CreatePage>(h.repository.allOps().last())
        assertEquals(PageBackground.RULED, ruledPage.page.background)

        h.settings.updateSettings { it.withDefaultPageBackground(PageBackground.DOTS) }
        advanceUntilIdle()
        assertEquals(PageBackground.DOTS, vm.uiState.value.defaultPageBackground)

        vm.onAddPage()
        advanceUntilIdle()
        assertEquals(PageBackground.DOTS, vm.uiState.value.currentPageBackground)

        // Navigating pages persists location without overwriting themeMode or defaultPageBackground.
        vm.onPreviousPage()
        advanceUntilIdle()
        val persisted = h.settings.getSettings()
        assertEquals(ThemeMode.DARK, persisted.themeMode)
        assertEquals(PageBackground.DOTS, persisted.defaultPageBackground)
    }

    @Test
    fun `onJumpToPage keeps zoom at top left saves last location and announces destination`() = runTest {
        val h = Harness(testScheduler)
        val ops = PageBackgroundFixtures.multiBackgroundBoardOps()
        val boardId = ops.first().boardId
        val pages = ops.filterIsInstance<CanvasOp.CreatePage>().map { it.pageId }
        h.repository.appendAll(ops)
        h.settings.updateSettings { it.withLastLocation(boardId, pages.first()) }

        val vm = h.createViewModel()
        advanceUntilIdle()
        val writesBefore = h.repository.writeCount

        vm.onViewportChange(ViewportFixtures.ZOOM_4X_BOTTOM_RIGHT)
        assertTrue(vm.uiState.value.viewport.originX > 0.0)
        assertTrue(vm.uiState.value.viewport.originY > 0.0)

        vm.onJumpToPage(pages[2])
        advanceUntilIdle()

        val state = vm.uiState.value
        assertEquals(pages[2], state.currentPage?.id)
        assertEquals(3, state.pageNumber)
        assertEquals(4, state.pageCount)
        assertEquals(400, state.viewport.zoomPercent)
        assertEquals(0.0, state.viewport.originX)
        assertEquals(0.0, state.viewport.originY)
        assertTrue(state.showPageJumpAnnouncement)
        assertEquals(pages[2], h.settings.getSettings().lastPageFor(boardId))
        assertEquals(writesBefore, h.repository.writeCount)

        vm.onPageJumpAnnouncementShown()
        assertFalse(vm.uiState.value.showPageJumpAnnouncement)

        // Unknown page id or same page id leaves state quiet.
        vm.onJumpToPage(PageId("p_missing"))
        vm.onJumpToPage(pages[2])
        advanceUntilIdle()
        assertEquals(pages[2], vm.uiState.value.currentPage?.id)
        assertFalse(vm.uiState.value.showPageJumpAnnouncement)
    }

    private class Harness(scheduler: TestCoroutineScheduler, private val openGate: CompletableDeferred<Unit>? = null) {
        val clock = FakeClock()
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
        )
    }
}
