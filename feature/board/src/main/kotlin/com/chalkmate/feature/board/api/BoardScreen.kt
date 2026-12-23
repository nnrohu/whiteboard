package com.chalkmate.feature.board.api

import androidx.activity.compose.ReportDrawnWhen
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.focusable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.calculateEndPadding
import androidx.compose.foundation.layout.calculateStartPadding
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshots.Snapshot
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.Layout
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.res.dimensionResource
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.isTraversalGroup
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.traversalIndex
import androidx.compose.ui.unit.Dp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.chalkmate.core.designsystem.ChalkmateTheme
import com.chalkmate.core.domain.api.DrawingTool
import com.chalkmate.core.model.BoardId
import com.chalkmate.core.model.ColorToken
import com.chalkmate.core.model.Element
import com.chalkmate.core.model.ElementId
import com.chalkmate.core.model.PageBackground
import com.chalkmate.core.model.PageId
import com.chalkmate.core.model.PanDirection
import com.chalkmate.core.model.Viewport
import com.chalkmate.feature.board.R
import com.chalkmate.feature.board.internal.BoardAnnouncementsOverlay
import com.chalkmate.feature.board.internal.BoardCorruptErrorContent
import com.chalkmate.feature.board.internal.BoardLayoutConfiguration
import com.chalkmate.feature.board.internal.BoardLayoutSpec
import com.chalkmate.feature.board.internal.BoardMovePageButtons
import com.chalkmate.feature.board.internal.BoardPageBar
import com.chalkmate.feature.board.internal.BoardToolbar
import com.chalkmate.feature.board.internal.LayoutSpacingPx
import com.chalkmate.feature.board.internal.PageBarPlacement
import com.chalkmate.feature.board.internal.SafeEdgeInsetsPx
import com.chalkmate.feature.board.internal.ToolbarPlacement
import com.chalkmate.feature.board.internal.boardPageScrollSemantics
import com.chalkmate.feature.board.internal.boardZoomShortcuts
import com.chalkmate.feature.board.internal.measureAndPositionBoardFrame

private const val TRAVERSAL_INDEX_PAGE_AREA = 2f
private const val CHILD_INDEX_PAGE_BAR = 0
private const val CHILD_INDEX_TOOLBAR = 1
private const val CHILD_INDEX_PAGE = 2

/**
 * Default palette version folded into revision-keyed saved page images (`F6`), matching `core:ink`
 * without adding a module dependency (`ADR 0007`).
 */
const val DEFAULT_BOARD_PALETTE_VERSION: String = "1"

/**
 * Theme-resolved snapshot and callbacks passed into the [BoardScreen] page drawing slot (`ADR 0007`).
 */
@Immutable
data class BoardPageSlotState(
    val pageId: PageId?,
    val strokes: List<Element.Stroke>,
    val pageColor: Color,
    val isDarkTheme: Boolean,
    val strokeColors: Map<String, Color>,
    val selectedTool: DrawingTool,
    val selectedColor: ColorToken,
    val onStrokesFinished: (PageId, List<Element.Stroke>) -> Unit,
    val onEraseHits: (List<ElementId>) -> Unit,
    val stylusOnly: Boolean = false,
    val onFingerIgnored: () -> Unit = {},
    val onDryPageDrawn: (PageId?) -> Unit = {},
    val boardId: BoardId? = null,
    val pageRevision: Long? = null,
    val strokesLoaded: Boolean = true,
    val paletteVersion: String = DEFAULT_BOARD_PALETTE_VERSION,
    val viewport: Viewport = Viewport.FIT,
    val onViewportChange: (Viewport) -> Unit = {},
    val inputEnabled: Boolean = true,
    val pageBackground: PageBackground = PageBackground.PLAIN,
    val patternLineColor: Color = Color.Unspecified,
    val patternDotColor: Color = Color.Unspecified,
)

/**
 * Stateful navigation entry connecting [BoardViewModel] to the stateless [BoardScreen] (`S1-18`, `S2-12`).
 */
