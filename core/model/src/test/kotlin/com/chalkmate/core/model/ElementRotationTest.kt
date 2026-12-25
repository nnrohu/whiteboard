package com.chalkmate.core.model

import kotlin.math.abs
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class ElementRotationTest {
    @Test
    fun normalizesAnglesIntoHalfOpenRangeAndDetectsZero() {
        assertTrue(ElementRotation.isZero(null))
        assertTrue(ElementRotation.isZero(0.0))
        assertTrue(ElementRotation.isZero(-0.0))
        assertFalse(ElementRotation.isZero(15.0))
        assertEquals(0.0, ElementRotation.normalizeDegrees(360.0))
        assertEquals(180.0, ElementRotation.normalizeDegrees(-180.0))
        assertEquals(-90.0, ElementRotation.normalizeDegrees(270.0))
        assertEquals(15.0, ElementRotation.rotatedAngle(null, 15.0))
        assertEquals(-165.0, ElementRotation.rotatedAngle(180.0, 15.0))
    }

    @Test
    fun inverseRotateReversesClockwiseRotationAroundCenter() {
        val bounds = Bounds(x = 100.0, y = 200.0, w = 200.0, h = 100.0)
        val (rx, ry) = ElementRotation.rotatePointAroundBoundsCenter(300.0, 250.0, bounds, 90.0)
        assertTrue(abs(rx - 200.0) < 1e-6)
        assertTrue(abs(ry - 350.0) < 1e-6)

        val (lx, ly) = ElementRotation.inverseRotatePoint(rx, ry, bounds, 90.0)
        assertTrue(abs(lx - 300.0) < 1e-6)
        assertTrue(abs(ly - 250.0) < 1e-6)
    }

    @Test
    fun lassoHitTestMatchesRotatedShapeAtCornerAndMissesEmptyOldCorner() {
        val shape = Element.Shape(
            id = ElementId("e_rect"),
            bounds = Bounds(x = 100.0, y = 100.0, w = 200.0, h = 40.0),
            shape = ShapeKind.RECTANGLE,
            style = ShapeStyle(stroke = ColorToken("ink.default")),
            rotation = 90.0,
        )
        // Rotated 90 deg around (200, 120): spans x=180..220, y=20..220.
        val rotatedTipLasso = listOf(
            StrokePoint(190.0, 30.0, t = 0L),
            StrokePoint(210.0, 30.0, t = 1L),
            StrokePoint(210.0, 60.0, t = 2L),
            StrokePoint(190.0, 60.0, t = 3L),
        )
        val oldEndLasso = listOf(
            StrokePoint(105.0, 110.0, t = 0L),
            StrokePoint(130.0, 110.0, t = 1L),
            StrokePoint(130.0, 130.0, t = 2L),
            StrokePoint(105.0, 130.0, t = 3L),
        )
        assertEquals(listOf(ElementId("e_rect")), LassoHitTest.selectElements(listOf(shape), rotatedTipLasso))
        assertEquals(emptyList(), LassoHitTest.selectElements(listOf(shape), oldEndLasso))
    }
}
