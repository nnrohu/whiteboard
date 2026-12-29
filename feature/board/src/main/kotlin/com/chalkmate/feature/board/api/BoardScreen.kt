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
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.isTraversalGroup
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.traversalIndex
import androidx.compose.ui.unit.Dp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.chalkmate.core.designsystem.ChalkmateDimensions
import com.chalkmate.core.designsystem.ChalkmateTheme
import com.chalkmate.core.domain.api.ClassroomDiagramKind
import com.chalkmate.core.domain.api.DrawingTool
import com.chalkmate.core.domain.api.FlipAxis
import com.chalkmate.core.domain.api.GeometryToolboxState
import com.chalkmate.core.domain.api.MathOperation
import com.chalkmate.core.model.BoardId
import com.chalkmate.core.model.Bounds
import com.chalkmate.core.model.ColorToken
import com.chalkmate.core.model.Element
import com.chalkmate.core.model.ElementId
import com.chalkmate.core.model.HighlighterWidthPreset
import com.chalkmate.core.model.PageBackground
import com.chalkmate.core.model.PageId
import com.chalkmate.core.model.PanDirection
import com.chalkmate.core.model.PenWidthPreset
import com.chalkmate.core.model.ShapeKind
import com.chalkmate.core.model.TextFont
import com.chalkmate.core.model.Viewport
import com.chalkmate.feature.board.R
import com.chalkmate.feature.board.internal.BoardAiBadgesOverlay
import com.chalkmate.feature.board.internal.BoardAnnouncementsOverlay
import com.chalkmate.feature.board.internal.BoardCorruptErrorContent
import com.chalkmate.feature.board.internal.BoardElementDialogHost
import com.chalkmate.feature.board.internal.BoardFloatingCalculatorSlot
import com.chalkmate.feature.board.internal.BoardGraphPlotterSlot
import com.chalkmate.feature.board.internal.BoardLayoutConfiguration
import com.chalkmate.feature.board.internal.BoardLayoutSpec
import com.chalkmate.feature.board.internal.BoardMovePageButtons
import com.chalkmate.feature.board.internal.BoardPageBar
import com.chalkmate.feature.board.internal.BoardToolbar
import com.chalkmate.feature.board.internal.GeometryBoxTray
import com.chalkmate.feature.board.internal.LassoSelectionBar
import com.chalkmate.feature.board.internal.LayoutSpacingPx
import com.chalkmate.feature.board.internal.PageBarPlacement
import com.chalkmate.feature.board.internal.SafeEdgeInsetsPx
import com.chalkmate.feature.board.internal.ToolbarPlacement
import com.chalkmate.feature.board.internal.asGeometryActions
import com.chalkmate.feature.board.internal.asStemToolsActions
import com.chalkmate.feature.board.internal.boardPageAreaDescription
import com.chalkmate.feature.board.internal.boardPageScrollSemantics
import com.chalkmate.feature.board.internal.boardZoomShortcuts
import com.chalkmate.feature.board.internal.measureAndPositionBoardFrame

private const val TRAVERSAL_INDEX_PAGE_AREA = 2f
private const val CHILD_INDEX_PAGE_BAR = 0
private const val CHILD_INDEX_TOOLBAR = 1
private const val CHILD_INDEX_PAGE = 2
private const val ROTATE_STEP_DEGREES = 15.0
private const val ROTATE_QUARTER_TURN_DEGREES = 90.0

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
    val lassoEnabled: Boolean = false,
    val selectedElementIds: List<ElementId> = emptyList(),
    val onSelectionChanged: (List<ElementId>) -> Unit = {},
    val onMoveSelectionCommit: (List<ElementId>, Double, Double) -> Unit = { _, _, _ -> },
    val elements: List<Element> = strokes,
    val activeShapeKind: ShapeKind? = null,
    val shapeFillColor: ColorToken? = null,
    val textTapEnabled: Boolean = false,
    val onShapeCreated: (ShapeKind, Bounds) -> Unit = { _, _ -> },
    val onPageTap: (Double, Double, ElementId?) -> Unit = { _, _, _ -> },
    val onResizeSelectionCommit: (List<ElementId>, Bounds, Bounds) -> Unit = { _, _, _ -> },
    val resizeHandleFillColor: Color = Color.Unspecified,
    val resizeHandleStrokeColor: Color = Color.Unspecified,
    val imagePlaceholderSurfaceColor: Color = Color.Unspecified,
    val imagePlaceholderBorderColor: Color = Color.Unspecified,
    val imagePlaceholderIconColor: Color = Color.Unspecified,
    val penWidthPreset: PenWidthPreset = PenWidthPreset.MEDIUM,
    val highlighterWidthPreset: HighlighterWidthPreset = HighlighterWidthPreset.MEDIUM,
    val geometryToolbox: GeometryToolboxState = GeometryToolboxState(),
    val onGeometryToolboxChange: (GeometryToolboxState) -> Unit = {},
)

