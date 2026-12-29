package com.chalkmate.feature.board.internal

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.sizeIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.FilterChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableDoubleStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.res.dimensionResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import com.chalkmate.core.designsystem.ChalkmateDimensions
import com.chalkmate.core.designsystem.ChalkmateTheme
import com.chalkmate.core.domain.api.DEFAULT_EQUATION_SIZE
import com.chalkmate.core.domain.api.DEFAULT_TEXT_FONT_SIZE
import com.chalkmate.core.domain.api.MathOperation
import com.chalkmate.core.model.ColorToken
import com.chalkmate.core.model.Element
import com.chalkmate.core.model.TextFont
import com.chalkmate.feature.board.R
import com.chalkmate.feature.board.api.BoardUiState
import com.chalkmate.feature.board.api.EquationSolverUiState

private val TEXT_SIZE_OPTIONS: List<Double> = listOf(24.0, 36.0, 48.0, 64.0)
private const val HALF_DIVISOR = 2f
private const val TEXT_MIN_LINES = 2
private const val TEXT_MAX_LINES = 5

@Composable
internal fun BoardElementDialogHost(
    uiState: BoardUiState,
    onSaveText: (String, TextFont, ColorToken, Double) -> Unit,
    onDismissTextDialog: () -> Unit,
    onSaveEquation: (String, ColorToken, Double) -> Unit,
    onDismissEquationDialog: () -> Unit,
    onConfirmImageAlt: (String) -> Unit,
    onDismissImageAltDialog: () -> Unit,
    onSelectSolverOperation: (MathOperation) -> Unit = {},
    onSolveExpression: (String) -> Unit = {},
    onSolverInputChanged: () -> Unit = {},
    onInsertSolvedSteps: (ColorToken, Double) -> Unit = { _, _ -> },
    onAskAutopilotClick: (String) -> Unit = {},
) {
    if (uiState.isCorrupt || !uiState.isReady) return
    val editingText = uiState.editingTextElement
    val insertTextBounds = uiState.pendingTextInsertBounds
    if (editingText != null || insertTextBounds != null) {
        TextElementDialog(
            initialText = editingText?.text.orEmpty(),
            initialFont = editingText?.style?.font ?: TextFont.PRINT,
            initialColor = editingText?.style?.color ?: uiState.penColor,
            initialSize = editingText?.style?.size ?: DEFAULT_TEXT_FONT_SIZE,
            isEditing = editingText != null,
            dialogKey = editingText?.id ?: insertTextBounds ?: Unit,
            onSave = onSaveText,
            onDismiss = onDismissTextDialog,
        )
    }
    val editingEquation = uiState.editingEquationElement
    val insertEquationBounds = uiState.pendingEquationInsertBounds
    EquationDialogHostSlot(
        editingEquation = editingEquation,
        insertBounds = insertEquationBounds,
        initialInsertLatex = uiState.pendingEquationInitialLatex,
        defaultColor = uiState.penColor,
        solverState = uiState.equationSolver,
        onSave = onSaveEquation,
        onDismiss = onDismissEquationDialog,
        onSelectSolverOperation = onSelectSolverOperation,
        onSolveExpression = onSolveExpression,
        onSolverInputChanged = onSolverInputChanged,
        onInsertSolvedSteps = onInsertSolvedSteps,
        onAskAutopilotClick = onAskAutopilotClick,
    )
    val editingImage = uiState.editingImageElement
    if (editingImage != null || uiState.hasPendingImageInsert) {
        ImageAltDialog(
            initialAlt = editingImage?.alt.orEmpty(),
            isEditing = editingImage != null,
            dialogKey = editingImage?.id ?: "pending_image_alt",
            onSave = onConfirmImageAlt,
            onDismiss = onDismissImageAltDialog,
        )
    }
}

