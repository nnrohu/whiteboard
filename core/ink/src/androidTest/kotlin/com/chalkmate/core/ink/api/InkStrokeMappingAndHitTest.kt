package com.chalkmate.core.ink.api

import androidx.ink.brush.BrushFamily
import androidx.ink.brush.InputToolType
import androidx.ink.brush.SelfOverlap
import androidx.ink.brush.StockBrushes
import androidx.ink.strokes.MutableStrokeInputBatch
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.chalkmate.core.model.Author
import com.chalkmate.core.model.Board
import com.chalkmate.core.model.BoardId
import com.chalkmate.core.model.BoardReducer
import com.chalkmate.core.model.Bounds
import com.chalkmate.core.model.CanvasOp
import com.chalkmate.core.model.CanvasOpJson
import com.chalkmate.core.model.ColorToken
import com.chalkmate.core.model.Element
import com.chalkmate.core.model.ElementId
import com.chalkmate.core.model.OpId
import com.chalkmate.core.model.Page
import com.chalkmate.core.model.PageId
import com.chalkmate.core.model.StrokePoint
import com.chalkmate.core.model.StrokeSplitter
import com.chalkmate.core.model.TextFont
import com.chalkmate.core.model.TextStyle
import com.chalkmate.core.model.UserId
import com.chalkmate.core.testing.api.FixtureBoards
import org.junit.Test
import org.junit.runner.RunWith
import kotlin.test.assertEquals
import kotlin.test.assertTrue
import kotlin.time.Instant
import androidx.ink.strokes.Stroke as InkStroke
import com.chalkmate.core.model.Brush as ModelBrush
import com.chalkmate.core.model.BrushFamily as ModelBrushFamily

@RunWith(AndroidJUnit4::class)
class InkStrokeMappingAndHitTest {
    private var nextId: Int = 1

    private fun allocateElementId(): ElementId = ElementId("e_${nextId++}")

    @Test
    fun penStrokeMapsWithSize4PressureAndJsonRoundTrip() {
        val wetBrush = InkBrushes.createWetInkBrush(ModelBrushFamily.PEN, opaqueColorArgb = 0xFF1D4ED8.toInt())
        assertEquals(StockBrushes.pressurePen(), wetBrush.family)
        assertEquals(4f, wetBrush.size)

        val transform = InkPageTransform.fromCanvasSize(widthPx = 800f, heightPx = 450f)
        val batch = MutableStrokeInputBatch().apply {
            add(type = InputToolType.STYLUS, x = 100f, y = 100f, elapsedTimeMillis = 120L, pressure = 0.25f)
            add(type = InputToolType.STYLUS, x = 200f, y = 150f, elapsedTimeMillis = 136L, pressure = 0.65f)
            add(type = InputToolType.STYLUS, x = 300f, y = 175f, elapsedTimeMillis = 152L, pressure = 0.90f)
        }
        val inkStroke = InkStroke(wetBrush, batch)
        val converted = InkStrokeMapper.toModelStrokes(
            inkStroke = inkStroke,
            colorToken = ColorToken("ink.blue"),
            transform = transform,
            idProvider = ::allocateElementId,
        )

        val stroke = converted.single()
        assertEquals(ModelBrush(ModelBrushFamily.PEN, 4.0, ColorToken("ink.blue")), stroke.brush)
        assertEquals(listOf(0L, 16L, 32L), stroke.points.map { it.t })
        assertEquals(200.0, stroke.points[0].x)
        assertEquals(200.0, stroke.points[0].y)
        assertEquals(600.0, stroke.points[2].x)
        assertEquals(350.0, stroke.points[2].y)
        assertEquals(0.25f.toDouble(), stroke.points[0].p)
        assertEquals(0.65f.toDouble(), stroke.points[1].p)
        assertEquals(0.90f.toDouble(), stroke.points[2].p)
        assertEquals(Bounds(200.0, 200.0, 400.0, 150.0), stroke.bounds)

        val op = CanvasOp.AddElement(
            opId = OpId("01J9ZQ4X7M2K8B3N5P6R7S8T9W"),
            boardId = BoardId("b_1"),
            pageId = PageId("p_1"),
            author = Author.Teacher(UserId("u_1")),
            element = stroke,
            createdAt = Instant.parse("2026-12-19T00:00:00Z"),
        )
        assertEquals(op, CanvasOpJson.decodeOp(CanvasOpJson.encodeOp(op)))
        assertEquals(stroke, CanvasOpJson.decodeElement(CanvasOpJson.encodeElement(stroke)))
    }

