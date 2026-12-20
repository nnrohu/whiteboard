package com.chalkmate.core.testing.api

import com.chalkmate.core.domain.api.InvalidCanvasOpException
import com.chalkmate.core.model.Author
import com.chalkmate.core.model.BoardId
import com.chalkmate.core.model.BoardReducer
import com.chalkmate.core.model.Bounds
import com.chalkmate.core.model.Brush
import com.chalkmate.core.model.BrushFamily
import com.chalkmate.core.model.CanvasOp
import com.chalkmate.core.model.ColorToken
import com.chalkmate.core.model.Element
import com.chalkmate.core.model.ElementChanges
import com.chalkmate.core.model.ElementId
import com.chalkmate.core.model.OpId
import com.chalkmate.core.model.PageBackground
import com.chalkmate.core.model.PageId
import com.chalkmate.core.model.PageSpec
import com.chalkmate.core.model.StrokePoint
import com.chalkmate.core.model.SystemReason
import com.chalkmate.core.model.UserId
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.runTest
import org.junit.jupiter.api.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertNull
import kotlin.time.Instant

class FakeBoardRepositoryTest {
    private val boardId = BoardId("b_1")
    private val page1 = PageId("p_1")
    private val page2 = PageId("p_2")
    private val teacher = Author.Teacher(UserId("u_1"))
    private val system = Author.System(SystemReason.TEMPLATE)
    private val timestamp = Instant.parse("2026-12-18T09:00:00Z")

    @Test
    fun `append updates op log and projects pages, updates, and stacking order per ADR 0006`() = runTest {
        val repo = FakeBoardRepository()
        assertNull(repo.getBoard(boardId))
        assertEquals(emptyList(), repo.observeOps(boardId).first())

        val createPage1 = createPageOp(1, page1, 0, system)
        val strokeA = stroke(ElementId("e_a"), "ink.default")
        val strokeB = stroke(ElementId("e_b"), "highlight.yellow")
        val addA = addOp(2, strokeA)
        val addB = addOp(3, strokeB)
        val eraseA = CanvasOp.RemoveElement(opId(4), boardId, page1, teacher, strokeA.id, timestamp)
        val undoEraseA = addOp(5, strokeA, revertsOpId = eraseA.opId)
        val insertPage2AfterPage1 = createPageOp(6, page2, 1, teacher)
        val removePage2 = CanvasOp.RemovePage(opId(7), boardId, page2, teacher, timestamp, insertPage2AfterPage1.opId)
        val undoRemovePage2 = createPageOp(8, page2, 1, teacher).copy(revertsOpId = removePage2.opId)
        val recolorB = CanvasOp.UpdateElement(
            opId = opId(9),
            boardId = boardId,
            pageId = page1,
            author = teacher,
            elementId = strokeB.id,
            changes = ElementChanges(brush = strokeB.brush.copy(color = ColorToken("ink.blue"))),
            createdAt = timestamp,
        )

        repo.appendAll(emptyList())
        assertNull(repo.getBoard(boardId))

        repo.append(createPage1)
        repo.appendAll(listOf(addA, addB, eraseA, undoEraseA, insertPage2AfterPage1, removePage2, undoRemovePage2))
        repo.append(recolorB)

        assertEquals(listOf(boardId), repo.observeBoardIds().first())
        assertEquals(9, repo.getOps(boardId).size)
        val board = repo.observeBoard(boardId).first()
        assertEquals(listOf(page1, page2), board?.pages?.map { it.id })
        // Element A returns below B, keeping first-add stacking position; B carries updated colour.
        val elements = board?.pages?.first()?.elements
        assertEquals(listOf(strokeA.id, strokeB.id), elements?.map { it.id })
        assertEquals(ColorToken("ink.blue"), (elements?.last() as Element.Stroke).brush.color)
    }

