package com.chalkmate.core.ink.internal

import com.chalkmate.core.ink.api.GeometryOverlayState
import com.chalkmate.core.ink.api.GeometryOverlayTool
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test

class GeometryOverlayMathTest {
    @Test
    fun `compass readout shows live radius diameter circumference and arc length`() {
        val full = GeometryOverlayState(
            tool = GeometryOverlayTool.COMPASS,
            centerX = 800.0,
            centerY = 450.0,
            primarySize = 200.0,
            primaryAngleDegrees = 0.0,
            secondaryAngleDegrees = 360.0,
            snapEnabled = true,
        )
        assertEquals("r = 2.0 cm · d = 4.0 cm · C = 12.6 cm", GeometryOverlayMath.formatReadout(full))

        val partial = full.copy(secondaryAngleDegrees = 90.0)
        assertEquals("r = 2.0 cm · θ = 90° · s = 3.1 cm", GeometryOverlayMath.formatReadout(partial))
    }

    @Test
    fun `ruler and angle tool readouts include live length degrees and radians`() {
        val ruler = GeometryOverlayState(
            tool = GeometryOverlayTool.RULER,
            centerX = 800.0,
            centerY = 450.0,
            primarySize = 600.0,
            primaryAngleDegrees = 30.0,
            secondaryAngleDegrees = 0.0,
            snapEnabled = true,
        )
        assertEquals("L = 6.0 cm · 30°", GeometryOverlayMath.formatReadout(ruler))

        val protractor = GeometryOverlayState(
            tool = GeometryOverlayTool.PROTRACTOR,
            centerX = 800.0,
            centerY = 540.0,
            primarySize = 220.0,
            primaryAngleDegrees = 0.0,
            secondaryAngleDegrees = 60.0,
            snapEnabled = true,
        )
        assertEquals("θ = 60° · 1.05 rad · r = 2.2 cm", GeometryOverlayMath.formatReadout(protractor))
    }

    @Test
    fun `dragging compass pencil arm updates live radius and readout`() {
        val start = GeometryOverlayState(
            tool = GeometryOverlayTool.COMPASS,
            centerX = 800.0,
            centerY = 450.0,
            primarySize = 150.0,
            primaryAngleDegrees = 0.0,
            secondaryAngleDegrees = 360.0,
            snapEnabled = true,
        )
        assertEquals(GeometryDragHandle.PRIMARY_KNOB, GeometryOverlayMath.hitTestHandle(start, 950.0, 450.0))
        val expanded = GeometryOverlayMath.applyDrag(
            start,
            GeometryDragHandle.PRIMARY_KNOB,
            GeometryDragSample(pageX = 1100.0, pageY = 450.0, deltaX = 150.0, deltaY = 0.0),
        )
        assertEquals(300.0, expanded.primarySize, 0.01)
        assertTrue(GeometryOverlayMath.formatReadout(expanded).contains("r = 3.0 cm"))
        assertTrue(GeometryOverlayMath.formatReadout(expanded).contains("d = 6.0 cm"))
    }
}
