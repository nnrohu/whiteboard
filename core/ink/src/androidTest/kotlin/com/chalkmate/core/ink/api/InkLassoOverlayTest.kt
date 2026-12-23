package com.chalkmate.core.ink.api

import android.graphics.Bitmap
import android.os.SystemClock
import android.view.InputDevice
import android.view.MotionEvent
import android.view.View
import androidx.activity.ComponentActivity
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.Layout
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.test.junit4.v2.createAndroidComposeRule
import androidx.compose.ui.unit.Constraints
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import com.chalkmate.core.model.ColorToken
import com.chalkmate.core.model.Element
import com.chalkmate.core.model.ElementId
import com.chalkmate.core.model.Page
import com.chalkmate.core.model.PageId
import com.chalkmate.core.model.StrokeTransform
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import kotlin.math.abs
import kotlin.test.assertEquals
import kotlin.test.assertTrue
import android.graphics.Color as AndroidColor

@RunWith(AndroidJUnit4::class)
class InkLassoOverlayTest {
    @get:Rule
    val composeRule = createAndroidComposeRule<ComponentActivity>()

    @Test
    fun lassoLoopSelectsDrawnStrokeDragsWithClampedCommitAndTapOutsideClears() {
        var strokes by mutableStateOf<List<Element.Stroke>>(emptyList())
        var lassoEnabled by mutableStateOf(false)
        var selectedIds by mutableStateOf<List<ElementId>>(emptyList())
        val selectionChanges = mutableListOf<List<ElementId>>()
        val moveCommits = mutableListOf<Triple<List<ElementId>, Double, Double>>()
        var finishedWhileLasso = 0
        var eraseHits = 0
        var nextId = 1
        lateinit var hostView: View

        composeRule.setContent {
            hostView = LocalView.current
            Layout(
                content = {
                    InkDrawingSurface(
                        strokes = strokes,
                        tool = InkSurfaceTool.Pen(ColorToken("ink.default")),
                        palette = LIGHT_PALETTE,
                        onStrokesFinished = { _, parts ->
                            if (lassoEnabled) finishedWhileLasso += parts.size
                            strokes = strokes + parts
                        },
                        onEraseHits = { eraseHits += it.size },
                        pageId = PAGE_1,
                        idProvider = { ElementId("e_${nextId++}") },
                        lassoEnabled = lassoEnabled,
                        selectedElementIds = selectedIds,
                        onSelectionChanged = { ids ->
                            selectionChanges += ids
                            selectedIds = ids
                        },
                        onMoveSelectionCommit = { ids, dx, dy -> moveCommits += Triple(ids, dx, dy) },
                    )
                },
                modifier = Modifier.drawBehind { drawRect(Color(0xFF00AA55)) },
            ) { measurables, constraints ->
                val placeables = measurables.map { it.measure(Constraints.fixed(PAGE_W_PX, PAGE_H_PX)) }
                layout(constraints.maxWidth, constraints.maxHeight) {
                    placeables.forEach { it.placeRelative(PAGE_OFFSET_X, PAGE_OFFSET_Y) }
                }
            }
        }
        composeRule.waitForIdle()

        // 1. Draw a real pen stroke inside the page.
        dispatchPolyline(
            hostView,
            PAGE_OFFSET_X + 160f to PAGE_OFFSET_Y + 180f,
            PAGE_OFFSET_X + 280f to PAGE_OFFSET_Y + 180f,
        )
        composeRule.waitUntil(WAIT_TIMEOUT_MS) { strokes.size == 1 }
        val drawnStroke = strokes.single()

        // 2. Enable lasso and draw a closed loop around the stroke.
        composeRule.runOnUiThread { lassoEnabled = true }
        composeRule.waitForIdle()
        dispatchPolyline(
            hostView,
            PAGE_OFFSET_X + 120f to PAGE_OFFSET_Y + 120f,
            PAGE_OFFSET_X + 320f to PAGE_OFFSET_Y + 120f,
            PAGE_OFFSET_X + 320f to PAGE_OFFSET_Y + 240f,
            PAGE_OFFSET_X + 120f to PAGE_OFFSET_Y + 240f,
            PAGE_OFFSET_X + 120f to PAGE_OFFSET_Y + 130f,
        )
        composeRule.waitUntil(WAIT_TIMEOUT_MS) { selectedIds == listOf(drawnStroke.id) }
        composeRule.waitForIdle()
        SystemClock.sleep(RENDER_SETTLE_MS)

        // 3. Drag from inside the selection box past the right edge; hold before lifting.
        val loc = IntArray(2).also { hostView.getLocationOnScreen(it) }
        val downTime = SystemClock.uptimeMillis()
        val dragEndX = PAGE_OFFSET_X + 620f
        val dragEndY = PAGE_OFFSET_Y + 310f
        dispatchDragHold(hostView, downTime, PAGE_OFFSET_X + 220f to PAGE_OFFSET_Y + 180f, dragEndX to dragEndY)
        SystemClock.sleep(RENDER_SETTLE_MS)
        assertTrue(moveCommits.isEmpty(), "Move frames must not commit before pointer up")
        val previewShot = takeScreenshot()
        assertTrue(
            hasBlueOverlayPixels(previewShot, loc[0] + PAGE_OFFSET_X + 575, loc[1] + PAGE_OFFSET_Y + 310),
            "Expected shifted lasso selection preview near right edge while dragging",
        )

        // 4. Lift pointer: exactly one clamped commit matching StrokeTransform.clampDelta.
        composeRule.runOnUiThread {
            sendTouch(hostView, downTime, downTime + 120L, MotionEvent.ACTION_UP, dragEndX, dragEndY)
        }
        composeRule.waitUntil(WAIT_TIMEOUT_MS) { moveCommits.size == 1 }
        val (committedIds, dx, dy) = moveCommits.single()
        val rawDx = (620f - 220f) * (Page.WIDTH / PAGE_W_PX)
        val rawDy = (310f - 180f) * (Page.HEIGHT / PAGE_H_PX)
        val expected = StrokeTransform.clampDelta(drawnStroke.bounds, rawDx, rawDy)
        assertEquals(listOf(drawnStroke.id), committedIds)
        assertTrue(abs(dx - expected.dx) < 2.0, "dx=$dx expected=${expected.dx}")
        assertTrue(abs(dy - expected.dy) < 2.0, "dy=$dy expected=${expected.dy}")
        assertTrue(drawnStroke.bounds.x + drawnStroke.bounds.w + dx <= Page.WIDTH + 0.01)
        assertTrue(drawnStroke.bounds.y + drawnStroke.bounds.h + dy <= Page.HEIGHT + 0.01)

        // 5. Tap outside the selection box to clear selection.
        val tapDown = SystemClock.uptimeMillis()
        composeRule.runOnUiThread {
            sendTouch(hostView, tapDown, tapDown, MotionEvent.ACTION_DOWN, PAGE_OFFSET_X + 30f, PAGE_OFFSET_Y + 30f)
            sendTouch(hostView, tapDown, tapDown + 24L, MotionEvent.ACTION_UP, PAGE_OFFSET_X + 30f, PAGE_OFFSET_Y + 30f)
        }
        composeRule.waitUntil(WAIT_TIMEOUT_MS) { selectedIds.isEmpty() }
        assertTrue(selectionChanges.last().isEmpty())
        assertEquals(0, finishedWhileLasso)
        assertEquals(0, eraseHits)
    }

