package com.chalkmate.feature.board.internal

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.sizeIn
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.AssistChip
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Slider
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberSliderState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.res.dimensionResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import com.chalkmate.core.designsystem.ChalkmateDimensions
import com.chalkmate.core.designsystem.ChalkmateTheme
import com.chalkmate.core.domain.api.AngleUnit
import com.chalkmate.core.domain.api.GraphDomain
import com.chalkmate.core.domain.api.GraphPlotterMath
import com.chalkmate.core.domain.api.GraphPlotterState
import com.chalkmate.core.domain.api.GraphPoint
import com.chalkmate.core.domain.api.GraphSampleResult
import com.chalkmate.core.domain.api.GraphSeries
import com.chalkmate.core.domain.api.MathExpressionEvaluator
import com.chalkmate.core.model.Bounds
import com.chalkmate.feature.board.R
import kotlin.math.abs
import kotlin.math.round

private const val PARAM_SLIDER_STEPS = 19
private const val ZERO_EPS = 1e-9
private const val STEP_SCALE = 2.0

/**
 * Interactive offline Function Graph Plotter dialog with live Compose `Canvas` preview,
 * up to 3 curves, auto-detected `a`/`b`/`c` sliders with `>= 48 dp` step buttons,
 * `Insert graph`, and non-auto-sending `Solve with SymPy` handoff (`S25-05`).
 */
@Composable
internal fun GraphPlotterDialog(
    state: GraphPlotterState,
    onStateChange: (GraphPlotterState) -> Unit,
    onInsertGraph: (GraphPlotterState) -> Unit,
    onSolveWithSymPy: (String) -> Unit,
    onDismiss: () -> Unit,
) {
    val sample = remember(state) { GraphPlotterMath.sample(state) }
    val canInsert = sample.sampledSeries.any { it.segments.isNotEmpty() }
    val minSize = ChalkmateDimensions.TouchTargetMin
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(text = stringResource(R.string.board_graph_title)) },
        text = {
            GraphPlotterDialogBody(
                state = state,
                sample = sample,
                onStateChange = onStateChange,
                onSolveWithSymPy = onSolveWithSymPy,
            )
        },
        confirmButton = {
            Button(
                onClick = { onInsertGraph(state) },
                enabled = canInsert,
                modifier = Modifier.sizeIn(minHeight = minSize),
            ) {
                Text(text = stringResource(R.string.board_graph_insert))
            }
        },
        dismissButton = {
            TextButton(
                onClick = onDismiss,
                modifier = Modifier.sizeIn(minHeight = minSize),
            ) {
                Text(text = stringResource(R.string.board_geometry_close))
            }
        },
    )
}

@Composable
private fun GraphPlotterDialogBody(
    state: GraphPlotterState,
    sample: GraphSampleResult,
    onStateChange: (GraphPlotterState) -> Unit,
    onSolveWithSymPy: (String) -> Unit,
) {
    val params = remember(state.series) { GraphPlotterMath.detectedParameters(state) }
    val activeIdx = state.activeSeriesIndex.coerceIn(0, state.series.lastIndex)
    val activeSample = sample.sampledSeries.getOrNull(activeIdx)
    val activeExpr = state.activeSeries.expression.trim()
    val replaceActive: (String) -> Unit = { expr ->
        val updated = state.series.mapIndexed { idx, entry ->
            if (idx == activeIdx) entry.copy(expression = expr) else entry
        }
        onStateChange(state.copy(series = updated))
    }
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(max = dimensionResource(R.dimen.board_graph_body_max_height))
            .verticalScroll(rememberScrollState()),
        verticalArrangement = Arrangement.spacedBy(dimensionResource(R.dimen.board_dialog_item_spacing)),
    ) {
        GraphPlotterPreviewCanvas(sample = sample)
        GraphSeriesRow(state = state, activeIndex = activeIdx, onStateChange = onStateChange)
        GraphExpressionEditor(state.activeSeries, activeSample?.errorMessage, replaceActive)
        GraphPresetChipsRow(onPickPreset = replaceActive)
        GraphOptionsRow(state = state, onStateChange = onStateChange)
        params.forEach { param ->
            GraphParamSliderRow(
                name = param,
                value = state.params[param] ?: 1.0,
                onValueChange = { nextVal ->
                    val snapped = (round(nextVal * STEP_SCALE) / STEP_SCALE)
                        .coerceIn(GraphPlotterState.PARAM_MIN, GraphPlotterState.PARAM_MAX)
                    onStateChange(state.copy(params = state.params + (param to snapped)))
                },
            )
        }
        if (activeExpr.isNotEmpty()) {
            OutlinedButton(
                onClick = { onSolveWithSymPy(activeExpr) },
                modifier = Modifier.sizeIn(minHeight = ChalkmateDimensions.TouchTargetMin),
            ) {
                Text(text = stringResource(R.string.board_equation_solver_action))
            }
        }
    }
}

