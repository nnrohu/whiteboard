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
import com.chalkmate.core.ink.internal.LASER_TRAIL_DECAY_MS
import com.chalkmate.core.model.Brush
import com.chalkmate.core.model.BrushFamily
import com.chalkmate.core.model.ColorToken
import com.chalkmate.core.model.Element
import com.chalkmate.core.model.ElementId
import com.chalkmate.core.model.Page
import com.chalkmate.core.model.PageBackground
import com.chalkmate.core.model.PageId
import com.chalkmate.core.model.StrokePoint
import com.chalkmate.core.model.StrokeSplitter
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import kotlin.math.abs
import kotlin.math.roundToInt
import kotlin.test.assertEquals
import kotlin.test.assertTrue
import android.graphics.Color as AndroidColor

@RunWith(AndroidJUnit4::class)
class InkPresentSurfaceTest {
    @get:Rule
    val composeRule = createAndroidComposeRule<ComponentActivity>()

    @Test
    fun rendersReadOnlyPageWithBackgroundAndHighlighterCompositingInLightAndDarkThemes() {
        val pen = makeStroke(
            "e_pen",
            Brush(BrushFamily.PEN, InkBrushes.PEN_SIZE_PAGE_UNITS, ColorToken("ink.blue")),
            200.0 to 450.0,
            1400.0 to 450.0,
        )
        val highlighter = makeStroke(
            "e_hl",
            Brush(BrushFamily.HIGHLIGHTER, InkBrushes.HIGHLIGHTER_SIZE_PAGE_UNITS, ColorToken("highlight.yellow")),
            250.0 to 450.0,
            1350.0 to 450.0,
        )
        val page = Page(id = PageId("p_hl"), background = PageBackground.RULED, elements = listOf(pen, highlighter))
        var activePalette by mutableStateOf(LIGHT_PALETTE)
        var taps = 0
        lateinit var hostView: View

        composeRule.setContent {
            hostView = LocalView.current
            TestPageHost {
                InkPresentSurface(
                    page = page,
                    palette = activePalette,
                    laserColor = LASER_COLOR,
                    laserGlowColor = LASER_GLOW_COLOR,
                    laserEnabled = false,
                    onCanvasTap = { taps++ },
                )
            }
        }
        composeRule.waitForIdle()
        SystemClock.sleep(RENDER_SETTLE_MS)

        val loc = surfaceOriginOnScreen(hostView)
        val lightShot = takeScreenshot()
        assertColorNear(AndroidColor.WHITE, lightShot.getPixel(loc[0] + 40, loc[1] + 40), tolerance = 8)
        val lightHlOnly = lightShot.getPixel(loc[0] + 220, loc[1] + 183)
        val lightPenLuma = sampleRowLuminance(lightShot, loc[0] + 200, loc[0] + 240, loc[1] + 180, 3, findMin = true)
        assertTrue(lightPenLuma < luminanceByte(lightHlOnly), "Light pen under HL should stay darker than HL")

        // Dragging with laser disabled does not alter ink or render laser pixels.
        dispatchTouch(hostView, PAGE_OFFSET_X + 120f, PAGE_OFFSET_Y + 80f, PAGE_OFFSET_X + 360f, PAGE_OFFSET_Y + 80f)
        composeRule.waitForIdle()
        awaitCondition(message = "Expected zero laser pixels while laser disabled") {
            countLaserPixels(takeScreenshot(), loc[0] + 120, loc[0] + 360, loc[1] + 80) == 0
        }
        assertEquals(0, taps)

        // Quick tap triggers onCanvasTap so Present HUD toggles cleanly.
        dispatchTap(hostView, PAGE_OFFSET_X + 200f, PAGE_OFFSET_Y + 90f)
        composeRule.waitForIdle()
        assertEquals(1, taps)

        composeRule.runOnUiThread { activePalette = DARK_PALETTE }
        composeRule.waitForIdle()
        SystemClock.sleep(RENDER_SETTLE_MS)
        val darkShot = takeScreenshot()
        val darkPagePx = darkShot.getPixel(loc[0] + 40, loc[1] + 40)
        assertColorNear(DARK_PAGE_ARGB, darkPagePx, tolerance = 8)
        val darkHlOnly = darkShot.getPixel(loc[0] + 220, loc[1] + 183)
        assertTrue(luminanceByte(darkHlOnly) > luminanceByte(darkPagePx), "Screen HL brightens dark page")
    }

