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
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Paint
import androidx.compose.ui.layout.Layout
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.test.junit4.v2.createAndroidComposeRule
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.IntSize
import androidx.ink.rendering.android.canvas.CanvasStrokeRenderer
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import com.chalkmate.core.ink.internal.DRY_PAGE_CACHE_DIR_NAME
import com.chalkmate.core.ink.internal.DryPageBitmapCache
import com.chalkmate.core.ink.internal.DryPageCacheKey
import com.chalkmate.core.ink.internal.DryPageDiskCache
import com.chalkmate.core.ink.internal.DryPageImageKey
import com.chalkmate.core.ink.internal.DryPageRenderPlan
import com.chalkmate.core.ink.internal.DryStrokeCache
import com.chalkmate.core.ink.internal.buildPageToCanvasAndroidMatrix
import com.chalkmate.core.ink.internal.computeRevisionImageKey
import com.chalkmate.core.ink.internal.dryPageImageKey
import com.chalkmate.core.model.BoardId
import com.chalkmate.core.model.BoardReducer
import com.chalkmate.core.model.ColorToken
import com.chalkmate.core.model.Element
import com.chalkmate.core.model.PageId
import com.chalkmate.core.testing.api.FixtureBoards
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.runBlocking
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import java.io.File
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

@RunWith(AndroidJUnit4::class)
class InkSavedImageFirstTest {
    @get:Rule
    val composeRule = createAndroidComposeRule<ComponentActivity>()

    @Test
    fun savedImagePathMatchesFreshStrokeRenderPixelForPixelAcrossFixturesThemesAndSizes() {
        val context = InstrumentationRegistry.getInstrumentation().targetContext
        val tempRoot = File(context.cacheDir, "s3_09_pixel_${System.nanoTime()}").apply { mkdirs() }
        try {
            val diskCache = DryPageDiskCache(tempRoot, maxCachedPages = 64)
            val cacheDir = File(tempRoot, DRY_PAGE_CACHE_DIR_NAME)
            val fixtures = FixtureBoards.allNamed()
            val sizes = listOf(IntSize(640, 360), IntSize(960, 540))
            val palettes = listOf(LIGHT_PALETTE, DARK_PALETTE)
            var checkedDeleteFallback = false

            fixtures.forEach { (name, ops) ->
                val boardId = ops.first().boardId
                val board = BoardReducer.reduce(boardId, ops)
                board.pages.forEachIndexed { pageIdx, page ->
                    val strokes = page.elements.filterIsInstance<Element.Stroke>()
                    val rev = (ops.indexOfLast { it.pageId == page.id } + 1).toLong()
                    for (palette in palettes) {
                        for (size in sizes) {
                            val label = "$name/p$pageIdx/dark=${palette.isDarkTheme}/${size.width}x${size.height}"
                            val imageKey = dryPageImageKey(boardId, page.id, rev, size.width, size.height, palette)
                            if (strokes.isEmpty()) {
                                val png = File(cacheDir, "${computeRevisionImageKey(imageKey)}.png")
                                assertFalse(png.exists(), "Empty page must not persist PNG: $label")
                                continue
                            }
                            val fresh = renderAndPersist(
                                diskCache,
                                cacheDir,
                                page.id,
                                strokes,
                                size,
                                palette,
                                imageKey,
                            )
                            val saved = loadImageBitmap(diskCache, size, imageKey)
                            assertTrue(fresh.sameAs(saved), "Pixel mismatch for $label")
                            fresh.recycle()
                            saved.recycle()

                            if (!checkedDeleteFallback && name == "one_page_of_strokes") {
                                checkedDeleteFallback = true
                                assertTrue(cacheDir.deleteRecursively())
                                val missed = loadFromDisk(diskCache, imageKey)
                                assertFalse(missed, "Deleted dry_pages/ must miss")
                                val rebuilt = renderAndPersist(
                                    diskCache,
                                    cacheDir,
                                    page.id,
                                    strokes,
                                    size,
                                    palette,
                                    imageKey,
                                )
                                val reloaded = loadImageBitmap(diskCache, size, imageKey)
                                assertTrue(rebuilt.sameAs(reloaded), "Rebuild after delete must match")
                                rebuilt.recycle()
                                reloaded.recycle()
                            }
                        }
                    }
                }
            }
            assertTrue(checkedDeleteFallback)
        } finally {
            tempRoot.deleteRecursively()
        }
    }

