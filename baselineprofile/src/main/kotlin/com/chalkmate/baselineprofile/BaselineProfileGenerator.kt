package com.chalkmate.baselineprofile

import android.graphics.Rect
import android.os.SystemClock
import android.view.InputDevice
import android.view.MotionEvent
import android.view.accessibility.AccessibilityNodeInfo
import androidx.benchmark.macro.MacrobenchmarkScope
import androidx.benchmark.macro.junit4.BaselineProfileRule
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.filters.LargeTest
import androidx.test.uiautomator.By
import androidx.test.uiautomator.Until
import androidx.test.uiautomator.children
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

/**
 * Generates Baseline Profiles and Startup Profiles covering Chalkmate's Sprint 3 critical user
 * journeys (`S3-15`, `F4`):
 * - cold start to the board screen (included in Startup Profile)
 * - cold start to the home screen
 * - opening a board from home
 * - drawing and erasing a stroke
 * - adding and switching pages
 * - opening the Pages jump sheet (`PG1`), Present mode, and Share PDF screen (`BP1`, `S15-06`)
 *
 * Uses UI flows only (no `BenchmarkSeedProvider`, which is absent from `nonMinifiedRelease`).
 */
@LargeTest
@RunWith(AndroidJUnit4::class)
class BaselineProfileGenerator {
    @get:Rule
    val rule = BaselineProfileRule()

    @Test
    fun generateStartupProfile() = rule.collect(
        packageName = TARGET_PACKAGE,
        includeInStartupProfile = true,
    ) {
        pressHome()
        startActivityAndWait()
        waitForBoardOrHome()
    }

    @Test
    fun generateCriticalUserJourneys() = rule.collect(
        packageName = TARGET_PACKAGE,
        includeInStartupProfile = false,
    ) {
        pressHome()
        startActivityAndWait()
        ensureOnBoard()
        drawAndEraseStroke()
        exerciseZoomAndPan()
        addAndSwitchPages()
        exercisePagesPresentAndShare()
        navigateHomeAndOpenFirstBoard()
    }

    private fun androidx.benchmark.macro.MacrobenchmarkScope.exerciseZoomAndPan() {
        val zoomIn = device.findObject(By.desc(LABEL_ZOOM_IN))
        if (zoomIn != null && zoomIn.isEnabled) {
            zoomIn.click()
            device.wait(Until.hasObject(By.desc(LABEL_ZOOM_OUT).enabled(true)), UI_TIMEOUT_MS)
            zoomIn.click()
            device.waitForIdle()
            device.findObject(By.desc(LABEL_MOVE_RIGHT))?.takeIf { it.isEnabled }?.click()
            device.waitForIdle()
            device.findObject(By.desc(LABEL_FIT_PAGE))?.takeIf { it.isEnabled }?.click()
            device.waitForIdle()
        }
        val pageNode = onElementOrNull(timeoutMs = UI_TIMEOUT_MS) { isPageArea() } ?: return
        val bounds = pageNode.visibleBounds
        injectPinchOrPan(bounds, startSpan = 0.10f, endSpan = 0.32f, shiftX = 0f)
        injectPinchOrPan(bounds, startSpan = 0.14f, endSpan = 0.14f, shiftX = -0.10f)
        injectPinchOrPan(bounds, startSpan = 0.32f, endSpan = 0.10f, shiftX = 0f)
        device.findObject(By.desc(LABEL_FIT_PAGE))?.takeIf { it.isEnabled }?.click()
        device.waitForIdle()
    }

    private fun MacrobenchmarkScope.waitForBoardOrHome() {
        val visible = device.wait(Until.hasObject(By.desc(LABEL_ALL_BOARDS)), UI_TIMEOUT_MS) ||
            device.wait(Until.hasObject(By.text(LABEL_BOARDS_TITLE)), UI_TIMEOUT_MS)
        check(visible) { "Expected either Board or Home screen after launch" }
    }

    private fun androidx.benchmark.macro.MacrobenchmarkScope.ensureOnBoard() {
        if (device.wait(Until.hasObject(By.desc(LABEL_ALL_BOARDS)), SHORT_TIMEOUT_MS)) return
        val newBoardButton = device.wait(Until.findObject(By.text(LABEL_NEW_BOARD)), UI_TIMEOUT_MS)
        if (newBoardButton != null) {
            newBoardButton.click()
            device.wait(Until.hasObject(By.desc(LABEL_ALL_BOARDS)), UI_TIMEOUT_MS)
        }
    }