    @Test
    fun highlighterMapsWithSize24SelfOverlapDiscardAndWetAlpha() {
        val wetHighlighter = InkBrushes.createWetInkBrush(
            family = ModelBrushFamily.HIGHLIGHTER,
            opaqueColorArgb = 0xFFFEF08A.toInt(),
        )
        val expectedFamily: BrushFamily = StockBrushes.highlighter(SelfOverlap.DISCARD)
        assertEquals(expectedFamily, wetHighlighter.family)
        assertEquals(24f, wetHighlighter.size)
        val wetAlpha = (wetHighlighter.colorIntArgb ushr 24) and 0xFF
        assertTrue(wetAlpha in 106..108, "Expected ~0.42 alpha byte, got $wetAlpha")

        val batch = MutableStrokeInputBatch().apply {
            add(InputToolType.TOUCH, x = 100f, y = 300f, elapsedTimeMillis = 50L)
            add(InputToolType.TOUCH, x = 400f, y = 300f, elapsedTimeMillis = 70L)
        }
        val modelStroke = InkStrokeMapper.toModelStrokes(
            inkStroke = InkStroke(wetHighlighter, batch),
            colorToken = ColorToken("highlight.yellow"),
            idProvider = ::allocateElementId,
        ).single()

        assertEquals(ModelBrush(ModelBrushFamily.HIGHLIGHTER, 24.0, ColorToken("highlight.yellow")), modelStroke.brush)
        assertTrue(modelStroke.points.all { it.p == null })
        assertEquals(listOf(0L, 20L), modelStroke.points.map { it.t })
        assertEquals(modelStroke, CanvasOpJson.decodeElement(CanvasOpJson.encodeElement(modelStroke)))
    }

    @Test
    fun longInkStrokeSplitsIntoSchemaValidPartsAndRoundTripsThroughInkMesh() {
        val inkBrush = InkBrushes.createInkBrush(ModelBrushFamily.PEN)
        val batch = MutableStrokeInputBatch()
        repeat(10_500) { i ->
            batch.add(
                type = InputToolType.STYLUS,
                x = 20f + (i * 0.1f),
                y = 200f,
                elapsedTimeMillis = 100L + i * 2L,
                pressure = 0.5f,
            )
        }
        val parts = InkStrokeMapper.toModelStrokes(
            inkStroke = InkStroke(inkBrush, batch),
            colorToken = ColorToken("ink.default"),
            idProvider = ::allocateElementId,
        )
        assertEquals(listOf(10_000, 501), parts.map { it.points.size })
        assertEquals(parts[0].points.last().x, parts[1].points.first().x)
        assertEquals(0L, parts[1].points.first().t)

        val rebuilt = InkStrokeMapper.toInkStroke(parts[1])
        assertTrue(rebuilt.shape.getRenderGroupCount() > 0)

        val ops = FixtureBoards.onePageOfStrokesOps()
        val reducedBoard = BoardReducer.reduce(ops.first().boardId, ops)
        reducedBoard.pages.single().elements.filterIsInstance<Element.Stroke>().forEach { sample ->
            val asInk = InkStrokeMapper.toInkStroke(sample)
            assertEquals(sample.points.size, asInk.inputs.size)
        }
    }

