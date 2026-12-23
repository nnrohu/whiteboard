package com.chalkmate.e2e

import android.graphics.Rect
import android.os.SystemClock
import android.view.InputDevice
import android.view.MotionEvent
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.filters.LargeTest
import androidx.test.uiautomator.By
import androidx.test.uiautomator.UiAutomatorTestScope
import androidx.test.uiautomator.Until
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Assume.assumeTrue
import org.junit.Test
import org.junit.runner.RunWith

/**
 * End-to-end Sprint 4 zoom tests (`S4-16`): covers `Z3`, `Z7`, and `Z9`.
 */
@LargeTest
@RunWith(AndroidJUnit4::class)
class ZoomE2eTest {
    @Test
    fun zoomInDrawZoomOutKeepsStrokeWhereDrawn() = runCleanBoardSession {
        clickAction(LABEL_ZOOM_IN)
        clickAction(LABEL_ZOOM_IN)
        assertActionEnabled(LABEL_ZOOM_OUT, expectedEnabled = true)

        drawStroke(pageNumber = 1, pageCount = 1, expectedItemsAfter = 1, yFraction = CENTER_Y)

        clickAction(LABEL_FIT_PAGE)
        assertActionEnabled(LABEL_ZOOM_OUT, expectedEnabled = false)
        assertActionEnabled(LABEL_FIT_PAGE, expectedEnabled = false)

        selectTool(BoardLabels.TOOL_ERASER)
        eraseAcross(yFraction = CENTER_Y, expectedItemsAfter = 0, pageNumber = 1, pageCount = 1)
    }

    @Test
    fun pinchCancelsFingerStrokeAndStylusOnlyOneFingerPans() = runCleanBoardSession {
        val bounds = pageBoundsRect()
        injectFingerThenPinch(this, bounds)
        assertActionEnabled(LABEL_ZOOM_OUT, expectedEnabled = true)
        assertPageItemCountUnchanged(pageNumber = 1, pageCount = 1, expectedItemCount = 0)

        // Start from top-left at 200% so a single-finger drag left pans toward the right edge.
        clickAction(LABEL_FIT_PAGE)
        clickAction(LABEL_ZOOM_IN)
        clickAction(LABEL_ZOOM_IN)
        moveToTopLeft()
        toggleStylusOnly(expectedOn = true)

        val panBounds = pageBoundsRect()
        val y = panBounds.exactCenterY()
        injectPointerGesture(
            toolType = MotionEvent.TOOL_TYPE_FINGER,
            x1Fraction = 0.75f,
            y1Fraction = 0.5f,
            x2Fraction = 0.25f,
            y2Fraction = 0.5f,
            steps = GESTURE_STEPS,
        )
        assertTrue("Expected finger pan drag around y=$y", panBounds.height() > 0)
        assertActionEnabled(LABEL_MOVE_LEFT, expectedEnabled = true)
        assertPageItemCountUnchanged(pageNumber = 1, pageCount = 1, expectedItemCount = 0)
    }

