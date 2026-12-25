package com.chalkmate.core.ink.internal

import android.graphics.Bitmap
import android.graphics.RectF
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.MutableIntState
import androidx.compose.runtime.remember
import androidx.compose.ui.graphics.Paint
import androidx.compose.ui.unit.IntSize
import androidx.ink.rendering.android.canvas.CanvasStrokeRenderer
import com.chalkmate.core.ink.api.InkSurfacePalette
import com.chalkmate.core.model.Element
import com.chalkmate.core.model.Page
import com.chalkmate.core.model.PageBackground
import com.chalkmate.core.model.PageId
import com.chalkmate.core.model.Viewport
import kotlinx.coroutines.CoroutineDispatcher
import android.graphics.Canvas as AndroidCanvas
import android.graphics.Matrix as AndroidMatrix

@Suppress("LongParameterList")
@Composable
internal fun SyncDryPageLayer(
    cache: DryPageBitmapCache,
    pageId: PageId,
    canvasSize: IntSize,
    palette: InkSurfacePalette,
    pageToCanvasMatrix: AndroidMatrix,
    diskImageKey: DryPageImageKey?,
    visibleStrokes: List<Element.Stroke>,
    strokesLoaded: Boolean,
    allowFingerprintCache: Boolean,
    strokeBuildDispatcher: CoroutineDispatcher,
    layerRevision: MutableIntState,
    pageBackground: PageBackground = PageBackground.PLAIN,
) {
    val bitmapSize = remember(canvasSize) { resolveDryPageBitmapSize(canvasSize.width, canvasSize.height) }
    val cacheKey = remember(pageId, bitmapSize, palette, pageBackground) {
        DryPageCacheKey(pageId, bitmapSize.width, bitmapSize.height, palette, pageBackground)
    }
    val drawMatrix = remember(canvasSize, bitmapSize, pageToCanvasMatrix) {
        val cachedBitmapSize = resolveDryPageBitmapSize(canvasSize.width, canvasSize.height)
        resolveDrawMatrix(cachedBitmapSize, bitmapSize.width, bitmapSize.height, pageToCanvasMatrix)
    }
    val effectStrokes = if (strokesLoaded) visibleStrokes else emptyList()
    LaunchedEffect(cacheKey, diskImageKey, effectStrokes, strokesLoaded, allowFingerprintCache, strokeBuildDispatcher) {
        val changed = if (!strokesLoaded) {
            diskImageKey != null && cache.loadSavedImage(diskImageKey)
        } else {
            cache.rebuildIfNeeded(
                targetKey = cacheKey,
                strokes = effectStrokes,
                pageToCanvasMatrix = drawMatrix,
                dispatcher = strokeBuildDispatcher,
                imageKey = diskImageKey,
                allowFingerprintCache = allowFingerprintCache,
            )
        }
        if (changed) layerRevision.intValue++
    }
}

