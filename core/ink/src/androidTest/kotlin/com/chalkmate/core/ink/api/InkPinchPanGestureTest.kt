package com.chalkmate.core.ink.api

import android.os.SystemClock
import android.view.InputDevice
import android.view.KeyEvent
import android.view.MotionEvent
import android.view.View
import androidx.activity.ComponentActivity
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.Layout
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.test.junit4.v2.createAndroidComposeRule
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.IntSize
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.chalkmate.core.model.ColorToken
import com.chalkmate.core.model.Element
import com.chalkmate.core.model.ElementId
import com.chalkmate.core.model.PageId
import com.chalkmate.core.model.Viewport
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import kotlin.test.assertEquals
import kotlin.test.assertTrue

@RunWith(AndroidJUnit4::class)
class InkPinchPanGestureTest {
    @get:Rule
    val composeRule = createAndroidComposeRule<ComponentActivity>()

    @Test
    fun twoFingerPinchZoomsAndLeavesOpLogUnchanged() {
        val finished = mutableListOf<Element.Stroke>()
        val erased = mutableListOf<List<ElementId>>()
        var viewport by mutableStateOf(Viewport.FIT)
        lateinit var hostView: View

        composeRule.setContent {
            hostView = LocalView.current
            MountSurface(
                viewport = viewport,
                onViewportChange = { viewport = it },
                onStrokesFinished = { _, parts -> finished += parts },
                onEraseHits = { erased += it },
            )
        }
        composeRule.waitForIdle()

        val t0 = SystemClock.uptimeMillis()
        composeRule.runOnUiThread {
            sendMulti(hostView, t0, 0L, MotionEvent.ACTION_DOWN, pt(0, 260f, 180f))
            sendMulti(
                hostView,
                t0,
                16L,
                pointerDownAction(1),
                pt(0, 260f, 180f),
                pt(1, 380f, 180f),
            )
            sendMulti(hostView, t0, 32L, MotionEvent.ACTION_MOVE, pt(0, 200f, 180f), pt(1, 440f, 180f))
            sendMulti(hostView, t0, 48L, MotionEvent.ACTION_MOVE, pt(0, 140f, 180f), pt(1, 500f, 180f))
            sendMulti(hostView, t0, 64L, pointerUpAction(1), pt(0, 140f, 180f), pt(1, 500f, 180f))
            sendMulti(hostView, t0, 80L, MotionEvent.ACTION_UP, pt(0, 140f, 180f))
        }
        composeRule.waitForIdle()
        SystemClock.sleep(SETTLE_MS)

        assertTrue(viewport.zoom > 1.5, "Expected pinch zoom > 1.5, got ${viewport.zoom}")
        assertTrue(finished.isEmpty(), "Two-finger pinch must produce no strokes")
        assertTrue(erased.isEmpty(), "Two-finger pinch must produce no erase hits")
    }

    @Test
    fun secondFingerMidFingerStrokeCancelsStrokeAndZooms() {
        val finished = mutableListOf<Element.Stroke>()
        var viewport by mutableStateOf(Viewport.FIT)
        lateinit var hostView: View

        composeRule.setContent {
            hostView = LocalView.current
            MountSurface(
                viewport = viewport,
                onViewportChange = { viewport = it },
                onStrokesFinished = { _, parts -> finished += parts },
            )
        }
        composeRule.waitForIdle()

        val t0 = SystemClock.uptimeMillis()
        composeRule.runOnUiThread {
            sendMulti(hostView, t0, 0L, MotionEvent.ACTION_DOWN, pt(0, 220f, 180f))
            sendMulti(hostView, t0, 16L, MotionEvent.ACTION_MOVE, pt(0, 260f, 180f))
            sendMulti(
                hostView,
                t0,
                32L,
                pointerDownAction(1),
                pt(0, 260f, 180f),
                pt(1, 380f, 180f),
            )
            sendMulti(hostView, t0, 48L, MotionEvent.ACTION_MOVE, pt(0, 140f, 180f), pt(1, 500f, 180f))
            sendMulti(hostView, t0, 64L, pointerUpAction(1), pt(0, 140f, 180f), pt(1, 500f, 180f))
            sendMulti(hostView, t0, 80L, MotionEvent.ACTION_UP, pt(0, 140f, 180f))
        }
        composeRule.waitForIdle()
        SystemClock.sleep(SETTLE_MS)

        assertTrue(viewport.zoom > 1.5, "Expected pinch zoom > 1.5, got ${viewport.zoom}")
        assertTrue(finished.isEmpty(), "Second finger landing mid-stroke must cancel the finger stroke")
    }