    private fun hasBlueOverlayPixels(bitmap: Bitmap, centerX: Int, centerY: Int): Boolean {
        val minX = (centerX - 60).coerceIn(0, bitmap.width - 1)
        val maxX = (centerX + 60).coerceIn(0, bitmap.width - 1)
        val minY = (centerY - 40).coerceIn(0, bitmap.height - 1)
        val maxY = (centerY + 40).coerceIn(0, bitmap.height - 1)
        for (px in minX..maxX step 2) {
            for (py in minY..maxY step 2) {
                val c = bitmap.getPixel(px, py)
                if (AndroidColor.blue(c) - AndroidColor.red(c) > 30) return true
            }
        }
        return false
    }

    private fun takeScreenshot(): Bitmap {
        composeRule.waitUntil(WAIT_TIMEOUT_MS) {
            var focused = false
            composeRule.runOnUiThread { focused = composeRule.activity.hasWindowFocus() }
            focused
        }
        return InstrumentationRegistry.getInstrumentation().uiAutomation.takeScreenshot()
    }

    private fun dispatchPolyline(hostView: View, vararg points: Pair<Float, Float>) {
        val down = SystemClock.uptimeMillis()
        composeRule.runOnUiThread {
            sendTouch(hostView, down, down, MotionEvent.ACTION_DOWN, points[0].first, points[0].second)
            for (i in 1..points.lastIndex) {
                sendTouch(hostView, down, down + i * 16L, MotionEvent.ACTION_MOVE, points[i].first, points[i].second)
            }
            val last = points.last()
            sendTouch(hostView, down, down + points.size * 16L, MotionEvent.ACTION_UP, last.first, last.second)
        }
    }

    private fun dispatchDragHold(hostView: View, downTime: Long, start: Pair<Float, Float>, end: Pair<Float, Float>) {
        composeRule.runOnUiThread {
            sendTouch(hostView, downTime, downTime, MotionEvent.ACTION_DOWN, start.first, start.second)
            for (step in 1..4) {
                val t = step / 4f
                val x = start.first + (end.first - start.first) * t
                val y = start.second + (end.second - start.second) * t
                sendTouch(hostView, downTime, downTime + step * 16L, MotionEvent.ACTION_MOVE, x, y)
            }
        }
    }

    private fun sendTouch(view: View, down: Long, eventTime: Long, action: Int, x: Float, y: Float) {
        val props = arrayOf(
            MotionEvent.PointerProperties().apply {
                id = 0
                toolType = MotionEvent.TOOL_TYPE_FINGER
            },
        )
        val coords = arrayOf(
            MotionEvent.PointerCoords().apply {
                this.x = x
                this.y = y
                pressure = 1f
                size = 1f
            },
        )
        MotionEvent.obtain(
            down,
            eventTime,
            action,
            1,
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
        ).also {
            view.dispatchTouchEvent(it)
            it.recycle()
        }
    }

    private companion object {
        const val PAGE_OFFSET_X = 80
        const val PAGE_OFFSET_Y = 80
        const val PAGE_W_PX = 640
        const val PAGE_H_PX = 360
        const val WAIT_TIMEOUT_MS = 5_000L
        const val RENDER_SETTLE_MS = 200L
        val PAGE_1 = PageId("p_lasso1")
        val LIGHT_PALETTE = InkSurfacePalette(
            pageColor = Color.White,
            isDarkTheme = false,
            strokeColors = mapOf("ink.default" to Color(0xFF111827)),
        )
    }
}
