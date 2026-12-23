package com.chalkmate.core.ink.internal

import android.graphics.Bitmap
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.MutableIntState
import androidx.compose.runtime.MutableState
import androidx.compose.runtime.State
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.graphics.Canvas
import androidx.compose.ui.graphics.Matrix
import androidx.compose.ui.graphics.Paint
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.unit.IntSize
import androidx.ink.rendering.android.canvas.CanvasStrokeRenderer
import com.chalkmate.core.ink.api.InkSurfacePalette
import com.chalkmate.core.ink.api.InkSurfaceStateHolder
import com.chalkmate.core.model.Element
import com.chalkmate.core.model.Page
import com.chalkmate.core.model.PageBackground
import com.chalkmate.core.model.PageId
import com.chalkmate.core.model.Viewport
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import android.graphics.Canvas as AndroidCanvas
import android.graphics.Matrix as AndroidMatrix

/**
 * Builds the Compose [Matrix] mapping screen pixels inside [canvasSize] to 1600 x 900 page units
 * through [viewport] (`InProgressStrokes.pointerEventToWorldTransform`, ADR 0010).
 */
internal fun buildPointerToPageMatrix(canvasSize: IntSize, viewport: Viewport = Viewport.FIT): Matrix = Matrix().apply {
    if (canvasSize.width > 0 && canvasSize.height > 0) {
        val invScaleX = (Page.WIDTH / canvasSize.width.toDouble() / viewport.zoom).toFloat()
        val invScaleY = (Page.HEIGHT / canvasSize.height.toDouble() / viewport.zoom).toFloat()
        translate(x = viewport.originX.toFloat(), y = viewport.originY.toFloat())
        scale(x = invScaleX, y = invScaleY)
    }
}

/**
 * Builds the Android [AndroidMatrix] mapping 1600 x 900 page units to screen pixels inside
 * [canvasSize] through [viewport] (exact inverse of [buildPointerToPageMatrix], ADR 0010).
 */
internal fun buildViewportPageToCanvasMatrix(canvasSize: IntSize, viewport: Viewport): AndroidMatrix =
    AndroidMatrix().apply {
        if (canvasSize.width > 0 && canvasSize.height > 0) {
            val scaleX = (canvasSize.width.toDouble() / Page.WIDTH * viewport.zoom).toFloat()
            val scaleY = (canvasSize.height.toDouble() / Page.HEIGHT * viewport.zoom).toFloat()
            setTranslate(-viewport.originX.toFloat(), -viewport.originY.toFloat())
            postScale(scaleX, scaleY)
        }
    }

internal data class ZoomedPageCacheKey(
    val pageId: PageId,
    val widthPx: Int,
    val heightPx: Int,
    val palette: InkSurfacePalette,
    val viewport: Viewport,
    val background: PageBackground = PageBackground.PLAIN,
)

/**
 * In-memory-only double-buffered bitmap cache for zoomed dry pages (`zoom > 1.0`, `S4-08`,
 * ADR 0010). Never reads or writes `cacheDir/dry_pages/`.
 */
internal class ZoomedDryPageCache(private val strokeCache: DryStrokeCache) {
    private val stagingMutex = Mutex()
    private val stagingSaveLayerPaint = Paint()
    private var stagingRenderer: CanvasStrokeRenderer? = null

    private var activeBitmap: Bitmap? = null
    private var activeKey: ZoomedPageCacheKey? = null
    private var activeStrokes: List<Element.Stroke> = emptyList()

    private var stagingBitmap: Bitmap? = null
    private var stagingKey: ZoomedPageCacheKey? = null
    private var stagingStrokes: List<Element.Stroke> = emptyList()

    @Volatile
    private var disposed: Boolean = false

    fun hasExact(key: ZoomedPageCacheKey, strokes: List<Element.Stroke>): Boolean =
        liveBitmap(activeBitmap) != null && activeKey == key && sameStrokeList(activeStrokes, strokes)

    fun canAppend(key: ZoomedPageCacheKey, strokes: List<Element.Stroke>): Int? {
        val appendedCount = strokes.size - activeStrokes.size
        val eligible = liveBitmap(activeBitmap) != null &&
            activeKey == key &&
            appendedCount in 1..MAX_SYNC_STROKES &&
            hasSamePrefix(activeStrokes, strokes)
        return if (eligible) activeStrokes.size else null
    }

    fun blitActiveTo(nativeCanvas: AndroidCanvas, dstWidthPx: Int = 0, dstHeightPx: Int = 0): Boolean {
        val bitmap = liveBitmap(activeBitmap) ?: return false
        blitBitmapToCanvas(bitmap, nativeCanvas, dstWidthPx, dstHeightPx)
        return true
    }

