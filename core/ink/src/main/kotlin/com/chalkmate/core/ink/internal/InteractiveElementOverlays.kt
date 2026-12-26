package com.chalkmate.core.ink.internal

import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.ui.input.pointer.AwaitPointerEventScope
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.PointerInputScope
import androidx.compose.ui.input.pointer.changedToDownIgnoreConsumed
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.Layout
import androidx.compose.ui.layout.MeasurePolicy
import androidx.compose.ui.unit.IntSize
import com.chalkmate.core.ink.api.InkPageTransform
import com.chalkmate.core.ink.api.InkShapeTool
import com.chalkmate.core.ink.api.InkSurfacePalette
import com.chalkmate.core.model.Bounds
import com.chalkmate.core.model.Element
import com.chalkmate.core.model.ElementId
import com.chalkmate.core.model.ElementTransform
import com.chalkmate.core.model.Page
import com.chalkmate.core.model.ResizeCorner
import com.chalkmate.core.model.ShapeKind
import com.chalkmate.core.model.ShapeStyle
import com.chalkmate.core.model.Viewport
import kotlin.math.abs
import kotlin.math.hypot
import kotlin.math.min
import kotlin.math.roundToInt

private const val TEXT_IMAGE_HIT_PADDING_PAGE_UNITS: Double = 8.0
private const val MIN_TAP_SHAPE_SIZE: Double = 120.0
private const val MIN_TAP_DRAG_DISTANCE: Double = 6.0

internal fun hitTestResizeCorner(
    bounds: Bounds,
    pageX: Double,
    pageY: Double,
    hitRadiusPageUnits: Double = RESIZE_HANDLE_HIT_RADIUS_PAGE_UNITS,
): ResizeCorner? {
    val left = bounds.x - SELECTION_BOX_PADDING_PAGE_UNITS
    val top = bounds.y - SELECTION_BOX_PADDING_PAGE_UNITS
    val right = bounds.x + bounds.w + SELECTION_BOX_PADDING_PAGE_UNITS
    val bottom = bounds.y + bounds.h + SELECTION_BOX_PADDING_PAGE_UNITS
    val corners = listOf(
        ResizeCorner.TOP_LEFT to (left to top),
        ResizeCorner.TOP_RIGHT to (right to top),
        ResizeCorner.BOTTOM_LEFT to (left to bottom),
        ResizeCorner.BOTTOM_RIGHT to (right to bottom),
    )
    return corners
        .map { (corner, pt) -> corner to hypot(pageX - pt.first, pageY - pt.second) }
        .filter { (_, dist) -> dist <= hitRadiusPageUnits }
        .minByOrNull { (_, dist) -> dist }
        ?.first
}

/**
 * Converts a drag from `(startX, startY)` to `(endX, endY)` in page units into a clamped [Bounds]
 * box. Very short drags (`< 6` page units) create a readable `120 x 120` default shape anchored at
 * the tap point and clamped inside `[0, Page.WIDTH] x [0, Page.HEIGHT]`.
 */
internal fun resolveDraggedShapeBounds(startX: Double, startY: Double, endX: Double, endY: Double): Bounds {
    val sx = startX.coerceIn(0.0, Page.WIDTH)
    val sy = startY.coerceIn(0.0, Page.HEIGHT)
    val ex = endX.coerceIn(0.0, Page.WIDTH)
    val ey = endY.coerceIn(0.0, Page.HEIGHT)
    val rawW = abs(ex - sx)
    val rawH = abs(ey - sy)
    val isTap = rawW < MIN_TAP_DRAG_DISTANCE && rawH < MIN_TAP_DRAG_DISTANCE
    val width = if (isTap) MIN_TAP_SHAPE_SIZE else rawW.coerceAtLeast(ElementTransform.MIN_DIMENSION)
    val height = if (isTap) MIN_TAP_SHAPE_SIZE else rawH.coerceAtLeast(ElementTransform.MIN_DIMENSION)
    val left = (if (isTap) sx else min(sx, ex)).coerceIn(0.0, (Page.WIDTH - width).coerceAtLeast(0.0))
    val top = (if (isTap) sy else min(sy, ey)).coerceIn(0.0, (Page.HEIGHT - height).coerceAtLeast(0.0))
    return Bounds(x = left, y = top, w = width, h = height)
}

