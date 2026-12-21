package com.chalkmate.core.model

import com.chalkmate.core.testing.api.FakeClock
import com.chalkmate.core.testing.api.FakeIdGenerator
import com.chalkmate.core.testing.api.FixtureBoards
import com.chalkmate.core.testing.api.GroupFixtureLogs
import org.junit.jupiter.api.Test
import kotlin.random.Random
import kotlin.test.assertEquals
import kotlin.test.assertFails
import kotlin.test.assertFailsWith
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertTrue
import kotlin.time.Duration.Companion.milliseconds
import kotlin.time.Instant

class SetBoardTitleTest {
    @Test
    fun `validates board title in Unicode code points and rejects disallowed characters`() {
        val fx = TitleFixture()
        val emoji80 = "\uD83D\uDCD0".repeat(CanvasOp.BOARD_TITLE_MAX_CODE_POINTS)
        assertEquals(160, emoji80.length)
        assertEquals(CanvasOp.BOARD_TITLE_MAX_CODE_POINTS, emoji80.codePointCount(0, emoji80.length))

        listOf(
            "A",
            "Class 7B, Photosynthesis",
            "a".repeat(CanvasOp.BOARD_TITLE_MAX_CODE_POINTS),
            emoji80,
        ).forEach { validTitle ->
            val op = fx.setTitle(validTitle)
            assertEquals(validTitle, op.title)
            assertEquals(CanvasOp.SCHEMA_VERSION_1_2, op.schemaVersion)
            assertNull(op.pageId)
            assertNull(op.groupId)
            assertNull(op.revertsOpId)
        }

        val invalidTitles = listOf(
            "",
            "   ",
            " Leading",
            "Trailing ",
            "\u00A0LeadingNbsp",
            "TrailingNbsp\u00A0",
            "a".repeat(CanvasOp.BOARD_TITLE_MAX_CODE_POINTS + 1),
            "\uD83D\uDCD0".repeat(CanvasOp.BOARD_TITLE_MAX_CODE_POINTS + 1),
            "Line 1\nLine 2",
            "Line 1\rLine 2",
            "Col 1\tCol 2",
            "Null\u0000Char",
            "Ctrl\u001FChar",
            "Del\u007FChar",
            "LineSep\u2028Char",
            "ParaSep\u2029Char",
        )
        invalidTitles.forEach { badTitle ->
            assertFailsWith<IllegalArgumentException>("Expected rejection for ${badTitle.encodeToDebug()}") {
                fx.setTitle(badTitle)
            }
        }
    }

