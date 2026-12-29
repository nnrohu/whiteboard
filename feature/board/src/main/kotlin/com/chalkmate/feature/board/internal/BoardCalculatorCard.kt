package com.chalkmate.feature.board.internal

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.sizeIn
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.AssistChip
import androidx.compose.material3.Button
import androidx.compose.material3.FilterChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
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
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.res.dimensionResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.chalkmate.core.designsystem.ChalkmateDimensions
import com.chalkmate.core.designsystem.ChalkmateTheme
import com.chalkmate.core.domain.api.AngleUnit
import com.chalkmate.core.domain.api.CalculatorEngine
import com.chalkmate.core.domain.api.CalculatorHistoryEntry
import com.chalkmate.core.domain.api.CalculatorState
import com.chalkmate.feature.board.R
import kotlin.math.roundToInt

private const val WEIGHT_ONE = 1f
private const val WEIGHT_TWO = 2f

private data class CalcKeySpec(
    val label: String,
    val descriptionRes: Int? = null,
    val weight: Float = WEIGHT_ONE,
    val isPrimary: Boolean = false,
    val onPress: (CalculatorState) -> CalculatorState,
)

private val CALC_KEY_ROWS: List<List<CalcKeySpec>> = listOf(
    listOf(
        CalcKeySpec("sin") { CalculatorEngine.appendToken(it, "sin(") },
        CalcKeySpec("cos") { CalculatorEngine.appendToken(it, "cos(") },
        CalcKeySpec("tan") { CalculatorEngine.appendToken(it, "tan(") },
        CalcKeySpec("ln") { CalculatorEngine.appendToken(it, "ln(") },
        CalcKeySpec("log") { CalculatorEngine.appendToken(it, "log(") },
    ),
    listOf(
        CalcKeySpec("√", R.string.board_calc_sqrt_desc) { CalculatorEngine.wrapWithFunction(it, "sqrt(") },
        CalcKeySpec("x²", R.string.board_calc_square_desc) { CalculatorEngine.appendToken(it, "^2") },
        CalcKeySpec("|x|", R.string.board_calc_abs_desc) { CalculatorEngine.wrapWithFunction(it, "abs(") },
        CalcKeySpec("1/x", R.string.board_calc_reciprocal_desc) { CalculatorEngine.wrapWithFunction(it, "1/(") },
        CalcKeySpec("^", R.string.board_calc_power_desc) { CalculatorEngine.appendToken(it, "^") },
    ),
    listOf(
        CalcKeySpec("(") { CalculatorEngine.appendToken(it, "(") },
        CalcKeySpec(")") { CalculatorEngine.appendToken(it, ")") },
        CalcKeySpec("π", R.string.board_calc_pi_desc) { CalculatorEngine.appendToken(it, "pi") },
        CalcKeySpec("e", R.string.board_calc_e_desc) { CalculatorEngine.appendToken(it, "e") },
        CalcKeySpec("Ans", R.string.board_calc_ans_desc) { CalculatorEngine.appendToken(it, "ans") },
    ),
    listOf(
        CalcKeySpec("7") { CalculatorEngine.appendToken(it, "7") },
        CalcKeySpec("8") { CalculatorEngine.appendToken(it, "8") },
        CalcKeySpec("9") { CalculatorEngine.appendToken(it, "9") },
        CalcKeySpec("/") { CalculatorEngine.appendToken(it, "/") },
        CalcKeySpec("⌫", R.string.board_calc_backspace_desc) { CalculatorEngine.backspace(it) },
    ),
    listOf(
        CalcKeySpec("4") { CalculatorEngine.appendToken(it, "4") },
        CalcKeySpec("5") { CalculatorEngine.appendToken(it, "5") },
        CalcKeySpec("6") { CalculatorEngine.appendToken(it, "6") },
        CalcKeySpec("*") { CalculatorEngine.appendToken(it, "*") },
        CalcKeySpec("AC", R.string.board_calc_clear_desc) { CalculatorEngine.clear(it) },
    ),
    listOf(
        CalcKeySpec("1") { CalculatorEngine.appendToken(it, "1") },
        CalcKeySpec("2") { CalculatorEngine.appendToken(it, "2") },
        CalcKeySpec("3") { CalculatorEngine.appendToken(it, "3") },
        CalcKeySpec("-") { CalculatorEngine.appendToken(it, "-") },
        CalcKeySpec("±", R.string.board_calc_negate_desc) { CalculatorEngine.toggleSign(it) },
    ),
    listOf(
        CalcKeySpec("0") { CalculatorEngine.appendToken(it, "0") },
        CalcKeySpec(".") { CalculatorEngine.appendToken(it, ".") },
        CalcKeySpec("+") { CalculatorEngine.appendToken(it, "+") },
        CalcKeySpec("=", R.string.board_calc_equals_desc, weight = WEIGHT_TWO, isPrimary = true) {
            CalculatorEngine.evaluate(it)
        },
    ),
)