    @Test
    fun laserTrailDrawsClearsImmediatelyOnPageOrToggleChangeAndFadesAfterDecay() {
        var activePage by mutableStateOf(Page(id = PageId("p_1"), background = PageBackground.PLAIN))
        var laserEnabled by mutableStateOf(true)
        var taps = 0
        lateinit var hostView: View

        composeRule.setContent {
            hostView = LocalView.current
            TestPageHost {
                InkPresentSurface(
                    page = activePage,
                    palette = LIGHT_PALETTE,
                    laserColor = LASER_COLOR,
                    laserGlowColor = LASER_GLOW_COLOR,
                    laserEnabled = laserEnabled,
                    onCanvasTap = { taps++ },
                )
            }
        }
        composeRule.waitForIdle()
        val loc = surfaceOriginOnScreen(hostView)

        // Quick tap still fires onCanvasTap even while laserEnabled is true.
        dispatchTap(hostView, PAGE_OFFSET_X + 300f, PAGE_OFFSET_Y + 280f)
        composeRule.waitForIdle()
        assertEquals(1, taps)

        // Drag draws visible laser pixels and does not count as a tap.
        dispatchTouch(
            hostView,
            PAGE_OFFSET_X + 120f,
            PAGE_OFFSET_Y + 120f,
            PAGE_OFFSET_X + 480f,
            PAGE_OFFSET_Y + 120f,
            holdAfterUp = false,
        )
        assertEquals(1, taps)
        awaitCondition(message = "Expected visible red laser pixels after drag") {
            countLaserPixels(takeScreenshot(), loc[0] + 140, loc[0] + 460, loc[1] + 120) > 10
        }

        // Page switch clears trail immediately (well before 1,500 ms decay).
        composeRule.runOnUiThread { activePage = Page(id = PageId("p_2"), background = PageBackground.PLAIN) }
        composeRule.waitForIdle()
        awaitCondition(message = "Laser trail must clear immediately on page change") {
            countLaserPixels(takeScreenshot(), loc[0] + 140, loc[0] + 460, loc[1] + 120) == 0
        }

        // Toggle off clears trail immediately.
        dispatchTouch(hostView, PAGE_OFFSET_X + 120f, PAGE_OFFSET_Y + 180f, PAGE_OFFSET_X + 480f, PAGE_OFFSET_Y + 180f)
        awaitCondition(message = "Expected visible laser pixels before toggle off") {
            countLaserPixels(takeScreenshot(), loc[0] + 140, loc[0] + 460, loc[1] + 180) > 10
        }
        composeRule.runOnUiThread { laserEnabled = false }
        composeRule.waitForIdle()
        awaitCondition(message = "Laser trail must clear immediately when disabled") {
            countLaserPixels(takeScreenshot(), loc[0] + 140, loc[0] + 460, loc[1] + 180) == 0
        }

        // Re-enable and verify trail fades out automatically after LASER_TRAIL_DECAY_MS.
        composeRule.runOnUiThread { laserEnabled = true }
        composeRule.waitForIdle()
        dispatchTouch(hostView, PAGE_OFFSET_X + 120f, PAGE_OFFSET_Y + 220f, PAGE_OFFSET_X + 480f, PAGE_OFFSET_Y + 220f)
        awaitCondition(message = "Expected visible laser pixels before decay") {
            countLaserPixels(takeScreenshot(), loc[0] + 140, loc[0] + 460, loc[1] + 220) > 10
        }
        awaitCondition(
            timeoutMs = LASER_TRAIL_DECAY_MS + DECAY_WAIT_BUFFER_MS,
            message = "Laser trail must fade completely after decay lifetime",
        ) {
            composeRule.waitForIdle()
            countLaserPixels(takeScreenshot(), loc[0] + 140, loc[0] + 460, loc[1] + 220) == 0
        }
    }