    fun appendSync(
        key: ZoomedPageCacheKey,
        strokes: List<Element.Stroke>,
        fromIndex: Int,
        matrix: AndroidMatrix,
        renderer: CanvasStrokeRenderer,
        saveLayerPaint: Paint,
    ): Boolean {
        val bitmap = liveBitmap(activeBitmap) ?: return false
        drawStrokeRange(
            canvas = Canvas(bitmap.asImageBitmap()),
            palette = key.palette,
            strokes = strokes,
            fromIndex = fromIndex,
            canvasWidth = key.widthPx.toFloat(),
            canvasHeight = key.heightPx.toFloat(),
            pageToCanvasMatrix = matrix,
            strokeCache = strokeCache,
            renderer = renderer,
            saveLayerPaint = saveLayerPaint,
        )
        activeKey = key
        activeStrokes = strokes
        return true
    }

    fun rebuildSync(
        key: ZoomedPageCacheKey,
        strokes: List<Element.Stroke>,
        matrix: AndroidMatrix,
        renderer: CanvasStrokeRenderer,
        saveLayerPaint: Paint,
    ) {
        val bitmap = obtainZoomBitmap(activeBitmap, key.widthPx, key.heightPx)
        activeBitmap = bitmap
        drawPageBackground(
            canvas = AndroidCanvas(bitmap),
            background = key.background,
            palette = key.palette,
            widthPx = key.widthPx,
            heightPx = key.heightPx,
            viewport = key.viewport,
        )
        drawStrokeRange(
            canvas = Canvas(bitmap.asImageBitmap()),
            palette = key.palette,
            strokes = strokes,
            fromIndex = 0,
            canvasWidth = key.widthPx.toFloat(),
            canvasHeight = key.heightPx.toFloat(),
            pageToCanvasMatrix = matrix,
            strokeCache = strokeCache,
            renderer = renderer,
            saveLayerPaint = saveLayerPaint,
        )
        activeKey = key
        activeStrokes = strokes
    }

    suspend fun rebuildOffThread(
        key: ZoomedPageCacheKey,
        strokes: List<Element.Stroke>,
        matrix: AndroidMatrix,
    ): Boolean = stagingMutex.withLock {
        if (disposed || key.widthPx <= 0 || key.heightPx <= 0) {
            recycleStagingIfDisposed()
            return@withLock false
        }
        val bitmap = obtainZoomBitmap(stagingBitmap, key.widthPx, key.heightPx)
        stagingBitmap = bitmap
        stagingKey = null
        stagingStrokes = emptyList()
        drawPageBackground(
            canvas = AndroidCanvas(bitmap),
            background = key.background,
            palette = key.palette,
            widthPx = key.widthPx,
            heightPx = key.heightPx,
            viewport = key.viewport,
        )

        val renderer = stagingRenderer ?: CanvasStrokeRenderer.create().also { stagingRenderer = it }
        val newlyBuilt = ArrayList<BuiltDryStroke>()
        try {
            buildAndRasterizeStrokes(
                composeCanvas = Canvas(bitmap.asImageBitmap()),
                targetKey = DryPageCacheKey(key.pageId, key.widthPx, key.heightPx, key.palette, key.background),
                strokes = strokes,
                strokeCache = strokeCache,
                newlyBuilt = newlyBuilt,
                pageToCanvasMatrix = matrix,
                renderer = renderer,
                saveLayerPaint = stagingSaveLayerPaint,
                cullOffscreen = true,
            )
            currentCoroutineContext().ensureActive()
            stagingKey = key
            stagingStrokes = strokes
            true
        } finally {
            strokeCache.seedAll(newlyBuilt)
            recycleStagingIfDisposed()
        }
    }

    fun commitStaging(key: ZoomedPageCacheKey, strokes: List<Element.Stroke>): Boolean {
        val ready = if (disposed) null else liveBitmap(stagingBitmap)
        val matches = ready != null && stagingKey == key && sameStrokeList(stagingStrokes, strokes)
        if (!matches) return false
        val previous = activeBitmap
        activeBitmap = ready
        activeKey = key
        activeStrokes = strokes
        if (isPreOreoBitmapHeap()) {
            if (previous !== ready) previous?.let { if (!it.isRecycled) it.recycle() }
            stagingBitmap = null
        } else {
            stagingBitmap = previous
        }
        stagingKey = null
        stagingStrokes = emptyList()
        return true
    }

