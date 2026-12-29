package com.chalkmate.feature.board.internal

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.sizeIn
import androidx.compose.foundation.layout.widthIn
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.res.dimensionResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import com.chalkmate.core.designsystem.Arrange
import com.chalkmate.core.designsystem.ChalkmateDimensions
import com.chalkmate.core.designsystem.ChalkmateIcons
import com.chalkmate.core.designsystem.RotateLeft
import com.chalkmate.core.designsystem.RotateReset
import com.chalkmate.core.designsystem.RotateRight
import com.chalkmate.feature.board.R

private const val ARRANGE_DISABLED_ALPHA = 0.38f
private const val ARRANGE_ROTATE_90_BADGE = "90°"
private const val ARRANGE_FLIP_H_BADGE = "↔"
private const val ARRANGE_FLIP_V_BADGE = "↕"

@Suppress("LongParameterList")
@Composable
internal fun LassoArrangeMenuButton(
    enabled: Boolean,
    tint: Color,
    showZOrder: Boolean,
    onBringToFront: () -> Unit,
    onSendToBack: () -> Unit,
    showRotate: Boolean,
    canResetRotation: Boolean,
    onRotateLeft: () -> Unit,
    onRotateRight: () -> Unit,
    onRotate90: () -> Unit,
    onResetRotation: () -> Unit,
    showFlip: Boolean = false,
    canFlip: Boolean = false,
    onFlipHorizontal: () -> Unit = {},
    onFlipVertical: () -> Unit = {},
) {
    var expanded by remember { mutableStateOf(false) }
    LaunchedEffect(enabled, showZOrder, showRotate, showFlip) {
        val hasItems = showZOrder || showRotate || showFlip
        if (!enabled || !hasItems) expanded = false
    }
    Box(contentAlignment = Alignment.Center) {
        IconButton(
            onClick = { expanded = !expanded },
            enabled = enabled,
            modifier = Modifier.sizeIn(
                minWidth = ChalkmateDimensions.TouchTargetMin,
                minHeight = ChalkmateDimensions.TouchTargetMin,
            ),
        ) {
            Icon(
                imageVector = ChalkmateIcons.Arrange,
                contentDescription = stringResource(R.string.board_lasso_arrange),
                tint = tint,
                modifier = Modifier.size(ChalkmateDimensions.IconSize),
            )
        }
        ArrangeActionsDropdownMenu(
            expanded = expanded,
            showZOrder = showZOrder,
            onBringToFront = onBringToFront,
            onSendToBack = onSendToBack,
            showRotate = showRotate,
            canResetRotation = canResetRotation,
            onRotateLeft = onRotateLeft,
            onRotateRight = onRotateRight,
            onRotate90 = onRotate90,
            onResetRotation = onResetRotation,
            showFlip = showFlip,
            canFlip = canFlip,
            onFlipHorizontal = onFlipHorizontal,
            onFlipVertical = onFlipVertical,
            onDismiss = { expanded = false },
        )
    }
}

@Suppress("LongParameterList")
@Composable
private fun ArrangeActionsDropdownMenu(
    expanded: Boolean,
    showZOrder: Boolean,
    onBringToFront: () -> Unit,
    onSendToBack: () -> Unit,
    showRotate: Boolean,
    canResetRotation: Boolean,
    onRotateLeft: () -> Unit,
    onRotateRight: () -> Unit,
    onRotate90: () -> Unit,
    onResetRotation: () -> Unit,
    showFlip: Boolean,
    canFlip: Boolean,
    onFlipHorizontal: () -> Unit,
    onFlipVertical: () -> Unit,
    onDismiss: () -> Unit,
) {
    val minWidth = dimensionResource(R.dimen.board_arrange_menu_min_width)
    DropdownMenu(expanded = expanded, onDismissRequest = onDismiss) {
        Column(modifier = Modifier.widthIn(min = minWidth)) {
            if (showZOrder) {
                ArrangeZOrderMenuRows(
                    onBringToFront = onBringToFront,
                    onSendToBack = onSendToBack,
                    onDismiss = onDismiss,
                )
            }
            if (showZOrder && showRotate) {
                HorizontalDivider(
                    thickness = dimensionResource(R.dimen.board_bar_divider_thickness),
                    color = MaterialTheme.colorScheme.outlineVariant,
                )
            }
            if (showRotate) {
                ArrangeRotationMenuRows(
                    canResetRotation = canResetRotation,
                    onRotateLeft = onRotateLeft,
                    onRotateRight = onRotateRight,
                    onRotate90 = onRotate90,
                    onResetRotation = onResetRotation,
                    onDismiss = onDismiss,
                )
            }
            if (showFlip && (showZOrder || showRotate)) {
                HorizontalDivider(
                    thickness = dimensionResource(R.dimen.board_bar_divider_thickness),
                    color = MaterialTheme.colorScheme.outlineVariant,
                )
            }
            if (showFlip) {
                ArrangeFlipMenuRows(
                    canFlip = canFlip,
                    onFlipHorizontal = onFlipHorizontal,
                    onFlipVertical = onFlipVertical,
                    onDismiss = onDismiss,
                )
            }
        }
    }
}

