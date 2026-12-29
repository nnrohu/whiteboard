package com.chalkmate.feature.board.internal

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.sizeIn
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.VerticalDivider
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.res.dimensionResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.isTraversalGroup
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.traversalIndex
import com.chalkmate.core.designsystem.ChalkmateDimensions
import com.chalkmate.core.designsystem.ChalkmateIcons
import com.chalkmate.core.designsystem.ChalkmateTheme
import com.chalkmate.core.domain.api.ClassroomDiagramKind
import com.chalkmate.core.domain.api.DrawingTool
import com.chalkmate.core.model.ColorToken
import com.chalkmate.core.model.HighlighterWidthPreset
import com.chalkmate.core.model.PenWidthPreset
import com.chalkmate.core.model.ShapeKind
import com.chalkmate.feature.board.R
import com.chalkmate.feature.board.api.BoardUiState

private const val DISABLED_ICON_ALPHA = 0.38f
private const val TRAVERSAL_INDEX_TOOLBAR = 1f

@Suppress("LongParameterList")
@Composable
internal fun BoardToolbar(
    uiState: BoardUiState,
    placement: ToolbarPlacement,
    inlinePalette: Boolean,
    hasTopBar: Boolean,
    onSelectTool: (DrawingTool) -> Unit,
    onSelectColor: (ColorToken) -> Unit,
    onToggleStylusOnly: () -> Unit,
    onUndo: () -> Unit,
    onRedo: () -> Unit,
    modifier: Modifier = Modifier,
    showAllBoardsButton: Boolean = false,
    onAllBoardsClick: () -> Unit = {},
    showZoomControls: Boolean = false,
    onZoomOut: () -> Unit = {},
    onFitPage: () -> Unit = {},
    onZoomIn: () -> Unit = {},
    onSelectLasso: () -> Unit = {},
    onSelectShape: (ShapeKind) -> Unit = {},
    onToggleShapeFilled: () -> Unit = {},
    onSelectTextTool: () -> Unit = {},
    onInsertEquationClick: () -> Unit = {},
    onInsertImageClick: () -> Unit = {},
    onInsertDiagram: (ClassroomDiagramKind) -> Unit = {},
    onOpenGeometryBox: () -> Unit = {},
    onOpenGraphPlotter: () -> Unit = {},
    onOpenCalculator: () -> Unit = {},
    onSelectPenWidthPreset: (PenWidthPreset) -> Unit = {},
    onSelectHighlighterWidthPreset: (HighlighterWidthPreset) -> Unit = {},
    compactInsertMenu: Boolean = false,
) {
    var isPopupOpen by remember { mutableStateOf(false) }
    var isShapeMenuOpen by remember { mutableStateOf(false) }
    var isInsertMenuOpen by remember { mutableStateOf(false) }
    LaunchedEffect(inlinePalette, compactInsertMenu, uiState.isCorrupt, uiState.isReady) {
        if (inlinePalette) isPopupOpen = false
        if (!compactInsertMenu || uiState.isCorrupt || !uiState.isReady) isInsertMenuOpen = false
        if (uiState.isCorrupt || !uiState.isReady) isShapeMenuOpen = false
    }

    val barModifier = modifier
        .background(ChalkmateTheme.colors.board.toolbarSurface)
        .semantics {
            isTraversalGroup = true
            traversalIndex = TRAVERSAL_INDEX_TOOLBAR
        }
    val safeSides = toolbarSafeSides(placement = placement, hasTopBar = hasTopBar)
    ToolbarChromeLayout(placement = placement, safeSides = safeSides, modifier = barModifier) {
        ToolbarItemsContent(
            uiState = uiState,
            placement = placement,
            inlinePalette = inlinePalette,
            isPopupOpen = isPopupOpen,
            onTogglePopup = { isPopupOpen = !isPopupOpen },
            onDismissPopup = { isPopupOpen = false },
            onSelectTool = onSelectTool,
            onSelectColor = onSelectColor,
            onToggleStylusOnly = onToggleStylusOnly,
            onUndo = onUndo,
            onRedo = onRedo,
            showAllBoardsButton = showAllBoardsButton,
            onAllBoardsClick = onAllBoardsClick,
            showZoomControls = showZoomControls,
            onZoomOut = onZoomOut,
            onFitPage = onFitPage,
            onZoomIn = onZoomIn,
            onSelectLasso = onSelectLasso,
            isShapeMenuOpen = isShapeMenuOpen,
            onToggleShapeMenu = { isShapeMenuOpen = !isShapeMenuOpen },
            onDismissShapeMenu = { isShapeMenuOpen = false },
            compactInsertMenu = compactInsertMenu,
            isInsertMenuOpen = isInsertMenuOpen,
            onToggleInsertMenu = { isInsertMenuOpen = !isInsertMenuOpen },
            onDismissInsertMenu = { isInsertMenuOpen = false },
            onSelectShape = onSelectShape,
            onToggleShapeFilled = onToggleShapeFilled,
            onSelectTextTool = onSelectTextTool,
            onInsertEquationClick = onInsertEquationClick,
            onInsertImageClick = onInsertImageClick,
            onInsertDiagram = onInsertDiagram,
            onOpenGeometryBox = onOpenGeometryBox,
            onOpenGraphPlotter = onOpenGraphPlotter,
            onOpenCalculator = onOpenCalculator,
            onSelectPenWidthPreset = onSelectPenWidthPreset,
            onSelectHighlighterWidthPreset = onSelectHighlighterWidthPreset,
        )
    }
}

