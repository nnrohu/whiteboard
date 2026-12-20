package com.chalkmate.core.ink.api

import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.MutableState
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.State
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Matrix
import androidx.compose.ui.graphics.Paint
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.Layout
import androidx.compose.ui.layout.MeasurePolicy
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.IntSize
import androidx.ink.authoring.compose.InProgressStrokes
import androidx.ink.rendering.android.canvas.CanvasStrokeRenderer
import com.chalkmate.core.ink.internal.DryStrokeCache
import com.chalkmate.core.ink.internal.drawDryPage
import com.chalkmate.core.ink.internal.guardInkAndEraserInput
import com.chalkmate.core.ink.internal.resolveStrokeArgb
import com.chalkmate.core.model.ColorToken
import com.chalkmate.core.model.Element
import com.chalkmate.core.model.ElementId
import com.chalkmate.core.model.Page
import com.chalkmate.core.model.PageId
import com.chalkmate.core.model.Ulid
import android.graphics.Matrix as AndroidMatrix
import androidx.ink.brush.Brush as InkBrush
import androidx.ink.strokes.Stroke as InkStroke
import com.chalkmate.core.model.BrushFamily as ModelBrushFamily

private const val MAX_STARTED_BRUSH_META: Int = 64
private const val FALLBACK_INK_TOKEN: String = "ink.default"
private const val FALLBACK_HIGHLIGHT_TOKEN: String = "highlight.yellow"
private val IDENTITY_COMPOSE_MATRIX: Matrix = Matrix()
private val DEFAULT_PAGE_ID: PageId = PageId("p_default")
private val DefaultElementIdProvider: () -> ElementId = {
    ElementId(ElementId.PREFIX + Ulid.generate())
}

/**
 * Resolved theme palette passed into [InkDrawingSurface] so `core:ink` remains decoupled from
 * `core:designsystem` (`ADR 0007`).
 */
@Immutable
data class InkSurfacePalette(val pageColor: Color, val isDarkTheme: Boolean, val strokeColors: Map<String, Color>)

/** Active tool configuration for [InkDrawingSurface]. */
@Immutable
sealed interface InkSurfaceTool {
    data class Pen(val colorToken: ColorToken) : InkSurfaceTool

    data class Highlighter(val colorToken: ColorToken) : InkSurfaceTool

    data object Eraser : InkSurfaceTool
}

/**
 * Page-clipped wet-and-dry Jetpack Ink drawing surface (`S1-15`, `ADR 0007`).
 *
 * Stacks `InProgressStrokes` over dry `CanvasStrokeRenderer` rendering, hands finished strokes over
 * synchronously on the same UI frame via snapshot state, composites highlighters per theme rule
 * (`BlendMode.Modulate` + white fill in light, `BlendMode.Screen` in dark), enforces single-pointer
 * page-bounded drawing and cancellation (`D3`, `D6`, `D8`, `D9`), and performs page-scoped
 * whole-stroke eraser hit-testing (`E1`).
 */
@Composable
fun InkDrawingSurface(
    strokes: List<Element.Stroke>,
    tool: InkSurfaceTool,
    palette: InkSurfacePalette,
    onStrokesFinished: (List<Element.Stroke>) -> Unit,
    onEraseHits: (List<ElementId>) -> Unit,
    modifier: Modifier = Modifier,
    pageId: PageId = DEFAULT_PAGE_ID,
    idProvider: () -> ElementId = DefaultElementIdProvider,
    maskPath: Path? = null,
) {
    val holder = remember { InkSurfaceStateHolder() }
    val canvasSizeState = remember { mutableStateOf(IntSize.Zero) }
    EvictCommittedPendingStrokes(strokes = strokes, pageId = pageId, pendingState = holder.pendingStrokes)

    val visibleStrokes = combineVisibleStrokes(strokes, holder.pendingStrokes.value, pageId)
    val wetBrush = remember(tool, palette) { createWetBrushForTool(tool, palette) }
    val latestCallbacks = rememberUpdatedInkCallbacks(
        tool = tool,
        wetBrush = wetBrush,
        pageId = pageId,
        palette = palette,
        idProvider = idProvider,
        visibleStrokes = visibleStrokes,
        onStrokesFinished = onStrokesFinished,
        onEraseHits = onEraseHits,
    )

    InkSurfaceLayout(
        holder = holder,
        callbacks = latestCallbacks,
        visibleStrokes = visibleStrokes,
        wetBrush = wetBrush,
        palette = palette,
        pageId = pageId,
        maskPath = maskPath,
        canvasSizeState = canvasSizeState,
        modifier = modifier,
    )
}

