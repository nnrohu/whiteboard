package com.chalkmate.core.model

import com.chalkmate.core.testing.api.FakeBoardRepository
import com.chalkmate.core.testing.api.FakeClock
import com.chalkmate.core.testing.api.FakeIdGenerator
import com.chalkmate.core.testing.api.FixtureBoards
import kotlinx.coroutines.test.runTest
import org.junit.jupiter.api.DynamicTest
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.TestFactory
import kotlin.random.Random
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertNull
import kotlin.time.Duration.Companion.milliseconds
import kotlin.time.Instant

class BoardReducerTest {
    @TestFactory
    fun `replaying every fixture board twice yields equal boards and matches FakeBoardRepository`(): List<DynamicTest> =
        FixtureBoards.allNamed().entries.map { (name, ops) ->
            DynamicTest.dynamicTest(name) {
                runTest {
                    val boardId = ops.first().boardId
                    val first = BoardReducer.reduce(boardId, ops)
                    val second = BoardReducer.reduce(boardId, ops)
                    assertEquals(first, second)

                    val incremental = BoardReducer.Session(boardId).apply { ops.forEach(::apply) }.snapshot()
                    assertEquals(first, incremental)
                    assertEquals(FakeBoardRepository(ops).getBoard(boardId), first)
                }
            }
        }

    @Test
    fun `empty op log reduces to an empty board`() {
        val boardId = BoardId("b_empty")
        assertEquals(Board(boardId), BoardReducer.reduce(boardId, emptyList()))
    }

    @Test
    fun `re-added stroke returns to original stacking position under highlighter`() {
        val fx = ReducerFixture()
        val penA = fx.penStroke("ink.default")
        val highlighterB = fx.highlighterStroke("highlight.pink")
        val penC = fx.penStroke("ink.blue")
        val eraseA = fx.removeElement(fx.page0, penA.id)

        val ops = listOf(
            fx.createPage(fx.page0, 0, system = true),
            fx.addElement(fx.page0, penA),
            fx.addElement(fx.page0, highlighterB),
            fx.addElement(fx.page0, penC),
            eraseA,
            fx.addElement(fx.page0, penA, revertsOpId = eraseA.opId),
        )

        val board = BoardReducer.reduce(fx.boardId, ops)
        assertEquals(listOf<Element>(penA, highlighterB, penC), board.pages.single().elements)
    }

    @Test
    fun `re-added page returns to its earlier index and metadata`() {
        val fx = ReducerFixture()
        val page1 = fx.ids.nextPageId()
        val page2 = fx.ids.nextPageId()
        val session = BoardReducer.Session(fx.boardId)

        session.apply(fx.createPage(fx.page0, 0, system = true))
        session.apply(fx.createPage(page1, 1, bg = PageBackground.RULED, title = "Notes"))
        session.apply(fx.createPage(page2, 2, bg = PageBackground.GRID))

        val specBeforeRemove = session.pageSpecOf(page1)
        assertEquals(PageSpec(1, PageBackground.RULED, "Notes"), specBeforeRemove)

        val removeP1 = fx.removePage(page1)
        session.apply(removeP1)
        assertEquals(listOf(fx.page0, page2), session.snapshot().pages.map { it.id })
        assertNull(session.pageSpecOf(page1))
        assertEquals(1, session.pageSpecOf(page2)?.index)

        val spec = requireNotNull(specBeforeRemove)
        session.apply(
            fx.createPage(page1, spec.index, bg = spec.background, title = spec.title, reverts = removeP1.opId),
        )
        val restored = session.snapshot()
        assertEquals(listOf(fx.page0, page1, page2), restored.pages.map { it.id })
        assertEquals(PageBackground.RULED, restored.pages[1].background)
        assertEquals("Notes", restored.pages[1].title)
    }

