package com.chalkmate.core.ink.api

import android.graphics.Bitmap
import android.os.Build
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
import androidx.test.filters.SdkSuppress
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
import kotlin.test.assertNotEquals
import kotlin.test.assertTrue
import android.graphics.Color as AndroidColor

@RunWith(AndroidJUnit4::class)
class InkDrawingSurfaceTest {
    @get:Rule
    val composeRule = createAndroidComposeRule<ComponentActivity>()

    private var nextIdIndex = 1

    private fun nextElementId(): ElementId = ElementId("e_${nextIdIndex++}")

    @Test
    fun singleFingerStrokeProducesOneFinishedStrokeCallbackAndDryRender() {
        val finished = mutableListOf<List<Element.Stroke>>()
        var committedStrokes by mutableStateOf<List<Element.Stroke>>(emptyList())
        lateinit var hostView: View

        composeRule.setContent {
            hostView = LocalView.current
            TestPageHost {
                InkDrawingSurface(
                    strokes = committedStrokes,
                    tool = InkSurfaceTool.Pen(ColorToken("ink.blue")),
                    palette = LIGHT_PALETTE,
                    onStrokesFinished = { _, parts ->
                        finished += parts
                        committedStrokes = committedStrokes + parts
                    },
                    onEraseHits = {},
                    pageId = PAGE_1,
                    idProvider = ::nextElementId,
                )
            }
        }
        composeRule.waitForIdle()

        dispatchFingerStroke(
            hostView,
            PAGE_OFFSET_X + 120f,
            PAGE_OFFSET_Y + 180f,
            PAGE_OFFSET_X + 480f,
            PAGE_OFFSET_Y + 180f,
        )
        composeRule.waitUntil(WAIT_TIMEOUT_MS) { finished.size == 1 }

        val stroke = finished.single().single()
        assertEquals(Brush(BrushFamily.PEN, InkBrushes.PEN_SIZE_PAGE_UNITS, ColorToken("ink.blue")), stroke.brush)
        assertTrue(stroke.points.first().x in 260.0..340.0, "Start x=${stroke.points.first().x}")
        assertTrue(stroke.points.last().x in 1160.0..1240.0, "End x=${stroke.points.last().x}")
        assertTrue(stroke.points.first().y in 410.0..490.0, "Y=${stroke.points.first().y}")
        assertEquals(0L, stroke.points.first().t)

        composeRule.waitForIdle()
        SystemClock.sleep(RENDER_SETTLE_MS)
        val shot = takeScreenshot()
        val loc = surfaceOriginOnScreen(hostView)
        val drawnBand =
            sampleRowLuminance(shot, loc[0] + 180, loc[0] + 420, loc[1] + 180, halfHeightPx = 10, findMin = true)
        assertTrue(drawnBand < 200, "Expected dark blue dry ink pixel on white page, min luma=$drawnBand")
    }

    @Test
    fun secondPointerMidStrokeGivesNoWetInkAndNoExtraFinishedStroke() {
        val finished = mutableListOf<List<Element.Stroke>>()
        lateinit var hostView: View

        composeRule.setContent {
            hostView = LocalView.current
            TestPageHost {
                InkDrawingSurface(
                    strokes = emptyList(),
                    tool = InkSurfaceTool.Pen(ColorToken("ink.default")),
                    palette = LIGHT_PALETTE,
                    onStrokesFinished = { _, parts -> finished += parts },
                    onEraseHits = {},
                    pageId = PAGE_1,
                    idProvider = ::nextElementId,
                )
            }
        }
        composeRule.waitForIdle()

        val p0X = PAGE_OFFSET_X + 100f
        val p0Y = PAGE_OFFSET_Y + 90f
        val p1Y = PAGE_OFFSET_Y + 270f
        val touch = TouchSession(hostView, toolTypeById = mapOf(0 to MotionEvent.TOOL_TYPE_STYLUS))

        composeRule.runOnUiThread {
            touch.down(0, p0X, p0Y)
            touch.move(16, Pt(0, p0X + 140f, p0Y))
            touch.pointerDown(32, 1, Pt(0, p0X + 140f, p0Y), Pt(1, p0X + 40f, p1Y))
            for (step in 1..4) {
                touch.move(32 + step * 16L, Pt(0, p0X + 140f + step * 30f, p0Y), Pt(1, p0X + 40f + step * 50f, p1Y))
            }
        }

        // While both pointers stay down, compositor screenshot (including SurfaceView wet ink)
        // must show pure white on p1's row.
        SystemClock.sleep(RENDER_SETTLE_MS)
        val loc = surfaceOriginOnScreen(hostView)
        val p1MinLuma = sampleRowLuminance(
            bitmap = takeScreenshot(),
            startX = loc[0] + 150,
            endX = loc[0] + 330,
            y = loc[1] + 270,
            halfHeightPx = 12,
            findMin = true,
        )
        assertTrue(p1MinLuma > 245, "Expected zero wet ink along rejected second pointer row, got luma=$p1MinLuma")

        composeRule.runOnUiThread {
            touch.pointerUp(112, 1, 0, Pt(0, p0X + 260f, p0Y), Pt(1, p0X + 240f, p1Y))
            touch.move(128, Pt(0, p0X + 340f, p0Y))
            touch.up(144, Pt(0, p0X + 360f, p0Y))
        }

        composeRule.waitUntil(WAIT_TIMEOUT_MS) { finished.size == 1 }
        SystemClock.sleep(SETTLE_EXTRA_CHECK_MS)
        assertEquals(1, finished.size)
        val expectedY = (90.0 / PAGE_H_PX) * Page.HEIGHT
        val pts = finished.single().single().points
        assertTrue(pts.all { abs(it.y - expectedY) < 40.0 }, "Points drifted from p0 Y=$expectedY: ${pts.map { it.y }}")
    }