    fun dispose() {
        disposed = true
        activeBitmap?.let { if (!it.isRecycled) it.recycle() }
        activeBitmap = null
        activeKey = null
        activeStrokes = emptyList()
        if (stagingMutex.tryLock()) {
            try {
                recycleStagingIfDisposed()
            } finally {
                stagingMutex.unlock()
            }
        }
    }

    private fun recycleStagingIfDisposed() {
        if (disposed) {
            stagingBitmap?.let { if (!it.isRecycled) it.recycle() }
            stagingBitmap = null
            stagingKey = null
            stagingStrokes = emptyList()
        }
    }
}

private data class ZoomSyncInput(
    val isGestureActive: Boolean,
    val viewport: Viewport,
    val strokes: List<Element.Stroke>,
)

@Suppress("LongParameterList")
@Composable
internal fun SyncZoomedDryPageLayer(
    cache: ZoomedDryPageCache,
    pageId: PageId,
    canvasSize: IntSize,
    palette: InkSurfacePalette,
    viewport: Viewport,
    gestureViewportState: State<Viewport?>,
    isGestureActiveState: State<Boolean>,
    visibleStrokes: List<Element.Stroke>,
    strokesLoaded: Boolean,
    strokeBuildDispatcher: CoroutineDispatcher,
    layerRevision: MutableIntState,
    pageBackground: PageBackground = PageBackground.PLAIN,
) {
    val latestViewport = rememberUpdatedState(viewport)
    val latestStrokes = rememberUpdatedState(visibleStrokes)
    LaunchedEffect(
        cache,
        pageId,
        canvasSize,
        palette,
        pageBackground,
        gestureViewportState,
        isGestureActiveState,
        strokesLoaded,
        strokeBuildDispatcher,
    ) {
        if (!strokesLoaded || canvasSize.width <= 0 || canvasSize.height <= 0) return@LaunchedEffect
        snapshotFlow {
            ZoomSyncInput(
                isGestureActive = isGestureActiveState.value,
                viewport = gestureViewportState.value ?: latestViewport.value,
                strokes = latestStrokes.value,
            )
        }.collectLatest { input ->
            if (input.isGestureActive || input.viewport.isFit || input.strokes.size <= MAX_SYNC_STROKES) {
                return@collectLatest
            }
            val bitmapSize = resolveDryPageBitmapSize(canvasSize.width, canvasSize.height)
            val key = ZoomedPageCacheKey(
                pageId,
                bitmapSize.width,
                bitmapSize.height,
                palette,
                input.viewport,
                pageBackground,
            )
            if (cache.hasExact(key, input.strokes)) return@collectLatest
            val matrix = buildViewportPageToCanvasMatrix(bitmapSize, input.viewport)
            val ready = withContext(strokeBuildDispatcher) { cache.rebuildOffThread(key, input.strokes, matrix) }
            if (ready && cache.commitStaging(key, input.strokes)) {
                layerRevision.intValue++
            }
        }
    }
}

@Suppress("LongParameterList")
internal fun drawActivePageFrame(
    holder: InkSurfaceStateHolder,
    pageId: PageId,
    widthPx: Int,
    heightPx: Int,
    palette: InkSurfacePalette,
    visibleStrokes: List<Element.Stroke>,
    canvasSize: IntSize,
    pageToCanvasMatrix: AndroidMatrix,
    strokesLoaded: Boolean,
    diskImageKey: DryPageImageKey?,
    viewport: Viewport,
    nativeCanvas: AndroidCanvas,
    pageBackground: PageBackground = PageBackground.PLAIN,
    fillBackground: () -> Unit,
): Boolean = if (viewport.isFit) {
    drawDryPageFrame(
        cache = holder.pageBitmapCache,
        renderer = holder.renderer,
        saveLayerPaint = holder.saveLayerPaint,
        pageId = pageId,
        widthPx = widthPx,
        heightPx = heightPx,
        palette = palette,
        visibleStrokes = visibleStrokes,
        canvasSize = canvasSize,
        pageToCanvasMatrix = pageToCanvasMatrix,
        strokesLoaded = strokesLoaded,
        diskImageKey = diskImageKey,
        nativeCanvas = nativeCanvas,
        pageBackground = pageBackground,
        fillBackground = fillBackground,
    )
} else {
    drawZoomedDryPageFrame(
        zoomCache = holder.zoomedPageCache,
        fitCache = holder.pageBitmapCache,
        renderer = holder.renderer,
        saveLayerPaint = holder.saveLayerPaint,
        pageId = pageId,
        widthPx = widthPx,
        heightPx = heightPx,
        palette = palette,
        viewport = viewport,
        visibleStrokes = visibleStrokes,
        strokesLoaded = strokesLoaded,
        nativeCanvas = nativeCanvas,
        pageBackground = pageBackground,
        fillBackground = fillBackground,
    )
}

