package com.chalkmate.core.ink.api

import android.view.MotionEvent
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.MutableIntState
import androidx.compose.runtime.MutableState
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.State
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Paint
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.ui.input.pointer.AwaitPointerEventScope
import androidx.compose.ui.input.pointer.PointerEvent
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.PointerId
import androidx.compose.ui.input.pointer.PointerInputScope
import androidx.compose.ui.input.pointer.changedToDownIgnoreConsumed
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.Layout
import androidx.compose.ui.layout.MeasurePolicy
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import androidx.ink.rendering.android.canvas.CanvasStrokeRenderer
import com.chalkmate.core.ink.internal.DEFAULT_SPOTLIGHT_RADIUS_UNITS
import com.chalkmate.core.ink.internal.DryPageBitmapCache
import com.chalkmate.core.ink.internal.DryPageDiskCache
import com.chalkmate.core.ink.internal.DryPageDrawNotifier
import com.chalkmate.core.ink.internal.DryPageImageKey
import com.chalkmate.core.ink.internal.DryStrokeCache
import com.chalkmate.core.ink.internal.LaserTrailMath
import com.chalkmate.core.ink.internal.LaserTrailPoint
import com.chalkmate.core.ink.internal.NonStrokeOverlay
import com.chalkmate.core.ink.internal.PresentDragMode
import com.chalkmate.core.ink.internal.PresentFocusOverlayState
import com.chalkmate.core.ink.internal.SyncDryPageLayer
import com.chalkmate.core.ink.internal.UNSET_TIMESTAMP_NANOS
import com.chalkmate.core.ink.internal.buildPageToCanvasAndroidMatrix
import com.chalkmate.core.ink.internal.drawDryPageFrame
import com.chalkmate.core.ink.internal.drawPageBackground
import com.chalkmate.core.ink.internal.drawPresentFocusOverlays
import com.chalkmate.core.ink.internal.dryPageImageKey
import com.chalkmate.core.ink.internal.notifyDryPageDrawn
import com.chalkmate.core.ink.internal.rememberInterleavedRuns
import com.chalkmate.core.ink.internal.rememberNonStrokeOverlay
import com.chalkmate.core.ink.internal.resolveDryPageBitmapSize
import com.chalkmate.core.ink.internal.resolvePresentDragMode
import com.chalkmate.core.ink.internal.tryDrawInterleavedSurface
import com.chalkmate.core.model.BoardId
import com.chalkmate.core.model.Element
import com.chalkmate.core.model.Page
import com.chalkmate.core.model.PageId
import com.chalkmate.core.model.Viewport
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.Dispatchers
import kotlin.math.roundToInt
import android.graphics.Matrix as AndroidMatrix

private val DEFAULT_LASER_CORE_WIDTH: Dp = 4.dp
private val DEFAULT_LASER_GLOW_WIDTH: Dp = 14.dp
private const val MIN_LASER_MOVE_PAGE_UNITS: Float = 0.5f

/**
 * Read-only Present-mode Ink surface fitted to `1600 x 900` page units (`S6-06`, `PR1`–`PR4`, Q3).
 *
 * Reuses the exact `PageBackgroundSpec`, [InkSurfacePalette], highlighter compositing
 * (`BlendMode.Modulate` light / `BlendMode.Screen` dark), and dry-page bitmap/disk caches used by
 * [InkDrawingSurface]. Never edits strokes, never emits any `CanvasOp`, and never touches Room.
 *
 * When [laserEnabled] is `true`, dragging draws an ephemeral fading trail (`~1.5 s` decay) in
 * local view state driven by `withFrameNanos` only while trail samples remain live (zero frame
 * callbacks when idle). The trail clears immediately whenever [page].id or [laserEnabled] changes,
 * or when the composable leaves composition. Quick single taps invoke [onCanvasTap] so Present
 * chrome can toggle cleanly.
 */