@Suppress("LongParameterList")
@Composable
private fun rememberUpdatedInkCallbacks(
    tool: InkSurfaceTool,
    wetBrush: InkBrush?,
    pageId: PageId,
    palette: InkSurfacePalette,
    idProvider: () -> ElementId,
    visibleStrokes: List<Element.Stroke>,
    onStrokesFinished: (List<Element.Stroke>) -> Unit,
    onEraseHits: (List<ElementId>) -> Unit,
): InkSurfaceCallbacks {
    val latestTool = rememberUpdatedState(tool)
    val latestWetBrush = rememberUpdatedState(wetBrush)
    val latestPageId = rememberUpdatedState(pageId)
    val latestPalette = rememberUpdatedState(palette)
    val latestIdProvider = rememberUpdatedState(idProvider)
    val latestVisibleStrokes = rememberUpdatedState(visibleStrokes)
    val latestOnStrokesFinished = rememberUpdatedState(onStrokesFinished)
    val latestOnEraseHits = rememberUpdatedState(onEraseHits)
    return remember {
        InkSurfaceCallbacks(
            tool = latestTool,
            wetBrush = latestWetBrush,
            pageId = latestPageId,
            palette = latestPalette,
            idProvider = latestIdProvider,
            visibleStrokes = latestVisibleStrokes,
            onStrokesFinished = latestOnStrokesFinished,
            onEraseHits = latestOnEraseHits,
        )
    }
}

private class InkSurfaceCallbacks(
    val tool: State<InkSurfaceTool>,
    val wetBrush: State<InkBrush?>,
    val pageId: State<PageId>,
    val palette: State<InkSurfacePalette>,
    val idProvider: State<() -> ElementId>,
    val visibleStrokes: State<List<Element.Stroke>>,
    val onStrokesFinished: State<(List<Element.Stroke>) -> Unit>,
    val onEraseHits: State<(List<ElementId>) -> Unit>,
)

@Suppress("LongParameterList")
@Composable
private fun InkSurfaceLayout(
    holder: InkSurfaceStateHolder,
    callbacks: InkSurfaceCallbacks,
    visibleStrokes: List<Element.Stroke>,
    wetBrush: InkBrush?,
    palette: InkSurfacePalette,
    pageId: PageId,
    maskPath: Path?,
    canvasSizeState: MutableState<IntSize>,
    modifier: Modifier = Modifier,
) {
    val nextBrushProvider: () -> InkBrush? = remember(holder, callbacks) {
        {
            callbacks.wetBrush.value?.also { brush ->
                holder.recordStartedBrush(brush, tokenOf(callbacks.tool.value), callbacks.pageId.value)
            }
        }
    }
    val finishedHandler: (List<InkStroke>) -> Unit = remember(holder, callbacks) {
        { finishedInkStrokes -> dispatchFinishedStrokes(finishedInkStrokes, holder, callbacks) }
    }
    val canvasSize = canvasSizeState.value
    val pointerToPageMatrix = remember(canvasSize) { buildPointerToPageMatrix(canvasSize) }
    val pageToCanvasMatrix = remember(canvasSize) { buildPageToCanvasAndroidMatrix(canvasSize) }

    Layout(
        modifier = modifier
            .clipToBounds()
            .onSizeChanged { canvasSizeState.value = it }
            .drawBehind {
                drawDryPage(
                    palette,
                    visibleStrokes,
                    pageToCanvasMatrix,
                    holder.strokeCache,
                    holder.renderer,
                    holder.saveLayerPaint,
                )
            }
            .pointerInput(pageId) {
                guardInkAndEraserInput(
                    toolProvider = { callbacks.tool.value },
                    strokesProvider = { callbacks.visibleStrokes.value },
                    paletteProvider = { callbacks.palette.value },
                    strokeCache = holder.strokeCache,
                    onEraseHits = { ids -> callbacks.onEraseHits.value(ids) },
                )
            },
        content = {
            InProgressStrokes(
                defaultBrush = wetBrush,
                nextBrush = nextBrushProvider,
                pointerEventToWorldTransform = pointerToPageMatrix,
                strokeToWorldTransform = IDENTITY_COMPOSE_MATRIX,
                maskPath = maskPath,
                onStrokesFinished = finishedHandler,
            )
        },
        measurePolicy = FullBoundsMeasurePolicy,
    )
}

