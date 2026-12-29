package com.chalkmate.feature.board.internal

import androidx.lifecycle.SavedStateHandle
import com.chalkmate.core.domain.api.CalculatorState
import com.chalkmate.core.domain.api.DrawingTool
import com.chalkmate.core.domain.api.GeometryToolboxState
import com.chalkmate.core.domain.api.GraphPlotterState
import com.chalkmate.core.domain.api.PageOpReader
import com.chalkmate.core.domain.api.PageRevision
import com.chalkmate.core.domain.api.PageRevisionReader
import com.chalkmate.core.domain.api.SessionSettings
import com.chalkmate.core.model.Board
import com.chalkmate.core.model.BoardId
import com.chalkmate.core.model.BoardReducer
import com.chalkmate.core.model.Bounds
import com.chalkmate.core.model.CanvasOp
import com.chalkmate.core.model.ColorToken
import com.chalkmate.core.model.ElementId
import com.chalkmate.core.model.HighlighterWidthPreset
import com.chalkmate.core.model.Page
import com.chalkmate.core.model.PageId
import com.chalkmate.core.model.PenWidthPreset
import com.chalkmate.core.model.ShapeKind
import com.chalkmate.core.model.UndoRedoHistory
import com.chalkmate.core.model.Viewport
import com.chalkmate.feature.board.api.BoardUiState
import com.chalkmate.feature.board.api.ClipboardFeedback
import com.chalkmate.feature.board.api.EquationSolverUiState
import com.chalkmate.feature.board.api.HandwritingFeedback
import com.chalkmate.feature.board.api.PdfImportFeedback
import com.chalkmate.feature.board.api.RotationFeedback
import com.chalkmate.feature.board.api.ShapeSnapFeedback
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.withContext

internal object BoardSavedState {
    private const val KEY_BOARD_ID = "board_id"
    private const val KEY_PAGE_ID = "page_id"
    private const val KEY_SELECTED_TOOL = "selected_tool"
    private const val KEY_LAST_INKING_TOOL = "last_inking_tool"
    private const val KEY_PEN_COLOR = "pen_color"
    private const val KEY_HIGHLIGHTER_COLOR = "highlighter_color"
    private const val KEY_STYLUS_ONLY = "stylus_only"
    private const val KEY_PEN_WIDTH_PRESET = "pen_width_preset"
    private const val KEY_HIGHLIGHTER_WIDTH_PRESET = "highlighter_width_preset"
    private const val KEY_VIEWPORT_ZOOM = "viewport_zoom"
    private const val KEY_VIEWPORT_ORIGIN_X = "viewport_origin_x"
    private const val KEY_VIEWPORT_ORIGIN_Y = "viewport_origin_y"

    fun readSavedBoardId(handle: SavedStateHandle): BoardId? =
        handle.get<String>(KEY_BOARD_ID)?.takeIf(BoardId::isValid)?.let(::BoardId)

    fun readSavedPageId(handle: SavedStateHandle): PageId? =
        handle.get<String>(KEY_PAGE_ID)?.takeIf(PageId::isValid)?.let(::PageId)

    fun readInitialSettings(handle: SavedStateHandle): SessionSettings = mergeToolSettings(
        handle = handle,
        fallback = SessionSettings(),
    ).copy(
        lastBoardId = readSavedBoardId(handle),
        lastPageId = readSavedPageId(handle),
    )

    fun mergeToolSettings(handle: SavedStateHandle, fallback: SessionSettings): SessionSettings {
        val selectedTool = handle.get<String>(KEY_SELECTED_TOOL)?.let(::parseToolOrNull)
            ?: fallback.selectedTool
        val rawInkingTool = handle.get<String>(KEY_LAST_INKING_TOOL)
            ?.let(::parseToolOrNull)
            ?.takeIf { it != DrawingTool.ERASER }
        val lastInkingTool = when {
            selectedTool != DrawingTool.ERASER -> selectedTool
            rawInkingTool != null -> rawInkingTool
            else -> fallback.lastInkingTool
        }
        val penColor = handle.get<String>(KEY_PEN_COLOR)?.takeIf(ColorToken::isValid)?.let(::ColorToken)
            ?: fallback.penColor
        val highlighterColor = handle.get<String>(KEY_HIGHLIGHTER_COLOR)
            ?.takeIf(ColorToken::isValid)
            ?.let(::ColorToken)
            ?: fallback.highlighterColor
        val stylusOnly = handle.get<Boolean>(KEY_STYLUS_ONLY) ?: fallback.stylusOnly
        val penWidthPreset = handle.get<String>(KEY_PEN_WIDTH_PRESET)?.let(::parsePenWidthOrNull)
            ?: fallback.penWidthPreset
        val highlighterWidthPreset = handle.get<String>(KEY_HIGHLIGHTER_WIDTH_PRESET)
            ?.let(::parseHighlighterWidthOrNull)
            ?: fallback.highlighterWidthPreset
        return fallback.copy(
            selectedTool = selectedTool,
            lastInkingTool = lastInkingTool,
            penColor = penColor,
            highlighterColor = highlighterColor,
            stylusOnly = stylusOnly,
            penWidthPreset = penWidthPreset,
            highlighterWidthPreset = highlighterWidthPreset,
        )
    }