    @Test
    fun strokeStartingOffPageProducesNothingAndStrokeLeavingPageIsClipped() {
        val finished = mutableListOf<List<Element.Stroke>>()
        lateinit var hostView: View

        composeRule.setContent {
            hostView = LocalView.current
            TestPageHost {
                InkDrawingSurface(
                    strokes = emptyList(),
                    tool = InkSurfaceTool.Pen(ColorToken("ink.default")),
                    palette = LIGHT_PALETTE,
                    onStrokesFinished = { _, parts -> finished += parts },
                    onEraseHits = {},
                    pageId = PAGE_1,
                    idProvider = ::nextElementId,
                )
            }
        }
        composeRule.waitForIdle()

        // Part A: Start in left surround margin and drag onto middle of page -> zero strokes.
        dispatchFingerStroke(
            hostView,
            PAGE_OFFSET_X - 40f,
            PAGE_OFFSET_Y + 180f,
            PAGE_OFFSET_X + 320f,
            PAGE_OFFSET_Y + 180f,
        )
        SystemClock.sleep(SETTLE_EXTRA_CHECK_MS)
        assertEquals(0, finished.size, "Off-page start must produce no finished stroke")

        // Part B: Start inside page and drag well past right edge -> raw geometry preserved, visually clipped.
        dispatchFingerStroke(
            hostView,
            PAGE_OFFSET_X + 460f,
            PAGE_OFFSET_Y + 180f,
            PAGE_OFFSET_X + PAGE_W_PX + 80f,
            PAGE_OFFSET_Y + 180f,
        )
        composeRule.waitUntil(WAIT_TIMEOUT_MS) { finished.size == 1 }
        val edgeStroke = finished.single().single()
        assertTrue(edgeStroke.points.last().x > Page.WIDTH, "Outside geometry preserved: ${edgeStroke.points.last()}")

        composeRule.waitForIdle()
        SystemClock.sleep(RENDER_SETTLE_MS)
        val shot = takeScreenshot()
        val loc = surfaceOriginOnScreen(hostView)
        val insideMinLuma =
            sampleRowLuminance(
                shot,
                loc[0] + 490,
                loc[0] + PAGE_W_PX - 10,
                loc[1] + 180,
                halfHeightPx = 8,
                findMin = true,
            )
        assertTrue(insideMinLuma < 150, "Expected visible stroke inside page right edge, luma=$insideMinLuma")
        assertTrue(
            regionMatchesColor(
                shot,
                loc[0] + PAGE_W_PX + 4,
                loc[1] + 170,
                loc[0] + PAGE_W_PX + 70,
                loc[1] + 190,
                SURROUND_ARGB,
            ),
            "Stroke leaving page leaked outside clip bounds!",
        )
    }

    @Test
    fun eraserDragReportsExactTouchedIdsAndScopesToCurrentPage() {
        val penBrush = Brush(BrushFamily.PEN, InkBrushes.PEN_SIZE_PAGE_UNITS, ColorToken("ink.default"))
        val s1 = makeStroke("e_s1", penBrush, 200.0 to 200.0, 600.0 to 200.0)
        val s2 = makeStroke("e_s2", penBrush, 200.0 to 450.0, 600.0 to 450.0)
        val sFar = makeStroke("e_far", penBrush, 200.0 to 800.0, 600.0 to 800.0)
        val sPage2 = makeStroke("e_p2", penBrush, 200.0 to 325.0, 600.0 to 325.0)

        var activePage by mutableStateOf(PAGE_1)
        var pageStrokes by mutableStateOf(listOf(s1, s2, sFar))
        val erasedHits = mutableListOf<ElementId>()
        val finished = mutableListOf<List<Element.Stroke>>()
        lateinit var hostView: View

        composeRule.setContent {
            hostView = LocalView.current
            TestPageHost {
                InkDrawingSurface(
                    strokes = pageStrokes,
                    tool = InkSurfaceTool.Eraser,
                    palette = LIGHT_PALETTE,
                    onStrokesFinished = { _, parts -> finished += parts },
                    onEraseHits = { ids -> erasedHits.addAll(ids) },
                    pageId = activePage,
                    idProvider = ::nextElementId,
                )
            }
        }
        composeRule.waitForIdle()

        val xPx = PAGE_OFFSET_X + (400f / Page.WIDTH.toFloat()) * PAGE_W_PX
        val startYPx = PAGE_OFFSET_Y + (100f / Page.HEIGHT.toFloat()) * PAGE_H_PX
        val endYPx = PAGE_OFFSET_Y + (580f / Page.HEIGHT.toFloat()) * PAGE_H_PX

        dispatchFingerStroke(hostView, xPx, startYPx, xPx, endYPx, steps = 8)
        composeRule.waitForIdle()
        assertEquals(0, finished.size, "Eraser must never produce drawn strokes")
        assertEquals(listOf(s1.id, s2.id), erasedHits)

        erasedHits.clear()
        composeRule.runOnUiThread {
            activePage = PageId("p_2")
            pageStrokes = listOf(sPage2)
        }
        composeRule.waitForIdle()

        dispatchFingerStroke(hostView, xPx, startYPx, xPx, endYPx, steps = 8)
        composeRule.waitForIdle()
        assertEquals(listOf(sPage2.id), erasedHits)
    }

    @Test
    fun actionCancelAbortsWetInkAndProducesNoCallback() {
        val finished = mutableListOf<List<Element.Stroke>>()
        lateinit var hostView: View

        composeRule.setContent {
            hostView = LocalView.current
            TestPageHost {
                InkDrawingSurface(
                    strokes = emptyList(),
                    tool = InkSurfaceTool.Pen(ColorToken("ink.default")),
                    palette = LIGHT_PALETTE,
                    onStrokesFinished = { _, parts -> finished += parts },
                    onEraseHits = {},
                    pageId = PAGE_1,
                    idProvider = ::nextElementId,
                )
            }
        }
        composeRule.waitForIdle()

        val touch = TouchSession(hostView, toolTypeById = mapOf(0 to MotionEvent.TOOL_TYPE_STYLUS))
        composeRule.runOnUiThread {
            touch.down(0, PAGE_OFFSET_X + 100f, PAGE_OFFSET_Y + 180f)
            touch.move(16, Pt(0, PAGE_OFFSET_X + 260f, PAGE_OFFSET_Y + 180f))
            touch.cancel(32, Pt(0, PAGE_OFFSET_X + 260f, PAGE_OFFSET_Y + 180f))
        }
        SystemClock.sleep(SETTLE_EXTRA_CHECK_MS)
        assertEquals(0, finished.size)

        dispatchFingerStroke(
            hostView,
            PAGE_OFFSET_X + 120f,
            PAGE_OFFSET_Y + 260f,
            PAGE_OFFSET_X + 380f,
            PAGE_OFFSET_Y + 260f,
        )
        composeRule.waitUntil(WAIT_TIMEOUT_MS) { finished.size == 1 }
        assertEquals(1, finished.size)
    }

