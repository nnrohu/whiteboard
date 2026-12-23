package com.chalkmate.core.model

import org.junit.jupiter.api.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertFalse
import kotlin.test.assertIs
import kotlin.test.assertTrue
import kotlin.time.Instant

class ReorderElementsTest {
    private val boardId = BoardId("b_zorder")
    private val teacher = Author.Teacher(UserId("u_7"))
    private val otherTeacher = Author.Teacher(UserId("u_8"))
    private val system = Author.System(SystemReason.TEMPLATE)
    private val p1 = PageId("p_1")
    private val e1 = ElementId("e_1")
    private val e2 = ElementId("e_2")
    private val e3 = ElementId("e_3")
    private val t0 = Instant.parse("2026-12-24T09:00:00Z")

    private fun opId(suffix: String): OpId = OpId("01J9ZQ4X7M2K8B3N5P6R7S8$suffix")

    private fun textElement(id: ElementId, label: String): Element.Text = Element.Text(
        id = id,
        bounds = Bounds(10.0, 20.0, 120.0, 40.0),
        text = label,
        style = TextStyle(TextFont.PRINT, ColorToken("ink.default"), 36.0),
    )

    private fun baseThreeElementOps(): List<CanvasOp> = listOf(
        CanvasOp.CreatePage(opId("Z01"), boardId, p1, system, PageSpec(0, PageBackground.PLAIN), t0),
        CanvasOp.AddElement(opId("Z02"), boardId, p1, teacher, textElement(e1, "One"), t0),
        CanvasOp.AddElement(opId("Z03"), boardId, p1, teacher, textElement(e2, "Two"), t0),
        CanvasOp.AddElement(opId("Z04"), boardId, p1, teacher, textElement(e3, "Three"), t0),
    )

    @Test
    fun `reorder_elements enforces version, minimum count, uniqueness, and exact permutation`() {
        assertFailsWith<IllegalArgumentException> {
            CanvasOp.ReorderElements(opId("Z10"), boardId, p1, teacher, listOf(e1), t0)
        }
        assertFailsWith<IllegalArgumentException> {
            CanvasOp.ReorderElements(opId("Z11"), boardId, p1, teacher, listOf(e1, e1), t0)
        }
        assertFailsWith<IllegalArgumentException> {
            CanvasOp.ReorderElements(opId("Z12"), boardId, p1, teacher, listOf(e2, e1), t0, schemaVersion = "1.5")
        }

        val base = baseThreeElementOps()
        val missingElement = CanvasOp.ReorderElements(opId("Z13"), boardId, p1, teacher, listOf(e2, e1), t0)
        assertFailsWith<IllegalArgumentException> { UndoRedoHistory.validateAppend(boardId, base, missingElement) }

        val unknownElement = CanvasOp.ReorderElements(
            opId("Z14"),
            boardId,
            p1,
            teacher,
            listOf(e1, e2, ElementId("e_9")),
            t0,
        )
        assertFailsWith<IllegalArgumentException> { UndoRedoHistory.validateAppend(boardId, base, unknownElement) }

        val missingPage = CanvasOp.ReorderElements(
            opId("Z15"),
            boardId,
            PageId("p_9"),
            teacher,
            listOf(e1, e2),
            t0,
        )
        assertFailsWith<IllegalArgumentException> { UndoRedoHistory.validateAppend(boardId, base, missingPage) }
    }

