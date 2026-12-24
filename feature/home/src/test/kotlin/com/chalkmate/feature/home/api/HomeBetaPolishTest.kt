package com.chalkmate.feature.home.api

import com.chalkmate.core.domain.api.BoardTemplate
import com.chalkmate.core.domain.api.CreateBoardFromTemplateUseCase
import com.chalkmate.core.domain.api.CreateBoardUseCase
import com.chalkmate.core.domain.api.DeleteBoardUseCase
import com.chalkmate.core.domain.api.DuplicateBoardUseCase
import com.chalkmate.core.domain.api.ObserveBoardSummariesUseCase
import com.chalkmate.core.domain.api.RenameBoardUseCase
import com.chalkmate.core.model.BoardId
import com.chalkmate.core.model.PageBackground
import com.chalkmate.core.testing.api.BetaPolishFixtures
import com.chalkmate.core.testing.api.FakeBoardRepository
import com.chalkmate.core.testing.api.FakeBoardThumbnailProvider
import com.chalkmate.core.testing.api.FakeBoardTitleFormatter
import com.chalkmate.core.testing.api.FakeClock
import com.chalkmate.core.testing.api.FakeDispatcherProvider
import com.chalkmate.core.testing.api.FakeIdGenerator
import com.chalkmate.core.testing.api.FakeTeacherIdProvider
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.TestCoroutineScheduler
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.runTest
import org.junit.jupiter.api.Test
import java.io.IOException
import kotlin.test.assertContentEquals
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue
import kotlin.time.Duration.Companion.seconds

@OptIn(ExperimentalCoroutinesApi::class)
class HomeBetaPolishTest {
    @Test
    fun `templates sheet opens, dismisses, and creates multi-page template board on page one`() = runTest {
        val h = Harness(testScheduler)
        val vm = h.createViewModel()
        advanceUntilIdle()

        vm.onOpenTemplatesSheet()
        assertTrue(vm.uiState.value.templatesSheetVisible)
        vm.onDismissTemplatesSheet()
        assertFalse(vm.uiState.value.templatesSheetVisible)

        vm.onOpenTemplatesSheet()
        vm.onTemplateSelected(BoardTemplate.RULED_LESSON)
        advanceUntilIdle()

        assertFalse(vm.uiState.value.templatesSheetVisible)
        assertFalse(vm.uiState.value.isCreatingBoard)
        val openEvent = assertNotNull(vm.uiState.value.openBoardEvent)
        val created = assertNotNull(h.repository.getBoard(openEvent.boardId))
        assertEquals("Ruled lesson", created.title)
        assertEquals(3, created.pages.size)
        assertEquals(created.pages.first().id, openEvent.pageId)
    }

    @Test
    fun `duplicate board clones source board, reports feedback, and handles missing board`() = runTest {
        val h = Harness(testScheduler)
        val vm = h.createViewModel()
        val sourceId = h.createNamedBoard("Optics Unit")
        advanceUntilIdle()

        vm.onDuplicateBoard(sourceId)
        advanceUntilIdle()
        assertEquals(HomeDuplicateFeedback.Succeeded("Optics Unit copy"), vm.uiState.value.duplicateFeedback)
        assertEquals(2, vm.uiState.value.items.size)
        vm.onDuplicateFeedbackDismissed()
        assertNull(vm.uiState.value.duplicateFeedback)

        vm.onDuplicateBoard(BoardId("b_missing"))
        advanceUntilIdle()
        assertEquals(HomeDuplicateFeedback.Failed, vm.uiState.value.duplicateFeedback)
    }

