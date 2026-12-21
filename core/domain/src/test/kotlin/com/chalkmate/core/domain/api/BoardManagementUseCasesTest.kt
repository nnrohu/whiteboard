package com.chalkmate.core.domain.api

import com.chalkmate.core.model.Author
import com.chalkmate.core.model.BoardId
import com.chalkmate.core.model.Bounds
import com.chalkmate.core.model.Brush
import com.chalkmate.core.model.BrushFamily
import com.chalkmate.core.model.CanvasOp
import com.chalkmate.core.model.ColorToken
import com.chalkmate.core.model.Element
import com.chalkmate.core.model.PageBackground
import com.chalkmate.core.model.StrokePoint
import com.chalkmate.core.model.SystemReason
import com.chalkmate.core.testing.api.FakeBoardRepository
import com.chalkmate.core.testing.api.FakeBoardTitleFormatter
import com.chalkmate.core.testing.api.FakeClock
import com.chalkmate.core.testing.api.FakeDispatcherProvider
import com.chalkmate.core.testing.api.FakeIdGenerator
import com.chalkmate.core.testing.api.FakeSessionSettingsRepository
import com.chalkmate.core.testing.api.FakeTeacherIdProvider
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.TestCoroutineScheduler
import kotlinx.coroutines.test.runTest
import org.junit.jupiter.api.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertFalse
import kotlin.test.assertIs
import kotlin.test.assertNull
import kotlin.test.assertTrue
import kotlin.time.Duration.Companion.seconds
import kotlin.time.Instant

class BoardManagementUseCasesTest {
    @Test
    fun `createBoard appends create_page 1_0 and set_board_title 1_2 in one ungrouped batch off undo stack`() =
        runTest {
            val h = Harness(testScheduler)
            val createdAt = Instant.parse("2026-12-21T10:42:00Z")
            h.clock.setNow(createdAt)

            val board = h.createBoard()
            val expectedTitle = h.titleFormatter.formatDefaultTitle(createdAt)
            assertEquals(expectedTitle, board.title)
            assertEquals(listOf(PageBackground.PLAIN), board.pages.map { it.background })
            assertEquals(1, h.repository.writeCount)

            val ops = h.repository.getOps(board.id)
            assertEquals(2, ops.size)
            val createPage = assertIs<CanvasOp.CreatePage>(ops[0])
            val setTitle = assertIs<CanvasOp.SetBoardTitle>(ops[1])
            assertEquals(Author.System(SystemReason.TEMPLATE), createPage.author)
            assertEquals(0, createPage.page.index)
            assertEquals(PageBackground.PLAIN, createPage.page.background)
            assertEquals(CanvasOp.SCHEMA_VERSION_1_0, createPage.schemaVersion)
            assertNull(createPage.groupId)
            assertEquals(Author.System(SystemReason.TEMPLATE), setTitle.author)
            assertEquals(expectedTitle, setTitle.title)
            assertEquals(CanvasOp.SCHEMA_VERSION_1_2, setTitle.schemaVersion)
            assertNull(setTitle.pageId)
            assertNull(setTitle.groupId)
            assertNull(setTitle.revertsOpId)
            assertEquals(createPage.createdAt, setTitle.createdAt)

            val snapshot = h.observeHistory(board.id).first()!!
            assertFalse(snapshot.canUndo)
            assertFalse(snapshot.canRedo)
            assertNull(h.undo(board.id))
            assertNull(h.redo(board.id))
        }

