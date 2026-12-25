package com.chalkmate.core.ink.internal

import android.graphics.Bitmap
import android.graphics.RectF
import android.os.Build
import androidx.compose.ui.graphics.Canvas
import androidx.compose.ui.graphics.Paint
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.unit.IntSize
import androidx.ink.rendering.android.canvas.CanvasStrokeRenderer
import com.chalkmate.core.ink.api.InkSurfacePalette
import com.chalkmate.core.model.Element
import com.chalkmate.core.model.Page
import com.chalkmate.core.model.PageBackground
import com.chalkmate.core.model.PageId
import com.chalkmate.core.model.Viewport
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.isActive
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import kotlin.math.roundToInt
import android.graphics.Canvas as AndroidCanvas
import android.graphics.Matrix as AndroidMatrix
import android.graphics.Paint as AndroidPaint

/**
 * Returns `true` on Android 7.1 (API 25) and lower, where `Bitmap` pixel buffers live inside the
 * managed Java heap rather than the native heap introduced in Android 8.0 (API 26).
 */
internal fun isPreOreoBitmapHeap(sdkInt: Int = Build.VERSION.SDK_INT): Boolean = sdkInt < Build.VERSION_CODES.O

/**
 * Caps dry-page offscreen bitmap dimensions to `Page.WIDTH x Page.HEIGHT` (`1600 x 900`) on
 * pre-Oreo devices (`API < 26`) while preserving aspect ratio, keeping each `ARGB_8888` buffer
 * under ~5.76 MB on the managed Java heap. Returns `IntSize(widthPx, heightPx)` unchanged when
 * [capToPageUnits] is `false` or both axes already fit within `1600 x 900`.
 */
internal fun resolveDryPageBitmapSize(
    widthPx: Int,
    heightPx: Int,
    capToPageUnits: Boolean = isPreOreoBitmapHeap(),
): IntSize {
    val maxWidth = Page.WIDTH.toInt()
    val maxHeight = Page.HEIGHT.toInt()
    val shouldCap = capToPageUnits &&
        widthPx > 0 &&
        heightPx > 0 &&
        (widthPx > maxWidth || heightPx > maxHeight)
    return if (shouldCap) {
        val scale = minOf(Page.WIDTH / widthPx.toDouble(), Page.HEIGHT / heightPx.toDouble())
        IntSize(
            width = (widthPx * scale).roundToInt().coerceIn(1, maxWidth),
            height = (heightPx * scale).roundToInt().coerceIn(1, maxHeight),
        )
    } else {
        IntSize(widthPx, heightPx)
    }
}

/**
 * Maximum number of strokes built or incrementally appended on the main thread to preserve
 * flicker-free wet-to-dry handoff on small/empty pages while keeping large boards off-thread.
 */
internal const val MAX_SYNC_STROKES: Int = 4

internal data class DryPageCacheKey(
    val pageId: PageId,
    val widthPx: Int,
    val heightPx: Int,
    val palette: InkSurfacePalette,
    val background: PageBackground = PageBackground.PLAIN,
)

internal sealed interface DryPageRenderPlan {
    /** Surface has zero width or height; skip drawing and do not report drawn. */
    data object SkipEmptyBounds : DryPageRenderPlan

    /** Page has zero strokes; fill background directly and report drawn. */
    data object DrawEmptyPage : DryPageRenderPlan

    /** Active bitmap already matches key and strokes; blit directly and report drawn. */
    data object ReuseCached : DryPageRenderPlan

    /** Strokes are not loaded yet and no matching saved image is ready; fill background only. */
    data object AwaitImage : DryPageRenderPlan

    /** Active bitmap holds the exact saved image for the arrived strokes; adopt without rebuilding. */
    data object AdoptSavedImage : DryPageRenderPlan

    /** Active bitmap holds the exact prefix; draw `[fromIndex, target.size)` on main thread. */
    data class AppendRange(val fromIndex: Int) : DryPageRenderPlan

    /** Build a small page (`<= MAX_SYNC_STROKES`) synchronously for flicker-free first strokes. */
    data object SyncRebuild : DryPageRenderPlan