@Composable
fun InkPresentSurface(
    page: Page,
    palette: InkSurfacePalette,
    laserColor: Color,
    laserGlowColor: Color,
    modifier: Modifier = Modifier,
    laserEnabled: Boolean = false,
    laserCoreWidth: Dp = DEFAULT_LASER_CORE_WIDTH,
    laserGlowWidth: Dp = DEFAULT_LASER_GLOW_WIDTH,
    onCanvasTap: () -> Unit = {},
    onDryPageDrawn: (PageId?) -> Unit = {},
    strokeBuildDispatcher: CoroutineDispatcher = Dispatchers.Default,
    boardId: BoardId? = null,
    pageRevision: Long? = null,
    strokesLoaded: Boolean = true,
    paletteVersion: String = DEFAULT_PALETTE_VERSION,
    imageProvider: InkImageProvider? = null,
    spotlightEnabled: Boolean = false,
    curtainEnabled: Boolean = false,
    quickMarkupEnabled: Boolean = false,
    quickMarkupClearToken: Int = 0,
    quickMarkupColor: Color = laserColor,
    spotlightRadiusPageUnits: Float = DEFAULT_SPOTLIGHT_RADIUS_UNITS,
) {
    val holder = rememberPresentSurfaceHolder()
    val hostView = LocalView.current
    val drawNotifier = remember(hostView) {
        DryPageDrawNotifier(post = hostView::post, cancel = hostView::removeCallbacks)
    }
    DisposableEffect(drawNotifier) { onDispose { drawNotifier.dispose() } }

    val canvasSizeState = remember { mutableStateOf(IntSize.Zero) }
    val layerRevision = remember { mutableIntStateOf(0) }
    val strokes = remember(page.elements) { page.elements.filterIsInstance<Element.Stroke>() }
    val overlay = rememberNonStrokeOverlay(page.elements, palette, imageProvider)
    val interleavedRuns = rememberInterleavedRuns(page.elements, strokes)
    val latestOnDryPageDrawn = rememberUpdatedState(onDryPageDrawn)
    val latestOnCanvasTap = rememberUpdatedState(onCanvasTap)
    val trailState = rememberLaserTrailState(page.id, laserEnabled)
    val focusState = remember(page.id) { PresentFocusOverlayState() }
    LaunchedEffect(quickMarkupEnabled) {
        if (!quickMarkupEnabled) focusState.clearMarkup()
    }
    LaunchedEffect(quickMarkupClearToken) {
        if (quickMarkupClearToken > 0) focusState.clearMarkup()
    }

    SideEffect {
        holder.syncPageId(page.id)
        drawNotifier.updatePage(page.id)
    }

    val canvasSize = canvasSizeState.value
    val bitmapSize = remember(canvasSize) { resolveDryPageBitmapSize(canvasSize.width, canvasSize.height) }
    val pageToCanvasMatrix = remember(bitmapSize) { buildPageToCanvasAndroidMatrix(bitmapSize) }
    val diskImageKey = rememberPresentDiskImageKey(boardId, page, pageRevision, bitmapSize, palette, paletteVersion)
    SyncDryPageLayer(
        cache = holder.pageBitmapCache,
        pageId = page.id,
        canvasSize = canvasSize,
        palette = palette,
        pageToCanvasMatrix = pageToCanvasMatrix,
        diskImageKey = diskImageKey,
        visibleStrokes = strokes,
        strokesLoaded = strokesLoaded,
        allowFingerprintCache = pageRevision == null,
        strokeBuildDispatcher = strokeBuildDispatcher,
        layerRevision = layerRevision,
        pageBackground = page.background,
    )
    val activeDragMode = resolvePresentDragMode(quickMarkupEnabled, curtainEnabled, spotlightEnabled, laserEnabled)
    PresentSurfaceLayout(
        holder, drawNotifier, page, strokes, overlay, palette, canvasSizeState, pageToCanvasMatrix, layerRevision,
        strokesLoaded, diskImageKey, trailState, focusState, activeDragMode, laserEnabled, laserColor, laserGlowColor,
        laserCoreWidth, laserGlowWidth, spotlightEnabled, spotlightRadiusPageUnits, curtainEnabled, quickMarkupColor,
        latestOnDryPageDrawn, latestOnCanvasTap, interleavedRuns, modifier,
    )
}

@Composable
private fun rememberLaserTrailState(pageId: PageId, laserEnabled: Boolean): LaserTrailState {
    // Keying on (pageId, laserEnabled) clears any in-flight trail synchronously on page or toggle change.
    val trailState = remember(pageId, laserEnabled) { LaserTrailState() }
    val hasTrailPoints by remember(trailState) { derivedStateOf { trailState.points.value.isNotEmpty() } }
    LaunchedEffect(trailState, hasTrailPoints) {
        if (!hasTrailPoints) return@LaunchedEffect
        while (trailState.advanceFrame(withFrameNanos { it })) {
            // Keep requesting frames only while at least one laser sample remains live.
        }
    }
    return trailState
}

