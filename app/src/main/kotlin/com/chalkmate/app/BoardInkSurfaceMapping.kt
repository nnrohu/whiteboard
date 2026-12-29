package com.chalkmate.app

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.MaterialTheme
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
import com.chalkmate.core.domain.api.GeometryToolKind
import com.chalkmate.core.domain.api.GeometryToolboxState
import com.chalkmate.core.domain.api.IdGenerator
import com.chalkmate.core.domain.api.SetSquarePreset
import com.chalkmate.core.ink.api.GeometryOverlayState
import com.chalkmate.core.ink.api.GeometryOverlayStyle
import com.chalkmate.core.ink.api.GeometryOverlayTool
import com.chalkmate.core.ink.api.InkDrawingSurface
import com.chalkmate.core.ink.api.InkGeometryOverlay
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
    val overlayState = slotState.geometryToolbox.toOverlayStateOrNull()
    Box(modifier = modifier.fillMaxSize()) {
        InkDrawingSurface(
            strokes = slotState.strokes,
            tool = slotState.toInkSurfaceTool(),
            palette = slotState.toInkSurfacePalette(),
            onStrokesFinished = slotState.onStrokesFinished,
            onEraseHits = slotState.onEraseHits,
            modifier = Modifier.fillMaxSize(),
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
        if (overlayState != null) {
            GeometryOverlayLayer(overlayState = overlayState, slotState = slotState)
        }
    }
}

@Composable
private fun GeometryOverlayLayer(overlayState: GeometryOverlayState, slotState: BoardPageSlotState) {
    val colors = ChalkmateTheme.colors
    val labelColor = MaterialTheme.colorScheme.onSurface
    val previewColor = colors.strokeColor(slotState.selectedColor.value)
    InkGeometryOverlay(
        state = overlayState,
        viewport = slotState.viewport,
        style = GeometryOverlayStyle(
            accentColor = colors.board.selectionStroke,
            surfaceColor = colors.board.presentHudSurface,
            borderColor = colors.board.presentHudBorder,
            labelColor = labelColor,
            labelBackgroundColor = colors.board.presentHudSurface,
            inkPreviewColor = previewColor,
        ),
        onStateChange = { updated ->
            slotState.onGeometryToolboxChange(slotState.geometryToolbox.applyOverlayUpdate(updated))
        },
        modifier = Modifier.fillMaxSize(),
    )
}

private fun GeometryToolboxState.toOverlayStateOrNull(): GeometryOverlayState? = when (activeTool) {
    GeometryToolKind.RULER -> GeometryOverlayState(
        tool = GeometryOverlayTool.RULER,
        centerX = ruler.centerX,
        centerY = ruler.centerY,
        primarySize = ruler.length,
        primaryAngleDegrees = ruler.angleDegrees,
        secondaryAngleDegrees = 0.0,
        snapEnabled = snapEnabled,
    )

    GeometryToolKind.PROTRACTOR -> GeometryOverlayState(
        tool = GeometryOverlayTool.PROTRACTOR,
        centerX = angleTool.centerX,
        centerY = angleTool.centerY,
        primarySize = angleTool.radius,
        primaryAngleDegrees = angleTool.baseAngleDegrees,
        secondaryAngleDegrees = angleTool.measureAngleDegrees,
        snapEnabled = snapEnabled,
    )

    GeometryToolKind.PERIGON -> GeometryOverlayState(
        tool = GeometryOverlayTool.PERIGON,
        centerX = angleTool.centerX,
        centerY = angleTool.centerY,
        primarySize = angleTool.radius,
        primaryAngleDegrees = angleTool.baseAngleDegrees,
        secondaryAngleDegrees = angleTool.measureAngleDegrees,
        snapEnabled = snapEnabled,
    )

    GeometryToolKind.COMPASS -> GeometryOverlayState(
        tool = GeometryOverlayTool.COMPASS,
        centerX = compass.pivotX,
        centerY = compass.pivotY,
        primarySize = compass.radius,
        primaryAngleDegrees = compass.startAngleDegrees,
        secondaryAngleDegrees = compass.sweepAngleDegrees,
        snapEnabled = snapEnabled,
    )

    GeometryToolKind.SET_SQUARE -> GeometryOverlayState(
        tool = GeometryOverlayTool.SET_SQUARE,
        centerX = setSquare.originX,
        centerY = setSquare.originY,
        primarySize = setSquare.baseLength,
        primaryAngleDegrees = setSquare.angleDegrees,
        secondaryAngleDegrees = if (setSquare.preset == SetSquarePreset.SQUARE_30_60) 30.0 else 0.0,
        snapEnabled = snapEnabled,
    )

    null -> null
}

private fun GeometryToolboxState.applyOverlayUpdate(updated: GeometryOverlayState): GeometryToolboxState =
    when (updated.tool) {
        GeometryOverlayTool.RULER -> copy(
            ruler = ruler.copy(
                centerX = updated.centerX,
                centerY = updated.centerY,
                length = updated.primarySize,
                angleDegrees = updated.primaryAngleDegrees,
            ),
        )

        GeometryOverlayTool.PROTRACTOR, GeometryOverlayTool.PERIGON -> copy(
            angleTool = angleTool.copy(
                centerX = updated.centerX,
                centerY = updated.centerY,
                radius = updated.primarySize,
                baseAngleDegrees = updated.primaryAngleDegrees,
                measureAngleDegrees = updated.secondaryAngleDegrees,
                isPerigon = updated.tool == GeometryOverlayTool.PERIGON,
            ),
        )

        GeometryOverlayTool.COMPASS -> copy(
            compass = compass.copy(
                pivotX = updated.centerX,
                pivotY = updated.centerY,
                radius = updated.primarySize,
                startAngleDegrees = updated.primaryAngleDegrees,
                sweepAngleDegrees = updated.secondaryAngleDegrees,
            ),
        )

        GeometryOverlayTool.SET_SQUARE -> copy(
            setSquare = setSquare.copy(
                originX = updated.centerX,
                originY = updated.centerY,
                baseLength = updated.primarySize,
                angleDegrees = updated.primaryAngleDegrees,
                preset = if (updated.secondaryAngleDegrees >= 1.0) {
                    SetSquarePreset.SQUARE_30_60
                } else {
                    SetSquarePreset.SQUARE_45
                },
            ),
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