    /** Rebuild full page off-thread into the staging bitmap. */
    data class AsyncRebuild(val showStaleWhileBuilding: Boolean) : DryPageRenderPlan
}

@Suppress("LongParameterList")
internal fun planDryPageRender(
    targetKey: DryPageCacheKey,
    targetStrokes: List<Element.Stroke>,
    activeKey: DryPageCacheKey?,
    activeStrokes: List<Element.Stroke>,
    hasActiveBitmap: Boolean,
    strokesLoaded: Boolean = true,
    targetImageKey: DryPageImageKey? = null,
    activeImageKey: DryPageImageKey? = null,
): DryPageRenderPlan {
    val sameKey = hasActiveBitmap && activeKey == targetKey
    val sameImage = hasActiveBitmap && targetImageKey != null && activeImageKey == targetImageKey
    val appendedCount = targetStrokes.size - activeStrokes.size
    return when {
        targetKey.widthPx <= 0 || targetKey.heightPx <= 0 -> DryPageRenderPlan.SkipEmptyBounds
        !strokesLoaded -> if (sameImage) DryPageRenderPlan.ReuseCached else DryPageRenderPlan.AwaitImage
        else -> planLoadedDryPageRender(targetStrokes, activeKey, activeStrokes, sameKey, sameImage)
    }
}

private fun planLoadedDryPageRender(
    targetStrokes: List<Element.Stroke>,
    activeKey: DryPageCacheKey?,
    activeStrokes: List<Element.Stroke>,
    sameKey: Boolean,
    sameImage: Boolean,
): DryPageRenderPlan {
    val appendedCount = targetStrokes.size - activeStrokes.size
    return when {
        targetStrokes.isEmpty() -> DryPageRenderPlan.DrawEmptyPage

        sameKey && sameStrokeList(activeStrokes, targetStrokes) -> DryPageRenderPlan.ReuseCached

        sameImage && activeKey == null -> DryPageRenderPlan.AdoptSavedImage

        sameKey && appendedCount in 1..MAX_SYNC_STROKES && hasSamePrefix(activeStrokes, targetStrokes) ->
            DryPageRenderPlan.AppendRange(fromIndex = activeStrokes.size)

        targetStrokes.size <= MAX_SYNC_STROKES -> DryPageRenderPlan.SyncRebuild

        // Keep the previous bitmap on screen for same-key updates (e.g. erase/undo) to avoid flashing blank.
        else -> DryPageRenderPlan.AsyncRebuild(showStaleWhileBuilding = sameKey)
    }
}

internal fun sameStrokeList(a: List<Element.Stroke>, b: List<Element.Stroke>): Boolean = when {
    a === b -> true
    a.size != b.size -> false
    else -> a.indices.all { i -> strokeEqualsFast(a[i], b[i]) }
}

internal fun hasSamePrefix(prefix: List<Element.Stroke>, full: List<Element.Stroke>): Boolean =
    prefix.size <= full.size && prefix.indices.all { i -> strokeEqualsFast(prefix[i], full[i]) }

private fun strokeEqualsFast(a: Element.Stroke, b: Element.Stroke): Boolean = a === b || a == b

internal data class PendingDryPagePersist(val cache: DryPageDiskCache, val diskKey: String, val pageId: PageId)

/**
 * Holds a newly rendered dry-page PNG write until [markPageDrawn] reports that [pageId] is on
 * screen (`S4-10`, `F3`), ensuring PNG encoding never delays first open.
 *
 * Once a page has been reported drawn, later edits on that same page flush immediately off-thread.
 */
internal class DryPagePersistGate<T : Any> {
    private var activePageId: PageId? = null
    private var reportedDrawnPageId: PageId? = null
    private var pendingPageId: PageId? = null
    private var pendingItem: T? = null

    fun onPageChanged(pageId: PageId) {
        activePageId = pageId
        if (reportedDrawnPageId != pageId) {
            reportedDrawnPageId = null
        }
        if (pendingPageId != null && pendingPageId != pageId) {
            pendingPageId = null
            pendingItem = null
        }
    }

