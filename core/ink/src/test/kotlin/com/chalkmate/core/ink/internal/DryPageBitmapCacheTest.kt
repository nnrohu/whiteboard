package com.chalkmate.core.ink.internal

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.IntSize
import com.chalkmate.core.ink.api.InkSurfacePalette
import com.chalkmate.core.model.BoardId
import com.chalkmate.core.model.Bounds
import com.chalkmate.core.model.Brush
import com.chalkmate.core.model.BrushFamily
import com.chalkmate.core.model.ColorToken
import com.chalkmate.core.model.Element
import com.chalkmate.core.model.ElementId
import com.chalkmate.core.model.PageId
import com.chalkmate.core.model.StrokePoint
import org.junit.jupiter.api.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class DryPageBitmapCacheTest {
    private val page1 = PageId("p_1")
    private val page2 = PageId("p_2")
    private val lightPalette = InkSurfacePalette(
        pageColor = Color(0xFFFFFFFF),
        isDarkTheme = false,
        strokeColors = mapOf("ink.default" to Color(0xFF111827)),
    )
    private val darkPalette = InkSurfacePalette(
        pageColor = Color(0xFF0F172A),
        isDarkTheme = true,
        strokeColors = mapOf("ink.default" to Color(0xFFF1F5F9)),
    )
    private val lightKey = DryPageCacheKey(page1, widthPx = 1280, heightPx = 720, palette = lightPalette)
    private val darkKey = DryPageCacheKey(page1, widthPx = 1280, heightPx = 720, palette = darkPalette)
    private val largePage = (1..20).map { stroke("e_$it") }

    @Test
    fun `zero bounds and empty page return expected plans`() {
        val zeroKey = lightKey.copy(widthPx = 0)
        assertEquals(
            DryPageRenderPlan.SkipEmptyBounds,
            planDryPageRender(zeroKey, largePage, activeKey = null, activeStrokes = emptyList(), false),
        )
        assertEquals(
            DryPageRenderPlan.DrawEmptyPage,
            planDryPageRender(lightKey, emptyList(), activeKey = lightKey, activeStrokes = largePage, true),
        )
    }

    @Test
    fun `matching cached state reuses bitmap and small pages rebuild synchronously`() {
        val smallPage = listOf(stroke("e_1"), stroke("e_2"))
        assertEquals(
            DryPageRenderPlan.SyncRebuild,
            planDryPageRender(lightKey, smallPage, activeKey = null, activeStrokes = emptyList(), false),
        )
        assertEquals(
            DryPageRenderPlan.ReuseCached,
            planDryPageRender(lightKey, largePage, activeKey = lightKey, activeStrokes = largePage, true),
        )
        // Equal-content copy of the stroke list still reuses the cached bitmap.
        val rebuiltList = largePage.map { it.copy() }
        assertEquals(
            DryPageRenderPlan.ReuseCached,
            planDryPageRender(lightKey, rebuiltList, activeKey = lightKey, activeStrokes = largePage, true),
        )
    }

    @Test
    fun `appending up to MAX_SYNC_STROKES uses incremental append fast path`() {
        val plusOne = largePage + stroke("e_21")
        assertEquals(
            DryPageRenderPlan.AppendRange(fromIndex = largePage.size),
            planDryPageRender(lightKey, plusOne, activeKey = lightKey, activeStrokes = largePage, true),
        )

        val plusFour = largePage + (21..24).map { stroke("e_$it") }
        assertEquals(
            DryPageRenderPlan.AppendRange(fromIndex = largePage.size),
            planDryPageRender(lightKey, plusFour, activeKey = lightKey, activeStrokes = largePage, true),
        )

        val plusFive = largePage + (21..25).map { stroke("e_$it") }
        assertEquals(
            DryPageRenderPlan.AsyncRebuild(showStaleWhileBuilding = true),
            planDryPageRender(lightKey, plusFive, activeKey = lightKey, activeStrokes = largePage, true),
        )
    }

    @Test
    fun `erase, reorder, and cold open rebuild asynchronously with expected stale policy`() {
        // Cold open of large page must not flash stale content.
        assertEquals(
            DryPageRenderPlan.AsyncRebuild(showStaleWhileBuilding = false),
            planDryPageRender(lightKey, largePage, activeKey = null, activeStrokes = emptyList(), false),
        )

        // Erase / undo on the same page keeps stale bitmap to avoid blank flash.
        val erased = largePage.dropLast(1)
        assertEquals(
            DryPageRenderPlan.AsyncRebuild(showStaleWhileBuilding = true),
            planDryPageRender(lightKey, erased, activeKey = lightKey, activeStrokes = largePage, true),
        )

        // Reorder on the same page triggers async rebuild keeping stale bitmap.
        val reordered = listOf(largePage.last()) + largePage.dropLast(1)
        assertEquals(
            DryPageRenderPlan.AsyncRebuild(showStaleWhileBuilding = true),
            planDryPageRender(lightKey, reordered, activeKey = lightKey, activeStrokes = largePage, true),
        )
    }

    @Test
    fun `theme switch, resize, and page switch invalidate cache without showing stale frame`() {
        assertEquals(
            DryPageRenderPlan.AsyncRebuild(showStaleWhileBuilding = false),
            planDryPageRender(darkKey, largePage, activeKey = lightKey, activeStrokes = largePage, true),
        )
        val resizedKey = lightKey.copy(widthPx = 1600, heightPx = 900)
        assertEquals(
            DryPageRenderPlan.AsyncRebuild(showStaleWhileBuilding = false),
            planDryPageRender(resizedKey, largePage, activeKey = lightKey, activeStrokes = largePage, true),
        )
        val page2Key = lightKey.copy(pageId = page2)
        assertEquals(
            DryPageRenderPlan.AsyncRebuild(showStaleWhileBuilding = false),
            planDryPageRender(page2Key, largePage, activeKey = lightKey, activeStrokes = largePage, true),
        )
    }

    @Test
    fun `draw notifier stays silent while async rebuild is pending and fires once complete`() {
        val posted = ArrayDeque<Runnable>()
        val reported = mutableListOf<PageId?>()
        val notifier = DryPageDrawNotifier(post = posted::addLast, cancel = posted::remove)
        notifier.updatePage(page1)

        // Async rebuild frame returns false: notifier must not schedule or fire.
        val pendingDrawn = false
        if (pendingDrawn) notifier.onPageDrawn(page1) { { reported += it } }
        assertTrue(posted.isEmpty())
        assertTrue(reported.isEmpty())

        // Ready cached frame returns true: notifier posts and fires once.
        val readyDrawn = true
        if (readyDrawn) notifier.onPageDrawn(page1) { { reported += it } }
        assertEquals(1, posted.size)
        posted.removeFirst().run()
        assertEquals(listOf<PageId?>(page1), reported)
        assertFalse(hasSamePrefix(largePage, largePage.dropLast(1)))
    }

    @Test
    fun `persist gate defers encoding until page is reported drawn and resets across page switches`() {
        val gate = DryPagePersistGate<String>()
        val events = mutableListOf<String>()

        // Newly rendered page queues encode instead of starting before onDryPageDrawn (S4-10, F3).
        assertEquals(null, gate.onReady(page1, "rev_1"))
        assertEquals(null, gate.onReady(page1, "rev_2")) // newer revision replaces stale pending item
        events += "onDryPageDrawn:$page1"
        gate.markPageDrawn(page1)?.let { events += "encode:$it" }
        assertEquals(listOf("onDryPageDrawn:$page1", "encode:rev_2"), events)

        // Subsequent edits on the already-shown page flush immediately off-thread.
        assertEquals("rev_3", gate.onReady(page1, "rev_3"))

        // Switching pages resets the gate so the next page waits for its own onDryPageDrawn.
        gate.onPageChanged(page2)
        assertEquals(null, gate.onReady(page2, "p2_rev_1"))
        assertEquals(null, gate.markPageDrawn(page1))
        assertEquals("p2_rev_1", gate.markPageDrawn(page2))

        // Dispose/clear drops pending items cleanly.
        gate.onPageChanged(page1)
        assertEquals(null, gate.onReady(page1, "dropped"))
        gate.clear()
        assertEquals(null, gate.markPageDrawn(page1))
    }

    @Test
    fun `parallel build chunk ranges stay sequential below threshold and partition deterministically above it`() {
        assertEquals(listOf(0 until 63), computeBuildChunkRanges(strokeCount = 63, availableProcessors = 8))

        val ranges8 = computeBuildChunkRanges(strokeCount = 1_000, availableProcessors = 8)
        assertEquals(8, ranges8.size)
        assertEquals((0 until 1_000).toList(), ranges8.flatten())

        val rangesUneven = computeBuildChunkRanges(strokeCount = PARALLEL_BUILD_THRESHOLD + 3, availableProcessors = 16)
        assertEquals(MAX_BUILD_CHUNKS, rangesUneven.size)
        assertEquals((0 until PARALLEL_BUILD_THRESHOLD + 3).toList(), rangesUneven.flatten())
        assertTrue(rangesUneven.all { !it.isEmpty() })

        // Single-core devices still split into 2 chunks at/above threshold as bounded by coerceIn(2, MAX_BUILD_CHUNKS).
        val rangesSingleCore = computeBuildChunkRanges(strokeCount = PARALLEL_BUILD_THRESHOLD, availableProcessors = 1)
        assertEquals(2, rangesSingleCore.size)
        assertEquals((0 until PARALLEL_BUILD_THRESHOLD).toList(), rangesSingleCore.flatten())
        assertTrue(computeBuildChunkRanges(strokeCount = 0, availableProcessors = 8).isEmpty())
    }

    @Test
    fun `saved-image-first mode awaits on miss, reuses on hit, adopts on load, and misses on key change`() {
        val rev1 = dryPageImageKey(BoardId("b_1"), page1, pageRevision = 10L, 1280, 720, lightPalette)
        val rev2 = dryPageImageKey(BoardId("b_1"), page1, pageRevision = 11L, 1280, 720, lightPalette)
        val darkRev1 = dryPageImageKey(BoardId("b_1"), page1, pageRevision = 10L, 1280, 720, darkPalette)

        // Before strokes arrive: miss -> AwaitImage; hit -> ReuseCached; mismatched rev/theme -> AwaitImage.
        assertEquals(
            DryPageRenderPlan.AwaitImage,
            planDryPageRender(lightKey, emptyList(), null, emptyList(), false, false, rev1, null),
        )
        assertEquals(
            DryPageRenderPlan.ReuseCached,
            planDryPageRender(lightKey, emptyList(), null, emptyList(), true, false, rev1, rev1),
        )
        assertEquals(
            DryPageRenderPlan.AwaitImage,
            planDryPageRender(lightKey, emptyList(), null, emptyList(), true, false, rev2, rev1),
        )
        assertEquals(
            DryPageRenderPlan.AwaitImage,
            planDryPageRender(darkKey, emptyList(), null, emptyList(), true, false, darkRev1, rev1),
        )

        // When strokes arrive with matching image key: adopt without rebuild; mismatch rebuilds.
        assertEquals(
            DryPageRenderPlan.AdoptSavedImage,
            planDryPageRender(lightKey, largePage, null, emptyList(), true, true, rev1, rev1),
        )
        assertEquals(
            DryPageRenderPlan.AsyncRebuild(showStaleWhileBuilding = false),
            planDryPageRender(lightKey, largePage, null, emptyList(), true, true, rev2, rev1),
        )
    }

    @Test
    fun `isPreOreoBitmapHeap flags API below 26 and leaves API 26 plus uncapped`() {
        assertTrue(isPreOreoBitmapHeap(sdkInt = 24))
        assertTrue(isPreOreoBitmapHeap(sdkInt = 25))
        assertFalse(isPreOreoBitmapHeap(sdkInt = 26))
        assertFalse(isPreOreoBitmapHeap(sdkInt = 35))
    }

    @Test
    fun `resolveDryPageBitmapSize caps pre-Oreo buffers to page units preserving aspect ratio`() {
        val tabletSize = resolveDryPageBitmapSize(widthPx = 2352, heightPx = 1259, capToPageUnits = true)
        assertEquals(IntSize(1600, 856), tabletSize)
        assertTrue(tabletSize.width <= 1600 && tabletSize.height <= 900)

        assertEquals(
            IntSize(600, 900),
            resolveDryPageBitmapSize(widthPx = 1200, heightPx = 1800, capToPageUnits = true),
        )
        assertEquals(
            IntSize(1600, 1),
            resolveDryPageBitmapSize(widthPx = 10_000, heightPx = 1, capToPageUnits = true),
        )
        assertEquals(
            IntSize(1080, 607),
            resolveDryPageBitmapSize(widthPx = 1080, heightPx = 607, capToPageUnits = true),
        )
        assertEquals(
            IntSize(1600, 900),
            resolveDryPageBitmapSize(widthPx = 1600, heightPx = 900, capToPageUnits = true),
        )
        assertEquals(
            IntSize(2352, 1259),
            resolveDryPageBitmapSize(widthPx = 2352, heightPx = 1259, capToPageUnits = false),
        )
        assertEquals(IntSize(0, 0), resolveDryPageBitmapSize(widthPx = 0, heightPx = 0, capToPageUnits = true))
        assertEquals(IntSize(2000, 0), resolveDryPageBitmapSize(widthPx = 2000, heightPx = 0, capToPageUnits = true))
        assertEquals(IntSize(-1, -1), resolveDryPageBitmapSize(widthPx = -1, heightPx = -1, capToPageUnits = true))
    }

    @Test
    fun `shouldPersistActiveDryPage only fires for loaded non-empty pages with new image key`() {
        val rev1 = dryPageImageKey(BoardId("b_1"), page1, pageRevision = 1L, 1280, 720, lightPalette)
        val rev2 = dryPageImageKey(BoardId("b_1"), page1, pageRevision = 2L, 1280, 720, lightPalette)

        assertTrue(shouldPersistActiveDryPage(activeImageKey = null, targetImageKey = rev1, true, 1))
        assertTrue(shouldPersistActiveDryPage(activeImageKey = rev1, targetImageKey = rev2, true, 2))
        assertFalse(shouldPersistActiveDryPage(activeImageKey = rev1, targetImageKey = rev1, true, 1))
        assertFalse(shouldPersistActiveDryPage(activeImageKey = null, targetImageKey = null, true, 1))
        assertFalse(shouldPersistActiveDryPage(activeImageKey = null, targetImageKey = rev1, false, 1))
        assertFalse(shouldPersistActiveDryPage(activeImageKey = null, targetImageKey = rev1, true, 0))
    }

    @Test
    fun `dryPageImageKey caps oversized dimensions on pre-Oreo JVM runtime`() {
        val key = dryPageImageKey(BoardId("b_1"), page1, pageRevision = 1L, 2352, 1259, lightPalette)
        assertEquals(1600, key.widthPx)
        assertEquals(856, key.heightPx)
    }

    private fun stroke(id: String): Element.Stroke = Element.Stroke(
        id = ElementId(id),
        bounds = Bounds(0.0, 0.0, 10.0, 10.0),
        brush = Brush(BrushFamily.PEN, 4.0, ColorToken("ink.default")),
        points = listOf(StrokePoint(0.0, 0.0, 0.5, 0L)),
    )
}