/**
 * Adaptive offline Scientific Calculator (`S25-06`).
 * Renders as a draggable floating card on tablets (`isFloating = true`) and a docked dialog on phones.
 */
@Composable
internal fun FloatingCalculatorCard(
    state: CalculatorState,
    isFloating: Boolean,
    onStateChange: (CalculatorState) -> Unit,
    onInsertResult: (String) -> Unit,
    onDismiss: () -> Unit,
    modifier: Modifier = Modifier,
) {
    if (isFloating) {
        var offset by remember { mutableStateOf(Offset.Zero) }
        val dragDesc = stringResource(R.string.board_calc_drag_hint)
        CalculatorSurface(
            state = state,
            onStateChange = onStateChange,
            onInsertResult = onInsertResult,
            onDismiss = onDismiss,
            modifier = modifier
                .offset { IntOffset(offset.x.roundToInt(), offset.y.roundToInt()) }
                .widthIn(max = dimensionResource(R.dimen.board_calc_card_width)),
            headerModifier = Modifier
                .semantics { contentDescription = dragDesc }
                .pointerInput(Unit) {
                    detectDragGestures { change, dragAmount ->
                        change.consume()
                        offset += dragAmount
                    }
                },
        )
    } else {
        Dialog(onDismissRequest = onDismiss, properties = DialogProperties(usePlatformDefaultWidth = false)) {
            CalculatorSurface(
                state = state,
                onStateChange = onStateChange,
                onInsertResult = onInsertResult,
                onDismiss = onDismiss,
                modifier = Modifier
                    .padding(ChalkmateDimensions.AnnouncementMargin)
                    .widthIn(max = dimensionResource(R.dimen.board_calc_card_width)),
                headerModifier = Modifier,
            )
        }
    }
}

@Composable
private fun CalculatorSurface(
    state: CalculatorState,
    onStateChange: (CalculatorState) -> Unit,
    onInsertResult: (String) -> Unit,
    onDismiss: () -> Unit,
    modifier: Modifier = Modifier,
    headerModifier: Modifier = Modifier,
) {
    val insertEquation = remember(state.expression, state.lastAnswer, state.angleUnit) {
        CalculatorEngine.formatInsertEquation(state)
    }
    Surface(
        modifier = modifier,
        shape = RoundedCornerShape(ChalkmateDimensions.PopupCornerRadius),
        color = MaterialTheme.colorScheme.surface,
        tonalElevation = ChalkmateDimensions.AnnouncementElevation,
        shadowElevation = ChalkmateDimensions.AnnouncementElevation,
        border = BorderStroke(ChalkmateDimensions.ToggleBorderStroke, MaterialTheme.colorScheme.outlineVariant),
    ) {
        Column(
            modifier = Modifier.padding(ChalkmateDimensions.BarPadding),
            verticalArrangement = Arrangement.spacedBy(dimensionResource(R.dimen.board_calc_key_spacing)),
        ) {
            CalculatorHeader(
                angleUnit = state.angleUnit,
                onToggleAngle = { onStateChange(CalculatorEngine.toggleAngleUnit(state)) },
                onDismiss = onDismiss,
                modifier = headerModifier,
            )
            CalculatorDisplay(state = state)
            if (state.history.isNotEmpty()) {
                CalculatorHistoryStrip(
                    history = state.history,
                    onRestore = { entry -> onStateChange(CalculatorEngine.restoreHistoryEntry(state, entry)) },
                )
            }
            CalculatorKeypad(onKeyPress = { action -> onStateChange(action(state)) })
            Button(
                onClick = { if (insertEquation != null) onInsertResult(insertEquation) },
                enabled = insertEquation != null,
                modifier = Modifier
                    .fillMaxWidth()
                    .sizeIn(minHeight = ChalkmateDimensions.TouchTargetMin),
            ) {
                Text(text = stringResource(R.string.board_calc_insert))
            }
        }
    }
}