    /** Returns [item] to start encoding right away, or `null` if queued until [markPageDrawn]. */
    fun onReady(pageId: PageId, item: T?): T? {
        if (item == null) {
            if (pendingPageId == pageId) {
                pendingPageId = null
                pendingItem = null
            }
            return null
        }
        return if (reportedDrawnPageId == pageId) {
            pendingPageId = null
            pendingItem = null
            item
        } else {
            pendingPageId = pageId
            pendingItem = item
            null
        }
    }

    /** Marks [pageId] as reported drawn and returns any queued persist waiting for it. */
    fun markPageDrawn(pageId: PageId): T? {
        if (activePageId != null && activePageId != pageId) return null
        reportedDrawnPageId = pageId
        val ready = if (pendingPageId == pageId) pendingItem else null
        if (pendingPageId == pageId) {
            pendingPageId = null
            pendingItem = null
        }
        return ready
    }

    fun clear() {
        activePageId = null
        reportedDrawnPageId = null
        pendingPageId = null
        pendingItem = null
    }
}

/**
 * Double-buffered software [Bitmap] cache for dry strokes.
 *
 * `activeBitmap` is read and incrementally appended on the main thread only. `stagingBitmap` is
 * written solely inside [stagingMutex] on the background stroke-build dispatcher, then swapped
 * into `activeBitmap` back on the main thread so the two threads never touch the same bitmap.
 */
