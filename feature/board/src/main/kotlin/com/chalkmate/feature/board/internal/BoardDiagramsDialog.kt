package com.chalkmate.feature.board.internal

import androidx.annotation.StringRes
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.sizeIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.dimensionResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import com.chalkmate.core.designsystem.ChalkmateDimensions
import com.chalkmate.core.domain.api.ClassroomDiagramKind
import com.chalkmate.core.domain.api.DiagramCategory
import com.chalkmate.feature.board.R

private val DIAGRAM_LABEL_MAP: Map<ClassroomDiagramKind, Int> = mapOf(
    ClassroomDiagramKind.COORDINATE_AXES to R.string.board_diagram_coordinate_axes,
    ClassroomDiagramKind.NUMBER_LINE to R.string.board_diagram_number_line,
    ClassroomDiagramKind.QUADRANT_GRID to R.string.board_diagram_quadrant_grid,
    ClassroomDiagramKind.RIGHT_TRIANGLE to R.string.board_diagram_right_triangle,
    ClassroomDiagramKind.LABELED_CIRCLE to R.string.board_diagram_labeled_circle,
    ClassroomDiagramKind.BAR_CHART_FRAME to R.string.board_diagram_bar_chart_frame,
    ClassroomDiagramKind.TABLE_3X3 to R.string.board_diagram_table_3x3,
    ClassroomDiagramKind.TABLE_4X4 to R.string.board_diagram_table_4x4,
    ClassroomDiagramKind.VENN_2 to R.string.board_diagram_venn_2,
    ClassroomDiagramKind.VENN_3 to R.string.board_diagram_venn_3,
    ClassroomDiagramKind.FLOWCHART_STARTER to R.string.board_diagram_flowchart_starter,
    ClassroomDiagramKind.T_CHART to R.string.board_diagram_t_chart,
    ClassroomDiagramKind.TIMELINE to R.string.board_diagram_timeline,
    ClassroomDiagramKind.BOHR_ATOM to R.string.board_diagram_bohr_atom,
    ClassroomDiagramKind.SIMPLE_CIRCUIT to R.string.board_diagram_simple_circuit,
)

@StringRes
internal fun diagramLabelRes(kind: ClassroomDiagramKind): Int =
    requireNotNull(DIAGRAM_LABEL_MAP[kind]) { "Missing string label for $kind" }

@StringRes
private fun diagramCategoryLabelRes(category: DiagramCategory): Int = when (category) {
    DiagramCategory.MATH -> R.string.board_diagram_category_math
    DiagramCategory.ORGANIZERS -> R.string.board_diagram_category_organizers
    DiagramCategory.SCIENCE -> R.string.board_diagram_category_science
}

/**
 * Categorized picker dialog exposing all 15 offline classroom diagram templates (`S24-11`).
 */
@Composable
internal fun ClassroomDiagramsDialog(onInsertDiagram: (ClassroomDiagramKind) -> Unit, onDismiss: () -> Unit) {
    var selectedCategory by remember { mutableStateOf<DiagramCategory?>(null) }
    val items = remember(selectedCategory) {
        ClassroomDiagramKind.entries.filter { selectedCategory == null || it.category == selectedCategory }
    }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(text = stringResource(R.string.board_diagrams_dialog_title)) },
        text = {
            Column(
                modifier = Modifier.fillMaxWidth(),
                verticalArrangement = Arrangement.spacedBy(ChalkmateDimensions.BarPadding),
            ) {
                DiagramCategoryChipsRow(
                    selectedCategory = selectedCategory,
                    onSelectCategory = { selectedCategory = it },
                )
                HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(max = ChalkmateDimensions.ErrorCardMaxWidth)
                        .verticalScroll(rememberScrollState()),
                ) {
                    items.forEach { kind ->
                        DiagramPickerRow(
                            kind = kind,
                            onClick = {
                                onInsertDiagram(kind)
                                onDismiss()
                            },
                        )
                    }
                }
            }
        },
        confirmButton = {
            TextButton(
                onClick = onDismiss,
                modifier = Modifier.sizeIn(minHeight = ChalkmateDimensions.TouchTargetMin),
            ) {
                Text(text = stringResource(R.string.board_geometry_close))
            }
        },
    )
}

@Composable
private fun DiagramPickerRow(kind: ClassroomDiagramKind, onClick: () -> Unit) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .sizeIn(minHeight = ChalkmateDimensions.TouchTargetMin)
            .clickable(role = Role.Button, onClick = onClick)
            .padding(
                horizontal = ChalkmateDimensions.ListItemHorizontalPadding,
                vertical = ChalkmateDimensions.ListItemVerticalPadding,
            ),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(
            dimensionResource(R.dimen.board_page_list_item_spacing),
        ),
    ) {
        Text(
            text = stringResource(diagramLabelRes(kind)),
            style = MaterialTheme.typography.bodyLarge,
            modifier = Modifier.weight(1f),
        )
        Text(
            text = stringResource(diagramCategoryLabelRes(kind.category)),
            style = MaterialTheme.typography.labelMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
}

@Composable
private fun DiagramCategoryChipsRow(selectedCategory: DiagramCategory?, onSelectCategory: (DiagramCategory?) -> Unit) {
    val minSize = ChalkmateDimensions.TouchTargetMin
    Row(
        modifier = Modifier
            .horizontalScroll(rememberScrollState())
            .selectableGroup(),
        horizontalArrangement = Arrangement.spacedBy(ChalkmateDimensions.BarItemSpacing),
    ) {
        FilterChip(
            selected = selectedCategory == null,
            onClick = { onSelectCategory(null) },
            label = { Text(text = stringResource(R.string.board_diagram_category_all)) },
            modifier = Modifier.sizeIn(minWidth = minSize, minHeight = minSize),
        )
        DiagramCategory.entries.forEach { category ->
            FilterChip(
                selected = selectedCategory == category,
                onClick = { onSelectCategory(category) },
                label = { Text(text = stringResource(diagramCategoryLabelRes(category))) },
                modifier = Modifier.sizeIn(minWidth = minSize, minHeight = minSize),
            )
        }
    }
}