    @Test
    fun mismatchedRevisionThemeSizeOrPaletteTokenVersionMissesSavedImage() {
        val context = InstrumentationRegistry.getInstrumentation().targetContext
        val tempRoot = File(context.cacheDir, "s3_09_miss_${System.nanoTime()}").apply { mkdirs() }
        try {
            val diskCache = DryPageDiskCache(tempRoot)
            val ops = FixtureBoards.onePageOfStrokesOps()
            val boardId = ops.first().boardId
            val page = BoardReducer.reduce(boardId, ops).pages.single()
            val strokes = page.elements.filterIsInstance<Element.Stroke>()
            val size = IntSize(640, 360)
            val baseKey = dryPageImageKey(boardId, page.id, 10L, size.width, size.height, LIGHT_PALETTE, "1")
            val cacheDir = File(tempRoot, DRY_PAGE_CACHE_DIR_NAME)
            renderAndPersist(diskCache, cacheDir, page.id, strokes, size, LIGHT_PALETTE, baseKey).recycle()

            assertTrue(loadFromDisk(diskCache, baseKey))
            val mismatches = listOf(
                dryPageImageKey(BoardId("b_other"), page.id, 10L, size.width, size.height, LIGHT_PALETTE, "1"),
                dryPageImageKey(boardId, PageId("p_other"), 10L, size.width, size.height, LIGHT_PALETTE, "1"),
                dryPageImageKey(boardId, page.id, 11L, size.width, size.height, LIGHT_PALETTE, "1"),
                dryPageImageKey(boardId, page.id, 10L, 960, 540, LIGHT_PALETTE, "1"),
                dryPageImageKey(boardId, page.id, 10L, size.width, size.height, DARK_PALETTE, "1"),
                dryPageImageKey(
                    boardId,
                    page.id,
                    10L,
                    size.width,
                    size.height,
                    LIGHT_PALETTE.copy(pageColor = Color(0xFFF8FAFC)),
                    "1",
                ),
                dryPageImageKey(
                    boardId,
                    page.id,
                    10L,
                    size.width,
                    size.height,
                    LIGHT_PALETTE.copy(strokeColors = LIGHT_PALETTE.strokeColors + ("ink.default" to Color.Red)),
                    "1",
                ),
                dryPageImageKey(boardId, page.id, 10L, size.width, size.height, LIGHT_PALETTE, "2"),
            )
            mismatches.forEachIndexed { idx, key ->
                assertFalse(loadFromDisk(diskCache, key), "Mismatch case $idx must miss")
            }
        } finally {
            tempRoot.deleteRecursively()
        }
    }

