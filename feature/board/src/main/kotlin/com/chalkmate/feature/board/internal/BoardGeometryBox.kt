package com.chalkmate.feature.board.internal

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.sizeIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.FilterChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import com.chalkmate.core.designsystem.ChalkmateDimensions
import com.chalkmate.core.domain.api.CommitGeometryUseCase
import com.chalkmate.core.domain.api.GeometryToolKind
import com.chalkmate.core.domain.api.GeometryToolboxMath
import com.chalkmate.core.domain.api.GeometryToolboxState
import com.chalkmate.core.domain.api.SetSquarePreset
import com.chalkmate.core.model.BoardId
import com.chalkmate.core.model.ColorToken
import com.chalkmate.core.model.PageId
import com.chalkmate.feature.board.R
import com.chalkmate.feature.board.api.BoardGeometryActions
import com.chalkmate.feature.board.api.BoardViewModel

private const val FULL_SWEEP_DEGREES = 360.0
private const val HALF_SWEEP_DEGREES = 180.0
private const val QUARTER_SWEEP_DEGREES = 90.0

/** Ephemeral controller keeping Geometry Box state and single-group commits out of `BoardViewModel`. */
internal class BoardGeometryController {
    var state: GeometryToolboxState = GeometryToolboxState()
        private set

    fun openDefault() {
        val next = state.activeTool ?: GeometryToolKind.RULER
        state = state.copy(activeTool = next)
    }

    fun selectTool(kind: GeometryToolKind) {
        val updatedAngle = state.angleTool.copy(isPerigon = kind == GeometryToolKind.PERIGON)
        state = state.copy(activeTool = kind, angleTool = updatedAngle)
    }

    fun updateState(updated: GeometryToolboxState) {
        state = updated
    }

    fun toggleSnap() {
        state = state.copy(snapEnabled = !state.snapEnabled)
    }

    fun setCompassSweep(sweepDegrees: Double) {
        state = state.copy(compass = state.compass.copy(sweepAngleDegrees = sweepDegrees))
    }

    fun setPreset(preset: SetSquarePreset) {
        state = state.copy(setSquare = state.setSquare.copy(preset = preset))
    }

    fun close() {
        state = state.copy(activeTool = null)
    }

    suspend fun commitActive(
        useCase: CommitGeometryUseCase,
        boardId: BoardId,
        pageId: PageId,
        color: ColorToken,
    ): Boolean = when (state.activeTool) {
        GeometryToolKind.RULER -> {
            useCase.commitRulerEdge(boardId, pageId, state.ruler, color)
            true
        }

        GeometryToolKind.PROTRACTOR, GeometryToolKind.PERIGON -> {
            useCase.commitAngleStamp(boardId, pageId, state.angleTool, color)
            true
        }

        GeometryToolKind.COMPASS -> {
            useCase.commitCompassArc(boardId, pageId, state.compass, color)
            true
        }

        GeometryToolKind.SET_SQUARE -> {
            useCase.commitSetSquareTriangle(boardId, pageId, state.setSquare, color)
            true
        }

        null -> false
    }
}

/**
 * Floating offline Geometry Box tray (`Ruler`, `Protractor 180°`, `Perigon 360°`, `Compass`,
 * `Snap`, quick compass arc chips, primary commit button, and `Close`, all `>= 48 dp`) (`S23-04`).
 */
@Composable
internal fun GeometryBoxTray(
    state: GeometryToolboxState,
    enabled: Boolean,
    actions: BoardGeometryActions,
    modifier: Modifier = Modifier,
) {
    val activeTool = state.activeTool ?: return
    Surface(
        modifier = modifier,
        shape = RoundedCornerShape(ChalkmateDimensions.BarCornerRadius),
        color = MaterialTheme.colorScheme.surface,
        tonalElevation = ChalkmateDimensions.AnnouncementElevation,
        shadowElevation = ChalkmateDimensions.AnnouncementElevation,
        border = BorderStroke(ChalkmateDimensions.ToggleBorderStroke, MaterialTheme.colorScheme.outlineVariant),
    ) {
        Column(
            modifier = Modifier.padding(ChalkmateDimensions.BarPadding),
            verticalArrangement = Arrangement.spacedBy(ChalkmateDimensions.BarItemSpacing),
        ) {
            GeometryToolChipsRow(activeTool = activeTool, onSelectTool = actions.onSelectTool)
            GeometryActionRow(
                activeTool = activeTool,
                snapEnabled = state.snapEnabled,
                sweepDegrees = state.compass.sweepAngleDegrees,
                setSquarePreset = state.setSquare.preset,
                enabled = enabled,
                actions = actions,
            )
        }
    }
}

