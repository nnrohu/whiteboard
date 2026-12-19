package com.chalkmate.core.ink.api

import org.junit.jupiter.api.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith

class InkPageTransformTest {
    @Test
    fun `fromCanvasSize maps canvas pixel coordinates and dp tolerance into 1600x900 page units`() {
        val transform = InkPageTransform.fromCanvasSize(
            widthPx = 800f,
            heightPx = 450f,
            originX = 100f,
            originY = 50f,
        )

        assertEquals(0.0, transform.toPageX(100f))
        assertEquals(0.0, transform.toPageY(50f))
        assertEquals(800.0, transform.toPageX(500f))
        assertEquals(450.0, transform.toPageY(275f))
        assertEquals(1600.0, transform.toPageX(900f))
        assertEquals(900.0, transform.toPageY(500f))
        assertEquals(48f, transform.dpToPageUnits(dp = InkBrushes.ERASER_TOLERANCE_DP, density = 2f))
    }

    @Test
    fun `validates transform scale and tolerance arguments`() {
        assertFailsWith<IllegalArgumentException> { InkPageTransform(scaleX = 0.0) }
        assertFailsWith<IllegalArgumentException> { InkPageTransform.fromCanvasSize(widthPx = -1f, heightPx = 100f) }
        assertFailsWith<IllegalArgumentException> { InkPageTransform.IDENTITY.dpToPageUnits(dp = -1f, density = 2f) }
        assertFailsWith<IllegalArgumentException> { InkPageTransform.IDENTITY.dpToPageUnits(dp = 12f, density = 0f) }
    }
}