@Composable
private fun GraphPlotterPreviewCanvas(sample: GraphSampleResult) {
    val colors = ChalkmateTheme.colors
    val axisColor = MaterialTheme.colorScheme.onSurface
    val gridColor = colors.board.patternLine
    val gridStroke = dimensionResource(R.dimen.board_graph_grid_stroke)
    val axisStroke = dimensionResource(R.dimen.board_graph_axis_stroke)
    val curveStroke = dimensionResource(R.dimen.board_graph_curve_stroke)
    val previewDesc = stringResource(R.string.board_graph_preview_description)
    val corner = RoundedCornerShape(ChalkmateDimensions.BarCornerRadius)
    val vp = sample.viewport
    Canvas(
        modifier = Modifier
            .fillMaxWidth()
            .height(dimensionResource(R.dimen.board_graph_preview_height))
            .clip(corner)
            .background(colors.board.page)
            .border(
                BorderStroke(ChalkmateDimensions.ToggleBorderStroke, MaterialTheme.colorScheme.outlineVariant),
                corner,
            )
            .clipToBounds()
            .semantics { contentDescription = previewDesc },
    ) {
        val box = Bounds(0.0, 0.0, size.width.toDouble(), size.height.toDouble())
        val gridPx = gridStroke.toPx()
        val axisPx = axisStroke.toPx()
        val curvePx = curveStroke.toPx()
        GraphPlotterMath.computeNiceTicks(vp.minX, vp.maxX).forEach { tick ->
            val tx = GraphPlotterMath.toPlotCoords(GraphPoint(tick, 0.0), vp, box).first.toFloat()
            drawLine(gridColor, Offset(tx, 0f), Offset(tx, size.height), strokeWidth = gridPx)
        }
        GraphPlotterMath.computeNiceTicks(vp.minY, vp.maxY).forEach { tick ->
            val ty = GraphPlotterMath.toPlotCoords(GraphPoint(0.0, tick), vp, box).second.toFloat()
            drawLine(gridColor, Offset(0f, ty), Offset(size.width, ty), strokeWidth = gridPx)
        }
        val yAxisX = GraphPlotterMath.toPlotCoords(
            GraphPoint(0.0.coerceIn(vp.minX, vp.maxX), 0.0),
            vp,
            box,
        ).first.toFloat()
        val xAxisY = GraphPlotterMath.toPlotCoords(
            GraphPoint(0.0, 0.0.coerceIn(vp.minY, vp.maxY)),
            vp,
            box,
        ).second.toFloat()
        drawLine(axisColor, Offset(0f, xAxisY), Offset(size.width, xAxisY), strokeWidth = axisPx)
        drawLine(axisColor, Offset(yAxisX, 0f), Offset(yAxisX, size.height), strokeWidth = axisPx)
        sample.sampledSeries.forEach { sampled ->
            val color = colors.strokeColor(sampled.series.color.value)
            sampled.segments.forEach { seg ->
                val path = Path()
                seg.forEachIndexed { idx, pt ->
                    val (px, py) = GraphPlotterMath.toPlotCoords(pt, vp, box)
                    if (idx == 0) path.moveTo(px.toFloat(), py.toFloat()) else path.lineTo(px.toFloat(), py.toFloat())
                }
                drawPath(path = path, color = color, style = Stroke(width = curvePx))
            }
        }
    }
}

