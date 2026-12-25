package com.chalkmate.feature.board.internal

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.sizeIn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.style.TextAlign
import com.chalkmate.core.designsystem.Autopilot
import com.chalkmate.core.designsystem.ChalkmateDimensions
import com.chalkmate.core.designsystem.ChalkmateIcons
import com.chalkmate.feature.board.R

private const val DISABLED_ICON_ALPHA = 0.38f

@Composable
internal fun PageBarIconButton(
    icon: ImageVector,
    contentDescription: String,
    enabled: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val onSurface = MaterialTheme.colorScheme.onSurface
    IconButton(
        onClick = onClick,
        enabled = enabled,
        modifier = modifier.sizeIn(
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
internal fun PastePageBarButton(enabled: Boolean, onClick: () -> Unit) {
    PageBarIconButton(
        icon = ChalkmateIcons.Paste,
        contentDescription = stringResource(R.string.board_action_paste),
        enabled = enabled,
        onClick = onClick,
    )
}

@Composable
internal fun PageBarUtilityButtons(
    onAutopilotClick: () -> Unit = {},
    onPresentClick: () -> Unit,
    onShareClick: () -> Unit,
    onSettingsClick: () -> Unit,
) {
    PageBarIconButton(
        icon = ChalkmateIcons.Autopilot,
        contentDescription = stringResource(R.string.board_action_autopilot),
        enabled = true,
        onClick = onAutopilotClick,
    )
    PageBarIconButton(
        icon = ChalkmateIcons.Present,
        contentDescription = stringResource(R.string.board_action_present),
        enabled = true,
        onClick = onPresentClick,
    )
    PageBarIconButton(
        icon = ChalkmateIcons.Share,
        contentDescription = stringResource(R.string.board_action_share_pdf),
        enabled = true,
        onClick = onShareClick,
    )
    PageBarIconButton(
        icon = ChalkmateIcons.Settings,
        contentDescription = stringResource(R.string.board_action_settings),
        enabled = true,
        onClick = onSettingsClick,
    )
}

@Composable
internal fun PageCounterButton(
    pageNumber: Int,
    pageCount: Int,
    enabled: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val targetMin = ChalkmateDimensions.TouchTargetMin
    val onSurface = MaterialTheme.colorScheme.onSurface
    val jumpActionLabel = stringResource(R.string.board_page_jump_action)
    Box(
        modifier = modifier
            .sizeIn(minWidth = targetMin, minHeight = targetMin)
            .clip(RoundedCornerShape(ChalkmateDimensions.BarCornerRadius))
            .clickable(enabled = enabled, role = Role.Button, onClickLabel = jumpActionLabel, onClick = onClick)
            .padding(horizontal = ChalkmateDimensions.BarItemSpacing),
        contentAlignment = Alignment.Center,
    ) {
        Text(
            text = stringResource(R.string.board_page_counter, pageNumber, pageCount),
            color = if (enabled) onSurface else onSurface.copy(alpha = DISABLED_ICON_ALPHA),
            style = MaterialTheme.typography.labelLarge,
            textAlign = TextAlign.Center,
            softWrap = true,
        )
    }
}
