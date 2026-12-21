package com.chalkmate.core.ink.api

import android.graphics.Bitmap
import android.os.SystemClock
import android.view.InputDevice
import android.view.MotionEvent
import android.view.View
import androidx.activity.ComponentActivity
import androidx.compose.runtime.Composable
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
import com.chalkmate.core.model.Brush
import com.chalkmate.core.model.BrushFamily
import com.chalkmate.core.model.ColorToken
import com.chalkmate.core.model.Element
import com.chalkmate.core.model.ElementId
import com.chalkmate.core.model.Page
import com.chalkmate.core.model.PageId
import com.chalkmate.core.model.StrokePoint
import com.chalkmate.core.model.StrokeSplitter
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import kotlin.math.abs
import kotlin.math.roundToInt
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue
import android.graphics.Color as AndroidColor

@RunWith(AndroidJUnit4::class)
class InkStylusOnlyAndDrawnTest {
    @get:Rule
    val composeRule = createAndroidComposeRule<ComponentActivity>()
    private var nextId = 1
    private fun nextElementId(): ElementId = ElementId("e_${nextId++}")

    @Test
    fun stylusOnlyFiltersToolTypesAndMatchesSprint1WhenOff() {
        val finished = mutableListOf<List<Element.Stroke>>()
        val erased = mutableListOf<ElementId>()
        var fingerIgnored = 0
        var stylusOnly by mutableStateOf(true)
        var tool by mutableStateOf<InkSurfaceTool>(InkSurfaceTool.Pen(ColorToken("ink.default")))
        val target = makeStroke("e_target", 200.0 to 450.0, 1400.0 to 450.0)
        lateinit var host: View

        composeRule.setContent {
            host = LocalView.current
            PageHost(PAGE_W, PAGE_H) {
                InkDrawingSurface(
                    strokes = listOf(target),
                    tool = tool,
                    palette = PALETTE,
                    onStrokesFinished = { _, p -> finished += p },
                    onEraseHits = erased::addAll,
                    pageId = PAGE_1,
                    idProvider = ::nextElementId,
                    stylusOnly = stylusOnly,
                    onFingerIgnored = { fingerIgnored++ },
                )
            }
        }
        composeRule.waitForIdle()

        // Finger and unknown are ignored and reported once per down (not per move), for pen and eraser.
        stroke(host, MotionEvent.TOOL_TYPE_FINGER, 120f, 80f, 420f, 80f)
        stroke(host, MotionEvent.TOOL_TYPE_UNKNOWN, 120f, 120f, 420f, 120f)
        SystemClock.sleep(SETTLE_MS)
        assertEquals(0, finished.size)
        assertEquals(2, fingerIgnored)
        composeRule.runOnUiThread { tool = InkSurfaceTool.Eraser }
        composeRule.waitForIdle()
        stroke(host, MotionEvent.TOOL_TYPE_FINGER, 320f, 100f, 320f, 260f)
        SystemClock.sleep(SETTLE_MS)
        assertEquals(emptyList(), erased)
        assertEquals(3, fingerIgnored)

        // Stylus tip, eraser end, and mouse all draw and erase without firing onFingerIgnored.
        composeRule.runOnUiThread { tool = InkSurfaceTool.Pen(ColorToken("ink.default")) }
        composeRule.waitForIdle()
        stroke(host, MotionEvent.TOOL_TYPE_STYLUS, 120f, 80f, 420f, 80f)
        composeRule.waitUntil(WAIT_MS) { finished.size == 1 }
        stroke(host, MotionEvent.TOOL_TYPE_ERASER, 120f, 120f, 420f, 120f)
        composeRule.waitUntil(WAIT_MS) { finished.size == 2 }
        stroke(host, MotionEvent.TOOL_TYPE_MOUSE, 120f, 160f, 420f, 160f)
        composeRule.waitUntil(WAIT_MS) { finished.size == 3 }
        composeRule.runOnUiThread { tool = InkSurfaceTool.Eraser }
        composeRule.waitForIdle()
        stroke(host, MotionEvent.TOOL_TYPE_ERASER, 320f, 100f, 320f, 260f)
        composeRule.waitUntil(WAIT_MS) { erased == listOf(target.id) }
        assertEquals(3, fingerIgnored)

        // With stylusOnly off, every tool type draws.
        finished.clear()
        composeRule.runOnUiThread {
            tool = InkSurfaceTool.Pen(ColorToken("ink.default"))
            stylusOnly = false
        }
        composeRule.waitForIdle()
        ALL_TYPES.forEachIndexed { i, t ->
            stroke(host, t, 120f, 60f + i * 45f, 420f, 60f + i * 45f)
            composeRule.waitUntil(WAIT_MS) { finished.size == i + 1 }
        }
        assertEquals(3, fingerIgnored)
    }

