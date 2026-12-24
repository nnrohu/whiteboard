package com.chalkmate.core.ink.internal

import android.graphics.Matrix
import androidx.compose.runtime.Composable
import androidx.compose.runtime.State
import androidx.compose.runtime.remember
import androidx.compose.ui.graphics.Canvas
import androidx.compose.ui.graphics.Paint
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.ui.unit.IntSize
import androidx.ink.rendering.android.canvas.CanvasStrokeRenderer
import com.chalkmate.core.ink.api.InkImageProvider
import com.chalkmate.core.ink.api.InkLassoStyle
import com.chalkmate.core.ink.api.InkSurfacePalette
import com.chalkmate.core.ink.api.InkSurfaceStateHolder
import com.chalkmate.core.model.Element
import com.chalkmate.core.model.ElementId
import com.chalkmate.core.model.PageBackground
import com.chalkmate.core.model.PageId
import com.chalkmate.core.model.Viewport
import kotlin.math.roundToInt

/** Contiguous z-order slice of a page's live elements (`ZO1`, `ZO2`). */
internal sealed interface ZOrderRun {
    data class Strokes(val strokes: List<Element.Stroke>) : ZOrderRun
    data class NonStrokes(val elements: List<Element>) : ZOrderRun
}

/** Groups [elements] and [visibleStrokes] into draw runs only when strokes appear after non-strokes. */
@Composable
internal fun rememberInterleavedRuns(elements: List<Element>, visibleStrokes: List<Element.Stroke>): List<ZOrderRun>? {
    val ordered = remember(elements, visibleStrokes) { resolveVisibleOrderedElements(elements, visibleStrokes) }
    return remember(ordered) {
        if (hasInterleavedZOrder(ordered)) buildZOrderRuns(ordered) else null
    }
}

/** Draws interleaved runs if [runs] is non-null and viewport has positive size; returns `true` if drawn. */
@Suppress("LongParameterList")
internal fun tryDrawInterleavedSurface(
    composeCanvas: Canvas,
    runs: List<ZOrderRun>?,
    strokesLoaded: Boolean,
    widthPx: Int,
    heightPx: Int,
    pageBackground: PageBackground,
    palette: InkSurfacePalette,
    viewport: Viewport,
    strokeCache: DryStrokeCache,
    renderer: CanvasStrokeRenderer,
    saveLayerPaint: Paint,
    imageProvider: InkImageProvider?,
): Boolean {
    val positiveBounds = widthPx > 0 && heightPx > 0
    return if (runs != null && strokesLoaded && positiveBounds) {
        drawPageBackground(composeCanvas.nativeCanvas, pageBackground, palette, widthPx, heightPx, viewport)
        val matrix = buildViewportPageToCanvasMatrix(IntSize(widthPx, heightPx), viewport)
        drawInterleavedRuns(
            composeCanvas = composeCanvas,
            runs = runs,
            palette = palette,
            canvasWidth = widthPx.toFloat(),
            canvasHeight = heightPx.toFloat(),
            pageToCanvasMatrix = matrix,
            strokeCache = strokeCache,
            renderer = renderer,
            saveLayerPaint = saveLayerPaint,
            imageProvider = imageProvider,
        )
        true
    } else {
        false
    }
}

@Suppress("LongParameterList")
internal fun drawInkSurfaceContent(
    scope: DrawScope,
    holder: InkSurfaceStateHolder,
    drawNotifier: DryPageDrawNotifier,
    onDryPageDrawn: State<(PageId?) -> Unit>,
    pageId: PageId,
    visibleStrokes: List<Element.Stroke>,
    overlay: NonStrokeOverlay,
    palette: InkSurfacePalette,
    canvasSize: IntSize,
    pageToCanvasMatrix: Matrix,
    layerRevisionValue: Int,
    strokesLoaded: Boolean,
    diskImageKey: DryPageImageKey?,
    drawVp: Viewport,
    pageBackground: PageBackground,
    lassoEnabled: Boolean,
    lassoStyle: InkLassoStyle,
    lassoBundle: LassoOverlayBundle,
    interleavedRuns: List<ZOrderRun>?,
) {
    val w = scope.size.width.roundToInt()
    val h = scope.size.height.roundToInt()
    val nativeCanvas = scope.drawContext.canvas.nativeCanvas
    if (tryDrawInterleavedSurface(
            scope.drawContext.canvas, interleavedRuns, strokesLoaded, w, h, pageBackground, palette, drawVp,
            holder.strokeCache, holder.renderer, holder.saveLayerPaint, overlay.imageProvider,
        )
    ) {
        notifyDryPageDrawn(drawNotifier, holder.pageBitmapCache, pageId, onDryPageDrawn, drawVp)
    } else {
        if (layerRevisionValue >= 0 && drawActivePageFrame(
                holder, pageId, w, h, palette, visibleStrokes, canvasSize, pageToCanvasMatrix,
                strokesLoaded, diskImageKey, drawVp, nativeCanvas, pageBackground,
            ) { drawPageBackground(nativeCanvas, pageBackground, palette, w, h, drawVp) }
        ) {
            notifyDryPageDrawn(drawNotifier, holder.pageBitmapCache, pageId, onDryPageDrawn, drawVp)
        }
        if (strokesLoaded) overlay.drawIfReady(nativeCanvas, w, h, drawVp)
    }
    if (lassoEnabled) with(scope) { drawLassoOverlay(lassoBundle, lassoStyle, drawVp) }
}

