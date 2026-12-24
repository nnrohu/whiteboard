package com.chalkmate.core.ink.internal

import com.chalkmate.core.model.Page
import org.junit.jupiter.api.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class PresentFocusOverlaysTest {
    @Test
    fun `spotlight center and curtain bottom clamp strictly inside page bounds`() {
        val centerLow = PresentFocusMath.clampSpotlightCenter(-50f, -10f)
        assertEquals(0f, centerLow.x)
        assertEquals(0f, centerLow.y)

        val centerHigh = PresentFocusMath.clampSpotlightCenter(Page.WIDTH.toFloat() + 100f, Page.HEIGHT.toFloat() + 80f)
        assertEquals(Page.WIDTH.toFloat(), centerHigh.x)
        assertEquals(Page.HEIGHT.toFloat(), centerHigh.y)

        assertEquals(0f, PresentFocusMath.clampCurtainBottomY(-20f))
        assertEquals(Page.HEIGHT.toFloat(), PresentFocusMath.clampCurtainBottomY(1200f))
        assertEquals(Page.HEIGHT.toFloat() * 0.5f, PresentFocusMath.defaultCurtainBottomY())
    }

    @Test
    fun `quick markup filters jitter, preserves stroke starts, and clears cleanly`() {
        val state = PresentFocusOverlayState()
        state.addMarkupSample(100f, 100f, isStrokeStart = true)
        state.addMarkupSample(100.5f, 100.5f, isStrokeStart = false) // below min spacing
        state.addMarkupSample(140f, 120f, isStrokeStart = false)
        state.addMarkupSample(140.2f, 120.2f, isStrokeStart = true) // new stroke starts even if close

        assertEquals(3, state.markupPoints.value.size)
        assertTrue(state.markupPoints.value[0].isStrokeStart)
        assertFalse(state.markupPoints.value[1].isStrokeStart)
        assertTrue(state.markupPoints.value[2].isStrokeStart)

        state.clearMarkup()
        assertTrue(state.markupPoints.value.isEmpty())
    }
}