@Suppress("LongParameterList")
@Composable
private fun rememberPresentDiskImageKey(
    boardId: BoardId?,
    page: Page,
    pageRevision: Long?,
    canvasSize: IntSize,
    palette: InkSurfacePalette,
    paletteVersion: String,
): DryPageImageKey? = remember(
    boardId,
    page.id,
    pageRevision,
    canvasSize,
    palette,
    paletteVersion,
    page.background,
) {
    pageRevision?.let {
        dryPageImageKey(
            boardId = boardId,
            pageId = page.id,
            pageRevision = it,
            widthPx = canvasSize.width,
            heightPx = canvasSize.height,
            palette = palette,
            paletteVersion = paletteVersion,
            background = page.background,
        )
    }
}

@Suppress("LongParameterList")
@Composable
private fun PresentSurfaceLayout(
    holder: PresentSurfaceStateHolder,
    drawNotifier: DryPageDrawNotifier,
    page: Page,
    strokes: List<Element.Stroke>,
    overlay: NonStrokeOverlay,
    palette: InkSurfacePalette,
    canvasSizeState: MutableState<IntSize>,
    pageToCanvasMatrix: AndroidMatrix,
    layerRevision: MutableIntState,
    strokesLoaded: Boolean,
    diskImageKey: DryPageImageKey?,
    trailState: LaserTrailState,
    focusState: PresentFocusOverlayState,
    activeDragMode: PresentDragMode,
    laserEnabled: Boolean,
    laserColor: Color,
    laserGlowColor: Color,
    laserCoreWidth: Dp,
    laserGlowWidth: Dp,
    spotlightEnabled: Boolean,
    spotlightRadiusPageUnits: Float,
    curtainEnabled: Boolean,
    quickMarkupColor: Color,
    latestOnDryPageDrawn: State<(PageId?) -> Unit>,
    latestOnCanvasTap: State<() -> Unit>,
    interleavedRuns: List<com.chalkmate.core.ink.internal.ZOrderRun>?,
    modifier: Modifier = Modifier,
) {
    val canvasSize = canvasSizeState.value
    Layout(
        modifier = modifier
            .clipToBounds()
            .onSizeChanged { canvasSizeState.value = it }
            .drawBehind {
                val w = size.width.roundToInt()
                val h = size.height.roundToInt()
                val nativeCanvas = drawContext.canvas.nativeCanvas
                if (tryDrawInterleavedSurface(
                        drawContext.canvas, interleavedRuns, strokesLoaded, w, h, page.background, palette,
                        Viewport.FIT, holder.strokeCache, holder.renderer, holder.saveLayerPaint, overlay.imageProvider,
                    )
                ) {
                    notifyDryPageDrawn(drawNotifier, holder.pageBitmapCache, page.id, latestOnDryPageDrawn)
                } else {
                    if (layerRevision.intValue >= 0 && drawDryPageFrame(
                            holder.pageBitmapCache, holder.renderer, holder.saveLayerPaint, page.id, w, h, palette,
                            strokes, canvasSize, pageToCanvasMatrix, strokesLoaded, diskImageKey, nativeCanvas,
                            page.background,
                        ) { drawPageBackground(nativeCanvas, page.background, palette, w, h) }
                    ) {
                        notifyDryPageDrawn(drawNotifier, holder.pageBitmapCache, page.id, latestOnDryPageDrawn)
                    }
                    if (strokesLoaded) overlay.drawIfReady(nativeCanvas, w, h, Viewport.FIT)
                }
                if (laserEnabled) {
                    drawLaserTrail(
                        points = trailState.points.value,
                        nowNanos = trailState.nowNanos.longValue,
                        laserColor = laserColor,
                        laserGlowColor = laserGlowColor,
                        coreWidthPx = laserCoreWidth.toPx(),
                        glowWidthPx = laserGlowWidth.toPx(),
                    )
                }
                drawPresentFocusOverlays(
                    focusState,
                    spotlightEnabled,
                    spotlightRadiusPageUnits,
                    curtainEnabled,
                    quickMarkupColor,
                )
            }
            .pointerInput(page.id, activeDragMode, trailState, focusState) {
                handlePresentPointerInput(
                    dragMode = activeDragMode,
                    trailState = trailState,
                    focusState = focusState,
                    onCanvasTap = { latestOnCanvasTap.value() },
                )
            },
        content = {},
        measurePolicy = EmptyPresentMeasurePolicy,
    )
}