    @Test
    fun `rejects multi-board batches, duplicate opIds, and supports failure injection`() = runTest {
        val repo = FakeBoardRepository()
        val op1 = createPageOp(1, page1, 0, system)
        val opOtherBoard = op1.copy(opId = opId(2), boardId = BoardId("b_2"))

        assertFailsWith<IllegalArgumentException> { repo.appendAll(listOf(op1, opOtherBoard)) }
        assertEquals(emptyList(), repo.allOps())

        repo.append(op1)
        assertFailsWith<InvalidCanvasOpException> { repo.append(op1) }

        val createPage2 = createPageOp(3, page2, 1, system)
        repo.failNextWriteWith(InvalidCanvasOpException("bad revertsOpId"))
        assertFailsWith<InvalidCanvasOpException> { repo.append(createPage2) }
        assertEquals(1, repo.getOps(boardId).size)

        // Failure was one-shot; subsequent write succeeds.
        repo.append(createPage2)
        assertEquals(2, repo.getOps(boardId).size)

        repo.clear()
        assertNull(repo.getBoard(boardId))
        assertEquals(emptyList(), repo.observeBoardIds().first())
    }

    @Test
    fun `default fake rejects every op the Room writer rejects and leaves the log unchanged`() = runTest {
        val repo = FakeBoardRepository()
        val createPage1 = createPageOp(1, page1, 0, system)
        val strokeA = stroke(ElementId("e_a"), "ink.default")
        val addA = addOp(2, strokeA)
        repo.appendAll(listOf(createPage1, addA))

        val rejected = listOf(
            // Erasing a stroke that is not on the page (stale or already erased id).
            CanvasOp.RemoveElement(opId(3), boardId, page1, teacher, ElementId("e_missing"), timestamp),
            // Drawing on a page that does not exist.
            addOp(3, stroke(ElementId("e_b"), "ink.default")).copy(pageId = page2),
            // An "undo" whose revertsOpId is not the top of the undo stack.
            addOp(3, stroke(ElementId("e_c"), "ink.default"), revertsOpId = createPage1.opId),
            // Reusing an element id outside undo/redo.
            addOp(3, strokeA),
            // Undo by someone other than the teacher who made the op.
            CanvasOp.RemoveElement(
                opId(3),
                boardId,
                page1,
                Author.Teacher(UserId("u_2")),
                strokeA.id,
                timestamp,
                addA.opId,
            ),
        )
        rejected.forEach { op ->
            assertFailsWith<InvalidCanvasOpException>(op.toString()) { repo.append(op) }
        }
        assertEquals(listOf(createPage1, addA), repo.getOps(boardId))

        // A batch is all-or-nothing: one bad op rejects the whole batch.
        val validErase = CanvasOp.RemoveElement(opId(3), boardId, page1, teacher, strokeA.id, timestamp)
        assertFailsWith<InvalidCanvasOpException> { repo.appendAll(listOf(validErase, rejected.first())) }
        assertEquals(2, repo.getOps(boardId).size)
    }

    @Test
    fun `default fake builds boards with BoardReducer`() = runTest {
        val ops = listOf(createPageOp(1, page1, 0, system), addOp(2, stroke(ElementId("e_a"), "ink.default")))
        val repo = FakeBoardRepository(ops)
        assertEquals(BoardReducer.reduce(boardId, ops), repo.getBoard(boardId))
    }

    private fun createPageOp(n: Int, pageId: PageId, index: Int, author: Author) = CanvasOp.CreatePage(
        opId = opId(n),
        boardId = boardId,
        pageId = pageId,
        author = author,
        page = PageSpec(index = index, background = PageBackground.PLAIN),
        createdAt = timestamp,
    )

    private fun opId(n: Int): OpId = OpId("01J9ZQ4X7M2K8B3N5P6R7S8T9$n")

    private fun stroke(id: ElementId, token: String): Element.Stroke = Element.Stroke(
        id = id,
        bounds = Bounds(10.0, 20.0, 30.0, 40.0),
        brush = Brush(BrushFamily.PEN, 4.0, ColorToken(token)),
        points = listOf(StrokePoint(10.0, 20.0, 0.5, 0L)),
    )

    private fun addOp(n: Int, stroke: Element.Stroke, revertsOpId: OpId? = null) = CanvasOp.AddElement(
        opId = opId(n),
        boardId = boardId,
        pageId = page1,
        author = teacher,
        element = stroke,
        createdAt = timestamp,
        revertsOpId = revertsOpId,
    )
}
