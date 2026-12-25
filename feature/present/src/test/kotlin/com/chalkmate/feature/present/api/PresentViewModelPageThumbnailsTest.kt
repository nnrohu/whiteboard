package com.chalkmate.feature.present.api

import androidx.lifecycle.SavedStateHandle
import com.chalkmate.core.domain.api.PageThumbnailProvider
import com.chalkmate.core.model.Board
import com.chalkmate.core.model.BoardId
import com.chalkmate.core.model.Page
import com.chalkmate.core.model.PageBackground
import com.chalkmate.core.model.PageId
import com.chalkmate.core.testing.api.FakeBoardReader
import com.chalkmate.core.testing.api.FakeDispatcherProvider
import com.chalkmate.core.testing.api.FakePageThumbnailProvider
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.TestCoroutineScheduler
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.runTest
import org.junit.jupiter.api.Test
import kotlin.test.assertContentEquals
import kotlin.test.assertEquals
import kotlin.test.assertNull
import kotlin.test.assertTrue

@OptIn(ExperimentalCoroutinesApi::class)
class PresentViewModelPageThumbnailsTest {
    @Test
    fun `loads cached thumbnails only when page list opens and ignores misses`() = runTest {
        val board = sampleBoard()
        val fakeThumbs = FakePageThumbnailProvider()
        val firstPng = byteArrayOf(1, 2, 3)
        fakeThumbs.setThumbnail(board.id, board.pages[0].id, firstPng)
        val vm = createViewModel(testScheduler, board, fakeThumbs)
        advanceUntilIdle()

        // Never preloads thumbnails before the teacher opens the Pages sheet.
        assertEquals(0, fakeThumbs.calls.size)
        assertTrue(vm.pageThumbnails.value.isEmpty())

        vm.onOpenPageList()
        advanceUntilIdle()

        assertEquals(
            board.pages.map { board.id to it.id },
            fakeThumbs.calls,
        )
        assertContentEquals(firstPng, vm.pageThumbnails.value[board.pages[0].id])
        assertNull(vm.pageThumbnails.value[board.pages[1].id])
        assertNull(vm.pageThumbnails.value[board.pages[2].id])
    }

    @Test
    fun `falls back gracefully when thumbnail provider throws non-cancellation error`() = runTest {
        val board = sampleBoard()
        val vm = createViewModel(testScheduler, board, PageThumbnailProvider { _, _ -> error("cache read failed") })
        advanceUntilIdle()

        vm.onOpenPageList()
        advanceUntilIdle()

        assertNull(vm.uiState.value.errorKind)
        assertTrue(vm.uiState.value.isPageListOpen)
        assertTrue(vm.pageThumbnails.value.isEmpty())
    }

    @Test
    fun `clears cached thumbnails when board is removed while presenting`() = runTest {
        val board = sampleBoard()
        val reader = FakeBoardReader(listOf(board))
        val fakeThumbs = FakePageThumbnailProvider()
        fakeThumbs.setThumbnail(board.id, board.pages[0].id, byteArrayOf(9, 8, 7))
        val vm = PresentViewModel(
            savedStateHandle = SavedStateHandle(mapOf(PRESENT_BOARD_ID_ARG to board.id.value)),
            boardReader = reader,
            dispatchers = FakeDispatcherProvider(testScheduler),
            pageThumbnailProvider = fakeThumbs,
        )
        advanceUntilIdle()

        vm.onOpenPageList()
        advanceUntilIdle()
        assertEquals(1, vm.pageThumbnails.value.size)

        reader.removeBoard(board.id)
        advanceUntilIdle()

        assertEquals(PresentErrorKind.MISSING_BOARD, vm.uiState.value.errorKind)
        assertTrue(vm.pageThumbnails.value.isEmpty())
    }

    private fun createViewModel(
        scheduler: TestCoroutineScheduler,
        board: Board,
        provider: PageThumbnailProvider,
    ): PresentViewModel = PresentViewModel(
        savedStateHandle = SavedStateHandle(mapOf(PRESENT_BOARD_ID_ARG to board.id.value)),
        boardReader = FakeBoardReader(listOf(board)),
        dispatchers = FakeDispatcherProvider(scheduler),
        pageThumbnailProvider = provider,
    )

    private fun sampleBoard(): Board = Board(
        id = BoardId("b_presentpg2"),
        title = "Optics",
        pages = listOf(
            Page(id = PageId("p_opt01"), background = PageBackground.PLAIN, title = "Reflection"),
            Page(id = PageId("p_opt02"), background = PageBackground.RULED, title = "Refraction"),
            Page(id = PageId("p_opt03"), background = PageBackground.GRID),
        ),
    )
}
