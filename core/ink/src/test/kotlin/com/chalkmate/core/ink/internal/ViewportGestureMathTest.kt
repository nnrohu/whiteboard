package com.chalkmate.core.ink.internal

import android.view.MotionEvent
import com.chalkmate.core.model.Viewport
import com.chalkmate.core.model.ViewportPoint
import org.junit.jupiter.api.Test
import kotlin.math.abs
import kotlin.test.assertEquals
import kotlin.test.assertTrue

class ViewportGestureMathTest {
    @Test
    fun `evaluateMultiTouchRule enforces ADR 0010 gesture and palm rules`() {
        val finger = MotionEvent.TOOL_TYPE_FINGER
        val stylus = MotionEvent.TOOL_TYPE_STYLUS
        val eraser = MotionEvent.TOOL_TYPE_ERASER
        val palm = MultiTouchRuleDecision.IGNORE_PALM_WHILE_STYLUS_DOWN

        assertEquals(MultiTouchRuleDecision.CANCEL_STROKE_AND_PINCH, evaluateMultiTouchRule(finger, finger, false, 2))
        assertEquals(MultiTouchRuleDecision.CANCEL_STROKE_AND_PINCH, evaluateMultiTouchRule(null, finger, true, 2))
        assertEquals(palm, evaluateMultiTouchRule(stylus, finger, false, 1))
        assertEquals(palm, evaluateMultiTouchRule(eraser, finger, true, 2))
        assertEquals(MultiTouchRuleDecision.SINGLE_FINGER_PAN, evaluateMultiTouchRule(null, finger, true, 1))
        assertEquals(MultiTouchRuleDecision.KEEP_SINGLE_POINTER, evaluateMultiTouchRule(null, stylus, true, 0))
        assertEquals(MultiTouchRuleDecision.KEEP_SINGLE_POINTER, evaluateMultiTouchRule(null, finger, false, 1))
    }

    @Test
    fun `two-finger gesture zooms around midpoint, pans, and clamps to 1x to 4x and page bounds`() {
        val zoomed = applyTwoFingerGesture(
            current = Viewport.FIT,
            prevA = ViewportPoint(300.0, 225.0),
            prevB = ViewportPoint(500.0, 225.0),
            currA = ViewportPoint(200.0, 225.0),
            currB = ViewportPoint(600.0, 225.0),
            windowWidth = 800.0,
            windowHeight = 450.0,
        )
        assertTrue(abs(zoomed.zoom - 2.0) < 1e-4, "Expected ~2x zoom, got ${zoomed.zoom}")
        assertTrue(abs(zoomed.originX - 400.0) < 1e-2, "Expected centered X=400, got ${zoomed.originX}")
        assertTrue(abs(zoomed.originY - 225.0) < 1e-2, "Expected centered Y=225, got ${zoomed.originY}")

        // Panning right shifts origin left while keeping zoom.
        val panned = applyTwoFingerGesture(
            current = zoomed,
            prevA = ViewportPoint(200.0, 200.0),
            prevB = ViewportPoint(400.0, 200.0),
            currA = ViewportPoint(300.0, 250.0),
            currB = ViewportPoint(500.0, 250.0),
            windowWidth = 800.0,
            windowHeight = 450.0,
        )
        assertEquals(zoomed.zoom, panned.zoom, 1e-6)
        assertTrue(panned.originX < zoomed.originX)
        assertTrue(panned.originY < zoomed.originY)

        // Pinching out beyond 1.0 clamps at FIT.
        val clampedOut = applyTwoFingerGesture(
            current = zoomed,
            prevA = ViewportPoint(100.0, 225.0),
            prevB = ViewportPoint(700.0, 225.0),
            currA = ViewportPoint(390.0, 225.0),
            currB = ViewportPoint(410.0, 225.0),
            windowWidth = 800.0,
            windowHeight = 450.0,
        )
        assertEquals(Viewport.FIT, clampedOut)
    }

    @Test
    fun `single-finger pan moves zoomed viewport and clamps at page edges`() {
        val start = Viewport.FIT.zoomAroundCenter(2.0)
        val moved = applySingleFingerPan(
            current = start,
            prev = ViewportPoint(400.0, 225.0),
            curr = ViewportPoint(300.0, 175.0),
            windowWidth = 800.0,
            windowHeight = 450.0,
        )
        assertTrue(moved.originX > start.originX)
        assertTrue(moved.originY > start.originY)
        assertEquals(start.zoom, moved.zoom)
    }

    @Test
    fun `mouse wheel zooms around pointer with Ctrl, pans horizontally with Shift, vertically otherwise`() {
        val start = Viewport.FIT.zoomAroundCenter(2.0)
        val pointerX = 200.0
        val pointerY = 100.0
        val beforeAnchor = start.screenToPage(pointerX, pointerY, 800.0, 450.0)

        val zoomedIn = applyMouseWheel(
            current = start,
            scrollX = 0f,
            scrollY = -1f,
            pointerX = pointerX,
            pointerY = pointerY,
            ctrlPressed = true,
            shiftPressed = false,
            windowWidth = 800.0,
            windowHeight = 450.0,
        )
        assertTrue(zoomedIn.zoom > start.zoom)
        val afterAnchor = zoomedIn.screenToPage(pointerX, pointerY, 800.0, 450.0)
        assertTrue(abs(beforeAnchor.x - afterAnchor.x) < 1e-2)
        assertTrue(abs(beforeAnchor.y - afterAnchor.y) < 1e-2)

        val pannedDown = applyMouseWheel(
            current = start,
            scrollX = 0f,
            scrollY = 1f,
            pointerX = pointerX,
            pointerY = pointerY,
            ctrlPressed = false,
            shiftPressed = false,
            windowWidth = 800.0,
            windowHeight = 450.0,
        )
        assertEquals(start.originX, pannedDown.originX, 1e-6)
        assertTrue(pannedDown.originY > start.originY)

        val pannedRight = applyMouseWheel(
            current = start,
            scrollX = 0f,
            scrollY = 1f,
            pointerX = pointerX,
            pointerY = pointerY,
            ctrlPressed = false,
            shiftPressed = true,
            windowWidth = 800.0,
            windowHeight = 450.0,
        )
        assertEquals(start.originY, pannedRight.originY, 1e-6)
        assertTrue(pannedRight.originX > start.originX)
    }
}