    @Test
    fun spotlightAndCurtainRenderAndDragCleanly() {
        var spotlightEnabled by mutableStateOf(true)
        var curtainEnabled by mutableStateOf(false)
        lateinit var hostView: View

        composeRule.setContent {
            hostView = LocalView.current
            TestPageHost {
                InkPresentSurface(
                    page = Page(id = PageId("p_focus1"), background = PageBackground.PLAIN),
                    palette = LIGHT_PALETTE,
                    laserColor = LASER_COLOR,
                    laserGlowColor = LASER_GLOW_COLOR,
                    spotlightEnabled = spotlightEnabled,
                    curtainEnabled = curtainEnabled,
                )
            }
        }
        composeRule.waitForIdle()
        SystemClock.sleep(RENDER_SETTLE_MS)
        val loc = surfaceOriginOnScreen(hostView)

        val spotShot = takeScreenshot()
        assertTrue(
            luminanceByte(spotShot.getPixel(loc[0] + 320, loc[1] + 180)) >
                luminanceByte(spotShot.getPixel(loc[0] + 24, loc[1] + 24)) + 80,
            "Expected bright spotlight cutout inside dimmed slide",
        )

        composeRule.runOnUiThread {
            spotlightEnabled = false
            curtainEnabled = true
        }
        composeRule.waitForIdle()
        awaitCondition(message = "Expected curtain covering top half and uncovering bottom half") {
            val shot = takeScreenshot()
            luminanceByte(shot.getPixel(loc[0] + 320, loc[1] + 80)) < 80 &&
                luminanceByte(shot.getPixel(loc[0] + 320, loc[1] + 300)) > 200
        }

        dispatchTouch(hostView, PAGE_OFFSET_X + 320f, PAGE_OFFSET_Y + 180f, PAGE_OFFSET_X + 320f, PAGE_OFFSET_Y + 320f)
        composeRule.waitForIdle()
        awaitCondition(message = "Expected dragged curtain covering lower row") {
            luminanceByte(takeScreenshot().getPixel(loc[0] + 320, loc[1] + 280)) < 80
        }
    }

    @Test
    fun quickMarkupDrawsAndClearsByTokenAndPageChange() {
        var activePage by mutableStateOf(Page(id = PageId("p_markup1"), background = PageBackground.PLAIN))
        var clearToken by mutableStateOf(0)
        lateinit var hostView: View

        composeRule.setContent {
            hostView = LocalView.current
            TestPageHost {
                InkPresentSurface(
                    page = activePage,
                    palette = LIGHT_PALETTE,
                    laserColor = LASER_COLOR,
                    laserGlowColor = LASER_GLOW_COLOR,
                    quickMarkupEnabled = true,
                    quickMarkupClearToken = clearToken,
                )
            }
        }
        composeRule.waitForIdle()
        SystemClock.sleep(RENDER_SETTLE_MS)
        val loc = surfaceOriginOnScreen(hostView)

        dispatchTouch(hostView, PAGE_OFFSET_X + 120f, PAGE_OFFSET_Y + 140f, PAGE_OFFSET_X + 440f, PAGE_OFFSET_Y + 140f)
        awaitCondition(message = "Expected visible quick markup pixels after drag") {
            countLaserPixels(takeScreenshot(), loc[0] + 140, loc[0] + 420, loc[1] + 140) > 10
        }

        composeRule.runOnUiThread { clearToken += 1 }
        composeRule.waitForIdle()
        awaitCondition(message = "Quick markup must clear on clear token bump") {
            countLaserPixels(takeScreenshot(), loc[0] + 140, loc[0] + 420, loc[1] + 140) == 0
        }

        dispatchTouch(hostView, PAGE_OFFSET_X + 120f, PAGE_OFFSET_Y + 200f, PAGE_OFFSET_X + 440f, PAGE_OFFSET_Y + 200f)
        awaitCondition(message = "Expected visible quick markup pixels before page change") {
            countLaserPixels(takeScreenshot(), loc[0] + 140, loc[0] + 420, loc[1] + 200) > 10
        }
        composeRule.runOnUiThread { activePage = Page(id = PageId("p_markup2"), background = PageBackground.PLAIN) }
        composeRule.waitForIdle()
        awaitCondition(message = "Quick markup must clear on page change") {
            countLaserPixels(takeScreenshot(), loc[0] + 140, loc[0] + 420, loc[1] + 200) == 0
        }
    }

