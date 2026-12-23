package com.chalkmate.core.ink.internal

import androidx.compose.runtime.MutableDoubleState
import androidx.compose.runtime.MutableState
import androidx.compose.runtime.mutableDoubleStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.withTransform
import androidx.compose.ui.unit.IntSize
import com.chalkmate.core.ink.api.InkBrushes
import com.chalkmate.core.ink.api.InkLassoStyle
import com.chalkmate.core.ink.api.InkPageTransform
import com.chalkmate.core.ink.api.InkSurfacePalette
import com.chalkmate.core.model.Bounds
import com.chalkmate.core.model.BrushFamily
import com.chalkmate.core.model.Element
import com.chalkmate.core.model.ElementId
import com.chalkmate.core.model.ElementTransform
import com.chalkmate.core.model.LassoHitTest
import com.chalkmate.core.model.Page
import com.chalkmate.core.model.PageDelta
import com.chalkmate.core.model.ResizeCorner
import com.chalkmate.core.model.StrokePoint
import com.chalkmate.core.model.StrokeTransform
import com.chalkmate.core.model.Viewport
import kotlin.math.abs

/** Padding around [Bounds] in page units so thin or flat strokes stay easy to see and grab. */
internal const val SELECTION_BOX_PADDING_PAGE_UNITS: Double = 12.0
internal const val RESIZE_HANDLE_HIT_RADIUS_PAGE_UNITS: Double = 32.0
internal const val MIN_LASSO_POINT_SPACING_PAGE_UNITS: Double = 2.0
internal const val MIN_COMMIT_DELTA_PAGE_UNITS: Double = 0.5
internal const val MAX_LASSO_POLYGON_POINTS: Int = 2_048
private const val MIN_POLYGON_POINTS: Int = 3
private const val SINGLE_POINT_COUNT: Int = 1
private const val ZERO_DELTA: Double = 0.0

/** Snapshot of inputs captured for a single lasso pointer gesture. */
internal data class LassoGestureSnapshot(
    val strokes: List<Element.Stroke>,
    val selectedElementIds: List<ElementId>,
    val selectedBounds: Bounds?,
    val state: LassoOverlayState,
    val elements: List<Element> = strokes,
    val selectionContainsImage: Boolean = false,
)

/** Callbacks invoked when a lasso gesture completes (never during move frames). */
internal interface LassoGestureCallbacks {
    fun onSelectionChanged(ids: List<ElementId>)

    fun onMoveSelectionCommit(elementIds: List<ElementId>, dx: Double, dy: Double)

    fun onResizeSelectionCommit(elementIds: List<ElementId>, fromBounds: Bounds, toBounds: Bounds) = Unit
}

/** Precomputed page-unit polyline preview used to translate selected strokes in draw phase without Ink meshes. */
internal data class SelectedStrokePreview(
    val path: Path?,
    val singlePoint: Offset?,
    val color: Color,
    val widthPageUnits: Float,
)

/**
 * Draw-phase-only snapshot state for the active lasso loop and live selection drag translation.
 *
 * Read [polygon], [dragDx], [dragDy], and [isDraggingSelection] strictly inside `drawBehind` so
 * pointer move frames never trigger recomposition or Room writes (`S6-06`, `LS1`, `LS2`).
 */
internal class LassoOverlayState {
    val polygon: MutableState<List<StrokePoint>> = mutableStateOf(emptyList())
    val dragDx: MutableDoubleState = mutableDoubleStateOf(ZERO_DELTA)
    val dragDy: MutableDoubleState = mutableDoubleStateOf(ZERO_DELTA)
    val isDraggingSelection: MutableState<Boolean> = mutableStateOf(false)
    val resizePreviewBounds: MutableState<Bounds?> = mutableStateOf(null)

    fun startLoop(point: StrokePoint) {
        clearDrag()
        polygon.value = listOf(point)
    }

    fun appendLoopPoint(
        point: StrokePoint,
        minSpacingPageUnits: Double = MIN_LASSO_POINT_SPACING_PAGE_UNITS,
        maxPoints: Int = MAX_LASSO_POLYGON_POINTS,
    ) {
        val current = polygon.value
        if (current.isEmpty()) {
            polygon.value = listOf(point)
            return
        }
        if (current.size >= maxPoints) return
        if (shouldAppendLassoPoint(current.last(), point, minSpacingPageUnits)) {
            polygon.value = current + point
        }
    }

    fun clearLoop() {
        if (polygon.value.isNotEmpty()) polygon.value = emptyList()
    }