private val EmptyPresentMeasurePolicy = MeasurePolicy { _, constraints ->
    val width = if (constraints.hasBoundedWidth) constraints.maxWidth else constraints.minWidth
    val height = if (constraints.hasBoundedHeight) constraints.maxHeight else constraints.minHeight
    layout(width, height) {}
}

@Composable
private fun rememberPresentSurfaceHolder(): PresentSurfaceStateHolder {
    val context = LocalContext.current
    val cacheDir = remember(context) { context.cacheDir }
    val diskCache = remember(cacheDir) { DryPageDiskCache(cacheDir) }
    val holder = remember(diskCache) { PresentSurfaceStateHolder(diskCache) }
    DisposableEffect(holder) {
        onDispose { holder.pageBitmapCache.dispose() }
    }
    return holder
}

private class PresentSurfaceStateHolder(diskCache: DryPageDiskCache) {
    val renderer: CanvasStrokeRenderer = CanvasStrokeRenderer.create()
    val strokeCache: DryStrokeCache = DryStrokeCache()
    val pageBitmapCache: DryPageBitmapCache = DryPageBitmapCache(strokeCache, diskCache = diskCache)
    val saveLayerPaint: Paint = Paint()
    private var observedPageId: PageId? = null

    fun syncPageId(pageId: PageId) {
        val prev = observedPageId
        if (prev != null && prev != pageId) {
            pageBitmapCache.onPageChanged(pageId)
        }
        observedPageId = pageId
    }
}

private class LaserTrailState {
    val points = mutableStateOf<List<LaserTrailPoint>>(emptyList())
    val nowNanos = mutableLongStateOf(0L)

    fun addSample(pageX: Float, pageY: Float, isStrokeStart: Boolean) {
        points.value = LaserTrailMath.append(
            points = points.value,
            point = LaserTrailPoint(
                x = pageX,
                y = pageY,
                timestampNanos = UNSET_TIMESTAMP_NANOS,
                isStrokeStart = isStrokeStart,
            ),
            minSpacingPageUnits = if (isStrokeStart) 0f else MIN_LASER_MOVE_PAGE_UNITS,
        )
    }

    /** Stamps new points against [frameNanos], prunes expired ones, and returns whether more frames are needed. */
    fun advanceFrame(frameNanos: Long): Boolean {
        nowNanos.longValue = frameNanos
        val stamped = LaserTrailMath.stampUnset(points.value, frameNanos)
        val live = LaserTrailMath.pruneExpired(stamped, frameNanos)
        if (live !== points.value) {
            points.value = live
        }
        return live.isNotEmpty()
    }
}

private fun DrawScope.drawLaserTrail(
    points: List<LaserTrailPoint>,
    nowNanos: Long,
    laserColor: Color,
    laserGlowColor: Color,
    coreWidthPx: Float,
    glowWidthPx: Float,
) {
    if (points.isEmpty() || size.width <= 0f || size.height <= 0f) return
    val scaleX = size.width / Page.WIDTH.toFloat()
    val scaleY = size.height / Page.HEIGHT.toFloat()
    drawLaserPass(points, nowNanos, scaleX, scaleY, laserGlowColor, glowWidthPx)
    drawLaserPass(points, nowNanos, scaleX, scaleY, laserColor, coreWidthPx)
}

private fun DrawScope.drawLaserPass(
    points: List<LaserTrailPoint>,
    nowNanos: Long,
    scaleX: Float,
    scaleY: Float,
    baseColor: Color,
    strokeWidthPx: Float,
) {
    val radius = strokeWidthPx / 2f
    for (i in points.indices) {
        val current = points[i]
        val alpha = LaserTrailMath.alphaAt(current, nowNanos)
        if (alpha <= 0f) continue
        val scaledColor = baseColor.copy(alpha = baseColor.alpha * alpha)
        val currentOffset = Offset(current.x * scaleX, current.y * scaleY)
        val previous = if (i > 0 && !current.isStrokeStart) points[i - 1] else null
        if (previous == null) {
            drawCircle(color = scaledColor, radius = radius, center = currentOffset)
        } else {
            val prevOffset = Offset(previous.x * scaleX, previous.y * scaleY)
            drawLine(
                color = scaledColor,
                start = prevOffset,
                end = currentOffset,
                strokeWidth = strokeWidthPx,
                cap = StrokeCap.Round,
            )
        }
    }
}