    @Test
    fun `enforces schemaVersion 1_2 and rejects pageId, groupId, and revertsOpId on decode`() {
        val fx = TitleFixture()
        val op = fx.setTitle("Algebra II")
        val encoded = CanvasOpJson.encodeOp(op)
        assertTrue(""""schemaVersion":"1.2"""" in encoded)
        assertTrue(""""type":"set_board_title"""" in encoded)
        assertFalse(""""pageId"""" in encoded)
        assertFalse(""""groupId"""" in encoded)
        assertFalse(""""revertsOpId"""" in encoded)
        assertEquals(op, CanvasOpJson.decodeOp(encoded))

        listOf(CanvasOp.SCHEMA_VERSION_1_0, CanvasOp.SCHEMA_VERSION_1_1, "2.0").forEach { badVersion ->
            assertFailsWith<IllegalArgumentException>("Expected set_board_title to reject $badVersion") {
                fx.setTitle("Algebra II", schemaVersion = badVersion)
            }
        }
        assertFailsWith<IllegalArgumentException> {
            CanvasOp.CreatePage(
                fx.ids.nextOpId(),
                fx.boardId,
                fx.page0,
                fx.system,
                PageSpec(0, PageBackground.PLAIN),
                fx.tick(),
                schemaVersion = CanvasOp.SCHEMA_VERSION_1_2,
            )
        }

        val withPageId = encoded.dropLast(1) + ""","pageId":"${fx.page0.value}"}"""
        val withGroupId = encoded.dropLast(1) + ""","groupId":"${fx.ids.nextGroupId().value}"}"""
        val withRevertsOpId = encoded.dropLast(1) + ""","revertsOpId":"${fx.ids.nextOpId().value}"}"""
        listOf(withPageId, withGroupId, withRevertsOpId).forEach { badJson ->
            assertFails("Expected decode failure for $badJson") { CanvasOpJson.decodeOp(badJson) }
        }
    }

    @Test
    fun `reducer keeps latest title, stays null without one, and rejects duplicate opId or wrong boardId`() {
        val fx = TitleFixture()
        val firstTitle = fx.setTitle("21 Dec, 10:42", author = fx.system)
        val createPage = fx.createPage(fx.page0, author = fx.system)
        val secondTitle = fx.setTitle("Photosynthesis")
        val board = BoardReducer.reduce(fx.boardId, listOf(firstTitle, createPage, secondTitle))
        assertEquals("Photosynthesis", board.title)
        assertEquals(listOf(fx.page0), board.pages.map { it.id })
        assertEquals(board, CanvasOpJson.decodeBoard(CanvasOpJson.encodeBoard(board)))

        val untitled = BoardReducer.reduce(fx.boardId, listOf(createPage))
        assertNull(untitled.title)
        assertFalse(""""title"""" in CanvasOpJson.encodeBoard(untitled))
        assertEquals(untitled, CanvasOpJson.decodeBoard(CanvasOpJson.encodeBoard(untitled)))

        val session = BoardReducer.Session(fx.boardId)
        session.apply(firstTitle)
        assertFailsWith<IllegalArgumentException> { session.apply(firstTitle) }
        assertFailsWith<IllegalArgumentException> {
            CanvasOp.SetBoardTitle(
                fx.ids.nextOpId(),
                fx.ids.nextBoardId(),
                fx.teacher,
                "Other board",
                fx.tick(),
            ).also(session::apply)
        }
        assertEquals("21 Dec, 10:42", session.snapshot().title)
    }

    @Test
    fun `undo and redo history with renames in the middle matches history without them`() {
        val fx = TitleFixture()
        val strokeA = fx.stroke("ink.default")
        val strokeB = fx.stroke("ink.blue")
        val create = fx.createPage(fx.page0, author = fx.system)
        val addA = fx.addStroke(fx.page0, strokeA)
        val addB = fx.addStroke(fx.page0, strokeB)
        val baseBeforeUndo = listOf(create, addA, addB)
        val undoB = UndoRedoHistory.rebuild(fx.boardId, baseBeforeUndo)
            .nextUndo!!
            .toCanvasOp(fx.ids.nextOpId(), fx.tick())

        val withoutRenames = baseBeforeUndo + undoB
        val expected = UndoRedoHistory.rebuild(fx.boardId, withoutRenames)

        val renameInit = fx.setTitle("21 Dec, 10:42", author = fx.system)
        val renameMid = fx.setTitle("Class 7B")
        val renameAfterUndo = fx.setTitle("Class 7B, Review")
        val withRenames = listOf(create, renameInit, addA, renameMid, addB, undoB, renameAfterUndo)
        val actual = UndoRedoHistory.rebuild(fx.boardId, withRenames)

        assertEquals(expected.undoGroups, actual.undoGroups)
        assertEquals(expected.redoGroups, actual.redoGroups)
        assertEquals(expected.canUndo, actual.canUndo)
        assertEquals(expected.canRedo, actual.canRedo)
        assertTrue(actual.canUndo && actual.canRedo)
        assertEquals("Class 7B, Review", actual.board.title)
        assertEquals(BoardReducer.reduce(fx.boardId, withRenames), actual.board)
    }

    @Test
    fun `validateAppendAll allows new-board batch and rejects rename breaking group adjacency`() {
        val fx = TitleFixture()
        val newBoardBatch = listOf(
            fx.createPage(fx.page0, author = fx.system),
            fx.setTitle("21 Dec, 10:42", author = fx.system),
        )
        UndoRedoHistory.validateAppendAll(fx.boardId, emptyList(), newBoardBatch)

        val groupId = fx.ids.nextGroupId()
        val brokenGroup = listOf(
            fx.addStroke(fx.page0, fx.stroke("ink.default"), groupId),
            fx.setTitle("Split"),
            fx.addStroke(fx.page0, fx.stroke("ink.red"), groupId),
        )
        val batchError = assertFailsWith<IllegalArgumentException> {
            UndoRedoHistory.validateAppendAll(fx.boardId, newBoardBatch, brokenGroup)
        }
        assertTrue(batchError.message.orEmpty().contains("Reused groupId"))
        val rebuildError = assertFailsWith<IllegalArgumentException> {
            UndoRedoHistory.rebuild(fx.boardId, newBoardBatch + brokenGroup)
        }
        assertTrue(rebuildError.message.orEmpty().contains("Reused groupId"))

        // Rename after an undo validates cleanly and preserves redoGroups.
        val addA = fx.addStroke(fx.page0, fx.stroke("ink.green"))
        val undoA = UndoRedoHistory.rebuild(fx.boardId, newBoardBatch + addA)
            .nextUndo!!
            .toCanvasOp(fx.ids.nextOpId(), fx.tick())
        val afterUndo = newBoardBatch + addA + undoA
        val renameAfterUndo = fx.setTitle("Renamed after undo")
        UndoRedoHistory.validateAppendAll(fx.boardId, afterUndo, listOf(renameAfterUndo))
        assertEquals(
            UndoRedoHistory.rebuild(fx.boardId, afterUndo).redoGroups,
            UndoRedoHistory.rebuild(fx.boardId, afterUndo + renameAfterUndo).redoGroups,
        )

        assertFailsWith<IllegalArgumentException> {
            UndoRedoHistory.validateAppendAll(
                fx.boardId,
                afterUndo,
                listOf(
                    CanvasOp.SetBoardTitle(
                        fx.ids.nextOpId(),
                        fx.ids.nextBoardId(),
                        fx.teacher,
                        "Wrong board",
                        fx.tick(),
                    ),
                ),
            )
        }
    }

    @Test
    fun `sprint 1 and sprint 2 fixture boards decode and replay unchanged with null title`() {
        val allBoards = FixtureBoards.allNamed() + GroupFixtureLogs.allValidNamed()
        allBoards.forEach { (name, ops) ->
            val decoded = CanvasOpJson.decodeOps(CanvasOpJson.encodeOps(ops))
            assertEquals(ops, decoded, "Round-trip mismatch for $name")
            val boardId = decoded.first().boardId
            val reduced = BoardReducer.reduce(boardId, decoded)
            assertNull(reduced.title, "Expected null title for pre-1.2 fixture $name")
            assertEquals(reduced, UndoRedoHistory.rebuild(boardId, decoded).board, "History mismatch for $name")
        }
    }

    private fun String.encodeToDebug(): String = buildString {
        append('"')
        for (ch in this@encodeToDebug) {
            if (ch.code < 0x20 || ch.code >= 0x7F) {
                append("\\u%04x".format(ch.code))
            } else {
                append(ch)
            }
        }
        append('"')
    }

    private class TitleFixture {
        private val clock = FakeClock()
        val ids = FakeIdGenerator(clock, Random(SEED))
        val boardId = ids.nextBoardId()
        val page0 = ids.nextPageId()
        val teacher = Author.Teacher(ids.nextUserId())
        val system = Author.System(SystemReason.TEMPLATE)

        fun tick(): Instant = clock.now().also { clock.advanceBy(1.milliseconds) }

        fun createPage(pageId: PageId, author: Author) =
            CanvasOp.CreatePage(ids.nextOpId(), boardId, pageId, author, PageSpec(0, PageBackground.PLAIN), tick())

        fun setTitle(title: String, author: Author = teacher, schemaVersion: String = CanvasOp.SCHEMA_VERSION_1_2) =
            CanvasOp.SetBoardTitle(ids.nextOpId(), boardId, author, title, tick(), schemaVersion)

        fun addStroke(pageId: PageId, stroke: Element.Stroke, groupId: GroupId? = null) =
            CanvasOp.AddElement(ids.nextOpId(), boardId, pageId, teacher, stroke, tick(), groupId = groupId)

        fun stroke(token: String) = Element.Stroke(
            ids.nextElementId(),
            Bounds(10.0, 20.0, 40.0, 12.0),
            Brush(BrushFamily.PEN, 4.0, ColorToken(token)),
            listOf(StrokePoint(12.0, 24.0, 0.5, 0L)),
        )
    }

    private companion object {
        const val SEED = 909L
    }
}
