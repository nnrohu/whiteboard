package com.chalkmate.core.model

import org.junit.jupiter.api.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

class LassoHitTestTest {
    private val squareLasso = listOf(
        pt(100.0, 100.0, 0L),
        pt(300.0, 100.0, 1L),
        pt(300.0, 300.0, 2L),
        pt(100.0, 300.0, 3L),
    )

    @Test
    fun `selects enclosed point, boundary point, and crossing segment while ignoring outside and non-strokes`() {
        val enclosed = stroke("e_in", listOf(pt(150.0, 150.0, 0L), pt(200.0, 200.0, 10L)))
        val onBoundary = stroke("e_edge", listOf(pt(100.0, 200.0, 0L)))
        val crossing = stroke("e_cross", listOf(pt(50.0, 200.0, 0L), pt(350.0, 200.0, 10L)))
        val outside = stroke("e_out", listOf(pt(400.0, 400.0, 0L), pt(500.0, 450.0, 10L)))
        val text = Element.Text(
            id = ElementId("e_text"),
            bounds = Bounds(120.0, 120.0, 100.0, 40.0),
            text = "Hello",
            style = TextStyle(TextFont.PRINT, ColorToken("ink.default")),
        )
        val shape = Element.Shape(
            id = ElementId("e_shape"),
            bounds = Bounds(120.0, 120.0, 80.0, 80.0),
            shape = ShapeKind.RECTANGLE,
            style = ShapeStyle(ColorToken("ink.default")),
        )

        val selected = LassoHitTest.selectStrokes(
            elements = listOf(outside, enclosed, text, onBoundary, shape, crossing),
            polygon = squareLasso,
        )
        assertEquals(listOf(enclosed.id, onBoundary.id, crossing.id), selected)
    }

    @Test
    fun `concave polygon respects notch and degenerate polygon returns empty`() {
        // U-shaped polygon spanning x in [0, 300], y in [0, 300] with notch x in [100, 200], y in [0, 200].
        val uShape = listOf(
            pt(0.0, 0.0, 0L),
            pt(100.0, 0.0, 1L),
            pt(100.0, 200.0, 2L),
            pt(200.0, 200.0, 3L),
            pt(200.0, 0.0, 4L),
            pt(300.0, 0.0, 5L),
            pt(300.0, 300.0, 6L),
            pt(0.0, 300.0, 7L),
        )
        val inNotch = stroke("e_notch", listOf(pt(150.0, 100.0, 0L)))
        val inLeftArm = stroke("e_arm", listOf(pt(50.0, 100.0, 0L)))
        assertEquals(listOf(inLeftArm.id), LassoHitTest.selectStrokes(listOf(inNotch, inLeftArm), uShape))

        assertTrue(LassoHitTest.selectStrokes(listOf(inLeftArm), emptyList()).isEmpty())
        assertTrue(LassoHitTest.selectStrokes(listOf(inLeftArm), listOf(pt(0.0, 0.0, 0L))).isEmpty())
        assertTrue(
            LassoHitTest.selectStrokes(listOf(inLeftArm), listOf(pt(0.0, 0.0, 0L), pt(100.0, 100.0, 1L))).isEmpty(),
        )
    }

    private fun pt(x: Double, y: Double, t: Long) = StrokePoint(x = x, y = y, p = 0.5, t = t)

    private fun stroke(id: String, points: List<StrokePoint>) = Element.Stroke(
        id = ElementId(id),
        bounds = StrokeSplitter.computeBounds(points),
        brush = Brush(BrushFamily.PEN, 4.0, ColorToken("ink.default")),
        points = points,
    )
}