    @Test
    fun eraserReportsHitsOnlyOnLiftAndACancelledDragErasesNothing() {
        val penBrush = Brush(BrushFamily.PEN, InkBrushes.PEN_SIZE_PAGE_UNITS, ColorToken("ink.default"))
        val s1 = makeStroke("e_s1", penBrush, 200.0 to 200.0, 600.0 to 200.0)
        val erasedHits = mutableListOf<List<ElementId>>()
        lateinit var hostView: View

        composeRule.setContent {
            hostView = LocalView.current
            TestPageHost {
                InkDrawingSurface(
                    strokes = listOf(s1),
                    tool = InkSurfaceTool.Eraser,
                    palette = LIGHT_PALETTE,
                    onStrokesFinished = { _, _ -> },
                    onEraseHits = { ids -> erasedHits += ids },
                    pageId = PAGE_1,
                    idProvider = ::nextElementId,
                )
            }
        }
        composeRule.waitForIdle()

        val xPx = PAGE_OFFSET_X + (400f / Page.WIDTH.toFloat()) * PAGE_W_PX
        val aboveYPx = PAGE_OFFSET_Y + (100f / Page.HEIGHT.toFloat()) * PAGE_H_PX
        val belowYPx = PAGE_OFFSET_Y + (300f / Page.HEIGHT.toFloat()) * PAGE_H_PX
        val touch = TouchSession(hostView, toolTypeById = mapOf(0 to MotionEvent.TOOL_TYPE_STYLUS))
        composeRule.runOnUiThread {
            touch.down(0, xPx, aboveYPx)
            touch.move(16, Pt(0, xPx, belowYPx))
        }
        composeRule.waitForIdle()
        assertEquals(emptyList(), erasedHits, "Eraser must not report hits before the gesture ends")

        composeRule.runOnUiThread { touch.cancel(32, Pt(0, xPx, belowYPx)) }
        composeRule.waitForIdle()
        SystemClock.sleep(SETTLE_EXTRA_CHECK_MS)
        assertEquals(emptyList(), erasedHits, "A cancelled eraser gesture must produce no op")

        dispatchFingerStroke(hostView, xPx, aboveYPx, xPx, belowYPx)
        composeRule.waitUntil(WAIT_TIMEOUT_MS) { erasedHits.isNotEmpty() }
        assertEquals(listOf(listOf(s1.id)), erasedHits)
    }

    @Test
    fun finishedStrokeReportsThePageItStartedOnWhenThePageChangesMidStroke() {
        val finished = mutableListOf<Pair<PageId, List<Element.Stroke>>>()
        var activePage by mutableStateOf(PAGE_1)
        lateinit var hostView: View

        composeRule.setContent {
            hostView = LocalView.current
            TestPageHost {
                InkDrawingSurface(
                    strokes = emptyList(),
                    tool = InkSurfaceTool.Pen(ColorToken("ink.default")),
                    palette = LIGHT_PALETTE,
                    onStrokesFinished = { page, parts -> finished += page to parts },
                    onEraseHits = {},
                    pageId = activePage,
                    idProvider = ::nextElementId,
                )
            }
        }
        composeRule.waitForIdle()

        val y = PAGE_OFFSET_Y + 180f
        val touch = TouchSession(hostView, toolTypeById = mapOf(0 to MotionEvent.TOOL_TYPE_STYLUS))
        composeRule.runOnUiThread {
            touch.down(0, PAGE_OFFSET_X + 100f, y)
            touch.move(16, Pt(0, PAGE_OFFSET_X + 200f, y))
        }
        composeRule.runOnUiThread { activePage = PageId("p_2") }
        composeRule.waitForIdle()
        composeRule.runOnUiThread {
            touch.move(48, Pt(0, PAGE_OFFSET_X + 300f, y))
            touch.up(64, Pt(0, PAGE_OFFSET_X + 320f, y))
        }

        composeRule.waitUntil(WAIT_TIMEOUT_MS) { finished.isNotEmpty() }
        assertEquals(listOf(PAGE_1), finished.map { it.first })
    }

