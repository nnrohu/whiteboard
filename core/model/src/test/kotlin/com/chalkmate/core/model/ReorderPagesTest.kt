package com.chalkmate.core.model

import org.junit.jupiter.api.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertFalse
import kotlin.test.assertIs
import kotlin.test.assertTrue
import kotlin.time.Instant

class ReorderPagesTest {
    private val boardId = BoardId("b_reorder")
    private val teacher = Author.Teacher(UserId("u_7"))
    private val otherTeacher = Author.Teacher(UserId("u_8"))
    private val system = Author.System(SystemReason.TEMPLATE)
    private val p1 = PageId("p_1")
    private val p2 = PageId("p_2")
    private val p3 = PageId("p_3")
    private val t0 = Instant.parse("2026-12-23T12:00:00Z")

    private fun opId(suffix: String): OpId = OpId("01J9ZQ4X7M2K8B3N5P6R7S8$suffix")

    private fun baseThreePageOps(): List<CanvasOp> = listOf(
        CanvasOp.CreatePage(opId("T01"), boardId, p1, system, PageSpec(0, PageBackground.PLAIN, "One"), t0),
        CanvasOp.CreatePage(opId("T02"), boardId, p2, system, PageSpec(1, PageBackground.RULED, "Two"), t0),
        CanvasOp.CreatePage(opId("T03"), boardId, p3, system, PageSpec(2, PageBackground.GRID, "Three"), t0),
        CanvasOp.AddElement(
            opId = opId("T04"),
            boardId = boardId,
            pageId = p2,
            author = teacher,
            element = Element.Text(
                id = ElementId("e_keep"),
                bounds = Bounds(10.0, 20.0, 120.0, 40.0),
                text = "Keep me",
                style = TextStyle(TextFont.PRINT, ColorToken("ink.default"), 36.0),
            ),
            createdAt = t0,
        ),
    )

    @Test
    fun `reorder_pages enforces schema version, minimum count, uniqueness, and exact permutation`() {
        assertFailsWith<IllegalArgumentException> {
            CanvasOp.ReorderPages(opId("T10"), boardId, teacher, listOf(p1), t0)
        }
        assertFailsWith<IllegalArgumentException> {
            CanvasOp.ReorderPages(opId("T11"), boardId, teacher, listOf(p1, p1), t0)
        }
        assertFailsWith<IllegalArgumentException> {
            CanvasOp.ReorderPages(opId("T12"), boardId, teacher, listOf(p2, p1), t0, schemaVersion = "1.4")
        }

        val base = baseThreePageOps()
        val missingPage = CanvasOp.ReorderPages(opId("T13"), boardId, teacher, listOf(p2, p1), t0)
        assertFailsWith<IllegalArgumentException> { UndoRedoHistory.validateAppend(boardId, base, missingPage) }

        val unknownPage = CanvasOp.ReorderPages(opId("T14"), boardId, teacher, listOf(p1, p2, PageId("p_9")), t0)
        assertFailsWith<IllegalArgumentException> { UndoRedoHistory.validateAppend(boardId, base, unknownPage) }
    }

    @Test
    fun `reorder_pages updates order preserving page metadata and supports single-step undo and redo`() {
        val base = baseThreePageOps()
        val reorder = CanvasOp.ReorderPages(opId("T20"), boardId, teacher, listOf(p3, p1, p2), t0)
        val afterReorder = UndoRedoHistory.rebuild(boardId, base + reorder)

        assertEquals(listOf(p3, p1, p2), afterReorder.board.pages.map(Page::id))
        assertEquals(PageBackground.GRID, afterReorder.board.pages[0].background)
        assertEquals("Three", afterReorder.board.pages[0].title)
        assertEquals(1, afterReorder.board.pages[2].elements.size)

        val undoOp = assertIs<CanvasOp.ReorderPages>(
            afterReorder.nextUndoGroup!!.toCanvasOps(null, { opId("T21") }, t0).single(),
        )
        assertEquals(listOf(p1, p2, p3), undoOp.pageIds)
        assertEquals(reorder.opId, undoOp.revertsOpId)
        assertEquals(CanvasOp.SCHEMA_VERSION_1_5, undoOp.schemaVersion)
        val roundTripped = CanvasOpJson.decodeOp(CanvasOpJson.encodeOp(undoOp))
        assertEquals(undoOp, roundTripped)

        val afterUndo = UndoRedoHistory.rebuild(boardId, base + reorder + undoOp)
        assertEquals(listOf(p1, p2, p3), afterUndo.board.pages.map(Page::id))
        assertTrue(afterUndo.canRedo)

        val redoOp = assertIs<CanvasOp.ReorderPages>(
            afterUndo.nextRedoGroup!!.toCanvasOps(null, { opId("T22") }, t0).single(),
        )
        assertEquals(listOf(p3, p1, p2), redoOp.pageIds)
        assertEquals(undoOp.opId, redoOp.revertsOpId)

        val afterRedo = UndoRedoHistory.rebuild(boardId, base + reorder + undoOp + redoOp)
        assertEquals(listOf(p3, p1, p2), afterRedo.board.pages.map(Page::id))
        assertFalse(afterRedo.canRedo)
    }

    @Test
    fun `reorder_pages rejects mismatched inverse, wrong teacher author, and clears redo stack`() {
        val base = baseThreePageOps()
        val reorder = CanvasOp.ReorderPages(opId("T30"), boardId, teacher, listOf(p2, p3, p1), t0)
        val wrongInverse = CanvasOp.ReorderPages(
            opId("T31"),
            boardId,
            teacher,
            listOf(p3, p2, p1),
            t0,
            revertsOpId = reorder.opId,
        )
        assertFailsWith<IllegalArgumentException> {
            UndoRedoHistory.validateAppend(boardId, base + reorder, wrongInverse)
        }

        val wrongAuthor = CanvasOp.ReorderPages(
            opId("T32"),
            boardId,
            otherTeacher,
            listOf(p1, p2, p3),
            t0,
            revertsOpId = reorder.opId,
        )
        assertFailsWith<IllegalArgumentException> {
            UndoRedoHistory.validateAppend(boardId, base + reorder, wrongAuthor)
        }

        val undoOp = CanvasOp.ReorderPages(
            opId("T33"),
            boardId,
            teacher,
            listOf(p1, p2, p3),
            t0,
            revertsOpId = reorder.opId,
        )
        val anotherReorder = CanvasOp.ReorderPages(opId("T34"), boardId, teacher, listOf(p3, p2, p1), t0)
        val afterBranch = UndoRedoHistory.rebuild(boardId, base + reorder + undoOp + anotherReorder)
        assertFalse(afterBranch.canRedo)
        assertEquals(listOf(p3, p2, p1), afterBranch.board.pages.map(Page::id))

        val systemRevert = CanvasOp.ReorderPages(
            opId("T35"),
            boardId,
            system,
            listOf(p1, p2, p3),
            t0,
            revertsOpId = reorder.opId,
        )
        assertFailsWith<IllegalArgumentException> {
            UndoRedoHistory.validateAppend(boardId, base + reorder, systemRevert)
        }
    }
}