@Composable
fun BoardRoute(
    modifier: Modifier = Modifier,
    viewModel: BoardViewModel = hiltViewModel(),
    onAllBoardsClick: () -> Unit = {},
    onShareClick: () -> Unit = {},
    onSettingsClick: () -> Unit = {},
    pageContent: @Composable (BoardPageSlotState) -> Unit,
) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    BoardScreen(
        uiState = uiState,
        modifier = modifier,
        onStrokesFinished = viewModel::onStrokesFinished,
        onEraseHits = viewModel::onEraseHits,
        onSelectTool = viewModel::onSelectTool,
        onSelectColor = viewModel::onSelectColor,
        onUndo = viewModel::onUndo,
        onRedo = viewModel::onRedo,
        onPreviousPage = viewModel::onPreviousPage,
        onNextPage = viewModel::onNextPage,
        onAddPage = viewModel::onAddPage,
        onDeletePage = viewModel::onDeletePage,
        onPageBackgroundSelected = viewModel::onPageBackgroundSelected,
        onJumpToPage = viewModel::onJumpToPage,
        onToggleStylusOnly = viewModel::onToggleStylusOnly,
        onStylusOnlyFingerIgnored = viewModel::onStylusOnlyFingerIgnored,
        onStylusOnlyHintDismissed = viewModel::onStylusOnlyHintDismissed,
        onDeletedPageAnnouncementShown = viewModel::onDeletedPageAnnouncementShown,
        onPageJumpAnnouncementShown = viewModel::onPageJumpAnnouncementShown,
        onAllBoardsClick = onAllBoardsClick,
        onShareClick = onShareClick,
        onSettingsClick = onSettingsClick,
        onViewportChange = viewModel::onViewportChange,
        onZoomOut = viewModel::onZoomOut,
        onFitPage = viewModel::onFitPage,
        onZoomIn = viewModel::onZoomIn,
        onMovePage = viewModel::onMovePage,
        pageContent = pageContent,
    )
}

/**
 * Adaptive, stateless whiteboard screen hosting the toolbar, colour palette, page bar, and a
 * 16:9 clipped page slot for the Jetpack Ink surface (`S1-18`, `S2-12`, `S3-10`, `ADR 0007`).
 */
@Suppress("LongParameterList")
@Composable
fun BoardScreen(
    uiState: BoardUiState,
    modifier: Modifier = Modifier,
    onStrokesFinished: (PageId, List<Element.Stroke>) -> Unit = { _, _ -> },
    onEraseHits: (List<ElementId>) -> Unit = {},
    onSelectTool: (DrawingTool) -> Unit = {},
    onSelectColor: (ColorToken) -> Unit = {},
    onUndo: () -> Unit = {},
    onRedo: () -> Unit = {},
    onPreviousPage: () -> Unit = {},
    onNextPage: () -> Unit = {},
    onAddPage: () -> Unit = {},
    onDeletePage: () -> Unit = {},
    onPageBackgroundSelected: (PageBackground) -> Unit = {},
    onJumpToPage: (PageId) -> Unit = {},
    onToggleStylusOnly: () -> Unit = {},
    onStylusOnlyFingerIgnored: () -> Unit = {},
    onStylusOnlyHintDismissed: () -> Unit = {},
    onDeletedPageAnnouncementShown: () -> Unit = {},
    onPageJumpAnnouncementShown: () -> Unit = {},
    onAllBoardsClick: () -> Unit = {},
    onShareClick: () -> Unit = {},
    onSettingsClick: () -> Unit = {},
    onViewportChange: (Viewport) -> Unit = {},
    onZoomOut: () -> Unit = {},
    onFitPage: () -> Unit = {},
    onZoomIn: () -> Unit = {},
    onMovePage: (PanDirection) -> Unit = {},
    pageContent: @Composable (BoardPageSlotState) -> Unit,
) {
    val onDryPageDrawn = rememberBoardReadyReporter(uiState = uiState)
    val slotState = rememberBoardPageSlotState(
        uiState = uiState,
        onStrokesFinished = onStrokesFinished,
        onEraseHits = onEraseHits,
        onFingerIgnored = onStylusOnlyFingerIgnored,
        onDryPageDrawn = onDryPageDrawn,
        onViewportChange = onViewportChange,
    )
    BoardScreenFrame(
        uiState = uiState,
        slotState = slotState,
        modifier = modifier,
        onSelectTool = onSelectTool,
        onSelectColor = onSelectColor,
        onUndo = onUndo,
        onRedo = onRedo,
        onPreviousPage = onPreviousPage,
        onNextPage = onNextPage,
        onAddPage = onAddPage,
        onDeletePage = onDeletePage,
        onPageBackgroundSelected = onPageBackgroundSelected,
        onJumpToPage = onJumpToPage,
        onToggleStylusOnly = onToggleStylusOnly,
        onStylusOnlyHintDismissed = onStylusOnlyHintDismissed,
        onDeletedPageAnnouncementShown = onDeletedPageAnnouncementShown,
        onPageJumpAnnouncementShown = onPageJumpAnnouncementShown,
        onAllBoardsClick = onAllBoardsClick,
        onShareClick = onShareClick,
        onSettingsClick = onSettingsClick,
        onViewportChange = onViewportChange,
        onZoomOut = onZoomOut,
        onFitPage = onFitPage,
        onZoomIn = onZoomIn,
        onMovePage = onMovePage,
        pageContent = pageContent,
    )
}