/** Returns the topmost [Element.Text] or [Element.Image] containing `(pageX, pageY)`, or `null`. */
internal fun hitTestTopmostEditableTextOrImage(elements: List<Element>, pageX: Double, pageY: Double): ElementId? {
    for (i in elements.lastIndex downTo 0) {
        val element = elements[i]
        val selectable = element is Element.Text || element is Element.Image
        if (!selectable) continue
        val b = element.bounds
        val hitX = pageX in (b.x - TEXT_IMAGE_HIT_PADDING_PAGE_UNITS)..(b.x + b.w + TEXT_IMAGE_HIT_PADDING_PAGE_UNITS)
        val hitY = pageY in (b.y - TEXT_IMAGE_HIT_PADDING_PAGE_UNITS)..(b.y + b.h + TEXT_IMAGE_HIT_PADDING_PAGE_UNITS)
        if (hitX && hitY) return element.id
    }
    return null
}

@Immutable
internal data class ShapePreviewBounds(val bounds: Bounds)

private val PreviewPlaceholderId = ElementId("e_shapePreview")

@Immutable
internal data class ElementOverlayParams(
    val shapeTool: InkShapeTool?,
    val textTapEnabled: Boolean,
    val onShapeCreated: (ShapeKind, Bounds) -> Unit,
    val onPageTap: (Double, Double, ElementId?) -> Unit,
)

@Composable
internal fun ElementToolOverlayHost(
    params: ElementOverlayParams,
    elements: List<Element>,
    palette: InkSurfacePalette,
    viewport: Viewport,
) {
    when {
        params.shapeTool != null -> ShapeDragPreviewOverlay(params.shapeTool, palette, viewport, params.onShapeCreated)
        params.textTapEnabled -> TextTapOverlay(elements, viewport, params.onPageTap)
    }
}

@Composable
internal fun rememberViewportGestureState(
    viewport: Viewport,
): Pair<androidx.compose.runtime.MutableState<Viewport?>, androidx.compose.runtime.MutableState<Boolean>> {
    val gestureViewportState = remember { mutableStateOf<Viewport?>(null) }
    val isGestureActiveState = remember { mutableStateOf(false) }
    val lastCommittedViewport = remember { mutableStateOf(viewport) }
    androidx.compose.runtime.SideEffect {
        if (lastCommittedViewport.value != viewport) {
            lastCommittedViewport.value = viewport
            if (!isGestureActiveState.value) gestureViewportState.value = null
        }
    }
    return gestureViewportState to isGestureActiveState
}

@Composable
internal fun rememberAllSelectableElements(
    visibleStrokes: List<Element.Stroke>,
    nonStrokes: List<Element>,
): List<Element> = remember(visibleStrokes, nonStrokes) {
    if (nonStrokes.isEmpty()) visibleStrokes else visibleStrokes + nonStrokes
}

@Composable
private fun ShapeDragPreviewOverlay(
    tool: InkShapeTool,
    palette: InkSurfacePalette,
    viewport: Viewport,
    onShapeCreated: (ShapeKind, Bounds) -> Unit,
    modifier: Modifier = Modifier,
) {
    val previewState = remember { mutableStateOf<ShapePreviewBounds?>(null) }
    val latestTool = rememberUpdatedState(tool)
    val latestViewport = rememberUpdatedState(viewport)
    val latestOnCreated = rememberUpdatedState(onShapeCreated)
    Layout(
        modifier = modifier
            .drawBehind {
                val preview = previewState.value ?: return@drawBehind
                val w = size.width.roundToInt()
                val h = size.height.roundToInt()
                if (w <= 0 || h <= 0) return@drawBehind
                val matrix = buildViewportPageToCanvasMatrix(IntSize(w, h), latestViewport.value)
                val active = latestTool.value
                val shape = Element.Shape(
                    id = PreviewPlaceholderId,
                    bounds = preview.bounds,
                    shape = active.kind,
                    style = ShapeStyle(active.strokeColor, active.fillColor, active.strokeWidth),
                )
                drawNonStrokeElements(drawContext.canvas.nativeCanvas, listOf(shape), palette, matrix, null)
            }
            .pointerInput(tool) {
                trackShapeGestures(
                    kind = tool.kind,
                    viewportProvider = { latestViewport.value },
                    onPreview = { previewState.value = it },
                    onCreated = { bounds -> latestOnCreated.value(latestTool.value.kind, bounds) },
                )
            },
        content = {},
        measurePolicy = EmptyOverlayMeasurePolicy,
    )
}

private suspend fun PointerInputScope.trackShapeGestures(
    kind: ShapeKind,
    viewportProvider: () -> Viewport,
    onPreview: (ShapePreviewBounds?) -> Unit,
    onCreated: (Bounds) -> Unit,
) {
    awaitPointerEventScope {
        while (true) {
            awaitSingleShapeDrag(size, kind, viewportProvider, onPreview, onCreated)
        }
    }
}