@Composable
private fun GraphSeriesRow(state: GraphPlotterState, activeIndex: Int, onStateChange: (GraphPlotterState) -> Unit) {
    val minSize = ChalkmateDimensions.TouchTargetMin
    Row(
        modifier = Modifier
            .horizontalScroll(rememberScrollState())
            .selectableGroup(),
        horizontalArrangement = Arrangement.spacedBy(ChalkmateDimensions.BarItemSpacing),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        state.series.forEachIndexed { idx, series ->
            FilterChip(
                selected = idx == activeIndex,
                onClick = { onStateChange(state.copy(activeSeriesIndex = idx)) },
                label = { Text(text = stringResource(R.string.board_graph_series_label, series.id)) },
                modifier = Modifier.sizeIn(minWidth = minSize, minHeight = minSize),
            )
        }
        if (state.series.size < GraphPlotterState.MAX_SERIES) {
            AssistChip(
                onClick = {
                    val idx = state.series.size
                    val next = GraphSeries(
                        id = GraphPlotterState.SERIES_IDS[idx],
                        expression = "x",
                        color = GraphPlotterState.SERIES_COLORS[idx],
                    )
                    onStateChange(state.copy(series = state.series + next, activeSeriesIndex = idx))
                },
                label = { Text(text = stringResource(R.string.board_graph_add_series)) },
                modifier = Modifier.sizeIn(minHeight = minSize),
            )
        }
        if (state.series.size > 1) {
            val active = state.series[activeIndex]
            TextButton(
                onClick = {
                    val remaining = state.series.filterIndexed { idx, _ -> idx != activeIndex }
                    onStateChange(state.copy(series = remaining, activeSeriesIndex = 0))
                },
                modifier = Modifier.sizeIn(minHeight = minSize),
            ) {
                Text(text = stringResource(R.string.board_graph_remove_series, active.id))
            }
        }
    }
}

@Composable
private fun GraphExpressionEditor(
    activeSeries: GraphSeries,
    errorMessage: String?,
    onExpressionChange: (String) -> Unit,
) {
    OutlinedTextField(
        value = activeSeries.expression,
        onValueChange = onExpressionChange,
        label = { Text(text = stringResource(R.string.board_graph_expression_label, activeSeries.id)) },
        singleLine = true,
        isError = errorMessage != null,
        supportingText = errorMessage?.let { msg -> { Text(text = msg) } },
        modifier = Modifier.fillMaxWidth(),
    )
}

@Composable
private fun GraphPresetChipsRow(onPickPreset: (String) -> Unit) {
    val minSize = ChalkmateDimensions.TouchTargetMin
    Row(
        modifier = Modifier.horizontalScroll(rememberScrollState()),
        horizontalArrangement = Arrangement.spacedBy(ChalkmateDimensions.BarItemSpacing),
    ) {
        GraphPlotterState.PRESET_EXPRESSIONS.forEach { preset ->
            AssistChip(
                onClick = { onPickPreset(preset) },
                label = { Text(text = preset) },
                modifier = Modifier.sizeIn(minHeight = minSize),
            )
        }
    }
}

