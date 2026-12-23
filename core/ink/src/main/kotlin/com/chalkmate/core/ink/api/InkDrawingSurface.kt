package com.chalkmate.core.ink.api

import android.os.SystemClock
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.MutableIntState
import androidx.compose.runtime.MutableState
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.State
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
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
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.Layout
import androidx.compose.ui.layout.MeasurePolicy
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import androidx.ink.authoring.compose.InProgressStrokes
import androidx.ink.rendering.android.canvas.CanvasStrokeRenderer
import com.chalkmate.core.ink.internal.DryPageBitmapCache
import com.chalkmate.core.ink.internal.DryPageDiskCache
import com.chalkmate.core.ink.internal.DryPageDrawNotifier
import com.chalkmate.core.ink.internal.DryPageImageKey
import com.chalkmate.core.ink.internal.DryStrokeCache
import com.chalkmate.core.ink.internal.ElementOverlayParams
import com.chalkmate.core.ink.internal.ElementToolOverlayHost
import com.chalkmate.core.ink.internal.EraseGestureListener
import com.chalkmate.core.ink.internal.EraseSnapshot
import com.chalkmate.core.ink.internal.LassoGestureCallbacks
import com.chalkmate.core.ink.internal.LassoGestureSnapshot
import com.chalkmate.core.ink.internal.LassoOverlayBundle
import com.chalkmate.core.ink.internal.LassoOverlayState
import com.chalkmate.core.ink.internal.NonStrokeOverlay
import com.chalkmate.core.ink.internal.PendingStroke
import com.chalkmate.core.ink.internal.StrokeHandoff
import com.chalkmate.core.ink.internal.SurfaceViewportGestureCallbacks
import com.chalkmate.core.ink.internal.SyncDryPageLayer
import com.chalkmate.core.ink.internal.SyncZoomedDryPageLayer
import com.chalkmate.core.ink.internal.ViewportGestureCallbacks
import com.chalkmate.core.ink.internal.ZoomedDryPageCache
import com.chalkmate.core.ink.internal.buildPageToCanvasAndroidMatrix
import com.chalkmate.core.ink.internal.buildPointerToPageMatrix
import com.chalkmate.core.ink.internal.buildSelectedStrokePreviews
import com.chalkmate.core.ink.internal.drawActivePageFrame
import com.chalkmate.core.ink.internal.drawLassoOverlay
import com.chalkmate.core.ink.internal.drawPageBackground
import com.chalkmate.core.ink.internal.dryPageImageKey
import com.chalkmate.core.ink.internal.guardInkAndEraserInput
import com.chalkmate.core.ink.internal.notifyDryPageDrawn
import com.chalkmate.core.ink.internal.rememberAllSelectableElements
import com.chalkmate.core.ink.internal.rememberNonStrokeOverlay
import com.chalkmate.core.ink.internal.rememberViewportGestureState
import com.chalkmate.core.ink.internal.resolveDryPageBitmapSize
import com.chalkmate.core.ink.internal.resolveSelectedElements
import com.chalkmate.core.ink.internal.resolveStrokeArgb
import com.chalkmate.core.model.BoardId
import com.chalkmate.core.model.Bounds
import com.chalkmate.core.model.ColorToken
import com.chalkmate.core.model.Element
import com.chalkmate.core.model.ElementId
import com.chalkmate.core.model.PageBackground
import com.chalkmate.core.model.PageId
import com.chalkmate.core.model.ShapeKind
import com.chalkmate.core.model.StrokeTransform
import com.chalkmate.core.model.Ulid
import com.chalkmate.core.model.Viewport
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import java.util.IdentityHashMap
import kotlin.math.roundToInt
import android.graphics.Matrix as AndroidMatrix
import androidx.ink.brush.Brush as InkBrush
import androidx.ink.strokes.Stroke as InkStroke
import com.chalkmate.core.model.BrushFamily as ModelBrushFamily

private const val MAX_STARTED_BRUSH_META: Int = 64

/**
 * How long a finished stroke or an erased stroke may wait for the caller's [InkDrawingSurface]
 * `strokes` to catch up. Room writes take milliseconds; if the change never arrives (the write was
 * rejected, or a fast undo landed before a recomposition), the surface stops showing its local copy.
 */
internal const val HANDOFF_TIMEOUT_MS: Long = 1_000L

