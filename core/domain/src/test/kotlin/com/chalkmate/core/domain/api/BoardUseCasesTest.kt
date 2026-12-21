package com.chalkmate.core.domain.api

import com.chalkmate.core.model.Author
import com.chalkmate.core.model.BoardId
import com.chalkmate.core.model.Bounds
import com.chalkmate.core.model.Brush
import com.chalkmate.core.model.BrushFamily
import com.chalkmate.core.model.CanvasOp
import com.chalkmate.core.model.ColorToken
import com.chalkmate.core.model.Element
import com.chalkmate.core.model.ElementId
import com.chalkmate.core.model.PageBackground
import com.chalkmate.core.model.PageId
import com.chalkmate.core.model.StrokePoint
import com.chalkmate.core.model.StrokeSplitter
import com.chalkmate.core.model.SystemReason
import com.chalkmate.core.model.UndoRedoHistory
import com.chalkmate.core.testing.api.FakeBoardRepository
import com.chalkmate.core.testing.api.FakeClock
import com.chalkmate.core.testing.api.FakeDispatcherProvider
import com.chalkmate.core.testing.api.FakeIdGenerator
import com.chalkmate.core.testing.api.FakeTeacherIdProvider
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.TestCoroutineScheduler
import kotlinx.coroutines.test.runTest
import org.junit.jupiter.api.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertFalse
import kotlin.test.assertIs
import kotlin.test.assertNotEquals
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue

class BoardUseCasesTest {
    @Test
    fun `openOrCreate initializes a new plain template board once and protects first page from undo`() = runTest {
        val h = Harness(testScheduler)
        assertNull(h.observeHistory(BoardId("b_missing")).first())

        val created = h.openOrCreate()
        assertEquals(listOf(PageBackground.PLAIN), created.pages.map { it.background })
        val firstOp = assertIs<CanvasOp.CreatePage>(h.repository.getOps(created.id).single())
        assertEquals(Author.System(SystemReason.TEMPLATE), firstOp.author)
        assertEquals(0, firstOp.page.index)

        assertEquals(created, h.openOrCreate(created.id))
        assertNull(h.undo(created.id))
        assertNull(h.redo(created.id))
        assertEquals(1, h.repository.getOps(created.id).size)

        val another = h.openOrCreate()
        assertNotEquals(created.id, another.id)
        assertEquals(listOf(PageBackground.PLAIN), another.pages.map { it.background })
        assertEquals(1, h.repository.getOps(another.id).size)

        val explicit = h.openOrCreate(BoardId("b_explicit"))
        assertEquals(BoardId("b_explicit"), explicit.id)
        assertEquals(listOf(PageBackground.PLAIN), explicit.pages.map { it.background })
    }

    @Test
    fun `addStroke handles empty no-op, single stroke as 1_0, and split stroke as one 1_1 group`() = runTest {
        val h = Harness(testScheduler)
        val board = h.openOrCreate()
        val pageId = board.pages.single().id

        val writesBeforeEmpty = h.repository.writeCount
        assertEquals(emptyList(), h.addStroke(board.id, pageId, emptyList()))
        assertEquals(0, h.teacherIds.generationCount)
        assertEquals(writesBeforeEmpty, h.repository.writeCount)

        val single = h.stroke()
        val singleOp = h.addStroke(board.id, pageId, single)
        val teacher = h.teacherAuthor()
        assertEquals(teacher, singleOp.author)
        assertEquals(pageId, singleOp.pageId)
        assertEquals(single, singleOp.element)
        assertNull(singleOp.groupId)
        assertEquals(CanvasOp.SCHEMA_VERSION_1_0, singleOp.schemaVersion)
        assertEquals(writesBeforeEmpty + 1, h.repository.writeCount)

        val points25k = List(LONG_STROKE_POINTS) { i -> StrokePoint(i.toDouble(), i.toDouble(), 0.5, i * 2L) }
        val parts = StrokeSplitter.split(penBrush, points25k, h.ids::nextElementId)
        assertEquals(EXPECTED_SPLIT_PARTS, parts.size)

        val writesBeforeSplit = h.repository.writeCount
        val partOps = h.addStroke(board.id, pageId, parts)
        assertEquals(writesBeforeSplit + 1, h.repository.writeCount)
        assertEquals(parts.size, partOps.size)
        val splitGroupId = assertNotNull(partOps.first().groupId)
        partOps.forEachIndexed { index, op ->
            assertEquals(teacher, op.author)
            assertEquals(pageId, op.pageId)
            assertEquals(parts[index], assertIs<Element.Stroke>(op.element))
            assertEquals(splitGroupId, op.groupId)
            assertEquals(CanvasOp.SCHEMA_VERSION_1_1, op.schemaVersion)
        }
        assertEquals(listOf(single.id) + parts.map { it.id }, h.pageElements(board.id, 0))

        // Undo & redo revert the whole split stroke as one atomic group with a new groupId.
        val undoOps = h.undo.undoGroup(board.id)
        assertEquals(partOps.map { it.opId }.asReversed(), undoOps.map { it.revertsOpId })
        val undoGroupId = assertNotNull(undoOps.first().groupId)
        assertNotEquals(splitGroupId, undoGroupId)
        assertTrue(undoOps.all { it.groupId == undoGroupId && it.schemaVersion == CanvasOp.SCHEMA_VERSION_1_1 })
        assertEquals(listOf(single.id), h.pageElements(board.id, 0))

        val redoOps = h.redo.redoGroup(board.id)
        assertEquals(undoOps.map { it.opId }.asReversed(), redoOps.map { it.revertsOpId })
        val redoGroupId = assertNotNull(redoOps.first().groupId)
        assertNotEquals(undoGroupId, redoGroupId)
        assertTrue(redoOps.all { it.groupId == redoGroupId && it.schemaVersion == CanvasOp.SCHEMA_VERSION_1_1 })
        assertEquals(listOf(single.id) + parts.map { it.id }, h.pageElements(board.id, 0))
    }