    fun updateDrag(clampedDelta: PageDelta) {
        if (!isDraggingSelection.value) isDraggingSelection.value = true
        dragDx.doubleValue = clampedDelta.dx
        dragDy.doubleValue = clampedDelta.dy
    }

    fun clearDrag() {
        if (isDraggingSelection.value) isDraggingSelection.value = false
        dragDx.doubleValue = ZERO_DELTA
        dragDy.doubleValue = ZERO_DELTA
        resizePreviewBounds.value = null
    }

    fun reset() {
        clearLoop()
        clearDrag()
    }
}

/** Handles one single-pointer lasso loop, selection drag, or tap-outside clear gesture. */
internal class LassoGestureTracker(
    private val touchSlopProvider: () -> Float,
    private val viewportProvider: () -> Viewport,
    private val snapshotProvider: () -> LassoGestureSnapshot,
    private val callbacks: LassoGestureCallbacks,
) {
    private enum class Mode { NONE, DRAW_LASSO, DRAG_SELECTION, RESIZE_SELECTION }

    private var mode: Mode = Mode.NONE
    private var activeState: LassoOverlayState? = null
    private var downPx: Offset = Offset.Zero
    private var movedBeyondSlop: Boolean = false
    private var dragStartPageX: Double = ZERO_DELTA
    private var dragStartPageY: Double = ZERO_DELTA
    private var dragBounds: Bounds? = null
    private var dragIds: List<ElementId> = emptyList()
    private var hadSelection: Boolean = false
    private var resizeCorner: ResizeCorner? = null
    private var resizeLockAspect: Boolean = false

    fun start(positionPx: Offset, pageSize: IntSize) {
        cancel()
        if (pageSize.width <= 0 || pageSize.height <= 0) return
        val snapshot = snapshotProvider()
        val pagePoint = toClampedPagePoint(positionPx, pageSize, viewportProvider())
        activeState = snapshot.state
        downPx = positionPx
        movedBeyondSlop = false
        hadSelection = snapshot.selectedElementIds.isNotEmpty()
        val bounds = snapshot.selectedBounds
        val cornerHit = if (bounds != null && hadSelection) {
            hitTestResizeCorner(bounds, pagePoint.x, pagePoint.y)
        } else {
            null
        }
        val insideBox = bounds != null && hadSelection && isPointInsideSelectionBox(bounds, pagePoint.x, pagePoint.y)
        when {
            cornerHit != null && bounds != null -> {
                mode = Mode.RESIZE_SELECTION
                resizeCorner = cornerHit
                resizeLockAspect = snapshot.selectionContainsImage
                dragStartPageX = pagePoint.x
                dragStartPageY = pagePoint.y
                dragBounds = bounds
                dragIds = snapshot.selectedElementIds
                snapshot.state.resizePreviewBounds.value = bounds
            }

            insideBox -> {
                mode = Mode.DRAG_SELECTION
                dragStartPageX = pagePoint.x
                dragStartPageY = pagePoint.y
                dragBounds = bounds
                dragIds = snapshot.selectedElementIds
                snapshot.state.updateDrag(PageDelta(ZERO_DELTA, ZERO_DELTA))
            }

            else -> {
                mode = Mode.DRAW_LASSO
                snapshot.state.startLoop(pagePoint)
            }
        }
    }

    fun move(positionPx: Offset, pageSize: IntSize): Boolean {
        val state = activeState
        val valid = state != null &&
            snapshotProvider().state === state &&
            pageSize.width > 0 &&
            pageSize.height > 0
        if (!valid) {
            cancel()
            return false
        }
        val active = checkNotNull(state)
        if (!movedBeyondSlop && (positionPx - downPx).getDistance() > touchSlopProvider()) {
            movedBeyondSlop = true
        }
        val pagePoint = toClampedPagePoint(positionPx, pageSize, viewportProvider())
        return when (mode) {
            Mode.RESIZE_SELECTION -> {
                val bounds = dragBounds
                val corner = resizeCorner
                if (bounds != null && corner != null) {
                    active.resizePreviewBounds.value = ElementTransform.resizeBounds(
                        start = bounds,
                        corner = corner,
                        dx = pagePoint.x - dragStartPageX,
                        dy = pagePoint.y - dragStartPageY,
                        lockAspectRatio = resizeLockAspect,
                    )
                    true
                } else {
                    false
                }
            }

            Mode.DRAG_SELECTION -> {
                val bounds = dragBounds
                if (bounds != null) {
                    active.updateDrag(
                        StrokeTransform.clampDelta(bounds, pagePoint.x - dragStartPageX, pagePoint.y - dragStartPageY),
                    )
                    true
                } else {
                    false
                }
            }

            Mode.DRAW_LASSO -> {
                active.appendLoopPoint(pagePoint)
                true
            }

            Mode.NONE -> false
        }
    }

    fun finish(positionPx: Offset, pageSize: IntSize) {
        val state = activeState ?: return
        val snapshot = snapshotProvider()
        if (snapshot.state !== state || pageSize.width <= 0 || pageSize.height <= 0) {
            cancel()
            return
        }
        val pagePoint = toClampedPagePoint(positionPx, pageSize, viewportProvider())
        if (!movedBeyondSlop && (positionPx - downPx).getDistance() > touchSlopProvider()) {
            movedBeyondSlop = true
        }
        when (mode) {
            Mode.RESIZE_SELECTION -> finishResizeDrag(state, pagePoint)
            Mode.DRAG_SELECTION -> finishSelectionDrag(state, pagePoint)
            Mode.DRAW_LASSO -> finishLassoLoop(state, snapshot, pagePoint)
            Mode.NONE -> Unit
        }
        clearFields()
    }

    private fun finishResizeDrag(state: LassoOverlayState, pagePoint: StrokePoint) {
        val bounds = dragBounds
        val corner = resizeCorner
        val ids = dragIds
        state.clearDrag()
        if (bounds == null || corner == null || ids.isEmpty()) return
        val nextBounds = ElementTransform.resizeBounds(
            start = bounds,
            corner = corner,
            dx = pagePoint.x - dragStartPageX,
            dy = pagePoint.y - dragStartPageY,
            lockAspectRatio = resizeLockAspect,
        )
        if (nextBounds != bounds) {
            callbacks.onResizeSelectionCommit(ids, bounds, nextBounds)
        }
    }

    fun cancel() {
        activeState?.reset()
        clearFields()
    }

    private fun finishSelectionDrag(state: LassoOverlayState, pagePoint: StrokePoint) {
        val bounds = dragBounds
        val ids = dragIds
        state.clearDrag()
        if (bounds == null || ids.isEmpty()) return
        val clamped = StrokeTransform.clampDelta(
            bounds = bounds,
            dx = pagePoint.x - dragStartPageX,
            dy = pagePoint.y - dragStartPageY,
        )
        if (shouldCommitDragDelta(clamped)) {
            callbacks.onMoveSelectionCommit(ids, clamped.dx, clamped.dy)
        }
    }

    private fun finishLassoLoop(state: LassoOverlayState, snapshot: LassoGestureSnapshot, pagePoint: StrokePoint) {
        if (movedBeyondSlop) state.appendLoopPoint(pagePoint, minSpacingPageUnits = ZERO_DELTA)
        val polygon = state.polygon.value
        state.clearLoop()
        if (!movedBeyondSlop || polygon.size < MIN_POLYGON_POINTS) {
            if (hadSelection) callbacks.onSelectionChanged(emptyList())
            return
        }
        val hits = LassoHitTest.selectElements(snapshot.elements, polygon)
        if (hits != snapshot.selectedElementIds) {
            callbacks.onSelectionChanged(hits)
        }
    }

    private fun clearFields() {
        mode = Mode.NONE
        activeState = null
        downPx = Offset.Zero
        movedBeyondSlop = false
        dragStartPageX = ZERO_DELTA
        dragStartPageY = ZERO_DELTA
        dragBounds = null
        dragIds = emptyList()
        hadSelection = false
        resizeCorner = null
        resizeLockAspect = false
    }
}