/** Default colour-token version folded into revision-keyed saved page images (`F6`). */
const val DEFAULT_PALETTE_VERSION: String = "1"
private const val FALLBACK_INK_TOKEN: String = "ink.default"
private const val FALLBACK_HIGHLIGHT_TOKEN: String = "highlight.yellow"
private val IDENTITY_COMPOSE_MATRIX: Matrix = Matrix()
private val DEFAULT_PAGE_ID: PageId = PageId("p_default")
private val DefaultElementIdProvider: () -> ElementId = {
    ElementId(ElementId.PREFIX + Ulid.generate())
}

private val DEFAULT_LASSO_STROKE_COLOR: Color = Color(0xFF2563EB)
private val DEFAULT_LASSO_FILL_COLOR: Color = DEFAULT_LASSO_STROKE_COLOR.copy(alpha = 0.12f)
private val DEFAULT_SELECTION_STROKE_COLOR: Color = Color(0xFF1D4ED8)
private val DEFAULT_SELECTION_FILL_COLOR: Color = DEFAULT_SELECTION_STROKE_COLOR.copy(alpha = 0.08f)
private val DEFAULT_LASSO_STROKE_WIDTH: Dp = 2.dp
private val DEFAULT_LASSO_DASH_LENGTH: Dp = 8.dp
private val DEFAULT_LASSO_DASH_GAP: Dp = 6.dp
private val DEFAULT_HANDLE_VISUAL_SIZE: Dp = 12.dp
private val DEFAULT_HANDLE_STROKE_WIDTH: Dp = 2.dp
private val DEFAULT_HANDLE_TOUCH_TARGET: Dp = 48.dp

/** Active shape tool configuration passed to [InkDrawingSurface] for draw-phase shape previews (`EL1`). */
@Immutable
data class InkShapeTool(
    val kind: ShapeKind,
    val strokeColor: ColorToken,
    val fillColor: ColorToken? = null,
    val strokeWidth: Double = 4.0,
)

/**
 * Colours and stroke widths for the draw-phase lasso overlay (`S6-06`, `S7-07`, `LS1`, `LS2`, `LS6`).
 *
 * Passed into [InkDrawingSurface] so `core:ink` remains decoupled from `core:designsystem`
 * (`ADR 0007`). Callers should forward `ChalkmateTheme.colors.board` tokens.
 */
@Immutable
data class InkLassoStyle(
    val lassoStrokeColor: Color = DEFAULT_LASSO_STROKE_COLOR,
    val lassoFillColor: Color = DEFAULT_LASSO_FILL_COLOR,
    val selectionStrokeColor: Color = DEFAULT_SELECTION_STROKE_COLOR,
    val selectionFillColor: Color = DEFAULT_SELECTION_FILL_COLOR,
    val strokeWidth: Dp = DEFAULT_LASSO_STROKE_WIDTH,
    val dashLength: Dp = DEFAULT_LASSO_DASH_LENGTH,
    val dashGap: Dp = DEFAULT_LASSO_DASH_GAP,
    val resizeHandleFillColor: Color = Color.White,
    val resizeHandleStrokeColor: Color = DEFAULT_SELECTION_STROKE_COLOR,
    val resizeHandleVisualSize: Dp = DEFAULT_HANDLE_VISUAL_SIZE,
    val resizeHandleStrokeWidth: Dp = DEFAULT_HANDLE_STROKE_WIDTH,
    val resizeHandleTouchTarget: Dp = DEFAULT_HANDLE_TOUCH_TARGET,
)

/**
 * Resolved theme palette passed into [InkDrawingSurface] so `core:ink` remains decoupled from
 * `core:designsystem` (`ADR 0007`).
 */
