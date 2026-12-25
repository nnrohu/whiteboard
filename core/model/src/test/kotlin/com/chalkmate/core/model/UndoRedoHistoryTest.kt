package com.chalkmate.core.model

import com.chalkmate.core.testing.api.FakeClock
import com.chalkmate.core.testing.api.FakeIdGenerator
import com.chalkmate.core.testing.api.FixtureBoards
import org.junit.jupiter.api.Test
import kotlin.random.Random
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertTrue
import kotlin.time.Duration.Companion.milliseconds
import kotlin.time.Instant

class UndoRedoHistoryTest {
    private val fx = HistoryFixture()

    @Test
    fun `element and page inverses restore stacking order, page index, background, and title`() {
        val session = fx.sessionWithSystemPage()
        val penA = fx.stroke("ink.default")
        val highlighterB = fx.stroke("highlight.yellow", BrushFamily.HIGHLIGHTER, HIGHLIGHTER_SIZE)
        session.apply(fx.add(fx.page0, penA))
        session.apply(fx.add(fx.page0, highlighterB))

        val undoB = fx.undo(session)
        assertTrue(undoB is CanvasOp.RemoveElement && undoB.elementId == highlighterB.id)
        val redoB = fx.redo(session)
        assertTrue(redoB is CanvasOp.AddElement && redoB.element == highlighterB)

        session.apply(fx.remove(fx.page0, penA.id))
        val undoEraseA = fx.undo(session)
        assertTrue(undoEraseA is CanvasOp.AddElement && undoEraseA.element == penA)
        assertEquals(listOf<Element>(penA, highlighterB), session.snapshot().board.pages.single().elements)

        val page1 = fx.ids.nextPageId()
        val page2 = fx.ids.nextPageId()
        session.apply(fx.createPage(page2, 1, bg = PageBackground.GRID))
        session.apply(fx.createPage(page1, 1, bg = PageBackground.RULED, title = "Lesson 1"))
        val undoPage1 = fx.undo(session)
        assertTrue(undoPage1 is CanvasOp.RemovePage && undoPage1.pageId == page1)
        assertEquals(listOf(fx.page0, page2), session.snapshot().board.pages.map { it.id })

        val redoPage1 = fx.redo(session) as CanvasOp.CreatePage
        assertEquals(PageSpec(1, PageBackground.RULED, "Lesson 1"), redoPage1.page)
        val pages = session.snapshot().board.pages
        assertEquals(listOf(fx.page0, page1, page2), pages.map { it.id })
        assertEquals(PageBackground.RULED, pages[1].background)
        assertEquals("Lesson 1", pages[1].title)
    }

    @Test
    fun `update_element inverses restore prior changed fields only and guard unset rotation`() {
        val session = fx.sessionWithSystemPage()
        val stroke = fx.stroke("ink.default", rotation = INITIAL_ROTATION)
        val text = Element.Text(fx.ids.nextElementId(), SAMPLE_BOUNDS, "Old", TextStyle(TextFont.HAND, INK_DEFAULT))
        val shape = Element.Shape(fx.ids.nextElementId(), SAMPLE_BOUNDS, ShapeKind.RECTANGLE, ShapeStyle(INK_DEFAULT))
        val eq = Element.Equation(fx.ids.nextElementId(), SAMPLE_BOUNDS, "x=1", TextStyle(TextFont.PRINT, INK_DEFAULT))
        val image = Element.Image(fx.ids.nextElementId(), SAMPLE_BOUNDS, AssetId("a_leaf01"), "Leaf")
        val initial = listOf<Element>(stroke, text, shape, eq, image)
        initial.forEach { session.apply(fx.add(fx.page0, it)) }

        val newTextStyle = TextStyle(TextFont.PRINT, INK_BLUE, size = UPDATED_TEXT_SIZE)
        val newShapeStyle = ShapeStyle(INK_RED, fill = HIGHLIGHT_YELLOW, strokeWidth = 2.0)
        val updates = listOf(
            fx.update(stroke.id, ElementChanges(bounds = UPDATED_BOUNDS, rotation = UPDATED_ROTATION)),
            fx.update(text.id, ElementChanges(text = "New", style = newTextStyle)),
            fx.update(shape.id, ElementChanges(shape = ShapeKind.ELLIPSE, style = newShapeStyle)),
            fx.update(eq.id, ElementChanges(latex = "E=mc^2", style = newTextStyle)),
            fx.update(image.id, ElementChanges(alt = "Cell")),
        )
        updates.forEach(session::apply)

        val undoStroke = List(updates.size) { fx.undo(session) }.last() as CanvasOp.UpdateElement
        assertEquals(ElementChanges(bounds = SAMPLE_BOUNDS, rotation = INITIAL_ROTATION), undoStroke.changes)
        assertNull(undoStroke.changes.brush)
        assertNull(undoStroke.changes.points)
        assertEquals(initial, session.snapshot().board.pages.single().elements)

        val snap = session.snapshot()
        assertFailsWith<IllegalArgumentException> { session.apply(fx.update(text.id, ElementChanges(rotation = 2.0))) }
        assertEquals(snap, session.snapshot())
        session.apply(fx.update(text.id, ElementChanges(rotation = 2.0), author = fx.system))
        assertEquals(text.copy(rotation = 2.0), session.snapshot().board.pages.single().elements[1])
    }