    @Test
    fun midStrokePageSwitchKeepsSinglePointerLockAndAttributesStartPage() {
        val finished = mutableListOf<Pair<PageId, List<Element.Stroke>>>()
        var activePage by mutableStateOf(PAGE_1)
        lateinit var hostView: View

        composeRule.setContent {
            hostView = LocalView.current
            TestPageHost {
                InkDrawingSurface(
                    strokes = emptyList(),
                    tool = InkSurfaceTool.Pen(ColorToken("ink.default")),
                    palette = LIGHT_PALETTE,
                    onStrokesFinished = { page, parts -> finished += page to parts },
                    onEraseHits = {},
                    pageId = activePage,
                    idProvider = ::nextElementId,
                )
            }
        }
        composeRule.waitForIdle()

        val p0X = PAGE_OFFSET_X + 100f
        val p0Y = PAGE_OFFSET_Y + 90f
        val p1Y = PAGE_OFFSET_Y + 270f
        val touch = TouchSession(hostView, toolTypeById = mapOf(0 to MotionEvent.TOOL_TYPE_STYLUS))

        composeRule.runOnUiThread {
            touch.down(0, p0X, p0Y)
            touch.move(16, Pt(0, p0X + 120f, p0Y))
            activePage = PageId("p_2")
        }
        composeRule.waitForIdle()

        composeRule.runOnUiThread {
            touch.pointerDown(48, 1, Pt(0, p0X + 120f, p0Y), Pt(1, p0X + 40f, p1Y))
            for (step in 1..3) {
                touch.move(48 + step * 16L, Pt(0, p0X + 120f + step * 30f, p0Y), Pt(1, p0X + 40f + step * 40f, p1Y))
            }
        }

        SystemClock.sleep(RENDER_SETTLE_MS)
        val loc = surfaceOriginOnScreen(hostView)
        val p1MinLuma = sampleRowLuminance(
            bitmap = takeScreenshot(),
            startX = loc[0] + 140,
            endX = loc[0] + 300,
            y = loc[1] + 270,
            halfHeightPx = 12,
            findMin = true,
        )
        assertTrue(p1MinLuma > 245, "Second pointer after mid-stroke page change must draw nothing, luma=$p1MinLuma")

        composeRule.runOnUiThread {
            touch.pointerUp(128, 1, 0, Pt(0, p0X + 240f, p0Y), Pt(1, p0X + 160f, p1Y))
            touch.move(144, Pt(0, p0X + 300f, p0Y))
            touch.up(160, Pt(0, p0X + 320f, p0Y))
        }

        composeRule.waitUntil(WAIT_TIMEOUT_MS) { finished.size == 1 }
        SystemClock.sleep(SETTLE_EXTRA_CHECK_MS)
        assertEquals(1, finished.size)
        assertEquals(PAGE_1, finished.single().first)
        val expectedY = (90.0 / PAGE_H_PX) * Page.HEIGHT
        val pts = finished.single().second.single().points
        assertTrue(pts.all { abs(it.y - expectedY) < 40.0 }, "Points drifted from p0 Y=$expectedY: ${pts.map { it.y }}")
    }

    @Test
    fun midDragPageSwitchCancelsEraserRestoresOriginalStrokeAndSkipsNewPage() {
        val penBrush = Brush(BrushFamily.PEN, InkBrushes.PEN_SIZE_PAGE_UNITS, ColorToken("ink.default"))
        val p1Stroke = makeStroke("e_p1", penBrush, 200.0 to 200.0, 600.0 to 200.0)
        val p2Stroke = makeStroke("e_p2", penBrush, 200.0 to 600.0, 600.0 to 600.0)

        var activePage by mutableStateOf(PAGE_1)
        var pageStrokes by mutableStateOf(listOf(p1Stroke))
        val erasedHits = mutableListOf<List<ElementId>>()
        lateinit var hostView: View

        composeRule.setContent {
            hostView = LocalView.current
            TestPageHost {
                InkDrawingSurface(
                    strokes = pageStrokes,
                    tool = InkSurfaceTool.Eraser,
                    palette = LIGHT_PALETTE,
                    onStrokesFinished = { _, _ -> },
                    onEraseHits = { ids -> erasedHits += ids },
                    pageId = activePage,
                    idProvider = ::nextElementId,
                )
            }
        }
        composeRule.waitForIdle()

        val xPx = PAGE_OFFSET_X + (400f / Page.WIDTH.toFloat()) * PAGE_W_PX
        val p1TopY = PAGE_OFFSET_Y + (100f / Page.HEIGHT.toFloat()) * PAGE_H_PX
        val p1BelowY = PAGE_OFFSET_Y + (300f / Page.HEIGHT.toFloat()) * PAGE_H_PX
        val p2TopY = PAGE_OFFSET_Y + (500f / Page.HEIGHT.toFloat()) * PAGE_H_PX
        val p2BelowY = PAGE_OFFSET_Y + (700f / Page.HEIGHT.toFloat()) * PAGE_H_PX
        val touch = TouchSession(hostView, toolTypeById = mapOf(0 to MotionEvent.TOOL_TYPE_STYLUS))

        composeRule.runOnUiThread {
            touch.down(0, xPx, p1TopY)
            touch.move(16, Pt(0, xPx, p1BelowY))
        }
        composeRule.waitForIdle()
        assertEquals(emptyList(), erasedHits)

        // Page changes mid-drag before lift: p_1 erase must cancel cleanly and p_2 must not be erased.
        composeRule.runOnUiThread {
            activePage = PageId("p_2")
            pageStrokes = listOf(p2Stroke)
        }
        composeRule.waitForIdle()

        composeRule.runOnUiThread {
            touch.move(48, Pt(0, xPx, p2TopY))
            touch.move(64, Pt(0, xPx, p2BelowY))
            touch.up(80, Pt(0, xPx, p2BelowY))
        }
        composeRule.waitForIdle()
        SystemClock.sleep(SETTLE_EXTRA_CHECK_MS)
        assertEquals(emptyList(), erasedHits, "Page change mid-erase must emit no erase ops")

        // Switching back to p_1 must still render p1Stroke (erasingInGesture must not leak).
        composeRule.runOnUiThread {
            activePage = PAGE_1
            pageStrokes = listOf(p1Stroke)
        }
        composeRule.waitForIdle()
        SystemClock.sleep(RENDER_SETTLE_MS)
        val loc = surfaceOriginOnScreen(hostView)
        val p1StrokeYPx = ((200f / Page.HEIGHT.toFloat()) * PAGE_H_PX).roundToInt()
        val p1MinLuma = sampleRowLuminance(
            bitmap = takeScreenshot(),
            startX = loc[0] + ((240f / Page.WIDTH.toFloat()) * PAGE_W_PX).roundToInt(),
            endX = loc[0] + ((560f / Page.WIDTH.toFloat()) * PAGE_W_PX).roundToInt(),
            y = loc[1] + p1StrokeYPx,
            halfHeightPx = 8,
            findMin = true,
        )
        assertTrue(p1MinLuma < 200, "p1Stroke must remain visible after mid-drag page change, luma=$p1MinLuma")

        // A new erase drag on p_2 afterwards works normally.
        composeRule.runOnUiThread {
            activePage = PageId("p_2")
            pageStrokes = listOf(p2Stroke)
        }
        composeRule.waitForIdle()
        dispatchFingerStroke(hostView, xPx, p2TopY, xPx, p2BelowY)
        composeRule.waitUntil(WAIT_TIMEOUT_MS) { erasedHits.isNotEmpty() }
        assertEquals(listOf(listOf(p2Stroke.id)), erasedHits)
    }