    fun readViewport(handle: SavedStateHandle): Viewport {
        val zoom = handle.get<Double>(KEY_VIEWPORT_ZOOM) ?: return Viewport.FIT
        val originX = handle.get<Double>(KEY_VIEWPORT_ORIGIN_X) ?: 0.0
        val originY = handle.get<Double>(KEY_VIEWPORT_ORIGIN_Y) ?: 0.0
        return Viewport.clamped(zoom = zoom, originX = originX, originY = originY)
    }

    fun writeViewport(handle: SavedStateHandle, viewport: Viewport) {
        val clamped = viewport.clamped()
        handle[KEY_VIEWPORT_ZOOM] = clamped.zoom
        handle[KEY_VIEWPORT_ORIGIN_X] = clamped.originX
        handle[KEY_VIEWPORT_ORIGIN_Y] = clamped.originY
    }

    fun writeAll(handle: SavedStateHandle, settings: SessionSettings) {
        val boardId = settings.lastBoardId
        if (boardId != null) handle[KEY_BOARD_ID] = boardId.value else handle.remove<String>(KEY_BOARD_ID)
        val pageId = settings.lastPageId
        if (pageId != null) handle[KEY_PAGE_ID] = pageId.value else handle.remove<String>(KEY_PAGE_ID)
        handle[KEY_SELECTED_TOOL] = settings.selectedTool.name
        handle[KEY_LAST_INKING_TOOL] = settings.lastInkingTool.name
        handle[KEY_PEN_COLOR] = settings.penColor.value
        handle[KEY_HIGHLIGHTER_COLOR] = settings.highlighterColor.value
        handle[KEY_STYLUS_ONLY] = settings.stylusOnly
        handle[KEY_PEN_WIDTH_PRESET] = settings.penWidthPreset.name
        handle[KEY_HIGHLIGHTER_WIDTH_PRESET] = settings.highlighterWidthPreset.name
    }

    private fun parseToolOrNull(raw: String): DrawingTool? = DrawingTool.entries.firstOrNull { it.name == raw }

    private fun parsePenWidthOrNull(raw: String): PenWidthPreset? =
        PenWidthPreset.entries.firstOrNull { it.name == raw }

    private fun parseHighlighterWidthOrNull(raw: String): HighlighterWidthPreset? =
        HighlighterWidthPreset.entries.firstOrNull { it.name == raw }
}

internal sealed interface HistoryPageTransition {
    data class SwitchBeforeMutation(val pageId: PageId) : HistoryPageTransition

    data class ShowAfterMutation(val pageId: PageId) : HistoryPageTransition

    data object Stay : HistoryPageTransition
}

internal fun planHistoryPageTransition(
    targetGroup: UndoRedoHistory.PendingGroup,
    pages: List<Page>,
    currentPageId: PageId?,
): HistoryPageTransition = when {
    targetGroup.ops.any { it.revertedOp.pageId == null } -> HistoryPageTransition.Stay

    targetGroup.ops.any { it.revertedOp is CanvasOp.RemovePage } ->
        HistoryPageTransition.ShowAfterMutation(targetGroup.pageId)

    targetGroup.ops.any { it.revertedOp is CanvasOp.CreatePage } ->
        pageBeforeRemovedPage(pages, targetGroup.pageId)
            ?.takeIf { it != currentPageId }
            ?.let(HistoryPageTransition::SwitchBeforeMutation)
            ?: HistoryPageTransition.Stay

    else ->
        targetGroup.pageId
            .takeIf { it != currentPageId && pages.any { page -> page.id == it } }
            ?.let(HistoryPageTransition::SwitchBeforeMutation)
            ?: HistoryPageTransition.Stay
}