    @Test
    fun surfaceDrawsSavedImageBeforeStrokesBlockInputAndAdoptsWithoutRedraw() {
        val context = InstrumentationRegistry.getInstrumentation().targetContext
        val dryPagesDir = File(context.cacheDir, DRY_PAGE_CACHE_DIR_NAME)
        dryPagesDir.deleteRecursively()
        try {
            val ops = FixtureBoards.onePageOfStrokesOps()
            val boardId = ops.first().boardId
            val page = BoardReducer.reduce(boardId, ops).pages.single()
            val pageStrokes = page.elements.filterIsInstance<Element.Stroke>()
            val rev = ops.size.toLong()
            val size = IntSize(640, 360)
            val diskCache = DryPageDiskCache(context.cacheDir)
            val imageKey = dryPageImageKey(boardId, page.id, rev, size.width, size.height, LIGHT_PALETTE)
            renderAndPersist(diskCache, dryPagesDir, page.id, pageStrokes, size, LIGHT_PALETTE, imageKey).recycle()

            val drawn = mutableListOf<PageId?>()
            val finished = mutableListOf<List<Element.Stroke>>()
            var loaded by mutableStateOf(false)
            var currentRev by mutableStateOf(rev + 1L)
            var strokes by mutableStateOf<List<Element.Stroke>>(emptyList())
            lateinit var hostView: View

            composeRule.setContent {
                hostView = LocalView.current
                Layout(
                    content = {
                        InkDrawingSurface(
                            strokes = strokes,
                            tool = InkSurfaceTool.Pen(ColorToken("ink.default")),
                            palette = LIGHT_PALETTE,
                            onStrokesFinished = { _, parts -> finished += parts },
                            onEraseHits = {},
                            pageId = page.id,
                            boardId = boardId,
                            pageRevision = currentRev,
                            strokesLoaded = loaded,
                            onDryPageDrawn = { drawn += it },
                        )
                    },
                ) { measurables, constraints ->
                    val placeables = measurables.map { it.measure(Constraints.fixed(size.width, size.height)) }
                    layout(constraints.maxWidth, constraints.maxHeight) {
                        placeables.forEach { it.placeRelative(0, 0) }
                    }
                }
            }

            // Mismatched revision while !strokesLoaded must miss and stay silent.
            composeRule.waitForIdle()
            SystemClock.sleep(SETTLE_MS)
            assertTrue(drawn.isEmpty())

            // Matching revision hits saved image and fires onDryPageDrawn before strokes load.
            composeRule.runOnUiThread { currentRev = rev }
            composeRule.waitUntil(WAIT_MS) { drawn == listOf<PageId?>(page.id) }

            // Touch input is blocked while !strokesLoaded (Q6 / F8).
            dispatchLine(hostView, 120f, 180f, 400f, 180f)
            SystemClock.sleep(SETTLE_MS)
            assertTrue(finished.isEmpty(), "Touches must be ignored while !strokesLoaded")

            // Arriving strokes adopt the displayed image without firing a duplicate draw callback.
            composeRule.runOnUiThread {
                strokes = pageStrokes
                loaded = true
            }
            composeRule.waitForIdle()
            SystemClock.sleep(SETTLE_MS)
            assertEquals(listOf<PageId?>(page.id), drawn)

            // Once strokesLoaded is true, drawing resumes normally.
            dispatchLine(hostView, 120f, 180f, 400f, 180f)
            composeRule.waitUntil(WAIT_MS) { finished.size == 1 }
        } finally {
            dryPagesDir.deleteRecursively()
        }
    }

    @Test
    fun pngEncodeStartsOnlyAfterOnDryPageDrawnFires() {
        val context = InstrumentationRegistry.getInstrumentation().targetContext
        val dryPagesDir = File(context.cacheDir, DRY_PAGE_CACHE_DIR_NAME)
        dryPagesDir.deleteRecursively()
        try {
            val ops = FixtureBoards.onePageOfStrokesOps()
            val boardId = ops.first().boardId
            val page = BoardReducer.reduce(boardId, ops).pages.single()
            val pageStrokes = page.elements.filterIsInstance<Element.Stroke>()
            val rev = ops.size.toLong()
            val size = IntSize(640, 360)
            val imageKey = dryPageImageKey(boardId, page.id, rev, size.width, size.height, LIGHT_PALETTE)
            val relative = computeRevisionImageKey(imageKey)
            val png = File(dryPagesDir, "$relative.png")
            val tmp = File(dryPagesDir, "$relative.tmp")
            var existedAtDrawnCallback: Boolean? = null

            composeRule.setContent {
                Layout(
                    content = {
                        InkDrawingSurface(
                            strokes = pageStrokes,
                            tool = InkSurfaceTool.Pen(ColorToken("ink.default")),
                            palette = LIGHT_PALETTE,
                            onStrokesFinished = { _, _ -> },
                            onEraseHits = {},
                            pageId = page.id,
                            boardId = boardId,
                            pageRevision = rev,
                            strokesLoaded = true,
                            onDryPageDrawn = {
                                existedAtDrawnCallback = png.exists() || tmp.exists()
                            },
                        )
                    },
                ) { measurables, constraints ->
                    val placeables = measurables.map { it.measure(Constraints.fixed(size.width, size.height)) }
                    layout(constraints.maxWidth, constraints.maxHeight) {
                        placeables.forEach { it.placeRelative(0, 0) }
                    }
                }
            }

            composeRule.waitUntil(WAIT_MS) { existedAtDrawnCallback != null }
            assertFalse(checkNotNull(existedAtDrawnCallback), "PNG encode must not start before onDryPageDrawn")
            awaitFile(png)
        } finally {
            dryPagesDir.deleteRecursively()
        }
    }