@Immutable
data class InkSurfacePalette(
    val pageColor: Color,
    val isDarkTheme: Boolean,
    val strokeColors: Map<String, Color>,
    val patternLineColor: Color = Color.Unspecified,
    val patternDotColor: Color = Color.Unspecified,
    val placeholderColors: InkPlaceholderColors = InkPlaceholderColors.defaultFor(isDarkTheme),
)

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
 *
 * [onStrokesFinished] receives the page each stroke started on, which can differ from the current
 * [pageId] if the page changed mid-stroke. Write the strokes to that page.
 *
 * The eraser hides the strokes it touches while dragging and calls [onEraseHits] once, when the
 * finger or stylus lifts. A gesture the system cancels restores them and reports nothing.
 *
 * Finished strokes stay drawn from a local copy, and erased strokes stay hidden, until [strokes]
 * reflects the change, or for at most [HANDOFF_TIMEOUT_MS].
 *
 * When [stylusOnly] is `true`, only `TOOL_TYPE_STYLUS`, `TOOL_TYPE_ERASER`, and `TOOL_TYPE_MOUSE`
 * pointers may start wet ink or erase on the page; finger and unknown touches are consumed before
 * `InProgressStrokes` sees them and reported via [onFingerIgnored] on their initial down event.
 *
 * [onDryPageDrawn] fires once per page load or page change after `drawDryPage` finishes drawing
 * every dry stroke on [pageId] (including empty pages), or once a matching saved page image is
 * drawn while [strokesLoaded] is `false`, posted after the draw traversal completes (`F5`).
 *
 * When [pageRevision] is supplied and [strokesLoaded] is `false`, the surface disables pointer
 * input (`Q6`), loads the saved page image matching `(boardId, pageId, pageRevision, size, palette,
 * paletteVersion)` off the main thread without decoding strokes, and adopts it without flickering
 * or rebuilding once [strokesLoaded] becomes `true` (`F5`, `F6`, `F7`).
 *
 * When [lassoEnabled] is `true`, single-pointer drags draw a freehand lasso loop (or translate the
 * active [selectedElementIds] box when starting inside it) in draw phase without rebuilding Ink
 * meshes or writing on move frames; lifting commits via [onSelectionChanged] or
 * [onMoveSelectionCommit]. Tapping outside the selection clears it.
 */