    @Test
    fun stylusOnlySingleFingerPansWithoutDrawingOrIgnoringBanner() {
        val finished = mutableListOf<Element.Stroke>()
        var fingerIgnored = 0
        var viewport by mutableStateOf(Viewport.FIT.zoomAroundCenter(2.0))
        val initialOriginX = viewport.originX
        lateinit var hostView: View

        composeRule.setContent {
            hostView = LocalView.current
            MountSurface(
                viewport = viewport,
                stylusOnly = true,
                onViewportChange = { viewport = it },
                onStrokesFinished = { _, parts -> finished += parts },
                onFingerIgnored = { fingerIgnored++ },
            )
        }
        composeRule.waitForIdle()

        val t0 = SystemClock.uptimeMillis()
        composeRule.runOnUiThread {
            sendMulti(hostView, t0, 0L, MotionEvent.ACTION_DOWN, pt(0, 400f, 180f))
            sendMulti(hostView, t0, 16L, MotionEvent.ACTION_MOVE, pt(0, 320f, 180f))
            sendMulti(hostView, t0, 32L, MotionEvent.ACTION_MOVE, pt(0, 240f, 180f))
            sendMulti(hostView, t0, 48L, MotionEvent.ACTION_UP, pt(0, 240f, 180f))
        }
        composeRule.waitForIdle()
        SystemClock.sleep(SETTLE_MS)

        assertTrue(viewport.originX > initialOriginX, "Expected pan right, got ${viewport.originX} vs $initialOriginX")
        assertTrue(finished.isEmpty(), "Single finger in stylus-only mode must pan, not draw")
        assertEquals(0, fingerIgnored, "Single finger pan in stylus-only mode must not call onFingerIgnored")
    }

    @Test
    fun mouseWheelScrollsAndCtrlWheelZoomsAroundPointer() {
        var viewport by mutableStateOf(Viewport.FIT.zoomAroundCenter(2.0))
        val start = viewport
        lateinit var hostView: View

        composeRule.setContent {
            hostView = LocalView.current
            MountSurface(viewport = viewport, onViewportChange = { viewport = it })
        }
        composeRule.waitForIdle()

        composeRule.runOnUiThread {
            sendScroll(hostView, 320f, 180f, vScroll = 1f, metaState = KeyEvent.META_CTRL_ON)
        }
        composeRule.waitForIdle()
        assertTrue(viewport.zoom > start.zoom, "Ctrl+wheel up must zoom in, got ${viewport.zoom}")

        val afterZoom = viewport
        composeRule.runOnUiThread {
            sendScroll(hostView, 320f, 180f, vScroll = -1f, metaState = 0)
        }
        composeRule.waitForIdle()
        assertTrue(viewport.originY > afterZoom.originY, "Wheel down must pan down")

        val afterVertical = viewport
        composeRule.runOnUiThread {
            sendScroll(hostView, 320f, 180f, vScroll = -1f, metaState = KeyEvent.META_SHIFT_ON)
        }
        composeRule.waitForIdle()
        assertTrue(viewport.originX > afterVertical.originX, "Shift+wheel must pan horizontally")
    }

