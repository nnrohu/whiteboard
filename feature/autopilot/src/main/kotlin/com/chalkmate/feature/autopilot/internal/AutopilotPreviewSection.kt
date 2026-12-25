package com.chalkmate.feature.autopilot.internal

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.sizeIn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import com.chalkmate.core.designsystem.ChalkmateDimensions
import com.chalkmate.feature.autopilot.R
import com.chalkmate.feature.autopilot.api.AutopilotDraftItem
import com.chalkmate.feature.autopilot.api.AutopilotDraftKind

@Composable
internal fun PreviewSection(
    items: List<AutopilotDraftItem>,
    summary: String?,
    showActions: Boolean,
    onDiscardClick: () -> Unit,
    onAcceptAndApplyClick: () -> Unit,
) {
    Column(
        modifier = Modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(ChalkmateDimensions.ErrorCardSpacing),
    ) {
        Text(
            text = stringResource(R.string.autopilot_preview_section, items.size),
            style = MaterialTheme.typography.titleSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.semantics { heading() },
        )
        Text(
            text = summary ?: stringResource(R.string.autopilot_preview_note),
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        Surface(
            modifier = Modifier.fillMaxWidth(),
            shape = RoundedCornerShape(ChalkmateDimensions.BarCornerRadius),
            color = MaterialTheme.colorScheme.surface,
        ) {
            Column {
                items.forEachIndexed { index, item ->
                    if (index > 0) {
                        HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                    }
                    PreviewRow(item = item)
                }
            }
        }
        if (showActions) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(ChalkmateDimensions.ListItemVerticalPadding),
            ) {
                OutlinedButton(
                    onClick = onDiscardClick,
                    modifier = Modifier
                        .weight(1f)
                        .sizeIn(minHeight = ChalkmateDimensions.TouchTargetMin),
                ) {
                    Text(text = stringResource(R.string.autopilot_action_discard))
                }
                Button(
                    onClick = onAcceptAndApplyClick,
                    modifier = Modifier
                        .weight(1f)
                        .sizeIn(minHeight = ChalkmateDimensions.TouchTargetMin),
                ) {
                    Text(text = stringResource(R.string.autopilot_action_accept))
                }
            }
        }
    }
}

@Composable
private fun PreviewRow(item: AutopilotDraftItem) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(
                horizontal = ChalkmateDimensions.ListItemHorizontalPadding,
                vertical = ChalkmateDimensions.ListItemVerticalPadding,
            ),
        verticalArrangement = Arrangement.spacedBy(ChalkmateDimensions.BarItemSpacing),
    ) {
        Text(
            text = stringResource(item.kind.labelRes()),
            style = MaterialTheme.typography.labelLarge,
            color = MaterialTheme.colorScheme.primary,
        )
        Text(
            text = item.detail,
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurface,
        )
    }
}

private fun AutopilotDraftKind.labelRes(): Int = when (this) {
    AutopilotDraftKind.CREATE_PAGE -> R.string.autopilot_kind_create_page
    AutopilotDraftKind.SET_BACKGROUND -> R.string.autopilot_kind_set_background
    AutopilotDraftKind.SET_TITLE -> R.string.autopilot_kind_set_title
    AutopilotDraftKind.ADD_TEXT -> R.string.autopilot_kind_add_text
    AutopilotDraftKind.ADD_SHAPE -> R.string.autopilot_kind_add_shape
    AutopilotDraftKind.ADD_EQUATION -> R.string.autopilot_kind_add_equation
}
