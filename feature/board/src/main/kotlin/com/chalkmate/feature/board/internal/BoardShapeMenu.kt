package com.chalkmate.feature.board.internal

import androidx.annotation.StringRes
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.sizeIn
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Checkbox
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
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
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import com.chalkmate.core.designsystem.ChalkmateDimensions
import com.chalkmate.core.designsystem.ChalkmateIcons
import com.chalkmate.core.designsystem.ChalkmateTheme
import com.chalkmate.core.domain.api.ClassroomDiagramKind
import com.chalkmate.core.model.ShapeKind
import com.chalkmate.feature.board.R

internal fun shapeKindIcon(kind: ShapeKind): ImageVector = when (kind) {
    ShapeKind.LINE -> ChalkmateIcons.ShapeLine
    ShapeKind.ARROW -> ChalkmateIcons.ShapeArrow
    ShapeKind.RECTANGLE -> ChalkmateIcons.ShapeRectangle
    ShapeKind.ELLIPSE -> ChalkmateIcons.ShapeEllipse
    ShapeKind.TRIANGLE -> ChalkmateIcons.ShapeTriangle
}

@StringRes
internal fun shapeKindLabelResId(kind: ShapeKind): Int = when (kind) {
    ShapeKind.LINE -> R.string.board_shape_line
    ShapeKind.ARROW -> R.string.board_shape_arrow
    ShapeKind.RECTANGLE -> R.string.board_shape_rectangle
    ShapeKind.ELLIPSE -> R.string.board_shape_ellipse
    ShapeKind.TRIANGLE -> R.string.board_shape_triangle
}

@Suppress("LongParameterList")
@Composable
internal fun ShapesToolPickerButton(
    activeShapeKind: ShapeKind?,
    shapeFilled: Boolean,
    expanded: Boolean,
    onToggleMenu: () -> Unit,
    onDismissMenu: () -> Unit,
    onSelectShape: (ShapeKind) -> Unit,
    onToggleFilled: () -> Unit,
    onInsertDiagram: (ClassroomDiagramKind) -> Unit = {},
    onOpenGeometryBox: () -> Unit = {},
    onOpenGraphPlotter: () -> Unit = {},
    onOpenCalculator: () -> Unit = {},
) {
    val colors = ChalkmateTheme.colors
    val targetMin = ChalkmateDimensions.TouchTargetMin
    val containerSize = dimensionResource(R.dimen.board_tool_container_size)
    val cornerRadius = dimensionResource(R.dimen.board_tool_corner_radius)
    val shape = RoundedCornerShape(cornerRadius)
    val selected = activeShapeKind != null
    val label = stringResource(R.string.board_tool_shapes)
    val activeLabel = activeShapeKind?.let { stringResource(shapeKindLabelResId(it)) }
    val containerColor = if (selected) colors.board.selectionIndicator else Color.Transparent
    val iconColor = if (selected) colors.board.toolbarSurface else MaterialTheme.colorScheme.onSurface

    Box(contentAlignment = Alignment.Center) {
        Box(
            modifier = Modifier
                .sizeIn(minWidth = targetMin, minHeight = targetMin)
                .clip(shape)
                .selectable(selected = selected, role = Role.RadioButton, onClick = onToggleMenu)
                .semantics {
                    contentDescription = label
                    if (activeLabel != null) stateDescription = activeLabel
                },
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
                    imageVector = activeShapeKind?.let(::shapeKindIcon) ?: ChalkmateIcons.Shapes,
                    contentDescription = null,
                    tint = iconColor,
                    modifier = Modifier.size(ChalkmateDimensions.IconSize),
                )
            }
        }
        ShapesPickerMenu(
            expanded = expanded,
            activeShapeKind = activeShapeKind,
            shapeFilled = shapeFilled,
            onDismiss = onDismissMenu,
            onSelectShape = onSelectShape,
            onToggleFilled = onToggleFilled,
            onInsertDiagram = onInsertDiagram,
            onOpenGeometryBox = onOpenGeometryBox,
            onOpenGraphPlotter = onOpenGraphPlotter,
            onOpenCalculator = onOpenCalculator,
        )
    }
}

