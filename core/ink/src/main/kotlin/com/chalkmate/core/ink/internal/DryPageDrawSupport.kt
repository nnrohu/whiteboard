package com.chalkmate.core.ink.internal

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
    val cacheKey = remember(pageId, canvasSize, palette, pageBackground) {
        DryPageCacheKey(pageId, canvasSize.width, canvasSize.height, palette, pageBackground)
    }
    val effectStrokes = if (strokesLoaded) visibleStrokes else emptyList()
    LaunchedEffect(cacheKey, diskImageKey, effectStrokes, strokesLoaded, allowFingerprintCache, strokeBuildDispatcher) {
        val changed = if (!strokesLoaded) {
            diskImageKey != null && cache.loadSavedImage(diskImageKey)
        } else {
            cache.rebuildIfNeeded(
                targetKey = cacheKey,
                strokes = effectStrokes,
                pageToCanvasMatrix = pageToCanvasMatrix,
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
    val key = DryPageCacheKey(pageId, widthPx, heightPx, palette, pageBackground)
    val drawImageKey = diskImageKey?.let {
        if (it.widthPx == widthPx && it.heightPx == heightPx) it else it.copy(widthPx = widthPx, heightPx = heightPx)
    }
    val drawMatrix = resolveDrawMatrix(canvasSize, widthPx, heightPx, pageToCanvasMatrix)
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

    DryPageRenderPlan.ReuseCached -> cache.blitActiveTo(nativeCanvas)

    DryPageRenderPlan.AdoptSavedImage -> {
        if (targetImageKey != null) cache.adoptSavedImage(key, targetImageKey, visibleStrokes)
        cache.blitActiveTo(nativeCanvas)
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
        appended && cache.blitActiveTo(nativeCanvas)
    }

    DryPageRenderPlan.SyncRebuild -> {
        cache.rebuildSync(key, visibleStrokes, pageToCanvasMatrix, renderer, saveLayerPaint, targetImageKey)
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