@Suppress("LongParameterList")
@Composable
private fun BoardScreenFrame(
    uiState: BoardUiState,
    slotState: BoardPageSlotState,
    modifier: Modifier,
    onSelectTool: (DrawingTool) -> Unit,
    onSelectColor: (ColorToken) -> Unit,
    onUndo: () -> Unit,
    onRedo: () -> Unit,
    onPreviousPage: () -> Unit,
    onNextPage: () -> Unit,
    onAddPage: () -> Unit,
    onDeletePage: () -> Unit,
    onPageBackgroundSelected: (PageBackground) -> Unit,
    onJumpToPage: (PageId) -> Unit,
    onToggleStylusOnly: () -> Unit,
    onStylusOnlyHintDismissed: () -> Unit,
    onDeletedPageAnnouncementShown: () -> Unit,
    onPageJumpAnnouncementShown: () -> Unit,
    onAllBoardsClick: () -> Unit,
    onShareClick: () -> Unit,
    onSettingsClick: () -> Unit,
    onViewportChange: (Viewport) -> Unit,
    onZoomOut: () -> Unit,
    onFitPage: () -> Unit,
    onZoomIn: () -> Unit,
    onMovePage: (PanDirection) -> Unit,
    pageContent: @Composable (BoardPageSlotState) -> Unit,
) {
    val colors = ChalkmateTheme.colors
    val pageDescription = boardPageAreaDescription(uiState)
    val safeInsets = rememberSafeDrawingEdgeInsetsDp()

    BoxWithConstraints(
        modifier = modifier
            .fillMaxSize()
            .background(colors.board.surround)
            .boardZoomShortcuts(
                enabled = !uiState.isCorrupt,
                onZoomIn = onZoomIn,
                onZoomOut = onZoomOut,
                onFitPage = onFitPage,
            )
            .focusable(),
    ) {
        val layoutConfig = BoardLayoutSpec.resolveLayoutConfiguration(
            maxWidth = maxWidth,
            maxHeight = maxHeight,
            horizontalSafeInsets = safeInsets.start + safeInsets.end,
            verticalSafeInsets = safeInsets.top + safeInsets.bottom,
        )
        BoardScreenContent(
            uiState = uiState,
            slotState = slotState,
            layoutConfig = layoutConfig,
            safeInsets = safeInsets,
            pageEdgeColor = colors.board.pageEdge,
            pageDescription = pageDescription,
            onSelectTool = onSelectTool,
            onSelectColor = onSelectColor,
            onToggleStylusOnly = onToggleStylusOnly,
            onUndo = onUndo,
            onRedo = onRedo,
            onPreviousPage = onPreviousPage,
            onNextPage = onNextPage,
            onAddPage = onAddPage,
            onDeletePage = onDeletePage,
            onPageBackgroundSelected = onPageBackgroundSelected,
            onJumpToPage = onJumpToPage,
            onStylusOnlyHintDismissed = onStylusOnlyHintDismissed,
            onDeletedPageAnnouncementShown = onDeletedPageAnnouncementShown,
            onPageJumpAnnouncementShown = onPageJumpAnnouncementShown,
            onAllBoardsClick = onAllBoardsClick,
            onShareClick = onShareClick,
            onSettingsClick = onSettingsClick,
            onViewportChange = onViewportChange,
            onZoomOut = onZoomOut,
            onFitPage = onFitPage,
            onZoomIn = onZoomIn,
            onMovePage = onMovePage,
            pageContent = pageContent,
        )
    }
}

