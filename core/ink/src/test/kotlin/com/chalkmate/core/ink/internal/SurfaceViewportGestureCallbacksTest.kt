package com.chalkmate.core.ink.internal

import androidx.compose.runtime.mutableStateOf
import com.chalkmate.core.model.Viewport
import org.junit.jupiter.api.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertTrue

class SurfaceViewportGestureCallbacksTest {
    @Test
    fun updatesLocalStateDuringGestureAndCommitsOnceOnGestureEnd() {
        var committedViewport = Viewport.FIT
        val emitted = mutableListOf<Viewport>()
        val gestureViewportState = mutableStateOf<Viewport?>(null)
        val isGestureActiveState = mutableStateOf(false)
        val callbacks = SurfaceViewportGestureCallbacks(
            gestureViewportState = gestureViewportState,
            isGestureActiveState = isGestureActiveState,
            committedViewport = { committedViewport },
            onViewportChange = {
                { next ->
                    emitted += next
                    committedViewport = next
                }
            },
        )

        val step1 = Viewport.FIT.zoomAroundCenter(1.5)
        val step2 = Viewport.FIT.zoomAroundCenter(2.0)
        val step3 = Viewport.FIT.zoomAroundCenter(2.5)
        callbacks.onViewportUpdate(step1)
        callbacks.onViewportUpdate(step2)
        callbacks.onViewportUpdate(step3)

        assertTrue(isGestureActiveState.value)
        assertEquals(step3, gestureViewportState.value)
        assertTrue(emitted.isEmpty(), "onViewportChange must not run during active pinch/pan frames")

        callbacks.onGestureEnd()

        assertFalse(isGestureActiveState.value)
        assertEquals(listOf(step3), emitted)
        assertEquals(step3, gestureViewportState.value, "Keep final viewport until committed viewport catches up")
    }

    @Test
    fun noOpWhenGestureEndsAtStartViewport() {
        val committedViewport = Viewport.FIT.zoomAroundCenter(2.0)
        val emitted = mutableListOf<Viewport>()
        val gestureViewportState = mutableStateOf<Viewport?>(null)
        val isGestureActiveState = mutableStateOf(false)
        val callbacks = SurfaceViewportGestureCallbacks(
            gestureViewportState = gestureViewportState,
            isGestureActiveState = isGestureActiveState,
            committedViewport = { committedViewport },
            onViewportChange = { { next -> emitted += next } },
        )

        callbacks.onViewportUpdate(committedViewport)
        callbacks.onViewportUpdate(Viewport.FIT.zoomAroundCenter(3.0))
        callbacks.onViewportUpdate(committedViewport)
        callbacks.onGestureEnd()

        assertFalse(isGestureActiveState.value)
        assertNull(gestureViewportState.value)
        assertTrue(emitted.isEmpty())
    }
}
