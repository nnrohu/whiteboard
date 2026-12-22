package com.chalkmate.core.ink.api

import android.graphics.Bitmap
import android.graphics.Canvas
import android.os.SystemClock
import android.view.InputDevice
import android.view.MotionEvent
import android.view.View
import androidx.activity.ComponentActivity
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Paint
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.layout.Layout
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.test.junit4.v2.createAndroidComposeRule
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.IntSize
import androidx.ink.rendering.android.canvas.CanvasStrokeRenderer
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import com.chalkmate.core.ink.internal.DRY_PAGE_CACHE_DIR_NAME
import com.chalkmate.core.ink.internal.DryStrokeCache
import com.chalkmate.core.ink.internal.ZoomedDryPageCache
import com.chalkmate.core.ink.internal.ZoomedPageCacheKey
import com.chalkmate.core.ink.internal.buildPointerToPageMatrix
import com.chalkmate.core.ink.internal.buildViewportPageToCanvasMatrix
import com.chalkmate.core.ink.internal.drawStrokeRange
import com.chalkmate.core.model.BoardId
import com.chalkmate.core.model.BoardReducer
import com.chalkmate.core.model.Brush
import com.chalkmate.core.model.BrushFamily
import com.chalkmate.core.model.ColorToken
import com.chalkmate.core.model.Element
import com.chalkmate.core.model.ElementId
import com.chalkmate.core.model.Page
import com.chalkmate.core.model.PageId
import com.chalkmate.core.model.StrokePoint
import com.chalkmate.core.model.StrokeSplitter
import com.chalkmate.core.model.Viewport
import com.chalkmate.core.testing.api.FixtureBoards
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.runBlocking
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import java.io.File
import kotlin.math.abs
import kotlin.test.assertEquals
import kotlin.test.assertTrue

@RunWith(AndroidJUnit4::class)
class InkViewportSurfaceTest {
    @get:Rule
    val composeRule = createAndroidComposeRule<ComponentActivity>()

    private var nextId = 1

    @Test
    fun pointerAndCanvasMatricesAreExactInversesAcrossZoomsAndCorners() {
        val size = IntSize(640, 360)
        val viewports = listOf(
            Viewport.FIT,
            Viewport.FIT.zoomAroundCenter(1.5),
            Viewport.FIT.zoomAroundCenter(2.0),
            Viewport.FIT.zoomAroundCenter(3.0),
            Viewport.clamped(4.0, Page.WIDTH, Page.HEIGHT),
        )
        val screenPoints = listOf(Offset(0f, 0f), Offset(320f, 180f), Offset(640f, 360f), Offset(120f, 240f))
        viewports.forEach { vp ->
            val p2w = buildPointerToPageMatrix(size, vp)
            val w2c = buildViewportPageToCanvasMatrix(size, vp)
            screenPoints.forEach { pt ->
                val pagePt = p2w.map(pt)
                val out = floatArrayOf(pagePt.x, pagePt.y)
                w2c.mapPoints(out)
                assertTrue(abs(out[0] - pt.x) < 0.05f, "round-trip x failed for $vp at $pt: ${out[0]}")
                assertTrue(abs(out[1] - pt.y) < 0.05f, "round-trip y failed for $vp at $pt: ${out[1]}")
            }
        }
    }

