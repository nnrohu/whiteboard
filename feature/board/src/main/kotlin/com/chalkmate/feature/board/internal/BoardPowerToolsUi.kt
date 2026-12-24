package com.chalkmate.feature.board.internal

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.sizeIn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.dimensionResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import com.chalkmate.core.designsystem.ChalkmateDimensions
import com.chalkmate.core.designsystem.ChalkmateIcons
import com.chalkmate.core.domain.api.DrawingTool
import com.chalkmate.core.model.HighlighterWidthPreset
import com.chalkmate.core.model.PenWidthPreset
import com.chalkmate.feature.board.R
import com.chalkmate.feature.board.api.BoardUiState

private const val POWER_TOOL_DISABLED_ALPHA = 0.38f
private val PEN_DOT_FINE = 4.dp
private val PEN_DOT_MEDIUM = 7.dp
private val PEN_DOT_BOLD = 11.dp
private val HIGHLIGHTER_DOT_NARROW = 8.dp
private val HIGHLIGHTER_DOT_MEDIUM = 12.dp
private val HIGHLIGHTER_DOT_WIDE = 16.dp

internal fun penWidthLabelRes(preset: PenWidthPreset): Int = when (preset) {
    PenWidthPreset.FINE -> R.string.board_width_pen_fine
    PenWidthPreset.MEDIUM -> R.string.board_width_pen_medium
    PenWidthPreset.BOLD -> R.string.board_width_pen_bold
}

internal fun highlighterWidthLabelRes(preset: HighlighterWidthPreset): Int = when (preset) {
    HighlighterWidthPreset.NARROW -> R.string.board_width_highlighter_narrow
    HighlighterWidthPreset.MEDIUM -> R.string.board_width_highlighter_medium
    HighlighterWidthPreset.WIDE -> R.string.board_width_highlighter_wide
}

private fun penDotSize(preset: PenWidthPreset) = when (preset) {
    PenWidthPreset.FINE -> PEN_DOT_FINE
    PenWidthPreset.MEDIUM -> PEN_DOT_MEDIUM
    PenWidthPreset.BOLD -> PEN_DOT_BOLD
}

private fun highlighterDotSize(preset: HighlighterWidthPreset) = when (preset) {
    HighlighterWidthPreset.NARROW -> HIGHLIGHTER_DOT_NARROW
    HighlighterWidthPreset.MEDIUM -> HIGHLIGHTER_DOT_MEDIUM
    HighlighterWidthPreset.WIDE -> HIGHLIGHTER_DOT_WIDE
}

@Suppress("LongParameterList")
@Composable
internal fun PageJumpSheetHeader(
    currentPageNumber: Int,
    canImportPdf: Boolean,
    canDuplicatePage: Boolean,
    canClearPage: Boolean,
    onImportPdf: () -> Unit,
    onDuplicatePage: () -> Unit,
    onRequestClearPage: () -> Unit,
) {
    val itemSpacing = dimensionResource(R.dimen.board_page_list_item_spacing)
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(
                horizontal = ChalkmateDimensions.SheetHorizontalPadding,
                vertical = ChalkmateDimensions.SheetVerticalPadding,
            ),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(itemSpacing),
    ) {
        Icon(
            imageVector = ChalkmateIcons.PageList,
            contentDescription = null,
            tint = MaterialTheme.colorScheme.onSurface,
            modifier = Modifier.size(ChalkmateDimensions.IconSize),
        )
        Text(
            text = stringResource(R.string.board_page_list_title),
            style = MaterialTheme.typography.titleMedium,
            color = MaterialTheme.colorScheme.onSurface,
            modifier = Modifier.weight(1f).semantics { heading() },
        )
        PagePowerToolButtons(
            pageNumber = currentPageNumber,
            canImportPdf = canImportPdf,
            canDuplicate = canDuplicatePage,
            canClear = canClearPage,
            tint = MaterialTheme.colorScheme.onSurfaceVariant,
            onImportPdf = onImportPdf,
            onDuplicate = onDuplicatePage,
            onClear = onRequestClearPage,
        )
    }
}

@Suppress("LongParameterList")
@Composable
internal fun PagePowerToolButtons(
    pageNumber: Int,
    canImportPdf: Boolean,
    canDuplicate: Boolean,
    canClear: Boolean,
    tint: Color,
    onImportPdf: () -> Unit,
    onDuplicate: () -> Unit,
    onClear: () -> Unit,
) {
    val targetMin = ChalkmateDimensions.TouchTargetMin
    val disabledTint = tint.copy(alpha = POWER_TOOL_DISABLED_ALPHA)
    IconButton(
        onClick = onImportPdf,
        enabled = canImportPdf,
        modifier = Modifier.sizeIn(minWidth = targetMin, minHeight = targetMin),
    ) {
        Icon(
            imageVector = ChalkmateIcons.ImportPdf,
            contentDescription = stringResource(R.string.board_page_import_pdf),
            tint = if (canImportPdf) tint else disabledTint,
            modifier = Modifier.size(ChalkmateDimensions.IconSize),
        )
    }
    IconButton(
        onClick = onDuplicate,
        enabled = canDuplicate,
        modifier = Modifier.sizeIn(minWidth = targetMin, minHeight = targetMin),
    ) {
        Icon(
            imageVector = ChalkmateIcons.DuplicatePage,
            contentDescription = stringResource(R.string.board_page_duplicate_description, pageNumber),
            tint = if (canDuplicate) tint else disabledTint,
            modifier = Modifier.size(ChalkmateDimensions.IconSize),
        )
    }
    IconButton(
        onClick = onClear,
        enabled = canClear,
        modifier = Modifier.sizeIn(minWidth = targetMin, minHeight = targetMin),
    ) {
        Icon(
            imageVector = ChalkmateIcons.ClearPage,
            contentDescription = stringResource(R.string.board_page_clear_description, pageNumber),
            tint = if (canClear) tint else disabledTint,
            modifier = Modifier.size(ChalkmateDimensions.IconSize),
        )
    }
}