    @Test
    fun equalValueBrushesAcrossConsecutivePagesKeepDistinctPerStrokePageMetadata() {
        val finished = mutableListOf<Pair<PageId, List<Element.Stroke>>>()
        var activePage by mutableStateOf(PAGE_1)
        lateinit var hostView: View
        lateinit var baseBrush: androidx.ink.brush.Brush

        // First verify at state-holder level with real native InkBrush instances (same value, overlapping lifetime):
        composeRule.runOnUiThread {
            val holder = InkSurfaceStateHolder()
            baseBrush = InkBrushes.createWetInkBrush(BrushFamily.PEN, 0xFF111827.toInt())
            val p1Brush = holder.startBrush(baseBrush, ColorToken("ink.default"), PAGE_1)
            val p2Brush = holder.startBrush(baseBrush, ColorToken("ink.default"), PageId("p_2"))
            assertEquals(p1Brush, p2Brush)
            assertTrue(p1Brush !== p2Brush)
            assertEquals(PAGE_2_META, holder.consumeStartedBrushMeta(p2Brush))
            assertEquals(PAGE_1_META, holder.consumeStartedBrushMeta(p1Brush))
            assertEquals(null, holder.consumeStartedBrushMeta(p1Brush))
        }

        composeRule.setContent {
            hostView = LocalView.current
            TestPageHost {
                InkDrawingSurface(
                    strokes = emptyList(),
                    tool = InkSurfaceTool.Pen(ColorToken("ink.default")),
                    palette = LIGHT_PALETTE,
                    onStrokesFinished = { page, parts -> finished += page to parts },
                    onEraseHits = {},
                    pageId = activePage,
                    idProvider = ::nextElementId,
                )
            }
        }
        composeRule.waitForIdle()

        dispatchFingerStroke(
            hostView,
            PAGE_OFFSET_X + 100f,
            PAGE_OFFSET_Y + 90f,
            PAGE_OFFSET_X + 350f,
            PAGE_OFFSET_Y + 90f,
            steps = 2,
        )
        composeRule.runOnUiThread { activePage = PageId("p_2") }
        composeRule.waitForIdle()
        dispatchFingerStroke(
            hostView,
            PAGE_OFFSET_X + 100f,
            PAGE_OFFSET_Y + 270f,
            PAGE_OFFSET_X + 350f,
            PAGE_OFFSET_Y + 270f,
            steps = 2,
        )

        composeRule.waitUntil(WAIT_TIMEOUT_MS) { finished.size == 2 }
        assertEquals(PAGE_1, finished[0].first)
        assertEquals(PageId("p_2"), finished[1].first)
    }

    @Test
    fun strokeTheCallerNeverCommitsStopsShowingAfterTheHandoffTimeout() {
        val finished = mutableListOf<List<Element.Stroke>>()
        lateinit var hostView: View

        composeRule.setContent {
            hostView = LocalView.current
            TestPageHost {
                InkDrawingSurface(
                    strokes = emptyList(),
                    tool = InkSurfaceTool.Pen(ColorToken("ink.default")),
                    palette = LIGHT_PALETTE,
                    onStrokesFinished = { _, parts -> finished += parts },
                    onEraseHits = {},
                    pageId = PAGE_1,
                    idProvider = ::nextElementId,
                )
            }
        }
        composeRule.waitForIdle()

        dispatchFingerStroke(
            hostView,
            PAGE_OFFSET_X + 120f,
            PAGE_OFFSET_Y + 180f,
            PAGE_OFFSET_X + 480f,
            PAGE_OFFSET_Y + 180f,
        )
        composeRule.waitUntil(WAIT_TIMEOUT_MS) { finished.size == 1 }

        // Advance both clocks: ExpireStaleHandoffs reads real uptimeMillis and suspends via delay()
        // on v2 createAndroidComposeRule's virtual StandardTestDispatcher clock.
        SystemClock.sleep(HANDOFF_TIMEOUT_MS + RENDER_SETTLE_MS)
        composeRule.mainClock.advanceTimeBy(HANDOFF_TIMEOUT_MS + RENDER_SETTLE_MS)
        composeRule.waitForIdle()
        SystemClock.sleep(RENDER_SETTLE_MS)
        val loc = surfaceOriginOnScreen(hostView)
        val rowMinLuma =
            sampleRowLuminance(
                takeScreenshot(),
                loc[0] + 180,
                loc[0] + 420,
                loc[1] + 180,
                halfHeightPx = 10,
                findMin = true,
            )
        assertTrue(rowMinLuma > 245, "Uncommitted stroke should be gone after the timeout, min luma=$rowMinLuma")
    }

