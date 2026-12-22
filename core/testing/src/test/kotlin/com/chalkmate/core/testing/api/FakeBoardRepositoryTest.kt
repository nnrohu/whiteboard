package com.chalkmate.core.testing.api

import com.chalkmate.core.domain.api.BoardSummary
import com.chalkmate.core.domain.api.InvalidCanvasOpException
import com.chalkmate.core.domain.api.PageRevision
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
import com.chalkmate.core.model.GroupId
import com.chalkmate.core.model.OpId
import com.chalkmate.core.model.PageBackground
import com.chalkmate.core.model.PageId
import com.chalkmate.core.model.PageSpec
import com.chalkmate.core.model.StrokePoint
import com.chalkmate.core.model.SystemReason
import com.chalkmate.core.model.UndoRedoHistory
import com.chalkmate.core.model.UserId
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.runTest
import org.junit.jupiter.api.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue
import kotlin.time.Duration.Companion.seconds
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

        repo.failNextDelete(IllegalStateException("should be cleared"))
        repo.clear()
        assertNull(repo.getBoard(boardId))
        assertEquals(emptyList(), repo.observeBoardIds().first())
        repo(boardId) // Queued delete failure was cleared.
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
    fun `failNextAppendAfter rolls back entire group atomically after staging first op`() = runTest {
        var validatedCount = 0
        val repo = FakeBoardRepository(
            validator = { _, _ -> validatedCount += 1 },
        )
        val createPage1 = createPageOp(1, page1, 0, system)
        repo.append(createPage1)
        val sA = stroke(ElementId("e_a"), "ink.default")
        val sB = stroke(ElementId("e_b"), "ink.blue")
        val sC = stroke(ElementId("e_c"), "ink.red")
        val groupId = GroupId("01J9ZQ4X7M2K8B3N5P6R7S8T9G")
        val batch = listOf(
            addOp(2, sA).copy(groupId = groupId, schemaVersion = CanvasOp.SCHEMA_VERSION_1_1),
            addOp(3, sB).copy(groupId = groupId, schemaVersion = CanvasOp.SCHEMA_VERSION_1_1),
            addOp(4, sC).copy(groupId = groupId, schemaVersion = CanvasOp.SCHEMA_VERSION_1_1),
        )

        validatedCount = 0
        repo.failNextAppendAfter(opsProcessed = 1, error = IllegalStateException("process killed"))
        assertFailsWith<IllegalStateException> { repo.appendAll(batch) }
        assertEquals(1, validatedCount)
        assertEquals(listOf(createPage1), repo.getOps(boardId))

        // Failure is one-shot; retrying commits the entire group (and splitting the group across writes fails).
        assertFailsWith<IllegalArgumentException> {
            UndoRedoHistory.validateAppend(boardId, listOf(createPage1, batch[0]), batch[1])
        }
        UndoRedoHistory.validateAppendAll(boardId, listOf(createPage1), batch)
        repo.appendAll(batch)
        assertEquals(4, repo.getOps(boardId).size)
    }

    @Test
    fun `counts full reads separately from writes and supports reset`() = runTest {
        val repo = FakeBoardRepository()
        val createPage1 = createPageOp(1, page1, 0, system)
        repo.seedOps(listOf(createPage1))
        assertEquals(0, repo.fullReadCount)
        assertEquals(0, repo.writeCount)

        // One open read followed by 100 writes keeps fullReadCount at 1.
        assertEquals(listOf(createPage1), repo.getOps(boardId))
        repeat(100) { index ->
            val id = ElementId("e_$index")
            val opId = OpId("01J9ZQ4X7M2K8B3N5P6R7S${index.toString().padStart(4, '0')}")
            repo.append(
                CanvasOp.AddElement(opId, boardId, page1, teacher, stroke(id, "ink.default"), timestamp),
            )
        }
        assertEquals(1, repo.fullReadCount)
        assertEquals(100, repo.writeCount)

        repo.getBoard(boardId)
        assertEquals(2, repo.fullReadCount)

        repo.observeOps(boardId).first()
        assertEquals(3, repo.fullReadCount)
        assertEquals(1, repo.observeEmissionCount)

        repo.resetReadCounts()
        assertEquals(0, repo.fullReadCount)
        assertEquals(0, repo.observeEmissionCount)
        assertEquals(0, repo.writeCount)
    }

    @Test
    fun `default fake builds boards with BoardReducer`() = runTest {
        val ops = listOf(createPageOp(1, page1, 0, system), addOp(2, stroke(ElementId("e_a"), "ink.default")))
        val repo = FakeBoardRepository(ops)
        assertEquals(BoardReducer.reduce(boardId, ops), repo.getBoard(boardId))
    }

    @Test
    fun `summaries track title, pageCount, ordering, and tie-break by lastSeq`() = runTest {
        val repo = FakeBoardRepository()
        val boardB = BoardId("b_2")
        val boardC = BoardId("b_3")
        val later = timestamp + 10.seconds
        assertNull(repo.getSummary(boardId))

        // Seed board A (earlier) and board B/C sharing the exact same later timestamp.
        repo.appendAll(listOf(createPageOp(1, page1, 0, system)))
        repo.appendAll(
            listOf(createPageOp(2, page1, 0, system).copy(boardId = boardB, createdAt = later)),
        )
        repo.appendAll(
            listOf(createPageOp(3, page1, 0, system).copy(boardId = boardC, createdAt = later)),
        )
        // Tied on lastChangedAt => higher lastSeq (boardC) comes first; boardA is last with null title.
        assertEquals(listOf(boardC, boardB, boardId), repo.observeSummaries().first().map { it.id })
        assertNull(repo.getSummary(boardId)?.title)

        // Updating boardA with page + rename moves it to top with updated pageCount, title, and createdAt.
        val page2Op = createPageOp(4, page2, 1, teacher).copy(createdAt = later + 5.seconds)
        val renameOp = CanvasOp.SetBoardTitle(opId(5), boardId, teacher, "Geometry", later + 10.seconds)
        repo.appendAll(listOf(page2Op, renameOp))

        val expectedA = BoardSummary(boardId, "Geometry", 2, later + 10.seconds, 5L, timestamp)
        assertEquals(expectedA, repo.getSummary(boardId))
        assertEquals(listOf(boardId, boardC, boardB), repo.observeSummaries().first().map { it.id })

        // Summary reads do not increment fullReadCount.
        assertEquals(0, repo.fullReadCount)
    }

    @Test
    fun `delete removes ops, summary, and revision atomically and supports failNextDelete`() = runTest {
        val repo = FakeBoardRepository(BoardFixtureLogs.titledBoard())
        val titledId = repo.observeBoardIds().first().single()
        val titledPageId = checkNotNull(repo.getOps(titledId).first().pageId)
        assertNotNull(repo.getSummary(titledId))
        assertNotNull(repo.getPageRevision(titledId, titledPageId))

        // Deleting a missing board is a safe no-op.
        repo(BoardId("b_missing"))
        assertEquals(listOf(titledId), repo.observeBoardIds().first())

        // SV2: failed delete leaves ops, summary, and revision intact.
        repo.failNextDelete(IllegalStateException("disk full"))
        assertFailsWith<IllegalStateException> { repo(titledId) }
        assertEquals(2, repo.getOps(titledId).size)
        assertNotNull(repo.getSummary(titledId))
        assertNotNull(repo.getPageRevision(titledId, titledPageId))

        // Failure is one-shot; retry removes everything atomically.
        repo(titledId)
        assertEquals(emptyList(), repo.observeBoardIds().first())
        assertEquals(emptyList(), repo.observeSummaries().first())
        assertNull(repo.getSummary(titledId))
        assertNull(repo.getBoard(titledId))
        assertEquals(emptyList(), repo.getOps(titledId))
        assertNull(repo.getPageRevision(titledId, titledPageId))
    }

    @Test
    fun `page revision tracks latest seq per page and ignores SetBoardTitle and other pages`() = runTest {
        val repo = FakeBoardRepository()
        assertNull(repo.getPageRevision(boardId, page1))

        repo.append(createPageOp(1, page1, 0, system))
        val revAfterPage1 = repo.getPageRevision(boardId, page1)
        assertEquals(PageRevision(boardId, page1, 1L), revAfterPage1)
        assertNull(repo.getPageRevision(boardId, page2))

        // Board-level title op and ops on page2 leave page1's revision unchanged.
        repo.append(CanvasOp.SetBoardTitle(opId(2), boardId, teacher, "Renamed", timestamp + 1.seconds))
        repo.append(createPageOp(3, page2, 1, teacher))
        assertEquals(revAfterPage1, repo.getPageRevision(boardId, page1))
        assertEquals(PageRevision(boardId, page2, 3L), repo.getPageRevision(boardId, page2))

        // Appending an op on page1 advances page1's revision without changing page2's.
        repo.append(addOp(4, stroke(ElementId("e_a"), "ink.default")))
        val revAfterStroke = repo.getPageRevision(boardId, page1)
        assertTrue(checkNotNull(revAfterStroke).lastSeq > checkNotNull(revAfterPage1).lastSeq)
        assertEquals(PageRevision(boardId, page2, 3L), repo.getPageRevision(boardId, page2))
        assertEquals(0, repo.fullReadCount)
    }

    @Test
    fun `getPageOps filters to one page in log order, excludes title ops, and tracks pageReadCount separately`() =
        runTest {
            val repo = FakeBoardRepository()
            assertEquals(emptyList(), repo.getPageOps(boardId, page1))
            assertEquals(1, repo.pageReadCount)
            assertEquals(0, repo.fullReadCount)

            val createP1 = createPageOp(1, page1, 0, system)
            val titleOp = CanvasOp.SetBoardTitle(opId(2), boardId, teacher, "Lesson", timestamp + 1.seconds)
            val createP2 = createPageOp(3, page2, 1, teacher)
            val addP1 = addOp(4, stroke(ElementId("e_1"), "ink.default"))
            val addP2 = addOp(5, stroke(ElementId("e_2"), "ink.blue")).copy(pageId = page2)
            val undoP1 = CanvasOp.RemoveElement(
                opId = opId(6),
                boardId = boardId,
                pageId = page1,
                author = teacher,
                elementId = ElementId("e_1"),
                createdAt = timestamp,
                revertsOpId = addP1.opId,
            )
            val eraseP2 = CanvasOp.RemoveElement(opId(7), boardId, page2, teacher, ElementId("e_2"), timestamp)
            val removeP2 = CanvasOp.RemovePage(opId(8), boardId, page2, teacher, timestamp)
            repo.appendAll(listOf(createP1, titleOp, createP2, addP1, undoP1, addP2, eraseP2, removeP2))

            repo.resetReadCounts()
            assertEquals(listOf(createP1, addP1, undoP1), repo.getPageOps(boardId, page1))
            assertEquals(listOf(createP2, addP2, eraseP2, removeP2), repo.getPageOps(boardId, page2))
            assertEquals(emptyList(), repo.getPageOps(boardId, PageId("p_missing")))
            assertEquals(3, repo.pageReadCount)
            assertEquals(0, repo.fullReadCount)

            repo.clear()
            assertEquals(0, repo.pageReadCount)
            assertEquals(emptyList(), repo.getPageOps(boardId, page1))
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
