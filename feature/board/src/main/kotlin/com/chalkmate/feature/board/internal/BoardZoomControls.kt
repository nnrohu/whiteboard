package com.chalkmate.feature.board.internal

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.sizeIn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.isCtrlPressed
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.res.dimensionResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.ScrollAxisRange
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.horizontalScrollAxisRange
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.scrollBy
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.semantics.verticalScrollAxisRange
import com.chalkmate.core.designsystem.ChalkmateDimensions
import com.chalkmate.core.designsystem.ChalkmateIcons
import com.chalkmate.core.designsystem.ChalkmateTheme
import com.chalkmate.core.model.Page
import com.chalkmate.core.model.PanDirection
import com.chalkmate.core.model.Viewport
import com.chalkmate.feature.board.R

private const val DISABLED_ZOOM_ALPHA = 0.38f

@Composable
internal fun BoardZoomControls(
    viewport: Viewport,
    enabled: Boolean,
    isVertical: Boolean,
    onZoomOut: () -> Unit,
    onFitPage: () -> Unit,
    onZoomIn: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val itemSpacing = ChalkmateDimensions.BarItemSpacing
    val content: @Composable () -> Unit = {
        ZoomIconButton(
            icon = ChalkmateIcons.ZoomOut,
            label = stringResource(R.string.board_zoom_out),
            enabled = enabled && viewport.canZoomOut,
            onClick = onZoomOut,
        )
        FitPageButton(
            viewport = viewport,
            enabled = enabled && viewport.canZoomOut,
            onClick = onFitPage,
        )
        ZoomIconButton(
            icon = ChalkmateIcons.ZoomIn,
            label = stringResource(R.string.board_zoom_in),
            enabled = enabled && viewport.canZoomIn,
            onClick = onZoomIn,
        )
    }

    if (isVertical) {
        Column(
            modifier = modifier,
            verticalArrangement = Arrangement.spacedBy(itemSpacing),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            content()
        }
    } else {
        Row(
            modifier = modifier,
            horizontalArrangement = Arrangement.spacedBy(itemSpacing, Alignment.CenterHorizontally),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            content()
        }
    }
}

@Composable
private fun ZoomIconButton(icon: ImageVector, label: String, enabled: Boolean, onClick: () -> Unit) {
    val targetMin = ChalkmateDimensions.TouchTargetMin
    val iconSize = ChalkmateDimensions.IconSize
    val onSurface = MaterialTheme.colorScheme.onSurface
    IconButton(
        onClick = onClick,
        enabled = enabled,
        modifier = Modifier.sizeIn(minWidth = targetMin, minHeight = targetMin),
    ) {
        Icon(
            imageVector = icon,
            contentDescription = label,
            tint = if (enabled) onSurface else onSurface.copy(alpha = DISABLED_ZOOM_ALPHA),
            modifier = Modifier.size(iconSize),
        )
    }
}

@Composable
private fun FitPageButton(viewport: Viewport, enabled: Boolean, onClick: () -> Unit) {
    val targetMin = ChalkmateDimensions.TouchTargetMin
    val fitLabel = stringResource(R.string.board_zoom_fit)
    val stateLabel = stringResource(R.string.board_zoom_state, viewport.zoomPercent)
    val onSurface = MaterialTheme.colorScheme.onSurface
    TextButton(
        onClick = onClick,
        enabled = enabled,
        contentPadding = PaddingValues(horizontal = ChalkmateDimensions.BarItemSpacing),
        modifier = Modifier
            .sizeIn(minWidth = targetMin, minHeight = targetMin)
            .semantics {
                contentDescription = fitLabel
                stateDescription = stateLabel
                liveRegion = LiveRegionMode.Polite
            },
    ) {
        Text(
            text = stringResource(R.string.board_zoom_percent, viewport.zoomPercent),
            style = MaterialTheme.typography.labelMedium,
            color = if (enabled) onSurface else onSurface.copy(alpha = DISABLED_ZOOM_ALPHA),
            maxLines = 1,
        )
    }
}