@Suppress("LongParameterList")
@Composable
fun InkDrawingSurface(
    strokes: List<Element.Stroke>,
    tool: InkSurfaceTool,
    palette: InkSurfacePalette,
    onStrokesFinished: (PageId, List<Element.Stroke>) -> Unit,
    onEraseHits: (List<ElementId>) -> Unit,
    modifier: Modifier = Modifier,
    pageId: PageId = DEFAULT_PAGE_ID,
    idProvider: () -> ElementId = DefaultElementIdProvider,
    maskPath: Path? = null,
    stylusOnly: Boolean = false,
    onFingerIgnored: () -> Unit = {},
    onDryPageDrawn: (PageId?) -> Unit = {},
    strokeBuildDispatcher: CoroutineDispatcher = Dispatchers.Default,
    boardId: BoardId? = null,
    pageRevision: Long? = null,
    strokesLoaded: Boolean = true,
    paletteVersion: String = DEFAULT_PALETTE_VERSION,
    viewport: Viewport = Viewport.FIT,
    onViewportChange: (Viewport) -> Unit = {},
    pageBackground: PageBackground = PageBackground.PLAIN,
    lassoEnabled: Boolean = false,
    selectedElementIds: List<ElementId> = emptyList(),
    lassoStyle: InkLassoStyle = InkLassoStyle(),
    onSelectionChanged: (List<ElementId>) -> Unit = {},
    onMoveSelectionCommit: (elementIds: List<ElementId>, dx: Double, dy: Double) -> Unit = { _, _, _ -> },
    elements: List<Element> = strokes,
    imageProvider: InkImageProvider? = null,
    shapeTool: InkShapeTool? = null,
    onShapeCreated: (ShapeKind, Bounds) -> Unit = { _, _ -> },
    textTapEnabled: Boolean = false,
    onPageTap: (x: Double, y: Double, tappedElementId: ElementId?) -> Unit = { _, _, _ -> },
    onResizeSelectionCommit: (elementIds: List<ElementId>, fromBounds: Bounds, toBounds: Bounds) -> Unit =
        { _, _, _ -> },
) {
    val holder = rememberInkSurfaceHolder()
    val hostView = LocalView.current
    val drawNotifier = remember(hostView) { DryPageDrawNotifier(hostView::post, hostView::removeCallbacks) }
    DisposableEffect(drawNotifier) { onDispose { drawNotifier.dispose() } }
    val canvasSizeState = remember { mutableStateOf(IntSize.Zero) }
    val layerRevision = remember { mutableIntStateOf(0) }
    val (gestureViewportState, isGestureActiveState) = rememberViewportGestureState(viewport)
    EvictSettledHandoffs(strokes = strokes, pageId = pageId, holder = holder, drawNotifier = drawNotifier)
    ExpireStaleHandoffs(handoff = holder.handoff)
    val visibleStrokes = holder.handoff.visibleStrokes(strokes, pageId)
    val erasableStrokes = holder.handoff.erasableStrokes(strokes)
    val overlay = rememberNonStrokeOverlay(elements, palette, imageProvider)
    val allSelectable = rememberAllSelectableElements(visibleStrokes, overlay.elements)
    val lassoBundle =
        holder.rememberLassoOverlay(pageId, lassoEnabled, visibleStrokes, allSelectable, selectedElementIds, palette)
    val overlayParams = remember(shapeTool, textTapEnabled, onShapeCreated, onPageTap) {
        ElementOverlayParams(shapeTool, textTapEnabled, onShapeCreated, onPageTap)
    }
    val wetBrush = remember(tool, palette, lassoEnabled) {
        if (lassoEnabled) null else createWetBrushForTool(tool, palette)
    }
    val latestCallbacks = rememberUpdatedInkCallbacks(
        tool, wetBrush, pageId, palette, idProvider, erasableStrokes, allSelectable,
        stylusOnly, strokesLoaded, viewport,
        lassoEnabled, selectedElementIds, lassoBundle.selectionBounds, lassoBundle.state,
        onStrokesFinished, onEraseHits, onFingerIgnored, onDryPageDrawn, onViewportChange,
        onSelectionChanged, onMoveSelectionCommit, onResizeSelectionCommit,
    )
    val canvasSize = canvasSizeState.value
    val bitmapSize = remember(canvasSize) { resolveDryPageBitmapSize(canvasSize.width, canvasSize.height) }
    val pageToCanvasMatrix = remember(bitmapSize) { buildPageToCanvasAndroidMatrix(bitmapSize) }
    val diskImageKey = rememberDiskImageKey(
        boardId,
        pageId,
        pageRevision,
        bitmapSize,
        palette,
        paletteVersion,
        pageBackground,
    )?.takeUnless { visibleStrokes !== strokes }
    if (viewport.isFit) {
        SyncDryPageLayer(
            holder.pageBitmapCache, pageId, canvasSize, palette, pageToCanvasMatrix, diskImageKey,
            visibleStrokes, strokesLoaded, pageRevision == null, strokeBuildDispatcher, layerRevision, pageBackground,
        )
    }
    SyncZoomedDryPageLayer(
        holder.zoomedPageCache, pageId, canvasSize, palette, viewport, gestureViewportState, isGestureActiveState,
        visibleStrokes, strokesLoaded, strokeBuildDispatcher, layerRevision, pageBackground,
    )
    InkSurfaceLayout(
        holder, drawNotifier, latestCallbacks, pageId, visibleStrokes, overlay, wetBrush,
        palette, maskPath, canvasSizeState, pageToCanvasMatrix, layerRevision, strokesLoaded, diskImageKey, viewport,
        gestureViewportState, isGestureActiveState, pageBackground, lassoEnabled, lassoStyle, lassoBundle,
        overlayParams, modifier,
    )
}

@Suppress("LongParameterList")
@Composable
private fun rememberDiskImageKey(
    boardId: BoardId?,
    pageId: PageId,
    pageRevision: Long?,
    canvasSize: IntSize,
    palette: InkSurfacePalette,
    paletteVersion: String,
    pageBackground: PageBackground,
): DryPageImageKey? = remember(boardId, pageId, pageRevision, canvasSize, palette, paletteVersion, pageBackground) {
    pageRevision?.let {
        dryPageImageKey(
            boardId,
            pageId,
            it,
            canvasSize.width,
            canvasSize.height,
            palette,
            paletteVersion,
            pageBackground,
        )
    }
}

@Composable
private fun rememberInkSurfaceHolder(): InkSurfaceStateHolder {
    val context = LocalContext.current
    val cacheDir = remember(context) { context.cacheDir }
    val diskCache = remember(cacheDir) { DryPageDiskCache(cacheDir) }
    val holder = remember(diskCache) { InkSurfaceStateHolder(diskCache = diskCache) }
    DisposableEffect(holder) {
        onDispose {
            holder.pageBitmapCache.dispose()
            holder.zoomedPageCache.dispose()
        }
    }
    return holder
}