    @Composable
    private fun TestPageHost(content: @Composable () -> Unit) {
        Layout(
            content = content,
            modifier = Modifier.drawBehind { drawRect(Color(0xFF00AA55)) },
        ) { measurables, constraints ->
            val childConstraints = Constraints.fixed(PAGE_W_PX, PAGE_H_PX)
            val placeables = measurables.map { it.measure(childConstraints) }
            val w = if (constraints.hasBoundedWidth) constraints.maxWidth else PAGE_OFFSET_X + PAGE_W_PX + 100
            val h = if (constraints.hasBoundedHeight) constraints.maxHeight else PAGE_OFFSET_Y + PAGE_H_PX + 100
            layout(w, h) { placeables.forEach { it.placeRelative(PAGE_OFFSET_X, PAGE_OFFSET_Y) } }
        }
    }

    private fun awaitCondition(
        timeoutMs: Long = WAIT_TIMEOUT_MS,
        pollMs: Long = POLL_INTERVAL_MS,
        message: String,
        check: () -> Boolean,
    ) {
        val deadline = SystemClock.uptimeMillis() + timeoutMs
        while (SystemClock.uptimeMillis() < deadline) {
            if (check()) return
            SystemClock.sleep(pollMs)
        }
        assertTrue(check(), message)
    }

    private fun takeScreenshot(): Bitmap {
        val focused = runCatching {
            composeRule.waitUntil(WAIT_TIMEOUT_MS) {
                var hasFocus = false
                composeRule.runOnUiThread { hasFocus = composeRule.activity.hasWindowFocus() }
                hasFocus
            }
        }.isSuccess
        assertTrue(focused, "Test activity must hold window focus before taking screenshots.")
        return InstrumentationRegistry.getInstrumentation().uiAutomation.takeScreenshot()
    }

    private fun surfaceOriginOnScreen(hostView: View): IntArray {
        val loc = IntArray(2)
        hostView.getLocationOnScreen(loc)
        return intArrayOf(loc[0] + PAGE_OFFSET_X, loc[1] + PAGE_OFFSET_Y)
    }

    private fun dispatchTap(hostView: View, x: Float, y: Float) {
        val downTime = SystemClock.uptimeMillis()
        composeRule.runOnUiThread {
            sendTouchEvent(hostView, downTime, downTime, MotionEvent.ACTION_DOWN, x, y)
            sendTouchEvent(hostView, downTime, downTime + 24L, MotionEvent.ACTION_UP, x, y)
        }
    }

    private fun dispatchTouch(
        hostView: View,
        startX: Float,
        startY: Float,
        endX: Float,
        endY: Float,
        steps: Int = 6,
        holdAfterUp: Boolean = false,
    ) {
        val downTime = SystemClock.uptimeMillis()
        composeRule.runOnUiThread {
            sendTouchEvent(hostView, downTime, downTime, MotionEvent.ACTION_DOWN, startX, startY)
            for (i in 1..steps) {
                val f = i.toFloat() / steps.toFloat()
                val x = startX + (endX - startX) * f
                val y = startY + (endY - startY) * f
                sendTouchEvent(hostView, downTime, downTime + i * 16L, MotionEvent.ACTION_MOVE, x, y)
            }
            if (!holdAfterUp) {
                sendTouchEvent(hostView, downTime, downTime + (steps + 1) * 16L, MotionEvent.ACTION_UP, endX, endY)
            }
        }
    }