private val FullBoundsMeasurePolicy = MeasurePolicy { measurables, constraints ->
    val width = if (constraints.hasBoundedWidth) constraints.maxWidth else constraints.minWidth
    val height = if (constraints.hasBoundedHeight) constraints.maxHeight else constraints.minHeight
    val fixedConstraints = Constraints.fixed(width, height)
    val placeables = measurables.map { it.measure(fixedConstraints) }
    layout(width, height) { placeables.forEach { it.placeRelative(0, 0) } }
}

@Composable
private fun EvictCommittedPendingStrokes(
    strokes: List<Element.Stroke>,
    pageId: PageId,
    pendingState: MutableState<List<PendingStroke>>,
) {
    SideEffect {
        val currentPending = pendingState.value
        if (currentPending.isEmpty()) return@SideEffect
        val committedIds = strokes.mapTo(HashSet(strokes.size)) { it.id }
        if (currentPending.any { it.pageId == pageId && it.stroke.id in committedIds }) {
            pendingState.value = currentPending.filterNot {
                it.pageId == pageId && it.stroke.id in committedIds
            }
        }
    }
}

private class InkSurfaceStateHolder {
    val renderer: CanvasStrokeRenderer = CanvasStrokeRenderer.create()
    val strokeCache: DryStrokeCache = DryStrokeCache()
    val saveLayerPaint: Paint = Paint()
    val pendingStrokes: MutableState<List<PendingStroke>> = mutableStateOf(emptyList())
    val startedBrushMeta: LinkedHashMap<InkBrush, StartedStrokeMeta> = LinkedHashMap()

    fun recordStartedBrush(brush: InkBrush, token: ColorToken, pageId: PageId) {
        startedBrushMeta[brush] = StartedStrokeMeta(token = token, pageId = pageId)
        while (startedBrushMeta.size > MAX_STARTED_BRUSH_META) {
            val eldestKey = startedBrushMeta.keys.first()
            startedBrushMeta.remove(eldestKey)
        }
    }
}

private data class PendingStroke(val pageId: PageId, val stroke: Element.Stroke)

private data class StartedStrokeMeta(val token: ColorToken, val pageId: PageId)

private fun combineVisibleStrokes(
    committed: List<Element.Stroke>,
    pending: List<PendingStroke>,
    pageId: PageId,
): List<Element.Stroke> {
    if (pending.none { it.pageId == pageId }) return committed
    val committedIds = committed.mapTo(HashSet(committed.size)) { it.id }
    return buildList(committed.size + pending.size) {
        addAll(committed)
        pending.forEach { entry ->
            if (entry.pageId == pageId && entry.stroke.id !in committedIds) {
                add(entry.stroke)
            }
        }
    }
}

