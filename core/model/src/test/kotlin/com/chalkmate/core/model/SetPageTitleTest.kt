package com.chalkmate.core.model

import org.junit.jupiter.api.Test
import kotlin.random.Random
import kotlin.test.assertEquals
import kotlin.test.assertFails
import kotlin.test.assertFailsWith
import kotlin.test.assertFalse
import kotlin.test.assertIs
import kotlin.test.assertNull
import kotlin.test.assertTrue
import kotlin.time.Duration.Companion.seconds
import kotlin.time.Instant

class SetPageTitleTest {
    private val boardId = BoardId("b_pt1")
    private val pageId = PageId("p_pt1")
    private val teacher = Author.Teacher(UserId("u_teacher"))
    private val system = Author.System(SystemReason.TEMPLATE)
    private val baseTime = Instant.parse("2026-12-23T09:00:00Z")
    private val ids = UlidGenerator(FixedClock(baseTime), Random(42))

    @Test
    fun `json round-trip sets title, supports 80 emoji code points, and explicitly encodes null`() {
        val emoji80 = "\uD83D\uDCD0".repeat(CanvasOp.BOARD_TITLE_MAX_CODE_POINTS)
        assertEquals(CanvasOp.BOARD_TITLE_MAX_CODE_POINTS, emoji80.codePointCount(0, emoji80.length))

        val setOp = setTitle("Warm-up", offsetSeconds = 0)
        assertEquals("1.4", setOp.schemaVersion)
        assertNull(setOp.groupId)
        val setEncoded = CanvasOpJson.encodeOp(setOp)
        assertTrue(""""schemaVersion":"1.4"""" in setEncoded)
        assertTrue(""""type":"set_page_title"""" in setEncoded)
        assertTrue(""""title":"Warm-up"""" in setEncoded)
        assertFalse(""""groupId"""" in setEncoded)
        assertFalse(""""revertsOpId"""" in setEncoded)
        assertEquals(setOp, CanvasOpJson.decodeOp(setEncoded))

        val emojiOp = setTitle(emoji80, offsetSeconds = 1)
        assertEquals(emojiOp, CanvasOpJson.decodeOp(CanvasOpJson.encodeOp(emojiOp)))

        val clearOp = setTitle(null, offsetSeconds = 2)
        val clearEncoded = CanvasOpJson.encodeOp(clearOp)
        assertTrue(""""title":null""" in clearEncoded, "Expected explicit null title in $clearEncoded")
        assertEquals(clearOp, CanvasOpJson.decodeOp(clearEncoded))
        assertEquals(listOf(setOp, clearOp), CanvasOpJson.decodeOps(CanvasOpJson.encodeOps(listOf(setOp, clearOp))))
    }

    @Test
    fun `rejects invalid titles, versions, missing title, groupId, null revertsOpId, and unknown keys`() {
        listOf(
            "",
            "   ",
            " Leading",
            "Trailing ",
            "Line 1\nLine 2",
            "Tab\tHere",
            "Null\u0000Char",
            "LineSep\u2028Char",
            "ParaSep\u2029Char",
            "a".repeat(CanvasOp.BOARD_TITLE_MAX_CODE_POINTS + 1),
            "\uD83D\uDCD0".repeat(CanvasOp.BOARD_TITLE_MAX_CODE_POINTS + 1),
        ).forEach { badTitle ->
            assertFailsWith<IllegalArgumentException>("Expected rejection for title='$badTitle'") {
                setTitle(badTitle, offsetSeconds = 0)
            }
        }

        listOf("1.0", "1.1", "1.2", "1.3", "2.0").forEach { badVersion ->
            assertFailsWith<IllegalArgumentException>("Expected rejection for version=$badVersion") {
                CanvasOp.SetPageTitle(
                    opId = ids.nextOpId(),
                    boardId = boardId,
                    pageId = pageId,
                    author = teacher,
                    title = "Valid",
                    createdAt = baseTime,
                    schemaVersion = badVersion,
                )
            }
        }

        val validJson = CanvasOpJson.encodeOp(setTitle("Warm-up", offsetSeconds = 0))
        val withoutTitle = validJson.replace(""""title":"Warm-up",""", "")
        val withGroup =
            validJson.replace(""""title":"Warm-up"""", """"title":"Warm-up","groupId":"${ids.nextGroupId().value}"""")
        val withNullRevert = validJson.replace(""""title":"Warm-up"""", """"title":"Warm-up","revertsOpId":null""")
        val withUnknown = validJson.replace(""""title":"Warm-up"""", """"title":"Warm-up","extra":1""")
        listOf(withoutTitle, withGroup, withNullRevert, withUnknown).forEach { badJson ->
            assertFails("Expected decode failure for $badJson") { CanvasOpJson.decodeOp(badJson) }
        }
    }

    @Test
    fun `reducer updates or clears only page title and rejects missing or removed pages`() {
        val stroke = sampleStroke(ids.nextElementId())
        val create = createPage(background = PageBackground.RULED, title = "Initial")
        val addStroke = CanvasOp.AddElement(ids.nextOpId(), boardId, pageId, teacher, stroke, baseTime + 1.seconds)
        val rename = setTitle("Lesson 1", offsetSeconds = 2)
        val renamedBoard = BoardReducer.reduce(boardId, listOf(create, addStroke, rename))
        val renamedPage = renamedBoard.pages.single()
        assertEquals("Lesson 1", renamedPage.title)
        assertEquals(PageBackground.RULED, renamedPage.background)
        assertEquals(listOf(stroke), renamedPage.elements)

        val clearedBoard = BoardReducer.reduce(boardId, listOf(create, addStroke, rename, setTitle(null, 3)))
        assertNull(clearedBoard.pages.single().title)
        assertEquals(PageBackground.RULED, clearedBoard.pages.single().background)

        assertFailsWith<IllegalArgumentException> {
            BoardReducer.reduce(boardId, listOf(setTitle("Orphan", offsetSeconds = 1)))
        }
        val remove = CanvasOp.RemovePage(ids.nextOpId(), boardId, pageId, teacher, baseTime + 4.seconds)
        assertFailsWith<IllegalArgumentException> {
            BoardReducer.reduce(boardId, listOf(create, remove, setTitle("Gone", offsetSeconds = 5)))
        }
    }

    @Test
    fun `undo and redo restore and reapply title and null, and preserve updated title on page delete undo`() {
        val create = createPage(background = PageBackground.PLAIN, title = null)
        val rename = setTitle("Warm-up", offsetSeconds = 1)
        val afterRename = UndoRedoHistory.rebuild(boardId, listOf(create, rename))
        assertEquals("Warm-up", afterRename.board.pages.single().title)
        assertTrue(afterRename.canUndo)

        val undoToNull = assertIs<CanvasOp.SetPageTitle>(
            afterRename.nextUndoGroup!!.toCanvasOps(
                groupId = null,
                nextOpId = ids::nextOpId,
                createdAt = baseTime + 2.seconds,
            ).single(),
        )
        assertNull(undoToNull.title)
        assertEquals(rename.opId, undoToNull.revertsOpId)

        val afterUndo = UndoRedoHistory.rebuild(boardId, listOf(create, rename, undoToNull))
        assertNull(afterUndo.board.pages.single().title)
        assertTrue(afterUndo.canRedo)

        val redoToTitle = assertIs<CanvasOp.SetPageTitle>(
            afterUndo.nextRedoGroup!!.toCanvasOps(
                groupId = null,
                nextOpId = ids::nextOpId,
                createdAt = baseTime + 3.seconds,
            ).single(),
        )
        assertEquals("Warm-up", redoToTitle.title)
        assertEquals(undoToNull.opId, redoToTitle.revertsOpId)

        val afterRedo = UndoRedoHistory.rebuild(boardId, listOf(create, rename, undoToNull, redoToTitle))
        assertEquals("Warm-up", afterRedo.board.pages.single().title)

        val wrongUndo = CanvasOp.SetPageTitle(
            opId = ids.nextOpId(),
            boardId = boardId,
            pageId = pageId,
            author = teacher,
            title = "Different",
            createdAt = baseTime + 4.seconds,
            revertsOpId = redoToTitle.opId,
        )
        assertFailsWith<IllegalArgumentException> {
            UndoRedoHistory.validateAppend(boardId, listOf(create, rename, undoToNull, redoToTitle), wrongUndo)
        }

        val removePage = CanvasOp.RemovePage(ids.nextOpId(), boardId, pageId, teacher, baseTime + 5.seconds)
        val afterRemove = UndoRedoHistory.rebuild(boardId, listOf(create, rename, removePage))
        val undoRemove = afterRemove.nextUndoGroup!!.toCanvasOps(
            groupId = null,
            nextOpId = ids::nextOpId,
            createdAt = baseTime + 6.seconds,
        ).single()
        val restored = UndoRedoHistory.rebuild(boardId, listOf(create, rename, removePage, undoRemove))
        assertEquals("Warm-up", restored.board.pages.single().title)
    }

    private fun createPage(background: PageBackground, title: String? = null) = CanvasOp.CreatePage(
        opId = ids.nextOpId(),
        boardId = boardId,
        pageId = pageId,
        author = system,
        page = PageSpec(index = 0, background = background, title = title),
        createdAt = baseTime,
    )

    private fun setTitle(title: String?, offsetSeconds: Long) = CanvasOp.SetPageTitle(
        opId = ids.nextOpId(),
        boardId = boardId,
        pageId = pageId,
        author = teacher,
        title = title,
        createdAt = baseTime + offsetSeconds.seconds,
    )

    private fun sampleStroke(id: ElementId) = Element.Stroke(
        id = id,
        bounds = Bounds(x = 10.0, y = 10.0, w = 40.0, h = 20.0),
        brush = Brush(family = BrushFamily.PEN, size = 4.0, color = ColorToken("ink.default")),
        points = listOf(StrokePoint(x = 10.0, y = 10.0, p = 0.5, t = 0L)),
    )

    private class FixedClock(private val instant: Instant) : kotlin.time.Clock {
        override fun now(): Instant = instant
    }
}