/**
 * Stateful navigation entry connecting [BoardViewModel] to the stateless [BoardScreen] (`S1-18`, `S2-12`).
 */
@Composable
fun BoardRoute(
    modifier: Modifier = Modifier,
    viewModel: BoardViewModel = hiltViewModel(),
    onAllBoardsClick: () -> Unit = {},
    onAutopilotClick: () -> Unit = {},
    onAskAutopilotClick: (String) -> Unit = {},
    onPresentClick: () -> Unit = {},
    onShareClick: () -> Unit = {},
    onSettingsClick: () -> Unit = {},
    onInsertImageClick: () -> Unit = {},
    onImportPdfClick: () -> Unit = {},
    pageContent: @Composable (BoardPageSlotState) -> Unit,
) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    val pageThumbnails by viewModel.pageThumbnails.collectAsStateWithLifecycle()
    val geometryActions = remember(viewModel) { viewModel.asGeometryActions() }
    val stemToolsActions = remember(viewModel) { viewModel.asStemToolsActions() }
    val vm = viewModel
    BoardScreen(
        uiState = uiState, modifier = modifier, pageThumbnails = pageThumbnails,
        onLoadPageThumbnails = vm::onLoadPageThumbnails,
        onStrokesFinished = vm::onStrokesFinished, onEraseHits = vm::onEraseHits,
        onSelectTool = vm::onSelectTool, onSelectLasso = vm::onSelectLasso,
        onSelectionChanged = vm::onSelectionChanged, onMoveSelectionCommit = vm::onMoveSelectionCommit,
        onDuplicateSelection = vm::onDuplicateSelection, onCopySelection = vm::onCopySelection,
        onPasteClipboard = vm::onPasteClipboard, onImportPdfClick = onImportPdfClick,
        onBringSelectionToFront = vm::onBringSelectionToFront, onSendSelectionToBack = vm::onSendSelectionToBack,
        onPdfImportFeedbackShown = vm::onPdfImportFeedbackShown,
        onClipboardFeedbackShown = vm::onClipboardFeedbackShown,
        onSnapToShape = vm::onSnapSelectionToShape, onShapeSnapFeedbackShown = vm::onShapeSnapFeedbackShown,
        onRotateLeft = { vm.onRotateSelection(-ROTATE_STEP_DEGREES) },
        onRotateRight = { vm.onRotateSelection(ROTATE_STEP_DEGREES) },
        onRotate90 = { vm.onRotateSelection(ROTATE_QUARTER_TURN_DEGREES) },
        onResetRotation = vm::onResetSelectionRotation, onRotationFeedbackShown = vm::onRotationFeedbackShown,
        onFlipHorizontal = { vm.onFlipSelection(FlipAxis.HORIZONTAL) },
        onFlipVertical = { vm.onFlipSelection(FlipAxis.VERTICAL) },
        onConvertToText = vm::onConvertSelectionToText,
        onHandwritingFeedbackShown = vm::onHandwritingFeedbackShown,
        onDeleteSelection = vm::onDeleteSelection, onClearSelection = vm::onClearSelection,
        onEditSelectedElement = vm::onEditSelectedElement, onResizeSelectionCommit = vm::onResizeSelectionCommit,
        onSelectShape = vm::onSelectShape, onToggleShapeFilled = vm::onToggleShapeFilled,
        onInsertDiagram = vm::onInsertDiagram, geometryActions = geometryActions, stemToolsActions = stemToolsActions,
        onShapeCreated = vm::onShapeCreated, onSelectTextTool = vm::onSelectTextTool,
        onPageTap = vm::onPageTap, onSaveText = vm::onSaveText, onDismissTextDialog = vm::onDismissTextDialog,
        onInsertEquationClick = vm::onInsertEquationClick, onSaveEquation = vm::onSaveEquation,
        onDismissEquationDialog = vm::onDismissEquationDialog,
        onSelectSolverOperation = vm::onSelectSolverOperation, onSolveExpression = vm::onSolveEquation,
        onSolverInputChanged = vm::onSolverInputChanged, onInsertSolvedSteps = vm::onInsertSolvedSteps,
        onInsertImageClick = onInsertImageClick, onConfirmImageAlt = vm::onConfirmImageAlt,
        onDismissImageAltDialog = vm::onDismissImageAltDialog,
        onSelectColor = vm::onSelectColor, onUndo = vm::onUndo, onRedo = vm::onRedo,
        onPreviousPage = vm::onPreviousPage, onNextPage = vm::onNextPage, onJumpToPage = vm::onJumpToPage,
        onAddPage = vm::onAddPage, onDeletePage = vm::onDeletePage, onClearPage = vm::onClearPage,
        onPageBackgroundSelected = vm::onPageBackgroundSelected,
        onSetPageTitle = vm::onSetPageTitle, onReorderPage = vm::onReorderPage, onDuplicatePage = vm::onDuplicatePage,
        onSelectPenWidthPreset = vm::onSelectPenWidthPreset,
        onSelectHighlighterWidthPreset = vm::onSelectHighlighterWidthPreset,
        onToggleStylusOnly = vm::onToggleStylusOnly,
        onStylusOnlyFingerIgnored = vm::onStylusOnlyFingerIgnored,
        onStylusOnlyHintDismissed = vm::onStylusOnlyHintDismissed,
        onDeletedPageAnnouncementShown = vm::onDeletedPageAnnouncementShown,
        onPageJumpAnnouncementShown = vm::onPageJumpAnnouncementShown,
        onAllBoardsClick = onAllBoardsClick, onAutopilotClick = onAutopilotClick,
        onAskAutopilotClick = onAskAutopilotClick, onPresentClick = onPresentClick,
        onShareClick = onShareClick, onSettingsClick = onSettingsClick,
        onViewportChange = vm::onViewportChange, onMovePage = vm::onMovePage,
        onZoomOut = vm::onZoomOut, onFitPage = vm::onFitPage, onZoomIn = vm::onZoomIn,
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
    onSelectLasso: () -> Unit = {},
    onSelectionChanged: (List<ElementId>) -> Unit = {},
    onMoveSelectionCommit: (List<ElementId>, Double, Double) -> Unit = { _, _, _ -> },
    onDuplicateSelection: () -> Unit = {},
    onCopySelection: () -> Unit = {},
    onPasteClipboard: () -> Unit = {},
    onImportPdfClick: () -> Unit = {},
    onPdfImportFeedbackShown: () -> Unit = {},
    onClipboardFeedbackShown: () -> Unit = {},
    onSnapToShape: () -> Unit = {},
    onShapeSnapFeedbackShown: () -> Unit = {},
    onRotateLeft: () -> Unit = {},
    onRotateRight: () -> Unit = {},
    onRotate90: () -> Unit = {},
    onResetRotation: () -> Unit = {},
    onRotationFeedbackShown: () -> Unit = {},
    onFlipHorizontal: () -> Unit = {},
    onFlipVertical: () -> Unit = {},
    onConvertToText: () -> Unit = {},
    onHandwritingFeedbackShown: () -> Unit = {},
    onDeleteSelection: () -> Unit = {},
    onClearSelection: () -> Unit = {},
    onEditSelectedElement: () -> Unit = {},
    onResizeSelectionCommit: (List<ElementId>, Bounds, Bounds) -> Unit = { _, _, _ -> },
    onSelectShape: (ShapeKind) -> Unit = {},
    onToggleShapeFilled: () -> Unit = {},
    onShapeCreated: (ShapeKind, Bounds) -> Unit = { _, _ -> },
    onSelectTextTool: () -> Unit = {},
    onPageTap: (Double, Double, ElementId?) -> Unit = { _, _, _ -> },
    onSaveText: (String, TextFont, ColorToken, Double) -> Unit = { _, _, _, _ -> },
    onDismissTextDialog: () -> Unit = {},
    onInsertEquationClick: () -> Unit = {},
    onInsertDiagram: (ClassroomDiagramKind) -> Unit = {},
    geometryActions: BoardGeometryActions = BoardGeometryActions(),
    stemToolsActions: BoardStemToolsActions = BoardStemToolsActions(),
    onSaveEquation: (String, ColorToken, Double) -> Unit = { _, _, _ -> },
    onDismissEquationDialog: () -> Unit = {},
    onSelectSolverOperation: (MathOperation) -> Unit = {},
    onSolveExpression: (String) -> Unit = {},
    onSolverInputChanged: () -> Unit = {},
    onInsertSolvedSteps: (ColorToken, Double) -> Unit = { _, _ -> },
    onInsertImageClick: () -> Unit = {},
    onConfirmImageAlt: (String) -> Unit = {},
    onDismissImageAltDialog: () -> Unit = {},
    onSelectColor: (ColorToken) -> Unit = {},
    onUndo: () -> Unit = {},
    onRedo: () -> Unit = {},
    onPreviousPage: () -> Unit = {},
    onNextPage: () -> Unit = {},
    onAddPage: () -> Unit = {},
    onDeletePage: () -> Unit = {},
    onPageBackgroundSelected: (PageBackground) -> Unit = {},
    onJumpToPage: (PageId) -> Unit = {},
    onSetPageTitle: (PageId, String?) -> Unit = { _, _ -> },
    onReorderPage: (PageId, Int) -> Unit = { _, _ -> },
    onDuplicatePage: () -> Unit = {},
    onClearPage: () -> Unit = {},
    onBringSelectionToFront: () -> Unit = {},
    onSendSelectionToBack: () -> Unit = {},
    onSelectPenWidthPreset: (PenWidthPreset) -> Unit = {},
    onSelectHighlighterWidthPreset: (HighlighterWidthPreset) -> Unit = {},
    onToggleStylusOnly: () -> Unit = {},
    onStylusOnlyFingerIgnored: () -> Unit = {},
    onStylusOnlyHintDismissed: () -> Unit = {},
    onDeletedPageAnnouncementShown: () -> Unit = {},
    onPageJumpAnnouncementShown: () -> Unit = {},
    onAllBoardsClick: () -> Unit = {},
    onAutopilotClick: () -> Unit = {},
    onAskAutopilotClick: (String) -> Unit = {},
    onPresentClick: () -> Unit = {},
    onShareClick: () -> Unit = {},
    onSettingsClick: () -> Unit = {},
    onViewportChange: (Viewport) -> Unit = {},
    onZoomOut: () -> Unit = {},
    onFitPage: () -> Unit = {},
    onZoomIn: () -> Unit = {},
    onMovePage: (PanDirection) -> Unit = {},
    pageThumbnails: Map<PageId, ByteArray> = emptyMap(),
    onLoadPageThumbnails: () -> Unit = {},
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
        onSelectionChanged = onSelectionChanged,
        onMoveSelectionCommit = onMoveSelectionCommit,
        onShapeCreated = onShapeCreated,
        onPageTap = onPageTap,
        onResizeSelectionCommit = onResizeSelectionCommit,
        onGeometryToolboxChange = geometryActions.onStateChange,
    )
    BoardScreenFrame(
        uiState = uiState,
        slotState = slotState,
        actions = BoardScreenActions(
            onSelectTool, onSelectLasso, onDuplicateSelection, onDeleteSelection, onClearSelection,
            onEditSelectedElement, onSelectShape, onToggleShapeFilled, onSelectTextTool,
            onInsertEquationClick, onInsertImageClick, onInsertDiagram, geometryActions, stemToolsActions,
            onSelectColor, onUndo, onRedo, onPreviousPage, onNextPage, onAddPage, onDeletePage,
            onPageBackgroundSelected, onJumpToPage, onSetPageTitle, onReorderPage, onDuplicatePage, onClearPage,
            onBringSelectionToFront, onSendSelectionToBack, onSelectPenWidthPreset, onSelectHighlighterWidthPreset,
            onToggleStylusOnly,
            onStylusOnlyHintDismissed, onDeletedPageAnnouncementShown, onPageJumpAnnouncementShown,
            onAllBoardsClick, onAutopilotClick, onPresentClick, onShareClick, onSettingsClick, onViewportChange,
            onZoomOut, onFitPage, onZoomIn, onMovePage,
            onCopySelection, onPasteClipboard, onImportPdfClick,
            onPdfImportFeedbackShown, onClipboardFeedbackShown,
            onSnapToShape, onShapeSnapFeedbackShown,
            onRotateLeft, onRotateRight, onRotate90, onResetRotation, onRotationFeedbackShown,
            onFlipHorizontal, onFlipVertical,
            onConvertToText, onHandwritingFeedbackShown,
            onLoadPageThumbnails,
        ),
        pageThumbnails = pageThumbnails,
        modifier = modifier,
        pageContent = pageContent,
    )
    BoardElementDialogHost(
        uiState = uiState, onSaveText = onSaveText, onDismissTextDialog = onDismissTextDialog,
        onSaveEquation = onSaveEquation, onDismissEquationDialog = onDismissEquationDialog,
        onConfirmImageAlt = onConfirmImageAlt, onDismissImageAltDialog = onDismissImageAltDialog,
        onSelectSolverOperation = onSelectSolverOperation, onSolveExpression = onSolveExpression,
        onSolverInputChanged = onSolverInputChanged, onInsertSolvedSteps = onInsertSolvedSteps,
        onAskAutopilotClick = onAskAutopilotClick,
    )
    BoardGraphPlotterSlot(uiState = uiState, actions = stemToolsActions)
}

