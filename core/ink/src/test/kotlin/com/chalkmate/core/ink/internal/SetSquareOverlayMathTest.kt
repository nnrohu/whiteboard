package com.chalkmate.core.ink.internal

import com.chalkmate.core.ink.api.GeometryOverlayState
import com.chalkmate.core.ink.api.GeometryOverlayTool
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test

class SetSquareOverlayMathTest {
    @Test
    fun `45 and 30-60 presets compute expected geometry and live readouts`() {
        val sq45 = GeometryOverlayState(
            tool = GeometryOverlayTool.RULER,
            centerX = 400.0,
            centerY = 600.0,
            primarySize = 300.0,
            primaryAngleDegrees = 0.0,
            secondaryAngleDegrees = 0.0,
            snapEnabled = true,
        )
        val (_, base45, perp45) = SetSquareOverlayMath.vertices(sq45)
        assertEquals(700.0, base45.first, 0.01)
        assertEquals(300.0, perp45.second, 0.01)
        assertEquals("45°–45°–90° · b = 3.0 cm · h = 3.0 cm · 0°", SetSquareOverlayMath.formatReadout(sq45))

        val sq30 = sq45.copy(secondaryAngleDegrees = 30.0)
        assertEquals("30°–60°–90° · b = 3.0 cm · h = 1.7 cm · 0°", SetSquareOverlayMath.formatReadout(sq30))
    }

    @Test
    fun `hit test separates triangle body corner knob and outside pass-through`() {
        val state = GeometryOverlayState(
            tool = GeometryOverlayTool.RULER,
            centerX = 400.0,
            centerY = 600.0,
            primarySize = 300.0,
            primaryAngleDegrees = 0.0,
            secondaryAngleDegrees = 0.0,
            snapEnabled = true,
        )
        assertEquals(GeometryDragHandle.PRIMARY_KNOB, SetSquareOverlayMath.hitTestHandle(state, 700.0, 600.0))
        assertEquals(GeometryDragHandle.BODY, SetSquareOverlayMath.hitTestHandle(state, 460.0, 560.0))
        assertEquals(GeometryDragHandle.NONE, SetSquareOverlayMath.hitTestHandle(state, 100.0, 100.0))

        val dragged = SetSquareOverlayMath.applyDrag(
            state,
            GeometryDragHandle.PRIMARY_KNOB,
            GeometryDragSample(pageX = 800.0, pageY = 608.0, deltaX = 100.0, deltaY = 8.0),
        )
        assertEquals(0.0, dragged.primaryAngleDegrees, 0.01)
        assertTrue(dragged.primarySize in 399.0..401.0)
    }
}
