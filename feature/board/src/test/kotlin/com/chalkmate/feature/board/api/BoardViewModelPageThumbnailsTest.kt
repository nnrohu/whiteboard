package com.chalkmate.feature.board.api

import androidx.lifecycle.SavedStateHandle
import com.chalkmate.core.domain.api.AddPageUseCase
import com.chalkmate.core.domain.api.AddStrokeUseCase
import com.chalkmate.core.domain.api.DeletePageUseCase
import com.chalkmate.core.domain.api.EraseStrokesUseCase
import com.chalkmate.core.domain.api.ObserveBoardHistoryUseCase
import com.chalkmate.core.domain.api.OpenOrCreateBoardUseCase
import com.chalkmate.core.domain.api.PageThumbnailProvider
import com.chalkmate.core.domain.api.RedoUseCase
import com.chalkmate.core.domain.api.UndoUseCase
import com.chalkmate.core.testing.api.FakeBoardRepository
import com.chalkmate.core.testing.api.FakeClock
import com.chalkmate.core.testing.api.FakeDispatcherProvider
import com.chalkmate.core.testing.api.FakeIdGenerator
import com.chalkmate.core.testing.api.FakePageThumbnailProvider
import com.chalkmate.core.testing.api.FakeSessionSettingsRepository
import com.chalkmate.core.testing.api.FakeTeacherIdProvider
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import org.junit.jupiter.api.AfterEach
import org.junit.jupiter.api.BeforeEach
import org.junit.jupiter.api.Test
import kotlin.test.assertContentEquals
import kotlin.test.assertEquals
import kotlin.test.assertNull
import kotlin.test.assertTrue

@OptIn(ExperimentalCoroutinesApi::class)
class BoardViewModelPageThumbnailsTest {
    private val testDispatcher = StandardTestDispatcher()

    @BeforeEach
    fun setUp() {
        Dispatchers.setMain(testDispatcher)
    }

    @AfterEach
    fun tearDown() {
        Dispatchers.resetMain()
    }

    @Test
    fun `loads cached page thumbnails on demand and ignores misses`() = runTest(testDispatcher) {
        val fakeThumbs = FakePageThumbnailProvider()
        val viewModel = createViewModel(this, fakeThumbs)
        advanceUntilIdle()
        val boardId = requireNotNull(viewModel.uiState.value.boardId)
        val firstPageId = viewModel.uiState.value.pages.first().id
        viewModel.onAddPage()
        advanceUntilIdle()
        val secondPageId = viewModel.uiState.value.pages[1].id
        val firstPng = byteArrayOf(1, 2, 3)
        fakeThumbs.setThumbnail(boardId, firstPageId, firstPng)

        // Never preloads thumbnails before the teacher opens the Pages sheet.
        assertEquals(0, fakeThumbs.calls.size)

        viewModel.onLoadPageThumbnails()
        advanceUntilIdle()
        assertEquals(listOf(boardId to firstPageId, boardId to secondPageId), fakeThumbs.calls)
        assertContentEquals(firstPng, viewModel.pageThumbnails.value[firstPageId])
        assertNull(viewModel.pageThumbnails.value[secondPageId])
    }

    @Test
    fun `falls back gracefully when thumbnail provider throws non-cancellation exception`() = runTest(testDispatcher) {
        val viewModel = createViewModel(this, PageThumbnailProvider { _, _ -> error("boom") })
        advanceUntilIdle()

        viewModel.onLoadPageThumbnails()
        advanceUntilIdle()
        assertTrue(viewModel.pageThumbnails.value.isEmpty())
    }

    private fun createViewModel(scope: TestScope, provider: PageThumbnailProvider): BoardViewModel {
        val repo = FakeBoardRepository()
        val settings = FakeSessionSettingsRepository()
        val teacher = FakeTeacherIdProvider()
        val ids = FakeIdGenerator()
        val clock = FakeClock()
        val dispatchers = FakeDispatcherProvider(scope.testScheduler)
        return BoardViewModel(
            savedStateHandle = SavedStateHandle(),
            openOrCreateBoard = OpenOrCreateBoardUseCase(repo, repo, ids, clock),
            addStroke = AddStrokeUseCase(repo, teacher, ids, clock),
            eraseStrokes = EraseStrokesUseCase(repo, teacher, ids, clock),
            addPage = AddPageUseCase(repo, repo, teacher, ids, clock),
            deletePage = DeletePageUseCase(repo, repo, teacher, ids, clock),
            undo = UndoUseCase(repo, repo, ids, dispatchers, clock),
            redo = RedoUseCase(repo, repo, ids, dispatchers, clock),
            observeBoardHistory = ObserveBoardHistoryUseCase(repo, dispatchers),
            sessionSettingsRepository = settings,
            dispatchers = dispatchers,
            pageThumbnailProvider = provider,
        )
    }
}
