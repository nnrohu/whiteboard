package com.chalkmate.core.ink.api

import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.unit.IntSize
import com.chalkmate.core.ink.internal.buildPointerToPageMatrix
import com.chalkmate.core.model.Page
import com.chalkmate.core.model.Viewport
import org.junit.jupiter.api.Test
import kotlin.math.abs
import kotlin.test.assertEquals
import kotlin.test.assertTrue

class InkViewportTransformTest {
    @Test
    fun `fromViewport matches Viewport screenToPage and scales eraser tolerance across zooms and corners`() {
        val width = 1080f
        val height = 607.5f
        val density = 2.625f
        val viewports = listOf(
            Viewport.FIT,
            Viewport.FIT.zoomAroundCenter(1.5),
            Viewport.FIT.zoomAroundCenter(2.0),
            Viewport.FIT.zoomAroundCenter(3.0),
            Viewport.clamped(4.0, 0.0, 0.0),
            Viewport.clamped(4.0, Page.WIDTH, 0.0),
            Viewport.clamped(4.0, 0.0, Page.HEIGHT),
            Viewport.clamped(4.0, Page.WIDTH, Page.HEIGHT),
        )
        val screenPoints = listOf(0f to 0f, width / 2f to height / 2f, width to height, 240f to 135f)

        viewports.forEach { viewport ->
            val transform = InkPageTransform.fromViewport(viewport, width, height)
            screenPoints.forEach { (sx, sy) ->
                val expected = viewport.screenToPage(sx.toDouble(), sy.toDouble(), width.toDouble(), height.toDouble())
                assertTrue(abs(transform.toPageX(sx) - expected.x) < 1e-4, "x mismatch for $viewport at ($sx,$sy)")
                assertTrue(abs(transform.toPageY(sy) - expected.y) < 1e-4, "y mismatch for $viewport at ($sx,$sy)")
            }
            val expectedTolerance = viewport.eraserToleranceInPageUnits(
                screenDistancePx = (InkBrushes.ERASER_TOLERANCE_DP * density).toDouble(),
                windowWidth = width.toDouble(),
                windowHeight = height.toDouble(),
            )
            val actualTolerance = transform.dpToPageUnits(density = density).toDouble()
            assertTrue(abs(actualTolerance - expectedTolerance) < 1e-3, "tolerance mismatch for $viewport")
        }

        val tol1x = InkPageTransform.fromViewport(Viewport.FIT, width, height).dpToPageUnits(density = density)
        val tol4x = InkPageTransform.fromViewport(Viewport.FIT.zoomAroundCenter(4.0), width, height)
            .dpToPageUnits(density = density)
        assertTrue(abs(tol1x / tol4x - 4f) < 1e-3f)
    }

    @Test
    fun `pointerToPageMatrix maps screen coordinates through zoomed viewport`() {
        val size = IntSize(800, 450)
        val viewport = Viewport.FIT.zoomAroundCenter(2.0)
        val matrix = buildPointerToPageMatrix(size, viewport)

        val topLeft = matrix.map(Offset(0f, 0f))
        val center = matrix.map(Offset(400f, 225f))
        val bottomRight = matrix.map(Offset(800f, 450f))

        assertEquals(400f, topLeft.x, 0.01f)
        assertEquals(225f, topLeft.y, 0.01f)
        assertEquals(800f, center.x, 0.01f)
        assertEquals(450f, center.y, 0.01f)
        assertEquals(1200f, bottomRight.x, 0.01f)
        assertEquals(675f, bottomRight.y, 0.01f)
    }
}