@Composable
private fun ToolbarChromeLayout(
    placement: ToolbarPlacement,
    safeSides: WindowInsetsSides,
    modifier: Modifier = Modifier,
    content: @Composable () -> Unit,
) {
    val outlineColor = MaterialTheme.colorScheme.outlineVariant
    val dividerThickness = dimensionResource(R.dimen.board_bar_divider_thickness)
    val barPadding = ChalkmateDimensions.BarPadding
    val itemSpacing = ChalkmateDimensions.BarItemSpacing

    if (placement == ToolbarPlacement.START_COLUMN) {
        Row(modifier = modifier.fillMaxHeight()) {
            Column(
                modifier = Modifier
                    .windowInsetsPadding(WindowInsets.safeDrawing.only(safeSides))
                    .verticalScroll(rememberScrollState())
                    .padding(barPadding),
                verticalArrangement = Arrangement.spacedBy(itemSpacing),
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                content()
            }
            VerticalDivider(thickness = dividerThickness, color = outlineColor)
        }
    } else {
        Column(modifier = modifier.fillMaxWidth()) {
            HorizontalDivider(thickness = dividerThickness, color = outlineColor)
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .windowInsetsPadding(WindowInsets.safeDrawing.only(safeSides))
                    .horizontalScroll(rememberScrollState())
                    .padding(barPadding),
                horizontalArrangement = Arrangement.spacedBy(itemSpacing, Alignment.CenterHorizontally),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                content()
            }
        }
    }
}

private fun toolbarSafeSides(placement: ToolbarPlacement, hasTopBar: Boolean): WindowInsetsSides = when (placement) {
    ToolbarPlacement.START_COLUMN ->
        if (hasTopBar) {
            WindowInsetsSides.Start + WindowInsetsSides.Bottom
        } else {
            WindowInsetsSides.Start + WindowInsetsSides.Vertical
        }

    ToolbarPlacement.BOTTOM_BAR -> WindowInsetsSides.Bottom + WindowInsetsSides.Horizontal
}

