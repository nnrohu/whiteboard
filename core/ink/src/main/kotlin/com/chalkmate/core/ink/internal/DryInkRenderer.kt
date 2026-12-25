package com.chalkmate.core.ink.internal

import android.graphics.RectF
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.Canvas
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Paint
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.graphics.withSave
import androidx.compose.ui.graphics.withSaveLayer
import androidx.ink.rendering.android.canvas.CanvasStrokeRenderer
import androidx.ink.strokes.MutableStrokeInputBatch
import com.chalkmate.core.ink.api.InkStrokeMapper
import com.chalkmate.core.ink.api.InkSurfacePalette
import com.chalkmate.core.model.Bounds
import com.chalkmate.core.model.BrushFamily
import com.chalkmate.core.model.ColorToken
import com.chalkmate.core.model.Element
import com.chalkmate.core.model.ElementId
import com.chalkmate.core.model.ElementRotation
import com.chalkmate.core.model.PageId
import kotlin.math.ceil
import kotlin.math.floor
import android.graphics.Canvas as AndroidCanvas
import android.graphics.Color as AndroidColor
import android.graphics.Matrix as AndroidMatrix
import androidx.ink.brush.Brush as InkBrush
import androidx.ink.strokes.Stroke as InkStroke

private const val MAX_CACHED_STROKES: Int = 4_096
private const val BOUNDS_OUTSET_PX: Float = 2f
private const val HIGHLIGHT_PREFIX: String = "highlight."
private const val INK_FALLBACK_TOKEN: String = "ink.default"
private const val HIGHLIGHT_FALLBACK_TOKEN: String = "highlight.yellow"
private val LIGHT_FALLBACK_INK_COLOR: Color = Color(0xFF111827)
private val DARK_FALLBACK_INK_COLOR: Color = Color(0xFFF1F5F9)
private val LIGHT_FALLBACK_HIGHLIGHT_COLOR: Color = Color(0xFFFEF08A)
private val DARK_FALLBACK_HIGHLIGHT_COLOR: Color = Color(0xFF503B00)

internal fun InkSurfacePalette.resolveStrokeArgb(token: ColorToken, family: BrushFamily): Int {
    val explicit = strokeColors[token.value]
    val resolved = when {
        explicit != null -> explicit

        family == BrushFamily.HIGHLIGHTER || token.value.startsWith(HIGHLIGHT_PREFIX) ->
            strokeColors[HIGHLIGHT_FALLBACK_TOKEN]
                ?: if (isDarkTheme) DARK_FALLBACK_HIGHLIGHT_COLOR else LIGHT_FALLBACK_HIGHLIGHT_COLOR

        else ->
            strokeColors[INK_FALLBACK_TOKEN]
                ?: if (isDarkTheme) DARK_FALLBACK_INK_COLOR else LIGHT_FALLBACK_INK_COLOR
    }
    return resolved.toArgb()
}

internal data class BuiltDryStroke(val modelStroke: Element.Stroke, val colorArgb: Int, val inkStroke: InkStroke)

internal class DryStrokeCache {
    private data class Entry(val modelStroke: Element.Stroke, val colorArgb: Int, val inkStroke: InkStroke)

    private val lock = Any()
    private val entries: LinkedHashMap<ElementId, Entry> = LinkedHashMap()

    fun seed(modelStroke: Element.Stroke, colorArgb: Int, inkStroke: InkStroke) {
        synchronized(lock) {
            entries[modelStroke.id] = Entry(modelStroke, colorArgb, inkStroke)
            trimIfNeededLocked()
        }
    }

    fun seedAll(built: List<BuiltDryStroke>) {
        if (built.isEmpty()) return
        synchronized(lock) {
            built.forEach { item ->
                entries[item.modelStroke.id] = Entry(item.modelStroke, item.colorArgb, item.inkStroke)
            }
            trimIfNeededLocked()
        }
    }

    fun getOrCreate(modelStroke: Element.Stroke, colorArgb: Int): InkStroke {
        val (resolved, changed) = resolveForBatch(modelStroke, colorArgb)
        if (changed) seed(modelStroke, colorArgb, resolved)
        return resolved
    }