    @Test
    fun stylusOnlyPalmRestingFirstStillLetsStylusDrawWithoutPalmWetInk() {
        val finished = mutableListOf<List<Element.Stroke>>()
        var fingerIgnored = 0
        lateinit var host: View
        composeRule.setContent {
            host = LocalView.current
            PageHost(PAGE_W, PAGE_H) {
                InkDrawingSurface(
                    strokes = emptyList(),
                    tool = InkSurfaceTool.Pen(ColorToken("ink.default")),
                    palette = PALETTE,
                    onStrokesFinished = { _, p -> finished += p },
                    onEraseHits = {},
                    pageId = PAGE_1,
                    idProvider = ::nextElementId,
                    stylusOnly = true,
                    onFingerIgnored = { fingerIgnored++ },
                )
            }
        }
        composeRule.waitForIdle()
        val pY = OFFSET + 270f
        val sY = OFFSET + 90f
        val t0 = SystemClock.uptimeMillis()
        composeRule.runOnUiThread {
            send(host, t0, 0, MotionEvent.ACTION_DOWN, Pt(0, OFFSET + 80f, pY, FINGER))
            send(host, t0, 16, MotionEvent.ACTION_MOVE, Pt(0, OFFSET + 260f, pY, FINGER))
            val pDown = MotionEvent.ACTION_POINTER_DOWN or (1 shl MotionEvent.ACTION_POINTER_INDEX_SHIFT)
            send(host, t0, 32, pDown, Pt(0, OFFSET + 260f, pY, FINGER), Pt(1, OFFSET + 100f, sY, STYLUS))
            for (k in 1..4) {
                val p = Pt(0, OFFSET + 260f + k * 25f, pY, FINGER)
                val s = Pt(1, OFFSET + 100f + k * 70f, sY, STYLUS)
                send(host, t0, 32 + k * 16L, MotionEvent.ACTION_MOVE, p, s)
            }
        }
        SystemClock.sleep(RENDER_MS)
        val loc = IntArray(2).also { host.getLocationOnScreen(it) }.let { intArrayOf(it[0] + OFFSET, it[1] + OFFSET) }
        val shot = focusedScreenshot()
        val palmLuma = minLuma(shot, loc[0] + 120, loc[0] + 340, loc[1] + 270)
        val p1Up = MotionEvent.ACTION_POINTER_UP or (1 shl MotionEvent.ACTION_POINTER_INDEX_SHIFT)
        composeRule.runOnUiThread {
            send(host, t0, 112, p1Up, Pt(0, OFFSET + 360f, pY, FINGER), Pt(1, OFFSET + 420f, sY, STYLUS))
            send(host, t0, 128, MotionEvent.ACTION_UP, Pt(0, OFFSET + 360f, pY, FINGER))
        }
        composeRule.waitUntil(WAIT_MS) { finished.size == 1 }
        assertTrue(palmLuma > 245, "Palm drew wet ink: luma=$palmLuma")
        composeRule.waitUntil(WAIT_MS) { finished.size == 1 }
        assertTrue(finished.single().single().points.all { abs(it.y - (90.0 / PAGE_H) * Page.HEIGHT) < 40.0 })
        assertEquals(1, fingerIgnored)
    }

    @Test
    fun dryPageDrawnFiresAfterDrawAndHandlesZeroSizeAndEmptyPages() {
        val drawn = mutableListOf<PageId?>()
        var inComposition = false
        var sawInComposition = false
        var w by mutableStateOf(0)
        var h by mutableStateOf(0)
        var page by mutableStateOf(PAGE_1)
        var strokes by mutableStateOf(listOf(makeStroke("e_d", 200.0 to 450.0, 1400.0 to 450.0)))
        lateinit var host: View
        composeRule.setContent {
            host = LocalView.current
            inComposition = true
            PageHost(w, h) {
                InkDrawingSurface(
                    strokes = strokes,
                    tool = InkSurfaceTool.Pen(ColorToken("ink.default")),
                    palette = PALETTE,
                    onStrokesFinished = { _, _ -> },
                    onEraseHits = {},
                    pageId = page,
                    onDryPageDrawn = {
                        if (inComposition) sawInComposition = true
                        drawn += it
                    },
                )
            }
            inComposition = false
        }
        composeRule.waitForIdle()
        SystemClock.sleep(SETTLE_MS)
        assertTrue(drawn.isEmpty(), "Zero-size surface must not report drawn")
        composeRule.runOnUiThread {
            w = PAGE_W
            h = PAGE_H
        }
        composeRule.waitUntil(WAIT_MS) { drawn == listOf<PageId?>(PAGE_1) }
        assertFalse(sawInComposition)
        SystemClock.sleep(RENDER_MS)
        val loc = IntArray(2).also { host.getLocationOnScreen(it) }.let { intArrayOf(it[0] + OFFSET, it[1] + OFFSET) }
        assertTrue(minLuma(focusedScreenshot(), loc[0] + 180, loc[0] + 420, loc[1] + 180) < 200)
        composeRule.runOnUiThread { strokes = strokes + makeStroke("e_d2", 200.0 to 250.0, 1400.0 to 250.0) }
        composeRule.waitForIdle()
        SystemClock.sleep(SETTLE_MS)
        assertEquals(listOf<PageId?>(PAGE_1), drawn)
        composeRule.runOnUiThread {
            page = PAGE_2
            strokes = emptyList()
        }
        composeRule.waitUntil(WAIT_MS) { drawn == listOf<PageId?>(PAGE_1, PAGE_2) }
    }