    @Test
    fun `sequences satisfy draw-undo-redo-rebuild, redo clear on new op, and three-erase undo`() {
        val strokeA = fx.stroke("ink.default")
        val strokeB = fx.stroke("ink.blue")
        val ops = mutableListOf<CanvasOp>(fx.createPage(fx.page0, 0, author = fx.system))
        val session = UndoRedoHistory.Session(fx.boardId).also { ops.forEach(it::apply) }
        fun pushUndo() = fx.undo(session).also { ops += it }
        fun pushRedo() = fx.redo(session).also { ops += it }

        // Sequence 1: draw A, draw B, undo, undo, redo -> rebuild: B redoable, A undoable.
        ops += fx.add(fx.page0, strokeA).also(session::apply)
        ops += fx.add(fx.page0, strokeB).also(session::apply)
        pushUndo()
        pushUndo()
        pushRedo()

        val rebuilt = UndoRedoHistory.rebuild(fx.boardId, ops)
        assertEquals(listOf<Element>(strokeA), rebuilt.board.pages.single().elements)
        assertTrue(rebuilt.canUndo && rebuilt.canRedo)
        assertEquals(
            strokeA.id,
            (rebuilt.nextUndo!!.toCanvasOp(fx.ids.nextOpId(), fx.tick()) as CanvasOp.RemoveElement).elementId,
        )
        assertEquals(
            strokeB,
            (rebuilt.nextRedo!!.toCanvasOp(fx.ids.nextOpId(), fx.tick()) as CanvasOp.AddElement).element,
        )

        // Sequence 2: drawing C from undone state clears redo stack.
        session.apply(fx.add(fx.page0, fx.stroke("ink.red")))
        assertFalse(session.snapshot().canRedo)

        // Sequence 3: erasing three strokes requires three undos to restore all three.
        val eFx = HistoryFixture()
        val eSession = eFx.sessionWithSystemPage()
        val triples = listOf("ink.default", "ink.blue", "ink.green").map { eFx.stroke(it) }
        triples.forEach { eSession.apply(eFx.add(eFx.page0, it)) }
        triples.forEach { eSession.apply(eFx.remove(eFx.page0, it.id)) }
        assertTrue(eSession.snapshot().board.pages.single().elements.isEmpty())
        eFx.undo(eSession)
        assertEquals(listOf<Element>(triples[2]), eSession.snapshot().board.pages.single().elements)
        eFx.undo(eSession)
        assertEquals(listOf<Element>(triples[1], triples[2]), eSession.snapshot().board.pages.single().elements)
        eFx.undo(eSession)
        assertEquals(triples, eSession.snapshot().board.pages.single().elements)
    }

