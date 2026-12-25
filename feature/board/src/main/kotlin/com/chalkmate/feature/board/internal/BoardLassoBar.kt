package com.chalkmate.feature.board.internal

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.sizeIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import com.chalkmate.core.designsystem.ChalkmateDimensions
import com.chalkmate.core.designsystem.ChalkmateIcons
import com.chalkmate.core.designsystem.ChalkmateTheme
import com.chalkmate.core.designsystem.RotateLeft
import com.chalkmate.core.designsystem.RotateReset
import com.chalkmate.core.designsystem.RotateRight
import com.chalkmate.feature.board.R

private const val DISABLED_ACTION_ALPHA = 0.38f
private const val ROTATE_90_LABEL = "90°"

@Suppress("LongParameterList")
@Composable
internal fun LassoSelectionBar(
    selectedCount: Int,
    enabled: Boolean,
    onDuplicate: () -> Unit,
    onDelete: () -> Unit,
    onClear: () -> Unit,
    modifier: Modifier = Modifier,
    showEdit: Boolean = false,
    onEdit: () -> Unit = {},
    showSnapToShape: Boolean = false,
    onSnapToShape: () -> Unit = {},
    showConvertToText: Boolean = false,
    onConvertToText: () -> Unit = {},
    showZOrder: Boolean = false,
    onBringToFront: () -> Unit = {},
    onSendToBack: () -> Unit = {},
    onCopy: () -> Unit = {},
    showRotate: Boolean = false,
    canResetRotation: Boolean = false,
    onRotateLeft: () -> Unit = {},
    onRotateRight: () -> Unit = {},
    onRotate90: () -> Unit = {},
    onResetRotation: () -> Unit = {},
    compactArrangeMenu: Boolean = false,
) {
    Surface(
        modifier = modifier,
        color = ChalkmateTheme.colors.board.toolbarSurface,
        contentColor = MaterialTheme.colorScheme.onSurface,
        shape = RoundedCornerShape(ChalkmateDimensions.PresentHudCornerRadius),
        shadowElevation = ChalkmateDimensions.AnnouncementElevation,
        border = BorderStroke(ChalkmateDimensions.ToggleBorderStroke, MaterialTheme.colorScheme.outlineVariant),
    ) {
        LassoSelectionRow(
            selectedCount, enabled, showEdit, onEdit, showSnapToShape, onSnapToShape,
            showConvertToText, onConvertToText,
            showZOrder, onBringToFront, onSendToBack, onCopy, onDuplicate, onDelete, onClear,
            showRotate, canResetRotation, onRotateLeft, onRotateRight, onRotate90, onResetRotation,
            compactArrangeMenu,
        )
    }
}

@Suppress("LongParameterList")
@Composable
private fun LassoSelectionRow(
    selectedCount: Int,
    enabled: Boolean,
    showEdit: Boolean,
    onEdit: () -> Unit,
    showSnapToShape: Boolean,
    onSnapToShape: () -> Unit,
    showConvertToText: Boolean,
    onConvertToText: () -> Unit,
    showZOrder: Boolean,
    onBringToFront: () -> Unit,
    onSendToBack: () -> Unit,
    onCopy: () -> Unit,
    onDuplicate: () -> Unit,
    onDelete: () -> Unit,
    onClear: () -> Unit,
    showRotate: Boolean,
    canResetRotation: Boolean,
    onRotateLeft: () -> Unit,
    onRotateRight: () -> Unit,
    onRotate90: () -> Unit,
    onResetRotation: () -> Unit,
    compactArrangeMenu: Boolean,
) {
    val onSurface = MaterialTheme.colorScheme.onSurface
    val tint = if (enabled) onSurface else onSurface.copy(alpha = DISABLED_ACTION_ALPHA)
    Row(
        modifier = Modifier
            .horizontalScroll(rememberScrollState())
            .padding(horizontal = ChalkmateDimensions.BarPadding),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(ChalkmateDimensions.BarItemSpacing),
    ) {
        Text(
            text = pluralStringResource(R.plurals.board_lasso_selection_count, selectedCount, selectedCount),
            style = MaterialTheme.typography.labelLarge,
            color = onSurface,
            maxLines = 1,
            modifier = Modifier
                .padding(
                    start = ChalkmateDimensions.AnnouncementHorizontalPadding,
                    end = ChalkmateDimensions.BarItemSpacing,
                )
                .semantics { liveRegion = LiveRegionMode.Polite },
        )
        LassoContextualButtons(
            enabled,
            tint,
            showEdit,
            onEdit,
            showSnapToShape,
            onSnapToShape,
            showConvertToText,
            onConvertToText,
        )
        if (showZOrder && !compactArrangeMenu) LassoZOrderButtons(enabled, tint, onBringToFront, onSendToBack)
        LassoCopyAndDuplicateButtons(enabled, tint, onCopy, onDuplicate)
        LassoArrangeOrRotationControls(
            compactArrangeMenu, enabled, tint, showZOrder, onBringToFront, onSendToBack,
            showRotate, canResetRotation, onRotateLeft, onRotateRight, onRotate90, onResetRotation,
        )
        LassoActionButton(
            icon = ChalkmateIcons.DeletePage,
            contentDescription = stringResource(R.string.board_lasso_delete),
            enabled = enabled,
            tint = if (enabled) MaterialTheme.colorScheme.error else onSurface.copy(alpha = DISABLED_ACTION_ALPHA),
            onClick = onDelete,
        )
        LassoActionButton(ChalkmateIcons.Close, stringResource(R.string.board_lasso_clear), true, onSurface, onClear)
    }
}