    @Test
    fun `eraseStrokes keeps single distinct id 1_0 and groups multiple distinct ids as 1_1`() = runTest {
        val h = Harness(testScheduler)
        val board = h.openOrCreate()
        val page0 = board.pages.single().id
        val page1 = h.addPage(board.id, afterPageId = page0).pageId

        val (s1, s2, s3) = List(ERASE_COUNT) { h.stroke() }
        val otherStroke = h.stroke()
        h.addStroke(board.id, page0, listOf(s1, s2, s3))
        h.addStroke(board.id, page1, otherStroke)

        val writesBeforeEmpty = h.repository.writeCount
        assertEquals(emptyList(), h.eraseStrokes(board.id, page0, emptyList()))
        assertEquals(writesBeforeEmpty, h.repository.writeCount)

        // Single distinct ID (even with duplicate input) stays ungrouped 1.0.
        val singleErase = h.eraseStrokes(board.id, page1, listOf(otherStroke.id, otherStroke.id)).single()
        assertNull(singleErase.groupId)
        assertEquals(CanvasOp.SCHEMA_VERSION_1_0, singleErase.schemaVersion)
        val singleUndo = h.undo.undoGroup(board.id).single()
        assertNull(singleUndo.groupId)
        assertEquals(CanvasOp.SCHEMA_VERSION_1_0, singleUndo.schemaVersion)

        val writesBeforeGroup = h.repository.writeCount
        val eraseOps = h.eraseStrokes(board.id, page0, listOf(s1.id, s2.id, s1.id, s3.id))
        assertEquals(writesBeforeGroup + 1, h.repository.writeCount)
        val teacher = h.teacherAuthor()
        val eraseGroupId = assertNotNull(eraseOps.first().groupId)
        assertEquals(listOf(s1.id, s2.id, s3.id), eraseOps.map { it.elementId })
        assertTrue(
            eraseOps.all {
                it.author == teacher && it.pageId == page0 &&
                    it.groupId == eraseGroupId && it.schemaVersion == CanvasOp.SCHEMA_VERSION_1_1
            },
        )
        assertEquals(emptyList(), h.pageElements(board.id, 0))
        assertEquals(listOf(otherStroke.id), h.pageElements(board.id, 1))

        val undoOps = h.undo.undoGroup(board.id)
        assertEquals(ERASE_COUNT, undoOps.size)
        assertEquals(eraseOps.map { it.opId }.asReversed(), undoOps.map { it.revertsOpId })
        assertEquals(listOf(s1.id, s2.id, s3.id), h.pageElements(board.id, 0))
        val redoOps = h.redo.redoGroup(board.id)
        assertEquals(ERASE_COUNT, redoOps.size)
        assertEquals(emptyList(), h.pageElements(board.id, 0))
        h.undo(board.id)
        assertEquals(listOf(s1.id, s2.id, s3.id), h.pageElements(board.id, 0))
        assertFailsWith<InvalidCanvasOpException> { h.eraseStrokes(board.id, page0, ElementId("e_missing")) }
    }

