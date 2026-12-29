package com.chalkmate.feature.board.internal

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.sizeIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.AssistChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableDoubleStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.dimensionResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontFamily
import com.chalkmate.core.designsystem.ChalkmateDimensions
import com.chalkmate.core.designsystem.ChalkmateTheme
import com.chalkmate.core.domain.api.DEFAULT_EQUATION_SIZE
import com.chalkmate.core.domain.api.MathOperation
import com.chalkmate.core.model.ColorToken
import com.chalkmate.core.model.Element
import com.chalkmate.core.model.EquationFormatter
import com.chalkmate.feature.board.R
import com.chalkmate.feature.board.api.EquationSolverUiState

private val EQUATION_SIZE_OPTIONS: List<Double> = listOf(36.0, 48.0, 64.0, 80.0)
private const val EQUATION_MIN_LINES = 2
private const val EQUATION_MAX_LINES = 4

private data class EquationQuickChip(val label: String, val snippet: String, val descriptionRes: Int)

private val EQUATION_QUICK_CHIPS: List<EquationQuickChip> = listOf(
    EquationQuickChip("a/b", """\frac{}{}""", R.string.board_equation_chip_frac),
    EquationQuickChip("√", """\sqrt{}""", R.string.board_equation_chip_sqrt),
    EquationQuickChip("x²", "^2", R.string.board_equation_chip_square),
    EquationQuickChip("xᵢ", "_i", R.string.board_equation_chip_subscript),
    EquationQuickChip("π", """\pi""", R.string.board_equation_chip_pi),
    EquationQuickChip("×", """\times""", R.string.board_equation_chip_times),
    EquationQuickChip("±", """\pm""", R.string.board_equation_chip_pm),
    EquationQuickChip("≤", """\leq""", R.string.board_equation_chip_leq),
    EquationQuickChip("≥", """\geq""", R.string.board_equation_chip_geq),
    EquationQuickChip("θ", """\theta""", R.string.board_equation_chip_theta),
)

@Suppress("LongParameterList")
@Composable
internal fun EquationElementDialog(
    initialLatex: String,
    initialColor: ColorToken,
    initialSize: Double,
    isEditing: Boolean,
    dialogKey: Any,
    onSave: (latex: String, color: ColorToken, size: Double) -> Unit,
    onDismiss: () -> Unit,
    solverState: EquationSolverUiState = EquationSolverUiState(),
    onSelectSolverOperation: (MathOperation) -> Unit = {},
    onSolveExpression: (String) -> Unit = {},
    onSolverInputChanged: () -> Unit = {},
    onInsertSolvedSteps: (ColorToken, Double) -> Unit = { _, _ -> },
    onAskAutopilotClick: (String) -> Unit = {},
) {
    var latex by remember(dialogKey) { mutableStateOf(initialLatex) }
    var color by remember(dialogKey) { mutableStateOf(initialColor) }
    var size by remember(dialogKey) { mutableDoubleStateOf(initialSize.takeIf { it > 0.0 } ?: DEFAULT_EQUATION_SIZE) }
    var showFormulaLibrary by remember(dialogKey) { mutableStateOf(false) }
    val trimmedLength = latex.trim().length
    val errorText = if (latex.isNotEmpty() && trimmedLength !in 1..Element.Equation.MAX_LENGTH) {
        stringResource(R.string.board_equation_error_length, Element.Equation.MAX_LENGTH)
    } else {
        null
    }
    val onAsk: (String) -> Unit = { prompt ->
        onDismiss()
        onAskAutopilotClick(prompt)
    }
    val onLatex: (String) -> Unit = {
        latex = it
        onSolverInputChanged()
    }
    val titleRes = if (isEditing) {
        R.string.board_equation_dialog_edit_title
    } else {
        R.string.board_equation_dialog_add_title
    }
    val canSave = trimmedLength in 1..Element.Equation.MAX_LENGTH
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(text = stringResource(titleRes)) },
        text = {
            EquationDialogBody(
                latex = latex, color = color, size = size, errorText = errorText, solverState = solverState,
                onLatexChange = onLatex, onSizeChange = { size = it }, onColorChange = { color = it },
                onBrowseFormulasClick = { showFormulaLibrary = true },
                onSelectSolverOperation = onSelectSolverOperation, onSolveClick = { onSolveExpression(latex) },
                onInsertResultClick = { onInsertSolvedSteps(color, size) }, onAskAutopilotClick = onAsk,
            )
        },
        confirmButton = {
            ElementDialogButton(stringResource(R.string.board_page_title_action_save), canSave) {
                onSave(latex, color, size)
            }
        },
        dismissButton = {
            ElementDialogButton(stringResource(R.string.board_page_title_action_cancel), true, onDismiss)
        },
    )
    if (showFormulaLibrary) {
        FormulaLibraryDialog(
            onInsertFormula = { formulaLatex -> onSave(formulaLatex, color, size) },
            onPrefillSolver = { expr, operation ->
                latex = expr
                onSolverInputChanged()
                onSelectSolverOperation(operation)
            },
            onDismiss = { showFormulaLibrary = false },
        )
    }
}

