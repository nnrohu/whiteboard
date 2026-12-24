package com.chalkmate.app

import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.chalkmate.core.designsystem.ChalkmateColors
import com.chalkmate.core.designsystem.ChalkmateDimensions
import com.chalkmate.core.designsystem.ChalkmateTheme
import com.chalkmate.core.domain.api.DEFAULT_SHAPE_STROKE_WIDTH
import com.chalkmate.core.domain.api.DrawingTool
import com.chalkmate.core.domain.api.IdGenerator
import com.chalkmate.core.ink.api.InkDrawingSurface
import com.chalkmate.core.ink.api.InkImageProvider
import com.chalkmate.core.ink.api.InkLassoStyle
import com.chalkmate.core.ink.api.InkPlaceholderColors
import com.chalkmate.core.ink.api.InkPresentSurface
import com.chalkmate.core.ink.api.InkShapeTool
import com.chalkmate.core.ink.api.InkSurfacePalette
import com.chalkmate.core.ink.api.InkSurfaceTool
import com.chalkmate.feature.board.api.BoardPageSlotState
import com.chalkmate.feature.present.api.PresentPageSlotState

/**
 * Connects [BoardPageSlotState] emitted by `feature:board` to `core:ink`'s [InkDrawingSurface]
 * without introducing a dependency from `feature:board` to `core:ink` (`ADR 0007`).
 */
@Composable
internal fun BoardInkPageSlot(
    slotState: BoardPageSlotState,
    idGenerator: IdGenerator,
    modifier: Modifier = Modifier,
    imageProvider: AppInkImageProvider? = null,
) {
    val activePageId = slotState.pageId ?: return
    val idProvider = remember(idGenerator) { idGenerator::nextElementId }
    val lassoStyle = ChalkmateTheme.colors.toInkLassoStyle()
    val loadedRevision = imageProvider?.loadedRevision?.collectAsStateWithLifecycle()?.value ?: 0
    LaunchedEffect(slotState.elements, imageProvider) {
        imageProvider?.preloadForElements(slotState.elements)
    }
    val resolvedProvider = remember(imageProvider, loadedRevision) {
        imageProvider?.let { store -> InkImageProvider { id -> store.getBitmap(id) } }
    }
    InkDrawingSurface(
        strokes = slotState.strokes,
        tool = slotState.toInkSurfaceTool(),
        palette = slotState.toInkSurfacePalette(),
        onStrokesFinished = slotState.onStrokesFinished,
        onEraseHits = slotState.onEraseHits,
        modifier = modifier.fillMaxSize(),
        pageId = activePageId,
        idProvider = idProvider,
        stylusOnly = slotState.stylusOnly,
        onFingerIgnored = slotState.onFingerIgnored,
        onDryPageDrawn = slotState.onDryPageDrawn,
        boardId = slotState.boardId,
        pageRevision = slotState.pageRevision,
        strokesLoaded = slotState.strokesLoaded,
        paletteVersion = slotState.paletteVersion,
        viewport = slotState.viewport,
        onViewportChange = slotState.onViewportChange,
        pageBackground = slotState.pageBackground,
        lassoEnabled = slotState.lassoEnabled,
        selectedElementIds = slotState.selectedElementIds,
        lassoStyle = lassoStyle,
        onSelectionChanged = slotState.onSelectionChanged,
        onMoveSelectionCommit = slotState.onMoveSelectionCommit,
        elements = slotState.elements,
        imageProvider = resolvedProvider,
        shapeTool = slotState.toInkShapeTool(),
        onShapeCreated = slotState.onShapeCreated,
        textTapEnabled = slotState.textTapEnabled,
        onPageTap = slotState.onPageTap,
        onResizeSelectionCommit = slotState.onResizeSelectionCommit,
        penWidth = slotState.penWidthPreset.widthPageUnits,
        highlighterWidth = slotState.highlighterWidthPreset.widthPageUnits,
    )
}

/**
 * Connects [PresentPageSlotState] emitted by `feature:present` to `core:ink`'s read-only
 * [InkPresentSurface] without introducing a dependency from `feature:present` to `core:ink`
 * (`ADR 0007`, `PR1`, `PR4`, `S6-10`).
 */