@Suppress("LongParameterList")
@Composable
private fun BoardScreenContent(
    uiState: BoardUiState,
    slotState: BoardPageSlotState,
    layoutConfig: BoardLayoutConfiguration,
    safeInsets: SafeEdgeInsetsDp,
    pageEdgeColor: Color,
    pageDescription: String,
    onSelectTool: (DrawingTool) -> Unit,
    onSelectColor: (ColorToken) -> Unit,
    onToggleStylusOnly: () -> Unit,
    onUndo: () -> Unit,
    onRedo: () -> Unit,
    onPreviousPage: () -> Unit,
    onNextPage: () -> Unit,
    onAddPage: () -> Unit,
    onDeletePage: () -> Unit,
    onPageBackgroundSelected: (PageBackground) -> Unit,
    onJumpToPage: (PageId) -> Unit,
    onStylusOnlyHintDismissed: () -> Unit,
    onDeletedPageAnnouncementShown: () -> Unit,
    onPageJumpAnnouncementShown: () -> Unit,
    onAllBoardsClick: () -> Unit,
    onShareClick: () -> Unit,
    onSettingsClick: () -> Unit,
    onViewportChange: (Viewport) -> Unit,
    onZoomOut: () -> Unit,
    onFitPage: () -> Unit,
    onZoomIn: () -> Unit,
    onMovePage: (PanDirection) -> Unit,
    pageContent: @Composable (BoardPageSlotState) -> Unit,
) {
    val showAllBoardsInToolbar = layoutConfig.toolbarPlacement == ToolbarPlacement.START_COLUMN
    BoardScreenLayout(
        layoutConfig = layoutConfig,
        safeInsets = safeInsets,
        pageBar = {
            BoardPageBar(
                uiState = uiState,
                placement = layoutConfig.pageBarPlacement,
                onPreviousPage = onPreviousPage,
                onNextPage = onNextPage,
                onAddPage = onAddPage,
                onDeletePage = onDeletePage,
                showAllBoardsButton = !showAllBoardsInToolbar,
                onAllBoardsClick = onAllBoardsClick,
                onPageBackgroundSelected = onPageBackgroundSelected,
                onJumpToPage = onJumpToPage,
                onShareClick = onShareClick,
                onSettingsClick = onSettingsClick,
                showZoomControls = !showAllBoardsInToolbar,
                onZoomOut = onZoomOut,
                onFitPage = onFitPage,
                onZoomIn = onZoomIn,
            )
        },
        toolbar = {
            BoardToolbar(
                uiState = uiState,
                placement = layoutConfig.toolbarPlacement,
                inlinePalette = layoutConfig.inlinePalette,
                hasTopBar = layoutConfig.pageBarPlacement == PageBarPlacement.TOP_BAR,
                onSelectTool = onSelectTool,
                onSelectColor = onSelectColor,
                onToggleStylusOnly = onToggleStylusOnly,
                onUndo = onUndo,
                onRedo = onRedo,
                showAllBoardsButton = showAllBoardsInToolbar,
                onAllBoardsClick = onAllBoardsClick,
                showZoomControls = showAllBoardsInToolbar,
                onZoomOut = onZoomOut,
                onFitPage = onFitPage,
                onZoomIn = onZoomIn,
            )
        },
        page = {
            BoardPageSurfaceFrame(
                uiState = uiState,
                slotState = slotState,
                pageEdgeColor = pageEdgeColor,
                pageDescription = pageDescription,
                onStylusOnlyHintDismissed = onStylusOnlyHintDismissed,
                onDeletedPageAnnouncementShown = onDeletedPageAnnouncementShown,
                onPageJumpAnnouncementShown = onPageJumpAnnouncementShown,
                onViewportChange = onViewportChange,
                onMovePage = onMovePage,
                pageContent = pageContent,
            )
        },
    )
}