internal fun resolvePageIdForBoard(board: Board, savedPageId: PageId?, persisted: SessionSettings): PageId {
    val persistedPage = persisted.lastPageFor(board.id)
    return when {
        savedPageId != null && board.pages.any { it.id == savedPageId } -> savedPageId
        persistedPage != null && board.pages.any { it.id == persistedPage } -> persistedPage
        else -> board.pages.first().id
    }
}

internal fun pageBeforeRemovedPage(pages: List<Page>, removedPageId: PageId): PageId? {
    val removedIndex = pages.indexOfFirst { it.id == removedPageId }
    return if (removedIndex > 0) {
        pages[removedIndex - 1].id
    } else {
        pages.firstOrNull { it.id != removedPageId }?.id
    }
}

@Suppress("LongParameterList") // Projects immutable BoardUiState from VM snapshot and transient flags.
internal fun projectBoardUiState(
    snapshot: UndoRedoHistory.Snapshot?,
    selectedPageId: PageId?,
    settings: SessionSettings,
    isReady: Boolean,
    isWritingGroup: Boolean = false,
    showStylusOnlyHint: Boolean = false,
    deletedPageNumber: Int? = null,
    isCorrupt: Boolean = false,
    pendingPageId: PageId? = null,
    pageRevision: Long? = null,
    viewport: Viewport = Viewport.FIT,
    pageFirstPreview: Page? = null,
    showPageJumpAnnouncement: Boolean = false,
    isLassoActive: Boolean = false,
    selectedElementIds: List<ElementId> = emptyList(),
    activeShapeKind: ShapeKind? = null,
    shapeFilled: Boolean = false,
    isTextToolActive: Boolean = false,
    pendingTextInsertBounds: Bounds? = null,
    editingTextElementId: ElementId? = null,
    pendingEquationInsertBounds: Bounds? = null,
    pendingEquationInitialLatex: String = "",
    editingEquationElementId: ElementId? = null,
    editingImageAltElementId: ElementId? = null,
    hasPendingImageInsert: Boolean = false,
    isImportingPdf: Boolean = false,
    hasClipboardItems: Boolean = false,
    pdfImportFeedback: PdfImportFeedback? = null,
    clipboardFeedback: ClipboardFeedback? = null,
    shapeSnapFeedback: ShapeSnapFeedback? = null,
    isCheckingHandwritingModel: Boolean = false,
    handwritingFeedback: HandwritingFeedback? = null,
    rotationFeedback: RotationFeedback? = null,
    equationSolver: EquationSolverUiState = EquationSolverUiState(),
    geometryToolbox: GeometryToolboxState = GeometryToolboxState(),
    isGraphPlotterOpen: Boolean = false,
    graphPlotter: GraphPlotterState = GraphPlotterState(),
    isCalculatorOpen: Boolean = false,
    calculator: CalculatorState = CalculatorState(),
): BoardUiState {
    val showPreview = snapshot == null && pageFirstPreview != null && !isCorrupt
    val (pages, resolvedIndex) = resolveVisiblePages(snapshot, pageFirstPreview, showPreview, selectedPageId)
    val canMutate = isReady && !isWritingGroup && !isCorrupt
    return BoardUiState(
        boardId = snapshot?.board?.id ?: settings.lastBoardId,
        pages = pages,
        currentPage = pages.getOrNull(resolvedIndex),
        currentPageIndex = resolvedIndex,
        selectedTool = settings.selectedTool,
        lastInkingTool = settings.lastInkingTool,
        penColor = settings.penColor,
        highlighterColor = settings.highlighterColor,
        canUndo = canMutate && (snapshot?.canUndo ?: false),
        canRedo = canMutate && (snapshot?.canRedo ?: false),
        isReady = isReady,
        canDeletePage = canMutate && pages.size > 1,
        isWritingGroup = isWritingGroup,
        stylusOnly = settings.stylusOnly,
        showStylusOnlyHint = showStylusOnlyHint,
        deletedPageNumber = deletedPageNumber,
        isCorrupt = isCorrupt,
        pendingPageId = pendingPageId,
        pageRevision = pageRevision,
        strokesLoaded = isReady || showPreview,
        viewport = viewport,
        defaultPageBackground = settings.defaultPageBackground,
        showPageJumpAnnouncement = showPageJumpAnnouncement,
        isLassoActive = isLassoActive,
        selectedElementIds = selectedElementIds,
        activeShapeKind = activeShapeKind,
        shapeFilled = shapeFilled,
        isTextToolActive = isTextToolActive,
        pendingTextInsertBounds = pendingTextInsertBounds,
        editingTextElementId = editingTextElementId,
        pendingEquationInsertBounds = pendingEquationInsertBounds,
        pendingEquationInitialLatex = pendingEquationInitialLatex,
        editingEquationElementId = editingEquationElementId,
        editingImageAltElementId = editingImageAltElementId,
        hasPendingImageInsert = hasPendingImageInsert,
        penWidthPreset = settings.penWidthPreset,
        highlighterWidthPreset = settings.highlighterWidthPreset,
        isImportingPdf = isImportingPdf,
        hasClipboardItems = hasClipboardItems,
        pdfImportFeedback = pdfImportFeedback,
        clipboardFeedback = clipboardFeedback,
        shapeSnapFeedback = shapeSnapFeedback,
        isCheckingHandwritingModel = isCheckingHandwritingModel,
        handwritingFeedback = handwritingFeedback,
        rotationFeedback = rotationFeedback,
        aiAuthoredElementIds = snapshot?.aiAuthoredElementIds.orEmpty(),
        equationSolver = equationSolver,
        geometryToolbox = geometryToolbox,
        isGraphPlotterOpen = isGraphPlotterOpen,
        graphPlotter = graphPlotter,
        isCalculatorOpen = isCalculatorOpen,
        calculator = calculator,
    )
}