    @Test
    fun strokesAndEraserAlignAcrossZoom1_2_And4WithScreenSpaceEraserTolerance() {
        val size = IntSize(640, 360)
        var tool by mutableStateOf<InkSurfaceTool>(InkSurfaceTool.Pen(ColorToken("ink.blue")))
        var viewport by mutableStateOf(Viewport.FIT)
        var committed by mutableStateOf<List<Element.Stroke>>(emptyList())
        val finished = mutableListOf<Element.Stroke>()
        val erased = mutableListOf<List<ElementId>>()
        var density = 1f
        lateinit var hostView: View

        composeRule.setContent {
            hostView = LocalView.current
            density = LocalDensity.current.density
            Layout(
                content = {
                    InkDrawingSurface(
                        strokes = committed,
                        tool = tool,
                        palette = LIGHT_PALETTE,
                        onStrokesFinished = { _, parts ->
                            finished += parts
                            committed = committed + parts
                        },
                        onEraseHits = { ids -> erased += ids },
                        pageId = PAGE_1,
                        idProvider = { ElementId("e_${nextId++}") },
                        viewport = viewport,
                    )
                },
            ) { measurables, constraints ->
                val placeables = measurables.map { it.measure(Constraints.fixed(size.width, size.height)) }
                layout(constraints.maxWidth, constraints.maxHeight) { placeables.forEach { it.placeRelative(0, 0) } }
            }
        }

        val targetStartPage = 800.0 to 450.0
        val targetEndPage = 940.0 to 450.0
        listOf(1.0, 2.0, 4.0).forEach { zoom ->
            val vp = Viewport.FIT.zoomAroundCenter(zoom)
            composeRule.runOnUiThread {
                tool = InkSurfaceTool.Pen(ColorToken("ink.blue"))
                viewport = vp
                committed = emptyList()
                finished.clear()
                erased.clear()
            }
            composeRule.waitForIdle()
            val start = vp.pageToScreen(targetStartPage.first, targetStartPage.second, 640.0, 360.0)
            val end = vp.pageToScreen(targetEndPage.first, targetEndPage.second, 640.0, 360.0)
            dispatchFingerLine(hostView, start.x.toFloat(), start.y.toFloat(), end.x.toFloat(), end.y.toFloat())
            composeRule.waitUntil(WAIT_MS) { finished.size == 1 }

            val stroke = finished.single()
            assertTrue(abs(stroke.points.first().x - targetStartPage.first) <= 15.0, "z=$zoom startX")
            assertTrue(abs(stroke.points.first().y - targetStartPage.second) <= 15.0, "z=$zoom startY")
            assertTrue(abs(stroke.points.last().x - targetEndPage.first) <= 15.0, "z=$zoom endX")
            assertTrue(abs(stroke.points.last().y - targetEndPage.second) <= 15.0, "z=$zoom endY")

            composeRule.runOnUiThread { tool = InkSurfaceTool.Eraser }
            composeRule.waitForIdle()
            val mid = vp.pageToScreen(870.0, 450.0, 640.0, 360.0)
            dispatchFingerLine(
                hostView,
                mid.x.toFloat(),
                (mid.y - 4.0).toFloat(),
                mid.x.toFloat(),
                (mid.y + 4.0).toFloat(),
            )
            composeRule.waitUntil(WAIT_MS) { erased.isNotEmpty() }
            assertEquals(listOf(stroke.id), erased.single(), "Eraser should hit stroke at zoom=$zoom")
        }

        // Eraser keeps ~12 dp screen radius: a stroke 0.7 * tol1x away is hit at 1x, missed at 4x.
        val tol1x = InkPageTransform.fromViewport(Viewport.FIT, 640f, 360f).dpToPageUnits(density = density)
        val offsetStroke = makeStroke("e_offset", 740.0, 960.0, 450.0 + tol1x * 0.7)
        val sweep1x = Viewport.FIT.pageToScreen(850.0, 450.0, 640.0, 360.0)
        composeRule.runOnUiThread {
            tool = InkSurfaceTool.Eraser
            viewport = Viewport.FIT
            committed = listOf(offsetStroke)
            erased.clear()
        }
        composeRule.waitForIdle()
        dispatchFingerLine(hostView, sweep1x.x.toFloat(), sweep1x.y.toFloat(), sweep1x.x.toFloat(), sweep1x.y.toFloat())
        composeRule.waitUntil(WAIT_MS) { erased.isNotEmpty() }
        assertEquals(listOf(offsetStroke.id), erased.single())

        composeRule.runOnUiThread {
            viewport = Viewport.FIT.zoomAroundCenter(4.0)
            erased.clear()
        }
        composeRule.waitForIdle()
        val sweep4x = viewport.pageToScreen(850.0, 450.0, 640.0, 360.0)
        dispatchFingerLine(hostView, sweep4x.x.toFloat(), sweep4x.y.toFloat(), sweep4x.x.toFloat(), sweep4x.y.toFloat())
        SystemClock.sleep(SETTLE_MS)
        assertTrue(erased.isEmpty(), "At 4x zoom the 12 dp eraser must miss a stroke 0.7*tol1x away")
    }