@Suppress("TooManyFunctions") // Owns active/staging bitmaps, saved-image loading, and deferred PNG persistence.
internal class DryPageBitmapCache(
    private val strokeCache: DryStrokeCache,
    private val diskCache: DryPageDiskCache? = null,
    private val diskWriteDispatcher: CoroutineDispatcher = Dispatchers.IO,
    private val persistStarter: (CoroutineScope, DryPageDiskCache, String, Bitmap) -> Unit = ::launchPersistAsync,
) {
    private val persistScope = CoroutineScope(SupervisorJob() + diskWriteDispatcher)
    private val persistGate = DryPagePersistGate<PendingDryPagePersist>()
    private val stagingMutex = Mutex()
    private val stagingSaveLayerPaint = Paint()
    private var stagingRenderer: CanvasStrokeRenderer? = null
    private val staging = StagingSlot()

    private var activeBitmap: Bitmap? = null
    var activeKey: DryPageCacheKey? = null
        private set
    var activeImageKey: DryPageImageKey? = null
        private set
    var activeStrokes: List<Element.Stroke> = emptyList()
        private set

    @Volatile
    private var disposed: Boolean = false

    fun plan(
        targetKey: DryPageCacheKey,
        targetStrokes: List<Element.Stroke>,
        strokesLoaded: Boolean = true,
        targetImageKey: DryPageImageKey? = null,
    ): DryPageRenderPlan = planDryPageRender(
        targetKey = targetKey,
        targetStrokes = targetStrokes,
        activeKey = activeKey,
        activeStrokes = activeStrokes,
        hasActiveBitmap = liveBitmapOrNull(activeBitmap) != null,
        strokesLoaded = strokesLoaded,
        targetImageKey = targetImageKey,
        activeImageKey = activeImageKey,
    )

    fun markEmpty(targetKey: DryPageCacheKey) {
        activeKey = targetKey
        activeImageKey = null
        activeStrokes = emptyList()
        persistGate.onReady(targetKey.pageId, null)
    }

    /** Resets deferred-persist state when the visible page changes (`S4-10`). */
    fun onPageChanged(pageId: PageId) {
        persistGate.onPageChanged(pageId)
    }

    /**
     * Marks [pageId] as reported drawn (`onDryPageDrawn`) and starts any queued PNG encode
     * off the main thread (`S4-10`, `F3`).
     */
    fun markPageReportedDrawn(pageId: PageId) {
        if (!disposed) {
            val pending = persistGate.markPageDrawn(pageId)
            val bitmap = liveBitmapOrNull(activeBitmap)
            if (pending != null && bitmap != null && activeKey?.pageId == pageId) {
                persistStarter(persistScope, pending.cache, pending.diskKey, bitmap)
            }
        }
    }

    /**
     * Queues async PNG persistence when `activeBitmap` already matches the rendered strokes for a
     * page whose [targetImageKey] arrived after `appendSync` or a `pageRevision == null` frame.
     */
    fun persistActiveIfNeeded(
        targetPageId: PageId,
        targetImageKey: DryPageImageKey?,
        strokesLoaded: Boolean,
        strokeCount: Int,
    ) {
        val activeDiskCache = diskCache
        val bitmap = liveBitmapOrNull(activeBitmap)
        val shouldPersist = !disposed &&
            activeDiskCache != null &&
            bitmap != null &&
            activeKey?.pageId == targetPageId &&
            shouldPersistActiveDryPage(
                activeImageKey = activeImageKey,
                targetImageKey = targetImageKey,
                strokesLoaded = strokesLoaded,
                strokeCount = strokeCount,
            )
        if (shouldPersist && targetImageKey != null) {
            activeImageKey = targetImageKey
            val pending = PendingDryPagePersist(activeDiskCache, computeRevisionImageKey(targetImageKey), targetPageId)
            persistGate.onReady(targetPageId, pending)?.let {
                persistStarter(persistScope, it.cache, it.diskKey, bitmap)
            }
        }
    }

    /** Adopts the currently displayed saved image as the active cache for [targetStrokes] without rebuilding. */
    fun adoptSavedImage(targetKey: DryPageCacheKey, imageKey: DryPageImageKey, targetStrokes: List<Element.Stroke>) {
        if (liveBitmapOrNull(activeBitmap) != null && activeImageKey == imageKey && activeKey == null) {
            activeKey = targetKey
            activeStrokes = targetStrokes
            persistGate.onReady(targetKey.pageId, null)
        }
    }

    /**
     * Loads a revision-keyed saved page image off the main thread without reading any strokes (`F5`).
     * Returns `true` when swapped into `activeBitmap` on the caller thread.
     */
    suspend fun loadSavedImage(imageKey: DryPageImageKey): Boolean {
        val activeDiskCache = diskCache
        val hasSameImage = liveBitmapOrNull(activeBitmap) != null && activeImageKey == imageKey
        val canLoad = activeDiskCache != null &&
            !disposed &&
            imageKey.widthPx > 0 &&
            imageKey.heightPx > 0 &&
            !hasSameImage
        val loaded = if (canLoad) {
            val diskKey = computeRevisionImageKey(imageKey)
            withContext(diskWriteDispatcher) {
                val decoded = activeDiskCache.load(diskKey, imageKey.widthPx, imageKey.heightPx)
                if (decoded != null && (disposed || !currentCoroutineContext().isActive)) {
                    decoded.recycleIfLive()
                    null
                } else {
                    decoded
                }
            }
        } else {
            null
        }
        return if (loaded != null && !disposed && currentCoroutineContext().isActive) {
            val previous = activeBitmap
            activeBitmap = loaded
            activeKey = null
            activeImageKey = imageKey
            activeStrokes = emptyList()
            persistGate.onReady(imageKey.pageId, null)
            if (previous !== loaded) previous?.recycleIfLive()
            true
        } else {
            loaded?.recycleIfLive()
            false
        }
    }

    fun blitActiveTo(nativeCanvas: AndroidCanvas, dstWidthPx: Int = 0, dstHeightPx: Int = 0): Boolean {
        val bitmap = liveBitmapOrNull(activeBitmap) ?: return false
        blitBitmapToCanvas(bitmap, nativeCanvas, dstWidthPx, dstHeightPx)
        return true
    }

    /**
     * Scales the visible [viewport] region from the zoom-1.0 bitmap onto [nativeCanvas] while a
     * sharp zoomed render is pending (`S4-08`, ADR 0010). Returns `false` if no fit bitmap exists.
     */
    @Suppress("LongParameterList")
    fun blitScaledRegionTo(
        nativeCanvas: AndroidCanvas,
        expectedPageId: PageId,
        expectedPalette: InkSurfacePalette,
        viewport: Viewport,
        dstWidthPx: Int,
        dstHeightPx: Int,
        expectedBackground: PageBackground = PageBackground.PLAIN,
    ): Boolean {
        val bitmap = liveBitmapOrNull(activeBitmap)
        val key = activeKey
        val matchesPage = (
            key == null &&
                activeImageKey?.pageId == expectedPageId &&
                activeImageKey?.background == expectedBackground
            ) || (
            key != null &&
                key.pageId == expectedPageId &&
                key.palette == expectedPalette &&
                key.background == expectedBackground
            )
        val hasSize = dstWidthPx > 0 && dstHeightPx > 0
        return if (bitmap != null && matchesPage && hasSize) {
            val bw = bitmap.width.toFloat()
            val bh = bitmap.height.toFloat()
            val src = RectF(
                (viewport.originX / Page.WIDTH * bw).toFloat(),
                (viewport.originY / Page.HEIGHT * bh).toFloat(),
                ((viewport.originX + viewport.visibleWidth) / Page.WIDTH * bw).toFloat(),
                ((viewport.originY + viewport.visibleHeight) / Page.HEIGHT * bh).toFloat(),
            )
            val dst = RectF(0f, 0f, dstWidthPx.toFloat(), dstHeightPx.toFloat())
            val matrix = AndroidMatrix().apply { setRectToRect(src, dst, AndroidMatrix.ScaleToFit.FILL) }
            nativeCanvas.drawBitmap(bitmap, matrix, FILTER_BITMAP_PAINT)
            true
        } else {
            false
        }
    }

    /** Appends `[fromIndex, strokes.size)` directly to `activeBitmap` on the main thread. */
    fun appendSync(
        targetKey: DryPageCacheKey,
        strokes: List<Element.Stroke>,
        fromIndex: Int,
        pageToCanvasMatrix: AndroidMatrix,
        renderer: CanvasStrokeRenderer,
        saveLayerPaint: Paint,
    ): Boolean {
        val bitmap = liveBitmapOrNull(activeBitmap) ?: return false
        val composeCanvas = Canvas(bitmap.asImageBitmap())
        drawStrokeRange(
            canvas = composeCanvas,
            palette = targetKey.palette,
            strokes = strokes,
            fromIndex = fromIndex,
            canvasWidth = targetKey.widthPx.toFloat(),
            canvasHeight = targetKey.heightPx.toFloat(),
            pageToCanvasMatrix = pageToCanvasMatrix,
            strokeCache = strokeCache,
            renderer = renderer,
            saveLayerPaint = saveLayerPaint,
        )
        activeKey = targetKey
        activeImageKey = null
        activeStrokes = strokes
        return true
    }

    /** Rebuilds a small page synchronously on the main thread into `activeBitmap`. */
    @Suppress("LongParameterList")
    fun rebuildSync(
        targetKey: DryPageCacheKey,
        strokes: List<Element.Stroke>,
        pageToCanvasMatrix: AndroidMatrix,
        renderer: CanvasStrokeRenderer,
        saveLayerPaint: Paint,
        persistImageKey: DryPageImageKey? = null,
    ) {
        val bitmap = obtainBitmap(activeBitmap, targetKey.widthPx, targetKey.heightPx)
        activeBitmap = bitmap
        drawPageBackground(
            canvas = AndroidCanvas(bitmap),
            background = targetKey.background,
            palette = targetKey.palette,
            widthPx = targetKey.widthPx,
            heightPx = targetKey.heightPx,
        )
        val composeCanvas = Canvas(bitmap.asImageBitmap())
        drawStrokeRange(
            canvas = composeCanvas,
            palette = targetKey.palette,
            strokes = strokes,
            fromIndex = 0,
            canvasWidth = targetKey.widthPx.toFloat(),
            canvasHeight = targetKey.heightPx.toFloat(),
            pageToCanvasMatrix = pageToCanvasMatrix,
            strokeCache = strokeCache,
            renderer = renderer,
            saveLayerPaint = saveLayerPaint,
        )
        activeKey = targetKey
        activeImageKey = persistImageKey
        activeStrokes = strokes
        val activeDiskCache = diskCache
        val canPersist = !disposed && activeDiskCache != null && persistImageKey != null && strokes.isNotEmpty()
        val pending = if (canPersist) {
            PendingDryPagePersist(activeDiskCache, computeRevisionImageKey(persistImageKey), targetKey.pageId)
        } else {
            null
        }
        persistGate.onReady(targetKey.pageId, pending)?.let {
            persistStarter(persistScope, it.cache, it.diskKey, bitmap)
        }
    }

    /**
     * Builds missing `InkStroke` meshes and rasterizes [strokes] onto `stagingBitmap` off the main
     * thread. Returns `true` when the complete staging bitmap is ready for [commitStaging].
     */
    suspend fun rebuildOffThread(
        targetKey: DryPageCacheKey,
        strokes: List<Element.Stroke>,
        pageToCanvasMatrix: AndroidMatrix,
        imageKey: DryPageImageKey? = null,
        allowFingerprintCache: Boolean = true,
    ): Boolean = stagingMutex.withLock {
        if (disposed || targetKey.widthPx <= 0 || targetKey.heightPx <= 0) {
            staging.recycleIfDisposed(disposed)
            return@withLock false
        }
        val (activeDiskCache, diskKey) = resolveDiskCacheLookup(
            diskCache = diskCache,
            targetKey = targetKey,
            strokes = strokes,
            imageKey = imageKey,
            allowFingerprintCache = allowFingerprintCache,
        )
        val cached = activeDiskCache?.let {
            withContext(diskWriteDispatcher) {
                it.load(checkNotNull(diskKey), targetKey.widthPx, targetKey.heightPx)
            }
        }
        when {
            disposed -> {
                cached?.recycleIfLive()
                staging.recycleIfDisposed(disposed)
                false
            }

            cached != null -> {
                if (staging.bitmap !== cached) staging.bitmap?.recycleIfLive()
                staging.bitmap = cached
                staging.key = targetKey
                staging.imageKey = imageKey
                staging.strokes = strokes
                staging.pendingPersist = null
                true
            }

            else -> renderStagingLocked(targetKey, strokes, pageToCanvasMatrix, activeDiskCache, diskKey, imageKey)
        }
    }

    @Suppress("LongParameterList")
    private suspend fun renderStagingLocked(
        targetKey: DryPageCacheKey,
        strokes: List<Element.Stroke>,
        pageToCanvasMatrix: AndroidMatrix,
        activeDiskCache: DryPageDiskCache?,
        diskKey: String?,
        imageKey: DryPageImageKey?,
    ): Boolean {
        val bitmap = obtainBitmap(staging.bitmap, targetKey.widthPx, targetKey.heightPx)
        staging.bitmap = bitmap
        staging.key = null
        staging.imageKey = null
        staging.strokes = emptyList()
        staging.pendingPersist = null
        drawPageBackground(
            canvas = AndroidCanvas(bitmap),
            background = targetKey.background,
            palette = targetKey.palette,
            widthPx = targetKey.widthPx,
            heightPx = targetKey.heightPx,
        )

        val renderer = stagingRenderer ?: CanvasStrokeRenderer.create().also { stagingRenderer = it }
        val composeCanvas = Canvas(bitmap.asImageBitmap())
        val newlyBuilt = ArrayList<BuiltDryStroke>()
        try {
            buildAndRasterizeStrokes(
                composeCanvas = composeCanvas,
                targetKey = targetKey,
                strokes = strokes,
                strokeCache = strokeCache,
                newlyBuilt = newlyBuilt,
                pageToCanvasMatrix = pageToCanvasMatrix,
                renderer = renderer,
                saveLayerPaint = stagingSaveLayerPaint,
            )
            currentCoroutineContext().ensureActive()
            staging.key = targetKey
            staging.imageKey = imageKey
            staging.strokes = strokes
            staging.pendingPersist = if (!disposed && activeDiskCache != null && diskKey != null) {
                PendingDryPagePersist(activeDiskCache, diskKey, targetKey.pageId)
            } else {
                null
            }
            return true
        } finally {
            strokeCache.seedAll(newlyBuilt)
            staging.recycleIfDisposed(disposed)
        }
    }

    /** Swaps the finished staging bitmap into `activeBitmap` on the main thread. */
    fun commitStaging(
        expectedKey: DryPageCacheKey,
        expectedStrokes: List<Element.Stroke>,
        expectedImageKey: DryPageImageKey? = null,
    ): Boolean {
        val ready = if (disposed) null else liveBitmapOrNull(staging.bitmap)
        val matches = ready != null &&
            staging.key == expectedKey &&
            staging.imageKey == expectedImageKey &&
            sameStrokeList(staging.strokes, expectedStrokes)
        return if (matches) {
            val previousActive = activeBitmap
            val pending = staging.pendingPersist
            activeBitmap = ready
            activeKey = expectedKey
            activeImageKey = staging.imageKey
            activeStrokes = expectedStrokes
            if (isPreOreoBitmapHeap()) {
                if (previousActive !== ready) previousActive?.recycleIfLive()
                staging.bitmap = null
            } else {
                staging.bitmap = previousActive
            }
            staging.key = null
            staging.imageKey = null
            staging.strokes = emptyList()
            staging.pendingPersist = null
            persistGate.onReady(expectedKey.pageId, pending)?.let {
                persistStarter(persistScope, it.cache, it.diskKey, ready)
            }
            true
        } else {
            false
        }
    }

    fun dispose() {
        disposed = true
        persistGate.clear()
        persistScope.cancel()
        activeBitmap?.let { if (!it.isRecycled) it.recycle() }
        activeBitmap = null
        activeKey = null
        activeImageKey = null
        activeStrokes = emptyList()
        if (stagingMutex.tryLock()) {
            try {
                staging.recycleIfDisposed(disposed)
            } finally {
                stagingMutex.unlock()
            }
        }
    }
}

