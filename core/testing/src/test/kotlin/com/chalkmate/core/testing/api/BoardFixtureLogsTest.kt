package com.chalkmate.core.testing.api

import com.chalkmate.core.model.Author
import com.chalkmate.core.model.CanvasOp
import com.chalkmate.core.model.CanvasOpJson
import com.chalkmate.core.model.SystemReason
import com.chalkmate.core.model.UndoRedoHistory
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.runTest
import org.junit.jupiter.api.Test
import java.util.Locale
import java.util.TimeZone
import kotlin.test.assertEquals
import kotlin.test.assertIs
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue
import kotlin.time.Instant

class BoardFixtureLogsTest {
    @Test
    fun `FakeBoardTitleFormatter is deterministic across locales and time zones`() {
        val instant = Instant.parse("2026-12-21T10:42:59.999Z")
        val previousLocale = Locale.getDefault()
        val previousTimeZone = TimeZone.getDefault()
        try {
            Locale.setDefault(Locale.JAPAN)
            TimeZone.setDefault(TimeZone.getTimeZone("Asia/Kolkata"))
            val title = FakeBoardTitleFormatter().formatDefaultTitle(instant)
            assertEquals("2026-12-21 10:42 UTC", title)
            CanvasOp.requireValidBoardTitle(title)
        } finally {
            Locale.setDefault(previousLocale)
            TimeZone.setDefault(previousTimeZone)
        }

        val custom = FakeBoardTitleFormatter { "Lesson ${it.epochSeconds}" }
        assertEquals("Lesson ${instant.epochSeconds}", custom.formatDefaultTitle(instant))
    }

    @Test
    fun `all named multi-board fixtures are deterministic, valid, and JSON round-trip`() = runTest {
        val named = BoardFixtureLogs.allMultiBoardNamed()
        assertEquals(setOf("titled_board", "renamed_board", "untitled_sprint2_board"), named.keys)

        named.forEach { (name, ops) ->
            assertEquals(ops, BoardFixtureLogs.allMultiBoardNamed()[name], "Deterministic: $name")
            val boardId = ops.first().boardId
            UndoRedoHistory.validateAppendAll(boardId, emptyList(), ops)
            assertEquals(ops, CanvasOpJson.decodeOps(CanvasOpJson.encodeOps(ops)), "JSON round-trip: $name")
            assertNotNull(FakeBoardRepository(ops).getBoard(boardId), "Reduces cleanly: $name")
        }
    }

    @Test
    fun `titled, renamed, and untitled Sprint 2 fixtures match ADR 0009 structure`() = runTest {
        val titled = BoardFixtureLogs.titledBoard()
        assertEquals(2, titled.size)
        val createOp = assertIs<CanvasOp.CreatePage>(titled[0])
        val titleOp = assertIs<CanvasOp.SetBoardTitle>(titled[1])
        assertEquals(CanvasOp.SCHEMA_VERSION_1_0, createOp.schemaVersion)
        assertEquals(CanvasOp.SCHEMA_VERSION_1_2, titleOp.schemaVersion)
        assertEquals(Author.System(SystemReason.TEMPLATE), createOp.author)
        assertEquals(Author.System(SystemReason.TEMPLATE), titleOp.author)
        assertEquals(titleOp.title, FakeBoardRepository(titled).getSummary(createOp.boardId)?.title)

        val renamed = BoardFixtureLogs.renamedBoard()
        val renamedBoardId = renamed.first().boardId
        val beforeRename = UndoRedoHistory.rebuild(renamedBoardId, renamed.take(3))
        val afterRename = UndoRedoHistory.rebuild(renamedBoardId, renamed.take(4))
        assertEquals(beforeRename.undoGroups, afterRename.undoGroups)
        assertEquals(beforeRename.redoGroups, afterRename.redoGroups)
        assertEquals(BoardFixtureLogs.RENAMED_BOARD_TITLE, afterRename.board.title)
        val renamedBoard = FakeBoardRepository(renamed).getBoard(renamedBoardId)
        assertEquals(BoardFixtureLogs.RENAMED_BOARD_TITLE, renamedBoard?.title)
        assertEquals(2, renamedBoard?.pages?.single()?.elements?.size)

        val untitled = BoardFixtureLogs.untitledSprint2Board()
        assertTrue(untitled.none { it is CanvasOp.SetBoardTitle })
        assertTrue(untitled.any { it.schemaVersion == CanvasOp.SCHEMA_VERSION_1_1 && it.groupId != null })
        val untitledRepo = FakeBoardRepository(untitled)
        assertNull(untitledRepo.getBoard(untitled.first().boardId)?.title)
        assertNull(untitledRepo.getSummary(untitled.first().boardId)?.title)
    }

    @Test
    fun `fifty-board benchmark fixture has distinct IDs, valid op logs, and newest-first summaries`() = runTest {
        val boards = BoardFixtureLogs.fiftyBoardsTwentyStrokesEach()
        assertEquals(BoardFixtureLogs.HOME_BENCHMARK_BOARD_COUNT, boards.size)
        assertEquals(boards, BoardFixtureLogs.fiftyBoardsTwentyStrokesEach())

        val boardIds = HashSet<String>()
        val pageIds = HashSet<String>()
        val opIds = HashSet<String>()
        val elementIds = HashSet<String>()
        val repo = FakeBoardRepository()

        boards.forEach { ops ->
            val boardId = ops.first().boardId
            assertEquals(BoardFixtureLogs.HOME_BENCHMARK_STROKES_PER_BOARD + 2, ops.size)
            assertIs<CanvasOp.CreatePage>(ops[0])
            assertIs<CanvasOp.SetBoardTitle>(ops[1])
            assertEquals(BoardFixtureLogs.HOME_BENCHMARK_STROKES_PER_BOARD, ops.drop(2).size)
            assertTrue(ops.drop(2).all { it is CanvasOp.AddElement })
            UndoRedoHistory.validateAppendAll(boardId, emptyList(), ops)
            assertTrue(boardIds.add(boardId.value))
            assertTrue(pageIds.add(checkNotNull(ops[0].pageId).value))
            ops.forEach { op ->
                assertTrue(opIds.add(op.opId.value))
                if (op is CanvasOp.AddElement) assertTrue(elementIds.add(op.element.id.value))
            }
            repo.seedOps(ops)
        }

        val summaries = repo.observeSummaries().first()
        assertEquals(BoardFixtureLogs.HOME_BENCHMARK_BOARD_COUNT, summaries.size)
        assertEquals(
            summaries.sortedWith(compareByDescending { it.lastChangedAt }),
            summaries,
        )
    }
}