    @SdkSuppress(minSdkVersion = Build.VERSION_CODES.TIRAMISU)
    @Test
    fun flagCanceledOrderAKeepsActiveStrokeAndOrderBCancelsUntilAllLift() {
        val finished = mutableListOf<List<Element.Stroke>>()
        lateinit var hostView: View

        composeRule.setContent {
            hostView = LocalView.current
            TestPageHost {
                InkDrawingSurface(
                    strokes = emptyList(),
                    tool = InkSurfaceTool.Pen(ColorToken("ink.default")),
                    palette = LIGHT_PALETTE,
                    onStrokesFinished = { _, parts -> finished += parts },
                    onEraseHits = {},
                    pageId = PAGE_1,
                    idProvider = ::nextElementId,
                )
            }
        }
        composeRule.waitForIdle()

        // Order A: pointer 0 starts; pointer 1 goes down then cancels via FLAG_CANCELED; pointer 0 finishes -> 1 stroke.
        val orderA = TouchSession(hostView, toolTypeById = mapOf(0 to MotionEvent.TOOL_TYPE_STYLUS))
        composeRule.runOnUiThread {
            orderA.down(0, PAGE_OFFSET_X + 100f, PAGE_OFFSET_Y + 100f)
            orderA.move(16, Pt(0, PAGE_OFFSET_X + 200f, PAGE_OFFSET_Y + 100f))
            orderA.pointerDown(
                32,
                1,
                Pt(0, PAGE_OFFSET_X + 200f, PAGE_OFFSET_Y + 100f),
                Pt(1, PAGE_OFFSET_X + 350f, PAGE_OFFSET_Y + 260f),
            )
            orderA.pointerUp(
                48,
                1,
                MotionEvent.FLAG_CANCELED,
                Pt(0, PAGE_OFFSET_X + 200f, PAGE_OFFSET_Y + 100f),
                Pt(1, PAGE_OFFSET_X + 350f, PAGE_OFFSET_Y + 260f),
            )
            orderA.move(64, Pt(0, PAGE_OFFSET_X + 380f, PAGE_OFFSET_Y + 100f))
            orderA.up(80, Pt(0, PAGE_OFFSET_X + 420f, PAGE_OFFSET_Y + 100f))
        }
        composeRule.waitUntil(WAIT_TIMEOUT_MS) { finished.size == 1 }
        assertEquals(1, finished.size)

        // Order B: pointer 0 cancels via FLAG_CANCELED while pointer 1 stays down
        // (and pointer 2 presses) -> lockout until all lift.
        val orderB = TouchSession(hostView, toolTypeById = mapOf(0 to MotionEvent.TOOL_TYPE_STYLUS))
        composeRule.runOnUiThread {
            orderB.down(0, PAGE_OFFSET_X + 100f, PAGE_OFFSET_Y + 200f)
            orderB.move(16, Pt(0, PAGE_OFFSET_X + 220f, PAGE_OFFSET_Y + 200f))
            orderB.pointerDown(
                32,
                1,
                Pt(0, PAGE_OFFSET_X + 220f, PAGE_OFFSET_Y + 200f),
                Pt(1, PAGE_OFFSET_X + 300f, PAGE_OFFSET_Y + 260f),
            )
            orderB.pointerUp(
                48,
                0,
                MotionEvent.FLAG_CANCELED,
                Pt(0, PAGE_OFFSET_X + 220f, PAGE_OFFSET_Y + 200f),
                Pt(1, PAGE_OFFSET_X + 300f, PAGE_OFFSET_Y + 260f),
            )
            orderB.move(64, Pt(1, PAGE_OFFSET_X + 380f, PAGE_OFFSET_Y + 260f))
            orderB.pointerDown(
                80,
                1,
                Pt(1, PAGE_OFFSET_X + 380f, PAGE_OFFSET_Y + 260f),
                Pt(2, PAGE_OFFSET_X + 120f, PAGE_OFFSET_Y + 300f),
            )
            orderB.move(
                96,
                Pt(1, PAGE_OFFSET_X + 410f, PAGE_OFFSET_Y + 260f),
                Pt(2, PAGE_OFFSET_X + 260f, PAGE_OFFSET_Y + 300f),
            )
            orderB.pointerUp(
                112,
                1,
                0,
                Pt(1, PAGE_OFFSET_X + 410f, PAGE_OFFSET_Y + 260f),
                Pt(2, PAGE_OFFSET_X + 260f, PAGE_OFFSET_Y + 300f),
            )
            orderB.up(128, Pt(1, PAGE_OFFSET_X + 410f, PAGE_OFFSET_Y + 260f))
        }
        SystemClock.sleep(SETTLE_EXTRA_CHECK_MS)
        assertEquals(1, finished.size, "Order B must emit zero strokes while locked out")

        dispatchFingerStroke(
            hostView,
            PAGE_OFFSET_X + 120f,
            PAGE_OFFSET_Y + 300f,
            PAGE_OFFSET_X + 360f,
            PAGE_OFFSET_Y + 300f,
        )
        composeRule.waitUntil(WAIT_TIMEOUT_MS) { finished.size == 2 }
        assertEquals(2, finished.size)
    }