@Suppress("LongParameterList")
@Composable
private fun rememberUpdatedInkCallbacks(
    tool: InkSurfaceTool,
    wetBrush: InkBrush?,
    pageId: PageId,
    palette: InkSurfacePalette,
    idProvider: () -> ElementId,
    erasableStrokes: List<Element.Stroke>,
    selectableElements: List<Element>,
    stylusOnly: Boolean,
    strokesLoaded: Boolean,
    viewport: Viewport,
    lassoEnabled: Boolean,
    selectedElementIds: List<ElementId>,
    selectionBounds: Bounds?,
    lassoState: LassoOverlayState,
    onStrokesFinished: (PageId, List<Element.Stroke>) -> Unit,
    onEraseHits: (List<ElementId>) -> Unit,
    onFingerIgnored: () -> Unit,
    onDryPageDrawn: (PageId?) -> Unit,
    onViewportChange: (Viewport) -> Unit,
    onSelectionChanged: (List<ElementId>) -> Unit,
    onMoveSelectionCommit: (List<ElementId>, Double, Double) -> Unit,
    onResizeSelectionCommit: (List<ElementId>, Bounds, Bounds) -> Unit,
): InkSurfaceCallbacks {
    val latestTool = rememberUpdatedState(tool)
    val latestWetBrush = rememberUpdatedState(wetBrush)
    val latestPageId = rememberUpdatedState(pageId)
    val latestPalette = rememberUpdatedState(palette)
    val latestIdProvider = rememberUpdatedState(idProvider)
    val latestErasableStrokes = rememberUpdatedState(erasableStrokes)
    val latestSelectableElements = rememberUpdatedState(selectableElements)
    val latestStylusOnly = rememberUpdatedState(stylusOnly)
    val latestStrokesLoaded = rememberUpdatedState(strokesLoaded)
    val latestViewport = rememberUpdatedState(viewport)
    val latestLassoEnabled = rememberUpdatedState(lassoEnabled)
    val latestSelectedIds = rememberUpdatedState(selectedElementIds)
    val latestSelectionBounds = rememberUpdatedState(selectionBounds)
    val latestLassoState = rememberUpdatedState(lassoState)
    val latestOnStrokesFinished = rememberUpdatedState(onStrokesFinished)
    val latestOnEraseHits = rememberUpdatedState(onEraseHits)
    val latestOnFingerIgnored = rememberUpdatedState(onFingerIgnored)
    val latestOnDryPageDrawn = rememberUpdatedState(onDryPageDrawn)
    val latestOnViewportChange = rememberUpdatedState(onViewportChange)
    val latestOnSelectionChanged = rememberUpdatedState(onSelectionChanged)
    val latestOnMoveSelectionCommit = rememberUpdatedState(onMoveSelectionCommit)
    val latestOnResizeSelectionCommit = rememberUpdatedState(onResizeSelectionCommit)
    return remember {
        InkSurfaceCallbacks(
            tool = latestTool,
            wetBrush = latestWetBrush,
            pageId = latestPageId,
            palette = latestPalette,
            idProvider = latestIdProvider,
            erasableStrokes = latestErasableStrokes,
            selectableElements = latestSelectableElements,
            stylusOnly = latestStylusOnly,
            strokesLoaded = latestStrokesLoaded,
            viewport = latestViewport,
            lassoEnabled = latestLassoEnabled,
            selectedElementIds = latestSelectedIds,
            selectionBounds = latestSelectionBounds,
            lassoState = latestLassoState,
            onStrokesFinished = latestOnStrokesFinished,
            onEraseHits = latestOnEraseHits,
            onFingerIgnored = latestOnFingerIgnored,
            onDryPageDrawn = latestOnDryPageDrawn,
            onViewportChange = latestOnViewportChange,
            onSelectionChanged = latestOnSelectionChanged,
            onMoveSelectionCommit = latestOnMoveSelectionCommit,
            onResizeSelectionCommit = latestOnResizeSelectionCommit,
        )
    }
}