@Suppress("LongParameterList")
@Composable
internal fun ShapesPickerMenu(
    expanded: Boolean,
    activeShapeKind: ShapeKind?,
    shapeFilled: Boolean,
    onDismiss: () -> Unit,
    onSelectShape: (ShapeKind) -> Unit,
    onToggleFilled: () -> Unit,
    onInsertDiagram: (ClassroomDiagramKind) -> Unit = {},
    onOpenGeometryBox: () -> Unit = {},
    onOpenGraphPlotter: () -> Unit = {},
    onOpenCalculator: () -> Unit = {},
) {
    val minWidth = dimensionResource(R.dimen.board_shape_menu_min_width)
    var showDiagramsDialog by remember { mutableStateOf(false) }
    DropdownMenu(expanded = expanded, onDismissRequest = onDismiss) {
        Column(modifier = Modifier.widthIn(min = minWidth)) {
            Column(modifier = Modifier.selectableGroup()) {
                ShapeKind.entries.forEach { kind ->
                    ShapePickerRow(
                        kind = kind,
                        selected = kind == activeShapeKind,
                        onClick = {
                            onSelectShape(kind)
                            onDismiss()
                        },
                    )
                }
            }
            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
            ShapeFilledToggleRow(checked = shapeFilled, onToggle = onToggleFilled)
            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
            DiagramPresetRows(
                onInsertDiagram = { kind ->
                    onInsertDiagram(kind)
                    onDismiss()
                },
                onOpenAllDiagrams = {
                    showDiagramsDialog = true
                    onDismiss()
                },
            )
            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
            StemToolMenuRows(onOpenGeometryBox, onOpenGraphPlotter, onOpenCalculator, onDismiss)
        }
    }
    if (showDiagramsDialog) {
        ClassroomDiagramsDialog(
            onInsertDiagram = onInsertDiagram,
            onDismiss = { showDiagramsDialog = false },
        )
    }
}

@Composable
private fun StemToolMenuRows(
    onOpenGeometryBox: () -> Unit,
    onOpenGraphPlotter: () -> Unit,
    onOpenCalculator: () -> Unit,
    onDismiss: () -> Unit,
) {
    GeometryBoxMenuRow(R.string.board_geometry_box) {
        onOpenGeometryBox()
        onDismiss()
    }
    GeometryBoxMenuRow(R.string.board_graph_open) {
        onOpenGraphPlotter()
        onDismiss()
    }
    GeometryBoxMenuRow(R.string.board_calc_open) {
        onOpenCalculator()
        onDismiss()
    }
}

@Composable
private fun GeometryBoxMenuRow(@StringRes labelRes: Int, onClick: () -> Unit) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .sizeIn(minHeight = ChalkmateDimensions.TouchTargetMin)
            .selectable(selected = false, role = Role.Button, onClick = onClick)
            .padding(
                horizontal = ChalkmateDimensions.ListItemHorizontalPadding,
                vertical = ChalkmateDimensions.ListItemVerticalPadding,
            ),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(dimensionResource(R.dimen.board_page_list_item_spacing)),
    ) {
        Text(
            text = stringResource(labelRes),
            style = MaterialTheme.typography.bodyLarge,
            color = MaterialTheme.colorScheme.onSurface,
            modifier = Modifier.weight(1f),
        )
    }
}