    @Test
    fun `updates stroke, text, and shape while preserving stacking order`() {
        val fx = ReducerFixture()
        val stroke = fx.penStroke("ink.default")
        val text = Element.Text(fx.ids.nextElementId(), SAMPLE_BOUNDS, "Old", TextStyle(TextFont.HAND, INK_DEFAULT))
        val shape = Element.Shape(fx.ids.nextElementId(), SAMPLE_BOUNDS, ShapeKind.RECTANGLE, ShapeStyle(INK_DEFAULT))
        val newBounds = Bounds(20.0, 30.0, 80.0, 40.0)
        val newTextStyle = TextStyle(TextFont.PRINT, ColorToken("ink.blue"), size = UPDATED_TEXT_SIZE)
        val newShapeStyle = ShapeStyle(ColorToken("ink.red"), ColorToken("highlight.yellow"), strokeWidth = 2.0)

        val ops = listOf(
            fx.createPage(fx.page0, 0, system = true),
            fx.addElement(fx.page0, stroke),
            fx.addElement(fx.page0, text),
            fx.addElement(fx.page0, shape),
            fx.update(fx.page0, stroke.id, ElementChanges(bounds = newBounds, rotation = ROTATION_DEGREES)),
            fx.update(fx.page0, text.id, ElementChanges(text = "New", style = newTextStyle)),
            fx.update(fx.page0, shape.id, ElementChanges(shape = ShapeKind.ELLIPSE, style = newShapeStyle)),
        )

        val updated = BoardReducer.reduce(fx.boardId, ops).pages.single().elements
        assertEquals(listOf(stroke.id, text.id, shape.id), updated.map { it.id })
        assertEquals(stroke.copy(bounds = newBounds, rotation = ROTATION_DEGREES), updated[0])
        assertEquals(text.copy(text = "New", style = newTextStyle), updated[1])
        assertEquals(shape.copy(shape = ShapeKind.ELLIPSE, style = newShapeStyle), updated[2])
    }

    @Test
    fun `updates equation and image while preserving stacking order`() {
        val fx = ReducerFixture()
        val equation = Element.Equation(
            fx.ids.nextElementId(),
            SAMPLE_BOUNDS,
            "x = 1",
            TextStyle(TextFont.PRINT, INK_DEFAULT),
        )
        val image = Element.Image(fx.ids.nextElementId(), SAMPLE_BOUNDS, AssetId("a_leaf01"), "Leaf")
        val newTextStyle = TextStyle(TextFont.PRINT, ColorToken("ink.blue"), size = UPDATED_TEXT_SIZE)

        val ops = listOf(
            fx.createPage(fx.page0, 0, system = true),
            fx.addElement(fx.page0, equation),
            fx.addElement(fx.page0, image),
            fx.update(fx.page0, equation.id, ElementChanges(latex = "E = mc^2", style = newTextStyle)),
            fx.update(fx.page0, image.id, ElementChanges(alt = "Stomata")),
        )

        val updated = BoardReducer.reduce(fx.boardId, ops).pages.single().elements
        assertEquals(equation.copy(latex = "E = mc^2", style = newTextStyle), updated[0])
        assertEquals(image.copy(alt = "Stomata"), updated[1])
    }

