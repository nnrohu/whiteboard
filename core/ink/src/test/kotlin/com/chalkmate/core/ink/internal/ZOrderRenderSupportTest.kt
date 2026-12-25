package com.chalkmate.core.ink.internal

import com.chalkmate.core.model.Bounds
import com.chalkmate.core.model.Brush
import com.chalkmate.core.model.BrushFamily
import com.chalkmate.core.model.ColorToken
import com.chalkmate.core.model.Element
import com.chalkmate.core.model.ElementId
import com.chalkmate.core.model.ShapeKind
import com.chalkmate.core.model.ShapeStyle
import com.chalkmate.core.model.StrokePoint
import org.junit.jupiter.api.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertIs
import kotlin.test.assertTrue

class ZOrderRenderSupportTest {
    private fun stroke(id: String) = Element.Stroke(
        id = ElementId(id),
        bounds = Bounds(0.0, 0.0, 10.0, 10.0),
        brush = Brush(BrushFamily.PEN, 4.5, ColorToken("ink.default")),
        points = listOf(StrokePoint(0.0, 0.0, t = 0L), StrokePoint(10.0, 10.0, t = 10L)),
    )

    private fun shape(id: String) = Element.Shape(
        id = ElementId(id),
        bounds = Bounds(0.0, 0.0, 20.0, 20.0),
        shape = ShapeKind.RECTANGLE,
        style = ShapeStyle(ColorToken("ink.blue")),
    )

    @Test
    fun `hasInterleavedZOrder stays false for pure strokes or strokes-before-non-strokes`() {
        val s1 = stroke("e_s1")
        val sh1 = shape("e_sh1")
        assertFalse(hasInterleavedZOrder(emptyList()))
        assertFalse(hasInterleavedZOrder(listOf(s1)))
        assertFalse(hasInterleavedZOrder(listOf(sh1)))
        assertFalse(hasInterleavedZOrder(listOf(s1, sh1)))
        assertTrue(hasInterleavedZOrder(listOf(sh1, s1)))
    }

    @Test
    fun `buildZOrderRuns groups contiguous elements in exact back-to-front order`() {
        val s1 = stroke("e_s1")
        val s2 = stroke("e_s2")
        val sh1 = shape("e_sh1")
        val eq1 = Element.Equation(
            id = ElementId("e_eq1"),
            bounds = Bounds(0.0, 0.0, 120.0, 48.0),
            latex = """\frac{1}{2}""",
            style = com.chalkmate.core.model.TextStyle(
                com.chalkmate.core.model.TextFont.PRINT,
                ColorToken("ink.blue"),
                size = 48.0,
            ),
        )
        val s3 = stroke("e_s3")
        val runs = buildZOrderRuns(listOf(s1, s2, sh1, eq1, s3))
        assertEquals(3, runs.size)
        assertEquals(listOf(s1.id, s2.id), assertIs<ZOrderRun.Strokes>(runs[0]).strokes.map(Element::id))
        assertEquals(listOf(sh1.id, eq1.id), assertIs<ZOrderRun.NonStrokes>(runs[1]).elements.map(Element::id))
        assertEquals(listOf(s3.id), assertIs<ZOrderRun.Strokes>(runs[2]).strokes.map(Element::id))
        assertTrue(hasInterleavedZOrder(listOf(eq1, s3)))
    }

    @Test
    fun `resolveVisibleOrderedElements hides erased strokes and appends pending handoff strokes`() {
        val s1 = stroke("e_s1")
        val sh1 = shape("e_sh1")
        val s2 = stroke("e_s2")
        val sPending = stroke("e_pending")
        val resolved = resolveVisibleOrderedElements(
            elements = listOf(sh1, s1, s2),
            visibleStrokes = listOf(s2, sPending),
        )
        assertEquals(listOf(sh1.id, s2.id, sPending.id), resolved.map(Element::id))
    }
}