@Suppress("LongParameterList")
private class InkSurfaceCallbacks(
    val tool: State<InkSurfaceTool>,
    val wetBrush: State<InkBrush?>,
    val pageId: State<PageId>,
    val palette: State<InkSurfacePalette>,
    val idProvider: State<() -> ElementId>,
    val erasableStrokes: State<List<Element.Stroke>>,
    val selectableElements: State<List<Element>>,
    val stylusOnly: State<Boolean>,
    val strokesLoaded: State<Boolean>,
    val viewport: State<Viewport>,
    val lassoEnabled: State<Boolean>,
    val selectedElementIds: State<List<ElementId>>,
    val selectionBounds: State<Bounds?>,
    val lassoState: State<LassoOverlayState>,
    val onStrokesFinished: State<(PageId, List<Element.Stroke>) -> Unit>,
    val onEraseHits: State<(List<ElementId>) -> Unit>,
    val onFingerIgnored: State<() -> Unit>,
    val onDryPageDrawn: State<(PageId?) -> Unit>,
    val onViewportChange: State<(Viewport) -> Unit>,
    val onSelectionChanged: State<(List<ElementId>) -> Unit>,
    val onMoveSelectionCommit: State<(List<ElementId>, Double, Double) -> Unit>,
    val onResizeSelectionCommit: State<(List<ElementId>, Bounds, Bounds) -> Unit>,
) {
    fun eraseSnapshot(epoch: Int): EraseSnapshot = EraseSnapshot(
        pageId = pageId.value,
        epoch = epoch,
        strokes = erasableStrokes.value,
        palette = palette.value,
    )

    fun lassoSnapshot(): LassoGestureSnapshot {
        val selectedIds = selectedElementIds.value.toSet()
        val elements = selectableElements.value
        val hasImage = elements.any { it is Element.Image && it.id in selectedIds }
        return LassoGestureSnapshot(
            strokes = erasableStrokes.value,
            selectedElementIds = selectedElementIds.value,
            selectedBounds = selectionBounds.value,
            state = lassoState.value,
            elements = elements,
            selectionContainsImage = hasImage,
        )
    }

    fun lassoCallbacks(): LassoGestureCallbacks = object : LassoGestureCallbacks {
        override fun onSelectionChanged(ids: List<ElementId>) = onSelectionChanged.value(ids)

        override fun onMoveSelectionCommit(elementIds: List<ElementId>, dx: Double, dy: Double) =
            onMoveSelectionCommit.value(elementIds, dx, dy)

        override fun onResizeSelectionCommit(elementIds: List<ElementId>, fromBounds: Bounds, toBounds: Bounds) =
            onResizeSelectionCommit.value(elementIds, fromBounds, toBounds)
    }

    fun nextBrush(holder: InkSurfaceStateHolder): InkBrush? = wetBrush.value?.takeUnless { lassoEnabled.value }?.let {
        holder.startBrush(it, tokenOf(tool.value), pageId.value)
    }
}