@Suppress("LongParameterList")
@Composable
private fun ToolbarItemsContent(
    uiState: BoardUiState,
    placement: ToolbarPlacement,
    inlinePalette: Boolean,
    isPopupOpen: Boolean,
    onTogglePopup: () -> Unit,
    onDismissPopup: () -> Unit,
    onSelectTool: (DrawingTool) -> Unit,
    onSelectColor: (ColorToken) -> Unit,
    onToggleStylusOnly: () -> Unit,
    onUndo: () -> Unit,
    onRedo: () -> Unit,
    showAllBoardsButton: Boolean,
    onAllBoardsClick: () -> Unit,
    showZoomControls: Boolean,
    onZoomOut: () -> Unit,
    onFitPage: () -> Unit,
    onZoomIn: () -> Unit,
    onSelectLasso: () -> Unit,
    isShapeMenuOpen: Boolean,
    onToggleShapeMenu: () -> Unit,
    onDismissShapeMenu: () -> Unit,
    compactInsertMenu: Boolean,
    isInsertMenuOpen: Boolean,
    onToggleInsertMenu: () -> Unit,
    onDismissInsertMenu: () -> Unit,
    onSelectShape: (ShapeKind) -> Unit,
    onToggleShapeFilled: () -> Unit,
    onSelectTextTool: () -> Unit,
    onInsertEquationClick: () -> Unit,
    onInsertImageClick: () -> Unit,
    onInsertDiagram: (ClassroomDiagramKind) -> Unit,
    onOpenGeometryBox: () -> Unit,
    onOpenGraphPlotter: () -> Unit,
    onOpenCalculator: () -> Unit,
    onSelectPenWidthPreset: (PenWidthPreset) -> Unit,
    onSelectHighlighterWidthPreset: (HighlighterWidthPreset) -> Unit,
) {
    val isVertical = placement == ToolbarPlacement.START_COLUMN
    if (showAllBoardsButton) {
        AllBoardsIconButton(onClick = onAllBoardsClick)
        ToolbarDivider(isVertical = isVertical)
    }
    ToolSelectionGroup(
        uiState = uiState, isVertical = isVertical, isShapeMenuOpen = isShapeMenuOpen,
        onToggleShapeMenu = onToggleShapeMenu, onDismissShapeMenu = onDismissShapeMenu,
        compactInsertMenu = compactInsertMenu, isInsertMenuOpen = isInsertMenuOpen,
        onToggleInsertMenu = onToggleInsertMenu, onDismissInsertMenu = onDismissInsertMenu,
        onSelectTool = onSelectTool, onSelectLasso = onSelectLasso,
        onSelectShape = onSelectShape, onToggleShapeFilled = onToggleShapeFilled,
        onSelectTextTool = onSelectTextTool,
        onInsertEquationClick = onInsertEquationClick, onInsertImageClick = onInsertImageClick,
        onInsertDiagram = onInsertDiagram, onOpenGeometryBox = onOpenGeometryBox,
        onOpenGraphPlotter = onOpenGraphPlotter, onOpenCalculator = onOpenCalculator,
    )
    ToolbarDivider(isVertical = isVertical)
    StylusOnlyToggle(checked = uiState.stylusOnly, onToggle = onToggleStylusOnly)
    ToolbarDivider(isVertical = isVertical)
    PaletteSection(
        uiState = uiState,
        placement = placement,
        inlinePalette = inlinePalette,
        isPopupOpen = isPopupOpen,
        onTogglePopup = onTogglePopup,
        onDismissPopup = onDismissPopup,
        onSelectColor = onSelectColor,
        onSelectPenWidthPreset = onSelectPenWidthPreset,
        onSelectHighlighterWidthPreset = onSelectHighlighterWidthPreset,
    )
    ToolbarDivider(isVertical = isVertical)
    UndoRedoActions(
        canUndo = uiState.canUndo,
        canRedo = uiState.canRedo,
        onUndo = onUndo,
        onRedo = onRedo,
    )
    if (showZoomControls) {
        ToolbarDivider(isVertical = isVertical)
        BoardZoomControls(
            viewport = uiState.viewport,
            enabled = !uiState.isCorrupt,
            isVertical = isVertical,
            onZoomOut = onZoomOut,
            onFitPage = onFitPage,
            onZoomIn = onZoomIn,
        )
    }
}