@Suppress("LongParameterList")
@Composable
private fun EquationDialogHostSlot(
    editingEquation: Element.Equation?,
    insertBounds: com.chalkmate.core.model.Bounds?,
    initialInsertLatex: String,
    defaultColor: ColorToken,
    solverState: EquationSolverUiState,
    onSave: (String, ColorToken, Double) -> Unit,
    onDismiss: () -> Unit,
    onSelectSolverOperation: (MathOperation) -> Unit,
    onSolveExpression: (String) -> Unit,
    onSolverInputChanged: () -> Unit,
    onInsertSolvedSteps: (ColorToken, Double) -> Unit,
    onAskAutopilotClick: (String) -> Unit,
) {
    if (editingEquation != null || insertBounds != null) {
        EquationElementDialog(
            initialLatex = editingEquation?.latex ?: initialInsertLatex,
            initialColor = editingEquation?.style?.color ?: defaultColor,
            initialSize = editingEquation?.style?.size ?: DEFAULT_EQUATION_SIZE,
            isEditing = editingEquation != null,
            dialogKey = editingEquation?.id ?: (insertBounds to initialInsertLatex),
            onSave = onSave,
            onDismiss = onDismiss,
            solverState = solverState,
            onSelectSolverOperation = onSelectSolverOperation,
            onSolveExpression = onSolveExpression,
            onSolverInputChanged = onSolverInputChanged,
            onInsertSolvedSteps = onInsertSolvedSteps,
            onAskAutopilotClick = onAskAutopilotClick,
        )
    }
}

@Suppress("LongParameterList")
@Composable
internal fun TextElementDialog(
    initialText: String,
    initialFont: TextFont,
    initialColor: ColorToken,
    initialSize: Double,
    isEditing: Boolean,
    dialogKey: Any,
    onSave: (text: String, font: TextFont, color: ColorToken, size: Double) -> Unit,
    onDismiss: () -> Unit,
) {
    var text by remember(dialogKey) { mutableStateOf(initialText) }
    var font by remember(dialogKey) { mutableStateOf(initialFont) }
    var color by remember(dialogKey) { mutableStateOf(initialColor) }
    var size by remember(dialogKey) { mutableDoubleStateOf(initialSize.takeIf { it > 0.0 } ?: DEFAULT_TEXT_FONT_SIZE) }
    val trimmedLength = text.trim().length
    val errorText = if (text.isNotEmpty() && trimmedLength !in 1..Element.Text.MAX_LENGTH) {
        stringResource(R.string.board_text_error_length, Element.Text.MAX_LENGTH)
    } else {
        null
    }
    val canSave = trimmedLength in 1..Element.Text.MAX_LENGTH

    AlertDialog(
        onDismissRequest = onDismiss,
        title = {
            Text(
                text = stringResource(
                    if (isEditing) R.string.board_text_dialog_edit_title else R.string.board_text_dialog_add_title,
                ),
            )
        },
        text = {
            TextElementDialogBody(
                text = text,
                font = font,
                color = color,
                size = size,
                errorText = errorText,
                onTextChange = { text = it },
                onFontChange = { font = it },
                onSizeChange = { size = it },
                onColorChange = { color = it },
            )
        },
        confirmButton = {
            ElementDialogButton(
                label = stringResource(R.string.board_page_title_action_save),
                enabled = canSave,
                onClick = { onSave(text, font, color, size) },
            )
        },
        dismissButton = {
            ElementDialogButton(
                label = stringResource(R.string.board_page_title_action_cancel),
                enabled = true,
                onClick = onDismiss,
            )
        },
    )
}

@Suppress("LongParameterList")
@Composable
private fun TextElementDialogBody(
    text: String,
    font: TextFont,
    color: ColorToken,
    size: Double,
    errorText: String?,
    onTextChange: (String) -> Unit,
    onFontChange: (TextFont) -> Unit,
    onSizeChange: (Double) -> Unit,
    onColorChange: (ColorToken) -> Unit,
) {
    val sectionSpacing = dimensionResource(R.dimen.board_dialog_section_spacing)
    val itemSpacing = dimensionResource(R.dimen.board_dialog_item_spacing)
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .verticalScroll(rememberScrollState()),
        verticalArrangement = Arrangement.spacedBy(sectionSpacing),
    ) {
        OutlinedTextField(
            value = text,
            onValueChange = onTextChange,
            label = { Text(text = stringResource(R.string.board_text_field_label)) },
            minLines = TEXT_MIN_LINES,
            maxLines = TEXT_MAX_LINES,
            isError = errorText != null,
            supportingText = {
                TextDialogSupportingText(
                    length = text.trim().length,
                    maxLength = Element.Text.MAX_LENGTH,
                    errorText = errorText,
                )
            },
            modifier = Modifier.fillMaxWidth(),
        )
        TextFontSelectorRow(selectedFont = font, itemSpacing = itemSpacing, onSelectFont = onFontChange)
        TextSizeSelectorRow(selectedSize = size, itemSpacing = itemSpacing, onSelectSize = onSizeChange)
        TextColorSelectorRow(selectedColor = color, onSelectColor = onColorChange)
    }
}