    @androidx.compose.runtime.Composable
    private fun MountSurface(
        viewport: Viewport,
        stylusOnly: Boolean = false,
        onViewportChange: (Viewport) -> Unit = {},
        onStrokesFinished: (PageId, List<Element.Stroke>) -> Unit = { _, _ -> },
        onEraseHits: (List<ElementId>) -> Unit = {},
        onFingerIgnored: () -> Unit = {},
    ) {
        Layout(
            content = {
                InkDrawingSurface(
                    strokes = emptyList(),
                    tool = InkSurfaceTool.Pen(ColorToken("ink.default")),
                    palette = LIGHT_PALETTE,
                    onStrokesFinished = onStrokesFinished,
                    onEraseHits = onEraseHits,
                    pageId = PAGE_1,
                    stylusOnly = stylusOnly,
                    onFingerIgnored = onFingerIgnored,
                    viewport = viewport,
                    onViewportChange = onViewportChange,
                )
            },
        ) { measurables, constraints ->
            val placeables = measurables.map { it.measure(Constraints.fixed(SURFACE_SIZE.width, SURFACE_SIZE.height)) }
            layout(constraints.maxWidth, constraints.maxHeight) { placeables.forEach { it.placeRelative(0, 0) } }
        }
    }

    private data class TouchPt(val id: Int, val x: Float, val y: Float, val toolType: Int)

    private fun pt(id: Int, x: Float, y: Float, toolType: Int = MotionEvent.TOOL_TYPE_FINGER) =
        TouchPt(id, x, y, toolType)

    private fun pointerDownAction(index: Int) =
        MotionEvent.ACTION_POINTER_DOWN or (index shl MotionEvent.ACTION_POINTER_INDEX_SHIFT)

    private fun pointerUpAction(index: Int) =
        MotionEvent.ACTION_POINTER_UP or (index shl MotionEvent.ACTION_POINTER_INDEX_SHIFT)

    private fun sendMulti(view: View, down: Long, dt: Long, action: Int, vararg pts: TouchPt) {
        val props = Array(pts.size) { i ->
            MotionEvent.PointerProperties().apply {
                id = pts[i].id
                toolType = pts[i].toolType
            }
        }
        val coords = Array(pts.size) { i ->
            MotionEvent.PointerCoords().apply {
                x = pts[i].x
                y = pts[i].y
                pressure = 1f
                size = 1f
            }
        }
        MotionEvent.obtain(
            down, down + dt, action, pts.size, props, coords, 0, 0, 1f, 1f, 0, 0, InputDevice.SOURCE_TOUCHSCREEN, 0,
        ).also {
            view.dispatchTouchEvent(it)
            it.recycle()
        }
    }

    private fun sendScroll(view: View, x: Float, y: Float, vScroll: Float, metaState: Int) {
        val now = SystemClock.uptimeMillis()
        val props = arrayOf(
            MotionEvent.PointerProperties().apply {
                id = 0
                toolType = MotionEvent.TOOL_TYPE_MOUSE
            },
        )
        val coords = arrayOf(
            MotionEvent.PointerCoords().apply {
                this.x = x
                this.y = y
                setAxisValue(MotionEvent.AXIS_VSCROLL, vScroll)
            },
        )
        MotionEvent.obtain(
            now, now, MotionEvent.ACTION_SCROLL, 1, props, coords, metaState, 0, 1f, 1f, 0, 0,
            InputDevice.SOURCE_MOUSE, 0,
        ).also {
            view.dispatchGenericMotionEvent(it)
            it.recycle()
        }
    }

    private companion object {
        const val SETTLE_MS = 180L
        val SURFACE_SIZE = IntSize(640, 360)
        val PAGE_1 = PageId("p_gesture1")
        val LIGHT_PALETTE = InkSurfacePalette(
            pageColor = Color(0xFFFFFFFF),
            isDarkTheme = false,
            strokeColors = mapOf("ink.default" to Color(0xFF111827)),
        )
    }
}