internal fun isPointInsideSelectionBox(
    bounds: Bounds,
    pageX: Double,
    pageY: Double,
    paddingPageUnits: Double = SELECTION_BOX_PADDING_PAGE_UNITS,
): Boolean {
    val minX = bounds.x - paddingPageUnits
    val minY = bounds.y - paddingPageUnits
    val maxX = bounds.x + bounds.w + paddingPageUnits
    val maxY = bounds.y + bounds.h + paddingPageUnits
    return pageX in minX..maxX && pageY in minY..maxY
}

internal fun clampLassoPoint(pageX: Double, pageY: Double): StrokePoint = StrokePoint(
    x = pageX.coerceIn(ZERO_DELTA, Page.WIDTH),
    y = pageY.coerceIn(ZERO_DELTA, Page.HEIGHT),
    p = null,
    t = 0L,
)

internal fun shouldAppendLassoPoint(
    last: StrokePoint,
    next: StrokePoint,
    minSpacingPageUnits: Double = MIN_LASSO_POINT_SPACING_PAGE_UNITS,
): Boolean {
    val dx = next.x - last.x
    val dy = next.y - last.y
    return dx * dx + dy * dy >= minSpacingPageUnits * minSpacingPageUnits
}

internal fun shouldCommitDragDelta(
    delta: PageDelta,
    minDeltaPageUnits: Double = MIN_COMMIT_DELTA_PAGE_UNITS,
): Boolean = abs(delta.dx) >= minDeltaPageUnits || abs(delta.dy) >= minDeltaPageUnits