@Composable
internal fun ClearPageConfirmDialog(pageNumber: Int, itemCount: Int, onConfirm: () -> Unit, onDismiss: () -> Unit) {
    val targetMin = ChalkmateDimensions.TouchTargetMin
    AlertDialog(
        onDismissRequest = onDismiss,
        title = {
            Text(text = stringResource(R.string.board_clear_page_dialog_title, itemCount, pageNumber))
        },
        text = { Text(text = stringResource(R.string.board_clear_page_dialog_message)) },
        confirmButton = {
            TextButton(
                onClick = {
                    onConfirm()
                    onDismiss()
                },
                modifier = Modifier.sizeIn(minWidth = targetMin, minHeight = targetMin),
            ) {
                Text(
                    text = stringResource(R.string.board_clear_page_action_confirm),
                    color = MaterialTheme.colorScheme.error,
                )
            }
        },
        dismissButton = {
            TextButton(
                onClick = onDismiss,
                modifier = Modifier.sizeIn(minWidth = targetMin, minHeight = targetMin),
            ) {
                Text(text = stringResource(R.string.board_page_title_action_cancel))
            }
        },
    )
}

@Composable
internal fun StrokeWidthPresetRow(
    uiState: BoardUiState,
    onSelectPenWidthPreset: (PenWidthPreset) -> Unit,
    onSelectHighlighterWidthPreset: (HighlighterWidthPreset) -> Unit,
    modifier: Modifier = Modifier,
) {
    val isHighlighter = uiState.paletteTool == DrawingTool.HIGHLIGHTER
    Column(
        modifier = modifier,
        verticalArrangement = Arrangement.spacedBy(ChalkmateDimensions.BarItemSpacing),
    ) {
        Text(
            text = stringResource(R.string.board_width_label),
            style = MaterialTheme.typography.labelMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        Row(horizontalArrangement = Arrangement.spacedBy(ChalkmateDimensions.BarItemSpacing)) {
            if (isHighlighter) {
                HighlighterWidthPreset.entries.forEach { preset ->
                    FilterChip(
                        selected = preset == uiState.highlighterWidthPreset,
                        onClick = { onSelectHighlighterWidthPreset(preset) },
                        label = { Text(text = stringResource(highlighterWidthLabelRes(preset))) },
                        modifier = Modifier.sizeIn(minHeight = ChalkmateDimensions.TouchTargetMin),
                    )
                }
            } else {
                PenWidthPreset.entries.forEach { preset ->
                    FilterChip(
                        selected = preset == uiState.penWidthPreset,
                        onClick = { onSelectPenWidthPreset(preset) },
                        label = { Text(text = stringResource(penWidthLabelRes(preset))) },
                        modifier = Modifier.sizeIn(minHeight = ChalkmateDimensions.TouchTargetMin),
                    )
                }
            }
        }
    }
}

@Composable
internal fun StrokeWidthMenuButton(
    uiState: BoardUiState,
    onSelectPenWidthPreset: (PenWidthPreset) -> Unit,
    onSelectHighlighterWidthPreset: (HighlighterWidthPreset) -> Unit,
) {
    var expanded by remember { mutableStateOf(false) }
    val isHighlighter = uiState.paletteTool == DrawingTool.HIGHLIGHTER
    val activeLabel = if (isHighlighter) {
        stringResource(highlighterWidthLabelRes(uiState.highlighterWidthPreset))
    } else {
        stringResource(penWidthLabelRes(uiState.penWidthPreset))
    }
    val dotSize = if (isHighlighter) {
        highlighterDotSize(uiState.highlighterWidthPreset)
    } else {
        penDotSize(uiState.penWidthPreset)
    }
    val buttonDesc = stringResource(R.string.board_width_button_description, activeLabel)

    Box(contentAlignment = Alignment.Center) {
        IconButton(
            onClick = { expanded = true },
            modifier = Modifier
                .sizeIn(minWidth = ChalkmateDimensions.TouchTargetMin, minHeight = ChalkmateDimensions.TouchTargetMin)
                .semantics { contentDescription = buttonDesc },
        ) {
            Box(
                modifier = Modifier
                    .size(dotSize)
                    .clip(CircleShape)
                    .background(MaterialTheme.colorScheme.onSurface),
            )
        }
        DropdownMenu(expanded = expanded, onDismissRequest = { expanded = false }) {
            if (isHighlighter) {
                HighlighterWidthPreset.entries.forEach { preset ->
                    val selected = preset == uiState.highlighterWidthPreset
                    DropdownMenuItem(
                        text = { Text(text = stringResource(highlighterWidthLabelRes(preset))) },
                        leadingIcon = { RadioButton(selected = selected, onClick = null) },
                        onClick = {
                            onSelectHighlighterWidthPreset(preset)
                            expanded = false
                        },
                        modifier = Modifier.sizeIn(minHeight = ChalkmateDimensions.TouchTargetMin),
                    )
                }
            } else {
                PenWidthPreset.entries.forEach { preset ->
                    val selected = preset == uiState.penWidthPreset
                    DropdownMenuItem(
                        text = { Text(text = stringResource(penWidthLabelRes(preset))) },
                        leadingIcon = { RadioButton(selected = selected, onClick = null) },
                        onClick = {
                            onSelectPenWidthPreset(preset)
                            expanded = false
                        },
                        modifier = Modifier.sizeIn(minHeight = ChalkmateDimensions.TouchTargetMin),
                    )
                }
            }
        }
    }
}
