package com.chalkmate.feature.present.internal

import androidx.annotation.StringRes
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.sizeIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.unit.dp
import com.chalkmate.core.designsystem.ChalkmateDimensions
import com.chalkmate.core.designsystem.ChalkmateIcons
import com.chalkmate.core.designsystem.ChalkmateTheme
import com.chalkmate.feature.present.R
import com.chalkmate.feature.present.api.PresentTimerMode
import com.chalkmate.feature.present.api.PresentTimerState

private val COMPACT_TIMER_ICON_SIZE = 18.dp

@StringRes
private fun timerModeLabelRes(mode: PresentTimerMode): Int = when (mode) {
    PresentTimerMode.STOPWATCH -> R.string.present_timer_mode_stopwatch
    PresentTimerMode.MIN_5 -> R.string.present_timer_mode_5m
    PresentTimerMode.MIN_10 -> R.string.present_timer_mode_10m
    PresentTimerMode.MIN_15 -> R.string.present_timer_mode_15m
    PresentTimerMode.MIN_30 -> R.string.present_timer_mode_30m
}

private data class TimerHudStyle(val container: Color, val contentTint: Color, val border: BorderStroke?)

@Composable
private fun resolveTimerHudStyle(timer: PresentTimerState): TimerHudStyle {
    val scheme = MaterialTheme.colorScheme
    val hudBorderColor = ChalkmateTheme.colors.board.presentHudBorder
    val stroke = ChalkmateDimensions.ToggleBorderStroke
    return when {
        timer.isExpired -> TimerHudStyle(
            scheme.errorContainer,
            scheme.onErrorContainer,
            BorderStroke(stroke, scheme.error),
        )

        timer.isPanelOpen -> TimerHudStyle(
            scheme.secondaryContainer,
            scheme.onSurface,
            BorderStroke(stroke, hudBorderColor),
        )

        else -> TimerHudStyle(Color.Transparent, scheme.onSurface, null)
    }
}

@Composable
internal fun PresentTimerHudButton(timer: PresentTimerState, onClick: () -> Unit) {
    val style = resolveTimerHudStyle(timer)
    val showTime = timer.hasProgress || timer.isPanelOpen || timer.isExpired
    val description = stringResource(
        if (timer.isExpired) {
            R.string.present_timer_button_expired_description
        } else {
            R.string.present_timer_button_description
        },
        timer.formattedTime,
    )
    Surface(
        shape = RoundedCornerShape(ChalkmateDimensions.PresentHudCornerRadius),
        color = style.container,
        border = style.border,
    ) {
        Column(
            modifier = Modifier
                .sizeIn(minWidth = ChalkmateDimensions.TouchTargetMin, minHeight = ChalkmateDimensions.TouchTargetMin)
                .clickable(role = Role.Button, onClick = onClick)
                .padding(horizontal = ChalkmateDimensions.BarItemSpacing)
                .semantics(mergeDescendants = true) {
                    contentDescription = description
                    if (timer.isExpired && !timer.isPanelOpen) liveRegion = LiveRegionMode.Polite
                },
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center,
        ) {
            Icon(
                imageVector = ChalkmateIcons.Timer,
                contentDescription = null,
                tint = style.contentTint,
                modifier = Modifier.size(if (showTime) COMPACT_TIMER_ICON_SIZE else ChalkmateDimensions.IconSize),
            )
            if (showTime) {
                Text(
                    text = timer.formattedTime,
                    style = MaterialTheme.typography.labelSmall.merge(TextStyle(fontFeatureSettings = "tnum")),
                    color = style.contentTint,
                    maxLines = 1,
                )
            }
        }
    }
}

@Suppress("LongParameterList")
@Composable
internal fun PresentTimerPanel(
    timer: PresentTimerState,
    onSelectMode: (PresentTimerMode) -> Unit,
    onToggleRunning: () -> Unit,
    onReset: () -> Unit,
    onHide: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val colors = ChalkmateTheme.colors
    Surface(
        modifier = modifier,
        shape = RoundedCornerShape(ChalkmateDimensions.BarCornerRadius),
        color = colors.board.presentHudSurface,
        border = BorderStroke(ChalkmateDimensions.ToggleBorderStroke, colors.board.presentHudBorder),
        shadowElevation = ChalkmateDimensions.AnnouncementElevation,
    ) {
        Column(
            modifier = Modifier.padding(ChalkmateDimensions.PresentHudPadding),
            verticalArrangement = Arrangement.spacedBy(ChalkmateDimensions.BarItemSpacing),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            TimerModeChipRow(selectedMode = timer.mode, onSelectMode = onSelectMode)
            TimerReadoutAndControlsRow(
                timer = timer,
                onToggleRunning = onToggleRunning,
                onReset = onReset,
                onHide = onHide,
            )
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun TimerModeChipRow(selectedMode: PresentTimerMode, onSelectMode: (PresentTimerMode) -> Unit) {
    FlowRow(
        horizontalArrangement = Arrangement.spacedBy(ChalkmateDimensions.BarItemSpacing, Alignment.CenterHorizontally),
        verticalArrangement = Arrangement.spacedBy(ChalkmateDimensions.BarItemSpacing),
    ) {
        PresentTimerMode.entries.forEach { mode ->
            FilterChip(
                selected = mode == selectedMode,
                onClick = { onSelectMode(mode) },
                label = { Text(text = stringResource(timerModeLabelRes(mode)), maxLines = 1) },
                modifier = Modifier.sizeIn(minHeight = ChalkmateDimensions.TouchTargetMin),
            )
        }
    }
}

@Composable
private fun TimerReadoutAndControlsRow(
    timer: PresentTimerState,
    onToggleRunning: () -> Unit,
    onReset: () -> Unit,
    onHide: () -> Unit,
) {
    val scheme = MaterialTheme.colorScheme
    val targetMin = ChalkmateDimensions.TouchTargetMin
    val readoutColor = if (timer.isExpired) scheme.error else scheme.onSurface
    Row(
        modifier = Modifier.horizontalScroll(rememberScrollState()),
        horizontalArrangement = Arrangement.spacedBy(ChalkmateDimensions.BarPadding),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            modifier = Modifier.padding(horizontal = ChalkmateDimensions.BarItemSpacing),
        ) {
            Text(
                text = timer.formattedTime,
                style = MaterialTheme.typography.titleLarge.merge(TextStyle(fontFeatureSettings = "tnum")),
                color = readoutColor,
                maxLines = 1,
            )
            if (timer.isExpired) {
                Text(
                    text = stringResource(R.string.present_timer_times_up),
                    style = MaterialTheme.typography.labelMedium,
                    color = scheme.error,
                    maxLines = 1,
                    modifier = Modifier.semantics { liveRegion = LiveRegionMode.Polite },
                )
            }
        }
        Button(
            onClick = onToggleRunning,
            modifier = Modifier.sizeIn(minWidth = targetMin, minHeight = targetMin),
        ) {
            Text(
                text = stringResource(
                    if (timer.isRunning) R.string.present_timer_pause else R.string.present_timer_start,
                ),
            )
        }
        OutlinedButton(
            onClick = onReset,
            modifier = Modifier.sizeIn(minWidth = targetMin, minHeight = targetMin),
        ) {
            Text(text = stringResource(R.string.present_timer_reset))
        }
        TextButton(
            onClick = onHide,
            modifier = Modifier.sizeIn(minWidth = targetMin, minHeight = targetMin),
        ) {
            Text(text = stringResource(R.string.present_timer_hide))
        }
    }
}