    @Test
    fun `rejects invalid structural invariants and update kinds atomically`() {
        val fx = ReducerFixture()
        val missingPageId = fx.ids.nextPageId()
        val missingElementId = fx.ids.nextElementId()
        val stroke = fx.penStroke("ink.default")
        val text = Element.Text(fx.ids.nextElementId(), SAMPLE_BOUNDS, "Hi", TextStyle(TextFont.HAND, INK_DEFAULT))
        val createOp = fx.createPage(fx.page0, 0, system = true)

        val session = BoardReducer.Session(fx.boardId)
        session.apply(createOp)
        session.apply(fx.addElement(fx.page0, stroke))
        session.apply(fx.addElement(fx.page0, text))
        val validSnapshot = session.snapshot()

        val badOps = listOf(
            CanvasOp.RemovePage(fx.ids.nextOpId(), fx.ids.nextBoardId(), fx.page0, fx.teacher, fx.tick()),
            CanvasOp.RemovePage(createOp.opId, fx.boardId, fx.page0, fx.teacher, fx.tick()),
            fx.createPage(fx.page0, 1),
            fx.createPage(missingPageId, 2),
            fx.removePage(missingPageId),
            fx.addElement(fx.page0, stroke),
            fx.addElement(missingPageId, fx.penStroke("ink.blue")),
            fx.removeElement(fx.page0, missingElementId),
            fx.update(fx.page0, missingElementId, ElementChanges(rotation = 0.0)),
            fx.update(fx.page0, stroke.id, ElementChanges(text = "wrong kind")),
            fx.update(fx.page0, text.id, ElementChanges(style = ShapeStyle(INK_DEFAULT))),
        )
        badOps.forEach { op -> assertFailsWith<IllegalArgumentException> { session.apply(op) } }
        assertEquals(validSnapshot, session.snapshot())
        assertEquals(stroke, session.elementOf(fx.page0, stroke.id))
        assertNull(session.elementOf(missingPageId, stroke.id))
    }

    private class ReducerFixture {
        private val clock = FakeClock()
        val ids = FakeIdGenerator(clock, Random(TEST_SEED))
        val boardId = ids.nextBoardId()
        val page0 = ids.nextPageId()
        val teacher = Author.Teacher(ids.nextUserId())

        fun tick(): Instant = clock.now().also { clock.advanceBy(1.milliseconds) }

        fun penStroke(token: String) = Element.Stroke(
            ids.nextElementId(),
            SAMPLE_BOUNDS,
            Brush(BrushFamily.PEN, PEN_SIZE, ColorToken(token)),
            listOf(StrokePoint(SAMPLE_X, SAMPLE_Y, SAMPLE_PRESSURE, 0L)),
        )

        fun highlighterStroke(token: String) = Element.Stroke(
            ids.nextElementId(),
            SAMPLE_BOUNDS,
            Brush(BrushFamily.HIGHLIGHTER, HIGHLIGHTER_SIZE, ColorToken(token)),
            listOf(StrokePoint(SAMPLE_X, SAMPLE_Y, SAMPLE_PRESSURE, 0L)),
        )

        fun createPage(
            pageId: PageId,
            index: Int,
            bg: PageBackground = PageBackground.PLAIN,
            title: String? = null,
            system: Boolean = false,
            reverts: OpId? = null,
        ) = CanvasOp.CreatePage(
            ids.nextOpId(),
            boardId,
            pageId,
            if (system) Author.System(SystemReason.TEMPLATE) else teacher,
            PageSpec(index, bg, title),
            tick(),
            revertsOpId = reverts,
        )

        fun removePage(pageId: PageId) = CanvasOp.RemovePage(ids.nextOpId(), boardId, pageId, teacher, tick())

        fun addElement(pageId: PageId, element: Element, revertsOpId: OpId? = null) =
            CanvasOp.AddElement(ids.nextOpId(), boardId, pageId, teacher, element, tick(), revertsOpId)

        fun removeElement(pageId: PageId, elementId: ElementId) =
            CanvasOp.RemoveElement(ids.nextOpId(), boardId, pageId, teacher, elementId, tick())

        fun update(pageId: PageId, elementId: ElementId, changes: ElementChanges) =
            CanvasOp.UpdateElement(ids.nextOpId(), boardId, pageId, teacher, elementId, changes, tick())
    }

    private companion object {
        const val TEST_SEED = 707L
        const val PEN_SIZE = 4.0
        const val HIGHLIGHTER_SIZE = 24.0
        const val UPDATED_TEXT_SIZE = 32.0
        const val ROTATION_DEGREES = 15.0
        const val SAMPLE_X = 10.0
        const val SAMPLE_Y = 20.0
        const val SAMPLE_PRESSURE = 0.5
        val INK_DEFAULT = ColorToken("ink.default")
        val SAMPLE_BOUNDS = Bounds(10.0, 20.0, 40.0, 12.0)
    }
}
