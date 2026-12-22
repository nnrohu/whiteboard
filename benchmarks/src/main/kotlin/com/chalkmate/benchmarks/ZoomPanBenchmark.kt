package com.chalkmate.benchmarks

import android.graphics.Rect
import android.os.SystemClock
import android.view.InputDevice
import android.view.MotionEvent
import androidx.benchmark.macro.BaselineProfileMode
import androidx.benchmark.macro.CompilationMode
import androidx.benchmark.macro.FrameTimingMetric
import androidx.benchmark.macro.MacrobenchmarkScope
import androidx.benchmark.macro.junit4.MacrobenchmarkRule
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.filters.LargeTest
import androidx.test.uiautomator.By
import androidx.test.uiautomator.Until
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

/**
 * Macrobenchmark measuring frame timing during pinch zoom and two-finger pan on the 1,000-stroke
 * board (`S4-15`, `P1`): pinch in, pan, pinch out.
 */
@LargeTest
@RunWith(AndroidJUnit4::class)
class ZoomPanBenchmark {
    @get:Rule
    val benchmarkRule = MacrobenchmarkRule()

    @Test
    fun pinchZoomAndPanThousandStrokes() {
        var pageBounds = Rect()
        benchmarkRule.measureRepeated(
            packageName = TARGET_PACKAGE,
            metrics = listOf(FrameTimingMetric()),
            compilationMode = PROFILE_REQUIRED,
            startupMode = null,
            iterations = BENCHMARK_ITERATIONS,
            setupBlock = {
                if (iteration == null || iteration == 0) {
                    resetToCleanBoard(skipProfileInstall = false)
                    seedThousandStrokeBoard()
                    startActivityAndWait()
                    waitForPage(pageNumber = 1, pageCount = 1, itemCount = EXPECTED_SEEDED_STROKES)
                }
                resetToFitPageIfZoomed()
                pageBounds = findPageBounds()
                device.waitForIdle()
            },
        ) {
            performPinchPanPinchOut(pageBounds)
            assertTrue(
                "Expected board to remain zoomed after pinch-in, pan, and partial pinch-out",
                device.wait(Until.hasObject(By.desc(LABEL_ZOOM_OUT).enabled(true)), VERIFY_TIMEOUT_MS),
            )
        }
    }

    private fun MacrobenchmarkScope.resetToFitPageIfZoomed() {
        val fitButton = device.findObject(By.desc(LABEL_FIT_PAGE).enabled(true))
        if (fitButton != null) {
            fitButton.click()
            device.wait(Until.hasObject(By.desc(LABEL_ZOOM_OUT).enabled(false)), VERIFY_TIMEOUT_MS)
        }
    }

    private fun MacrobenchmarkScope.findPageBounds(): Rect = onElement(timeoutMs = UI_TIMEOUT_MS) {
        contentDescription?.toString()?.let { it.startsWith("Page ") && it.contains(" item") } == true
    }.visibleBounds

    private fun MacrobenchmarkScope.performPinchPanPinchOut(bounds: Rect) {
        val cx = bounds.exactCenterX()
        val cy = bounds.exactCenterY()
        val w = bounds.width().toFloat()
        val h = bounds.height().toFloat()

        // Pinch in (~3.5x), pan across strokes, then pinch partially back out (~1.8x).
        injectTwoFingerGesture(
            startHalfSpanX = w * PINCH_START_FRAC,
            endHalfSpanX = w * PINCH_WIDE_FRAC,
            centerStartX = cx,
            centerStartY = cy,
            centerEndX = cx,
            centerEndY = cy,
            steps = GESTURE_STEPS,
        )
        injectTwoFingerGesture(
            startHalfSpanX = w * PAN_SPAN_FRAC,
            endHalfSpanX = w * PAN_SPAN_FRAC,
            centerStartX = cx + w * PAN_OFFSET_FRAC,
            centerStartY = cy + h * PAN_OFFSET_FRAC,
            centerEndX = cx - w * PAN_OFFSET_FRAC,
            centerEndY = cy - h * PAN_OFFSET_FRAC,
            steps = GESTURE_STEPS,
        )
        injectTwoFingerGesture(
            startHalfSpanX = w * PINCH_WIDE_FRAC,
            endHalfSpanX = w * PINCH_PARTIAL_OUT_FRAC,
            centerStartX = cx,
            centerStartY = cy,
            centerEndX = cx,
            centerEndY = cy,
            steps = GESTURE_STEPS,
        )
    }