    /** Returns `(inkStroke, needsCacheInsert)` without holding the cache lock during native mesh creation. */
    fun resolveForBatch(
        modelStroke: Element.Stroke,
        colorArgb: Int,
        brushCache: MutableMap<InkStrokeMapper.InkBrushCacheKey, InkBrush>? = null,
        reusableBatch: MutableStrokeInputBatch? = null,
    ): Pair<InkStroke, Boolean> {
        val existing = synchronized(lock) { entries[modelStroke.id] }
        val resolved = when {
            existing != null && existing.modelStroke == modelStroke && existing.colorArgb == colorArgb ->
                existing.inkStroke

            existing != null && existing.modelStroke == modelStroke ->
                existing.inkStroke.copy(brush = existing.inkStroke.brush.copyWithColorIntArgb(colorIntArgb = colorArgb))

            else -> InkStrokeMapper.toInkStrokeInternal(
                modelStroke = modelStroke,
                colorArgb = colorArgb,
                brushCache = brushCache,
                reusableBatch = reusableBatch,
            )
        }
        val changed = existing == null || existing.modelStroke != modelStroke || existing.colorArgb != colorArgb
        return resolved to changed
    }

    private fun trimIfNeededLocked() {
        while (entries.size > MAX_CACHED_STROKES) {
            val eldestKey = entries.keys.first()
            entries.remove(eldestKey)
        }
    }
}

/**
 * Tracks one-shot dry-page draw notifications per [PageId] so callers learn when the current page
 * has actually finished drawing without spamming on unrelated frames or leaking stale callbacks.
 */
internal class DryPageDrawNotifier(private val post: (Runnable) -> Unit, private val cancel: (Runnable) -> Unit) {
    private var currentPageId: PageId? = null
    private var notifiedPageId: PageId? = null
    private var hasNotified: Boolean = false
    private var pendingPageId: PageId? = null
    private var pendingRunnable: Runnable? = null
    private var disposed: Boolean = false

    fun updatePage(pageId: PageId) {
        if (currentPageId != pageId) {
            currentPageId = pageId
            cancelPending()
        }
    }

    fun onPageDrawn(pageId: PageId, callbackProvider: () -> ((PageId?) -> Unit)) {
        if (!canSchedule(pageId)) return
        cancelPending()
        pendingPageId = pageId
        val runnable = Runnable {
            pendingRunnable = null
            val target = pendingPageId
            pendingPageId = null
            if (!disposed && target == pageId && currentPageId == pageId) {
                if (!hasNotified || notifiedPageId != pageId) {
                    hasNotified = true
                    notifiedPageId = pageId
                    callbackProvider().invoke(pageId)
                }
            }
        }
        pendingRunnable = runnable
        post(runnable)
    }

    fun dispose() {
        disposed = true
        cancelPending()
    }

    private fun canSchedule(pageId: PageId): Boolean {
        val isCurrent = !disposed && currentPageId == pageId
        val isFresh = !(hasNotified && notifiedPageId == pageId)
        return isCurrent && isFresh && pendingPageId != pageId
    }

    private fun cancelPending() {
        pendingRunnable?.let(cancel)
        pendingRunnable = null
        pendingPageId = null
    }
}

@Suppress("LongParameterList")
internal fun drawStrokeRange(
    canvas: Canvas,
    palette: InkSurfacePalette,
    strokes: List<Element.Stroke>,
    fromIndex: Int,
    canvasWidth: Float,
    canvasHeight: Float,
    pageToCanvasMatrix: AndroidMatrix,
    strokeCache: DryStrokeCache,
    renderer: CanvasStrokeRenderer,
    saveLayerPaint: Paint,
) {
    for (i in fromIndex until strokes.size) {
        val stroke = strokes[i]
        val colorArgb = palette.resolveStrokeArgb(stroke.brush.color, stroke.brush.family)
        val inkStroke = strokeCache.getOrCreate(stroke, colorArgb)
        drawSingleDryStroke(
            canvas = canvas,
            family = stroke.brush.family,
            inkStroke = inkStroke,
            isDarkTheme = palette.isDarkTheme,
            canvasWidth = canvasWidth,
            canvasHeight = canvasHeight,
            pageToCanvasMatrix = pageToCanvasMatrix,
            renderer = renderer,
            saveLayerPaint = saveLayerPaint,
            bounds = stroke.bounds,
            rotationDegrees = stroke.rotation,
        )
    }
}

internal fun resolveElementMatrix(
    pageToCanvasMatrix: AndroidMatrix,
    bounds: Bounds?,
    rotationDegrees: Double?,
): AndroidMatrix = if (bounds == null || ElementRotation.isZero(rotationDegrees)) {
    pageToCanvasMatrix
} else {
    AndroidMatrix(pageToCanvasMatrix).apply {
        preRotate(
            checkNotNull(rotationDegrees).toFloat(),
            (bounds.x + bounds.w / 2.0).toFloat(),
            (bounds.y + bounds.h / 2.0).toFloat(),
        )
    }
}