internal fun resolveSelectedElements(
    strokes: List<Element.Stroke>,
    selectedElementIds: List<ElementId>,
): List<Element.Stroke> {
    if (strokes.isEmpty() || selectedElementIds.isEmpty()) return emptyList()
    val idSet = selectedElementIds.toHashSet()
    return strokes.filter { it.id in idSet }
}

internal fun buildSelectedStrokePreviews(
    selectedElements: List<Element.Stroke>,
    palette: InkSurfacePalette,
): List<SelectedStrokePreview> = selectedElements.map { stroke ->
    val resolvedArgb = palette.resolveStrokeArgb(stroke.brush.color, stroke.brush.family)
    val baseColor = Color(resolvedArgb)
    val color = if (stroke.brush.family == BrushFamily.HIGHLIGHTER) {
        baseColor.copy(alpha = InkBrushes.WET_HIGHLIGHTER_ALPHA)
    } else {
        baseColor
    }
    val width = stroke.brush.size.toFloat()
    when {
        stroke.points.size == SINGLE_POINT_COUNT -> {
            val pt = stroke.points[0]
            SelectedStrokePreview(null, Offset(pt.x.toFloat(), pt.y.toFloat()), color, width)
        }

        stroke.points.size > SINGLE_POINT_COUNT -> {
            val path = Path().apply {
                moveTo(stroke.points[0].x.toFloat(), stroke.points[0].y.toFloat())
                for (i in 1 until stroke.points.size) {
                    lineTo(stroke.points[i].x.toFloat(), stroke.points[i].y.toFloat())
                }
            }
            SelectedStrokePreview(path, null, color, width)
        }

        else -> SelectedStrokePreview(null, null, color, width)
    }
}

internal class LassoOverlayBundle(
    val state: LassoOverlayState,
    val selectionBounds: Bounds?,
    val selectedPreviews: List<SelectedStrokePreview>,
    val scratchPath: Path,
)

@Suppress("LongParameterList")
internal fun DrawScope.drawLassoOverlay(bundle: LassoOverlayBundle, style: InkLassoStyle, viewport: Viewport) {
    if (size.width <= 0f || size.height <= 0f) return
    val scaleX = (size.width / Page.WIDTH.toFloat()) * viewport.zoom.toFloat()
    val scaleY = (size.height / Page.HEIGHT.toFloat()) * viewport.zoom.toFloat()
    val strokeWidthPx = style.strokeWidth.toPx()
    val dashEffect = PathEffect.dashPathEffect(floatArrayOf(style.dashLength.toPx(), style.dashGap.toPx()))
    val isDragging = bundle.state.isDraggingSelection.value
    val dx = if (isDragging) bundle.state.dragDx.doubleValue else ZERO_DELTA
    val dy = if (isDragging) bundle.state.dragDy.doubleValue else ZERO_DELTA

    val hasDragOffset = dx != ZERO_DELTA || dy != ZERO_DELTA
    if (isDragging && hasDragOffset && bundle.selectedPreviews.isNotEmpty()) {
        drawTranslatedStrokePreviews(bundle.selectedPreviews, viewport, dx, dy, scaleX, scaleY)
    }
    val resizePreview = bundle.state.resizePreviewBounds.value
    val activeBounds = resizePreview ?: bundle.selectionBounds
    if (activeBounds != null) {
        val boxDx = if (resizePreview != null) ZERO_DELTA else dx
        val boxDy = if (resizePreview != null) ZERO_DELTA else dy
        drawSelectionBox(activeBounds, boxDx, boxDy, viewport, scaleX, scaleY, style, strokeWidthPx, dashEffect)
    }
    val loop = bundle.state.polygon.value
    if (loop.size >= 2) {
        drawLassoLoop(loop, viewport, scaleX, scaleY, style, strokeWidthPx, dashEffect, bundle.scratchPath)
    }
}