private data class BoardScreenActions(
    val onSelectTool: (DrawingTool) -> Unit,
    val onSelectLasso: () -> Unit,
    val onDuplicateSelection: () -> Unit,
    val onDeleteSelection: () -> Unit,
    val onClearSelection: () -> Unit,
    val onEditSelectedElement: () -> Unit,
    val onSelectShape: (ShapeKind) -> Unit,
    val onToggleShapeFilled: () -> Unit,
    val onSelectTextTool: () -> Unit,
    val onInsertEquationClick: () -> Unit,
    val onInsertImageClick: () -> Unit,
    val onInsertDiagram: (ClassroomDiagramKind) -> Unit,
    val geometryActions: BoardGeometryActions,
    val stemToolsActions: BoardStemToolsActions,
    val onSelectColor: (ColorToken) -> Unit,
    val onUndo: () -> Unit,
    val onRedo: () -> Unit,
    val onPreviousPage: () -> Unit,
    val onNextPage: () -> Unit,
    val onAddPage: () -> Unit,
    val onDeletePage: () -> Unit,
    val onPageBackgroundSelected: (PageBackground) -> Unit,
    val onJumpToPage: (PageId) -> Unit,
    val onSetPageTitle: (PageId, String?) -> Unit,
    val onReorderPage: (PageId, Int) -> Unit,
    val onDuplicatePage: () -> Unit,
    val onClearPage: () -> Unit,
    val onBringSelectionToFront: () -> Unit,
    val onSendSelectionToBack: () -> Unit,
    val onSelectPenWidthPreset: (PenWidthPreset) -> Unit,
    val onSelectHighlighterWidthPreset: (HighlighterWidthPreset) -> Unit,
    val onToggleStylusOnly: () -> Unit,
    val onStylusOnlyHintDismissed: () -> Unit,
    val onDeletedPageAnnouncementShown: () -> Unit,
    val onPageJumpAnnouncementShown: () -> Unit,
    val onAllBoardsClick: () -> Unit,
    val onAutopilotClick: () -> Unit,
    val onPresentClick: () -> Unit,
    val onShareClick: () -> Unit,
    val onSettingsClick: () -> Unit,
    val onViewportChange: (Viewport) -> Unit,
    val onZoomOut: () -> Unit,
    val onFitPage: () -> Unit,
    val onZoomIn: () -> Unit,
    val onMovePage: (PanDirection) -> Unit,
    val onCopySelection: () -> Unit,
    val onPasteClipboard: () -> Unit,
    val onImportPdfClick: () -> Unit,
    val onPdfImportFeedbackShown: () -> Unit,
    val onClipboardFeedbackShown: () -> Unit,
    val onSnapToShape: () -> Unit,
    val onShapeSnapFeedbackShown: () -> Unit,
    val onRotateLeft: () -> Unit,
    val onRotateRight: () -> Unit,
    val onRotate90: () -> Unit,
    val onResetRotation: () -> Unit,
    val onRotationFeedbackShown: () -> Unit,
    val onFlipHorizontal: () -> Unit,
    val onFlipVertical: () -> Unit,
    val onConvertToText: () -> Unit,
    val onHandwritingFeedbackShown: () -> Unit,
    val onLoadPageThumbnails: () -> Unit,
)