@Composable
private fun GraphOptionsRow(state: GraphPlotterState, onStateChange: (GraphPlotterState) -> Unit) {
    val minSize = ChalkmateDimensions.TouchTargetMin
    val domains = listOf(
        GraphDomain.MINUS_5_TO_5 to R.string.board_graph_domain_5,
        GraphDomain.MINUS_10_TO_10 to R.string.board_graph_domain_10,
        GraphDomain.MINUS_2PI_TO_2PI to R.string.board_graph_domain_2pi,
    )
    Row(
        modifier = Modifier.horizontalScroll(rememberScrollState()),
        horizontalArrangement = Arrangement.spacedBy(ChalkmateDimensions.BarItemSpacing),
    ) {
        domains.forEach { (domain, labelRes) ->
            val selected = abs(state.domain.minX - domain.minX) < ZERO_EPS &&
                abs(state.domain.maxX - domain.maxX) < ZERO_EPS
            FilterChip(
                selected = selected,
                onClick = { onStateChange(state.copy(domain = domain)) },
                label = { Text(text = stringResource(labelRes)) },
                modifier = Modifier.sizeIn(minHeight = minSize),
            )
        }
        listOf(
            AngleUnit.RAD to R.string.board_graph_angle_rad,
            AngleUnit.DEG to R.string.board_graph_angle_deg,
        ).forEach { (unit, labelRes) ->
            FilterChip(
                selected = state.angleUnit == unit,
                onClick = { onStateChange(state.copy(angleUnit = unit)) },
                label = { Text(text = stringResource(labelRes)) },
                modifier = Modifier.sizeIn(minHeight = minSize),
            )
        }
        FilterChip(
            selected = state.includeLegend,
            onClick = { onStateChange(state.copy(includeLegend = !state.includeLegend)) },
            label = { Text(text = stringResource(R.string.board_graph_legend)) },
            modifier = Modifier.sizeIn(minHeight = minSize),
        )
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun GraphParamSliderRow(name: String, value: Double, onValueChange: (Double) -> Unit) {
    val minSize = ChalkmateDimensions.TouchTargetMin
    val decreaseDesc = stringResource(R.string.board_graph_param_decrease_desc, name)
    val increaseDesc = stringResource(R.string.board_graph_param_increase_desc, name)
    val sliderState = rememberSliderState(
        value = value.toFloat(),
        steps = PARAM_SLIDER_STEPS,
        trackRange = GraphPlotterState.PARAM_MIN.toFloat()..GraphPlotterState.PARAM_MAX.toFloat(),
    )
    LaunchedEffect(value) {
        if (sliderState.value != value.toFloat()) sliderState.value = value.toFloat()
    }
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(ChalkmateDimensions.BarItemSpacing),
    ) {
        Text(
            text = stringResource(R.string.board_graph_param_value, name, MathExpressionEvaluator.formatNumber(value)),
            style = MaterialTheme.typography.labelLarge,
            modifier = Modifier.widthIn(min = dimensionResource(R.dimen.board_graph_param_label_width)),
        )
        OutlinedButton(
            onClick = { onValueChange(value - GraphPlotterState.PARAM_STEP) },
            contentPadding = PaddingValues(horizontal = ChalkmateDimensions.BarItemSpacing),
            modifier = Modifier
                .sizeIn(minWidth = minSize, minHeight = minSize)
                .semantics { contentDescription = decreaseDesc },
        ) {
            Text(text = stringResource(R.string.board_graph_param_minus))
        }
        Slider(
            state = sliderState,
            onValueChange = { next ->
                sliderState.value = next
                onValueChange(next.toDouble())
            },
            modifier = Modifier.weight(1f),
        )
        OutlinedButton(
            onClick = { onValueChange(value + GraphPlotterState.PARAM_STEP) },
            contentPadding = PaddingValues(horizontal = ChalkmateDimensions.BarItemSpacing),
            modifier = Modifier
                .sizeIn(minWidth = minSize, minHeight = minSize)
                .semantics { contentDescription = increaseDesc },
        ) {
            Text(text = stringResource(R.string.board_graph_param_plus))
        }
    }
}