    @Test
    fun `thumbnails load lazily, deduplicate unchanged stamps, refresh on edit, and prune on delete`() = runTest {
        val h = Harness(testScheduler)
        val vm = h.createViewModel()
        val boardId = h.createNamedBoard("Geometry")
        val png = BetaPolishFixtures.sampleThumbnailPngBytes()
        h.thumbnailProvider.setThumbnail(boardId, png)
        advanceUntilIdle()

        assertTrue(h.thumbnailProvider.calls.isEmpty(), "Thumbnails must not load eagerly before visibility")

        vm.onThumbnailVisible(boardId)
        advanceUntilIdle()
        assertEquals(listOf(boardId), h.thumbnailProvider.calls)
        assertContentEquals(png, vm.uiState.value.thumbnailsByBoardId[boardId])

        // Re-visiting unchanged board does not hit disk again.
        vm.onThumbnailVisible(boardId)
        advanceUntilIdle()
        assertEquals(1, h.thumbnailProvider.calls.size)

        // Editing board advances lastChangedAt and allows refresh on next visibility.
        h.clock.advanceBy(5.seconds)
        RenameBoardUseCase(h.repository, h.repository, h.teacherIds, h.ids, h.clock)(boardId, "Geometry 2")
        advanceUntilIdle()
        h.thumbnailProvider.failNextWith(IOException("read error"))
        vm.onThumbnailVisible(boardId)
        advanceUntilIdle()
        assertEquals(2, h.thumbnailProvider.calls.size)
        assertNull(vm.uiState.value.thumbnailsByBoardId[boardId])

        // Deleting board prunes its cached thumbnail entry.
        h.thumbnailProvider.setThumbnail(boardId, png)
        h.clock.advanceBy(5.seconds)
        RenameBoardUseCase(h.repository, h.repository, h.teacherIds, h.ids, h.clock)(boardId, "Geometry 3")
        advanceUntilIdle()
        vm.onThumbnailVisible(boardId)
        advanceUntilIdle()
        assertNotNull(vm.uiState.value.thumbnailsByBoardId[boardId])

        DeleteBoardUseCase(h.repository)(boardId)
        advanceUntilIdle()
        assertFalse(boardId in vm.uiState.value.thumbnailsByBoardId)
    }

    @Test
    fun `thumbnail cancellation clears requested stamp so next visibility retries`() = runTest {
        val h = Harness(testScheduler)
        val vm = h.createViewModel()
        val boardId = h.createNamedBoard("History")
        val png = BetaPolishFixtures.sampleThumbnailPngBytes()
        h.thumbnailProvider.setThumbnail(boardId, png)
        advanceUntilIdle()

        h.thumbnailProvider.failNextWith(CancellationException("scrolled away"))
        vm.onThumbnailVisible(boardId)
        advanceUntilIdle()
        assertNull(vm.uiState.value.thumbnailsByBoardId[boardId])

        vm.onThumbnailVisible(boardId)
        advanceUntilIdle()
        assertContentEquals(png, vm.uiState.value.thumbnailsByBoardId[boardId])
    }

    private class Harness(scheduler: TestCoroutineScheduler) {
        val clock = FakeClock()
        val ids = FakeIdGenerator(clock)
        val teacherIds = FakeTeacherIdProvider(idGenerator = ids)
        val repository = FakeBoardRepository()
        val titleFormatter = FakeBoardTitleFormatter()
        val dispatchers = FakeDispatcherProvider(scheduler)
        val thumbnailProvider = FakeBoardThumbnailProvider()

        fun createViewModel(): HomeViewModel = HomeViewModel(
            observeBoardSummaries = ObserveBoardSummariesUseCase(repository),
            createBoard = CreateBoardUseCase(repository, titleFormatter, ids, clock),
            renameBoard = RenameBoardUseCase(repository, repository, teacherIds, ids, clock),
            deleteBoard = DeleteBoardUseCase(repository),
            boardTitleFormatter = titleFormatter,
            clock = clock,
            dispatchers = dispatchers,
            timestampFormatter = { _, _ -> true to "10:42" },
            createBoardFromTemplate = CreateBoardFromTemplateUseCase(repository, ids, clock),
            duplicateBoard = DuplicateBoardUseCase(repository, repository, ids, clock),
            thumbnailProvider = thumbnailProvider,
        )

        suspend fun createNamedBoard(title: String): BoardId {
            val board = CreateBoardUseCase(repository, titleFormatter, ids, clock).invoke(PageBackground.PLAIN)
            RenameBoardUseCase(repository, repository, teacherIds, ids, clock).invoke(board.id, title)
            return board.id
        }
    }
}