@Composable
internal fun BoxScope.BoardMovePageButtons(viewport: Viewport, enabled: Boolean, onMovePage: (PanDirection) -> Unit) {
    if (viewport.isFit || !enabled) return
    val margin = ChalkmateDimensions.BarPadding
    MovePageEdgeButton(
        icon = ChalkmateIcons.MoveUp,
        label = stringResource(R.string.board_move_up),
        enabled = viewport.canMove(PanDirection.UP),
        onClick = { onMovePage(PanDirection.UP) },
        modifier = Modifier
            .align(Alignment.TopCenter)
            .padding(top = margin),
    )
    MovePageEdgeButton(
        icon = ChalkmateIcons.MoveDown,
        label = stringResource(R.string.board_move_down),
        enabled = viewport.canMove(PanDirection.DOWN),
        onClick = { onMovePage(PanDirection.DOWN) },
        modifier = Modifier
            .align(Alignment.BottomCenter)
            .padding(bottom = margin),
    )
    MovePageEdgeButton(
        icon = ChalkmateIcons.MoveLeft,
        label = stringResource(R.string.board_move_left),
        enabled = viewport.canMove(PanDirection.LEFT),
        onClick = { onMovePage(PanDirection.LEFT) },
        modifier = Modifier
            .align(Alignment.CenterStart)
            .padding(start = margin),
    )
    MovePageEdgeButton(
        icon = ChalkmateIcons.MoveRight,
        label = stringResource(R.string.board_move_right),
        enabled = viewport.canMove(PanDirection.RIGHT),
        onClick = { onMovePage(PanDirection.RIGHT) },
        modifier = Modifier
            .align(Alignment.CenterEnd)
            .padding(end = margin),
    )
}

@Composable
private fun MovePageEdgeButton(
    icon: ImageVector,
    label: String,
    enabled: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val targetMin = ChalkmateDimensions.TouchTargetMin
    val iconSize = ChalkmateDimensions.IconSize
    val borderStroke = dimensionResource(R.dimen.board_page_edge_stroke)
    val colors = ChalkmateTheme.colors
    val onSurface = MaterialTheme.colorScheme.onSurface
    Surface(
        modifier = modifier.sizeIn(minWidth = targetMin, minHeight = targetMin),
        shape = CircleShape,
        color = colors.board.toolbarSurface,
        border = BorderStroke(borderStroke, MaterialTheme.colorScheme.outlineVariant),
    ) {
        IconButton(
            onClick = onClick,
            enabled = enabled,
            modifier = Modifier.sizeIn(minWidth = targetMin, minHeight = targetMin),
        ) {
            Icon(
                imageVector = icon,
                contentDescription = label,
                tint = if (enabled) onSurface else onSurface.copy(alpha = DISABLED_ZOOM_ALPHA),
                modifier = Modifier.size(iconSize),
            )
        }
    }
}

internal fun Modifier.boardZoomShortcuts(
    enabled: Boolean,
    onZoomIn: () -> Unit,
    onZoomOut: () -> Unit,
    onFitPage: () -> Unit,
): Modifier = onPreviewKeyEvent { event ->
    if (!enabled || event.type != KeyEventType.KeyDown || !event.isCtrlPressed) {
        false
    } else {
        when (event.key) {
            Key.Equals, Key.Plus, Key.NumPadAdd -> {
                onZoomIn()
                true
            }

            Key.Minus, Key.NumPadSubtract -> {
                onZoomOut()
                true
            }

            Key.Zero, Key.NumPad0 -> {
                onFitPage()
                true
            }

            else -> false
        }
    }
}

internal fun Modifier.boardPageScrollSemantics(viewport: Viewport, onViewportChange: (Viewport) -> Unit): Modifier {
    if (viewport.isFit) return this
    val maxX = (Page.WIDTH - viewport.visibleWidth).toFloat().coerceAtLeast(0f)
    val maxY = (Page.HEIGHT - viewport.visibleHeight).toFloat().coerceAtLeast(0f)
    return semantics {
        horizontalScrollAxisRange = ScrollAxisRange(
            value = { viewport.originX.toFloat() },
            maxValue = { maxX },
        )
        verticalScrollAxisRange = ScrollAxisRange(
            value = { viewport.originY.toFloat() },
            maxValue = { maxY },
        )
        scrollBy { x, y ->
            val next = viewport.panByPageDelta(x.toDouble(), y.toDouble())
            if (next != viewport) {
                onViewportChange(next)
                true
            } else {
                false
            }
        }
    }
}
