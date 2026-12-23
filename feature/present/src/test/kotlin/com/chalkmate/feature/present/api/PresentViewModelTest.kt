package com.chalkmate.feature.present.api

import androidx.lifecycle.SavedStateHandle
import com.chalkmate.core.domain.api.BoardReader
import com.chalkmate.core.domain.api.CorruptOpLogException
import com.chalkmate.core.domain.api.PageRevision
import com.chalkmate.core.domain.api.PageRevisionReader
import com.chalkmate.core.model.Board
import com.chalkmate.core.model.BoardId
import com.chalkmate.core.model.Page
import com.chalkmate.core.model.PageBackground
import com.chalkmate.core.model.PageId
import com.chalkmate.core.testing.api.FakeBoardReader
import com.chalkmate.core.testing.api.FakeDispatcherProvider
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.test.TestCoroutineScheduler
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.runTest
import org.junit.jupiter.api.Test
import java.io.IOException
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue

@OptIn(ExperimentalCoroutinesApi::class)
class PresentViewModelTest {
    @Test
    fun `loads board at initialPageId when valid and fetches page revision`() = runTest {
        val board = sampleBoard()
        val targetPage = board.pages[1]
        val h = Harness(testScheduler, boards = listOf(board))
        h.revisions[targetPage.id] = 42L

        val vm = h.createViewModel(boardIdArg = board.id.value, initialPageIdArg = targetPage.id.value)
        advanceUntilIdle()

        val state = vm.uiState.value
        assertFalse(state.isLoading)
        assertEquals(board.id, state.boardId)
        assertEquals(board.title, state.boardTitle)
        assertEquals(3, state.pageCount)
        assertEquals(1, state.activePageIndex)
        assertEquals(2, state.pageNumber)
        assertEquals(targetPage, state.activePage)
        assertEquals(42L, state.pageRevision)
        assertTrue(state.isChromeVisible)
        assertFalse(state.isLaserEnabled)
        assertFalse(state.isPageListOpen)
        assertTrue(state.canGoPrevious)
        assertTrue(state.canGoNext)
        assertNull(state.errorKind)
    }

    @Test
    fun `falls back to page index 0 when initialPageId is absent or invalid`() = runTest {
        val board = sampleBoard()
        val h = Harness(testScheduler, boards = listOf(board))

        val absentVm = h.createViewModel(boardIdArg = board.id.value)
        advanceUntilIdle()
        assertEquals(0, absentVm.uiState.value.activePageIndex)
        assertEquals(1, absentVm.uiState.value.pageNumber)
        assertFalse(absentVm.uiState.value.canGoPrevious)
        assertTrue(absentVm.uiState.value.canGoNext)

        val unknownVm = h.createViewModel(boardIdArg = board.id.value, initialPageIdArg = "p_unknown99")
        advanceUntilIdle()
        assertEquals(0, unknownVm.uiState.value.activePageIndex)
        assertEquals(board.pages.first().id, unknownVm.uiState.value.activePage?.id)

        val malformedVm = h.createViewModel(boardIdArg = board.id.value, initialPageIdArg = "not-a-page-id")
        advanceUntilIdle()
        assertEquals(0, malformedVm.uiState.value.activePageIndex)
    }

    @Test
    fun `previous, next, jump, chrome, laser, and page list actions update state cleanly`() = runTest {
        val board = sampleBoard()
        val h = Harness(testScheduler, boards = listOf(board))
        h.revisions[board.pages[0].id] = 10L
        h.revisions[board.pages[1].id] = 20L
        h.revisions[board.pages[2].id] = 30L

        val vm = h.createViewModel(boardIdArg = board.id.value)
        advanceUntilIdle()

        // Previous at index 0 is a no-op.
        vm.onPreviousPage()
        advanceUntilIdle()
        assertEquals(0, vm.uiState.value.activePageIndex)
        assertEquals(10L, vm.uiState.value.pageRevision)

        // Toggle chrome and laser.
        vm.onToggleChrome()
        assertFalse(vm.uiState.value.isChromeVisible)
        vm.onToggleChrome()
        assertTrue(vm.uiState.value.isChromeVisible)

        vm.onToggleLaser()
        assertTrue(vm.uiState.value.isLaserEnabled)

        // Next keeps laser enabled while refreshing pageRevision.
        vm.onNextPage()
        advanceUntilIdle()
        assertEquals(1, vm.uiState.value.activePageIndex)
        assertEquals(20L, vm.uiState.value.pageRevision)
        assertTrue(vm.uiState.value.isLaserEnabled)

        // Open page list, jump to last page closes sheet.
        vm.onOpenPageList()
        assertTrue(vm.uiState.value.isPageListOpen)
        vm.onJumpToPage(board.pages[2].id)
        advanceUntilIdle()
        assertFalse(vm.uiState.value.isPageListOpen)
        assertEquals(2, vm.uiState.value.activePageIndex)
        assertEquals(30L, vm.uiState.value.pageRevision)
        assertFalse(vm.uiState.value.canGoNext)

        // Next at last index is a no-op.
        vm.onNextPage()
        advanceUntilIdle()
        assertEquals(2, vm.uiState.value.activePageIndex)

        // Dismiss page list and jump to invalid page close sheet without changing active page.
        vm.onOpenPageList()
        assertTrue(vm.uiState.value.isPageListOpen)
        vm.onJumpToPage(PageId("p_missing01"))
        assertFalse(vm.uiState.value.isPageListOpen)
        assertEquals(2, vm.uiState.value.activePageIndex)

        vm.onOpenPageList()
        vm.onDismissPageList()
        assertFalse(vm.uiState.value.isPageListOpen)

        vm.onPreviousPage()
        advanceUntilIdle()
        assertEquals(1, vm.uiState.value.activePageIndex)
        assertEquals(20L, vm.uiState.value.pageRevision)
    }

