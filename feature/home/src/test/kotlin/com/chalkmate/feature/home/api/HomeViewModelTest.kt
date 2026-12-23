package com.chalkmate.feature.home.api

import com.chalkmate.core.domain.api.CreateBoardUseCase
import com.chalkmate.core.domain.api.DeleteBoardUseCase
import com.chalkmate.core.domain.api.ObserveBoardSummariesUseCase
import com.chalkmate.core.domain.api.RenameBoardUseCase
import com.chalkmate.core.domain.api.SessionSettings
import com.chalkmate.core.domain.api.SessionSettingsRepository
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
import com.chalkmate.core.model.StrokePoint
import com.chalkmate.core.model.SystemReason
import com.chalkmate.core.testing.api.BoardFixtureLogs
import com.chalkmate.core.testing.api.FakeBoardRepository
import com.chalkmate.core.testing.api.FakeBoardTitleFormatter
import com.chalkmate.core.testing.api.FakeClock
import com.chalkmate.core.testing.api.FakeDispatcherProvider
import com.chalkmate.core.testing.api.FakeIdGenerator
import com.chalkmate.core.testing.api.FakeSessionSettingsRepository
import com.chalkmate.core.testing.api.FakeTeacherIdProvider
import com.chalkmate.feature.home.internal.HomeEditedTimestampFormatter
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.TestCoroutineScheduler
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.runTest
import org.junit.jupiter.api.Test
import java.time.ZoneOffset
import java.util.Locale
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue
import kotlin.time.Duration.Companion.days
import kotlin.time.Duration.Companion.hours
import kotlin.time.Duration.Companion.minutes

@OptIn(ExperimentalCoroutinesApi::class)
class HomeViewModelTest {
    @Test
    fun `new board creates titled board and emits open event`() = runTest {
        val h = Harness(testScheduler)
        val vm = h.createViewModel()
        advanceUntilIdle()

        assertTrue(vm.uiState.value.isLoaded)
        assertTrue(vm.uiState.value.items.isEmpty())

        vm.onNewBoardClick()
        advanceUntilIdle()

        val event = assertNotNull(vm.uiState.value.openBoardEvent)
        val board = assertNotNull(h.repository.getBoard(event.boardId))
        assertEquals(event.pageId, board.pages.single().id)
        assertEquals(2, h.repository.getOps(board.id).size)
        assertEquals(1, vm.uiState.value.items.size)
        assertEquals(board.title, vm.uiState.value.items.single().title)

        vm.onOpenBoardEventConsumed()
        assertNull(vm.uiState.value.openBoardEvent)
    }

    @Test
    fun `new board uses default page background from session settings`() = runTest {
        val h = Harness(testScheduler)
        val settingsRepo = FakeSessionSettingsRepository(
            SessionSettings(defaultPageBackground = PageBackground.RULED),
        )
        val vm = h.createViewModel(sessionSettingsRepository = settingsRepo)
        advanceUntilIdle()

        vm.onNewBoardClick()
        advanceUntilIdle()

        val event = assertNotNull(vm.uiState.value.openBoardEvent)
        val board = assertNotNull(h.repository.getBoard(event.boardId))
        assertEquals(PageBackground.RULED, board.pages.single().background)
        val createPageOp = h.repository.getOps(board.id).filterIsInstance<CanvasOp.CreatePage>().single()
        assertEquals(PageBackground.RULED, createPageOp.page.background)
    }

    @Test
    fun `rename trims, rejects blank, cuts over 80 code points, preserves 80 emoji, and skips unchanged`() = runTest {
        val h = Harness(testScheduler)
        val board = h.createBoard()()
        val vm = h.createViewModel()
        advanceUntilIdle()

        vm.onOpenRename(board.id)
        vm.onRenameInputChanged("   ")
        assertFalse(assertNotNull(vm.uiState.value.renameDialog).canSave)
        val opsBeforeBlank = h.repository.getOps(board.id).size
        vm.onConfirmRename()
        advanceUntilIdle()
        assertEquals(opsBeforeBlank, h.repository.getOps(board.id).size)

        // 81 emoji -> truncated to exactly 80 code points (160 UTF-16 units) without splitting surrogate pair.
        val eightyOneEmoji = "\uD83D\uDE00".repeat(81)
        vm.onRenameInputChanged(eightyOneEmoji)
        val truncatedDraft = assertNotNull(vm.uiState.value.renameDialog).draftTitle
        assertEquals(CanvasOp.BOARD_TITLE_MAX_CODE_POINTS, truncatedDraft.codePointCount(0, truncatedDraft.length))
        assertEquals(160, truncatedDraft.length)

        // Cancel writes nothing.
        vm.onDismissRename()
        assertNull(vm.uiState.value.renameDialog)
        assertEquals(board.id, vm.uiState.value.focusReturnBoardId)
        assertEquals(opsBeforeBlank, h.repository.getOps(board.id).size)

        // Trim surrounding spaces and write once.
        vm.onOpenRename(board.id)
        vm.onRenameInputChanged("  Algebra Period 3  ")
        vm.onConfirmRename()
        advanceUntilIdle()
        assertNull(vm.uiState.value.renameDialog)
        assertEquals("Algebra Period 3", vm.uiState.value.items.single().title)
        val opsAfterRename = h.repository.getOps(board.id).size

        // Unchanged after trim -> no write.
        vm.onOpenRename(board.id)
        vm.onRenameInputChanged("  Algebra Period 3 ")
        vm.onConfirmRename()
        advanceUntilIdle()
        assertEquals(opsAfterRename, h.repository.getOps(board.id).size)
    }

