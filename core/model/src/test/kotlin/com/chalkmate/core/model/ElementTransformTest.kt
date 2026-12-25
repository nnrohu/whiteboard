package com.chalkmate.core.model

import org.junit.jupiter.api.Test
import kotlin.math.abs
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertNull
import kotlin.test.assertTrue

class ElementTransformTest {
    private val rect = Element.Shape(
        id = ElementId("e_shape"),
        bounds = Bounds(200.0, 100.0, 160.0, 120.0),
        shape = ShapeKind.RECTANGLE,
        style = ShapeStyle(ColorToken("ink.blue"), fill = ColorToken("ink.blue"), strokeWidth = 4.0),
    )
    private val text = Element.Text(
        id = ElementId("e_text"),
        bounds = Bounds(240.0, 140.0, 200.0, 60.0),
        text = "नमस्ते",
        style = TextStyle(TextFont.HAND, ColorToken("ink.default"), size = 36.0),
    )
    private val image = Element.Image(
        id = ElementId("e_img"),
        bounds = Bounds(500.0, 200.0, 400.0, 200.0),
        assetId = AssetId("a_img1"),
        alt = "Plant cell diagram",
    )
    private val stroke = Element.Stroke(
        id = ElementId("e_stroke"),
        bounds = Bounds(100.0, 100.0, 100.0, 50.0),
        brush = Brush(BrushFamily.PEN, 4.0, ColorToken("ink.default")),
        points = listOf(
            StrokePoint(100.0, 100.0, 0.4, 0L),
            StrokePoint(200.0, 150.0, 0.8, 20L),
        ),
    )

    @Test
    fun `selectElements hits strokes, enclosed shapes, crossing edges, and lasso inside image`() {
        val polygon = listOf(
            StrokePoint(150.0, 80.0, t = 0L),
            StrokePoint(380.0, 80.0, t = 1L),
            StrokePoint(380.0, 240.0, t = 2L),
            StrokePoint(150.0, 240.0, t = 3L),
        )
        val outside = rect.copy(id = ElementId("e_out"), bounds = Bounds(1000.0, 600.0, 80.0, 80.0))
        val selected = LassoHitTest.selectElements(listOf(stroke, rect, text, outside), polygon)
        assertEquals(listOf(stroke.id, rect.id, text.id), selected)

        val insideImagePolygon = listOf(
            StrokePoint(550.0, 250.0, t = 0L),
            StrokePoint(600.0, 250.0, t = 1L),
            StrokePoint(600.0, 300.0, t = 2L),
            StrokePoint(550.0, 300.0, t = 3L),
        )
        assertEquals(listOf(image.id), LassoHitTest.selectElements(listOf(image, outside), insideImagePolygon))
    }

    @Test
    fun `translateChanges and duplicateElement support mixed element kinds`() {
        assertEquals(Bounds(230.0, 115.0, 160.0, 120.0), ElementTransform.translateChanges(rect, 30.0, 15.0).bounds)
        assertNull(ElementTransform.translateChanges(image, 10.0, 20.0).points)

        val dupStroke = ElementTransform.duplicateElement(stroke, ElementId("e_dupS"), 24.0, 24.0) as Element.Stroke
        assertEquals(Bounds(124.0, 124.0, 100.0, 50.0), dupStroke.bounds)
        assertEquals(124.0, dupStroke.points.first().x)

        val dupImage = ElementTransform.duplicateElement(image, ElementId("e_dupI"), 24.0, 24.0) as Element.Image
        assertEquals(image.assetId, dupImage.assetId)
        assertEquals(image.alt, dupImage.alt)
        assertEquals(524.0, dupImage.bounds.x)
    }

    @Test
    fun `resizeBounds enforces minimum 24x24, page bounds clamping, and aspect ratio lock`() {
        val start = Bounds(100.0, 100.0, 200.0, 100.0)

        val shrunk = ElementTransform.resizeBounds(start, ResizeCorner.BOTTOM_RIGHT, dx = -300.0, dy = -300.0)
        assertEquals(Bounds(100.0, 100.0, 24.0, 24.0), shrunk)

        val clamped = ElementTransform.resizeBounds(start, ResizeCorner.TOP_LEFT, dx = -500.0, dy = -500.0)
        assertEquals(Bounds(0.0, 0.0, 300.0, 200.0), clamped)

        val locked = ElementTransform.resizeBounds(
            start,
            ResizeCorner.BOTTOM_RIGHT,
            dx = 200.0,
            dy = 10.0,
            lockAspectRatio = true,
        )
        assertTrue(abs((locked.w / locked.h) - 2.0) < 1e-6, "Expected 2:1 aspect ratio, got $locked")
        assertTrue(locked.x >= 0.0 && locked.y >= 0.0 && locked.x + locked.w <= Page.WIDTH)
        assertTrue(locked.y + locked.h <= Page.HEIGHT)

        val lockedMin = ElementTransform.resizeBounds(
            start,
            ResizeCorner.BOTTOM_RIGHT,
            dx = -500.0,
            dy = -500.0,
            lockAspectRatio = true,
        )
        assertTrue(lockedMin.w >= 24.0 && lockedMin.h >= 24.0)
        assertTrue(abs((lockedMin.w / lockedMin.h) - 2.0) < 1e-6)

        assertFailsWith<IllegalArgumentException> {
            ElementTransform.resizeBounds(start, ResizeCorner.BOTTOM_RIGHT, Double.NaN, 0.0)
        }
    }

    @Test
    fun `resizeChanges rescales stroke points, text size, and equation size cleanly`() {
        val from = Bounds(100.0, 100.0, 200.0, 100.0)
        val to = Bounds(100.0, 100.0, 400.0, 200.0)

        val strokeChanges = ElementTransform.resizeChanges(stroke, from, to)
        assertEquals(Bounds(100.0, 100.0, 200.0, 100.0), strokeChanges.bounds)
        assertEquals(StrokePoint(300.0, 200.0, 0.8, 20L), strokeChanges.points!!.last())

        val textChanges = ElementTransform.resizeChanges(text, from, to)
        assertEquals(72.0, (textChanges.style as TextStyle).size)

        val equation = Element.Equation(
            id = ElementId("e_eq"),
            bounds = Bounds(120.0, 120.0, 160.0, 60.0),
            latex = "x^2 + y^2",
            style = TextStyle(TextFont.PRINT, ColorToken("ink.blue"), size = 48.0),
        )
        val eqChanges = ElementTransform.resizeChanges(equation, from, to)
        assertEquals(96.0, (eqChanges.style as TextStyle).size)

        val eqPolygon = listOf(
            StrokePoint(100.0, 100.0, t = 0L),
            StrokePoint(300.0, 100.0, t = 1L),
            StrokePoint(300.0, 200.0, t = 2L),
            StrokePoint(100.0, 200.0, t = 3L),
        )
        assertEquals(listOf(equation.id), LassoHitTest.selectElements(listOf(equation), eqPolygon))

        val imageTo = Bounds(100.0, 100.0, 600.0, 300.0)
        val imageChanges = ElementTransform.resizeChanges(image, image.bounds, imageTo)
        assertEquals(imageTo, imageChanges.bounds)
        assertNull(imageChanges.style)

        val clampedImageChanges = ElementTransform.resizeChanges(image, from, to)
        assertEquals(700.0, clampedImageChanges.bounds!!.w)
    }
}