    @Test
    fun `deletePage handles guards, empty 1_0 delete, grouped 1_1 delete, and template page undo`() = runTest {
        val h = Harness(testScheduler)
        assertEquals(emptyList(), h.deletePage(BoardId("b_missing"), PageId("p_missing")))
        val board = h.openOrCreate()
        val page0 = board.pages.single().id
        assertEquals(emptyList(), h.deletePage(board.id, PageId("p_missing")))
        assertEquals(emptyList(), h.deletePage(board.id, page0))
        assertEquals(0, h.teacherIds.generationCount)

        // Deleting an empty page when another exists writes one ungrouped remove_page (1.0).
        val emptyPageId = h.addPage(board.id, afterPageId = page0, background = PageBackground.GRID).pageId
        val emptyDeleteOps = h.deletePage(board.id, emptyPageId)
        val emptyRemove = assertIs<CanvasOp.RemovePage>(emptyDeleteOps.single())
        assertNull(emptyRemove.groupId)
        assertEquals(CanvasOp.SCHEMA_VERSION_1_0, emptyRemove.schemaVersion)
        assertEquals(listOf(page0), h.pageIds(board.id))

        // Populate system/template page 0 with 3 strokes; add a second page; delete page 0 (DP1, DP3, DP8).
        val (bottom, middle, top) = List(ERASE_COUNT) { h.stroke() }
        h.addStroke(board.id, page0, bottom)
        h.addStroke(board.id, page0, middle)
        h.addStroke(board.id, page0, top)
        val page1 = h.addPage(board.id, afterPageId = page0, background = PageBackground.DOTS).pageId
        val writesBeforeDelete = h.repository.writeCount
        val deleteOps = h.deletePage(board.id, page0)
        assertEquals(writesBeforeDelete + 1, h.repository.writeCount)
        assertEquals(ERASE_COUNT + 1, deleteOps.size)
        val deleteGroupId = assertNotNull(deleteOps.first().groupId)
        assertTrue(deleteOps.all { it.groupId == deleteGroupId && it.schemaVersion == CanvasOp.SCHEMA_VERSION_1_1 })
        assertEquals(
            listOf(top.id, middle.id, bottom.id),
            deleteOps.dropLast(1).map { assertIs<CanvasOp.RemoveElement>(it).elementId },
        )
        assertEquals(page0, assertIs<CanvasOp.RemovePage>(deleteOps.last()).pageId)
        assertEquals(listOf(page1), h.pageIds(board.id))

        // One undo restores system page 0 at index 0 with PLAIN background and exact stacking order.
        val undoOps = h.undo.undoGroup(board.id)
        assertEquals(deleteOps.map { it.opId }.asReversed(), undoOps.map { it.revertsOpId })
        val restored = assertNotNull(h.repository.getBoard(board.id))
        assertEquals(listOf(page0, page1), restored.pages.map { it.id })
        assertEquals(PageBackground.PLAIN, restored.pages[0].background)
        assertEquals(listOf(bottom.id, middle.id, top.id), restored.pages[0].elements.map { it.id })
        val redoOps = h.redo.redoGroup(board.id)
        assertEquals(undoOps.map { it.opId }.asReversed(), redoOps.map { it.revertsOpId })
        assertEquals(listOf(page1), h.pageIds(board.id))
    }

    @Test
    fun `addPage inserts plain page directly after target page with teacher author and validates arguments`() =
        runTest {
            val h = Harness(testScheduler)
            val board = h.openOrCreate()
            val page0 = board.pages.single().id
            val teacher = h.teacherAuthor()

            val page2Op = h.addPage(board.id, afterPageId = page0)
            assertEquals(1, page2Op.page.index)
            assertEquals(PageBackground.PLAIN, page2Op.page.background)
            assertEquals(teacher, page2Op.author)

            val page1Op = h.addPage(board.id, afterPageId = page0)
            assertEquals(1, page1Op.page.index)
            assertEquals(teacher, page1Op.author)
            assertEquals(listOf(page0, page1Op.pageId, page2Op.pageId), h.pageIds(board.id))

            assertFailsWith<IllegalArgumentException> { h.addPage(BoardId("b_missing"), page0) }
            assertFailsWith<IllegalArgumentException> { h.addPage(board.id, PageId("p_missing")) }
        }