private fun resolveVisiblePages(
    snapshot: UndoRedoHistory.Snapshot?,
    pageFirstPreview: Page?,
    showPreview: Boolean,
    selectedPageId: PageId?,
): Pair<List<Page>, Int> {
    val pages = when {
        snapshot != null -> snapshot.board.pages
        showPreview && pageFirstPreview != null -> listOf(pageFirstPreview)
        else -> emptyList()
    }
    val index = when {
        pages.isEmpty() -> -1
        selectedPageId == null -> 0
        else -> pages.indexOfFirst { it.id == selectedPageId }.let { found -> if (found >= 0) found else 0 }
    }
    return pages to index
}

internal fun mergeExternalSessionSettings(
    current: SessionSettings,
    emitted: SessionSettings,
    lastObservedStylusOnly: Boolean?,
): SessionSettings {
    val stylusChangedExternally = lastObservedStylusOnly != null && emitted.stylusOnly != lastObservedStylusOnly
    return current.copy(
        defaultPageBackground = emitted.defaultPageBackground,
        themeMode = emitted.themeMode,
        stylusOnly = if (stylusChangedExternally) emitted.stylusOnly else current.stylusOnly,
    )
}

internal fun applyBoardOwnedSettingsOnto(existing: SessionSettings, latest: SessionSettings): SessionSettings =
    existing.copy(
        lastBoardId = latest.lastBoardId,
        lastPageId = latest.lastPageId,
        selectedTool = latest.selectedTool,
        lastInkingTool = latest.lastInkingTool,
        penColor = latest.penColor,
        highlighterColor = latest.highlighterColor,
        stylusOnly = latest.stylusOnly,
        penWidthPreset = latest.penWidthPreset,
        highlighterWidthPreset = latest.highlighterWidthPreset,
        lastPageByBoard = latest.lastPageByBoard,
        startOnHome = latest.startOnHome,
    )

@Suppress("TooGenericExceptionCaught") // Corrupt or missing page-first data falls back silently to the full load.
internal suspend fun readPageFirstPreviewSafely(
    pageOpReader: PageOpReader,
    computeDispatcher: CoroutineDispatcher,
    boardId: BoardId,
    pageId: PageId,
): Page? = try {
    val pageOps = pageOpReader.getPageOps(boardId, pageId)
    if (pageOps.isEmpty()) {
        null
    } else {
        withContext(computeDispatcher) {
            val normalized = pageOps.map { op ->
                if (op is CanvasOp.CreatePage) op.copy(page = op.page.copy(index = 0)) else op
            }
            BoardReducer.reduce(boardId, normalized).pages.firstOrNull { it.id == pageId }
        }
    }
} catch (e: CancellationException) {
    throw e
} catch (_: Exception) {
    null
}

@Suppress("TooGenericExceptionCaught") // Cache revision lookup failure falls back cleanly to stroke rendering.
internal suspend fun readPageRevisionSafely(
    pageRevisionReader: PageRevisionReader,
    boardId: BoardId,
    pageId: PageId,
): PageRevision? = try {
    pageRevisionReader.getPageRevision(boardId, pageId)
} catch (e: CancellationException) {
    throw e
} catch (_: Exception) {
    null
}