@Suppress("LongParameterList")
internal fun drawDryPageFrame(
    cache: DryPageBitmapCache,
    renderer: CanvasStrokeRenderer,
    saveLayerPaint: Paint,
    pageId: PageId,
    widthPx: Int,
    heightPx: Int,
    palette: InkSurfacePalette,
    visibleStrokes: List<Element.Stroke>,
    canvasSize: IntSize,
    pageToCanvasMatrix: AndroidMatrix,
    strokesLoaded: Boolean,
    diskImageKey: DryPageImageKey?,
    nativeCanvas: AndroidCanvas,
    pageBackground: PageBackground = PageBackground.PLAIN,
    fillBackground: () -> Unit,
): Boolean {
    val bitmapSize = resolveDryPageBitmapSize(widthPx, heightPx)
    val cachedBitmapSize = resolveDryPageBitmapSize(canvasSize.width, canvasSize.height)
    val key = DryPageCacheKey(pageId, bitmapSize.width, bitmapSize.height, palette, pageBackground)
    val drawImageKey = diskImageKey?.let {
        if (it.widthPx == bitmapSize.width && it.heightPx == bitmapSize.height) {
            it
        } else {
            it.copy(widthPx = bitmapSize.width, heightPx = bitmapSize.height)
        }
    }
    val drawMatrix = resolveDrawMatrix(cachedBitmapSize, bitmapSize.width, bitmapSize.height, pageToCanvasMatrix)
    return drawCachedDryPage(
        cache = cache,
        renderer = renderer,
        saveLayerPaint = saveLayerPaint,
        key = key,
        visibleStrokes = visibleStrokes,
        pageToCanvasMatrix = drawMatrix,
        nativeCanvas = nativeCanvas,
        strokesLoaded = strokesLoaded,
        targetImageKey = drawImageKey,
        dstWidthPx = widthPx,
        dstHeightPx = heightPx,
        fillBackground = fillBackground,
    )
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
    strokesLoaded: Boolean = true,
    targetImageKey: DryPageImageKey? = null,
    dstWidthPx: Int = key.widthPx,
    dstHeightPx: Int = key.heightPx,
    fillBackground: () -> Unit,
): Boolean = when (val plan = cache.plan(key, visibleStrokes, strokesLoaded, targetImageKey)) {
    DryPageRenderPlan.SkipEmptyBounds, DryPageRenderPlan.AwaitImage -> {
        fillBackground()
        false
    }

    DryPageRenderPlan.DrawEmptyPage -> {
        cache.markEmpty(key)
        fillBackground()
        true
    }

    DryPageRenderPlan.ReuseCached -> {
        cache.persistActiveIfNeeded(key.pageId, targetImageKey, strokesLoaded, visibleStrokes.size)
        cache.blitActiveTo(nativeCanvas, dstWidthPx, dstHeightPx)
    }

    DryPageRenderPlan.AdoptSavedImage -> {
        if (targetImageKey != null) cache.adoptSavedImage(key, targetImageKey, visibleStrokes)
        cache.blitActiveTo(nativeCanvas, dstWidthPx, dstHeightPx)
    }

    is DryPageRenderPlan.AppendRange -> {
        val appended = cache.appendSync(
            key,
            visibleStrokes,
            plan.fromIndex,
            pageToCanvasMatrix,
            renderer,
            saveLayerPaint,
        )
        appended && cache.blitActiveTo(nativeCanvas, dstWidthPx, dstHeightPx)
    }

    DryPageRenderPlan.SyncRebuild -> {
        cache.rebuildSync(key, visibleStrokes, pageToCanvasMatrix, renderer, saveLayerPaint, targetImageKey)
        cache.blitActiveTo(nativeCanvas, dstWidthPx, dstHeightPx)
    }

    is DryPageRenderPlan.AsyncRebuild -> {
        if (!plan.showStaleWhileBuilding || !cache.blitActiveTo(nativeCanvas, dstWidthPx, dstHeightPx)) {
            fillBackground()
        }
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

internal fun notifyDryPageDrawn(
    drawNotifier: DryPageDrawNotifier,
    pageBitmapCache: DryPageBitmapCache,
    pageId: PageId,
    onDrawnState: androidx.compose.runtime.State<(PageId?) -> Unit>,
    viewport: Viewport = Viewport.FIT,
) {
    drawNotifier.onPageDrawn(pageId) {
        { drawnPageId ->
            onDrawnState.value(drawnPageId)
            if (viewport.isFit) {
                pageBitmapCache.markPageReportedDrawn(pageId)
            }
        }
    }
}

internal fun buildPageToCanvasAndroidMatrix(canvasSize: IntSize): AndroidMatrix = AndroidMatrix().apply {
    if (canvasSize.width > 0 && canvasSize.height > 0) {
        setScale(
            canvasSize.width.toFloat() / Page.WIDTH.toFloat(),
            canvasSize.height.toFloat() / Page.HEIGHT.toFloat(),
        )
    }
}

internal fun shouldPersistActiveDryPage(
    activeImageKey: DryPageImageKey?,
    targetImageKey: DryPageImageKey?,
    strokesLoaded: Boolean,
    strokeCount: Int,
): Boolean = strokesLoaded &&
    strokeCount > 0 &&
    targetImageKey != null &&
    activeImageKey != targetImageKey

internal fun blitBitmapToCanvas(bitmap: Bitmap, nativeCanvas: AndroidCanvas, dstWidthPx: Int, dstHeightPx: Int) {
    val shouldScale = dstWidthPx > 0 &&
        dstHeightPx > 0 &&
        (bitmap.width != dstWidthPx || bitmap.height != dstHeightPx)
    if (shouldScale) {
        val src = RectF(0f, 0f, bitmap.width.toFloat(), bitmap.height.toFloat())
        val dst = RectF(0f, 0f, dstWidthPx.toFloat(), dstHeightPx.toFloat())
        val matrix = AndroidMatrix().apply { setRectToRect(src, dst, AndroidMatrix.ScaleToFit.FILL) }
        nativeCanvas.drawBitmap(bitmap, matrix, FILTER_BITMAP_PAINT)
    } else {
        nativeCanvas.drawBitmap(bitmap, 0f, 0f, null)
    }
}