    @Test
    fun lightModulateAndDarkScreenHighlightersCompositeCleanlyWithoutHolesOrBlackBoxes() {
        val penUnder =
            makeStroke(
                "e_penUnder",
                Brush(BrushFamily.PEN, InkBrushes.PEN_SIZE_PAGE_UNITS, ColorToken("ink.blue")),
                200.0 to 450.0,
                1400.0 to 450.0,
            )
        val hlYellow =
            makeStroke(
                "e_hl1",
                Brush(BrushFamily.HIGHLIGHTER, InkBrushes.HIGHLIGHTER_SIZE_PAGE_UNITS, ColorToken("highlight.yellow")),
                250.0 to 450.0,
                1350.0 to 450.0,
            )
        val hlPink =
            makeStroke(
                "e_hl2",
                Brush(BrushFamily.HIGHLIGHTER, InkBrushes.HIGHLIGHTER_SIZE_PAGE_UNITS, ColorToken("highlight.pink")),
                700.0 to 150.0,
                900.0 to 750.0,
            )
        val unknownPen =
            makeStroke(
                "e_unknown",
                Brush(BrushFamily.PEN, InkBrushes.PEN_SIZE_PAGE_UNITS, ColorToken("ink.retired")),
                250.0 to 750.0,
                600.0 to 750.0,
            )

        var activePalette by mutableStateOf(LIGHT_PALETTE)
        lateinit var hostView: View

        composeRule.setContent {
            hostView = LocalView.current
            TestPageHost {
                InkDrawingSurface(
                    strokes = listOf(penUnder, hlYellow, hlPink, unknownPen),
                    tool = InkSurfaceTool.Pen(ColorToken("ink.default")),
                    palette = activePalette,
                    onStrokesFinished = { _, _ -> },
                    onEraseHits = {},
                    pageId = PAGE_1,
                )
            }
        }

        composeRule.waitForIdle()
        SystemClock.sleep(RENDER_SETTLE_MS)
        val lightShot = takeScreenshot()
        val loc = surfaceOriginOnScreen(hostView)

        assertColorNear(AndroidColor.WHITE, lightShot.getPixel(loc[0] + 50, loc[1] + 50), 8, "Light page surround")
        assertColorNear(
            AndroidColor.WHITE,
            lightShot.getPixel(loc[0] + 350, loc[1] + 80),
            12,
            "No black box in light HL bounds",
        )

        val lightHlOnly = lightShot.getPixel(loc[0] + 180, loc[1] + 183)
        assertNotEquals(AndroidColor.WHITE, lightHlOnly)
        val lightPenLuma =
            sampleRowLuminance(lightShot, loc[0] + 160, loc[0] + 220, loc[1] + 180, halfHeightPx = 3, findMin = true)
        assertTrue(lightPenLuma < luminanceByte(lightHlOnly), "Light pen under HL ($lightPenLuma) < HL ($lightHlOnly)")
        assertNotEquals(lightHlOnly, lightShot.getPixel(loc[0] + 320, loc[1] + 183))

        val unknownLuma =
            sampleRowLuminance(lightShot, loc[0] + 120, loc[0] + 220, loc[1] + 300, halfHeightPx = 6, findMin = true)
        assertTrue(unknownLuma < 150, "Unknown token fallback should draw dark ink, got $unknownLuma")

        composeRule.runOnUiThread { activePalette = DARK_PALETTE }
        composeRule.waitForIdle()
        SystemClock.sleep(RENDER_SETTLE_MS)
        val darkShot = takeScreenshot()

        val darkPagePx = darkShot.getPixel(loc[0] + 50, loc[1] + 50)
        assertColorNear(DARK_PAGE_ARGB, darkPagePx, 8, "Dark page background")
        assertColorNear(
            DARK_PAGE_ARGB,
            darkShot.getPixel(loc[0] + 350, loc[1] + 80),
            12,
            "No opaque box in dark HL bounds",
        )

        val darkHlOnly = darkShot.getPixel(loc[0] + 180, loc[1] + 183)
        assertTrue(luminanceByte(darkHlOnly) > luminanceByte(darkPagePx), "Screen HL brightens dark page")
        val darkPenLuma =
            sampleRowLuminance(darkShot, loc[0] + 160, loc[0] + 220, loc[1] + 180, halfHeightPx = 3, findMin = false)
        assertTrue(darkPenLuma > luminanceByte(darkHlOnly), "Light pen ($darkPenLuma) brighter under Screen HL")
    }

    @Composable
    private fun TestPageHost(content: @Composable () -> Unit) {
        Layout(
            content = content,
            modifier = Modifier.drawBehind { drawRect(SURROUND_COLOR) },
        ) { measurables, constraints ->
            val childConstraints = Constraints.fixed(PAGE_W_PX, PAGE_H_PX)
            val placeables = measurables.map { it.measure(childConstraints) }
            val w = if (constraints.hasBoundedWidth) constraints.maxWidth else PAGE_OFFSET_X + PAGE_W_PX + 100
            val h = if (constraints.hasBoundedHeight) constraints.maxHeight else PAGE_OFFSET_Y + PAGE_H_PX + 100
            layout(w, h) { placeables.forEach { it.placeRelative(PAGE_OFFSET_X, PAGE_OFFSET_Y) } }
        }
    }

    /**
     * Full-screen compositor capture (needed to see wet ink, which is not drawn into the View tree).
     *
     * Any window above the test activity, such as a system "app keeps stopping" dialog and its dim
     * layer, would change every sampled pixel and fail the colour checks with misleading ink errors.
     * So the activity must hold window focus first; otherwise the test fails with a clear reason.
     */
    private fun takeScreenshot(): Bitmap {
        val focused = runCatching {
            composeRule.waitUntil(WAIT_TIMEOUT_MS) {
                var hasFocus = false
                composeRule.runOnUiThread { hasFocus = composeRule.activity.hasWindowFocus() }
                hasFocus
            }
        }.isSuccess
        assertTrue(
            focused,
            "Another window (for example a system crash dialog) covers the test activity, so screenshot " +
                "pixels would be wrong. Dismiss it on the device and rerun.",
        )
        return InstrumentationRegistry.getInstrumentation().uiAutomation.takeScreenshot()
    }

    private fun surfaceOriginOnScreen(hostView: View): IntArray {
        val loc = IntArray(2)
        hostView.getLocationOnScreen(loc)
        return intArrayOf(loc[0] + PAGE_OFFSET_X, loc[1] + PAGE_OFFSET_Y)
    }

    private fun dispatchFingerStroke(
        hostView: View,
        startX: Float,
        startY: Float,
        endX: Float,
        endY: Float,
        steps: Int = 5,
    ) {
        val session = TouchSession(hostView)
        composeRule.runOnUiThread {
            session.down(0, startX, startY)
            for (i in 1..steps) {
                val f = i.toFloat() / steps.toFloat()
                session.move(i * 16L, Pt(0, startX + (endX - startX) * f, startY + (endY - startY) * f))
            }
            session.up((steps + 1) * 16L, Pt(0, endX, endY))
        }
    }

    private data class Pt(val id: Int, val x: Float, val y: Float)