    @Test
    fun `system first page stays off stacks, ai ops are teacher-undoable, and ai attribution survives undo-redo`() {
        val empty = FixtureBoards.emptyBoardOps()
        val emptySnap = UndoRedoHistory.rebuild(empty.first().boardId, empty)
        assertFalse(emptySnap.canUndo || emptySnap.canRedo)

        val aiStroke = fx.stroke("ink.blue")
        val aiPage = fx.ids.nextPageId()
        val session = UndoRedoHistory.Session(fx.boardId).apply {
            apply(fx.createPage(fx.page0, 0, author = fx.system))
            apply(fx.add(fx.page0, aiStroke, author = fx.ai))
            apply(fx.createPage(aiPage, 1, author = fx.ai))
        }
        val aiSnap = session.snapshot()
        assertTrue(aiSnap.canUndo && !aiSnap.canRedo)
        assertEquals(setOf(aiStroke.id), aiSnap.aiAuthoredElementIds)

        val undoPage = aiSnap.nextUndo!!.toCanvasOp(fx.ids.nextOpId(), fx.tick(), fx.teacher).also(session::apply)
        assertTrue(undoPage is CanvasOp.RemovePage && undoPage.author == fx.teacher)
        val undoStroke = session.snapshot().nextUndo!!
            .toCanvasOp(fx.ids.nextOpId(), fx.tick(), fx.teacher)
            .also(session::apply)
        assertTrue(undoStroke is CanvasOp.RemoveElement && undoStroke.author == fx.teacher)
        assertFalse(session.snapshot().canUndo)
        assertTrue(session.snapshot().aiAuthoredElementIds.isEmpty())

        // Redoing the teacher's undo restores the element and keeps derived AI attribution intact.
        session.snapshot().nextRedo!!.toCanvasOp(fx.ids.nextOpId(), fx.tick(), fx.teacher).also(session::apply)
        assertEquals(setOf(aiStroke.id), session.snapshot().aiAuthoredElementIds)
        assertFailsWith<IllegalArgumentException> {
            session.apply(fx.remove(fx.page0, aiStroke.id, author = fx.ai, reverts = undoStroke.opId))
        }

        FixtureBoards.allNamed().values.forEach { ops ->
            assertEquals(
                BoardReducer.reduce(ops.first().boardId, ops),
                UndoRedoHistory.rebuild(ops.first().boardId, ops).board,
            )
        }
        val severalOps = FixtureBoards.severalPagesOps()
        val severalSnap = UndoRedoHistory.rebuild(severalOps.first().boardId, severalOps)
        assertTrue(severalSnap.canUndo && severalSnap.canRedo)
        assertEquals(severalOps.last(), severalSnap.nextRedo?.revertedOp)
    }

    @Test
    fun `validator rejects invalid revertsOpId, author, inverse payload, and id reuse atomically`() {
        val (s1, s2, p1) = Triple(fx.stroke("ink.default"), fx.stroke("ink.blue"), fx.ids.nextPageId())
        val sysCreate = fx.createPage(fx.page0, 0, author = fx.system)
        val aiAdd = fx.add(fx.page0, fx.stroke("ink.green"), author = fx.ai)
        val (addS1, addS2) = fx.add(fx.page0, s1) to fx.add(fx.page0, s2)
        val createP1 = fx.createPage(p1, 1, bg = PageBackground.DOTS, title = "Warmup")
        val base = listOf(sysCreate, aiAdd, addS1, addS2, createP1)
        val session = UndoRedoHistory.Session(fx.boardId).also { base.forEach(it::apply) }
        val undoP1 = fx.undo(session)
        val prefix = base + undoP1
        val expectedRedoP1 = session.snapshot().nextRedo!!.toCanvasOp(fx.ids.nextOpId(), fx.tick())
        val expectedSnap = session.snapshot()
        val otherTeacher = Author.Teacher(fx.ids.nextUserId())

        val invalidOps = listOf(
            fx.remove(fx.page0, s1.id, reverts = fx.ids.nextOpId()),
            fx.remove(fx.page0, s1.id, reverts = addS1.opId),
            fx.removePage(fx.page0, reverts = sysCreate.opId),
            fx.remove(fx.page0, aiAdd.element.id, reverts = aiAdd.opId),
            fx.remove(fx.page0, s2.id, author = fx.ai, reverts = addS2.opId),
            fx.remove(fx.page0, s2.id, author = otherTeacher, reverts = addS2.opId),
            fx.createPage(p1, 1, PageBackground.DOTS, "Warmup", otherTeacher, undoP1.opId),
            fx.add(fx.page0, s2, reverts = addS2.opId),
            fx.remove(p1, s2.id, reverts = addS2.opId),
            fx.remove(fx.page0, s1.id, reverts = addS2.opId),
            fx.createPage(p1, 1, PageBackground.PLAIN, "Warmup", reverts = undoP1.opId),
            fx.createPage(p1, 0, PageBackground.DOTS, "Warmup", reverts = undoP1.opId),
            fx.createPage(p1, 1, PageBackground.DOTS, title = null, reverts = undoP1.opId),
            fx.createPage(p1, 1, PageBackground.DOTS, "Warmup"),
            fx.add(fx.page0, s1),
            fx.remove(fx.page0, s2.id, boardId = fx.ids.nextBoardId(), reverts = addS2.opId),
        )
        invalidOps.forEach { bad ->
            assertFailsWith<IllegalArgumentException> { session.apply(bad) }
            assertFailsWith<IllegalArgumentException> { UndoRedoHistory.validateAppend(fx.boardId, prefix, bad) }
            assertFailsWith<IllegalArgumentException> {
                UndoRedoHistory.validateAppendAll(fx.boardId, prefix, listOf(expectedRedoP1, bad))
            }
        }
        assertEquals(expectedSnap, session.snapshot())

        // Non-top redoStack target and post-erase elementId reuse outside undo/redo are rejected; valid batch passes.
        fx.undo(session)
        assertFailsWith<IllegalArgumentException> {
            session.apply(fx.createPage(p1, 1, PageBackground.DOTS, "Warmup", reverts = undoP1.opId))
        }
        fx.redo(session)
        UndoRedoHistory.validateAppendAll(fx.boardId, prefix, emptyList())
        val validBatch = listOf(expectedRedoP1, fx.remove(fx.page0, s2.id))
        UndoRedoHistory.validateAppendAll(fx.boardId, prefix, validBatch)
        assertFailsWith<IllegalArgumentException> {
            UndoRedoHistory.validateAppend(fx.boardId, prefix + validBatch, fx.add(fx.page0, s2))
        }
    }

