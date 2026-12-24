package com.chalkmate.feature.present.internal

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.sizeIn
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.IconButtonDefaults
import androidx.compose.material3.IconToggleButton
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
import androidx.compose.ui.res.dimensionResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.onClick
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.text.style.TextOverflow
import com.chalkmate.core.designsystem.ChalkmateDimensions
import com.chalkmate.core.designsystem.ChalkmateIcons
import com.chalkmate.core.designsystem.ChalkmateTheme
import com.chalkmate.feature.present.R
import com.chalkmate.feature.present.api.PresentErrorKind
import com.chalkmate.feature.present.api.PresentTimerMode
import com.chalkmate.feature.present.api.PresentUiState

private const val DISABLED_ICON_ALPHA: Float = 0.38f

@Suppress("LongParameterList")
@Composable
internal fun PresentFloatingHud(
    uiState: PresentUiState,
    onPreviousPage: () -> Unit,
    onNextPage: () -> Unit,
    onOpenPageList: () -> Unit,
    onToggleLaser: () -> Unit,
    onExitClick: () -> Unit,
    modifier: Modifier = Modifier,
    onToggleTimerPanel: () -> Unit = {},
    onHideTimerPanel: () -> Unit = {},
    onSelectTimerMode: (PresentTimerMode) -> Unit = {},
    onToggleTimerRunning: () -> Unit = {},
    onResetTimer: () -> Unit = {},
    onToggleToolsPanel: () -> Unit = {},
    onHideToolsPanel: () -> Unit = {},
    onToggleSpotlight: () -> Unit = {},
    onToggleCurtain: () -> Unit = {},
    onToggleQuickMarkup: () -> Unit = {},
    onClearQuickMarkup: () -> Unit = {},
) {
    val visible = !uiState.isLoading && uiState.errorKind == null && uiState.isChromeVisible
    AnimatedVisibility(
        visible = visible,
        enter = fadeIn(),
        exit = fadeOut(),
        modifier = modifier
            .windowInsetsPadding(WindowInsets.safeDrawing.only(WindowInsetsSides.Bottom + WindowInsetsSides.Horizontal))
            .padding(ChalkmateDimensions.AnnouncementMargin),
    ) {
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(ChalkmateDimensions.BarPadding),
        ) {
            if (uiState.focusTools.isPanelOpen) {
                PresentToolsPanel(
                    uiState.focusTools,
                    onToggleSpotlight,
                    onToggleCurtain,
                    onToggleQuickMarkup,
                    onClearQuickMarkup,
                    onHideToolsPanel,
                )
            } else if (uiState.timer.isPanelOpen) {
                PresentTimerPanel(
                    uiState.timer,
                    onSelectTimerMode,
                    onToggleTimerRunning,
                    onResetTimer,
                    onHideTimerPanel,
                )
            }
            PresentHudPill(
                uiState,
                onPreviousPage,
                onNextPage,
                onOpenPageList,
                onToggleLaser,
                onToggleToolsPanel,
                onToggleTimerPanel,
                onExitClick,
            )
        }
    }
}

@Suppress("LongParameterList")
@Composable
private fun PresentHudPill(
    uiState: PresentUiState,
    onPreviousPage: () -> Unit,
    onNextPage: () -> Unit,
    onOpenPageList: () -> Unit,
    onToggleLaser: () -> Unit,
    onToggleToolsPanel: () -> Unit,
    onToggleTimerPanel: () -> Unit,
    onExitClick: () -> Unit,
) {
    val colors = ChalkmateTheme.colors
    val itemSpacing = dimensionResource(R.dimen.present_hud_item_spacing)
    val compactBreakpoint = dimensionResource(R.dimen.present_hud_compact_breakpoint)

    BoxWithConstraints {
        val compact = maxWidth < compactBreakpoint
        val shape = RoundedCornerShape(
            if (compact) ChalkmateDimensions.BarCornerRadius else ChalkmateDimensions.PresentHudCornerRadius,
        )
        Surface(
            shape = shape,
            color = colors.board.presentHudSurface,
            border = BorderStroke(ChalkmateDimensions.ToggleBorderStroke, colors.board.presentHudBorder),
            shadowElevation = ChalkmateDimensions.AnnouncementElevation,
        ) {
            val padModifier = Modifier.padding(
                horizontal = ChalkmateDimensions.BarItemSpacing,
                vertical = ChalkmateDimensions.PresentHudPadding,
            )
            if (compact) {
                Column(
                    modifier = padModifier,
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(itemSpacing),
                ) {
                    PresentHudNavRow(uiState, itemSpacing, onPreviousPage, onOpenPageList, onNextPage)
                    PresentHudToolRow(
                        uiState,
                        itemSpacing,
                        onToggleLaser,
                        onToggleToolsPanel,
                        onToggleTimerPanel,
                        onExitClick,
                    )
                }
            } else {
                Row(
                    modifier = padModifier,
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(itemSpacing),
                ) {
                    PresentHudNavRow(uiState, itemSpacing, onPreviousPage, onOpenPageList, onNextPage)
                    PresentHudToolRow(
                        uiState,
                        itemSpacing,
                        onToggleLaser,
                        onToggleToolsPanel,
                        onToggleTimerPanel,
                        onExitClick,
                    )
                }
            }
        }
    }
}