@Suppress("LongParameterList")
@Composable
private fun EquationDialogBody(
    latex: String,
    color: ColorToken,
    size: Double,
    errorText: String?,
    solverState: EquationSolverUiState,
    onLatexChange: (String) -> Unit,
    onSizeChange: (Double) -> Unit,
    onColorChange: (ColorToken) -> Unit,
    onBrowseFormulasClick: () -> Unit,
    onSelectSolverOperation: (MathOperation) -> Unit,
    onSolveClick: () -> Unit,
    onInsertResultClick: () -> Unit,
    onAskAutopilotClick: (String) -> Unit,
) {
    val sectionSpacing = dimensionResource(R.dimen.board_dialog_section_spacing)
    val itemSpacing = dimensionResource(R.dimen.board_dialog_item_spacing)
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .verticalScroll(rememberScrollState()),
        verticalArrangement = Arrangement.spacedBy(sectionSpacing),
    ) {
        EquationPreviewCard(latex = latex, color = color, onBrowseFormulasClick = onBrowseFormulasClick)
        OutlinedTextField(
            value = latex,
            onValueChange = onLatexChange,
            label = { Text(text = stringResource(R.string.board_equation_field_label)) },
            minLines = EQUATION_MIN_LINES,
            maxLines = EQUATION_MAX_LINES,
            isError = errorText != null,
            supportingText = {
                TextDialogSupportingText(
                    length = latex.trim().length,
                    maxLength = Element.Equation.MAX_LENGTH,
                    errorText = errorText,
                )
            },
            modifier = Modifier.fillMaxWidth(),
        )
        EquationQuickInsertRow(itemSpacing = itemSpacing, onInsert = { snippet -> onLatexChange(latex + snippet) })
        EquationSolverSection(
            latex = latex,
            solverState = solverState,
            itemSpacing = itemSpacing,
            onOperationSelected = onSelectSolverOperation,
            onSolveClick = onSolveClick,
            onInsertResultClick = onInsertResultClick,
            onUseAsInputClick = { nextLatex -> onLatexChange(nextLatex) },
            onAskAutopilotClick = onAskAutopilotClick,
        )
        TextSizeSelectorRow(
            selectedSize = size,
            itemSpacing = itemSpacing,
            sizeOptions = EQUATION_SIZE_OPTIONS,
            onSelectSize = onSizeChange,
        )
        TextColorSelectorRow(selectedColor = color, onSelectColor = onColorChange)
    }
}

@Composable
private fun EquationPreviewCard(latex: String, color: ColorToken, onBrowseFormulasClick: () -> Unit) {
    val colors = ChalkmateTheme.colors
    val formatted = remember(latex) { EquationFormatter.format(latex.trim()) }
    Column(verticalArrangement = Arrangement.spacedBy(ChalkmateDimensions.BarItemSpacing)) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(
                text = stringResource(R.string.board_equation_preview_label),
                style = MaterialTheme.typography.labelLarge,
            )
            TextButton(
                onClick = onBrowseFormulasClick,
                modifier = Modifier.sizeIn(minHeight = ChalkmateDimensions.TouchTargetMin),
            ) {
                Text(text = stringResource(R.string.board_formulas_open))
            }
        }
        Surface(
            modifier = Modifier.fillMaxWidth(),
            shape = RoundedCornerShape(ChalkmateDimensions.BarCornerRadius),
            color = colors.board.page,
            border = BorderStroke(ChalkmateDimensions.ToggleBorderStroke, MaterialTheme.colorScheme.outlineVariant),
        ) {
            Text(
                text = formatted.ifEmpty { stringResource(R.string.board_equation_preview_empty) },
                style = MaterialTheme.typography.headlineSmall.copy(fontFamily = FontFamily.Serif),
                color = if (formatted.isEmpty()) {
                    MaterialTheme.colorScheme.onSurfaceVariant
                } else {
                    colors.strokeColor(color.value)
                },
                modifier = Modifier.padding(ChalkmateDimensions.AnnouncementHorizontalPadding),
            )
        }
    }
}

@Composable
private fun EquationQuickInsertRow(itemSpacing: androidx.compose.ui.unit.Dp, onInsert: (String) -> Unit) {
    val targetMin = ChalkmateDimensions.TouchTargetMin
    Column(verticalArrangement = Arrangement.spacedBy(ChalkmateDimensions.BarItemSpacing)) {
        Text(
            text = stringResource(R.string.board_equation_chips_label),
            style = MaterialTheme.typography.labelLarge,
        )
        Row(
            modifier = Modifier.horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(itemSpacing),
        ) {
            EQUATION_QUICK_CHIPS.forEach { chip ->
                val desc = stringResource(chip.descriptionRes)
                AssistChip(
                    onClick = { onInsert(chip.snippet) },
                    label = { Text(text = chip.label) },
                    modifier = Modifier
                        .sizeIn(minWidth = targetMin, minHeight = targetMin)
                        .semantics { contentDescription = desc },
                )
            }
        }
    }
}
