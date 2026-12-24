package com.chalkmate.feature.present.internal

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.sizeIn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import com.chalkmate.core.designsystem.ChalkmateDimensions
import com.chalkmate.core.designsystem.ChalkmateIcons
import com.chalkmate.core.designsystem.ChalkmateTheme
import com.chalkmate.feature.present.R
import com.chalkmate.feature.present.api.PresentFocusToolsState

@Composable
internal fun PresentToolsHudButton(tools: PresentFocusToolsState, onClick: () -> Unit) {
    val active = tools.isPanelOpen || tools.hasActiveTool
    val scheme = MaterialTheme.colorScheme
    val container = if (active) scheme.secondaryContainer else Color.Transparent
    val border = if (active) {
        BorderStroke(ChalkmateDimensions.ToggleBorderStroke, ChalkmateTheme.colors.board.presentHudBorder)
    } else {
        null
    }
    val label = stringResource(R.string.present_tools_button)
    val stateLabel = stringResource(if (active) R.string.present_tools_active else R.string.present_tools_inactive)
    Surface(
        shape = RoundedCornerShape(ChalkmateDimensions.PresentHudCornerRadius),
        color = container,
        border = border,
    ) {
        IconButton(
            onClick = onClick,
            modifier = Modifier
                .sizeIn(minWidth = ChalkmateDimensions.TouchTargetMin, minHeight = ChalkmateDimensions.TouchTargetMin)
                .semantics {
                    contentDescription = label
                    stateDescription = stateLabel
                },
        ) {
            Icon(
                imageVector = ChalkmateIcons.PresentTools,
                contentDescription = null,
                tint = scheme.onSurface,
                modifier = Modifier.size(ChalkmateDimensions.IconSize),
            )
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Suppress("LongParameterList")
@Composable
internal fun PresentToolsPanel(
    tools: PresentFocusToolsState,
    onToggleSpotlight: () -> Unit,
    onToggleCurtain: () -> Unit,
    onToggleQuickMarkup: () -> Unit,
    onClearQuickMarkup: () -> Unit,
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
            ToolsChipRow(tools, onToggleSpotlight, onToggleCurtain, onToggleQuickMarkup)
            ToolsActionRow(tools.quickMarkupEnabled, onClearQuickMarkup, onHide)
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun ToolsChipRow(
    tools: PresentFocusToolsState,
    onToggleSpotlight: () -> Unit,
    onToggleCurtain: () -> Unit,
    onToggleQuickMarkup: () -> Unit,
) {
    FlowRow(
        horizontalArrangement = Arrangement.spacedBy(ChalkmateDimensions.BarItemSpacing, Alignment.CenterHorizontally),
        verticalArrangement = Arrangement.spacedBy(ChalkmateDimensions.BarItemSpacing),
    ) {
        ToolToggleChip(
            stringResource(R.string.present_tools_spotlight),
            ChalkmateIcons.Spotlight,
            tools.spotlightEnabled,
            onToggleSpotlight,
        )
        ToolToggleChip(
            stringResource(R.string.present_tools_curtain),
            ChalkmateIcons.Curtain,
            tools.curtainEnabled,
            onToggleCurtain,
        )
        ToolToggleChip(
            stringResource(R.string.present_tools_quick_markup),
            ChalkmateIcons.QuickMarkup,
            tools.quickMarkupEnabled,
            onToggleQuickMarkup,
        )
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun ToolsActionRow(quickMarkupEnabled: Boolean, onClearQuickMarkup: () -> Unit, onHide: () -> Unit) {
    FlowRow(
        horizontalArrangement = Arrangement.spacedBy(ChalkmateDimensions.BarPadding, Alignment.CenterHorizontally),
        verticalArrangement = Arrangement.spacedBy(ChalkmateDimensions.BarItemSpacing),
    ) {
        OutlinedButton(
            onClick = onClearQuickMarkup,
            enabled = quickMarkupEnabled,
            modifier = Modifier.sizeIn(minHeight = ChalkmateDimensions.TouchTargetMin),
        ) { Text(text = stringResource(R.string.present_tools_clear_markup), maxLines = 1) }
        TextButton(
            onClick = onHide,
            modifier = Modifier.sizeIn(minHeight = ChalkmateDimensions.TouchTargetMin),
        ) { Text(text = stringResource(R.string.present_tools_hide), maxLines = 1) }
    }
}

@Composable
private fun ToolToggleChip(label: String, icon: ImageVector, selected: Boolean, onClick: () -> Unit) {
    FilterChip(
        selected = selected,
        onClick = onClick,
        label = { Text(text = label, maxLines = 1) },
        leadingIcon = {
            Icon(
                imageVector = icon,
                contentDescription = null,
                modifier = Modifier.size(ChalkmateDimensions.IconSize),
            )
        },
        modifier = Modifier.sizeIn(minHeight = ChalkmateDimensions.TouchTargetMin),
    )
}
