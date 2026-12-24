package com.chalkmate.feature.home.api

import com.chalkmate.core.domain.api.BoardSortOrder
import com.chalkmate.core.domain.api.CreateBoardUseCase
import com.chalkmate.core.domain.api.DeleteBoardUseCase
import com.chalkmate.core.domain.api.ImportBoardBackupUseCase
import com.chalkmate.core.domain.api.ImportedBoardResult
import com.chalkmate.core.domain.api.ObserveBoardSummariesUseCase
import com.chalkmate.core.domain.api.RenameBoardUseCase
import com.chalkmate.core.model.BoardId
import com.chalkmate.core.model.CanvasOp
import com.chalkmate.core.model.PageBackground
import com.chalkmate.core.model.PageSpec
import com.chalkmate.core.testing.api.FakeBoardBackupImporter
import com.chalkmate.core.testing.api.FakeBoardRepository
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
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertTrue

@OptIn(ExperimentalCoroutinesApi::class)
class HomePowerToolsTest {
    @Test
    fun `search filters case-insensitively and clear restores full list`() = runTest {
        val h = Harness(testScheduler)
        val vm = h.createViewModel()
        val algebra = h.createNamedBoard("Algebra Notes", extraPages = 2)
        val physics = h.createNamedBoard("Physics Lab", extraPages = 0)
        advanceUntilIdle()

        assertEquals(2, vm.uiState.value.visibleItems.size)
        assertFalse(vm.uiState.value.isEmptySearch)

        vm.onSearchQueryChanged("  ALGEBRA ")
        assertEquals(listOf(algebra), vm.uiState.value.visibleItems.map { it.id })
        assertFalse(vm.uiState.value.isEmptySearch)

        vm.onSearchQueryChanged("chemistry")
        assertTrue(vm.uiState.value.visibleItems.isEmpty())
        assertTrue(vm.uiState.value.isEmptySearch)

        vm.onClearSearch()
        assertEquals("", vm.uiState.value.searchQuery)
        assertEquals(setOf(algebra, physics), vm.uiState.value.visibleItems.map { it.id }.toSet())
    }

    @Test
    fun `sort order switches between recently edited title ascending and most pages`() = runTest {
        val h = Harness(testScheduler)
        val vm = h.createViewModel()
        val zebra = h.createNamedBoard("Zebra", extraPages = 4)
        val alpha = h.createNamedBoard("alpha", extraPages = 1)
        val middle = h.createNamedBoard("Middle", extraPages = 2)
        advanceUntilIdle()

        val recentOrder = vm.uiState.value.visibleItems.map { it.id }
        assertEquals(BoardSortOrder.RECENTLY_EDITED, vm.uiState.value.sortOrder)
        assertEquals(3, recentOrder.size)

        vm.onSortOrderSelected(BoardSortOrder.TITLE_ASC)
        assertEquals(listOf(alpha, middle, zebra), vm.uiState.value.visibleItems.map { it.id })

        vm.onSortOrderSelected(BoardSortOrder.MOST_PAGES)
        assertEquals(listOf(zebra, middle, alpha), vm.uiState.value.visibleItems.map { it.id })

        vm.onSortOrderSelected(BoardSortOrder.RECENTLY_EDITED)
        assertEquals(recentOrder, vm.uiState.value.visibleItems.map { it.id })
    }

    @Test
    fun `backup import emits success failure and handles cancellation`() = runTest {
        val h = Harness(testScheduler)
        val vm = h.createViewModel()
        advanceUntilIdle()

        h.backupImporter.succeedNextWith(
            ImportedBoardResult(
                boardId = BoardId("b_imp01"),
                title = "Geometry Review",
                pageCount = 2,
                opCount = 5,
                assetCount = 1,
            ),
        )
        vm.onBackupUriPicked("content://doc/backup.chalkmate")
        advanceUntilIdle()
        assertEquals(listOf("content://doc/backup.chalkmate"), h.backupImporter.calls)
        assertFalse(vm.uiState.value.isImportingBackup)
        assertEquals(HomeImportFeedback.Succeeded("Geometry Review"), vm.uiState.value.importFeedback)

        vm.onImportFeedbackDismissed()
        assertNull(vm.uiState.value.importFeedback)

        h.backupImporter.failNextWith(IOException("Corrupt archive"))
        vm.onBackupUriPicked("content://doc/bad.chalkmate")
        advanceUntilIdle()
        assertEquals(HomeImportFeedback.Failed, vm.uiState.value.importFeedback)

        vm.onImportFeedbackDismissed()
        h.backupImporter.failNextWith(CancellationException("cancelled"))
        vm.onBackupUriPicked("content://doc/cancel.chalkmate")
        advanceUntilIdle()
        assertFalse(vm.uiState.value.isImportingBackup)
        assertNull(vm.uiState.value.importFeedback)
    }

    private class Harness(scheduler: TestCoroutineScheduler) {
        val clock = FakeClock()
        val ids = FakeIdGenerator(clock)
        val teacherIds = FakeTeacherIdProvider(idGenerator = ids)
        val repository = FakeBoardRepository()
        val titleFormatter = FakeBoardTitleFormatter()
        val dispatchers = FakeDispatcherProvider(scheduler)
        val backupImporter = FakeBoardBackupImporter()

        fun createViewModel(): HomeViewModel = HomeViewModel(
            observeBoardSummaries = ObserveBoardSummariesUseCase(repository),
            createBoard = CreateBoardUseCase(repository, titleFormatter, ids, clock),
            renameBoard = RenameBoardUseCase(repository, repository, teacherIds, ids, clock),
            deleteBoard = DeleteBoardUseCase(repository),
            boardTitleFormatter = titleFormatter,
            clock = clock,
            dispatchers = dispatchers,
            timestampFormatter = { _, _ -> true to "10:42" },
            importBoardBackup = ImportBoardBackupUseCase(backupImporter),
        )

        suspend fun createNamedBoard(title: String, extraPages: Int): BoardId {
            val board = CreateBoardUseCase(repository, titleFormatter, ids, clock).invoke(PageBackground.PLAIN)
            RenameBoardUseCase(repository, repository, teacherIds, ids, clock).invoke(board.id, title)
            repeat(extraPages) { idx ->
                repository.append(
                    CanvasOp.CreatePage(
                        opId = ids.nextOpId(),
                        boardId = board.id,
                        pageId = ids.nextPageId(),
                        author = com.chalkmate.core.model.Author.Teacher(teacherIds.getOrCreateTeacherId()),
                        page = PageSpec(index = idx + 1, background = PageBackground.PLAIN),
                        createdAt = clock.now(),
                    ),
                )
            }
            return board.id
        }
    }
}
