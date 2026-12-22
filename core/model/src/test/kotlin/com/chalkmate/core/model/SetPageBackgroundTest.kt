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

class SetPageBackgroundTest {
    private val boardId = BoardId("b_bg1")
    private val pageId = PageId("p_bg1")
    private val teacher = Author.Teacher(UserId("u_teacher"))
    private val system = Author.System(SystemReason.TEMPLATE)
    private val baseTime = Instant.parse("2026-12-22T18:05:00Z")
    private val ids = UlidGenerator(FixedClock(baseTime), Random(11))

    @Test
    fun `json round-trip encodes schemaVersion 1_3 and rejects wrong versions or groupId`() {
        val op = CanvasOp.SetPageBackground(
            opId = ids.nextOpId(),
            boardId = boardId,
            pageId = pageId,
            author = teacher,
            background = PageBackground.RULED,
            createdAt = baseTime,
        )
        assertEquals("1.3", op.schemaVersion)
        assertNull(op.groupId)
        val encoded = CanvasOpJson.encodeOp(op)
        assertTrue(""""schemaVersion":"1.3"""" in encoded)
        assertTrue(""""type":"set_page_background"""" in encoded)
        assertTrue(""""background":"ruled"""" in encoded)
        assertFalse(""""groupId"""" in encoded)
        assertEquals(op, CanvasOpJson.decodeOp(encoded))

        listOf("1.0", "1.1", "1.2", "2.0").forEach { badVersion ->
            assertFailsWith<IllegalArgumentException> {
                CanvasOp.SetPageBackground(
                    opId = ids.nextOpId(),
                    boardId = boardId,
                    pageId = pageId,
                    author = teacher,
                    background = PageBackground.GRID,
                    createdAt = baseTime,
                    schemaVersion = badVersion,
                )
            }
        }
        val withGroupJson = encoded.replace(
            """"background":"ruled"""",
            """"background":"ruled","groupId":"${ids.nextGroupId().value}"""",
        )
        assertFails { CanvasOpJson.decodeOp(withGroupJson) }
    }

    @Test
    fun `reducer updates only page background and rejects missing or removed pages`() {
        val stroke = sampleStroke(ids.nextElementId())
        val create = createPage(background = PageBackground.PLAIN, title = "Algebra")
        val addStroke = CanvasOp.AddElement(ids.nextOpId(), boardId, pageId, teacher, stroke, baseTime + 1.seconds)
        val setGrid = setBackground(PageBackground.GRID, offsetSeconds = 2)
        val board = BoardReducer.reduce(boardId, listOf(create, addStroke, setGrid))

        val page = board.pages.single()
        assertEquals(pageId, page.id)
        assertEquals(PageBackground.GRID, page.background)
        assertEquals("Algebra", page.title)
        assertEquals(listOf(stroke), page.elements)

        assertFailsWith<IllegalArgumentException> {
            BoardReducer.reduce(boardId, listOf(setBackground(PageBackground.DOTS, offsetSeconds = 1)))
        }
        val removed = CanvasOp.RemovePage(ids.nextOpId(), boardId, pageId, teacher, baseTime + 3.seconds)
        assertFailsWith<IllegalArgumentException> {
            BoardReducer.reduce(boardId, listOf(create, removed, setBackground(PageBackground.DOTS, offsetSeconds = 4)))
        }
    }

    @Test
    fun `undo and redo revert and reapply page background and preserve updated background on page delete undo`() {
        val create = createPage(background = PageBackground.PLAIN, title = "Notes")
        val toRuled = setBackground(PageBackground.RULED, offsetSeconds = 1)
        val historyAfterRuled = UndoRedoHistory.rebuild(boardId, listOf(create, toRuled))
        assertEquals(PageBackground.RULED, historyAfterRuled.board.pages.single().background)
        assertTrue(historyAfterRuled.canUndo)

        val undoToPlain = assertIs<CanvasOp.SetPageBackground>(
            historyAfterRuled.nextUndoGroup!!.toCanvasOps(
                groupId = null,
                nextOpId = ids::nextOpId,
                createdAt = baseTime + 2.seconds,
            ).single(),
        )
        assertEquals(PageBackground.PLAIN, undoToPlain.background)
        assertEquals(toRuled.opId, undoToPlain.revertsOpId)

        val afterUndo = UndoRedoHistory.rebuild(boardId, listOf(create, toRuled, undoToPlain))
        assertEquals(PageBackground.PLAIN, afterUndo.board.pages.single().background)
        assertTrue(afterUndo.canRedo)

        val redoToRuled = assertIs<CanvasOp.SetPageBackground>(
            afterUndo.nextRedoGroup!!.toCanvasOps(
                groupId = null,
                nextOpId = ids::nextOpId,
                createdAt = baseTime + 3.seconds,
            ).single(),
        )
        assertEquals(PageBackground.RULED, redoToRuled.background)
        assertEquals(undoToPlain.opId, redoToRuled.revertsOpId)

        val afterRedo = UndoRedoHistory.rebuild(boardId, listOf(create, toRuled, undoToPlain, redoToRuled))
        assertEquals(PageBackground.RULED, afterRedo.board.pages.single().background)

        // Wrong inverse background must be rejected.
        val wrongUndo = CanvasOp.SetPageBackground(
            opId = ids.nextOpId(),
            boardId = boardId,
            pageId = pageId,
            author = teacher,
            background = PageBackground.DOTS,
            createdAt = baseTime + 4.seconds,
            revertsOpId = redoToRuled.opId,
        )
        assertFailsWith<IllegalArgumentException> {
            UndoRedoHistory.validateAppend(boardId, listOf(create, toRuled, undoToPlain, redoToRuled), wrongUndo)
        }

        // Deleting an empty page after changing its background and undoing restores RULED, not PLAIN.
        val removePage = CanvasOp.RemovePage(ids.nextOpId(), boardId, pageId, teacher, baseTime + 5.seconds)
        val afterRemove = UndoRedoHistory.rebuild(boardId, listOf(create, toRuled, removePage))
        assertTrue(afterRemove.board.pages.isEmpty())
        val undoRemove = afterRemove.nextUndoGroup!!.toCanvasOps(
            groupId = null,
            nextOpId = ids::nextOpId,
            createdAt = baseTime + 6.seconds,
        ).single()
        val restored = UndoRedoHistory.rebuild(boardId, listOf(create, toRuled, removePage, undoRemove))
        assertEquals(PageBackground.RULED, restored.board.pages.single().background)
    }

    private fun createPage(background: PageBackground, title: String? = null) = CanvasOp.CreatePage(
        opId = ids.nextOpId(),
        boardId = boardId,
        pageId = pageId,
        author = system,
        page = PageSpec(index = 0, background = background, title = title),
        createdAt = baseTime,
    )

    private fun setBackground(background: PageBackground, offsetSeconds: Long) = CanvasOp.SetPageBackground(
        opId = ids.nextOpId(),
        boardId = boardId,
        pageId = pageId,
        author = teacher,
        background = background,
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