@Suppress("LongParameterList")
@Composable
private fun InkSurfaceLayout(
    holder: InkSurfaceStateHolder,
    drawNotifier: DryPageDrawNotifier,
    callbacks: InkSurfaceCallbacks,
    pageId: PageId,
    visibleStrokes: List<Element.Stroke>,
    overlay: NonStrokeOverlay,
    wetBrush: InkBrush?,
    palette: InkSurfacePalette,
    maskPath: Path?,
    canvasSizeState: MutableState<IntSize>,
    pageToCanvasMatrix: AndroidMatrix,
    layerRevision: MutableIntState,
    strokesLoaded: Boolean,
    diskImageKey: DryPageImageKey?,
    viewport: Viewport,
    gestureViewportState: MutableState<Viewport?>,
    isGestureActiveState: MutableState<Boolean>,
    pageBackground: PageBackground,
    lassoEnabled: Boolean,
    lassoStyle: InkLassoStyle,
    lassoBundle: LassoOverlayBundle,
    overlayParams: ElementOverlayParams,
    modifier: Modifier = Modifier,
) {
    val nextBrushProvider = remember(holder, callbacks) { { callbacks.nextBrush(holder) } }
    val finishedHandler = remember(holder, callbacks) {
        { s: List<InkStroke> -> dispatchFinishedStrokes(s, holder, callbacks) }
    }
    val eraseListener: EraseGestureListener = remember(holder, callbacks) { SurfaceEraseListener(holder, callbacks) }
    val lassoCallbacks = remember(callbacks) { callbacks.lassoCallbacks() }
    val gestureCallbacks = remember(callbacks, gestureViewportState, isGestureActiveState) {
        SurfaceViewportGestureCallbacks(
            gestureViewportState,
            isGestureActiveState,
            { callbacks.viewport.value },
            { callbacks.onViewportChange.value },
        )
    }
    val canvasSize = canvasSizeState.value
    val pointerToPageMatrix = remember(canvasSize, viewport) { buildPointerToPageMatrix(canvasSize, viewport) }
    Layout(
        modifier = modifier
            .clipToBounds()
            .onSizeChanged { canvasSizeState.value = it }
            .drawBehind {
                val drawVp = gestureViewportState.value ?: viewport
                val w = size.width.roundToInt()
                val h = size.height.roundToInt()
                val nativeCanvas = drawContext.canvas.nativeCanvas
                if (layerRevision.intValue >= 0 && drawActivePageFrame(
                        holder, pageId, w, h, palette, visibleStrokes, canvasSize, pageToCanvasMatrix,
                        strokesLoaded, diskImageKey, drawVp, nativeCanvas, pageBackground,
                    ) { drawPageBackground(nativeCanvas, pageBackground, palette, w, h, drawVp) }
                ) {
                    notifyDryPageDrawn(drawNotifier, holder.pageBitmapCache, pageId, callbacks.onDryPageDrawn, drawVp)
                }
                if (strokesLoaded) overlay.drawIfReady(nativeCanvas, w, h, drawVp)
                if (lassoEnabled) drawLassoOverlay(lassoBundle, lassoStyle, drawVp)
            }
            .pointerInput(Unit) {
                guardInkAndEraserInput(
                    { callbacks.tool.value }, { callbacks.stylusOnly.value }, { callbacks.onFingerIgnored.value() },
                    { callbacks.eraseSnapshot(holder.eraseEpoch) }, holder.strokeCache, eraseListener,
                    { callbacks.strokesLoaded.value }, { gestureViewportState.value ?: callbacks.viewport.value },
                    gestureCallbacks, { callbacks.lassoEnabled.value }, callbacks::lassoSnapshot, lassoCallbacks,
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
            ElementToolOverlayHost(overlayParams, overlay.elements, palette, gestureViewportState.value ?: viewport)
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

/** Syncs active page (cancelling any in-flight erase on switch) and evicts confirmed handoffs. */
@Composable
private fun EvictSettledHandoffs(
    strokes: List<Element.Stroke>,
    pageId: PageId,
    holder: InkSurfaceStateHolder,
    drawNotifier: DryPageDrawNotifier,
) {
    SideEffect {
        holder.syncPageId(pageId)
        drawNotifier.updatePage(pageId)
        holder.handoff.evictSettled(strokes, pageId)
    }
}

/** Drops local copies the caller never confirmed within [HANDOFF_TIMEOUT_MS]. */
@Composable
private fun ExpireStaleHandoffs(handoff: StrokeHandoff) {
    LaunchedEffect(handoff.pending.value, handoff.erasedAwaitingCommit.value) {
        while (true) {
            val oldest = handoff.oldestSinceMs() ?: return@LaunchedEffect
            val remainingMs = oldest + HANDOFF_TIMEOUT_MS - SystemClock.uptimeMillis()
            if (remainingMs > 0L) {
                delay(remainingMs)
            } else {
                handoff.expire(SystemClock.uptimeMillis())
                return@LaunchedEffect
            }
        }
    }
}

/** Hides eraser hits during a drag, then hands them to the caller on lift. */
private class SurfaceEraseListener(
    private val holder: InkSurfaceStateHolder,
    private val callbacks: InkSurfaceCallbacks,
) : EraseGestureListener {
    override fun onHits(ids: List<ElementId>) = holder.handoff.eraseHits(ids)

    override fun onFinished(pageId: PageId, ids: List<ElementId>) {
        holder.handoff.eraseFinished(ids, pageId, SystemClock.uptimeMillis())
        callbacks.onEraseHits.value(ids)
    }

    override fun onCancelled() = holder.handoff.eraseCancelled()
}

internal class InkSurfaceStateHolder(diskCache: DryPageDiskCache? = null) {
    val renderer: CanvasStrokeRenderer = CanvasStrokeRenderer.create()
    val strokeCache: DryStrokeCache = DryStrokeCache()
    val pageBitmapCache: DryPageBitmapCache = DryPageBitmapCache(strokeCache, diskCache = diskCache)
    val zoomedPageCache: ZoomedDryPageCache = ZoomedDryPageCache(strokeCache)
    val saveLayerPaint: Paint = Paint()
    val handoff: StrokeHandoff = StrokeHandoff(timeoutMs = HANDOFF_TIMEOUT_MS)
    var eraseEpoch: Int = 0
        private set

    private val startedBrushMeta: IdentityHashMap<InkBrush, StartedStrokeMeta> = IdentityHashMap()
    private val startedBrushOrder: ArrayDeque<InkBrush> = ArrayDeque()
    private var observedPageId: PageId? = null

    fun syncPageId(pageId: PageId) {
        val prev = observedPageId
        if (prev != null && prev != pageId) {
            eraseEpoch++
            handoff.eraseCancelled()
            pageBitmapCache.onPageChanged(pageId)
        }
        observedPageId = pageId
    }

    /** Allocates a distinct [InkBrush] instance per stroke so rapid strokes on different pages never collide. */
    fun startBrush(baseBrush: InkBrush, token: ColorToken, pageId: PageId): InkBrush {
        val strokeBrush = InkBrush.createWithColorLong(
            family = baseBrush.family,
            colorLong = baseBrush.colorLong,
            size = baseBrush.size,
            epsilon = baseBrush.epsilon,
        )
        startedBrushMeta[strokeBrush] = StartedStrokeMeta(token = token, pageId = pageId)
        startedBrushOrder.addLast(strokeBrush)
        while (startedBrushOrder.size > MAX_STARTED_BRUSH_META) {
            val eldest = startedBrushOrder.removeFirst()
            startedBrushMeta.remove(eldest)
        }
        return strokeBrush
    }

    fun consumeStartedBrushMeta(brush: InkBrush): StartedStrokeMeta? {
        val meta = startedBrushMeta.remove(brush) ?: return null
        val iterator = startedBrushOrder.iterator()
        while (iterator.hasNext()) {
            if (iterator.next() === brush) {
                iterator.remove()
                break
            }
        }
        return meta
    }

    @Composable
    fun rememberLassoOverlay(
        pageId: PageId,
        lassoEnabled: Boolean,
        visibleStrokes: List<Element.Stroke>,
        allElements: List<Element>,
        selectedElementIds: List<ElementId>,
        palette: InkSurfacePalette,
    ): LassoOverlayBundle {
        val state = remember(pageId, lassoEnabled, selectedElementIds) { LassoOverlayState() }
        val selectedStrokes = remember(lassoEnabled, visibleStrokes, selectedElementIds) {
            if (lassoEnabled) resolveSelectedElements(visibleStrokes, selectedElementIds) else emptyList()
        }
        val selectedAll = remember(lassoEnabled, allElements, selectedElementIds) {
            if (lassoEnabled && selectedElementIds.isNotEmpty()) {
                val idSet = selectedElementIds.toHashSet()
                allElements.filter { it.id in idSet }
            } else {
                emptyList()
            }
        }
        val selectionBounds = remember(selectedAll) { StrokeTransform.combinedBounds(selectedAll) }
        val selectedPreviews = remember(selectedStrokes, palette) {
            buildSelectedStrokePreviews(selectedStrokes, palette)
        }
        val scratchPath = remember { Path() }
        return remember(state, selectionBounds, selectedPreviews, scratchPath) {
            LassoOverlayBundle(state, selectionBounds, selectedPreviews, scratchPath)
        }
    }
}

internal data class StartedStrokeMeta(val token: ColorToken, val pageId: PageId)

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
    val partsByPage = LinkedHashMap<PageId, MutableList<Element.Stroke>>()
    val newPending = mutableListOf<PendingStroke>()
    val now = SystemClock.uptimeMillis()

    finishedInkStrokes.forEach { inkStroke ->
        val meta = holder.consumeStartedBrushMeta(inkStroke.brush)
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
                partsByPage.getOrPut(targetPageId) { mutableListOf() } += part
                newPending += PendingStroke(pageId = targetPageId, stroke = part, sinceMs = now)
            }
        }
    }
    if (newPending.isNotEmpty()) {
        holder.handoff.addFinished(newPending)
        partsByPage.forEach { (targetPage, parts) -> callbacks.onStrokesFinished.value(targetPage, parts) }
    }
}