@Suppress("LongParameterList")
@Composable
private fun ToolSelectionGroup(
    uiState: BoardUiState,
    isVertical: Boolean,
    isShapeMenuOpen: Boolean,
    onToggleShapeMenu: () -> Unit,
    onDismissShapeMenu: () -> Unit,
    compactInsertMenu: Boolean,
    isInsertMenuOpen: Boolean,
    onToggleInsertMenu: () -> Unit,
    onDismissInsertMenu: () -> Unit,
    onSelectTool: (DrawingTool) -> Unit,
    onSelectLasso: () -> Unit,
    onSelectShape: (ShapeKind) -> Unit,
    onToggleShapeFilled: () -> Unit,
    onSelectTextTool: () -> Unit,
    onInsertEquationClick: () -> Unit,
    onInsertImageClick: () -> Unit,
    onInsertDiagram: (ClassroomDiagramKind) -> Unit,
    onOpenGeometryBox: () -> Unit,
    onOpenGraphPlotter: () -> Unit,
    onOpenCalculator: () -> Unit,
) {
    val itemSpacing = ChalkmateDimensions.BarItemSpacing
    val groupModifier = Modifier.selectableGroup()
    val tools: @Composable () -> Unit = {
        ToolButtonsList(
            uiState = uiState,
            isShapeMenuOpen = isShapeMenuOpen,
            onToggleShapeMenu = onToggleShapeMenu,
            onDismissShapeMenu = onDismissShapeMenu,
            compactInsertMenu = compactInsertMenu,
            isInsertMenuOpen = isInsertMenuOpen,
            onToggleInsertMenu = onToggleInsertMenu,
            onDismissInsertMenu = onDismissInsertMenu,
            onSelectTool = onSelectTool,
            onSelectLasso = onSelectLasso,
            onSelectShape = onSelectShape,
            onToggleShapeFilled = onToggleShapeFilled,
            onSelectTextTool = onSelectTextTool,
            onInsertEquationClick = onInsertEquationClick,
            onInsertImageClick = onInsertImageClick,
            onInsertDiagram = onInsertDiagram,
            onOpenGeometryBox = onOpenGeometryBox,
            onOpenGraphPlotter = onOpenGraphPlotter,
            onOpenCalculator = onOpenCalculator,
        )
    }

    if (isVertical) {
        Column(
            modifier = groupModifier,
            verticalArrangement = Arrangement.spacedBy(itemSpacing),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            tools()
        }
    } else {
        Row(
            modifier = groupModifier,
            horizontalArrangement = Arrangement.spacedBy(itemSpacing),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            tools()
        }
    }
}