@Composable
private fun PresentHudNavRow(
    uiState: PresentUiState,
    itemSpacing: androidx.compose.ui.unit.Dp,
    onPreviousPage: () -> Unit,
    onOpenPageList: () -> Unit,
    onNextPage: () -> Unit,
) {
    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(itemSpacing)) {
        HudIconButton(
            ChalkmateIcons.PreviousPage,
            stringResource(R.string.present_page_previous),
            uiState.canGoPrevious,
            onPreviousPage,
        )
        PageCounterButton(uiState.pageNumber, uiState.pageCount, onOpenPageList)
        HudIconButton(
            ChalkmateIcons.NextPage,
            stringResource(R.string.present_page_next),
            uiState.canGoNext,
            onNextPage,
        )
    }
}

@Suppress("LongParameterList")
@Composable
private fun PresentHudToolRow(
    uiState: PresentUiState,
    itemSpacing: androidx.compose.ui.unit.Dp,
    onToggleLaser: () -> Unit,
    onToggleToolsPanel: () -> Unit,
    onToggleTimerPanel: () -> Unit,
    onExitClick: () -> Unit,
) {
    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(itemSpacing)) {
        LaserToggleButton(uiState.isLaserEnabled, onToggleLaser)
        PresentToolsHudButton(uiState.focusTools, onToggleToolsPanel)
        PresentTimerHudButton(uiState.timer, onToggleTimerPanel)
        HudIconButton(ChalkmateIcons.Close, stringResource(R.string.present_exit), true, onExitClick)
    }
}

@Composable
private fun PageCounterButton(pageNumber: Int, pageCount: Int, onClick: () -> Unit) {
    val counterPadding = dimensionResource(R.dimen.present_hud_counter_horizontal_padding)
    val counterActionLabel = stringResource(R.string.present_page_counter_action)
    TextButton(
        onClick = onClick,
        contentPadding = PaddingValues(horizontal = counterPadding),
        modifier = Modifier
            .sizeIn(
                minWidth = ChalkmateDimensions.TouchTargetMin,
                minHeight = ChalkmateDimensions.TouchTargetMin,
            )
            .semantics { onClick(label = counterActionLabel, action = null) },
    ) {
        Text(
            text = stringResource(R.string.present_page_counter, pageNumber, pageCount),
            style = MaterialTheme.typography.labelLarge,
            color = MaterialTheme.colorScheme.onSurface,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
    }
}

@Composable
private fun HudIconButton(icon: ImageVector, contentDescription: String, enabled: Boolean, onClick: () -> Unit) {
    val onSurface = MaterialTheme.colorScheme.onSurface
    IconButton(
        onClick = onClick,
        enabled = enabled,
        modifier = Modifier.sizeIn(
            minWidth = ChalkmateDimensions.TouchTargetMin,
            minHeight = ChalkmateDimensions.TouchTargetMin,
        ),
    ) {
        Icon(
            imageVector = icon,
            contentDescription = contentDescription,
            tint = if (enabled) onSurface else onSurface.copy(alpha = DISABLED_ICON_ALPHA),
            modifier = Modifier.size(ChalkmateDimensions.IconSize),
        )
    }
}

@Composable
private fun LaserToggleButton(checked: Boolean, onToggle: () -> Unit) {
    val colors = ChalkmateTheme.colors
    val label = stringResource(R.string.present_laser_pointer)
    val stateLabel = stringResource(if (checked) R.string.present_laser_on else R.string.present_laser_off)
    val containerColor = if (checked) MaterialTheme.colorScheme.secondaryContainer else Color.Transparent
    val iconTint = if (checked) colors.board.laser else MaterialTheme.colorScheme.onSurface
    val border = if (checked) {
        BorderStroke(ChalkmateDimensions.ToggleBorderStroke, colors.board.laser)
    } else {
        null
    }

    Surface(
        shape = RoundedCornerShape(ChalkmateDimensions.PresentHudCornerRadius),
        color = containerColor,
        border = border,
    ) {
        IconToggleButton(
            checked = checked,
            onCheckedChange = { onToggle() },
            colors = IconButtonDefaults.iconToggleButtonColors(
                containerColor = Color.Transparent,
                checkedContainerColor = Color.Transparent,
                contentColor = MaterialTheme.colorScheme.onSurface,
                checkedContentColor = colors.board.laser,
            ),
            modifier = Modifier
                .sizeIn(
                    minWidth = ChalkmateDimensions.TouchTargetMin,
                    minHeight = ChalkmateDimensions.TouchTargetMin,
                )
                .semantics {
                    contentDescription = label
                    stateDescription = stateLabel
                },
        ) {
            Icon(
                imageVector = ChalkmateIcons.LaserPointer,
                contentDescription = null,
                tint = iconTint,
                modifier = Modifier.size(ChalkmateDimensions.IconSize),
            )
        }
    }
}

@Composable
internal fun PresentLoadingCard(onExitClick: () -> Unit, modifier: Modifier = Modifier) {
    val progressStroke = dimensionResource(R.dimen.present_progress_stroke)
    Surface(
        modifier = modifier
            .padding(ChalkmateDimensions.ErrorOuterMargin)
            .widthIn(max = ChalkmateDimensions.ErrorCardMaxWidth)
            .fillMaxWidth()
            .semantics { liveRegion = LiveRegionMode.Polite },
        shape = RoundedCornerShape(ChalkmateDimensions.BarCornerRadius),
        color = MaterialTheme.colorScheme.surface,
        border = BorderStroke(ChalkmateDimensions.ToggleBorderStroke, MaterialTheme.colorScheme.outlineVariant),
    ) {
        Column(
            modifier = Modifier.padding(ChalkmateDimensions.ErrorCardPadding),
            verticalArrangement = Arrangement.spacedBy(ChalkmateDimensions.SheetVerticalPadding),
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(ChalkmateDimensions.ListItemHorizontalPadding),
            ) {
                CircularProgressIndicator(
                    modifier = Modifier.size(ChalkmateDimensions.IconSize),
                    color = MaterialTheme.colorScheme.primary,
                    strokeWidth = progressStroke,
                )
                Text(
                    text = stringResource(R.string.present_loading_message),
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurface,
                )
            }
            OutlinedButton(
                onClick = onExitClick,
                modifier = Modifier.sizeIn(
                    minWidth = ChalkmateDimensions.TouchTargetMin,
                    minHeight = ChalkmateDimensions.TouchTargetMin,
                ),
            ) {
                Text(text = stringResource(R.string.present_action_exit))
            }
        }
    }
}