@Composable
private fun rememberBoardReadyReporter(uiState: BoardUiState): (PageId?) -> Unit {
    var drawnPageId by remember { mutableStateOf<PageId?>(null) }
    val activePageId = uiState.activePageId
    LaunchedEffect(activePageId) {
        if (drawnPageId != activePageId) {
            drawnPageId = null
        }
    }
    ReportBoardReadyWhenDrawn(uiState = uiState, drawnPageId = drawnPageId)
    return remember { { pageId -> drawnPageId = pageId } }
}

@Suppress("LongParameterList")
@Composable
private fun rememberBoardPageSlotState(
    uiState: BoardUiState,
    onStrokesFinished: (PageId, List<Element.Stroke>) -> Unit,
    onEraseHits: (List<ElementId>) -> Unit,
    onFingerIgnored: () -> Unit,
    onDryPageDrawn: (PageId?) -> Unit,
    onViewportChange: (Viewport) -> Unit,
): BoardPageSlotState {
    val colors = ChalkmateTheme.colors
    return BoardPageSlotState(
        pageId = uiState.activePageId,
        strokes = uiState.currentStrokes,
        pageColor = colors.board.page,
        isDarkTheme = colors.isDark,
        strokeColors = BoardLayoutSpec.resolveSurfaceStrokeColors(colors),
        selectedTool = uiState.selectedTool,
        selectedColor = uiState.selectedColor,
        onStrokesFinished = onStrokesFinished,
        onEraseHits = onEraseHits,
        stylusOnly = uiState.stylusOnly,
        onFingerIgnored = onFingerIgnored,
        onDryPageDrawn = onDryPageDrawn,
        boardId = uiState.boardId,
        pageRevision = uiState.pageRevision,
        strokesLoaded = uiState.strokesLoaded,
        paletteVersion = DEFAULT_BOARD_PALETTE_VERSION,
        viewport = uiState.viewport,
        onViewportChange = onViewportChange,
        inputEnabled = uiState.isReady,
        pageBackground = uiState.currentPageBackground,
        patternLineColor = colors.board.patternLine,
        patternDotColor = colors.board.patternDot,
    )
}

private data class SafeEdgeInsetsDp(val start: Dp, val top: Dp, val end: Dp, val bottom: Dp)

@Composable
private fun rememberSafeDrawingEdgeInsetsDp(): SafeEdgeInsetsDp {
    val direction = LocalLayoutDirection.current
    val padding = WindowInsets.safeDrawing.asPaddingValues()
    return SafeEdgeInsetsDp(
        start = padding.calculateStartPadding(direction),
        top = padding.calculateTopPadding(),
        end = padding.calculateEndPadding(direction),
        bottom = padding.calculateBottomPadding(),
    )
}

@Composable
private fun BoardScreenLayout(
    layoutConfig: BoardLayoutConfiguration,
    safeInsets: SafeEdgeInsetsDp,
    pageBar: @Composable () -> Unit,
    toolbar: @Composable () -> Unit,
    page: @Composable () -> Unit,
) {
    val stagePadding = dimensionResource(R.dimen.board_stage_padding)
    val belowGap = dimensionResource(R.dimen.board_page_bar_compact_gap)

    Layout(
        modifier = Modifier
            .fillMaxSize()
            .semantics { isTraversalGroup = true },
        content = {
            pageBar()
            toolbar()
            page()
        },
    ) { measurables, constraints ->
        val totalW = if (constraints.hasBoundedWidth) constraints.maxWidth else constraints.minWidth
        val totalH = if (constraints.hasBoundedHeight) constraints.maxHeight else constraints.minHeight
        val frame = measureAndPositionBoardFrame(
            config = layoutConfig,
            totalWidth = totalW,
            totalHeight = totalH,
            insets = SafeEdgeInsetsPx(
                start = safeInsets.start.roundToPx(),
                top = safeInsets.top.roundToPx(),
                end = safeInsets.end.roundToPx(),
                bottom = safeInsets.bottom.roundToPx(),
            ),
            spacing = LayoutSpacingPx(
                stagePadding = stagePadding.roundToPx(),
                belowPageGap = belowGap.roundToPx(),
            ),
            measurePageBar = { c -> measurables[CHILD_INDEX_PAGE_BAR].measure(c) },
            measureToolbar = { c -> measurables[CHILD_INDEX_TOOLBAR].measure(c) },
            measurePage = { c -> measurables[CHILD_INDEX_PAGE].measure(c) },
        )

        layout(totalW, totalH) {
            frame.pageBarPlaceable.placeRelative(frame.pageBarPosition)
            frame.toolbarPlaceable.placeRelative(frame.toolbarPosition)
            frame.pagePlaceable.placeRelative(frame.pagePosition)
        }
    }
}

