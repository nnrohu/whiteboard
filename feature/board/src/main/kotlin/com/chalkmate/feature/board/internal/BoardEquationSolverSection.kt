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
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.FilterChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.Dp
import com.chalkmate.core.designsystem.ChalkmateDimensions
import com.chalkmate.core.domain.api.MAX_MATH_EXPRESSION_LENGTH
import com.chalkmate.core.domain.api.MathOperation
import com.chalkmate.feature.board.R
import com.chalkmate.feature.board.api.EquationSolverUiState

private val SOLVER_OPERATIONS: List<Pair<MathOperation, Int>> = listOf(
    MathOperation.SOLVE to R.string.board_equation_solver_op_solve,
    MathOperation.SIMPLIFY to R.string.board_equation_solver_op_simplify,
    MathOperation.FACTOR to R.string.board_equation_solver_op_factor,
    MathOperation.EXPAND to R.string.board_equation_solver_op_expand,
    MathOperation.EVALUATE to R.string.board_equation_solver_op_evaluate,
    MathOperation.DIFFERENTIATE to R.string.board_equation_solver_op_differentiate,
    MathOperation.INTEGRATE to R.string.board_equation_solver_op_integrate,
)

@Suppress("LongParameterList")
@Composable
internal fun EquationSolverSection(
    latex: String,
    solverState: EquationSolverUiState,
    itemSpacing: Dp,
    onOperationSelected: (MathOperation) -> Unit,
    onSolveClick: () -> Unit,
    onInsertResultClick: () -> Unit,
    onUseAsInputClick: (String) -> Unit = {},
    onAskAutopilotClick: (String) -> Unit = {},
) {
    val targetMin = ChalkmateDimensions.TouchTargetMin
    val canSolve = !solverState.isSolving && latex.trim().length in 1..MAX_MATH_EXPRESSION_LENGTH
    Column(verticalArrangement = Arrangement.spacedBy(ChalkmateDimensions.BarItemSpacing)) {
        Text(
            text = stringResource(R.string.board_equation_solver_label),
            style = MaterialTheme.typography.labelLarge,
        )
        Row(
            modifier = Modifier
                .horizontalScroll(rememberScrollState())
                .selectableGroup(),
            horizontalArrangement = Arrangement.spacedBy(itemSpacing),
        ) {
            SOLVER_OPERATIONS.forEach { (op, labelRes) ->
                FilterChip(
                    selected = solverState.operation == op,
                    onClick = { onOperationSelected(op) },
                    enabled = !solverState.isSolving,
                    label = { Text(text = stringResource(labelRes)) },
                    modifier = Modifier.sizeIn(minWidth = targetMin, minHeight = targetMin),
                )
            }
        }
        OutlinedButton(
            onClick = onSolveClick,
            enabled = canSolve,
            modifier = Modifier
                .fillMaxWidth()
                .sizeIn(minHeight = targetMin),
        ) {
            Text(
                text = stringResource(
                    if (solverState.isSolving) {
                        R.string.board_equation_solver_working
                    } else {
                        R.string.board_equation_solver_action
                    },
                ),
            )
        }
        EquationSolverFeedbackCard(
            latex = latex,
            solverState = solverState,
            onInsertResultClick = onInsertResultClick,
            onUseAsInputClick = onUseAsInputClick,
            onAskAutopilotClick = onAskAutopilotClick,
        )
    }
}

@Composable
private fun EquationSolverFeedbackCard(
    latex: String,
    solverState: EquationSolverUiState,
    onInsertResultClick: () -> Unit,
    onUseAsInputClick: (String) -> Unit,
    onAskAutopilotClick: (String) -> Unit,
) {
    val error = solverState.errorMessage
    val result = solverState.result
    when {
        error != null -> Text(
            text = error,
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.error,
            modifier = Modifier.semantics { liveRegion = LiveRegionMode.Polite },
        )

        result != null -> {
            val explainPrompt = stringResource(
                R.string.board_equation_solver_autopilot_prompt,
                result.operation.name.lowercase(),
                latex.trim(),
                result.result,
            )
            EquationSolverResultCard(
                resultText = result.result,
                steps = result.steps,
                onInsertResultClick = onInsertResultClick,
                onUseAsInputClick = { onUseAsInputClick(result.result) },
                onAskAutopilotClick = { onAskAutopilotClick(explainPrompt) },
            )
        }
    }
}

@Composable
private fun EquationSolverResultCard(
    resultText: String,
    steps: List<String>,
    onInsertResultClick: () -> Unit,
    onUseAsInputClick: () -> Unit,
    onAskAutopilotClick: () -> Unit,
) {
    Surface(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(ChalkmateDimensions.BarCornerRadius),
        color = MaterialTheme.colorScheme.surfaceVariant,
        border = BorderStroke(ChalkmateDimensions.ToggleBorderStroke, MaterialTheme.colorScheme.outlineVariant),
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(ChalkmateDimensions.AnnouncementHorizontalPadding),
            verticalArrangement = Arrangement.spacedBy(ChalkmateDimensions.BarItemSpacing),
        ) {
            Text(
                text = stringResource(R.string.board_equation_solver_result_label, resultText),
                style = MaterialTheme.typography.titleMedium,
                modifier = Modifier.semantics { liveRegion = LiveRegionMode.Polite },
            )
            steps.forEachIndexed { idx, step ->
                Text(
                    text = "${idx + 1}. $step",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            Button(
                onClick = onInsertResultClick,
                modifier = Modifier
                    .fillMaxWidth()
                    .sizeIn(minHeight = ChalkmateDimensions.TouchTargetMin),
            ) {
                Text(text = stringResource(R.string.board_equation_solver_insert))
            }
            OutlinedButton(
                onClick = onUseAsInputClick,
                modifier = Modifier
                    .fillMaxWidth()
                    .sizeIn(minHeight = ChalkmateDimensions.TouchTargetMin),
            ) {
                Text(text = stringResource(R.string.board_equation_solver_use_as_input))
            }
            TextButton(
                onClick = onAskAutopilotClick,
                modifier = Modifier
                    .fillMaxWidth()
                    .sizeIn(minHeight = ChalkmateDimensions.TouchTargetMin),
            ) {
                Text(text = stringResource(R.string.board_equation_solver_ask_autopilot))
            }
        }
    }
}