    private fun androidx.benchmark.macro.MacrobenchmarkScope.drawAndEraseStroke() {
        val pageNode = onElementOrNull(timeoutMs = UI_TIMEOUT_MS) { isPageArea() } ?: return
        val bounds = pageNode.visibleBounds
        val xStart = bounds.left + (bounds.width() * STROKE_START_X).toInt()
        val xEnd = bounds.left + (bounds.width() * STROKE_END_X).toInt()
        val eraseY = bounds.top + (bounds.height() * STROKE_Y_FRACTION).toInt()
        repeat(PERSISTED_PROFILE_STROKES) { index ->
            val yFrac = STROKE_BATCH_BASE_Y + index * STROKE_BATCH_STEP_Y
            val y = bounds.top + (bounds.height() * yFrac).toInt()
            device.swipe(xStart, y, xEnd, y, STROKE_STEPS)
        }
        device.swipe(xStart, eraseY, xEnd, eraseY, STROKE_STEPS)
        device.waitForIdle()

        selectTool(LABEL_ERASER)
        device.swipe(
            bounds.left + (bounds.width() * ERASE_START_X).toInt(),
            eraseY,
            bounds.left + (bounds.width() * ERASE_END_X).toInt(),
            eraseY,
            ERASE_STEPS,
        )
        device.waitForIdle()
        selectTool(LABEL_PEN)
    }

    private fun androidx.benchmark.macro.MacrobenchmarkScope.addAndSwitchPages() {
        device.findObject(By.descStartsWith(ADD_PAGE_PREFIX))?.click()
        device.wait(Until.hasObject(By.desc(LABEL_PREVIOUS_PAGE).enabled(true)), UI_TIMEOUT_MS)
        device.findObject(By.desc(LABEL_PREVIOUS_PAGE))?.click()
        device.wait(Until.hasObject(By.desc(LABEL_NEXT_PAGE).enabled(true)), UI_TIMEOUT_MS)
        device.findObject(By.desc(LABEL_NEXT_PAGE))?.click()
        device.waitForIdle()
    }

    private fun MacrobenchmarkScope.exercisePagesPresentAndShare() {
        device.findObject(By.textStartsWith(PAGE_COUNTER_PREFIX))?.click()
        if (device.wait(Until.hasObject(By.text(LABEL_PAGES_TITLE)), SHORT_TIMEOUT_MS)) {
            device.waitForIdle()
            device.pressBack()
            device.waitForIdle()
        }
        device.findObject(By.desc(LABEL_PRESENT))?.click()
        if (device.wait(Until.hasObject(By.desc(LABEL_EXIT_PRESENT)), SHORT_TIMEOUT_MS)) {
            device.waitForIdle()
            device.findObject(By.desc(LABEL_EXIT_PRESENT))?.click() ?: device.pressBack()
            device.wait(Until.hasObject(By.desc(LABEL_ALL_BOARDS)), UI_TIMEOUT_MS)
        }
        device.findObject(By.desc(LABEL_SHARE_PDF))?.click()
        if (device.wait(Until.hasObject(By.text(LABEL_PDF_OPTIONS)), SHORT_TIMEOUT_MS)) {
            device.waitForIdle()
            device.pressBack()
            device.wait(Until.hasObject(By.desc(LABEL_ALL_BOARDS)), UI_TIMEOUT_MS)
        }
        device.findObject(By.desc(LABEL_AUTOPILOT))?.click()
        if (device.wait(Until.hasObject(By.text(LABEL_AUTOPILOT_TITLE)), SHORT_TIMEOUT_MS)) {
            device.findObject(By.text(LABEL_STARTER_MATH))?.click()
            device.waitForIdle()
            device.pressBack()
            device.wait(Until.hasObject(By.desc(LABEL_ALL_BOARDS)), UI_TIMEOUT_MS)
        }
    }

    private fun androidx.benchmark.macro.MacrobenchmarkScope.navigateHomeAndOpenFirstBoard() {
        device.findObject(By.desc(LABEL_ALL_BOARDS))?.click()
        device.wait(Until.hasObject(By.text(LABEL_BOARDS_TITLE)), UI_TIMEOUT_MS)
        device.waitForIdle()

        // Cold start directly to Home now that startOnHome is persisted.
        killProcess()
        startActivityAndWait()
        device.wait(Until.hasObject(By.text(LABEL_BOARDS_TITLE)), UI_TIMEOUT_MS)
        device.waitForIdle()

        // Reopen the first board from Home.
        device.findObject(By.descContains(EDITED_SPOKEN_TOKEN))?.click()
        device.wait(Until.hasObject(By.desc(LABEL_ALL_BOARDS)), UI_TIMEOUT_MS)
        device.waitForIdle()
    }

    private fun androidx.benchmark.macro.MacrobenchmarkScope.selectTool(label: String) {
        val node = onElementOrNull(timeoutMs = UI_TIMEOUT_MS) {
            isCheckable && listOf(this).plus(children()).any { it.contentDescription?.toString() == label }
        }
        if (node != null && !node.isChecked) {
            node.click()
            device.waitForIdle()
        }
    }

    private fun AccessibilityNodeInfo.isPageArea(): Boolean =
        contentDescription?.toString()?.let { it.startsWith("Page ") && it.contains(" item") } == true