@Suppress("LongParameterList")
@Composable
private fun LassoArrangeOrRotationControls(
    compactArrangeMenu: Boolean,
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
) {
    if (compactArrangeMenu && (showZOrder || showRotate)) {
        LassoArrangeMenuButton(
            enabled = enabled, tint = tint, showZOrder = showZOrder,
            onBringToFront = onBringToFront, onSendToBack = onSendToBack,
            showRotate = showRotate, canResetRotation = canResetRotation,
            onRotateLeft = onRotateLeft, onRotateRight = onRotateRight,
            onRotate90 = onRotate90, onResetRotation = onResetRotation,
        )
    } else if (showRotate) {
        LassoRotationButtons(enabled, canResetRotation, tint, onRotateLeft, onRotateRight, onRotate90, onResetRotation)
    }
}

@Suppress("LongParameterList")
@Composable
private fun LassoContextualButtons(
    enabled: Boolean,
    tint: Color,
    showEdit: Boolean,
    onEdit: () -> Unit,
    showSnapToShape: Boolean,
    onSnapToShape: () -> Unit,
    showConvertToText: Boolean,
    onConvertToText: () -> Unit,
) {
    if (showEdit) {
        LassoActionButton(ChalkmateIcons.Edit, stringResource(R.string.board_lasso_edit), enabled, tint, onEdit)
    }
    if (showSnapToShape) {
        LassoActionButton(
            icon = ChalkmateIcons.ShapeSnap,
            contentDescription = stringResource(R.string.board_lasso_snap_to_shape),
            enabled = enabled,
            tint = tint,
            onClick = onSnapToShape,
        )
    }
    if (showConvertToText) {
        LassoActionButton(
            icon = ChalkmateIcons.HandwritingToText,
            contentDescription = stringResource(R.string.board_lasso_convert_to_text),
            enabled = enabled,
            tint = tint,
            onClick = onConvertToText,
        )
    }
}

@Composable
private fun LassoCopyAndDuplicateButtons(enabled: Boolean, tint: Color, onCopy: () -> Unit, onDuplicate: () -> Unit) {
    LassoActionButton(
        icon = ChalkmateIcons.Copy,
        contentDescription = stringResource(R.string.board_lasso_copy),
        enabled = enabled,
        tint = tint,
        onClick = onCopy,
    )
    LassoActionButton(
        icon = ChalkmateIcons.Duplicate,
        contentDescription = stringResource(R.string.board_lasso_duplicate),
        enabled = enabled,
        tint = tint,
        onClick = onDuplicate,
    )
}

@Suppress("LongParameterList")
@Composable
private fun LassoRotationButtons(
    enabled: Boolean,
    canResetRotation: Boolean,
    tint: Color,
    onRotateLeft: () -> Unit,
    onRotateRight: () -> Unit,
    onRotate90: () -> Unit,
    onResetRotation: () -> Unit,
) {
    val onSurface = MaterialTheme.colorScheme.onSurface
    val resetEnabled = enabled && canResetRotation
    val resetTint = if (resetEnabled) onSurface else onSurface.copy(alpha = DISABLED_ACTION_ALPHA)
    val rotate90Desc = stringResource(R.string.board_lasso_rotate_90)
    LassoActionButton(
        ChalkmateIcons.RotateLeft,
        stringResource(R.string.board_lasso_rotate_left),
        enabled,
        tint,
        onRotateLeft,
    )
    LassoActionButton(
        ChalkmateIcons.RotateRight,
        stringResource(R.string.board_lasso_rotate_right),
        enabled,
        tint,
        onRotateRight,
    )
    IconButton(
        onClick = onRotate90,
        enabled = enabled,
        modifier = Modifier
            .sizeIn(minWidth = ChalkmateDimensions.TouchTargetMin, minHeight = ChalkmateDimensions.TouchTargetMin)
            .semantics { contentDescription = rotate90Desc },
    ) {
        Text(
            text = ROTATE_90_LABEL,
            style = MaterialTheme.typography.labelLarge,
            color = tint,
            maxLines = 1,
        )
    }
    LassoActionButton(
        icon = ChalkmateIcons.RotateReset,
        contentDescription = stringResource(R.string.board_lasso_rotate_reset),
        enabled = resetEnabled,
        tint = resetTint,
        onClick = onResetRotation,
    )
}

@Composable
private fun LassoZOrderButtons(enabled: Boolean, tint: Color, onBringToFront: () -> Unit, onSendToBack: () -> Unit) {
    LassoActionButton(
        icon = ChalkmateIcons.BringToFront,
        contentDescription = stringResource(R.string.board_lasso_bring_to_front),
        enabled = enabled,
        tint = tint,
        onClick = onBringToFront,
    )
    LassoActionButton(
        icon = ChalkmateIcons.SendToBack,
        contentDescription = stringResource(R.string.board_lasso_send_to_back),
        enabled = enabled,
        tint = tint,
        onClick = onSendToBack,
    )
}

@Composable
private fun LassoActionButton(
    icon: ImageVector,
    contentDescription: String,
    enabled: Boolean,
    tint: Color,
    onClick: () -> Unit,
) {
    val targetMin = ChalkmateDimensions.TouchTargetMin
    IconButton(
        onClick = onClick,
        enabled = enabled,
        modifier = Modifier.sizeIn(minWidth = targetMin, minHeight = targetMin),
    ) {
        Icon(
            imageVector = icon,
            contentDescription = contentDescription,
            tint = tint,
            modifier = Modifier.size(ChalkmateDimensions.IconSize),
        )
    }
}
