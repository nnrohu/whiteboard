package com.chalkmate.core.ink.internal

import android.graphics.Bitmap
import androidx.compose.ui.graphics.Canvas
import androidx.compose.ui.graphics.Paint
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.unit.IntSize
import androidx.ink.rendering.android.canvas.CanvasStrokeRenderer
import com.chalkmate.core.ink.api.InkSurfacePalette
import com.chalkmate.core.model.Element
import com.chalkmate.core.model.Page
import com.chalkmate.core.model.PageId
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import android.graphics.Canvas as AndroidCanvas
import android.graphics.Matrix as AndroidMatrix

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
)

internal sealed interface DryPageRenderPlan {
    /** Surface has zero width or height; skip drawing and do not report drawn. */
    data object SkipEmptyBounds : DryPageRenderPlan

    /** Page has zero strokes; fill background directly and report drawn. */
    data object DrawEmptyPage : DryPageRenderPlan

    /** Active bitmap already matches key and strokes; blit directly and report drawn. */
    data object ReuseCached : DryPageRenderPlan

    /** Active bitmap holds the exact prefix; draw `[fromIndex, target.size)` on main thread. */
    data class AppendRange(val fromIndex: Int) : DryPageRenderPlan

    /** Build a small page (`<= MAX_SYNC_STROKES`) synchronously for flicker-free first strokes. */
    data object SyncRebuild : DryPageRenderPlan

    /** Rebuild full page off-thread into the staging bitmap. */
    data class AsyncRebuild(val showStaleWhileBuilding: Boolean) : DryPageRenderPlan
}

