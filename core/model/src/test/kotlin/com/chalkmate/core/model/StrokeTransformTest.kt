package com.chalkmate.core.model

import org.junit.jupiter.api.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertNull

class StrokeTransformTest {
    @Test
    fun `combinedBounds returns union across elements or null for empty list`() {
        assertNull(StrokeTransform.combinedBounds(emptyList()))

        val s1 = sampleStroke("e_1", listOf(StrokePoint(100.0, 200.0, 0.4, 0L), StrokePoint(150.0, 260.0, 0.6, 10L)))
        val t1 = Element.Text(
            id = ElementId("e_2"),
            bounds = Bounds(x = 80.0, y = 240.0, w = 220.0, h = 60.0),
            text = "Title",
            style = TextStyle(TextFont.PRINT, ColorToken("ink.default")),
        )
        assertEquals(Bounds(x = 80.0, y = 200.0, w = 220.0, h = 100.0), StrokeTransform.combinedBounds(listOf(s1, t1)))
    }

    @Test
    fun `clampDelta keeps combined bounds inside page coordinates and handles oversized bounds`() {
        val box = Bounds(x = 100.0, y = 200.0, w = 300.0, h = 150.0)
        assertEquals(PageDelta(50.0, -30.0), StrokeTransform.clampDelta(box, 50.0, -30.0))
        assertEquals(PageDelta(-100.0, -200.0), StrokeTransform.clampDelta(box, -500.0, -500.0))
        assertEquals(PageDelta(1200.0, 550.0), StrokeTransform.clampDelta(box, 2000.0, 2000.0))

        val oversized = Bounds(x = 0.0, y = 0.0, w = Page.WIDTH + 50.0, h = Page.HEIGHT + 20.0)
        assertEquals(PageDelta(0.0, 0.0), StrokeTransform.clampDelta(oversized, 100.0, -40.0))

        assertFailsWith<IllegalArgumentException> { StrokeTransform.clampDelta(box, Double.NaN, 0.0) }
        assertFailsWith<IllegalArgumentException> { PageDelta(Double.POSITIVE_INFINITY, 0.0) }
    }

    @Test
    fun `translateChanges shifts bounds and all points while preserving pressure and time`() {
        val stroke = sampleStroke(
            id = "e_move",
            points = listOf(
                StrokePoint(x = 10.0, y = 20.0, p = 0.25, t = 0L),
                StrokePoint(x = 40.0, y = 55.0, p = null, t = 18L),
            ),
        )
        val changes = StrokeTransform.translateChanges(stroke, dx = 15.5, dy = -5.0)
        assertEquals(Bounds(x = 25.5, y = 15.0, w = 30.0, h = 35.0), changes.bounds)
        assertEquals(
            listOf(
                StrokePoint(x = 25.5, y = 15.0, p = 0.25, t = 0L),
                StrokePoint(x = 55.5, y = 50.0, p = null, t = 18L),
            ),
            changes.points,
        )
        assertNull(changes.brush)
        assertNull(changes.rotation)
    }

    @Test
    fun `duplicateOffset uses default offset when space allows and flips or clamps near edges`() {
        val middle = Bounds(x = 200.0, y = 200.0, w = 100.0, h = 80.0)
        assertEquals(PageDelta(24.0, 24.0), StrokeTransform.duplicateOffset(middle))

        val bottomRight = Bounds(x = 1540.0, y = 850.0, w = 50.0, h = 45.0)
        assertEquals(PageDelta(-24.0, -24.0), StrokeTransform.duplicateOffset(bottomRight))

        val nearlyFullRight = Bounds(x = 0.0, y = 0.0, w = 1590.0, h = 890.0)
        assertEquals(PageDelta(10.0, 10.0), StrokeTransform.duplicateOffset(nearlyFullRight))

        val nearlyFullLeft = Bounds(x = 10.0, y = 10.0, w = 1590.0, h = 890.0)
        assertEquals(PageDelta(-10.0, -10.0), StrokeTransform.duplicateOffset(nearlyFullLeft))

        assertFailsWith<IllegalArgumentException> { StrokeTransform.duplicateOffset(middle, -1.0) }
    }

    private fun sampleStroke(id: String, points: List<StrokePoint>) = Element.Stroke(
        id = ElementId(id),
        bounds = StrokeSplitter.computeBounds(points),
        brush = Brush(BrushFamily.PEN, 4.0, ColorToken("ink.default")),
        points = points,
    )
}