@Suppress("LongParameterList")
@Composable
private fun ToolButtonsList(
    uiState: BoardUiState,
    isShapeMenuOpen: Boolean,
    onToggleShapeMenu: () -> Unit,
    onDismissShapeMenu: () -> Unit,
    compactInsertMenu: Boolean,
    isInsertMenuOpen: Boolean,
    onToggleInsertMenu: () -> Unit,
    onDismissInsertMenu: () -> Unit,
    onSelectTool: (DrawingTool) -> Unit,
    onSelectLasso: () -> Unit,
    onSelectShape: (ShapeKind) -> Unit,
    onToggleShapeFilled: () -> Unit,
    onSelectTextTool: () -> Unit,
    onInsertEquationClick: () -> Unit,
    onInsertImageClick: () -> Unit,
    onInsertDiagram: (ClassroomDiagramKind) -> Unit,
    onOpenGeometryBox: () -> Unit,
    onOpenGraphPlotter: () -> Unit,
    onOpenCalculator: () -> Unit,
) {
    val drawingMode = !uiState.isLassoActive && uiState.activeShapeKind == null && !uiState.isTextToolActive
    ToolToggleButton(
        icon = ChalkmateIcons.Pen,
        label = stringResource(R.string.board_tool_pen),
        selected = drawingMode && uiState.selectedTool == DrawingTool.PEN,
        onClick = { onSelectTool(DrawingTool.PEN) },
    )
    ToolToggleButton(
        icon = ChalkmateIcons.Highlighter,
        label = stringResource(R.string.board_tool_highlighter),
        selected = drawingMode && uiState.selectedTool == DrawingTool.HIGHLIGHTER,
        onClick = { onSelectTool(DrawingTool.HIGHLIGHTER) },
    )
    ToolToggleButton(
        icon = ChalkmateIcons.Eraser,
        label = stringResource(R.string.board_tool_eraser),
        selected = drawingMode && uiState.selectedTool == DrawingTool.ERASER,
        onClick = { onSelectTool(DrawingTool.ERASER) },
    )
    ToolToggleButton(
        icon = ChalkmateIcons.Lasso,
        label = stringResource(R.string.board_tool_lasso),
        selected = uiState.isLassoActive,
        onClick = onSelectLasso,
    )
    ToolInsertControls(
        uiState = uiState,
        compactInsertMenu = compactInsertMenu,
        isInsertMenuOpen = isInsertMenuOpen,
        isShapeMenuOpen = isShapeMenuOpen,
        onToggleInsertMenu = onToggleInsertMenu,
        onDismissInsertMenu = onDismissInsertMenu,
        onToggleShapeMenu = onToggleShapeMenu,
        onDismissShapeMenu = onDismissShapeMenu,
        onSelectShape = onSelectShape,
        onToggleShapeFilled = onToggleShapeFilled,
        onSelectTextTool = onSelectTextTool,
        onInsertEquationClick = onInsertEquationClick, onInsertImageClick = onInsertImageClick,
        onInsertDiagram = onInsertDiagram, onOpenGeometryBox = onOpenGeometryBox,
        onOpenGraphPlotter = onOpenGraphPlotter, onOpenCalculator = onOpenCalculator,
    )
}

@Composable
internal fun ToolbarActionIconButton(icon: ImageVector, label: String, enabled: Boolean, onClick: () -> Unit) {
    val targetMin = ChalkmateDimensions.TouchTargetMin
    val onSurface = MaterialTheme.colorScheme.onSurface
    IconButton(
        onClick = onClick,
        enabled = enabled,
        modifier = Modifier.sizeIn(minWidth = targetMin, minHeight = targetMin),
    ) {
        Icon(
            imageVector = icon,
            contentDescription = label,
            tint = if (enabled) onSurface else onSurface.copy(alpha = DISABLED_ICON_ALPHA),
            modifier = Modifier.size(ChalkmateDimensions.IconSize),
        )
    }
}

@Composable
internal fun ToolToggleButton(icon: ImageVector, label: String, selected: Boolean, onClick: () -> Unit) {
    val colors = ChalkmateTheme.colors
    val targetMin = ChalkmateDimensions.TouchTargetMin
    val containerSize = dimensionResource(R.dimen.board_tool_container_size)
    val cornerRadius = dimensionResource(R.dimen.board_tool_corner_radius)
    val iconSize = ChalkmateDimensions.IconSize
    val shape = RoundedCornerShape(cornerRadius)
    val containerColor = if (selected) colors.board.selectionIndicator else Color.Transparent
    val iconColor = if (selected) colors.board.toolbarSurface else MaterialTheme.colorScheme.onSurface

    Box(
        modifier = Modifier
            .sizeIn(minWidth = targetMin, minHeight = targetMin)
            .clip(shape)
            .selectable(
                selected = selected,
                role = Role.RadioButton,
                onClick = onClick,
            )
            .semantics { contentDescription = label },
        contentAlignment = Alignment.Center,
    ) {
        Box(
            modifier = Modifier
                .size(containerSize)
                .clip(shape)
                .background(containerColor),
            contentAlignment = Alignment.Center,
        ) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = iconColor,
                modifier = Modifier.size(iconSize),
            )
        }
    }
}