private suspend fun AwaitPointerEventScope.awaitSingleShapeDrag(
    size: IntSize,
    kind: ShapeKind,
    viewportProvider: () -> Viewport,
    onPreview: (ShapePreviewBounds?) -> Unit,
    onCreated: (Bounds) -> Unit,
) {
    val downEvent = awaitPointerEvent(PointerEventPass.Main)
    val down = downEvent.changes.firstOrNull { it.changedToDownIgnoreConsumed() } ?: return
    if (size.width <= 0 || size.height <= 0) return
    down.consume()
    val transform = InkPageTransform.fromViewport(viewportProvider(), size.width.toFloat(), size.height.toFloat())
    val startX = transform.toPageX(down.position.x)
    val startY = transform.toPageY(down.position.y)
    var lastX = startX
    var lastY = startY
    onPreview(ShapePreviewBounds(resolveDraggedShapeBounds(startX, startY, startX, startY)))
    var active = true
    var releasedNormally = false
    while (active) {
        val event = awaitPointerEvent(PointerEventPass.Main)
        val change = event.changes.firstOrNull { it.id == down.id }
        if (change == null) {
            active = false
        } else {
            change.consume()
            val (snappedX, snappedY) = snapLineEndpoint(
                kind = kind,
                startX = startX,
                startY = startY,
                endX = transform.toPageX(change.position.x),
                endY = transform.toPageY(change.position.y),
            )
            lastX = snappedX
            lastY = snappedY
            onPreview(ShapePreviewBounds(resolveDraggedShapeBounds(startX, startY, lastX, lastY)))
            if (!change.pressed) {
                releasedNormally = true
                active = false
            }
        }
    }
    onPreview(null)
    if (releasedNormally) onCreated(resolveDraggedShapeBounds(startX, startY, lastX, lastY))
}

@Composable
private fun TextTapOverlay(
    elements: List<Element>,
    viewport: Viewport,
    onPageTap: (x: Double, y: Double, tappedElementId: ElementId?) -> Unit,
    modifier: Modifier = Modifier,
) {
    val latestElements = rememberUpdatedState(elements)
    val latestViewport = rememberUpdatedState(viewport)
    val latestOnTap = rememberUpdatedState(onPageTap)
    Layout(
        modifier = modifier.pointerInput(Unit) {
            val touchSlop = viewConfiguration.touchSlop
            awaitPointerEventScope {
                while (true) {
                    awaitSinglePageTap(size, touchSlop, { latestViewport.value }, { latestElements.value }) {
                            x,
                            y,
                            id,
                        ->
                        latestOnTap.value(x, y, id)
                    }
                }
            }
        },
        content = {},
        measurePolicy = EmptyOverlayMeasurePolicy,
    )
}

private suspend fun AwaitPointerEventScope.awaitSinglePageTap(
    size: IntSize,
    touchSlop: Float,
    viewportProvider: () -> Viewport,
    elementsProvider: () -> List<Element>,
    onTap: (Double, Double, ElementId?) -> Unit,
) {
    val downEvent = awaitPointerEvent(PointerEventPass.Main)
    val down = downEvent.changes.firstOrNull { it.changedToDownIgnoreConsumed() } ?: return
    val downPos: Offset = down.position
    down.consume()
    var isTap = true
    var active = true
    while (active) {
        val event = awaitPointerEvent(PointerEventPass.Main)
        val change = event.changes.firstOrNull { it.id == down.id }
        if (change == null) {
            active = false
        } else {
            if ((change.position - downPos).getDistance() > touchSlop) isTap = false
            change.consume()
            if (!change.pressed) {
                active = false
                if (isTap && size.width > 0 && size.height > 0) {
                    val t =
                        InkPageTransform.fromViewport(viewportProvider(), size.width.toFloat(), size.height.toFloat())
                    val pageX = t.toPageX(change.position.x).coerceIn(0.0, Page.WIDTH)
                    val pageY = t.toPageY(change.position.y).coerceIn(0.0, Page.HEIGHT)
                    onTap(pageX, pageY, hitTestTopmostEditableTextOrImage(elementsProvider(), pageX, pageY))
                }
            }
        }
    }
}

private val EmptyOverlayMeasurePolicy = MeasurePolicy { _, constraints ->
    val w = if (constraints.hasBoundedWidth) constraints.maxWidth else constraints.minWidth
    val h = if (constraints.hasBoundedHeight) constraints.maxHeight else constraints.minHeight
    layout(w, h) {}
}