    private companion object {
        const val TARGET_PACKAGE = "com.advik.whiteboard"
        const val LABEL_ALL_BOARDS = "All boards"
        const val LABEL_BOARDS_TITLE = "Boards"
        const val LABEL_NEW_BOARD = "New board"
        const val LABEL_PEN = "Pen"
        const val LABEL_ERASER = "Eraser"
        const val LABEL_PREVIOUS_PAGE = "Previous page"
        const val LABEL_NEXT_PAGE = "Next page"
        const val LABEL_ZOOM_IN = "Zoom in"
        const val LABEL_ZOOM_OUT = "Zoom out"
        const val LABEL_FIT_PAGE = "Fit page"
        const val LABEL_MOVE_RIGHT = "Move page right"
        const val LABEL_PAGES_TITLE = "Pages"
        const val LABEL_PRESENT = "Present"
        const val LABEL_EXIT_PRESENT = "Exit present mode"
        const val LABEL_SHARE_PDF = "Share PDF"
        const val LABEL_PDF_OPTIONS = "PDF options"
        const val LABEL_AUTOPILOT = "Autopilot"
        const val LABEL_AUTOPILOT_TITLE = "Autopilot"
        const val LABEL_STARTER_MATH = "Math example"
        const val PAGE_COUNTER_PREFIX = "Page "
        const val ADD_PAGE_PREFIX = "Add page after page "
        const val EDITED_SPOKEN_TOKEN = ", edited "
        const val UI_TIMEOUT_MS = 10_000L
        const val SHORT_TIMEOUT_MS = 3_000L
        const val STROKE_Y_FRACTION = 0.5f
        const val STROKE_BATCH_BASE_Y = 0.2f
        const val STROKE_BATCH_STEP_Y = 0.03f
        const val PERSISTED_PROFILE_STROKES = 8
        const val STROKE_START_X = 0.25f
        const val STROKE_END_X = 0.75f
        const val ERASE_START_X = 0.15f
        const val ERASE_END_X = 0.85f
        const val STROKE_STEPS = 16
        const val ERASE_STEPS = 24
    }
}

private const val PROFILE_ZOOM_STEPS = 12
private const val PROFILE_ZOOM_FRAME_MS = 16L

private fun MacrobenchmarkScope.injectPinchOrPan(bounds: Rect, startSpan: Float, endSpan: Float, shiftX: Float) {
    val cx = bounds.exactCenterX()
    val cy = bounds.exactCenterY()
    val w = bounds.width().toFloat()
    val downTime = SystemClock.uptimeMillis()
    val pDown = MotionEvent.ACTION_POINTER_DOWN or (1 shl MotionEvent.ACTION_POINTER_INDEX_SHIFT)
    val pUp = MotionEvent.ACTION_POINTER_UP or (1 shl MotionEvent.ACTION_POINTER_INDEX_SHIFT)
    dispatchTwoFinger(downTime, downTime, MotionEvent.ACTION_DOWN, 1, cx - w * startSpan, cy, cx + w * startSpan, cy)
    dispatchTwoFinger(
        downTime,
        SystemClock.uptimeMillis(),
        pDown,
        2,
        cx - w * startSpan,
        cy,
        cx + w * startSpan,
        cy,
    )
    repeat(PROFILE_ZOOM_STEPS) { index ->
        SystemClock.sleep(PROFILE_ZOOM_FRAME_MS)
        val t = (index + 1).toFloat() / PROFILE_ZOOM_STEPS
        val span = w * (startSpan + (endSpan - startSpan) * t)
        val shiftedCx = cx + w * shiftX * t
        dispatchTwoFinger(
            downTime,
            SystemClock.uptimeMillis(),
            MotionEvent.ACTION_MOVE,
            2,
            shiftedCx - span,
            cy,
            shiftedCx + span,
            cy,
        )
    }
    val endCx = cx + w * shiftX
    val endHalf = w * endSpan
    dispatchTwoFinger(downTime, SystemClock.uptimeMillis(), pUp, 2, endCx - endHalf, cy, endCx + endHalf, cy)
    dispatchTwoFinger(
        downTime,
        SystemClock.uptimeMillis(),
        MotionEvent.ACTION_UP,
        1,
        endCx - endHalf,
        cy,
        endCx + endHalf,
        cy,
    )
}

@Suppress("LongParameterList")
private fun MacrobenchmarkScope.dispatchTwoFinger(
    downTime: Long,
    eventTime: Long,
    action: Int,
    count: Int,
    x0: Float,
    y0: Float,
    x1: Float,
    y1: Float,
) {
    val props = Array(count) { id ->
        MotionEvent.PointerProperties().apply {
            this.id = id
            toolType = MotionEvent.TOOL_TYPE_FINGER
        }
    }
    val coords = Array(count) { id ->
        MotionEvent.PointerCoords().apply {
            x = if (id == 0) x0 else x1
            y = if (id == 0) y0 else y1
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
        check(uiAutomation.injectInputEvent(event, true)) { "Two-finger gesture event rejected" }
    } finally {
        event.recycle()
    }
}