    @Test
    fun `renameBoard trims, validates code points, skips unchanged, and leaves undo redo untouched`() = runTest {
        val h = Harness(testScheduler)
        val board = h.createBoard()
        val pageId = board.pages.single().id
        val initialTitle = board.title!!
        h.addStroke(board.id, pageId, h.stroke())
        h.undo(board.id)
        val historyBefore = h.observeHistory(board.id).first()!!
        assertTrue(historyBefore.canRedo)

        val writesBeforeNoOp = h.repository.writeCount
        val teacherGenerationsBefore = h.teacherIds.generationCount
        assertNull(h.renameBoard(board.id, "  $initialTitle\t"))
        assertEquals(writesBeforeNoOp, h.repository.writeCount)
        assertEquals(teacherGenerationsBefore, h.teacherIds.generationCount)

        assertFailsWith<IllegalArgumentException> { h.renameBoard(board.id, "") }
        assertFailsWith<IllegalArgumentException> { h.renameBoard(board.id, "   \t\n  ") }
        assertFailsWith<IllegalArgumentException> { h.renameBoard(board.id, "a".repeat(81)) }
        assertFailsWith<IllegalArgumentException> { h.renameBoard(board.id, "Line 1\nLine 2") }
        assertFailsWith<IllegalArgumentException> { h.renameBoard(BoardId("b_missing"), "Algebra") }
        assertEquals(writesBeforeNoOp, h.repository.writeCount)

        val renamedOp = h.renameBoard(board.id, "  Fractions 101  ")!!
        val teacher = Author.Teacher(h.teacherIds.getOrCreateTeacherId())
        assertEquals(teacher, renamedOp.author)
        assertEquals("Fractions 101", renamedOp.title)
        assertEquals(CanvasOp.SCHEMA_VERSION_1_2, renamedOp.schemaVersion)
        assertEquals("Fractions 101", h.repository.getSummary(board.id)?.title)
        assertEquals("Fractions 101", h.repository.getBoard(board.id)?.title)

        val historyAfter = h.observeHistory(board.id).first()!!
        assertEquals(historyBefore.canUndo, historyAfter.canUndo)
        assertEquals(historyBefore.canRedo, historyAfter.canRedo)
        assertEquals(historyBefore.nextUndoGroup, historyAfter.nextUndoGroup)
        assertEquals(historyBefore.nextRedoGroup, historyAfter.nextRedoGroup)

        val eightyEmoji = "\uD83D\uDE00".repeat(CanvasOp.BOARD_TITLE_MAX_CODE_POINTS)
        assertEquals(CanvasOp.BOARD_TITLE_MAX_CODE_POINTS, eightyEmoji.codePointCount(0, eightyEmoji.length))
        val emojiOp = h.renameBoard(board.id, "  $eightyEmoji  ")!!
        assertEquals(eightyEmoji, emojiOp.title)
        assertEquals(eightyEmoji, h.repository.getSummary(board.id)?.title)
    }

    @Test
    fun `deleteBoard removes board and propagates deleter failures`() = runTest {
        val h = Harness(testScheduler)
        val board = h.createBoard()
        val failure = IllegalStateException("disk busy")

        h.repository.failNextDelete(failure)
        val thrown = assertFailsWith<IllegalStateException> { h.deleteBoard(board.id) }
        assertEquals("disk busy", thrown.message)
        assertEquals(listOf(board.id), h.observeSummaries().first().map { it.id })

        h.deleteBoard(board.id)
        assertEquals(emptyList(), h.observeSummaries().first())
        assertNull(h.repository.getBoard(board.id))
    }

    @Test
    fun `observeBoardSummaries emits newest-first and updates live after edits and renames`() = runTest {
        val h = Harness(testScheduler)
        assertEquals(emptyList(), h.observeSummaries().first())

        val first = h.createBoard()
        h.clock.advanceBy(10.seconds)
        val second = h.createBoard()
        assertEquals(listOf(second.id, first.id), h.observeSummaries().first().map { it.id })

        h.clock.advanceBy(10.seconds)
        h.renameBoard(first.id, "Geometry")
        val updated = h.observeSummaries().first()
        assertEquals(listOf(first.id, second.id), updated.map { it.id })
        assertEquals("Geometry", updated.first().title)
    }