@Suppress("LongParameterList")
internal fun drawZoomedDryPageFrame(
    zoomCache: ZoomedDryPageCache,
    fitCache: DryPageBitmapCache,
    renderer: CanvasStrokeRenderer,
    saveLayerPaint: Paint,
    pageId: PageId,
    widthPx: Int,
    heightPx: Int,
    palette: InkSurfacePalette,
    viewport: Viewport,
    visibleStrokes: List<Element.Stroke>,
    strokesLoaded: Boolean,
    nativeCanvas: AndroidCanvas,
    pageBackground: PageBackground = PageBackground.PLAIN,
    fillBackground: () -> Unit,
): Boolean {
    if (widthPx <= 0 || heightPx <= 0) {
        fillBackground()
        return false
    }
    val bitmapSize = resolveDryPageBitmapSize(widthPx, heightPx)
    val key = ZoomedPageCacheKey(pageId, bitmapSize.width, bitmapSize.height, palette, viewport, pageBackground)
    val matrix = buildViewportPageToCanvasMatrix(bitmapSize, viewport)
    val appendFrom = if (strokesLoaded) zoomCache.canAppend(key, visibleStrokes) else null
    return when {
        !strokesLoaded -> {
            if (
                !fitCache.blitScaledRegionTo(
                    nativeCanvas,
                    pageId,
                    palette,
                    viewport,
                    widthPx,
                    heightPx,
                    pageBackground,
                )
            ) {
                fillBackground()
            }
            false
        }

        visibleStrokes.isEmpty() -> {
            fillBackground()
            true
        }

        zoomCache.hasExact(key, visibleStrokes) -> zoomCache.blitActiveTo(nativeCanvas, widthPx, heightPx)

        appendFrom != null ->
            zoomCache.appendSync(key, visibleStrokes, appendFrom, matrix, renderer, saveLayerPaint) &&
                zoomCache.blitActiveTo(nativeCanvas, widthPx, heightPx)

        visibleStrokes.size <= MAX_SYNC_STROKES -> {
            zoomCache.rebuildSync(key, visibleStrokes, matrix, renderer, saveLayerPaint)
            zoomCache.blitActiveTo(nativeCanvas, widthPx, heightPx)
        }

        else -> {
            if (
                !fitCache.blitScaledRegionTo(
                    nativeCanvas,
                    pageId,
                    palette,
                    viewport,
                    widthPx,
                    heightPx,
                    pageBackground,
                )
            ) {
                fillBackground()
            }
            false
        }
    }
}

private fun liveBitmap(bitmap: Bitmap?): Bitmap? = bitmap?.takeUnless { it.isRecycled }

private fun obtainZoomBitmap(existing: Bitmap?, widthPx: Int, heightPx: Int): Bitmap {
    val reusable = liveBitmap(existing)
    return if (reusable != null && reusable.width == widthPx && reusable.height == heightPx) {
        reusable
    } else {
        reusable?.recycle()
        Bitmap.createBitmap(widthPx, heightPx, Bitmap.Config.ARGB_8888)
    }
}

internal class SurfaceViewportGestureCallbacks(
    private val gestureViewportState: MutableState<Viewport?>,
    private val isGestureActiveState: MutableState<Boolean>,
    private val committedViewport: () -> Viewport,
    private val onViewportChange: () -> ((Viewport) -> Unit),
) : ViewportGestureCallbacks {
    private var startViewport: Viewport? = null
    private var lastViewport: Viewport? = null

    override fun onViewportUpdate(viewport: Viewport) {
        if (startViewport == null) startViewport = gestureViewportState.value ?: committedViewport()
        lastViewport = viewport
        if (!isGestureActiveState.value) isGestureActiveState.value = true
        gestureViewportState.value = viewport
    }

    override fun onGestureEnd() {
        val initial = startViewport
        val finalViewport = lastViewport
        startViewport = null
        lastViewport = null
        if (isGestureActiveState.value) isGestureActiveState.value = false
        if (finalViewport != null && finalViewport != initial) {
            gestureViewportState.value = if (finalViewport == committedViewport()) null else finalViewport
            onViewportChange().invoke(finalViewport)
        } else {
            gestureViewportState.value = null
        }
    }
}