private suspend fun PointerInputScope.handlePresentPointerInput(
    dragMode: PresentDragMode,
    trailState: LaserTrailState,
    focusState: PresentFocusOverlayState,
    onCanvasTap: () -> Unit,
) {
    val touchSlop = viewConfiguration.touchSlop
    val longPressTimeoutMs = viewConfiguration.longPressTimeoutMillis
    awaitPointerEventScope {
        while (true) {
            awaitNextPresentGesture(dragMode, trailState, focusState, touchSlop, longPressTimeoutMs, onCanvasTap)
        }
    }
}

private suspend fun AwaitPointerEventScope.awaitNextPresentGesture(
    dragMode: PresentDragMode,
    trailState: LaserTrailState,
    focusState: PresentFocusOverlayState,
    touchSlop: Float,
    longPressTimeoutMs: Long,
    onCanvasTap: () -> Unit,
) {
    val downEvent = awaitPointerEvent(PointerEventPass.Main)
    val primaryDown = downEvent.changes.firstOrNull { it.changedToDownIgnoreConsumed() } ?: return
    if (!isInsideCanvas(primaryDown.position, size)) return
    val tracker = PresentGestureTracker(
        pointerId = primaryDown.id,
        downPos = primaryDown.position,
        downTimeMs = primaryDown.uptimeMillis,
        isTapCandidate = downEvent.changes.count { it.pressed } == 1,
        touchSlop = touchSlop,
        longPressTimeoutMs = longPressTimeoutMs,
    )
    primaryDown.consume()
    applyDragSample(dragMode, trailState, focusState, primaryDown.position, size, isStart = true)

    var tracking = true
    while (tracking) {
        val event = awaitPointerEvent(PointerEventPass.Main)
        tracking = tracker.processEvent(event, size, dragMode, trailState, focusState, onCanvasTap)
    }
}

private class PresentGestureTracker(
    private val pointerId: PointerId,
    private val downPos: Offset,
    private val downTimeMs: Long,
    private var isTapCandidate: Boolean,
    private val touchSlop: Float,
    private val longPressTimeoutMs: Long,
) {
    @Suppress("LongParameterList")
    fun processEvent(
        event: PointerEvent,
        size: IntSize,
        dragMode: PresentDragMode,
        trailState: LaserTrailState,
        focusState: PresentFocusOverlayState,
        onCanvasTap: () -> Unit,
    ): Boolean {
        val activeChange = event.changes.firstOrNull { it.id == pointerId }
        val isCanceled = event.motionEvent?.actionMasked == MotionEvent.ACTION_CANCEL
        return if (activeChange == null || isCanceled) {
            false
        } else {
            if (event.changes.count { it.pressed } > 1) isTapCandidate = false
            if ((activeChange.position - downPos).getDistance() > touchSlop) isTapCandidate = false
            if (activeChange.pressed && isInsideCanvas(activeChange.position, size)) {
                applyDragSample(dragMode, trailState, focusState, activeChange.position, size, isStart = false)
            }
            activeChange.consume()
            if (
                !activeChange.pressed &&
                isTapCandidate &&
                (activeChange.uptimeMillis - downTimeMs) < longPressTimeoutMs
            ) {
                onCanvasTap()
            }
            activeChange.pressed
        }
    }
}

@Suppress("LongParameterList")
private fun applyDragSample(
    dragMode: PresentDragMode,
    trailState: LaserTrailState,
    focusState: PresentFocusOverlayState,
    position: Offset,
    size: IntSize,
    isStart: Boolean,
) {
    if (size.width <= 0 || size.height <= 0 || dragMode == PresentDragMode.NONE) return
    val transform = InkPageTransform.fromCanvasSize(size.width.toFloat(), size.height.toFloat())
    val pageX = transform.toPageX(position.x).toFloat()
    val pageY = transform.toPageY(position.y).toFloat()
    when (dragMode) {
        PresentDragMode.NONE -> Unit
        PresentDragMode.LASER -> trailState.addSample(pageX, pageY, isStart)
        PresentDragMode.SPOTLIGHT -> if (!isStart) focusState.moveSpotlight(pageX, pageY)
        PresentDragMode.CURTAIN -> if (!isStart) focusState.moveCurtain(pageY)
        PresentDragMode.QUICK_MARKUP -> focusState.addMarkupSample(pageX, pageY, isStart)
    }
}

private fun isInsideCanvas(position: Offset, size: IntSize): Boolean = size.width > 0 &&
    size.height > 0 &&
    position.x in 0f..size.width.toFloat() &&
    position.y in 0f..size.height.toFloat()