@Suppress("LongParameterList")
internal fun drawSingleDryStroke(
    canvas: Canvas,
    family: BrushFamily,
    inkStroke: InkStroke,
    isDarkTheme: Boolean,
    canvasWidth: Float,
    canvasHeight: Float,
    pageToCanvasMatrix: AndroidMatrix,
    renderer: CanvasStrokeRenderer,
    saveLayerPaint: Paint,
    cullOffscreen: Boolean = false,
    bounds: Bounds? = null,
    rotationDegrees: Double? = null,
) {
    val drawMatrix = resolveElementMatrix(pageToCanvasMatrix, bounds, rotationDegrees)
    val mappedBounds = if (family == BrushFamily.HIGHLIGHTER || cullOffscreen) {
        computeStrokeBoundsPx(inkStroke, canvasWidth, canvasHeight, drawMatrix)
    } else {
        null
    }
    if ((family == BrushFamily.HIGHLIGHTER || cullOffscreen) && mappedBounds == null) return
    if (family == BrushFamily.HIGHLIGHTER) {
        drawDryHighlighterStroke(
            canvas = canvas,
            inkStroke = inkStroke,
            isDarkTheme = isDarkTheme,
            strokeBounds = checkNotNull(mappedBounds),
            pageToCanvasMatrix = drawMatrix,
            renderer = renderer,
            saveLayerPaint = saveLayerPaint,
        )
    } else {
        drawDryStrokeDirect(
            nativeCanvas = canvas.nativeCanvas,
            inkStroke = inkStroke,
            pageToCanvasMatrix = drawMatrix,
            renderer = renderer,
        )
    }
}

@Suppress("LongParameterList")
private fun drawDryHighlighterStroke(
    canvas: Canvas,
    inkStroke: InkStroke,
    isDarkTheme: Boolean,
    strokeBounds: Rect,
    pageToCanvasMatrix: AndroidMatrix,
    renderer: CanvasStrokeRenderer,
    saveLayerPaint: Paint,
) {
    saveLayerPaint.blendMode = if (isDarkTheme) BlendMode.Screen else BlendMode.Modulate
    canvas.withSave {
        canvas.clipRect(strokeBounds)
        canvas.withSaveLayer(strokeBounds, saveLayerPaint) {
            if (!isDarkTheme) {
                canvas.nativeCanvas.drawColor(AndroidColor.WHITE)
            }
            drawDryStrokeDirect(
                nativeCanvas = canvas.nativeCanvas,
                inkStroke = inkStroke,
                pageToCanvasMatrix = pageToCanvasMatrix,
                renderer = renderer,
            )
        }
    }
}

private fun drawDryStrokeDirect(
    nativeCanvas: AndroidCanvas,
    inkStroke: InkStroke,
    pageToCanvasMatrix: AndroidMatrix,
    renderer: CanvasStrokeRenderer,
) {
    val saveCount = nativeCanvas.save()
    try {
        nativeCanvas.concat(pageToCanvasMatrix)
        renderer.draw(
            canvas = nativeCanvas,
            stroke = inkStroke,
            strokeToScreenTransform = pageToCanvasMatrix,
        )
    } finally {
        nativeCanvas.restoreToCount(saveCount)
    }
}

private fun computeStrokeBoundsPx(
    inkStroke: InkStroke,
    canvasWidth: Float,
    canvasHeight: Float,
    pageToCanvasMatrix: AndroidMatrix,
): Rect? {
    val box = inkStroke.shape.computeBoundingBox() ?: return null
    val mapped = RectF(box.xMin, box.yMin, box.xMax, box.yMax)
    pageToCanvasMatrix.mapRect(mapped)
    val left = floor(mapped.left - BOUNDS_OUTSET_PX).coerceIn(0f, canvasWidth)
    val top = floor(mapped.top - BOUNDS_OUTSET_PX).coerceIn(0f, canvasHeight)
    val right = ceil(mapped.right + BOUNDS_OUTSET_PX).coerceIn(0f, canvasWidth)
    val bottom = ceil(mapped.bottom + BOUNDS_OUTSET_PX).coerceIn(0f, canvasHeight)
    return if (left < right && top < bottom) Rect(left, top, right, bottom) else null
}