    @Test
    fun sharpRedrawCompletesWithin300MsMatchesFreshRenderAndWritesNothingToDryPages() {
        val context = InstrumentationRegistry.getInstrumentation().targetContext
        val dryPagesDir = File(context.cacheDir, DRY_PAGE_CACHE_DIR_NAME)
        dryPagesDir.deleteRecursively()
        try {
            val ops = FixtureBoards.onePageOfStrokesOps()
            val boardId = ops.first().boardId
            val page = BoardReducer.reduce(boardId, ops).pages.single()
            val strokes = page.elements.filterIsInstance<Element.Stroke>()
            val size = IntSize(640, 360)
            val zoomedViewport = Viewport.FIT.zoomAroundCenter(2.0)

            val fresh = renderFreshRegion(strokes, size, zoomedViewport)
            val strokeCache = DryStrokeCache()
            val zoomCache = ZoomedDryPageCache(strokeCache)
            val key = ZoomedPageCacheKey(page.id, size.width, size.height, LIGHT_PALETTE, zoomedViewport)
            val matrix = buildViewportPageToCanvasMatrix(size, zoomedViewport)
            val out = Bitmap.createBitmap(size.width, size.height, Bitmap.Config.ARGB_8888)
            try {
                val startMs = SystemClock.elapsedRealtime()
                val ready = runBlocking(Dispatchers.Default) {
                    zoomCache.rebuildOffThread(key, strokes, matrix)
                }
                assertTrue(ready)
                assertTrue(zoomCache.commitStaging(key, strokes))
                assertTrue(zoomCache.blitActiveTo(Canvas(out)))
                val elapsedMs = SystemClock.elapsedRealtime() - startMs
                assertTrue(elapsedMs <= SHARP_REDRAW_BUDGET_MS, "Sharp redraw took ${elapsedMs}ms (> 300ms)")
                assertTrue(fresh.sameAs(out), "Zoomed region bitmap must match a fresh render pixel-for-pixel")
            } finally {
                zoomCache.dispose()
                fresh.recycle()
                out.recycle()
            }

            // Surface mounted above zoom 1.0 must never write any file under dry_pages/.
            var drawn: PageId? = null
            composeRule.setContent {
                Layout(
                    content = {
                        InkDrawingSurface(
                            strokes = strokes,
                            tool = InkSurfaceTool.Pen(ColorToken("ink.default")),
                            palette = LIGHT_PALETTE,
                            onStrokesFinished = { _, _ -> },
                            onEraseHits = {},
                            pageId = page.id,
                            boardId = BoardId("b_zoomtest"),
                            pageRevision = ops.size.toLong(),
                            strokesLoaded = true,
                            viewport = zoomedViewport,
                            onDryPageDrawn = { drawn = it },
                        )
                    },
                ) { measurables, constraints ->
                    val placeables = measurables.map { it.measure(Constraints.fixed(size.width, size.height)) }
                    layout(constraints.maxWidth, constraints.maxHeight) {
                        placeables.forEach { it.placeRelative(0, 0) }
                    }
                }
            }
            composeRule.waitUntil(WAIT_MS) { drawn == page.id }
            SystemClock.sleep(SETTLE_MS)
            val files = dryPagesDir.walkTopDown().filter { it.isFile }.toList()
            assertTrue(files.isEmpty(), "No file may be written under dry_pages/ above zoom 1, found: $files")
        } finally {
            dryPagesDir.deleteRecursively()
        }
    }

    private fun renderFreshRegion(strokes: List<Element.Stroke>, size: IntSize, viewport: Viewport): Bitmap {
        val bitmap = Bitmap.createBitmap(size.width, size.height, Bitmap.Config.ARGB_8888)
        bitmap.eraseColor(LIGHT_PALETTE.pageColor.toArgb())
        drawStrokeRange(
            canvas = androidx.compose.ui.graphics.Canvas(bitmap.asImageBitmap()),
            palette = LIGHT_PALETTE,
            strokes = strokes,
            fromIndex = 0,
            canvasWidth = size.width.toFloat(),
            canvasHeight = size.height.toFloat(),
            pageToCanvasMatrix = buildViewportPageToCanvasMatrix(size, viewport),
            strokeCache = DryStrokeCache(),
            renderer = CanvasStrokeRenderer.create(),
            saveLayerPaint = Paint(),
        )
        return bitmap
    }

    private fun makeStroke(id: String, x0: Double, x1: Double, y: Double): Element.Stroke {
        val pts = listOf(StrokePoint(x0, y, 0.5, 0L), StrokePoint(x1, y, 0.5, 16L))
        return Element.Stroke(
            id = ElementId(id),
            bounds = StrokeSplitter.computeBounds(pts),
            brush = Brush(BrushFamily.PEN, InkBrushes.PEN_SIZE_PAGE_UNITS, ColorToken("ink.default")),
            points = pts,
        )
    }

    private fun dispatchFingerLine(view: View, x0: Float, y0: Float, x1: Float, y1: Float) {
        val t0 = SystemClock.uptimeMillis()
        composeRule.runOnUiThread {
            sendTouch(view, t0, 0L, MotionEvent.ACTION_DOWN, x0, y0)
            for (step in 1..4) {
                val f = step / 4f
                sendTouch(view, t0, step * 16L, MotionEvent.ACTION_MOVE, x0 + (x1 - x0) * f, y0 + (y1 - y0) * f)
            }
            sendTouch(view, t0, 80L, MotionEvent.ACTION_UP, x1, y1)
        }
    }

    private fun sendTouch(view: View, down: Long, dt: Long, action: Int, x: Float, y: Float) {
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
            down, down + dt, action, 1, props, coords, 0, 0, 1f, 1f, 0, 0, InputDevice.SOURCE_TOUCHSCREEN, 0,
        ).also {
            view.dispatchTouchEvent(it)
            it.recycle()
        }
    }

    private companion object {
        const val WAIT_MS = 5_000L
        const val SETTLE_MS = 180L
        const val SHARP_REDRAW_BUDGET_MS = 300L
        val PAGE_1 = PageId("p_zoom1")

        val LIGHT_PALETTE = InkSurfacePalette(
            pageColor = Color(0xFFFFFFFF),
            isDarkTheme = false,
            strokeColors = mapOf(
                "ink.default" to Color(0xFF111827),
                "ink.blue" to Color(0xFF1D4ED8),
                "ink.red" to Color(0xFFDC2626),
                "ink.green" to Color(0xFF15803D),
                "ink.orange" to Color(0xFFEA580C),
                "highlight.yellow" to Color(0xFFFEF08A),
                "highlight.green" to Color(0xFFBBF7D0),
                "highlight.pink" to Color(0xFFFBCFE8),
            ),
        )
    }
}