    @Test
    fun zoomSurvivesPageSwitchAndProcessDeathResetsOnReopenFromHome() = runCleanBoardSession {
        clickAction("Add page after page 1")
        waitForPage(pageNumber = 2, pageCount = 2, itemCount = 0)

        clickAction(LABEL_ZOOM_IN)
        clickAction(LABEL_ZOOM_IN)
        // Centered at 200% (originX = 400): one half-screen move reaches the right edge (originX = 800).
        clickAction(LABEL_MOVE_RIGHT)
        assertActionEnabled(LABEL_MOVE_LEFT, expectedEnabled = true)
        assertActionEnabled(LABEL_MOVE_RIGHT, expectedEnabled = false)

        // Switching pages keeps zoom and resets origin to top-left (`Z9`).
        clickAction(BoardLabels.PAGE_PREVIOUS)
        waitForPage(pageNumber = 1, pageCount = 2, itemCount = 0)
        assertActionEnabled(LABEL_ZOOM_OUT, expectedEnabled = true)
        assertActionEnabled(LABEL_MOVE_LEFT, expectedEnabled = false)
        assertActionEnabled(LABEL_MOVE_RIGHT, expectedEnabled = true)

        // From top-left (originX = 0) at 200%, two half-screen moves reach the right edge (originX = 800).
        clickAction(LABEL_MOVE_RIGHT)
        clickAction(LABEL_MOVE_RIGHT)
        assertActionEnabled(LABEL_MOVE_LEFT, expectedEnabled = true)
        assertActionEnabled(LABEL_MOVE_RIGHT, expectedEnabled = false)

        // Background kill restores exact zoom & pan from SavedStateHandle (`Z9`).
        killInBackgroundAndRestore(this)
        assertActionEnabled(LABEL_ZOOM_OUT, expectedEnabled = true)
        assertActionEnabled(LABEL_MOVE_LEFT, expectedEnabled = true)
        assertActionEnabled(LABEL_MOVE_RIGHT, expectedEnabled = false)

        // Reopening from Home starts back at 100% (`Z9`).
        goToAllBoards(scope)
        waitForHomeScreen(scope)
        val firstBoard = scope.device.wait(Until.findObject(By.descContains(", edited ")), WAIT_TIMEOUT_MS)
        assertNotNull("Expected board card on Home", firstBoard)
        firstBoard.click()
        waitForPage(pageNumber = 1, pageCount = 2, itemCount = 0)
        assertActionEnabled(LABEL_ZOOM_OUT, expectedEnabled = false)
        assertActionEnabled(LABEL_FIT_PAGE, expectedEnabled = false)
    }

    private fun BoardE2eDriver.moveToTopLeft() {
        repeat(MAX_EDGE_CLICKS) {
            scope.onElementOrNull(timeoutMs = FAST_CLICK_MS) {
                isClickable && hasDescLocal(LABEL_MOVE_LEFT) && isEnabled
            }?.click()
            scope.onElementOrNull(timeoutMs = FAST_CLICK_MS) {
                isClickable && hasDescLocal(LABEL_MOVE_UP) && isEnabled
            }?.click()
        }
        assertActionEnabled(LABEL_MOVE_LEFT, expectedEnabled = false)
    }

    private fun android.view.accessibility.AccessibilityNodeInfo.hasDescLocal(label: String): Boolean =
        contentDescription?.toString() == label ||
            (0 until childCount).any { idx -> getChild(idx)?.hasDescLocal(label) == true }

    private fun killInBackgroundAndRestore(driver: BoardE2eDriver) {
        val pidBefore = driver.shell("pidof ${BoardLabels.TARGET_PACKAGE}").trim()
        assertNotEquals("App should be running before am kill", "", pidBefore)
        driver.scope.device.pressHome()
        driver.scope.device.waitForIdle()
        SystemClock.sleep(STATE_SAVE_SETTLE_MS)
        driver.shell("am kill ${BoardLabels.TARGET_PACKAGE}")
        val deadline = SystemClock.uptimeMillis() + WAIT_TIMEOUT_MS
        while (driver.shell("pidof ${BoardLabels.TARGET_PACKAGE}").isNotBlank() &&
            SystemClock.uptimeMillis() < deadline
        ) {
            SystemClock.sleep(POLL_MS)
        }
        if (driver.shell("pidof ${BoardLabels.TARGET_PACKAGE}").isNotBlank()) {
            // Android 7.0 (API 24) keeps the am-instrumented target process unkillable by am kill.
            assumeTrue(
                "API ${android.os.Build.VERSION.SDK_INT} kept target process alive across am kill",
                android.os.Build.VERSION.SDK_INT >= android.os.Build.VERSION_CODES.O,
            )
        }
        assertEquals("", driver.shell("pidof ${BoardLabels.TARGET_PACKAGE}").trim())
        val component = "${BoardLabels.TARGET_PACKAGE}/${BoardLabels.MAIN_ACTIVITY}"
        driver.shell("am start -W -a android.intent.action.MAIN -c android.intent.category.LAUNCHER -n $component")
        assertTrue(driver.scope.waitForAppToBeVisible(BoardLabels.TARGET_PACKAGE, WAIT_TIMEOUT_MS))
        assertNotEquals(pidBefore, driver.shell("pidof ${BoardLabels.TARGET_PACKAGE}").trim())
    }