/** Returns `true` when any stroke appears after a shape, text, or image in [elements]. */
internal fun hasInterleavedZOrder(elements: List<Element>): Boolean {
    var seenNonStroke = false
    for (element in elements) {
        when (element) {
            is Element.Shape, is Element.Text, is Element.Image -> seenNonStroke = true
            is Element.Stroke -> if (seenNonStroke) return true
            is Element.Equation -> Unit
        }
    }
    return false
}

/**
 * Merges [elements] with live/pending [visibleStrokes] so erased strokes stay hidden and pending
 * wet-to-dry handoff strokes draw on top without losing interleaved stacking order.
 */
internal fun resolveVisibleOrderedElements(
    elements: List<Element>,
    visibleStrokes: List<Element.Stroke>,
): List<Element> {
    if (elements.isEmpty()) return visibleStrokes
    val strokeById = visibleStrokes.associateByTo(HashMap(visibleStrokes.size)) { it.id }
    val seenStrokeIds = HashSet<ElementId>(visibleStrokes.size)
    val ordered = ArrayList<Element>(elements.size + visibleStrokes.size)
    for (element in elements) {
        if (element is Element.Stroke) {
            val resolved = strokeById[element.id] ?: continue
            ordered.add(resolved)
            seenStrokeIds.add(element.id)
        } else {
            ordered.add(element)
        }
    }
    for (stroke in visibleStrokes) {
        if (stroke.id !in seenStrokeIds) ordered.add(stroke)
    }
    return ordered
}

/** Groups consecutive strokes and non-stroke elements into minimal back-to-front draw runs. */
internal fun buildZOrderRuns(elements: List<Element>): List<ZOrderRun> {
    val runs = mutableListOf<ZOrderRun>()
    val pendingStrokes = mutableListOf<Element.Stroke>()
    val pendingNonStrokes = mutableListOf<Element>()

    fun flushStrokes() {
        if (pendingStrokes.isNotEmpty()) {
            runs.add(ZOrderRun.Strokes(pendingStrokes.toList()))
            pendingStrokes.clear()
        }
    }

    fun flushNonStrokes() {
        if (pendingNonStrokes.isNotEmpty()) {
            runs.add(ZOrderRun.NonStrokes(pendingNonStrokes.toList()))
            pendingNonStrokes.clear()
        }
    }

    for (element in elements) {
        when (element) {
            is Element.Stroke -> {
                flushNonStrokes()
                pendingStrokes.add(element)
            }

            is Element.Shape, is Element.Text, is Element.Image -> {
                flushStrokes()
                pendingNonStrokes.add(element)
            }

            is Element.Equation -> Unit
        }
    }
    flushStrokes()
    flushNonStrokes()
    return runs
}

@Suppress("LongParameterList")
internal fun drawInterleavedRuns(
    composeCanvas: Canvas,
    runs: List<ZOrderRun>,
    palette: InkSurfacePalette,
    canvasWidth: Float,
    canvasHeight: Float,
    pageToCanvasMatrix: Matrix,
    strokeCache: DryStrokeCache,
    renderer: CanvasStrokeRenderer,
    saveLayerPaint: Paint,
    imageProvider: InkImageProvider?,
) {
    val nativeCanvas = composeCanvas.nativeCanvas
    for (run in runs) {
        when (run) {
            is ZOrderRun.Strokes -> drawStrokeRange(
                canvas = composeCanvas,
                palette = palette,
                strokes = run.strokes,
                fromIndex = 0,
                canvasWidth = canvasWidth,
                canvasHeight = canvasHeight,
                pageToCanvasMatrix = pageToCanvasMatrix,
                strokeCache = strokeCache,
                renderer = renderer,
                saveLayerPaint = saveLayerPaint,
            )

            is ZOrderRun.NonStrokes -> drawNonStrokeElements(
                nativeCanvas = nativeCanvas,
                elements = run.elements,
                palette = palette,
                pageToCanvasMatrix = pageToCanvasMatrix,
                imageProvider = imageProvider,
            )
        }
    }
}
