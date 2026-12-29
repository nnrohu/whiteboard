package com.chalkmate.feature.board.internal

import androidx.annotation.StringRes
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.sizeIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontFamily
import com.chalkmate.core.designsystem.ChalkmateDimensions
import com.chalkmate.core.domain.api.FormulaCard
import com.chalkmate.core.domain.api.FormulaLibrary
import com.chalkmate.core.domain.api.FormulaSubject
import com.chalkmate.core.domain.api.MathOperation
import com.chalkmate.core.model.EquationFormatter
import com.chalkmate.feature.board.R

@StringRes
private fun formulaSubjectLabelRes(subject: FormulaSubject): Int = when (subject) {
    FormulaSubject.MATHEMATICS -> R.string.board_formulas_subject_math
    FormulaSubject.PHYSICS -> R.string.board_formulas_subject_physics
    FormulaSubject.CHEMISTRY -> R.string.board_formulas_subject_chemistry
}

/**
 * Searchable, offline STEM **Formula Reference Library** dialog (`S24-09`).
 * Supports `Insert formula` (`addEquation`) and `Solve with SymPy` pre-fill (zero auto-send).
 */
@Composable
internal fun FormulaLibraryDialog(
    onInsertFormula: (String) -> Unit,
    onPrefillSolver: (String, MathOperation) -> Unit,
    onDismiss: () -> Unit,
) {
    var query by remember { mutableStateOf("") }
    var selectedSubject by remember { mutableStateOf<FormulaSubject?>(null) }
    val cards = remember(query, selectedSubject) {
        FormulaLibrary.search(query = query, subject = selectedSubject)
    }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(text = stringResource(R.string.board_formulas_dialog_title)) },
        text = {
            FormulaLibraryBody(
                query = query,
                selectedSubject = selectedSubject,
                cards = cards,
                onQueryChange = { query = it },
                onSelectSubject = { selectedSubject = it },
                onInsertFormula = { latex ->
                    onInsertFormula(latex)
                    onDismiss()
                },
                onPrefillSolver = { expr, op ->
                    onPrefillSolver(expr, op)
                    onDismiss()
                },
            )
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
private fun FormulaLibraryBody(
    query: String,
    selectedSubject: FormulaSubject?,
    cards: List<FormulaCard>,
    onQueryChange: (String) -> Unit,
    onSelectSubject: (FormulaSubject?) -> Unit,
    onInsertFormula: (String) -> Unit,
    onPrefillSolver: (String, MathOperation) -> Unit,
) {
    Column(
        modifier = Modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(ChalkmateDimensions.BarPadding),
    ) {
        OutlinedTextField(
            value = query,
            onValueChange = onQueryChange,
            label = { Text(text = stringResource(R.string.board_formulas_search_label)) },
            singleLine = true,
            modifier = Modifier.fillMaxWidth(),
        )
        FormulaSubjectChipsRow(selectedSubject = selectedSubject, onSelectSubject = onSelectSubject)
        HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
        if (cards.isEmpty()) {
            Text(
                text = stringResource(R.string.board_formulas_empty),
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(vertical = ChalkmateDimensions.BarPadding),
            )
        } else {
            LazyColumn(
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(max = ChalkmateDimensions.ErrorCardMaxWidth),
                verticalArrangement = Arrangement.spacedBy(ChalkmateDimensions.BarPadding),
            ) {
                items(items = cards, key = { it.id }) { card ->
                    FormulaCardRow(
                        card = card,
                        onInsertClick = { onInsertFormula(card.latex) },
                        onSolveClick = card.sympyExpression?.let { expr ->
                            { onPrefillSolver(expr, card.sympyOperation) }
                        },
                    )
                }
            }
        }
    }
}

@Composable
private fun FormulaSubjectChipsRow(selectedSubject: FormulaSubject?, onSelectSubject: (FormulaSubject?) -> Unit) {
    val minSize = ChalkmateDimensions.TouchTargetMin
    Row(
        modifier = Modifier
            .horizontalScroll(rememberScrollState())
            .selectableGroup(),
        horizontalArrangement = Arrangement.spacedBy(ChalkmateDimensions.BarItemSpacing),
    ) {
        FilterChip(
            selected = selectedSubject == null,
            onClick = { onSelectSubject(null) },
            label = { Text(text = stringResource(R.string.board_diagram_category_all)) },
            modifier = Modifier.sizeIn(minWidth = minSize, minHeight = minSize),
        )
        FormulaSubject.entries.forEach { subject ->
            FilterChip(
                selected = selectedSubject == subject,
                onClick = { onSelectSubject(subject) },
                label = { Text(text = stringResource(formulaSubjectLabelRes(subject))) },
                modifier = Modifier.sizeIn(minWidth = minSize, minHeight = minSize),
            )
        }
    }
}

@Composable
private fun FormulaCardRow(card: FormulaCard, onInsertClick: () -> Unit, onSolveClick: (() -> Unit)?) {
    val formatted = remember(card.latex) { EquationFormatter.format(card.latex) }
    val subjectLabel = stringResource(formulaSubjectLabelRes(card.subject))
    Surface(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(ChalkmateDimensions.BarCornerRadius),
        color = MaterialTheme.colorScheme.surfaceVariant,
        border = BorderStroke(ChalkmateDimensions.ToggleBorderStroke, MaterialTheme.colorScheme.outlineVariant),
    ) {
        Column(
            modifier = Modifier.padding(ChalkmateDimensions.AnnouncementHorizontalPadding),
            verticalArrangement = Arrangement.spacedBy(ChalkmateDimensions.BarItemSpacing),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    text = card.title,
                    style = MaterialTheme.typography.titleSmall,
                    modifier = Modifier.weight(1f),
                )
                Text(
                    text = "$subjectLabel · ${card.topic}",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            Text(
                text = formatted,
                style = MaterialTheme.typography.titleMedium.copy(fontFamily = FontFamily.Serif),
                color = MaterialTheme.colorScheme.onSurface,
            )
            FormulaCardActions(onInsertClick = onInsertClick, onSolveClick = onSolveClick)
        }
    }
}

@Composable
private fun FormulaCardActions(onInsertClick: () -> Unit, onSolveClick: (() -> Unit)?) {
    val minHeight = ChalkmateDimensions.TouchTargetMin
    Row(
        modifier = Modifier.horizontalScroll(rememberScrollState()),
        horizontalArrangement = Arrangement.spacedBy(ChalkmateDimensions.BarItemSpacing),
    ) {
        Button(
            onClick = onInsertClick,
            modifier = Modifier.sizeIn(minHeight = minHeight),
        ) {
            Text(text = stringResource(R.string.board_formulas_insert))
        }
        if (onSolveClick != null) {
            OutlinedButton(
                onClick = onSolveClick,
                modifier = Modifier.sizeIn(minHeight = minHeight),
            ) {
                Text(text = stringResource(R.string.board_equation_solver_action))
            }
        }
    }
}