@Suppress("LongParameterList")
@Composable
private fun BoardPageSurfaceFrame(
    uiState: BoardUiState,
    slotState: BoardPageSlotState,
    pageEdgeColor: Color,
    pageDescription: String,
    onStylusOnlyHintDismissed: () -> Unit,
    onDeletedPageAnnouncementShown: () -> Unit,
    onPageJumpAnnouncementShown: () -> Unit,
    onViewportChange: (Viewport) -> Unit,
    onMovePage: (PanDirection) -> Unit,
    pageContent: @Composable (BoardPageSlotState) -> Unit,
) {
    val pageEdgeStroke = dimensionResource(R.dimen.board_page_edge_stroke)
    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(slotState.pageColor)
            .border(width = pageEdgeStroke, color = pageEdgeColor)
            .padding(pageEdgeStroke)
            .clipToBounds()
            .boardPageScrollSemantics(uiState.viewport, onViewportChange)
            .semantics {
                isTraversalGroup = true
                traversalIndex = TRAVERSAL_INDEX_PAGE_AREA
                contentDescription = pageDescription
            },
    ) {
        if (uiState.isCorrupt) {
            BoardCorruptErrorContent(modifier = Modifier.align(Alignment.Center))
        } else {
            pageContent(slotState)
            if (!uiState.isReady && uiState.strokesLoaded) {
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .pointerInput(Unit) {
                            awaitPointerEventScope {
                                while (true) {
                                    awaitPointerEvent(PointerEventPass.Initial).changes.forEach { it.consume() }
                                }
                            }
                        },
                )
            }
            BoardMovePageButtons(
                viewport = uiState.viewport,
                enabled = !uiState.isCorrupt,
                onMovePage = onMovePage,
            )
        }
        BoardAnnouncementsOverlay(
            deletedPageNumber = uiState.deletedPageNumber,
            showStylusOnlyHint = uiState.showStylusOnlyHint,
            showPageJumpAnnouncement = uiState.showPageJumpAnnouncement,
            pageNumber = uiState.pageNumber,
            pageCount = uiState.pageCount,
            itemCount = uiState.itemCount,
            onDeletedPageAnnouncementShown = onDeletedPageAnnouncementShown,
            onStylusOnlyHintDismissed = onStylusOnlyHintDismissed,
            onPageJumpAnnouncementShown = onPageJumpAnnouncementShown,
            modifier = Modifier.align(Alignment.TopCenter),
        )
    }
}

@Composable
private fun ReportBoardReadyWhenDrawn(uiState: BoardUiState, drawnPageId: PageId?) {
    val targetPageId = uiState.activePageId
    val ready = uiState.isCorrupt ||
        (targetPageId != null && drawnPageId == targetPageId && (uiState.isReady || uiState.pageRevision != null))
    val isReadyState = remember { mutableStateOf(ready) }
    SideEffect {
        if (isReadyState.value != ready) {
            Snapshot.withMutableSnapshot {
                isReadyState.value = ready
            }
        }
    }
    val predicate = remember { { isReadyState.value } }
    ReportDrawnWhen(predicate)
}

@Composable
private fun boardPageAreaDescription(uiState: BoardUiState): String = if (uiState.pageCount > 0) {
    pluralStringResource(
        R.plurals.board_page_area_description,
        uiState.itemCount,
        uiState.pageNumber,
        uiState.pageCount,
        uiState.itemCount,
    )
} else {
    stringResource(R.string.board_page_area_empty)
}