@Composable
private fun StylusOnlyToggle(checked: Boolean, onToggle: () -> Unit) {
    val colors = ChalkmateTheme.colors
    val targetMin = ChalkmateDimensions.TouchTargetMin
    val containerSize = dimensionResource(R.dimen.board_tool_container_size)
    val cornerRadius = dimensionResource(R.dimen.board_tool_corner_radius)
    val borderStroke = ChalkmateDimensions.ToggleBorderStroke
    val iconSize = ChalkmateDimensions.IconSize
    val shape = RoundedCornerShape(cornerRadius)
    val containerColor = if (checked) colors.board.selectionIndicator else Color.Transparent
    val iconColor = if (checked) colors.board.toolbarSurface else MaterialTheme.colorScheme.onSurface
    val borderColor = if (checked) colors.board.selectionIndicator else MaterialTheme.colorScheme.outline
    val label = stringResource(R.string.board_tool_stylus_only)

    Box(
        modifier = Modifier
            .sizeIn(minWidth = targetMin, minHeight = targetMin)
            .clip(shape)
            .toggleable(
                value = checked,
                role = Role.Switch,
                onValueChange = { onToggle() },
            )
            .semantics { contentDescription = label },
        contentAlignment = Alignment.Center,
    ) {
        Box(
            modifier = Modifier
                .size(containerSize)
                .clip(shape)
                .background(containerColor)
                .border(width = borderStroke, color = borderColor, shape = shape),
            contentAlignment = Alignment.Center,
        ) {
            Icon(
                imageVector = ChalkmateIcons.StylusOnly,
                contentDescription = null,
                tint = iconColor,
                modifier = Modifier.size(iconSize),
            )
        }
    }
}

@Composable
private fun UndoRedoActions(canUndo: Boolean, canRedo: Boolean, onUndo: () -> Unit, onRedo: () -> Unit) {
    val targetMin = ChalkmateDimensions.TouchTargetMin
    val iconSize = ChalkmateDimensions.IconSize
    val onSurface = MaterialTheme.colorScheme.onSurface
    val disabledTint = onSurface.copy(alpha = DISABLED_ICON_ALPHA)

    IconButton(
        onClick = onUndo,
        enabled = canUndo,
        modifier = Modifier.sizeIn(minWidth = targetMin, minHeight = targetMin),
    ) {
        Icon(
            imageVector = ChalkmateIcons.Undo,
            contentDescription = stringResource(R.string.board_action_undo),
            tint = if (canUndo) onSurface else disabledTint,
            modifier = Modifier.size(iconSize),
        )
    }

    IconButton(
        onClick = onRedo,
        enabled = canRedo,
        modifier = Modifier.sizeIn(minWidth = targetMin, minHeight = targetMin),
    ) {
        Icon(
            imageVector = ChalkmateIcons.Redo,
            contentDescription = stringResource(R.string.board_action_redo),
            tint = if (canRedo) onSurface else disabledTint,
            modifier = Modifier.size(iconSize),
        )
    }
}

@Composable
private fun ToolbarDivider(isVertical: Boolean) {
    val thickness = dimensionResource(R.dimen.board_bar_divider_thickness)
    val length = dimensionResource(R.dimen.board_bar_divider_length)
    val spacing = dimensionResource(R.dimen.board_bar_divider_spacing)
    val color = MaterialTheme.colorScheme.outlineVariant

    if (isVertical) {
        HorizontalDivider(
            modifier = Modifier
                .padding(vertical = spacing)
                .width(length),
            thickness = thickness,
            color = color,
        )
    } else {
        VerticalDivider(
            modifier = Modifier
                .padding(horizontal = spacing)
                .height(length),
            thickness = thickness,
            color = color,
        )
    }
}