@Composable
private fun CalculatorHeader(
    angleUnit: AngleUnit,
    onToggleAngle: () -> Unit,
    onDismiss: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val minSize = ChalkmateDimensions.TouchTargetMin
    val unitLabel = if (angleUnit == AngleUnit.DEG) R.string.board_graph_angle_deg else R.string.board_graph_angle_rad
    Row(
        modifier = modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(ChalkmateDimensions.BarItemSpacing),
    ) {
        Text(
            text = stringResource(R.string.board_calc_title),
            style = MaterialTheme.typography.titleMedium,
            modifier = Modifier.weight(WEIGHT_ONE),
        )
        FilterChip(
            selected = true,
            onClick = onToggleAngle,
            label = { Text(text = stringResource(unitLabel)) },
            modifier = Modifier.sizeIn(minWidth = minSize, minHeight = minSize),
        )
        TextButton(onClick = onDismiss, modifier = Modifier.sizeIn(minWidth = minSize, minHeight = minSize)) {
            Text(text = stringResource(R.string.board_geometry_close))
        }
    }
}

@Composable
private fun CalculatorDisplay(state: CalculatorState) {
    val colors = ChalkmateTheme.colors
    val liveText = state.errorMessage ?: state.previewResult.orEmpty()
    val liveColor = if (state.errorMessage != null) {
        MaterialTheme.colorScheme.error
    } else {
        MaterialTheme.colorScheme.onSurfaceVariant
    }
    Surface(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(ChalkmateDimensions.BarCornerRadius),
        color = colors.board.page,
        border = BorderStroke(ChalkmateDimensions.ToggleBorderStroke, MaterialTheme.colorScheme.outlineVariant),
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(dimensionResource(R.dimen.board_calc_display_padding)),
            horizontalAlignment = Alignment.End,
        ) {
            Text(
                text = state.expression.ifEmpty { stringResource(R.string.board_calc_empty_expression) },
                style = MaterialTheme.typography.headlineSmall.copy(fontFamily = FontFamily.Monospace),
                color = MaterialTheme.colorScheme.onSurface,
                textAlign = TextAlign.End,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.fillMaxWidth(),
            )
            Text(
                text = liveText,
                style = MaterialTheme.typography.bodyLarge.copy(fontFamily = FontFamily.Monospace),
                color = liveColor,
                textAlign = TextAlign.End,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier
                    .fillMaxWidth()
                    .semantics { liveRegion = LiveRegionMode.Polite },
            )
        }
    }
}

@Composable
private fun CalculatorHistoryStrip(
    history: List<CalculatorHistoryEntry>,
    onRestore: (CalculatorHistoryEntry) -> Unit,
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .horizontalScroll(rememberScrollState()),
        horizontalArrangement = Arrangement.spacedBy(ChalkmateDimensions.BarItemSpacing),
    ) {
        history.forEach { entry ->
            AssistChip(
                onClick = { onRestore(entry) },
                label = {
                    Text(text = stringResource(R.string.board_calc_history_entry, entry.expression, entry.result))
                },
                modifier = Modifier.sizeIn(minHeight = ChalkmateDimensions.TouchTargetMin),
            )
        }
    }
}

@Composable
private fun CalculatorKeypad(onKeyPress: ((CalculatorState) -> CalculatorState) -> Unit) {
    val gap = dimensionResource(R.dimen.board_calc_key_spacing)
    val minSize = ChalkmateDimensions.TouchTargetMin
    val zeroPadding = PaddingValues(horizontal = gap)
    Column(verticalArrangement = Arrangement.spacedBy(gap)) {
        CALC_KEY_ROWS.forEach { row ->
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(gap)) {
                row.forEach { key ->
                    val desc = key.descriptionRes?.let { stringResource(it) }
                    val keyMod = Modifier
                        .weight(key.weight)
                        .sizeIn(minWidth = minSize, minHeight = minSize)
                        .let { mod -> if (desc != null) mod.semantics { contentDescription = desc } else mod }
                    if (key.isPrimary) {
                        Button(onClick = { onKeyPress(key.onPress) }, contentPadding = zeroPadding, modifier = keyMod) {
                            Text(text = key.label, maxLines = 1)
                        }
                    } else {
                        OutlinedButton(
                            onClick = { onKeyPress(key.onPress) },
                            contentPadding = zeroPadding,
                            modifier = keyMod,
                        ) {
                            Text(text = key.label, maxLines = 1)
                        }
                    }
                }
            }
        }
    }
}