    @Suppress("LongParameterList")
    private fun MacrobenchmarkScope.injectTwoFingerGesture(
        startHalfSpanX: Float,
        endHalfSpanX: Float,
        centerStartX: Float,
        centerStartY: Float,
        centerEndX: Float,
        centerEndY: Float,
        steps: Int,
    ) {
        val downTime = SystemClock.uptimeMillis()
        dispatchMultiTouch(downTime, downTime, MotionEvent.ACTION_DOWN, 1, centerStartX - startHalfSpanX, centerStartY)
        dispatchMultiTouch(
            downTime,
            SystemClock.uptimeMillis(),
            MotionEvent.ACTION_POINTER_DOWN or (1 shl MotionEvent.ACTION_POINTER_INDEX_SHIFT),
            2,
            centerStartX - startHalfSpanX,
            centerStartY,
            centerStartX + startHalfSpanX,
            centerStartY,
        )
        for (step in 1..steps) {
            SystemClock.sleep(FRAME_STEP_MS)
            val t = step.toFloat() / steps.toFloat()
            val halfSpan = startHalfSpanX + (endHalfSpanX - startHalfSpanX) * t
            val cx = centerStartX + (centerEndX - centerStartX) * t
            val cy = centerStartY + (centerEndY - centerStartY) * t
            dispatchMultiTouch(
                downTime,
                SystemClock.uptimeMillis(),
                MotionEvent.ACTION_MOVE,
                2,
                cx - halfSpan,
                cy,
                cx + halfSpan,
                cy,
            )
        }
        SystemClock.sleep(FRAME_STEP_MS)
        val finalX0 = centerEndX - endHalfSpanX
        val finalX1 = centerEndX + endHalfSpanX
        dispatchMultiTouch(
            downTime,
            SystemClock.uptimeMillis(),
            MotionEvent.ACTION_POINTER_UP or (1 shl MotionEvent.ACTION_POINTER_INDEX_SHIFT),
            2,
            finalX0,
            centerEndY,
            finalX1,
            centerEndY,
        )
        dispatchMultiTouch(downTime, SystemClock.uptimeMillis(), MotionEvent.ACTION_UP, 1, finalX0, centerEndY)
    }

    @Suppress("LongParameterList")
    private fun MacrobenchmarkScope.dispatchMultiTouch(
        downTime: Long,
        eventTime: Long,
        action: Int,
        pointerCount: Int,
        x0: Float,
        y0: Float,
        x1: Float = x0,
        y1: Float = y0,
    ) {
        val props = Array(pointerCount) { idx ->
            MotionEvent.PointerProperties().apply {
                id = idx
                toolType = MotionEvent.TOOL_TYPE_FINGER
            }
        }
        val coords = Array(pointerCount) { idx ->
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
            pointerCount,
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
            assertTrue("Injected two-finger event rejected", uiAutomation.injectInputEvent(event, true))
        } finally {
            event.recycle()
        }
    }

    private companion object {
        val PROFILE_REQUIRED = CompilationMode.Partial(baselineProfileMode = BaselineProfileMode.Require)
        const val LABEL_ZOOM_OUT = "Zoom out"
        const val LABEL_FIT_PAGE = "Fit page"
        const val UI_TIMEOUT_MS = 10_000L
        const val VERIFY_TIMEOUT_MS = 3_000L
        const val FRAME_STEP_MS = 16L
        const val GESTURE_STEPS = 20
        const val PINCH_START_FRAC = 0.10f
        const val PINCH_WIDE_FRAC = 0.35f
        const val PINCH_PARTIAL_OUT_FRAC = 0.18f
        const val PAN_SPAN_FRAC = 0.12f
        const val PAN_OFFSET_FRAC = 0.12f
    }
}