    private class TouchSession(
        private val targetView: View,
        private val downTime: Long = SystemClock.uptimeMillis(),
        private val toolTypeById: Map<Int, Int> = emptyMap(),
    ) {
        fun down(id: Int, x: Float, y: Float) = send(0L, MotionEvent.ACTION_DOWN, 0, Pt(id, x, y))

        fun move(offsetMs: Long, vararg pts: Pt) = send(offsetMs, MotionEvent.ACTION_MOVE, 0, *pts)

        fun up(offsetMs: Long, pt: Pt) = send(offsetMs, MotionEvent.ACTION_UP, 0, pt)

        fun cancel(offsetMs: Long, pt: Pt) = send(offsetMs, MotionEvent.ACTION_CANCEL, 0, pt)

        fun pointerDown(offsetMs: Long, index: Int, vararg pts: Pt) = send(
            offsetMs,
            MotionEvent.ACTION_POINTER_DOWN or (index shl MotionEvent.ACTION_POINTER_INDEX_SHIFT),
            0,
            *pts,
        )

        fun pointerUp(offsetMs: Long, index: Int, flags: Int, vararg pts: Pt) = send(
            offsetMs,
            MotionEvent.ACTION_POINTER_UP or (index shl MotionEvent.ACTION_POINTER_INDEX_SHIFT),
            flags,
            *pts,
        )

        private fun send(offsetMs: Long, action: Int, flags: Int, vararg pts: Pt) {
            val props = Array(pts.size) { i ->
                MotionEvent.PointerProperties().apply {
                    id = pts[i].id
                    toolType = toolTypeById[pts[i].id] ?: MotionEvent.TOOL_TYPE_FINGER
                }
            }
            val coords = Array(pts.size) { i ->
                MotionEvent.PointerCoords().apply {
                    x = pts[i].x
                    y = pts[i].y
                    pressure = 1.0f
                    size = 1.0f
                }
            }
            val ev = MotionEvent.obtain(
                downTime,
                downTime + offsetMs,
                action,
                pts.size,
                props,
                coords,
                0,
                0,
                1f,
                1f,
                0,
                0,
                InputDevice.SOURCE_TOUCHSCREEN,
                flags,
            )
            targetView.dispatchTouchEvent(ev)
            ev.recycle()
        }
    }

    private fun makeStroke(id: String, brush: Brush, vararg coords: Pair<Double, Double>): Element.Stroke {
        val pts =
            coords.mapIndexed { i, (x, y) ->
                StrokePoint(x, y, if (brush.family == BrushFamily.PEN) 0.5 else null, i * 8L)
            }
        return Element.Stroke(ElementId(id), StrokeSplitter.computeBounds(pts), brush, pts)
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
        val xRange = startX.coerceIn(0, bitmap.width - 1)..endX.coerceIn(0, bitmap.width - 1) step 4
        val yRange =
            (y - halfHeightPx).coerceIn(0, bitmap.height - 1)..(y + halfHeightPx).coerceIn(0, bitmap.height - 1)
        for (px in xRange) {
            for (py in yRange) {
                val l = luminanceByte(bitmap.getPixel(px, py))
                best = if (findMin) minOf(best, l) else maxOf(best, l)
            }
        }
        return best
    }

    private fun regionMatchesColor(
        bitmap: Bitmap,
        left: Int,
        top: Int,
        right: Int,
        bottom: Int,
        expected: Int,
    ): Boolean {
        val xRange = left.coerceIn(0, bitmap.width - 1)..right.coerceIn(0, bitmap.width - 1) step 4
        val yRange = top.coerceIn(0, bitmap.height - 1)..bottom.coerceIn(0, bitmap.height - 1) step 4
        return xRange.all { px -> yRange.all { py -> colorsNear(expected, bitmap.getPixel(px, py), 12) } }
    }

    private fun luminanceByte(argb: Int): Int = (
        0.2126 * AndroidColor.red(argb) +
            0.7152 * AndroidColor.green(argb) +
            0.0722 * AndroidColor.blue(argb)
        ).roundToInt()

    private fun colorsNear(expected: Int, actual: Int, tolerance: Int): Boolean =
        abs(AndroidColor.red(expected) - AndroidColor.red(actual)) <= tolerance &&
            abs(AndroidColor.green(expected) - AndroidColor.green(actual)) <= tolerance &&
            abs(AndroidColor.blue(expected) - AndroidColor.blue(actual)) <= tolerance

    private fun assertColorNear(expected: Int, actual: Int, tolerance: Int, label: String) {
        assertTrue(
            colorsNear(expected, actual, tolerance),
            "$label: expected=#${Integer.toHexString(expected)}, actual=#${Integer.toHexString(actual)}",
        )
    }

    private companion object {
        const val PAGE_OFFSET_X = 80
        const val PAGE_OFFSET_Y = 80
        const val PAGE_W_PX = 640
        const val PAGE_H_PX = 360
        const val WAIT_TIMEOUT_MS = 5_000L
        const val RENDER_SETTLE_MS = 250L
        const val SETTLE_EXTRA_CHECK_MS = 200L
        val PAGE_1 = PageId("p_1")
        val PAGE_1_META = StartedStrokeMeta(ColorToken("ink.default"), PAGE_1)
        val PAGE_2_META = StartedStrokeMeta(ColorToken("ink.default"), PageId("p_2"))

        const val SURROUND_ARGB = 0xFF00AA55.toInt()
        const val DARK_PAGE_ARGB = 0xFF1B2230.toInt()
        val SURROUND_COLOR = Color(SURROUND_ARGB)

        val LIGHT_PALETTE = InkSurfacePalette(
            pageColor = Color(0xFFFFFFFF),
            isDarkTheme = false,
            strokeColors = mapOf(
                "ink.default" to Color(0xFF111827),
                "ink.blue" to Color(0xFF1D4ED8),
                "highlight.yellow" to Color(0xFFFEF08A),
                "highlight.pink" to Color(0xFFFBCFE8),
            ),
        )

        val DARK_PALETTE = InkSurfacePalette(
            pageColor = Color(DARK_PAGE_ARGB),
            isDarkTheme = true,
            strokeColors = mapOf(
                "ink.default" to Color(0xFFF1F5F9),
                "ink.blue" to Color(0xFF60A5FA),
                "highlight.yellow" to Color(0xFF503B00),
                "highlight.pink" to Color(0xFF6A1E44),
            ),
        )
    }
}