private fun createWetBrushForTool(tool: InkSurfaceTool, palette: InkSurfacePalette): InkBrush? = when (tool) {
    is InkSurfaceTool.Pen -> InkBrushes.createWetInkBrush(
        family = ModelBrushFamily.PEN,
        opaqueColorArgb = palette.resolveStrokeArgb(tool.colorToken, ModelBrushFamily.PEN),
    )

    is InkSurfaceTool.Highlighter -> InkBrushes.createWetInkBrush(
        family = ModelBrushFamily.HIGHLIGHTER,
        opaqueColorArgb = palette.resolveStrokeArgb(tool.colorToken, ModelBrushFamily.HIGHLIGHTER),
    )

    InkSurfaceTool.Eraser -> null
}

private fun tokenOf(tool: InkSurfaceTool): ColorToken = when (tool) {
    is InkSurfaceTool.Pen -> tool.colorToken
    is InkSurfaceTool.Highlighter -> tool.colorToken
    InkSurfaceTool.Eraser -> ColorToken(FALLBACK_INK_TOKEN)
}

private fun fallbackTokenForInkBrush(inkBrush: InkBrush, currentTool: InkSurfaceTool): ColorToken =
    when (inkBrush.family) {
        InkBrushes.highlighterBrushFamily ->
            (currentTool as? InkSurfaceTool.Highlighter)?.colorToken ?: ColorToken(FALLBACK_HIGHLIGHT_TOKEN)

        InkBrushes.markerBrushFamily -> ColorToken(FALLBACK_INK_TOKEN)

        else -> (currentTool as? InkSurfaceTool.Pen)?.colorToken ?: ColorToken(FALLBACK_INK_TOKEN)
    }

private fun dispatchFinishedStrokes(
    finishedInkStrokes: List<InkStroke>,
    holder: InkSurfaceStateHolder,
    callbacks: InkSurfaceCallbacks,
) {
    if (finishedInkStrokes.isEmpty()) return
    val fallbackTool = callbacks.tool.value
    val fallbackPageId = callbacks.pageId.value
    val palette = callbacks.palette.value
    val idProvider = callbacks.idProvider.value
    val allParts = mutableListOf<Element.Stroke>()
    val newPending = mutableListOf<PendingStroke>()

    finishedInkStrokes.forEach { inkStroke ->
        val meta = holder.startedBrushMeta[inkStroke.brush]
        val colorToken = meta?.token ?: fallbackTokenForInkBrush(inkStroke.brush, fallbackTool)
        val targetPageId = meta?.pageId ?: fallbackPageId
        val parts = InkStrokeMapper.toModelStrokes(
            inkStroke = inkStroke,
            colorToken = colorToken,
            transform = InkPageTransform.IDENTITY,
            idProvider = idProvider,
        )
        if (parts.isNotEmpty()) {
            val dryArgb = palette.resolveStrokeArgb(colorToken, parts.first().brush.family)
            if (parts.size == 1) {
                val dryBrush = inkStroke.brush.copyWithColorIntArgb(colorIntArgb = dryArgb)
                holder.strokeCache.seed(parts[0], dryArgb, inkStroke.copy(brush = dryBrush))
            }
            parts.forEach { part ->
                allParts += part
                newPending += PendingStroke(pageId = targetPageId, stroke = part)
            }
        }
    }
    if (allParts.isNotEmpty()) {
        holder.pendingStrokes.value = holder.pendingStrokes.value + newPending
        callbacks.onStrokesFinished.value(allParts)
    }
}

private fun buildPointerToPageMatrix(canvasSize: IntSize): Matrix = Matrix().apply {
    if (canvasSize.width > 0 && canvasSize.height > 0) {
        scale(
            x = Page.WIDTH.toFloat() / canvasSize.width.toFloat(),
            y = Page.HEIGHT.toFloat() / canvasSize.height.toFloat(),
        )
    }
}

private fun buildPageToCanvasAndroidMatrix(canvasSize: IntSize): AndroidMatrix = AndroidMatrix().apply {
    if (canvasSize.width > 0 && canvasSize.height > 0) {
        setScale(
            canvasSize.width.toFloat() / Page.WIDTH.toFloat(),
            canvasSize.height.toFloat() / Page.HEIGHT.toFloat(),
        )
    }
}
