package com.chalkmate.core.ink.internal

import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.Canvas
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Paint
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.graphics.withSave
import androidx.compose.ui.graphics.withSaveLayer
import androidx.ink.rendering.android.canvas.CanvasStrokeRenderer
import com.chalkmate.core.ink.api.InkStrokeMapper
import com.chalkmate.core.ink.api.InkSurfacePalette
import com.chalkmate.core.model.BrushFamily
import com.chalkmate.core.model.ColorToken
import com.chalkmate.core.model.Element
import com.chalkmate.core.model.ElementId
import com.chalkmate.core.model.Page
import kotlin.math.ceil
import kotlin.math.floor
import android.graphics.Canvas as AndroidCanvas
import android.graphics.Color as AndroidColor
import android.graphics.Matrix as AndroidMatrix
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

internal class DryStrokeCache {
    private data class Entry(val modelStroke: Element.Stroke, val colorArgb: Int, val inkStroke: InkStroke)

    private val entries: LinkedHashMap<ElementId, Entry> = LinkedHashMap()

    fun seed(modelStroke: Element.Stroke, colorArgb: Int, inkStroke: InkStroke) {
        entries[modelStroke.id] = Entry(modelStroke, colorArgb, inkStroke)
        trimIfNeeded()
    }

    fun getOrCreate(modelStroke: Element.Stroke, colorArgb: Int): InkStroke {
        val existing = entries[modelStroke.id]
        val resolved = when {
            existing != null && existing.modelStroke == modelStroke && existing.colorArgb == colorArgb ->
                existing.inkStroke

            existing != null && existing.modelStroke == modelStroke ->
                existing.inkStroke.copy(brush = existing.inkStroke.brush.copyWithColorIntArgb(colorIntArgb = colorArgb))

            else -> InkStrokeMapper.toInkStroke(modelStroke = modelStroke, colorArgb = colorArgb)
        }
        if (existing == null || existing.modelStroke != modelStroke || existing.colorArgb != colorArgb) {
            seed(modelStroke, colorArgb, resolved)
        }
        return resolved
    }

    private fun trimIfNeeded() {
        while (entries.size > MAX_CACHED_STROKES) {
            val eldestKey = entries.keys.first()
            entries.remove(eldestKey)
        }
    }
}

internal fun DrawScope.drawDryPage(
    palette: InkSurfacePalette,
    strokes: List<Element.Stroke>,
    pageToCanvasMatrix: AndroidMatrix,
    strokeCache: DryStrokeCache,
    renderer: CanvasStrokeRenderer,
    saveLayerPaint: Paint,
) {
    drawRect(color = palette.pageColor)
    if (strokes.isEmpty() || size.width <= 0f || size.height <= 0f) return

    val canvas = drawContext.canvas
    val canvasWidth = size.width
    val canvasHeight = size.height
    strokes.forEach { stroke ->
        val colorArgb = palette.resolveStrokeArgb(stroke.brush.color, stroke.brush.family)
        val inkStroke = strokeCache.getOrCreate(stroke, colorArgb)
        if (stroke.brush.family == BrushFamily.HIGHLIGHTER) {
            drawDryHighlighterStroke(
                canvas = canvas,
                inkStroke = inkStroke,
                isDarkTheme = palette.isDarkTheme,
                canvasWidth = canvasWidth,
                canvasHeight = canvasHeight,
                pageToCanvasMatrix = pageToCanvasMatrix,
                renderer = renderer,
                saveLayerPaint = saveLayerPaint,
            )
        } else {
            drawDryStrokeDirect(
                nativeCanvas = canvas.nativeCanvas,
                inkStroke = inkStroke,
                pageToCanvasMatrix = pageToCanvasMatrix,
                renderer = renderer,
            )
        }
    }
}

@Suppress("LongParameterList")
private fun drawDryHighlighterStroke(
    canvas: Canvas,
    inkStroke: InkStroke,
    isDarkTheme: Boolean,
    canvasWidth: Float,
    canvasHeight: Float,
    pageToCanvasMatrix: AndroidMatrix,
    renderer: CanvasStrokeRenderer,
    saveLayerPaint: Paint,
) {
    val strokeBounds = computeStrokeBoundsPx(inkStroke, canvasWidth, canvasHeight) ?: return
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

private fun computeStrokeBoundsPx(inkStroke: InkStroke, canvasWidth: Float, canvasHeight: Float): Rect? {
    val box = inkStroke.shape.computeBoundingBox() ?: return null
    val scaleX = canvasWidth / Page.WIDTH.toFloat()
    val scaleY = canvasHeight / Page.HEIGHT.toFloat()
    val left = floor(box.xMin * scaleX - BOUNDS_OUTSET_PX).coerceIn(0f, canvasWidth)
    val top = floor(box.yMin * scaleY - BOUNDS_OUTSET_PX).coerceIn(0f, canvasHeight)
    val right = ceil(box.xMax * scaleX + BOUNDS_OUTSET_PX).coerceIn(0f, canvasWidth)
    val bottom = ceil(box.yMax * scaleY + BOUNDS_OUTSET_PX).coerceIn(0f, canvasHeight)
    return if (left < right && top < bottom) Rect(left, top, right, bottom) else null
}