    @Test
    fun `delete removes board and surfaces failure without losing board`() = runTest {
        val h = Harness(testScheduler)
        val board = h.createBoard()()
        val vm = h.createViewModel()
        advanceUntilIdle()

        h.repository.failNextDelete(IllegalStateException("disk full"))
        vm.onOpenDelete(board.id)
        vm.onConfirmDelete()
        advanceUntilIdle()

        assertTrue(vm.uiState.value.lastActionFailed)
        assertEquals(1, vm.uiState.value.items.size)
        vm.onErrorDismissed()
        assertFalse(vm.uiState.value.lastActionFailed)

        vm.onOpenDelete(board.id)
        vm.onConfirmDelete()
        advanceUntilIdle()

        assertTrue(vm.uiState.value.items.isEmpty())
        assertNull(h.repository.getSummary(board.id))
    }

    @Test
    fun `list updates live on strokes and page additions and formats untitled board without writes`() = runTest {
        val h = Harness(testScheduler)
        val untitledOps = BoardFixtureLogs.untitledSprint2Board()
        val untitledId = untitledOps.first().boardId
        h.repository.seedOps(untitledOps)
        h.clock.advanceBy(1.hours)
        val titled = h.createBoard()()

        val vm = h.createViewModel()
        advanceUntilIdle()

        assertEquals(listOf(titled.id, untitledId), vm.uiState.value.items.map { it.id })
        val expectedFallback = h.titleFormatter.formatDefaultTitle(untitledOps.first().createdAt)
        assertEquals(expectedFallback, vm.uiState.value.items.last().title)
        assertEquals(0, h.repository.fullReadCount)
        assertEquals(untitledOps.size, h.repository.getOps(untitledId).size)
        val readsBeforeUpdates = h.repository.fullReadCount

        // Adding a stroke to the older board moves it to the top and keeps read count unchanged.
        h.clock.advanceBy(2.hours)
        val untitledPage = untitledOps.filterIsInstance<CanvasOp.CreatePage>().first().pageId
        h.appendStroke(untitledId, untitledPage)
        advanceUntilIdle()

        assertEquals(listOf(untitledId, titled.id), vm.uiState.value.items.map { it.id })
        assertEquals(readsBeforeUpdates, h.repository.fullReadCount)

        // Adding a page updates the page count.
        h.appendPage(untitledId, index = 1)
        advanceUntilIdle()
        assertEquals(2, vm.uiState.value.items.first().pageCount)
    }

    @Test
    fun `edited timestamp formatter distinguishes today from earlier dates`() {
        val formatter = HomeEditedTimestampFormatter(
            localeProvider = { Locale.UK },
            zoneIdProvider = { ZoneOffset.UTC },
        )
        val now = FakeClock.DEFAULT_INSTANT + 2.hours + 15.minutes
        val todayStamp = formatter.format(now - 30.minutes, now)
        assertTrue(todayStamp.isToday)
        assertEquals("10:45", todayStamp.formattedWhen)

        val olderStamp = formatter.format(now - 4.days, now)
        assertFalse(olderStamp.isToday)
        assertEquals("14 Dec", olderStamp.formattedWhen)
    }

    private class Harness(scheduler: TestCoroutineScheduler) {
        val clock = FakeClock()
        val ids = FakeIdGenerator(clock)
        val teacherIds = FakeTeacherIdProvider(idGenerator = ids)
        val repository = FakeBoardRepository()
        val titleFormatter = FakeBoardTitleFormatter()
        val dispatchers = FakeDispatcherProvider(scheduler)

        fun createBoard() = CreateBoardUseCase(repository, titleFormatter, ids, clock)

        fun createViewModel(sessionSettingsRepository: SessionSettingsRepository? = null): HomeViewModel =
            HomeViewModel(
                observeBoardSummaries = ObserveBoardSummariesUseCase(repository),
                createBoard = createBoard(),
                renameBoard = RenameBoardUseCase(repository, repository, teacherIds, ids, clock),
                deleteBoard = DeleteBoardUseCase(repository),
                boardTitleFormatter = titleFormatter,
                clock = clock,
                dispatchers = dispatchers,
                timestampFormatter = { _, _ -> true to "10:42" },
                sessionSettingsRepository = sessionSettingsRepository,
            )

        suspend fun appendStroke(boardId: BoardId, pageId: PageId) {
            val stroke = Element.Stroke(
                id = ids.nextElementId(),
                bounds = Bounds(0.0, 0.0, 10.0, 10.0),
                brush = Brush(BrushFamily.PEN, 4.0, ColorToken("ink.default")),
                points = listOf(StrokePoint(0.0, 0.0, 0.5, 0L), StrokePoint(10.0, 10.0, 0.5, 16L)),
            )
            repository.append(
                CanvasOp.AddElement(
                    opId = ids.nextOpId(),
                    boardId = boardId,
                    pageId = pageId,
                    author = Author.Teacher(teacherIds.getOrCreateTeacherId()),
                    element = stroke,
                    createdAt = clock.now(),
                ),
            )
            repository.observeSummaries().first()
        }

        suspend fun appendPage(boardId: BoardId, index: Int) {
            repository.append(
                CanvasOp.CreatePage(
                    opId = ids.nextOpId(),
                    boardId = boardId,
                    pageId = ids.nextPageId(),
                    author = Author.Teacher(teacherIds.getOrCreateTeacherId()),
                    page = PageSpec(index = index, background = PageBackground.PLAIN),
                    createdAt = clock.now(),
                ),
            )
        }
    }
}