    @Test
    fun `reorder_elements updates z-order preserving element fields and supports undo and redo`() {
        val base = baseThreeElementOps()
        val reorder = CanvasOp.ReorderElements(opId("Z20"), boardId, p1, teacher, listOf(e3, e1, e2), t0)
        val afterReorder = UndoRedoHistory.rebuild(boardId, base + reorder)

        assertEquals(listOf(e3, e1, e2), afterReorder.board.pages.single().elements.map(Element::id))
        assertEquals("Three", assertIs<Element.Text>(afterReorder.board.pages.single().elements[0]).text)

        val undoOp = assertIs<CanvasOp.ReorderElements>(
            afterReorder.nextUndoGroup!!.toCanvasOps(null, { opId("Z21") }, t0).single(),
        )
        assertEquals(listOf(e1, e2, e3), undoOp.elementIds)
        assertEquals(reorder.opId, undoOp.revertsOpId)
        assertEquals(CanvasOp.SCHEMA_VERSION_1_6, undoOp.schemaVersion)
        assertEquals(undoOp, CanvasOpJson.decodeOp(CanvasOpJson.encodeOp(undoOp)))

        val afterUndo = UndoRedoHistory.rebuild(boardId, base + reorder + undoOp)
        assertEquals(listOf(e1, e2, e3), afterUndo.board.pages.single().elements.map(Element::id))
        assertTrue(afterUndo.canRedo)

        val redoOp = assertIs<CanvasOp.ReorderElements>(
            afterUndo.nextRedoGroup!!.toCanvasOps(null, { opId("Z22") }, t0).single(),
        )
        assertEquals(listOf(e3, e1, e2), redoOp.elementIds)
        assertEquals(undoOp.opId, redoOp.revertsOpId)

        val afterRedo = UndoRedoHistory.rebuild(boardId, base + reorder + undoOp + redoOp)
        assertEquals(listOf(e3, e1, e2), afterRedo.board.pages.single().elements.map(Element::id))
        assertFalse(afterRedo.canRedo)
    }

    @Test
    fun `reorder_elements rejects mismatched inverse, wrong author, removed element, and clears redo stack`() {
        val base = baseThreeElementOps()
        val reorder = CanvasOp.ReorderElements(opId("Z30"), boardId, p1, teacher, listOf(e2, e3, e1), t0)
        val wrongInverse = CanvasOp.ReorderElements(
            opId("Z31"),
            boardId,
            p1,
            teacher,
            listOf(e3, e2, e1),
            t0,
            revertsOpId = reorder.opId,
        )
        assertFailsWith<IllegalArgumentException> {
            UndoRedoHistory.validateAppend(boardId, base + reorder, wrongInverse)
        }

        val wrongAuthor = CanvasOp.ReorderElements(
            opId("Z32"),
            boardId,
            p1,
            otherTeacher,
            listOf(e1, e2, e3),
            t0,
            revertsOpId = reorder.opId,
        )
        assertFailsWith<IllegalArgumentException> {
            UndoRedoHistory.validateAppend(boardId, base + reorder, wrongAuthor)
        }

        val removeMid = CanvasOp.RemoveElement(opId("Z33"), boardId, p1, teacher, e2, t0)
        val reorderRemaining = CanvasOp.ReorderElements(opId("Z34"), boardId, p1, teacher, listOf(e3, e1), t0)
        val afterRemoveAndReorder = UndoRedoHistory.rebuild(boardId, base + removeMid + reorderRemaining)
        assertEquals(listOf(e3, e1), afterRemoveAndReorder.board.pages.single().elements.map(Element::id))

        val undoOp = CanvasOp.ReorderElements(
            opId("Z35"),
            boardId,
            p1,
            teacher,
            listOf(e1, e2, e3),
            t0,
            revertsOpId = reorder.opId,
        )
        val branch = CanvasOp.ReorderElements(opId("Z36"), boardId, p1, teacher, listOf(e3, e2, e1), t0)
        val afterBranch = UndoRedoHistory.rebuild(boardId, base + reorder + undoOp + branch)
        assertFalse(afterBranch.canRedo)
        assertEquals(listOf(e3, e2, e1), afterBranch.board.pages.single().elements.map(Element::id))
    }

    @Test
    fun `width preset enums expose approved page-unit widths`() {
        assertEquals(listOf(2.5, 4.5, 9.0), PenWidthPreset.entries.map(PenWidthPreset::widthPageUnits))
        assertEquals(
            listOf(16.0, 28.0, 44.0),
            HighlighterWidthPreset.entries.map(HighlighterWidthPreset::widthPageUnits),
        )
    }
}