@Composable
private fun GeometryToolChipsRow(activeTool: GeometryToolKind, onSelectTool: (GeometryToolKind) -> Unit) {
    val targetMin = ChalkmateDimensions.TouchTargetMin
    Row(
        modifier = Modifier.horizontalScroll(rememberScrollState()),
        horizontalArrangement = Arrangement.spacedBy(ChalkmateDimensions.BarItemSpacing),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        listOf(
            GeometryToolKind.RULER to R.string.board_geometry_ruler,
            GeometryToolKind.PROTRACTOR to R.string.board_geometry_protractor,
            GeometryToolKind.PERIGON to R.string.board_geometry_perigon,
            GeometryToolKind.COMPASS to R.string.board_geometry_compass,
            GeometryToolKind.SET_SQUARE to R.string.board_geometry_set_square,
        ).forEach { (kind, labelRes) ->
            FilterChip(
                selected = activeTool == kind,
                onClick = { onSelectTool(kind) },
                label = { Text(text = stringResource(labelRes)) },
                modifier = Modifier.sizeIn(minWidth = targetMin, minHeight = targetMin),
            )
        }
    }
}

@Composable
private fun GeometryActionRow(
    activeTool: GeometryToolKind,
    snapEnabled: Boolean,
    sweepDegrees: Double,
    setSquarePreset: SetSquarePreset,
    enabled: Boolean,
    actions: BoardGeometryActions,
) {
    val targetMin = ChalkmateDimensions.TouchTargetMin
    val closeDesc = stringResource(R.string.board_geometry_close)
    Row(
        modifier = Modifier.horizontalScroll(rememberScrollState()),
        horizontalArrangement = Arrangement.spacedBy(ChalkmateDimensions.BarItemSpacing),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        FilterChip(
            selected = snapEnabled,
            onClick = actions.onToggleSnap,
            label = { Text(text = stringResource(R.string.board_geometry_snap)) },
            modifier = Modifier.sizeIn(minWidth = targetMin, minHeight = targetMin),
        )
        if (activeTool == GeometryToolKind.COMPASS) {
            CompassSweepChips(sweepDegrees = sweepDegrees, onSetSweep = actions.onSetCompassSweep)
        }
        if (activeTool == GeometryToolKind.SET_SQUARE) {
            SetSquarePresetChips(preset = setSquarePreset, onSetPreset = actions.onSetSquarePreset)
        }
        Button(
            onClick = actions.onCommit,
            enabled = enabled,
            modifier = Modifier.sizeIn(minHeight = targetMin),
        ) {
            Text(text = stringResource(commitLabelRes(activeTool, sweepDegrees)))
        }
        TextButton(
            onClick = actions.onClose,
            modifier = Modifier
                .sizeIn(minWidth = targetMin, minHeight = targetMin)
                .semantics { contentDescription = closeDesc },
        ) {
            Text(text = stringResource(R.string.board_geometry_close))
        }
    }
}

@Composable
private fun CompassSweepChips(sweepDegrees: Double, onSetSweep: (Double) -> Unit) {
    val targetMin = ChalkmateDimensions.TouchTargetMin
    listOf(
        QUARTER_SWEEP_DEGREES to R.string.board_geometry_sweep_90,
        HALF_SWEEP_DEGREES to R.string.board_geometry_sweep_180,
        FULL_SWEEP_DEGREES to R.string.board_geometry_sweep_360,
    ).forEach { (deg, labelRes) ->
        FilterChip(
            selected = kotlin.math.abs(sweepDegrees - deg) < 1.0,
            onClick = { onSetSweep(deg) },
            label = { Text(text = stringResource(labelRes)) },
            modifier = Modifier.sizeIn(minWidth = targetMin, minHeight = targetMin),
        )
    }
}

@Composable
private fun SetSquarePresetChips(preset: SetSquarePreset, onSetPreset: (SetSquarePreset) -> Unit) {
    val targetMin = ChalkmateDimensions.TouchTargetMin
    listOf(
        SetSquarePreset.SQUARE_45 to R.string.board_geometry_set_square_45,
        SetSquarePreset.SQUARE_30_60 to R.string.board_geometry_set_square_30_60,
    ).forEach { (item, labelRes) ->
        FilterChip(
            selected = preset == item,
            onClick = { onSetPreset(item) },
            label = { Text(text = stringResource(labelRes)) },
            modifier = Modifier.sizeIn(minWidth = targetMin, minHeight = targetMin),
        )
    }
}

private fun commitLabelRes(tool: GeometryToolKind, sweepDegrees: Double): Int = when (tool) {
    GeometryToolKind.RULER -> R.string.board_geometry_action_draw_edge

    GeometryToolKind.PROTRACTOR, GeometryToolKind.PERIGON -> R.string.board_geometry_action_stamp_angle

    GeometryToolKind.COMPASS -> if (sweepDegrees >= GeometryToolboxMath.FULL_CIRCLE_THRESHOLD_DEGREES) {
        R.string.board_geometry_action_draw_circle
    } else {
        R.string.board_geometry_action_draw_arc
    }

    GeometryToolKind.SET_SQUARE -> R.string.board_geometry_action_stamp_triangle
}

internal fun BoardViewModel.asGeometryActions(): BoardGeometryActions = BoardGeometryActions(
    onOpenGeometryBox = ::onOpenGeometryBox,
    onSelectTool = ::onSelectGeometryTool,
    onStateChange = ::onGeometryToolboxChange,
    onToggleSnap = ::onToggleGeometrySnap,
    onSetCompassSweep = ::onSetCompassSweep,
    onSetSquarePreset = ::onSetSquarePreset,
    onCommit = ::onCommitGeometry,
    onClose = ::onCloseGeometryToolbox,
)