    private fun injectFingerThenPinch(driver: BoardE2eDriver, bounds: Rect) {
        val cx = bounds.exactCenterX()
        val cy = bounds.exactCenterY()
        val w = bounds.width().toFloat()
        val downTime = SystemClock.uptimeMillis()
        val startHalf = w * 0.08f
        val endHalf = w * 0.34f
        val pDown = MotionEvent.ACTION_POINTER_DOWN or (1 shl MotionEvent.ACTION_POINTER_INDEX_SHIFT)
        val pUp = MotionEvent.ACTION_POINTER_UP or (1 shl MotionEvent.ACTION_POINTER_INDEX_SHIFT)

        dispatchTouch(driver.scope, downTime, downTime, MotionEvent.ACTION_DOWN, 1, cx - startHalf, cy)
        SystemClock.sleep(STEP_MS)
        dispatchTouch(
            driver.scope,
            downTime,
            SystemClock.uptimeMillis(),
            MotionEvent.ACTION_MOVE,
            1,
            cx - startHalf - PRE_PINCH_DRAG_PX,
            cy,
        )
        SystemClock.sleep(STEP_MS)
        dispatchTouch(
            driver.scope, downTime, SystemClock.uptimeMillis(), pDown, 2, cx - startHalf - PRE_PINCH_DRAG_PX, cy,
            cx + startHalf, cy,
        )
        repeat(GESTURE_STEPS) { step ->
            SystemClock.sleep(STEP_MS)
            val t = (step + 1).toFloat() / GESTURE_STEPS
            val half = startHalf + (endHalf - startHalf) * t
            dispatchTouch(
                driver.scope, downTime, SystemClock.uptimeMillis(), MotionEvent.ACTION_MOVE, 2, cx - half, cy,
                cx + half, cy,
            )
        }
        dispatchTouch(driver.scope, downTime, SystemClock.uptimeMillis(), pUp, 2, cx - endHalf, cy, cx + endHalf, cy)
        dispatchTouch(driver.scope, downTime, SystemClock.uptimeMillis(), MotionEvent.ACTION_UP, 1, cx - endHalf, cy)
    }

    @Suppress("LongParameterList")
    private fun dispatchTouch(
        scope: UiAutomatorTestScope,
        downTime: Long,
        eventTime: Long,
        action: Int,
        count: Int,
        x0: Float,
        y0: Float,
        x1: Float = x0,
        y1: Float = y0,
    ) {
        val props = Array(count) { idx ->
            MotionEvent.PointerProperties().apply {
                id = idx
                toolType = MotionEvent.TOOL_TYPE_FINGER
            }
        }
        val coords = Array(count) { idx ->
            MotionEvent.PointerCoords().apply {
                x = if (idx == 0) x0 else x1
                y = if (idx == 0) y0 else y1
                pressure = 1f
                size = 1f
            }
        }
        val event = MotionEvent.obtain(
            downTime,
            eventTime,
            action,
            count,
            props,
            coords,
            0,
            0,
            1f,
            1f,
            0,
            0,
            InputDevice.SOURCE_TOUCHSCREEN,
            0,
        )
        try {
            assertTrue("Injected touch rejected", scope.uiAutomation.injectInputEvent(event, true))
        } finally {
            event.recycle()
        }
    }

    private companion object {
        const val LABEL_ZOOM_IN = "Zoom in"
        const val LABEL_ZOOM_OUT = "Zoom out"
        const val LABEL_FIT_PAGE = "Fit page"
        const val LABEL_MOVE_UP = "Move page up"
        const val LABEL_MOVE_LEFT = "Move page left"
        const val LABEL_MOVE_RIGHT = "Move page right"
        const val CENTER_Y = 0.5f
        const val GESTURE_STEPS = 16
        const val PRE_PINCH_DRAG_PX = 16f
        const val STEP_MS = 16L
        const val MAX_EDGE_CLICKS = 4
        const val FAST_CLICK_MS = 500L
        const val STATE_SAVE_SETTLE_MS = 1_000L
        const val POLL_MS = 100L
        const val WAIT_TIMEOUT_MS = 10_000L
    }
}