    private class HistoryFixture {
        private val clock = FakeClock()
        val ids = FakeIdGenerator(clock, Random(SEED))
        val boardId = ids.nextBoardId()
        val page0 = ids.nextPageId()
        val teacher = Author.Teacher(ids.nextUserId())
        val system = Author.System(SystemReason.TEMPLATE)
        val ai = Author.Ai(ids.nextRunId())

        fun tick(): Instant = clock.now().also { clock.advanceBy(1.milliseconds) }
        fun sessionWithSystemPage() =
            UndoRedoHistory.Session(boardId).apply { apply(createPage(page0, 0, author = system)) }
        fun undo(s: UndoRedoHistory.Session) = s.snapshot().nextUndo!!.toCanvasOp(ids.nextOpId(), tick()).also(s::apply)
        fun redo(s: UndoRedoHistory.Session) = s.snapshot().nextRedo!!.toCanvasOp(ids.nextOpId(), tick()).also(s::apply)

        fun stroke(
            token: String,
            family: BrushFamily = BrushFamily.PEN,
            size: Double = PEN_SIZE,
            rotation: Double? = null,
        ) = Element.Stroke(
            ids.nextElementId(),
            SAMPLE_BOUNDS,
            Brush(family, size, ColorToken(token)),
            listOf(StrokePoint(SAMPLE_X, SAMPLE_Y, SAMPLE_PRESSURE, 0L)),
            rotation = rotation,
        )

        fun createPage(
            pageId: PageId,
            index: Int,
            bg: PageBackground = PageBackground.PLAIN,
            title: String? = null,
            author: Author = teacher,
            reverts: OpId? = null,
        ) = CanvasOp.CreatePage(ids.nextOpId(), boardId, pageId, author, PageSpec(index, bg, title), tick(), reverts)

        fun removePage(pageId: PageId, reverts: OpId? = null) =
            CanvasOp.RemovePage(ids.nextOpId(), boardId, pageId, teacher, tick(), reverts)

        fun add(pageId: PageId, element: Element, author: Author = teacher, reverts: OpId? = null) =
            CanvasOp.AddElement(ids.nextOpId(), boardId, pageId, author, element, tick(), reverts)

        fun remove(
            pageId: PageId,
            elementId: ElementId,
            boardId: BoardId = this.boardId,
            author: Author = teacher,
            reverts: OpId? = null,
        ) = CanvasOp.RemoveElement(ids.nextOpId(), boardId, pageId, author, elementId, tick(), reverts)

        fun update(elementId: ElementId, changes: ElementChanges, author: Author = teacher) =
            CanvasOp.UpdateElement(ids.nextOpId(), boardId, page0, author, elementId, changes, tick())
    }

    private companion object {
        const val SEED = 909L
        const val PEN_SIZE = 4.0
        const val HIGHLIGHTER_SIZE = 24.0
        const val UPDATED_TEXT_SIZE = 28.0
        const val INITIAL_ROTATION = 10.0
        const val UPDATED_ROTATION = 25.0
        const val SAMPLE_X = 12.0
        const val SAMPLE_Y = 24.0
        const val SAMPLE_PRESSURE = 0.6
        val INK_DEFAULT = ColorToken("ink.default")
        val INK_BLUE = ColorToken("ink.blue")
        val INK_RED = ColorToken("ink.red")
        val HIGHLIGHT_YELLOW = ColorToken("highlight.yellow")
        val SAMPLE_BOUNDS = Bounds(10.0, 20.0, 40.0, 12.0)
        val UPDATED_BOUNDS = Bounds(50.0, 60.0, 90.0, 30.0)
    }
}