@Composable
internal fun PresentInkSurface(
    slot: PresentPageSlotState,
    modifier: Modifier = Modifier,
    imageProvider: AppInkImageProvider? = null,
) {
    val colors = ChalkmateTheme.colors
    val loadedRevision = imageProvider?.loadedRevision?.collectAsStateWithLifecycle()?.value ?: 0
    LaunchedEffect(slot.page.elements, imageProvider) {
        imageProvider?.preloadForElements(slot.page.elements)
    }
    val resolvedProvider = remember(imageProvider, loadedRevision) {
        imageProvider?.let { store -> InkImageProvider { id -> store.getBitmap(id) } }
    }
    InkPresentSurface(
        page = slot.page,
        palette = colors.toInkSurfacePalette(),
        laserColor = colors.board.laser,
        laserGlowColor = colors.board.laserGlow,
        modifier = modifier,
        laserEnabled = slot.laserEnabled,
        laserCoreWidth = ChalkmateDimensions.LaserCoreWidth,
        laserGlowWidth = ChalkmateDimensions.LaserGlowWidth,
        onCanvasTap = slot.onCanvasTap,
        boardId = slot.boardId,
        pageRevision = slot.pageRevision,
        imageProvider = resolvedProvider,
        spotlightEnabled = slot.spotlightEnabled,
        curtainEnabled = slot.curtainEnabled,
        quickMarkupEnabled = slot.quickMarkupEnabled,
        quickMarkupClearToken = slot.quickMarkupClearToken,
        quickMarkupColor = colors.board.laser,
    )
}

internal fun BoardPageSlotState.toInkSurfaceTool(): InkSurfaceTool = when (selectedTool) {
    DrawingTool.PEN -> InkSurfaceTool.Pen(selectedColor)
    DrawingTool.HIGHLIGHTER -> InkSurfaceTool.Highlighter(selectedColor)
    DrawingTool.ERASER -> InkSurfaceTool.Eraser
}

internal fun BoardPageSlotState.toInkShapeTool(): InkShapeTool? = activeShapeKind?.let { kind ->
    InkShapeTool(
        kind = kind,
        strokeColor = selectedColor,
        fillColor = shapeFillColor,
        strokeWidth = DEFAULT_SHAPE_STROKE_WIDTH,
    )
}

internal fun BoardPageSlotState.toInkSurfacePalette(): InkSurfacePalette {
    val defaults = InkPlaceholderColors.defaultFor(isDarkTheme)
    return InkSurfacePalette(
        pageColor = pageColor,
        isDarkTheme = isDarkTheme,
        strokeColors = strokeColors,
        patternLineColor = patternLineColor,
        patternDotColor = patternDotColor,
        placeholderColors = InkPlaceholderColors(
            surface = imagePlaceholderSurfaceColor.takeIf { it != Color.Unspecified } ?: defaults.surface,
            border = imagePlaceholderBorderColor.takeIf { it != Color.Unspecified } ?: defaults.border,
            icon = imagePlaceholderIconColor.takeIf { it != Color.Unspecified } ?: defaults.icon,
        ),
    )
}

internal fun ChalkmateColors.toInkSurfacePalette(): InkSurfacePalette = InkSurfacePalette(
    pageColor = board.page,
    isDarkTheme = isDark,
    strokeColors = strokeColors,
    patternLineColor = board.patternLine,
    patternDotColor = board.patternDot,
    placeholderColors = InkPlaceholderColors(
        surface = board.imagePlaceholderSurface,
        border = board.imagePlaceholderBorder,
        icon = board.imagePlaceholderIcon,
    ),
)

internal fun ChalkmateColors.toInkLassoStyle(): InkLassoStyle = InkLassoStyle(
    lassoStrokeColor = board.lassoStroke,
    lassoFillColor = board.lassoFill,
    selectionStrokeColor = board.selectionStroke,
    selectionFillColor = board.selectionFill,
    strokeWidth = ChalkmateDimensions.SelectionStrokeWidth,
    dashLength = ChalkmateDimensions.LassoDashLength,
    dashGap = ChalkmateDimensions.LassoDashGap,
    resizeHandleFillColor = board.resizeHandleFill,
    resizeHandleStrokeColor = board.resizeHandleStroke,
    resizeHandleVisualSize = ChalkmateDimensions.ResizeHandleVisualSize,
    resizeHandleStrokeWidth = ChalkmateDimensions.ResizeHandleStrokeWidth,
    resizeHandleTouchTarget = ChalkmateDimensions.ResizeHandleTouchTarget,
)