    @Test
    fun `resolveStartDestination handles startOnHome, valid last board, stale last board, and first start`() = runTest {
        // Genuine first start creates exactly one titled board and opens page 0.
        val firstStart = Harness(testScheduler)
        val createdDest = assertIs<StartDestination.Board>(firstStart.resolveStartDestination())
        val firstBoards = firstStart.observeSummaries().first()
        assertEquals(1, firstBoards.size)
        assertEquals(firstBoards.single().id, createdDest.boardId)
        assertEquals(firstStart.repository.getBoard(createdDest.boardId)?.pages?.first()?.id, createdDest.pageId)
        assertEquals(
            firstStart.titleFormatter.formatDefaultTitle(firstStart.clock.now()),
            firstBoards.single().title,
        )

        // startOnHome = true always opens Home without creating a board.
        val onHome = Harness(
            testScheduler,
            settings = FakeSessionSettingsRepository(SessionSettings(startOnHome = true)),
        )
        assertEquals(StartDestination.Home, onHome.resolveStartDestination())
        assertEquals(emptyList(), onHome.observeSummaries().first())

        // Valid lastBoardId reopens that board on its saved page (including legacy lastPageId fallback).
        val h = Harness(testScheduler)
        val boardA = h.createBoard()
        val boardB = h.createBoard()
        val pageA0 = boardA.pages.single().id
        val pageA1 = h.ids.nextPageId()
        h.settings.updateSettings {
            it.copy(lastBoardId = boardA.id, lastPageId = pageA1, startOnHome = false)
        }
        assertEquals(StartDestination.Board(boardA.id, pageA1), h.resolveStartDestination())

        h.settings.updateSettings { it.withLastLocation(boardA.id, pageA0) }
        assertEquals(StartDestination.Board(boardA.id, pageA0), h.resolveStartDestination())

        // Stale lastBoardId while another board remains opens Home.
        h.deleteBoard(boardA.id)
        assertEquals(StartDestination.Home, h.resolveStartDestination())
        assertEquals(listOf(boardB.id), h.observeSummaries().first().map { it.id })
    }

    private class Harness(
        scheduler: TestCoroutineScheduler,
        val repository: FakeBoardRepository = FakeBoardRepository(),
        val settings: FakeSessionSettingsRepository = FakeSessionSettingsRepository(),
        val ids: FakeIdGenerator = FakeIdGenerator(),
        val clock: FakeClock = FakeClock(),
        val titleFormatter: FakeBoardTitleFormatter = FakeBoardTitleFormatter(),
        val teacherIds: FakeTeacherIdProvider = FakeTeacherIdProvider(idGenerator = ids),
    ) {
        val dispatchers = FakeDispatcherProvider(scheduler)
        val createBoard = CreateBoardUseCase(repository, titleFormatter, ids, clock)
        val renameBoard = RenameBoardUseCase(repository, repository, teacherIds, ids, clock)
        val deleteBoard = DeleteBoardUseCase(repository)
        val observeSummaries = ObserveBoardSummariesUseCase(repository)
        val resolveStartDestination = ResolveStartDestinationUseCase(repository, settings, createBoard)
        val addStroke = AddStrokeUseCase(repository, teacherIds, ids, clock)
        val undo = UndoUseCase(repository, repository, ids, dispatchers, clock)
        val redo = RedoUseCase(repository, repository, ids, dispatchers, clock)
        val observeHistory = ObserveBoardHistoryUseCase(repository, dispatchers)

        fun stroke(): Element.Stroke = Element.Stroke(
            id = ids.nextElementId(),
            bounds = Bounds(10.0, 20.0, 40.0, 15.0),
            brush = Brush(BrushFamily.PEN, PEN_SIZE, ColorToken("ink.default")),
            points = listOf(StrokePoint(10.0, 20.0, 0.5, 0L), StrokePoint(50.0, 35.0, 0.6, 8L)),
        )
    }

    private companion object {
        const val PEN_SIZE = 4.0
    }
}