private fun DrawScope.drawTranslatedStrokePreviews(
    previews: List<SelectedStrokePreview>,
    viewport: Viewport,
    dx: Double,
    dy: Double,
    scaleX: Float,
    scaleY: Float,
) {
    withTransform({
        scale(scaleX = scaleX, scaleY = scaleY, pivot = Offset.Zero)
        translate(left = (dx - viewport.originX).toFloat(), top = (dy - viewport.originY).toFloat())
    }) {
        previews.forEach { preview ->
            when {
                preview.path != null -> drawPath(
                    path = preview.path,
                    color = preview.color,
                    style = Stroke(width = preview.widthPageUnits, cap = StrokeCap.Round, join = StrokeJoin.Round),
                )

                preview.singlePoint != null -> drawCircle(
                    color = preview.color,
                    radius = preview.widthPageUnits / 2f,
                    center = preview.singlePoint,
                )
            }
        }
    }
}

@Suppress("LongParameterList")
private fun DrawScope.drawSelectionBox(
    bounds: Bounds,
    dx: Double,
    dy: Double,
    viewport: Viewport,
    scaleX: Float,
    scaleY: Float,
    style: InkLassoStyle,
    strokeWidthPx: Float,
    dashEffect: PathEffect,
) {
    val left = ((bounds.x + dx - SELECTION_BOX_PADDING_PAGE_UNITS - viewport.originX) * scaleX).toFloat()
    val top = ((bounds.y + dy - SELECTION_BOX_PADDING_PAGE_UNITS - viewport.originY) * scaleY).toFloat()
    val boxW = ((bounds.w + 2.0 * SELECTION_BOX_PADDING_PAGE_UNITS) * scaleX).toFloat()
    val boxH = ((bounds.h + 2.0 * SELECTION_BOX_PADDING_PAGE_UNITS) * scaleY).toFloat()
    val topLeft = Offset(left, top)
    val boxSize = Size(boxW, boxH)
    drawRect(color = style.selectionFillColor, topLeft = topLeft, size = boxSize)
    drawRect(
        color = style.selectionStrokeColor,
        topLeft = topLeft,
        size = boxSize,
        style = Stroke(width = strokeWidthPx, pathEffect = dashEffect),
    )
    val handleSizePx = style.resizeHandleVisualSize.toPx()
    val half = handleSizePx / 2f
    val handleStroke = Stroke(width = style.resizeHandleStrokeWidth.toPx())
    val corners = listOf(
        Offset(left, top),
        Offset(left + boxW, top),
        Offset(left, top + boxH),
        Offset(left + boxW, top + boxH),
    )
    corners.forEach { center ->
        val handleTopLeft = Offset(center.x - half, center.y - half)
        val handleSize = Size(handleSizePx, handleSizePx)
        drawRect(color = style.resizeHandleFillColor, topLeft = handleTopLeft, size = handleSize)
        drawRect(
            color = style.resizeHandleStrokeColor,
            topLeft = handleTopLeft,
            size = handleSize,
            style = handleStroke,
        )
    }
}

@Suppress("LongParameterList")
private fun DrawScope.drawLassoLoop(
    polygon: List<StrokePoint>,
    viewport: Viewport,
    scaleX: Float,
    scaleY: Float,
    style: InkLassoStyle,
    strokeWidthPx: Float,
    dashEffect: PathEffect,
    scratchPath: Path,
) {
    scratchPath.reset()
    scratchPath.moveTo(
        ((polygon[0].x - viewport.originX) * scaleX).toFloat(),
        ((polygon[0].y - viewport.originY) * scaleY).toFloat(),
    )
    for (i in 1 until polygon.size) {
        scratchPath.lineTo(
            ((polygon[i].x - viewport.originX) * scaleX).toFloat(),
            ((polygon[i].y - viewport.originY) * scaleY).toFloat(),
        )
    }
    if (polygon.size >= MIN_POLYGON_POINTS) {
        scratchPath.close()
        drawPath(path = scratchPath, color = style.lassoFillColor)
    }
    drawPath(
        path = scratchPath,
        color = style.lassoStrokeColor,
        style = Stroke(width = strokeWidthPx, cap = StrokeCap.Round, join = StrokeJoin.Round, pathEffect = dashEffect),
    )
}

private fun toClampedPagePoint(positionPx: Offset, pageSize: IntSize, viewport: Viewport): StrokePoint {
    val transform = InkPageTransform.fromViewport(
        viewport = viewport,
        widthPx = pageSize.width.toFloat(),
        heightPx = pageSize.height.toFloat(),
    )
    return clampLassoPoint(transform.toPageX(positionPx.x), transform.toPageY(positionPx.y))
}