@Composable
private fun TextFontSelectorRow(
    selectedFont: TextFont,
    itemSpacing: androidx.compose.ui.unit.Dp,
    onSelectFont: (TextFont) -> Unit,
) {
    val targetMin = ChalkmateDimensions.TouchTargetMin
    Column(verticalArrangement = Arrangement.spacedBy(ChalkmateDimensions.BarItemSpacing)) {
        Text(
            text = stringResource(R.string.board_text_font_label),
            style = MaterialTheme.typography.labelLarge,
        )
        Row(
            modifier = Modifier.selectableGroup(),
            horizontalArrangement = Arrangement.spacedBy(itemSpacing),
        ) {
            listOf(
                TextFont.HAND to R.string.board_text_font_hand,
                TextFont.PRINT to R.string.board_text_font_print,
            ).forEach { (option, labelRes) ->
                FilterChip(
                    selected = selectedFont == option,
                    onClick = { onSelectFont(option) },
                    label = { Text(text = stringResource(labelRes)) },
                    modifier = Modifier.sizeIn(minWidth = targetMin, minHeight = targetMin),
                )
            }
        }
    }
}

@Composable
internal fun TextSizeSelectorRow(
    selectedSize: Double,
    itemSpacing: androidx.compose.ui.unit.Dp,
    onSelectSize: (Double) -> Unit,
    sizeOptions: List<Double> = TEXT_SIZE_OPTIONS,
) {
    val targetMin = ChalkmateDimensions.TouchTargetMin
    Column(verticalArrangement = Arrangement.spacedBy(ChalkmateDimensions.BarItemSpacing)) {
        Text(
            text = stringResource(R.string.board_text_size_label),
            style = MaterialTheme.typography.labelLarge,
        )
        Row(
            modifier = Modifier
                .horizontalScroll(rememberScrollState())
                .selectableGroup(),
            horizontalArrangement = Arrangement.spacedBy(itemSpacing),
        ) {
            sizeOptions.forEach { option ->
                val intOption = option.toInt()
                val description = stringResource(R.string.board_text_size_option_description, intOption)
                FilterChip(
                    selected = selectedSize == option,
                    onClick = { onSelectSize(option) },
                    label = { Text(text = stringResource(R.string.board_text_size_value, intOption)) },
                    modifier = Modifier
                        .sizeIn(minWidth = targetMin, minHeight = targetMin)
                        .semantics { contentDescription = description },
                )
            }
        }
    }
}