@Composable
private fun ArrangeFlipMenuRows(
    canFlip: Boolean,
    onFlipHorizontal: () -> Unit,
    onFlipVertical: () -> Unit,
    onDismiss: () -> Unit,
) {
    val disabledReason = if (!canFlip) stringResource(R.string.board_lasso_flip_disabled_reason) else null
    ArrangeBadgeMenuRow(
        badge = ARRANGE_FLIP_H_BADGE,
        label = stringResource(R.string.board_lasso_flip_horizontal),
        enabled = canFlip,
        disabledReason = disabledReason,
        badgeStyle = MaterialTheme.typography.titleMedium,
        onClick = {
            onDismiss()
            onFlipHorizontal()
        },
    )
    ArrangeBadgeMenuRow(
        badge = ARRANGE_FLIP_V_BADGE,
        label = stringResource(R.string.board_lasso_flip_vertical),
        enabled = canFlip,
        disabledReason = disabledReason,
        badgeStyle = MaterialTheme.typography.titleMedium,
        onClick = {
            onDismiss()
            onFlipVertical()
        },
    )
}

@Composable
private fun ArrangeZOrderMenuRows(onBringToFront: () -> Unit, onSendToBack: () -> Unit, onDismiss: () -> Unit) {
    ArrangeMenuRow(
        icon = ChalkmateIcons.BringToFront,
        label = stringResource(R.string.board_lasso_bring_to_front),
        enabled = true,
        onClick = {
            onDismiss()
            onBringToFront()
        },
    )
    ArrangeMenuRow(
        icon = ChalkmateIcons.SendToBack,
        label = stringResource(R.string.board_lasso_send_to_back),
        enabled = true,
        onClick = {
            onDismiss()
            onSendToBack()
        },
    )
}

@Suppress("LongParameterList")
@Composable
private fun ArrangeRotationMenuRows(
    canResetRotation: Boolean,
    onRotateLeft: () -> Unit,
    onRotateRight: () -> Unit,
    onRotate90: () -> Unit,
    onResetRotation: () -> Unit,
    onDismiss: () -> Unit,
) {
    ArrangeMenuRow(
        icon = ChalkmateIcons.RotateLeft,
        label = stringResource(R.string.board_lasso_rotate_left),
        enabled = true,
        onClick = {
            onDismiss()
            onRotateLeft()
        },
    )
    ArrangeMenuRow(
        icon = ChalkmateIcons.RotateRight,
        label = stringResource(R.string.board_lasso_rotate_right),
        enabled = true,
        onClick = {
            onDismiss()
            onRotateRight()
        },
    )
    ArrangeBadgeMenuRow(
        badge = ARRANGE_ROTATE_90_BADGE,
        label = stringResource(R.string.board_lasso_rotate_90),
        enabled = true,
        onClick = {
            onDismiss()
            onRotate90()
        },
    )
    ArrangeMenuRow(
        icon = ChalkmateIcons.RotateReset,
        label = stringResource(R.string.board_lasso_rotate_reset),
        enabled = canResetRotation,
        onClick = {
            onDismiss()
            onResetRotation()
        },
    )
}

@Composable
private fun ArrangeMenuRow(icon: ImageVector, label: String, enabled: Boolean, onClick: () -> Unit) {
    val contentColor = arrangeContentColor(enabled)
    ArrangeRowShell(enabled = enabled, onClick = onClick) {
        Icon(
            imageVector = icon,
            contentDescription = null,
            tint = contentColor,
            modifier = Modifier.size(ChalkmateDimensions.IconSize),
        )
        Text(
            text = label,
            style = MaterialTheme.typography.bodyLarge,
            color = contentColor,
            modifier = Modifier.weight(1f),
        )
    }
}

@Composable
private fun ArrangeBadgeMenuRow(
    badge: String,
    label: String,
    enabled: Boolean,
    disabledReason: String? = null,
    badgeStyle: androidx.compose.ui.text.TextStyle = MaterialTheme.typography.labelSmall,
    onClick: () -> Unit,
) {
    val contentColor = arrangeContentColor(enabled)
    ArrangeRowShell(enabled = enabled, disabledReason = disabledReason, onClick = onClick) {
        Box(
            modifier = Modifier.size(ChalkmateDimensions.IconSize),
            contentAlignment = Alignment.Center,
        ) {
            Text(
                text = badge,
                style = badgeStyle,
                color = contentColor,
                maxLines = 1,
            )
        }
        Text(
            text = label,
            style = MaterialTheme.typography.bodyLarge,
            color = contentColor,
            modifier = Modifier.weight(1f),
        )
    }
}

@Composable
private fun ArrangeRowShell(
    enabled: Boolean,
    disabledReason: String? = null,
    onClick: () -> Unit,
    content: @Composable androidx.compose.foundation.layout.RowScope.() -> Unit,
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .sizeIn(minHeight = ChalkmateDimensions.TouchTargetMin)
            .clickable(enabled = enabled, role = Role.Button, onClick = onClick)
            .semantics { if (!enabled && disabledReason != null) stateDescription = disabledReason }
            .padding(
                horizontal = ChalkmateDimensions.ListItemHorizontalPadding,
                vertical = ChalkmateDimensions.ListItemVerticalPadding,
            ),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(dimensionResource(R.dimen.board_page_list_item_spacing)),
        content = content,
    )
}

@Composable
private fun arrangeContentColor(enabled: Boolean): Color {
    val base = MaterialTheme.colorScheme.onSurface
    return if (enabled) base else base.copy(alpha = ARRANGE_DISABLED_ALPHA)
}