    @Composable
    private fun PageHost(w: Int, h: Int, content: @Composable () -> Unit) {
        Layout(content = content, modifier = Modifier.drawBehind { drawRect(Color.LightGray) }) { m, c ->
            val p = m.map { it.measure(Constraints.fixed(w, h)) }
            layout(c.maxWidth, c.maxHeight) { p.forEach { it.placeRelative(OFFSET, OFFSET) } }
        }
    }

    private fun stroke(host: View, type: Int, x0: Float, y0: Float, x1: Float, y1: Float) {
        val t0 = SystemClock.uptimeMillis()
        composeRule.runOnUiThread {
            send(host, t0, 0, MotionEvent.ACTION_DOWN, Pt(0, OFFSET + x0, OFFSET + y0, type))
            for (i in 1..4) {
                val f = i / 4f
                send(
                    host,
                    t0,
                    i * 16L,
                    MotionEvent.ACTION_MOVE,
                    Pt(0, OFFSET + x0 + (x1 - x0) * f, OFFSET + y0 + (y1 - y0) * f, type),
                )
            }
            send(host, t0, 80L, MotionEvent.ACTION_UP, Pt(0, OFFSET + x1, OFFSET + y1, type))
        }
    }

    private data class Pt(val id: Int, val x: Float, val y: Float, val toolType: Int)

    private fun send(host: View, down: Long, dt: Long, action: Int, vararg pts: Pt) {
        val props =
            Array(pts.size) { i ->
                MotionEvent.PointerProperties().apply {
                    id = pts[i].id
                    toolType = pts[i].toolType
                }
            }
        val coords =
            Array(pts.size) { i ->
                MotionEvent.PointerCoords().apply {
                    x = pts[i].x
                    y = pts[i].y
                    pressure = 1f
                    size = 1f
                }
            }
        val first = pts.first().toolType
        val src = when (first) {
            STYLUS, MotionEvent.TOOL_TYPE_ERASER -> InputDevice.SOURCE_STYLUS
            MotionEvent.TOOL_TYPE_MOUSE -> InputDevice.SOURCE_MOUSE
            else -> InputDevice.SOURCE_TOUCHSCREEN
        }
        val btns = if (first == MotionEvent.TOOL_TYPE_MOUSE &&
            action != MotionEvent.ACTION_UP
        ) {
            MotionEvent.BUTTON_PRIMARY
        } else {
            0
        }
        MotionEvent.obtain(
            down, down + dt, action, pts.size, props, coords, 0, btns, 1f, 1f, 0, 0, src, 0,
        ).also {
            host.dispatchTouchEvent(it)
            it.recycle()
        }
    }

    private fun focusedScreenshot(): Bitmap {
        composeRule.waitUntil(WAIT_MS) {
            var ok = false
            composeRule.runOnUiThread { ok = composeRule.activity.hasWindowFocus() }
            ok
        }
        return InstrumentationRegistry.getInstrumentation().uiAutomation.takeScreenshot()
    }

    private fun minLuma(b: Bitmap, x0: Int, x1: Int, y: Int): Int =
        (x0.coerceIn(0, b.width - 1)..x1.coerceIn(0, b.width - 1) step 4).minOf { px ->
            ((y - 10).coerceIn(0, b.height - 1)..(y + 10).coerceIn(0, b.height - 1)).minOf { py ->
                val c = b.getPixel(px, py)
                val r = 0.2126 * AndroidColor.red(c)
                val g = 0.7152 * AndroidColor.green(c)
                val bl = 0.0722 * AndroidColor.blue(c)
                (r + g + bl).roundToInt()
            }
        }

    private fun makeStroke(id: String, vararg coords: Pair<Double, Double>): Element.Stroke {
        val pts = coords.mapIndexed { i, (x, y) -> StrokePoint(x, y, 0.5, i * 8L) }
        val brush = Brush(BrushFamily.PEN, InkBrushes.PEN_SIZE_PAGE_UNITS, ColorToken("ink.default"))
        return Element.Stroke(ElementId(id), StrokeSplitter.computeBounds(pts), brush, pts)
    }

    private companion object {
        const val OFFSET = 80
        const val PAGE_W = 640
        const val PAGE_H = 360
        const val WAIT_MS = 5_000L
        const val RENDER_MS = 250L
        const val SETTLE_MS = 180L
        const val FINGER = MotionEvent.TOOL_TYPE_FINGER
        const val STYLUS = MotionEvent.TOOL_TYPE_STYLUS
        val ALL_TYPES =
            listOf(
                FINGER,
                MotionEvent.TOOL_TYPE_UNKNOWN,
                STYLUS,
                MotionEvent.TOOL_TYPE_ERASER,
                MotionEvent.TOOL_TYPE_MOUSE,
            )
        val PAGE_1 = PageId("p_1")
        val PAGE_2 = PageId("p_2")
        val PALETTE = InkSurfacePalette(Color(0xFFFFFFFF), false, mapOf("ink.default" to Color(0xFF111827)))
    }
}