internal fun planDryPageRender(
    targetKey: DryPageCacheKey,
    targetStrokes: List<Element.Stroke>,
    activeKey: DryPageCacheKey?,
    activeStrokes: List<Element.Stroke>,
    hasActiveBitmap: Boolean,
): DryPageRenderPlan {
    val sameKey = hasActiveBitmap && activeKey == targetKey
    val appendedCount = targetStrokes.size - activeStrokes.size
    return when {
        targetKey.widthPx <= 0 || targetKey.heightPx <= 0 -> DryPageRenderPlan.SkipEmptyBounds

        targetStrokes.isEmpty() -> DryPageRenderPlan.DrawEmptyPage

        sameKey && sameStrokeList(activeStrokes, targetStrokes) -> DryPageRenderPlan.ReuseCached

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

/**
 * Double-buffered software [Bitmap] cache for dry strokes.
 *
 * `activeBitmap` is read and incrementally appended on the main thread only. `stagingBitmap` is
 * written solely inside [stagingMutex] on the background stroke-build dispatcher, then swapped
 * into `activeBitmap` back on the main thread so the two threads never touch the same bitmap.
 */
internal class DryPageBitmapCache(
    private val strokeCache: DryStrokeCache,
    private val diskCache: DryPageDiskCache? = null,
    private val diskWriteDispatcher: CoroutineDispatcher = Dispatchers.IO,
) {
    private val persistScope = CoroutineScope(SupervisorJob() + diskWriteDispatcher)
    private val stagingMutex = Mutex()
    private val stagingSaveLayerPaint = Paint()
    private var stagingRenderer: CanvasStrokeRenderer? = null
    private var stagingBitmap: Bitmap? = null
    private var stagingKey: DryPageCacheKey? = null
    private var stagingStrokes: List<Element.Stroke> = emptyList()

    private var activeBitmap: Bitmap? = null
    var activeKey: DryPageCacheKey? = null
        private set
    var activeStrokes: List<Element.Stroke> = emptyList()
        private set

    @Volatile
    private var disposed: Boolean = false

    fun plan(targetKey: DryPageCacheKey, targetStrokes: List<Element.Stroke>): DryPageRenderPlan = planDryPageRender(
        targetKey = targetKey,
        targetStrokes = targetStrokes,
        activeKey = activeKey,
        activeStrokes = activeStrokes,
        hasActiveBitmap = activeBitmap != null && !activeBitmap!!.isRecycled,
    )

    fun markEmpty(targetKey: DryPageCacheKey) {
        activeKey = targetKey
        activeStrokes = emptyList()
    }

    fun blitActiveTo(nativeCanvas: AndroidCanvas): Boolean {
        val bitmap = liveBitmapOrNull(activeBitmap) ?: return false
        nativeCanvas.drawBitmap(bitmap, 0f, 0f, null)
        return true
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
        activeStrokes = strokes
        return true
    }

    /** Rebuilds a small page synchronously on the main thread into `activeBitmap`. */
    fun rebuildSync(
        targetKey: DryPageCacheKey,
        strokes: List<Element.Stroke>,
        pageToCanvasMatrix: AndroidMatrix,
        renderer: CanvasStrokeRenderer,
        saveLayerPaint: Paint,
    ) {
        val bitmap = obtainBitmap(activeBitmap, targetKey.widthPx, targetKey.heightPx)
        activeBitmap = bitmap
        bitmap.eraseColor(targetKey.palette.pageColor.toArgb())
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
        activeStrokes = strokes
    }

    /**
     * Builds missing `InkStroke` meshes and rasterizes [strokes] onto `stagingBitmap` off the main
     * thread. Returns `true` when the complete staging bitmap is ready for [commitStaging].
     */
    suspend fun rebuildOffThread(
        targetKey: DryPageCacheKey,
        strokes: List<Element.Stroke>,
        pageToCanvasMatrix: AndroidMatrix,
    ): Boolean = stagingMutex.withLock {
        if (disposed || targetKey.widthPx <= 0 || targetKey.heightPx <= 0) {
            recycleStagingIfDisposedLocked()
            return@withLock false
        }
        val activeDiskCache = diskCache?.takeIf { strokes.size >= DISK_CACHE_MIN_STROKES }
        val fingerprint = activeDiskCache?.let { computeDryPageFingerprint(targetKey, strokes) }
        val cached = activeDiskCache?.let {
            withContext(diskWriteDispatcher) {
                it.load(checkNotNull(fingerprint), targetKey.widthPx, targetKey.heightPx)
            }
        }
        when {
            disposed -> {
                cached?.recycleIfLive()
                recycleStagingIfDisposedLocked()
                false
            }

            cached != null -> {
                if (stagingBitmap !== cached) stagingBitmap?.recycleIfLive()
                stagingBitmap = cached
                stagingKey = targetKey
                stagingStrokes = strokes
                true
            }

            else -> renderStagingLocked(targetKey, strokes, pageToCanvasMatrix, activeDiskCache, fingerprint)
        }
    }

    private suspend fun renderStagingLocked(
        targetKey: DryPageCacheKey,
        strokes: List<Element.Stroke>,
        pageToCanvasMatrix: AndroidMatrix,
        activeDiskCache: DryPageDiskCache?,
        fingerprint: String?,
    ): Boolean {
        val bitmap = obtainBitmap(stagingBitmap, targetKey.widthPx, targetKey.heightPx)
        stagingBitmap = bitmap
        stagingKey = null
        stagingStrokes = emptyList()
        bitmap.eraseColor(targetKey.palette.pageColor.toArgb())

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
            stagingKey = targetKey
            stagingStrokes = strokes
            if (!disposed && activeDiskCache != null && fingerprint != null) {
                launchPersistAsync(persistScope, activeDiskCache, fingerprint, bitmap)
            }
            return true
        } finally {
            strokeCache.seedAll(newlyBuilt)
            recycleStagingIfDisposedLocked()
        }
    }

    /** Runs [rebuildOffThread] on [dispatcher] and swaps into `activeBitmap` when an async rebuild is planned. */
    suspend fun rebuildIfNeeded(
        targetKey: DryPageCacheKey,
        strokes: List<Element.Stroke>,
        pageToCanvasMatrix: AndroidMatrix,
        dispatcher: CoroutineDispatcher,
    ): Boolean = if (plan(targetKey, strokes) is DryPageRenderPlan.AsyncRebuild) {
        val ready = withContext(dispatcher) { rebuildOffThread(targetKey, strokes, pageToCanvasMatrix) }
        ready && commitStaging(targetKey, strokes)
    } else {
        false
    }

    /** Swaps the finished staging bitmap into `activeBitmap` on the main thread. */
    fun commitStaging(expectedKey: DryPageCacheKey, expectedStrokes: List<Element.Stroke>): Boolean {
        val ready = if (disposed) null else liveBitmapOrNull(stagingBitmap)
        return if (ready != null && stagingKey == expectedKey && sameStrokeList(stagingStrokes, expectedStrokes)) {
            val previousActive = activeBitmap
            activeBitmap = ready
            activeKey = expectedKey
            activeStrokes = expectedStrokes
            stagingBitmap = previousActive
            stagingKey = null
            stagingStrokes = emptyList()
            true
        } else {
            false
        }
    }

    fun dispose() {
        disposed = true
        persistScope.cancel()
        activeBitmap?.let { if (!it.isRecycled) it.recycle() }
        activeBitmap = null
        activeKey = null
        activeStrokes = emptyList()
        if (stagingMutex.tryLock()) {
            try {
                recycleStagingIfDisposedLocked()
            } finally {
                stagingMutex.unlock()
            }
        }
    }

    private fun recycleStagingIfDisposedLocked() {
        if (disposed) {
            stagingBitmap?.let { if (!it.isRecycled) it.recycle() }
            stagingBitmap = null
            stagingKey = null
            stagingStrokes = emptyList()
        }
    }
}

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

@Suppress("LongParameterList")
internal fun drawCachedDryPage(
    cache: DryPageBitmapCache,
    renderer: CanvasStrokeRenderer,
    saveLayerPaint: Paint,
    key: DryPageCacheKey,
    visibleStrokes: List<Element.Stroke>,
    pageToCanvasMatrix: AndroidMatrix,
    nativeCanvas: AndroidCanvas,
    fillBackground: () -> Unit,
): Boolean = when (val plan = cache.plan(key, visibleStrokes)) {
    DryPageRenderPlan.SkipEmptyBounds -> {
        fillBackground()
        false
    }

    DryPageRenderPlan.DrawEmptyPage -> {
        cache.markEmpty(key)
        fillBackground()
        true
    }

    DryPageRenderPlan.ReuseCached -> cache.blitActiveTo(nativeCanvas)

    is DryPageRenderPlan.AppendRange -> {
        val appended = cache.appendSync(
            key,
            visibleStrokes,
            plan.fromIndex,
            pageToCanvasMatrix,
            renderer,
            saveLayerPaint,
        )
        appended && cache.blitActiveTo(nativeCanvas)
    }

    DryPageRenderPlan.SyncRebuild -> {
        cache.rebuildSync(key, visibleStrokes, pageToCanvasMatrix, renderer, saveLayerPaint)
        cache.blitActiveTo(nativeCanvas)
    }

    is DryPageRenderPlan.AsyncRebuild -> {
        if (!plan.showStaleWhileBuilding || !cache.blitActiveTo(nativeCanvas)) fillBackground()
        false
    }
}

internal fun resolveDrawMatrix(
    cachedSize: IntSize,
    drawWidth: Int,
    drawHeight: Int,
    cachedMatrix: AndroidMatrix,
): AndroidMatrix = if (cachedSize.width == drawWidth && cachedSize.height == drawHeight) {
    cachedMatrix
} else {
    buildPageToCanvasAndroidMatrix(IntSize(drawWidth, drawHeight))
}

internal fun buildPageToCanvasAndroidMatrix(canvasSize: IntSize): AndroidMatrix = AndroidMatrix().apply {
    if (canvasSize.width > 0 && canvasSize.height > 0) {
        setScale(
            canvasSize.width.toFloat() / Page.WIDTH.toFloat(),
            canvasSize.height.toFloat() / Page.HEIGHT.toFloat(),
        )
    }
}
