package com.chalkmate.feature.board.internal

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.sizeIn
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.res.dimensionResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import com.chalkmate.core.designsystem.ChalkmateDimensions
import com.chalkmate.core.designsystem.ChalkmateIcons
import com.chalkmate.core.designsystem.ChalkmateTheme
import com.chalkmate.core.designsystem.Insert
import com.chalkmate.core.domain.api.ClassroomDiagramKind
import com.chalkmate.core.model.ShapeKind
import com.chalkmate.feature.board.R
import com.chalkmate.feature.board.api.BoardUiState

private const val INSERT_MENU_DISABLED_ALPHA = 0.38f

@Suppress("LongParameterList")
@Composable
internal fun ToolInsertControls(
    uiState: BoardUiState,
    compactInsertMenu: Boolean,
    isInsertMenuOpen: Boolean,
    isShapeMenuOpen: Boolean,
    onToggleInsertMenu: () -> Unit,
    onDismissInsertMenu: () -> Unit,
    onToggleShapeMenu: () -> Unit,
    onDismissShapeMenu: () -> Unit,
    onSelectShape: (ShapeKind) -> Unit,
    onToggleShapeFilled: () -> Unit,
    onSelectTextTool: () -> Unit,
    onInsertEquationClick: () -> Unit,
    onInsertImageClick: () -> Unit,
    onInsertDiagram: (ClassroomDiagramKind) -> Unit = {},
    onOpenGeometryBox: () -> Unit = {},
    onOpenGraphPlotter: () -> Unit = {},
    onOpenCalculator: () -> Unit = {},
) {
    if (compactInsertMenu) {
        CompactInsertMenuButton(
            activeShapeKind = uiState.activeShapeKind,
            shapeFilled = uiState.shapeFilled,
            isTextToolActive = uiState.isTextToolActive,
            insertActionsEnabled = uiState.isReady && !uiState.isCorrupt,
            insertMenuExpanded = isInsertMenuOpen,
            shapeMenuExpanded = isShapeMenuOpen,
            onToggleInsertMenu = onToggleInsertMenu,
            onDismissInsertMenu = onDismissInsertMenu,
            onOpenShapeMenu = onToggleShapeMenu,
            onDismissShapeMenu = onDismissShapeMenu,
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
    } else {
        ShapesToolPickerButton(
            activeShapeKind = uiState.activeShapeKind,
            shapeFilled = uiState.shapeFilled,
            expanded = isShapeMenuOpen,
            onToggleMenu = onToggleShapeMenu,
            onDismissMenu = onDismissShapeMenu,
            onSelectShape = onSelectShape,
            onToggleFilled = onToggleShapeFilled,
            onInsertDiagram = onInsertDiagram,
            onOpenGeometryBox = onOpenGeometryBox,
            onOpenGraphPlotter = onOpenGraphPlotter,
            onOpenCalculator = onOpenCalculator,
        )
        ToolToggleButton(
            icon = ChalkmateIcons.TextTool,
            label = stringResource(R.string.board_tool_text),
            selected = uiState.isTextToolActive,
            onClick = onSelectTextTool,
        )
        ToolbarActionIconButton(
            icon = ChalkmateIcons.Equation,
            label = stringResource(R.string.board_action_insert_equation),
            enabled = uiState.isReady && !uiState.isCorrupt,
            onClick = onInsertEquationClick,
        )
        ToolbarActionIconButton(
            icon = ChalkmateIcons.InsertImage,
            label = stringResource(R.string.board_action_insert_image),
            enabled = uiState.isReady && !uiState.isCorrupt,
            onClick = onInsertImageClick,
        )
    }
}

@Suppress("LongParameterList")
@Composable
internal fun CompactInsertMenuButton(
    activeShapeKind: ShapeKind?,
    shapeFilled: Boolean,
    isTextToolActive: Boolean,
    insertActionsEnabled: Boolean,
    insertMenuExpanded: Boolean,
    shapeMenuExpanded: Boolean,
    onToggleInsertMenu: () -> Unit,
    onDismissInsertMenu: () -> Unit,
    onOpenShapeMenu: () -> Unit,
    onDismissShapeMenu: () -> Unit,
    onSelectShape: (ShapeKind) -> Unit,
    onToggleShapeFilled: () -> Unit,
    onSelectTextTool: () -> Unit,
    onInsertEquationClick: () -> Unit,
    onInsertImageClick: () -> Unit,
    onInsertDiagram: (ClassroomDiagramKind) -> Unit = {},
    onOpenGeometryBox: () -> Unit = {},
    onOpenGraphPlotter: () -> Unit = {},
    onOpenCalculator: () -> Unit = {},
) {
    val isInsertToolActive = activeShapeKind != null || isTextToolActive
    val activeToolState = when {
        activeShapeKind != null -> stringResource(shapeKindLabelResId(activeShapeKind))
        isTextToolActive -> stringResource(R.string.board_tool_text)
        else -> null
    }

    Box(contentAlignment = Alignment.Center) {
        InsertMenuTriggerButton(
            isActive = isInsertToolActive,
            activeToolState = activeToolState,
            onClick = onToggleInsertMenu,
        )
        InsertActionsDropdownMenu(
            expanded = insertMenuExpanded,
            activeShapeKind = activeShapeKind,
            isTextToolActive = isTextToolActive,
            insertActionsEnabled = insertActionsEnabled,
            onDismiss = onDismissInsertMenu,
            onOpenShapeMenu = onOpenShapeMenu,
            onSelectTextTool = onSelectTextTool,
            onInsertEquationClick = onInsertEquationClick,
            onInsertImageClick = onInsertImageClick,
            onOpenGraphPlotter = onOpenGraphPlotter,
            onOpenCalculator = onOpenCalculator,
        )
        ShapesPickerMenu(
            expanded = shapeMenuExpanded,
            activeShapeKind = activeShapeKind,
            shapeFilled = shapeFilled,
            onDismiss = onDismissShapeMenu,
            onSelectShape = onSelectShape,
            onToggleFilled = onToggleShapeFilled,
            onInsertDiagram = onInsertDiagram,
            onOpenGeometryBox = onOpenGeometryBox,
            onOpenGraphPlotter = onOpenGraphPlotter,
            onOpenCalculator = onOpenCalculator,
        )
    }
}

@Composable
private fun InsertMenuTriggerButton(isActive: Boolean, activeToolState: String?, onClick: () -> Unit) {
    val colors = ChalkmateTheme.colors
    val shape = RoundedCornerShape(dimensionResource(R.dimen.board_tool_corner_radius))
    val label = stringResource(R.string.board_action_insert_menu)
    val containerColor = if (isActive) colors.board.selectionIndicator else Color.Transparent
    val iconColor = if (isActive) colors.board.toolbarSurface else MaterialTheme.colorScheme.onSurface
    Box(
        modifier = Modifier
            .sizeIn(minWidth = ChalkmateDimensions.TouchTargetMin, minHeight = ChalkmateDimensions.TouchTargetMin)
            .clip(shape)
            .clickable(role = Role.Button, onClick = onClick)
            .semantics {
                contentDescription = label
                selected = isActive
                if (activeToolState != null) stateDescription = activeToolState
            },
        contentAlignment = Alignment.Center,
    ) {
        Box(
            modifier = Modifier
                .size(dimensionResource(R.dimen.board_tool_container_size))
                .clip(shape)
                .background(containerColor),
            contentAlignment = Alignment.Center,
        ) {
            Icon(
                imageVector = ChalkmateIcons.Insert,
                contentDescription = null,
                tint = iconColor,
                modifier = Modifier.size(ChalkmateDimensions.IconSize),
            )
        }
    }
}

@Suppress("LongParameterList")
@Composable
private fun InsertActionsDropdownMenu(
    expanded: Boolean,
    activeShapeKind: ShapeKind?,
    isTextToolActive: Boolean,
    insertActionsEnabled: Boolean,
    onDismiss: () -> Unit,
    onOpenShapeMenu: () -> Unit,
    onSelectTextTool: () -> Unit,
    onInsertEquationClick: () -> Unit,
    onInsertImageClick: () -> Unit,
    onOpenGraphPlotter: () -> Unit,
    onOpenCalculator: () -> Unit,
) {
    val minWidth = dimensionResource(R.dimen.board_shape_menu_min_width)
    DropdownMenu(expanded = expanded, onDismissRequest = onDismiss) {
        Column(modifier = Modifier.widthIn(min = minWidth)) {
            InsertMenuRow(
                icon = activeShapeKind?.let(::shapeKindIcon) ?: ChalkmateIcons.Shapes,
                label = stringResource(R.string.board_tool_shapes),
                selected = activeShapeKind != null,
                enabled = true,
                onClick = {
                    onDismiss()
                    onOpenShapeMenu()
                },
            )
            InsertMenuRow(
                icon = ChalkmateIcons.TextTool,
                label = stringResource(R.string.board_tool_text),
                selected = isTextToolActive,
                enabled = true,
                onClick = {
                    onDismiss()
                    onSelectTextTool()
                },
            )
            InsertMenuRow(
                icon = ChalkmateIcons.Equation,
                label = stringResource(R.string.board_action_insert_equation),
                selected = false,
                enabled = insertActionsEnabled,
                onClick = {
                    onDismiss()
                    onInsertEquationClick()
                },
            )
            InsertMenuRow(
                icon = ChalkmateIcons.InsertImage,
                label = stringResource(R.string.board_action_insert_image),
                selected = false,
                enabled = insertActionsEnabled,
                onClick = {
                    onDismiss()
                    onInsertImageClick()
                },
            )
            InsertStemToolRows(insertActionsEnabled, onDismiss, onOpenGraphPlotter, onOpenCalculator)
        }
    }
}

@Composable
private fun InsertStemToolRows(
    enabled: Boolean,
    onDismiss: () -> Unit,
    onOpenGraphPlotter: () -> Unit,
    onOpenCalculator: () -> Unit,
) {
    InsertMenuRow(
        icon = ChalkmateIcons.Shapes,
        label = stringResource(R.string.board_graph_open),
        selected = false,
        enabled = enabled,
        onClick = {
            onDismiss()
            onOpenGraphPlotter()
        },
    )
    InsertMenuRow(
        icon = ChalkmateIcons.Equation,
        label = stringResource(R.string.board_calc_open),
        selected = false,
        enabled = enabled,
        onClick = {
            onDismiss()
            onOpenCalculator()
        },
    )
}

@Composable
private fun InsertMenuRow(icon: ImageVector, label: String, selected: Boolean, enabled: Boolean, onClick: () -> Unit) {
    val rowContainer = if (selected) MaterialTheme.colorScheme.secondaryContainer else Color.Transparent
    val baseColor = if (selected) {
        MaterialTheme.colorScheme.onSecondaryContainer
    } else {
        MaterialTheme.colorScheme.onSurface
    }
    val contentColor = if (enabled) baseColor else baseColor.copy(alpha = INSERT_MENU_DISABLED_ALPHA)
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .sizeIn(minHeight = ChalkmateDimensions.TouchTargetMin)
            .background(rowContainer)
            .clickable(enabled = enabled, role = Role.Button, onClick = onClick)
            .semantics { this.selected = selected }
            .padding(
                horizontal = ChalkmateDimensions.ListItemHorizontalPadding,
                vertical = ChalkmateDimensions.ListItemVerticalPadding,
            ),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(dimensionResource(R.dimen.board_page_list_item_spacing)),
    ) {
        Icon(
            imageVector = icon,
            contentDescription = null,
            tint = contentColor,
            modifier = Modifier.size(ChalkmateDimensions.IconSize),
        )
        Text(
            text = label,
            style = MaterialTheme.typography.bodyLarge,
            color = contentColor,
            modifier = Modifier.weight(1f),
        )
    }
}