@Composable
private fun BoardScreenFrame(
    uiState: BoardUiState,
    slotState: BoardPageSlotState,
    actions: BoardScreenActions,
    pageThumbnails: Map<PageId, ByteArray>,
    modifier: Modifier,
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
                onZoomIn = actions.onZoomIn,
                onZoomOut = actions.onZoomOut,
                onFitPage = actions.onFitPage,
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
            actions = actions,
            pageThumbnails = pageThumbnails,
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
    actions: BoardScreenActions,
    pageThumbnails: Map<PageId, ByteArray>,
    pageContent: @Composable (BoardPageSlotState) -> Unit,
) {
    val showAllBoardsInToolbar = layoutConfig.toolbarPlacement == ToolbarPlacement.START_COLUMN
    BoardScreenLayout(
        layoutConfig = layoutConfig,
        safeInsets = safeInsets,
        pageBar = {
            BoardPageBar(
                uiState, layoutConfig.pageBarPlacement, actions.onPreviousPage, actions.onNextPage,
                actions.onAddPage, actions.onDeletePage, showAllBoardsButton = !showAllBoardsInToolbar,
                onAllBoardsClick = actions.onAllBoardsClick,
                onPageBackgroundSelected = actions.onPageBackgroundSelected, onJumpToPage = actions.onJumpToPage,
                onSetPageTitle = actions.onSetPageTitle, onReorderPage = actions.onReorderPage,
                onImportPdfClick = actions.onImportPdfClick, onPasteClipboard = actions.onPasteClipboard,
                onDuplicatePage = actions.onDuplicatePage, onClearPage = actions.onClearPage,
                onAutopilotClick = actions.onAutopilotClick,
                onPresentClick = actions.onPresentClick, onShareClick = actions.onShareClick,
                onSettingsClick = actions.onSettingsClick, showZoomControls = !showAllBoardsInToolbar,
                onZoomOut = actions.onZoomOut, onFitPage = actions.onFitPage, onZoomIn = actions.onZoomIn,
                pageThumbnails = pageThumbnails,
                onLoadPageThumbnails = actions.onLoadPageThumbnails,
            )
        },
        toolbar = {
            BoardToolbar(
                uiState, layoutConfig.toolbarPlacement, layoutConfig.inlinePalette,
                hasTopBar = layoutConfig.pageBarPlacement == PageBarPlacement.TOP_BAR,
                onSelectTool = actions.onSelectTool, onSelectColor = actions.onSelectColor,
                onToggleStylusOnly = actions.onToggleStylusOnly, onUndo = actions.onUndo, onRedo = actions.onRedo,
                showAllBoardsButton = showAllBoardsInToolbar, onAllBoardsClick = actions.onAllBoardsClick,
                showZoomControls = showAllBoardsInToolbar, onZoomOut = actions.onZoomOut,
                onFitPage = actions.onFitPage, onZoomIn = actions.onZoomIn, onSelectLasso = actions.onSelectLasso,
                onSelectShape = actions.onSelectShape, onToggleShapeFilled = actions.onToggleShapeFilled,
                onSelectTextTool = actions.onSelectTextTool,
                onInsertEquationClick = actions.onInsertEquationClick,
                onInsertImageClick = actions.onInsertImageClick,
                onInsertDiagram = actions.onInsertDiagram,
                onOpenGeometryBox = actions.geometryActions.onOpenGeometryBox,
                onOpenGraphPlotter = actions.stemToolsActions.onOpenGraphPlotter,
                onOpenCalculator = actions.stemToolsActions.onOpenCalculator,
                onSelectPenWidthPreset = actions.onSelectPenWidthPreset,
                onSelectHighlighterWidthPreset = actions.onSelectHighlighterWidthPreset,
                compactInsertMenu = layoutConfig.compactInsertMenu,
            )
        },
        page = {
            BoardPageSurfaceFrame(
                uiState = uiState,
                slotState = slotState,
                pageEdgeColor = pageEdgeColor,
                pageDescription = pageDescription,
                compactArrangeMenu = layoutConfig.compactArrangeMenu,
                isCalculatorFloating = !layoutConfig.compactInsertMenu,
                actions = actions,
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
    onSelectionChanged: (List<ElementId>) -> Unit,
    onMoveSelectionCommit: (List<ElementId>, Double, Double) -> Unit,
    onShapeCreated: (ShapeKind, Bounds) -> Unit,
    onPageTap: (Double, Double, ElementId?) -> Unit,
    onResizeSelectionCommit: (List<ElementId>, Bounds, Bounds) -> Unit,
    onGeometryToolboxChange: (GeometryToolboxState) -> Unit,
): BoardPageSlotState {
    val colors = ChalkmateTheme.colors
    val boardInteractive = uiState.isReady && !uiState.isCorrupt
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
        lassoEnabled = uiState.isLassoActive && boardInteractive,
        selectedElementIds = uiState.selectedElementIds,
        onSelectionChanged = onSelectionChanged,
        onMoveSelectionCommit = onMoveSelectionCommit,
        elements = uiState.currentElements,
        activeShapeKind = uiState.activeShapeKind.takeIf { boardInteractive },
        shapeFillColor = uiState.activeShapeFillColor,
        textTapEnabled = uiState.isTextToolActive && boardInteractive,
        onShapeCreated = onShapeCreated,
        onPageTap = onPageTap,
        onResizeSelectionCommit = onResizeSelectionCommit,
        resizeHandleFillColor = colors.board.resizeHandleFill,
        resizeHandleStrokeColor = colors.board.resizeHandleStroke,
        imagePlaceholderSurfaceColor = colors.board.imagePlaceholderSurface,
        imagePlaceholderBorderColor = colors.board.imagePlaceholderBorder,
        imagePlaceholderIconColor = colors.board.imagePlaceholderIcon,
        penWidthPreset = uiState.penWidthPreset,
        highlighterWidthPreset = uiState.highlighterWidthPreset,
        geometryToolbox = if (boardInteractive) uiState.geometryToolbox else GeometryToolboxState(),
        onGeometryToolboxChange = onGeometryToolboxChange,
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
    compactArrangeMenu: Boolean,
    isCalculatorFloating: Boolean,
    actions: BoardScreenActions,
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
            .boardPageScrollSemantics(uiState.viewport, actions.onViewportChange)
            .semantics {
                isTraversalGroup = true
                traversalIndex = TRAVERSAL_INDEX_PAGE_AREA
                contentDescription = pageDescription
            },
    ) {
        if (uiState.isCorrupt) {
            BoardCorruptErrorContent(modifier = Modifier.align(Alignment.Center))
        } else {
            BoardPageSurfaceBody(uiState, slotState, compactArrangeMenu, isCalculatorFloating, actions, pageContent)
        }
        BoardAnnouncementsOverlay(
            deletedPageNumber = uiState.deletedPageNumber,
            showStylusOnlyHint = uiState.showStylusOnlyHint,
            showPageJumpAnnouncement = uiState.showPageJumpAnnouncement,
            pageNumber = uiState.pageNumber,
            pageCount = uiState.pageCount,
            itemCount = uiState.itemCount,
            onDeletedPageAnnouncementShown = actions.onDeletedPageAnnouncementShown,
            onStylusOnlyHintDismissed = actions.onStylusOnlyHintDismissed,
            onPageJumpAnnouncementShown = actions.onPageJumpAnnouncementShown,
            isImportingPdf = uiState.isImportingPdf,
            pdfImportFeedback = uiState.pdfImportFeedback,
            clipboardFeedback = uiState.clipboardFeedback,
            onPdfImportFeedbackShown = actions.onPdfImportFeedbackShown,
            onClipboardFeedbackShown = actions.onClipboardFeedbackShown,
            shapeSnapFeedback = uiState.shapeSnapFeedback,
            onShapeSnapFeedbackShown = actions.onShapeSnapFeedbackShown,
            isCheckingHandwritingModel = uiState.isCheckingHandwritingModel,
            handwritingFeedback = uiState.handwritingFeedback,
            onHandwritingFeedbackShown = actions.onHandwritingFeedbackShown,
            onOpenSettingsClick = actions.onSettingsClick,
            rotationFeedback = uiState.rotationFeedback,
            onRotationFeedbackShown = actions.onRotationFeedbackShown,
            modifier = Modifier.align(Alignment.TopCenter),
        )
    }
}

@Composable
private fun androidx.compose.foundation.layout.BoxScope.BoardPageSurfaceBody(
    uiState: BoardUiState,
    slotState: BoardPageSlotState,
    compactArrangeMenu: Boolean,
    isCalculatorFloating: Boolean,
    actions: BoardScreenActions,
    pageContent: @Composable (BoardPageSlotState) -> Unit,
) {
    pageContent(slotState)
    BoardAiBadgesOverlay(uiState = uiState)
    BoardFloatingCalculatorSlot(
        uiState,
        isCalculatorFloating,
        actions.stemToolsActions,
        Modifier.align(Alignment.TopEnd).padding(ChalkmateDimensions.AnnouncementMargin),
    )
    if (!uiState.isReady && uiState.strokesLoaded) {
        Box(
            Modifier.fillMaxSize().pointerInput(Unit) {
                awaitPointerEventScope {
                    while (true) awaitPointerEvent(PointerEventPass.Initial).changes.forEach { it.consume() }
                }
            },
        )
    }
    BoardMovePageButtons(viewport = uiState.viewport, enabled = !uiState.isCorrupt, onMovePage = actions.onMovePage)
    val bottomModifier = Modifier.align(Alignment.BottomCenter).padding(ChalkmateDimensions.AnnouncementMargin)
    if (uiState.geometryToolbox.activeTool != null) {
        GeometryBoxTray(
            state = uiState.geometryToolbox,
            enabled = uiState.isReady && !uiState.isWritingGroup && !uiState.isCorrupt,
            actions = actions.geometryActions,
            modifier = bottomModifier,
        )
    } else if (uiState.hasSelection) {
        LassoSelectionBar(
            selectedCount = uiState.selectedElementCount,
            enabled = uiState.isReady && !uiState.isWritingGroup && !uiState.isCorrupt,
            onDuplicate = actions.onDuplicateSelection, onDelete = actions.onDeleteSelection,
            onClear = actions.onClearSelection,
            showEdit = uiState.singleSelectedEditableElement != null, onEdit = actions.onEditSelectedElement,
            showSnapToShape = uiState.singleSelectedStrokeId != null, onSnapToShape = actions.onSnapToShape,
            showConvertToText = uiState.selectedPureStrokeIds.isNotEmpty(), onConvertToText = actions.onConvertToText,
            showZOrder = uiState.canReorderSelectedElements,
            onBringToFront = actions.onBringSelectionToFront, onSendToBack = actions.onSendSelectionToBack,
            onCopy = actions.onCopySelection,
            showRotate = uiState.singleSelectedElementId != null,
            canResetRotation = uiState.canResetSelectedElementRotation,
            onRotateLeft = actions.onRotateLeft, onRotateRight = actions.onRotateRight,
            onRotate90 = actions.onRotate90, onResetRotation = actions.onResetRotation,
            showFlip = true, canFlip = uiState.canFlipSelectedElements,
            onFlipHorizontal = actions.onFlipHorizontal, onFlipVertical = actions.onFlipVertical,
            compactArrangeMenu = compactArrangeMenu, modifier = bottomModifier,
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