    @Test
    fun `undo and redo preserve teacher author, z-order, page index, stateless reload, and redo clearing`() = runTest {
        val h = Harness(testScheduler)
        assertNull(h.undo(BoardId("b_empty")))
        assertNull(h.redo(BoardId("b_empty")))

        val board = h.openOrCreate()
        val page0 = board.pages.single().id
        val teacher = h.teacherAuthor()
        val sUnder = h.stroke()
        val sOver = h.stroke("highlight.yellow", BrushFamily.HIGHLIGHTER)
        h.addStroke(board.id, page0, sUnder)
        val addOver = h.addStroke(board.id, page0, sOver)
        val addPageOp = h.addPage(board.id, afterPageId = page0)
        val eraseOp = h.eraseStrokes(board.id, page0, sUnder.id)

        assertTrue(h.observeHistory(board.id).first()!!.canUndo)
        assertFalse(h.observeHistory(board.id).first()!!.canRedo)

        // Undo erase restores stacking order below sOver; redo re-erases; undo brings sUnder back.
        val undoErase = assertIs<CanvasOp.AddElement>(h.undo(board.id))
        assertEquals(eraseOp.opId to teacher, undoErase.revertsOpId to undoErase.author)
        assertEquals(listOf(sUnder.id, sOver.id), h.pageElements(board.id, 0))
        val redoErase = assertIs<CanvasOp.RemoveElement>(h.redo(board.id))
        assertEquals(undoErase.opId to teacher, redoErase.revertsOpId to redoErase.author)
        assertIs<CanvasOp.AddElement>(h.undo(board.id))

        // Undo addPage appends inverse remove_page; fresh use-case instances keep history after restart (U5).
        val undoPage = assertIs<CanvasOp.RemovePage>(h.undo(board.id))
        assertEquals(addPageOp.opId to teacher, undoPage.revertsOpId to undoPage.author)
        assertEquals(addPageOp.pageId, undoPage.pageId)
        assertEquals(listOf(page0), h.pageIds(board.id))

        val restarted = Harness(testScheduler, h.repository, h.ids, h.clock, h.teacherIds)
        assertTrue(restarted.observeHistory(board.id).first()!!.canRedo)
        val redoPage = assertIs<CanvasOp.CreatePage>(restarted.redo(board.id))
        assertEquals(undoPage.opId to teacher, redoPage.revertsOpId to redoPage.author)
        assertEquals(1, redoPage.page.index)
        assertEquals(listOf(page0, addPageOp.pageId), restarted.pageIds(board.id))

        // Undo addPage then undo and redo addOver; confirm a new teacher write clears redo.
        assertIs<CanvasOp.RemovePage>(restarted.undo(board.id))
        val undoOver = assertIs<CanvasOp.RemoveElement>(restarted.undo(board.id))
        assertEquals(addOver.opId to teacher, undoOver.revertsOpId to undoOver.author)
        assertEquals(listOf(sUnder.id), restarted.pageElements(board.id, 0))
        val redoOver = assertIs<CanvasOp.AddElement>(restarted.redo(board.id))
        assertEquals(undoOver.opId to teacher, redoOver.revertsOpId to redoOver.author)

        restarted.addStroke(board.id, page0, h.stroke("ink.orange"))
        assertFalse(restarted.observeHistory(board.id).first()!!.canRedo)
        assertNull(restarted.redo(board.id))
    }

    private class Harness(
        scheduler: TestCoroutineScheduler,
        val repository: FakeBoardRepository = FakeBoardRepository(),
        val ids: FakeIdGenerator = FakeIdGenerator(),
        val clock: FakeClock = FakeClock(),
        val teacherIds: FakeTeacherIdProvider = FakeTeacherIdProvider(idGenerator = ids),
    ) {
        val dispatchers = FakeDispatcherProvider(scheduler)
        val openOrCreate = OpenOrCreateBoardUseCase(repository, repository, ids, clock)
        val addStroke = AddStrokeUseCase(repository, teacherIds, ids, clock)
        val eraseStrokes = EraseStrokesUseCase(repository, teacherIds, ids, clock)
        val addPage = AddPageUseCase(repository, repository, teacherIds, ids, clock)
        val deletePage = DeletePageUseCase(repository, repository, teacherIds, ids, clock)
        val undo = UndoUseCase(repository, repository, ids, dispatchers, clock)
        val redo = RedoUseCase(repository, repository, ids, dispatchers, clock)
        val observeHistory = ObserveBoardHistoryUseCase(repository, dispatchers)

        suspend fun teacherAuthor() = Author.Teacher(teacherIds.getOrCreateTeacherId())

        suspend fun pageIds(boardId: BoardId) = repository.getBoard(boardId)?.pages?.map { it.id }

        suspend fun pageElements(boardId: BoardId, pageIndex: Int) =
            repository.getBoard(boardId)?.pages?.get(pageIndex)?.elements?.map { it.id }

        fun stroke(token: String = "ink.default", family: BrushFamily = BrushFamily.PEN): Element.Stroke {
            val size = if (family == BrushFamily.HIGHLIGHTER) HIGHLIGHTER_SIZE else PEN_SIZE
            return Element.Stroke(
                id = ids.nextElementId(),
                bounds = Bounds(10.0, 20.0, 40.0, 15.0),
                brush = Brush(family, size, ColorToken(token)),
                points = listOf(StrokePoint(10.0, 20.0, 0.5, 0L), StrokePoint(50.0, 35.0, 0.6, 8L)),
            )
        }
    }

    private companion object {
        const val ERASE_COUNT = 3
        const val LONG_STROKE_POINTS = 25_000
        const val EXPECTED_SPLIT_PARTS = 3
        const val PEN_SIZE = 4.0
        const val HIGHLIGHTER_SIZE = 24.0
        val penBrush = Brush(BrushFamily.PEN, PEN_SIZE, ColorToken("ink.default"))
    }
}