    private fun sendTouchEvent(hostView: View, downTime: Long, eventTime: Long, action: Int, x: Float, y: Float) {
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
        val ev = MotionEvent.obtain(
            downTime,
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
        )
        hostView.dispatchTouchEvent(ev)
        ev.recycle()
    }

    private fun makeStroke(id: String, brush: Brush, vararg coords: Pair<Double, Double>): Element.Stroke {
        val pts = coords.mapIndexed { i, (x, y) ->
            StrokePoint(x, y, if (brush.family == BrushFamily.PEN) 0.5 else null, i * 8L)
        }
        return Element.Stroke(ElementId(id), StrokeSplitter.computeBounds(pts), brush, pts)
    }

    private fun countLaserPixels(bitmap: Bitmap, startX: Int, endX: Int, centerY: Int): Int {
        var count = 0
        for (px in startX.coerceIn(0, bitmap.width - 1)..endX.coerceIn(0, bitmap.width - 1) step 4) {
            for (py in (centerY - 14).coerceIn(0, bitmap.height - 1)..(centerY + 14).coerceIn(0, bitmap.height - 1)) {
                val color = bitmap.getPixel(px, py)
                val r = AndroidColor.red(color)
                val g = AndroidColor.green(color)
                val b = AndroidColor.blue(color)
                if (r > 180 && r - g > 40 && r - b > 40) count++
            }
        }
        return count
    }

    private fun sampleRowLuminance(
        bitmap: Bitmap,
        startX: Int,
        endX: Int,
        y: Int,
        halfHeightPx: Int,
        findMin: Boolean,
    ): Int {
        var best = if (findMin) 255 else 0
        for (px in startX..endX step 4) {
            for (py in (y - halfHeightPx)..(y + halfHeightPx)) {
                val l = luminanceByte(bitmap.getPixel(px, py))
                best = if (findMin) minOf(best, l) else maxOf(best, l)
            }
        }
        return best
    }

    private fun luminanceByte(argb: Int): Int = (
        0.2126 * AndroidColor.red(argb) +
            0.7152 * AndroidColor.green(argb) +
            0.0722 * AndroidColor.blue(argb)
        ).roundToInt()

    private fun assertColorNear(expected: Int, actual: Int, tolerance: Int) {
        assertTrue(
            abs(AndroidColor.red(expected) - AndroidColor.red(actual)) <= tolerance &&
                abs(AndroidColor.green(expected) - AndroidColor.green(actual)) <= tolerance &&
                abs(AndroidColor.blue(expected) - AndroidColor.blue(actual)) <= tolerance,
            "expected=#${Integer.toHexString(expected)}, actual=#${Integer.toHexString(actual)}",
        )
    }

    private companion object {
        const val PAGE_OFFSET_X = 80
        const val PAGE_OFFSET_Y = 80
        const val PAGE_W_PX = 640
        const val PAGE_H_PX = 360
        const val WAIT_TIMEOUT_MS = 5_000L
        const val POLL_INTERVAL_MS = 50L
        const val DECAY_WAIT_BUFFER_MS = 1_500L
        const val RENDER_SETTLE_MS = 250L
        const val DARK_PAGE_ARGB = 0xFF1B2230.toInt()
        val LASER_COLOR = Color(0xFFDC2626)
        val LASER_GLOW_COLOR = LASER_COLOR.copy(alpha = 0.35f)
        val LIGHT_PALETTE = InkSurfacePalette(
            pageColor = Color.White,
            isDarkTheme = false,
            strokeColors = mapOf(
                "ink.default" to Color(0xFF111827),
                "ink.blue" to Color(0xFF1D4ED8),
                "highlight.yellow" to Color(0xFFFEF08A),
            ),
        )
        val DARK_PALETTE = InkSurfacePalette(
            pageColor = Color(DARK_PAGE_ARGB),
            isDarkTheme = true,
            strokeColors = mapOf(
                "ink.default" to Color(0xFFF1F5F9),
                "ink.blue" to Color(0xFF60A5FA),
                "highlight.yellow" to Color(0xFF503B00),
            ),
        )
    }
}