@Composable
internal fun TextColorSelectorRow(selectedColor: ColorToken, onSelectColor: (ColorToken) -> Unit) {
    val colors = ChalkmateTheme.colors
    val targetMin = ChalkmateDimensions.TouchTargetMin
    val ringDiameter = dimensionResource(R.dimen.board_swatch_ring_diameter)
    val fillDiameter = dimensionResource(R.dimen.board_swatch_fill_diameter)
    val outlineStroke = dimensionResource(R.dimen.board_swatch_outline_stroke)
    val ringStroke = dimensionResource(R.dimen.board_swatch_ring_stroke)

    Column(verticalArrangement = Arrangement.spacedBy(ChalkmateDimensions.BarItemSpacing)) {
        Text(
            text = stringResource(R.string.board_text_color_label),
            style = MaterialTheme.typography.labelLarge,
        )
        Row(
            modifier = Modifier
                .horizontalScroll(rememberScrollState())
                .selectableGroup(),
            horizontalArrangement = Arrangement.spacedBy(ChalkmateDimensions.BarItemSpacing),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            BoardUiState.PEN_PALETTE_COLORS.forEach { token ->
                val selected = token == selectedColor
                val label = stringResource(BoardLayoutSpec.colorNameResId(token.value, colors.isDark))
                Box(
                    modifier = Modifier
                        .sizeIn(minWidth = targetMin, minHeight = targetMin)
                        .clip(CircleShape)
                        .selectable(selected = selected, role = Role.RadioButton, onClick = { onSelectColor(token) })
                        .semantics { contentDescription = label },
                    contentAlignment = Alignment.Center,
                ) {
                    Canvas(modifier = Modifier.size(ringDiameter)) {
                        val fillRadius = fillDiameter.toPx() / HALF_DIVISOR
                        drawCircle(color = colors.strokeColor(token.value), radius = fillRadius)
                        val outlinePx = outlineStroke.toPx()
                        drawCircle(
                            color = colors.board.swatchOutline,
                            radius = fillRadius - outlinePx / HALF_DIVISOR,
                            style = Stroke(width = outlinePx),
                        )
                        if (selected) {
                            val ringPx = ringStroke.toPx()
                            drawCircle(
                                color = colors.board.selectionIndicator,
                                radius = size.minDimension / HALF_DIVISOR - ringPx / HALF_DIVISOR,
                                style = Stroke(width = ringPx),
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
internal fun ImageAltDialog(
    initialAlt: String,
    isEditing: Boolean,
    dialogKey: Any,
    onSave: (String) -> Unit,
    onDismiss: () -> Unit,
) {
    val focusRequester = remember { FocusRequester() }
    var alt by remember(dialogKey) { mutableStateOf(initialAlt) }
    val trimmedLength = alt.trim().length
    val errorText = if (alt.isNotEmpty() && trimmedLength !in 1..Element.Image.MAX_ALT_LENGTH) {
        stringResource(R.string.board_image_alt_error_length, Element.Image.MAX_ALT_LENGTH)
    } else {
        null
    }
    val canSave = trimmedLength in 1..Element.Image.MAX_ALT_LENGTH

    LaunchedEffect(Unit) {
        focusRequester.requestFocus()
    }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = {
            Text(
                text = stringResource(
                    if (isEditing) {
                        R.string.board_image_alt_dialog_edit_title
                    } else {
                        R.string.board_image_alt_dialog_add_title
                    },
                ),
            )
        },
        text = {
            ImageAltDialogBody(
                alt = alt,
                errorText = errorText,
                focusRequester = focusRequester,
                onAltChange = { alt = it },
            )
        },
        confirmButton = {
            ElementDialogButton(
                label = stringResource(R.string.board_page_title_action_save),
                enabled = canSave,
                onClick = { onSave(alt) },
            )
        },
        dismissButton = {
            ElementDialogButton(
                label = stringResource(R.string.board_page_title_action_cancel),
                enabled = true,
                onClick = onDismiss,
            )
        },
    )
}

@Composable
private fun ImageAltDialogBody(
    alt: String,
    errorText: String?,
    focusRequester: FocusRequester,
    onAltChange: (String) -> Unit,
) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .verticalScroll(rememberScrollState()),
        verticalArrangement = Arrangement.spacedBy(dimensionResource(R.dimen.board_dialog_item_spacing)),
    ) {
        Text(
            text = stringResource(R.string.board_image_alt_supporting_hint),
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        OutlinedTextField(
            value = alt,
            onValueChange = onAltChange,
            label = { Text(text = stringResource(R.string.board_image_alt_field_label)) },
            minLines = TEXT_MIN_LINES,
            maxLines = TEXT_MAX_LINES,
            isError = errorText != null,
            supportingText = {
                TextDialogSupportingText(
                    length = alt.trim().length,
                    maxLength = Element.Image.MAX_ALT_LENGTH,
                    errorText = errorText,
                )
            },
            modifier = Modifier
                .fillMaxWidth()
                .focusRequester(focusRequester),
        )
    }
}

@Composable
internal fun TextDialogSupportingText(length: Int, maxLength: Int, errorText: String?) {
    Column(verticalArrangement = Arrangement.spacedBy(ChalkmateDimensions.BarItemSpacing)) {
        if (errorText != null) {
            Text(text = errorText)
        }
        Text(text = stringResource(R.string.board_text_counter, length, maxLength))
    }
}

@Composable
internal fun ElementDialogButton(label: String, enabled: Boolean, onClick: () -> Unit) {
    val targetMin = ChalkmateDimensions.TouchTargetMin
    TextButton(
        onClick = onClick,
        enabled = enabled,
        modifier = Modifier.sizeIn(minWidth = targetMin, minHeight = targetMin),
    ) {
        Text(text = label)
    }
}