@Composable
private fun DiagramPresetRows(onInsertDiagram: (ClassroomDiagramKind) -> Unit, onOpenAllDiagrams: () -> Unit) {
    Text(
        text = stringResource(R.string.board_diagrams_label),
        style = MaterialTheme.typography.labelMedium,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
        modifier = Modifier.padding(
            horizontal = ChalkmateDimensions.ListItemHorizontalPadding,
            vertical = ChalkmateDimensions.BarItemSpacing,
        ),
    )
    listOf(
        ClassroomDiagramKind.COORDINATE_AXES to R.string.board_diagram_coordinate_axes,
        ClassroomDiagramKind.NUMBER_LINE to R.string.board_diagram_number_line,
        ClassroomDiagramKind.TABLE_3X3 to R.string.board_diagram_table_3x3,
    ).forEach { (kind, labelRes) ->
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .sizeIn(minHeight = ChalkmateDimensions.TouchTargetMin)
                .selectable(selected = false, role = Role.Button, onClick = { onInsertDiagram(kind) })
                .padding(
                    horizontal = ChalkmateDimensions.ListItemHorizontalPadding,
                    vertical = ChalkmateDimensions.ListItemVerticalPadding,
                ),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(dimensionResource(R.dimen.board_page_list_item_spacing)),
        ) {
            Text(
                text = stringResource(labelRes),
                style = MaterialTheme.typography.bodyLarge,
                color = MaterialTheme.colorScheme.onSurface,
                modifier = Modifier.weight(1f),
            )
        }
    }
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .sizeIn(minHeight = ChalkmateDimensions.TouchTargetMin)
            .selectable(selected = false, role = Role.Button, onClick = onOpenAllDiagrams)
            .padding(
                horizontal = ChalkmateDimensions.ListItemHorizontalPadding,
                vertical = ChalkmateDimensions.ListItemVerticalPadding,
            ),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(dimensionResource(R.dimen.board_page_list_item_spacing)),
    ) {
        Text(
            text = stringResource(R.string.board_diagrams_more),
            style = MaterialTheme.typography.bodyLarge,
            color = MaterialTheme.colorScheme.primary,
            modifier = Modifier.weight(1f),
        )
    }
}

@Composable
private fun ShapePickerRow(kind: ShapeKind, selected: Boolean, onClick: () -> Unit) {
    val rowContainer = if (selected) MaterialTheme.colorScheme.secondaryContainer else Color.Transparent
    val contentColor = if (selected) {
        MaterialTheme.colorScheme.onSecondaryContainer
    } else {
        MaterialTheme.colorScheme.onSurface
    }
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .sizeIn(minHeight = ChalkmateDimensions.TouchTargetMin)
            .background(rowContainer)
            .selectable(selected = selected, role = Role.RadioButton, onClick = onClick)
            .padding(
                horizontal = ChalkmateDimensions.ListItemHorizontalPadding,
                vertical = ChalkmateDimensions.ListItemVerticalPadding,
            ),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(dimensionResource(R.dimen.board_page_list_item_spacing)),
    ) {
        Icon(
            imageVector = shapeKindIcon(kind),
            contentDescription = null,
            tint = contentColor,
            modifier = Modifier.size(ChalkmateDimensions.IconSize),
        )
        Text(
            text = stringResource(shapeKindLabelResId(kind)),
            style = MaterialTheme.typography.bodyLarge,
            color = contentColor,
            modifier = Modifier.weight(1f),
        )
        RadioButton(selected = selected, onClick = null)
    }
}

@Composable
private fun ShapeFilledToggleRow(checked: Boolean, onToggle: () -> Unit) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .sizeIn(minHeight = ChalkmateDimensions.TouchTargetMin)
            .toggleable(value = checked, role = Role.Checkbox, onValueChange = { onToggle() })
            .padding(
                horizontal = ChalkmateDimensions.ListItemHorizontalPadding,
                vertical = ChalkmateDimensions.ListItemVerticalPadding,
            ),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(dimensionResource(R.dimen.board_page_list_item_spacing)),
    ) {
        Text(
            text = stringResource(R.string.board_shape_filled),
            style = MaterialTheme.typography.bodyLarge,
            color = MaterialTheme.colorScheme.onSurface,
            modifier = Modifier.weight(1f),
        )
        Checkbox(checked = checked, onCheckedChange = null)
    }
}