private class StagingSlot {
    var bitmap: Bitmap? = null
    var key: DryPageCacheKey? = null
    var imageKey: DryPageImageKey? = null
    var strokes: List<Element.Stroke> = emptyList()
    var pendingPersist: PendingDryPagePersist? = null

    fun recycleIfDisposed(disposed: Boolean) {
        if (disposed) {
            bitmap?.recycleIfLive()
            bitmap = null
            key = null
            imageKey = null
            strokes = emptyList()
            pendingPersist = null
        }
    }
}

/** Runs [DryPageBitmapCache.rebuildOffThread] on [dispatcher] and commits, or adopts a matching saved image. */
@Suppress("LongParameterList")
internal suspend fun DryPageBitmapCache.rebuildIfNeeded(
    targetKey: DryPageCacheKey,
    strokes: List<Element.Stroke>,
    pageToCanvasMatrix: AndroidMatrix,
    dispatcher: CoroutineDispatcher,
    imageKey: DryPageImageKey? = null,
    allowFingerprintCache: Boolean = true,
): Boolean = when (plan(targetKey, strokes, strokesLoaded = true, targetImageKey = imageKey)) {
    is DryPageRenderPlan.AdoptSavedImage -> {
        if (imageKey != null) adoptSavedImage(targetKey, imageKey, strokes)
        false
    }

    is DryPageRenderPlan.AsyncRebuild -> {
        val ready = withContext(dispatcher) {
            rebuildOffThread(targetKey, strokes, pageToCanvasMatrix, imageKey, allowFingerprintCache)
        }
        ready && commitStaging(targetKey, strokes, imageKey)
    }

    else -> false
}

internal val FILTER_BITMAP_PAINT: AndroidPaint = AndroidPaint(AndroidPaint.FILTER_BITMAP_FLAG)

private fun liveBitmapOrNull(bitmap: Bitmap?): Bitmap? = bitmap?.takeUnless { it.isRecycled }

private fun Bitmap.recycleIfLive() {
    if (!isRecycled) recycle()
}

private fun obtainBitmap(existing: Bitmap?, widthPx: Int, heightPx: Int): Bitmap {
    val reusable = liveBitmapOrNull(existing)
    return if (reusable != null && reusable.width == widthPx && reusable.height == heightPx) {
        reusable
    } else {
        reusable?.recycle()
        Bitmap.createBitmap(widthPx, heightPx, Bitmap.Config.ARGB_8888)
    }
}