    @Test
    fun eraserHitTestFindsTouchedCurrentPageStrokesAndIgnoresOtherPages() {
        val penBrush = ModelBrush(ModelBrushFamily.PEN, 4.0, ColorToken("ink.default"))
        val hlBrush = ModelBrush(ModelBrushFamily.HIGHLIGHTER, 24.0, ColorToken("highlight.yellow"))

        val s1 = makeModelStroke("e_hitPen", penBrush, listOf(100.0 to 200.0, 300.0 to 200.0))
        val s2 = makeModelStroke("e_hitHl", hlBrush, listOf(150.0 to 300.0, 250.0 to 300.0))
        val s3Dot = makeModelStroke("e_hitDot", penBrush, listOf(600.0 to 600.0))
        val s4Far = makeModelStroke("e_far", penBrush, listOf(1_200.0 to 700.0, 1_400.0 to 700.0))
        val sDup = Element.Stroke(
            id = ElementId("e_dup"),
            bounds = Bounds(900.0, 200.0, 60.0, 0.0),
            brush = penBrush,
            points = listOf(
                StrokePoint(900.0, 200.0, p = 0.5, t = 0L),
                StrokePoint(900.0, 200.0, p = 0.5, t = 0L),
                StrokePoint(960.0, 200.0, p = 0.5, t = 8L),
            ),
        )
        val textElement = Element.Text(
            id = ElementId("e_text"),
            bounds = Bounds(180.0, 180.0, 60.0, 60.0),
            text = "y = mx + b",
            style = TextStyle(TextFont.HAND, ColorToken("ink.default")),
        )
        val sOtherPage = makeModelStroke("e_otherPage", penBrush, listOf(100.0 to 200.0, 300.0 to 200.0))

        val page1Id = PageId("p_1")
        val page2Id = PageId("p_2")
        val board = Board(
            id = BoardId("b_test"),
            pages = listOf(
                Page(page1Id, elements = listOf(s1, textElement, s2, s3Dot, s4Far, sDup)),
                Page(page2Id, elements = listOf(sOtherPage)),
            ),
        )

        val tolerance = InkPageTransform.fromCanvasSize(800f, 450f).dpToPageUnits(density = 2f) // 48f page units
        val dragged = EraserHitTester.findTouchedStrokeIds(
            board = board,
            currentPageId = page1Id,
            fromX = 200f,
            fromY = 180f,
            toX = 200f,
            toY = 320f,
            tolerancePageUnits = tolerance,
        )
        assertEquals(listOf(s1.id, s2.id), dragged)

        val tappedNearDot = EraserHitTester.findTouchedStrokeIds(
            board = board,
            currentPageId = page1Id,
            x = 630f,
            y = 600f,
            tolerancePageUnits = tolerance,
        )
        assertEquals(listOf(s3Dot.id), tappedNearDot)

        assertEquals(emptyList(), EraserHitTester.findTouchedStrokeIds(board, page1Id, 700f, 600f, tolerance))
        assertEquals(listOf(s1.id), EraserHitTester.findTouchedStrokeIds(board, page1Id, 200f, 200f, 0f))
        assertEquals(listOf(s2.id), EraserHitTester.findTouchedStrokeIds(board, page1Id, 200f, 250f, 200f, 350f, 0f))

        val prebuilt = mapOf(
            s1.id to InkStrokeMapper.toInkStroke(s1),
            sDup.id to InkStrokeMapper.toInkStroke(sDup),
        )
        assertEquals(
            listOf(sDup.id),
            EraserHitTester.findTouchedStrokeIds(prebuilt, 930f, 190f, 930f, 210f, tolerance),
        )
    }

    private fun makeModelStroke(id: String, brush: ModelBrush, coords: List<Pair<Double, Double>>): Element.Stroke {
        val points = coords.mapIndexed { idx, (x, y) -> StrokePoint(x = x, y = y, p = 0.5, t = idx * 8L) }
        return Element.Stroke(
            id = ElementId(id),
            bounds = StrokeSplitter.computeBounds(points),
            brush = brush,
            points = points,
        )
    }
}