@Composable
internal fun PresentErrorCard(
    errorKind: PresentErrorKind,
    onRetryClick: () -> Unit,
    onExitClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val copy = errorCopyFor(errorKind)
    Surface(
        modifier = modifier
            .padding(ChalkmateDimensions.ErrorOuterMargin)
            .widthIn(max = ChalkmateDimensions.ErrorCardMaxWidth)
            .fillMaxWidth()
            .semantics { liveRegion = LiveRegionMode.Polite },
        shape = RoundedCornerShape(ChalkmateDimensions.BarCornerRadius),
        color = MaterialTheme.colorScheme.surface,
        border = BorderStroke(ChalkmateDimensions.ToggleBorderStroke, MaterialTheme.colorScheme.error),
    ) {
        Column(
            modifier = Modifier.padding(ChalkmateDimensions.ErrorCardPadding),
            verticalArrangement = Arrangement.spacedBy(ChalkmateDimensions.ErrorCardSpacing),
        ) {
            Text(
                text = stringResource(copy.titleRes),
                style = MaterialTheme.typography.titleMedium,
                color = MaterialTheme.colorScheme.error,
                modifier = Modifier.semantics { heading() },
            )
            Text(
                text = stringResource(copy.messageRes),
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            PresentErrorActions(
                isRetryable = copy.isRetryable,
                onRetryClick = onRetryClick,
                onExitClick = onExitClick,
            )
        }
    }
}

@Composable
private fun PresentErrorActions(isRetryable: Boolean, onRetryClick: () -> Unit, onExitClick: () -> Unit) {
    Row(
        modifier = Modifier.padding(top = ChalkmateDimensions.BarPadding),
        horizontalArrangement = Arrangement.spacedBy(ChalkmateDimensions.BarPadding),
    ) {
        if (isRetryable) {
            Button(
                onClick = onRetryClick,
                modifier = Modifier.sizeIn(
                    minWidth = ChalkmateDimensions.TouchTargetMin,
                    minHeight = ChalkmateDimensions.TouchTargetMin,
                ),
            ) {
                Text(text = stringResource(R.string.present_action_retry))
            }
        }
        OutlinedButton(
            onClick = onExitClick,
            modifier = Modifier.sizeIn(
                minWidth = ChalkmateDimensions.TouchTargetMin,
                minHeight = ChalkmateDimensions.TouchTargetMin,
            ),
        ) {
            Text(text = stringResource(R.string.present_action_exit))
        }
    }
}

private data class PresentErrorCopy(val titleRes: Int, val messageRes: Int, val isRetryable: Boolean)

private fun errorCopyFor(errorKind: PresentErrorKind): PresentErrorCopy = when (errorKind) {
    PresentErrorKind.CORRUPT_BOARD -> PresentErrorCopy(
        titleRes = R.string.present_error_corrupt_title,
        messageRes = R.string.present_error_corrupt_message,
        isRetryable = false,
    )

    PresentErrorKind.MISSING_BOARD -> PresentErrorCopy(
        titleRes = R.string.present_error_missing_title,
        messageRes = R.string.present_error_missing_message,
        isRetryable = false,
    )

    PresentErrorKind.LOAD_FAILED -> PresentErrorCopy(
        titleRes = R.string.present_error_load_title,
        messageRes = R.string.present_error_load_message,
        isRetryable = true,
    )
}
