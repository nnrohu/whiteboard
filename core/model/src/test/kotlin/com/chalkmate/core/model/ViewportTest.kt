package com.chalkmate.core.model

import kotlin.math.abs
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class ViewportTest {
    private val tolerance = 1e-6

    @Test
    fun `page to screen to page round trips across zooms and odd window sizes`() {
        val zooms = listOf(1.0, 1.5, 2.0, 4.0)
        val windows = listOf(361.0 to 203.0, 801.0 to 449.0, 1281.0 to 721.0, 1923.0 to 1079.0)
        val pagePoints = listOf(0.0 to 0.0, 312.5 to 178.25, 800.0 to 450.0, 1599.5 to 899.5)

        for (zoom in zooms) {
            val vp = Viewport.clamped(zoom = zoom, originX = 123.4, originY = 67.8)
            for ((w, h) in windows) {
                for ((px, py) in pagePoints) {
                    val screen = vp.pageToScreen(px, py, w, h)
                    val roundTrip = vp.screenToPage(screen.x, screen.y, w, h)
                    assertClose(px, roundTrip.x)
                    assertClose(py, roundTrip.y)
                }
            }
        }
    }

    @Test
    fun `zoomAt keeps the focal page point fixed under screen anchor`() {
        val start = Viewport.FIT
        val w = 1200.0
        val h = 675.0
        val screenX = 780.0
        val screenY = 405.0
        val before = start.screenToPage(screenX, screenY, w, h)

        val zoomed = start.zoomAt(
            newZoom = 2.5,
            screenX = screenX,
            screenY = screenY,
            windowWidth = w,
            windowHeight = h,
        )
        val after = zoomed.screenToPage(screenX, screenY, w, h)

        assertClose(2.5, zoomed.zoom)
        assertClose(before.x, after.x)
        assertClose(before.y, after.y)
    }

    @Test
    fun `zoom and pan clamp tightly at every edge and corner`() {
        val fit = Viewport.clamped(zoom = 0.25, originX = -50.0, originY = 999.0)
        assertEquals(Viewport.FIT, fit)
        assertTrue(fit.isFit)
        assertFalse(fit.canZoomOut)
        assertTrue(fit.canZoomIn)
        assertEquals(100, fit.zoomPercent)

        val overMax = Viewport.clamped(zoom = 9.0, originX = 5000.0, originY = 5000.0)
        assertClose(Viewport.MAX_ZOOM, overMax.zoom)
        assertClose(1200.0, overMax.originX)
        assertClose(675.0, overMax.originY)
        assertFalse(overMax.canZoomIn)
        assertTrue(overMax.canZoomOut)
        assertEquals(400, overMax.zoomPercent)

        val topLeft = overMax.panByScreenDelta(deltaScreenX = 10_000.0, deltaScreenY = 10_000.0, 1200.0, 675.0)
        assertClose(0.0, topLeft.originX)
        assertClose(0.0, topLeft.originY)
        assertFalse(topLeft.canMove(PanDirection.LEFT))
        assertFalse(topLeft.canMove(PanDirection.UP))
        assertTrue(topLeft.canMove(PanDirection.RIGHT))
        assertTrue(topLeft.canMove(PanDirection.DOWN))
    }

    @Test
    fun `button steps never skip a level or leave bounds`() {
        val forward = mutableListOf(Viewport.FIT.zoom)
        var current = Viewport.FIT
        repeat(6) {
            current = current.nextZoomIn()
            forward += current.zoom
        }
        assertEquals(listOf(1.0, 1.5, 2.0, 3.0, 4.0, 4.0, 4.0), forward)

        val backward = mutableListOf(current.zoom)
        repeat(6) {
            current = current.nextZoomOut()
            backward += current.zoom
        }
        assertEquals(listOf(4.0, 3.0, 2.0, 1.5, 1.0, 1.0, 1.0), backward)

        val midPinch = Viewport.clamped(zoom = 1.75, originX = 200.0, originY = 100.0)
        assertClose(2.0, midPinch.nextZoomIn().zoom)
        assertClose(1.5, midPinch.nextZoomOut().zoom)
    }

    @Test
    fun `move steps by half the visible window and stops at edges`() {
        val vp = Viewport(zoom = 2.0, originX = 0.0, originY = 0.0)
        // Visible size at 2x is 800 x 450, so half step is 400 x 225.
        val right1 = vp.move(PanDirection.RIGHT)
        assertClose(400.0, right1.originX)
        assertTrue(right1.canMove(PanDirection.LEFT))
        assertTrue(right1.canMove(PanDirection.RIGHT))

        val right2 = right1.move(PanDirection.RIGHT)
        assertClose(800.0, right2.originX)
        assertFalse(right2.canMove(PanDirection.RIGHT))

        val rightClamped = right2.move(PanDirection.RIGHT)
        assertEquals(right2, rightClamped)

        val down1 = right2.move(PanDirection.DOWN)
        assertClose(225.0, down1.originY)
        val down2 = down1.move(PanDirection.DOWN)
        assertClose(450.0, down2.originY)
        assertFalse(down2.canMove(PanDirection.DOWN))
        assertClose(0.0, down2.forPageSwitch().originX)
        assertClose(0.0, down2.forPageSwitch().originY)
        assertClose(2.0, down2.forPageSwitch().zoom)
    }

    @Test
    fun `eraser tolerance shrinks proportionally in page units as zoom increases`() {
        val at1x = Viewport.FIT.eraserToleranceInPageUnits(screenDistancePx = 24.0, 800.0, 450.0)
        val at2x = Viewport(zoom = 2.0).eraserToleranceInPageUnits(screenDistancePx = 24.0, 800.0, 450.0)
        val at4x = Viewport(zoom = 4.0).eraserToleranceInPageUnits(screenDistancePx = 24.0, 800.0, 450.0)

        assertClose(48.0, at1x)
        assertClose(24.0, at2x)
        assertClose(12.0, at4x)
        assertFailsWith<IllegalArgumentException> { Viewport(zoom = 0.5) }
        assertFailsWith<IllegalArgumentException> { Viewport.FIT.pageToScreen(0.0, 0.0, 0.0, 450.0) }
    }

    private fun assertClose(expected: Double, actual: Double) {
        assertTrue(abs(expected - actual) <= tolerance, "Expected $expected, got $actual")
    }
}