    @Test
    fun `missing, invalid, nonexistent, and empty-page boards produce MISSING_BOARD`() = runTest {
        val emptyBoard = Board(id = BoardId("b_empty01"), pages = emptyList())
        val h = Harness(testScheduler, boards = listOf(emptyBoard))

        listOf(null, "bad-id", "b_missing01", emptyBoard.id.value).forEach { arg ->
            val vm = h.createViewModel(boardIdArg = arg)
            advanceUntilIdle()
            val state = vm.uiState.value
            assertFalse(state.isLoading)
            assertEquals(PresentErrorKind.MISSING_BOARD, state.errorKind)
            assertNull(state.activePage)
            assertFalse(state.canGoPrevious)
            assertFalse(state.canGoNext)
            vm.onRetry()
            advanceUntilIdle()
            assertEquals(PresentErrorKind.MISSING_BOARD, vm.uiState.value.errorKind)
        }
    }

    @Test
    fun `corrupt board sets CORRUPT_BOARD, hides canvas, and ignores retry and toggles`() = runTest {
        val board = sampleBoard()
        val h = Harness(testScheduler, boards = listOf(board))
        h.nextObserveFailure = CorruptOpLogException(board.id, "Broken JSON row")

        val vm = h.createViewModel(boardIdArg = board.id.value)
        advanceUntilIdle()

        val state = vm.uiState.value
        assertFalse(state.isLoading)
        assertEquals(PresentErrorKind.CORRUPT_BOARD, state.errorKind)
        assertNull(state.activePage)
        assertTrue(state.isChromeVisible)
        assertFalse(state.isLaserEnabled)

        vm.onToggleChrome()
        vm.onToggleLaser()
        vm.onOpenPageList()
        vm.onRetry()
        advanceUntilIdle()

        assertTrue(vm.uiState.value.isChromeVisible)
        assertFalse(vm.uiState.value.isLaserEnabled)
        assertFalse(vm.uiState.value.isPageListOpen)
        assertEquals(PresentErrorKind.CORRUPT_BOARD, vm.uiState.value.errorKind)
    }

    @Test
    fun `transient IOException sets LOAD_FAILED and retry reloads board`() = runTest {
        val board = sampleBoard()
        val h = Harness(testScheduler, boards = listOf(board))
        h.nextObserveFailure = IOException("Disk busy")

        val vm = h.createViewModel(boardIdArg = board.id.value, initialPageIdArg = board.pages[1].id.value)
        advanceUntilIdle()
        assertEquals(PresentErrorKind.LOAD_FAILED, vm.uiState.value.errorKind)

        vm.onRetry()
        advanceUntilIdle()

        val recovered = vm.uiState.value
        assertNull(recovered.errorKind)
        assertNotNull(recovered.activePage)
        assertEquals(board.pages[1].id, recovered.activePage?.id)
    }

    @Test
    fun `removing board while presenting transitions to MISSING_BOARD`() = runTest {
        val board = sampleBoard()
        val h = Harness(testScheduler, boards = listOf(board))

        val vm = h.createViewModel(boardIdArg = board.id.value)
        advanceUntilIdle()
        vm.onOpenPageList()
        assertTrue(vm.uiState.value.isPageListOpen)

        h.fakeReader.removeBoard(board.id)
        advanceUntilIdle()

        val state = vm.uiState.value
        assertEquals(PresentErrorKind.MISSING_BOARD, state.errorKind)
        assertFalse(state.isPageListOpen)
        assertNull(state.activePage)
    }

    private class Harness(scheduler: TestCoroutineScheduler, boards: List<Board> = emptyList()) {
        val fakeReader = FakeBoardReader(boards)
        val dispatchers = FakeDispatcherProvider(scheduler)
        val revisions = mutableMapOf<PageId, Long>()
        var nextObserveFailure: Throwable? = null

        private val boardReader: BoardReader = object : BoardReader by fakeReader {
            override fun observeBoard(boardId: BoardId): Flow<Board?> {
                val failure = nextObserveFailure
                return if (failure != null) {
                    nextObserveFailure = null
                    flow { throw failure }
                } else {
                    fakeReader.observeBoard(boardId)
                }
            }
        }

        private val revisionReader = object : PageRevisionReader {
            override suspend fun getPageRevision(boardId: BoardId, pageId: PageId): PageRevision? =
                revisions[pageId]?.let { seq -> PageRevision(boardId, pageId, seq) }
        }

        fun createViewModel(boardIdArg: String?, initialPageIdArg: String? = null): PresentViewModel {
            val args = buildMap<String, Any> {
                if (boardIdArg != null) put(PRESENT_BOARD_ID_ARG, boardIdArg)
                if (initialPageIdArg != null) put(PRESENT_INITIAL_PAGE_ID_ARG, initialPageIdArg)
            }
            return PresentViewModel(
                savedStateHandle = SavedStateHandle(args),
                boardReader = boardReader,
                dispatchers = dispatchers,
                pageRevisionReader = revisionReader,
            )
        }
    }

    private fun sampleBoard(): Board = Board(
        id = BoardId("b_present01"),
        title = "Photosynthesis",
        pages = listOf(
            Page(id = PageId("p_present01"), background = PageBackground.PLAIN, title = "Intro"),
            Page(id = PageId("p_present02"), background = PageBackground.RULED, title = "Light Reactions"),
            Page(id = PageId("p_present03"), background = PageBackground.GRID),
        ),
    )
}