    @Suppress("LongParameterList")
    private fun renderAndPersist(
        diskCache: DryPageDiskCache,
        cacheDir: File,
        pageId: PageId,
        strokes: List<Element.Stroke>,
        size: IntSize,
        palette: InkSurfacePalette,
        imageKey: DryPageImageKey,
    ): Bitmap {
        val cache = DryPageBitmapCache(DryStrokeCache(), diskCache = diskCache, diskWriteDispatcher = Dispatchers.IO)
        val renderer = CanvasStrokeRenderer.create()
        val key = DryPageCacheKey(pageId, size.width, size.height, palette)
        val matrix = buildPageToCanvasAndroidMatrix(size)
        val png = File(cacheDir, "${computeRevisionImageKey(imageKey)}.png")
        try {
            val out = Bitmap.createBitmap(size.width, size.height, Bitmap.Config.ARGB_8888)
            val canvas = Canvas(out)
            runBlocking {
                when (cache.plan(key, strokes, strokesLoaded = true, targetImageKey = imageKey)) {
                    DryPageRenderPlan.SyncRebuild ->
                        cache.rebuildSync(key, strokes, matrix, renderer, Paint(), persistImageKey = imageKey)

                    else -> {
                        assertTrue(cache.rebuildOffThread(key, strokes, matrix, imageKey = imageKey))
                        assertTrue(cache.commitStaging(key, strokes, expectedImageKey = imageKey))
                    }
                }
                assertTrue(cache.blitActiveTo(canvas))
                cache.markPageReportedDrawn(pageId)
            }
            awaitFile(png)
            return out
        } finally {
            cache.dispose()
        }
    }

    private fun loadImageBitmap(diskCache: DryPageDiskCache, size: IntSize, imageKey: DryPageImageKey): Bitmap {
        val cache = DryPageBitmapCache(DryStrokeCache(), diskCache = diskCache, diskWriteDispatcher = Dispatchers.IO)
        try {
            val loaded = runBlocking { cache.loadSavedImage(imageKey) }
            assertTrue(loaded, "Expected saved image hit for $imageKey")
            val out = Bitmap.createBitmap(size.width, size.height, Bitmap.Config.ARGB_8888)
            assertTrue(cache.blitActiveTo(Canvas(out)))
            return out
        } finally {
            cache.dispose()
        }
    }

    private fun loadFromDisk(diskCache: DryPageDiskCache, imageKey: DryPageImageKey): Boolean {
        val cache = DryPageBitmapCache(DryStrokeCache(), diskCache = diskCache, diskWriteDispatcher = Dispatchers.IO)
        return try {
            runBlocking { cache.loadSavedImage(imageKey) }
        } finally {
            cache.dispose()
        }
    }

    private fun awaitFile(file: File) {
        val deadline = SystemClock.uptimeMillis() + WAIT_MS
        while (!file.isFile && SystemClock.uptimeMillis() < deadline) {
            SystemClock.sleep(15L)
        }
        assertTrue(file.isFile, "Timed out waiting for persisted PNG: ${file.name}")
    }

    private fun dispatchLine(view: View, x0: Float, y0: Float, x1: Float, y1: Float) {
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

        val DARK_PALETTE = InkSurfacePalette(
            pageColor = Color(0xFF1B2230),
            isDarkTheme = true,
            strokeColors = mapOf(
                "ink.default" to Color(0xFFF1F5F9),
                "ink.blue" to Color(0xFF60A5FA),
                "ink.red" to Color(0xFFF87171),
                "ink.green" to Color(0xFF4ADE80),
                "ink.orange" to Color(0xFFFB923C),
                "highlight.yellow" to Color(0xFF503B00),
                "highlight.green" to Color(0xFF14532D),
                "highlight.pink" to Color(0xFF6A1E44),
            ),
        )
    }
}
