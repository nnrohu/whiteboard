package com.chalkmate.feature.autopilot.internal

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.sizeIn
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.Checkbox
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import com.chalkmate.core.designsystem.ChalkmateDimensions
import com.chalkmate.feature.autopilot.R
import com.chalkmate.feature.autopilot.api.AutopilotDraftItem
import com.chalkmate.feature.autopilot.api.AutopilotDraftKind
import com.chalkmate.feature.autopilot.api.AutopilotPreviewGroup
import com.chalkmate.feature.autopilot.api.groupDraftItems

@Suppress("LongParameterList")
@Composable
internal fun PreviewSection(
    items: List<AutopilotDraftItem>,
    selectedIds: Set<String>,
    summary: String?,
    showActions: Boolean,
    canAccept: Boolean,
    canRegenerate: Boolean,
    onToggleItem: (String) -> Unit,
    onDiscardClick: () -> Unit,
    onRegenerateClick: () -> Unit,
    onAcceptAndApplyClick: () -> Unit,
) {
    val selectedCount = items.count { it.toolCallId in selectedIds }
    val selectedCreatedPages = items
        .filter { it.createsTempPageId != null && it.toolCallId in selectedIds }
        .mapNotNullTo(mutableSetOf()) { it.createsTempPageId }
    val groups = groupDraftItems(items)

    Column(
        modifier = Modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(ChalkmateDimensions.ErrorCardSpacing),
    ) {
        Text(
            text = if (selectedCount == items.size) {
                stringResource(R.string.autopilot_preview_section, items.size)
            } else {
                pluralStringResource(
                    R.plurals.autopilot_preview_section_subset,
                    selectedCount,
                    selectedCount,
                    items.size,
                )
            },
            style = MaterialTheme.typography.titleSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.semantics { heading() },
        )
        Text(
            text = summary ?: stringResource(R.string.autopilot_preview_note),
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        groups.forEach { group ->
            PreviewGroupCard(
                group = group,
                selectedIds = selectedIds,
                selectedCreatedPages = selectedCreatedPages,
                showSelection = showActions,
                onToggleItem = onToggleItem,
            )
        }
        if (showActions) {
            PreviewActionsRow(
                canAccept = canAccept,
                canRegenerate = canRegenerate,
                onDiscardClick = onDiscardClick,
                onRegenerateClick = onRegenerateClick,
                onAcceptAndApplyClick = onAcceptAndApplyClick,
            )
        }
    }
}

@Composable
private fun PreviewActionsRow(
    canAccept: Boolean,
    canRegenerate: Boolean,
    onDiscardClick: () -> Unit,
    onRegenerateClick: () -> Unit,
    onAcceptAndApplyClick: () -> Unit,
) {
    Column(
        modifier = Modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(ChalkmateDimensions.BarItemSpacing),
    ) {
        Button(
            onClick = onAcceptAndApplyClick,
            enabled = canAccept,
            modifier = Modifier
                .fillMaxWidth()
                .sizeIn(minHeight = ChalkmateDimensions.TouchTargetMin),
        ) {
            Text(text = stringResource(R.string.autopilot_action_accept))
        }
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
            OutlinedButton(
                onClick = onRegenerateClick,
                enabled = canRegenerate,
                modifier = Modifier
                    .weight(1f)
                    .sizeIn(minHeight = ChalkmateDimensions.TouchTargetMin),
            ) {
                Text(text = stringResource(R.string.autopilot_action_regenerate))
            }
        }
    }
}

@Composable
private fun PreviewGroupCard(
    group: AutopilotPreviewGroup,
    selectedIds: Set<String>,
    selectedCreatedPages: Set<String>,
    showSelection: Boolean,
    onToggleItem: (String) -> Unit,
) {
    val header = when {
        group.isNewPage && group.label != null -> stringResource(R.string.autopilot_group_new_page, group.label)
        group.label != null -> stringResource(R.string.autopilot_group_other_page, group.label)
        else -> stringResource(R.string.autopilot_group_current_page)
    }
    Column(
        modifier = Modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(ChalkmateDimensions.BarItemSpacing),
    ) {
        Text(
            text = header,
            style = MaterialTheme.typography.labelLarge,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.semantics { heading() },
        )
        Surface(
            modifier = Modifier.fillMaxWidth(),
            shape = RoundedCornerShape(ChalkmateDimensions.BarCornerRadius),
            color = MaterialTheme.colorScheme.surface,
        ) {
            Column {
                group.items.forEachIndexed { index, item ->
                    if (index > 0) {
                        HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                    }
                    val parentActive = item.dependsOnTempPageId == null ||
                        item.dependsOnTempPageId in selectedCreatedPages
                    PreviewRow(
                        item = item,
                        checked = item.toolCallId in selectedIds,
                        enabled = showSelection && parentActive,
                        showCheckbox = showSelection,
                        onToggle = { onToggleItem(item.toolCallId) },
                    )
                }
            }
        }
    }
}

@Composable
private fun PreviewRow(
    item: AutopilotDraftItem,
    checked: Boolean,
    enabled: Boolean,
    showCheckbox: Boolean,
    onToggle: () -> Unit,
) {
    val rowModifier = if (showCheckbox) {
        Modifier
            .fillMaxWidth()
            .sizeIn(minHeight = ChalkmateDimensions.TouchTargetMin)
            .toggleable(
                value = checked,
                enabled = enabled,
                role = Role.Checkbox,
                onValueChange = { onToggle() },
            )
    } else {
        Modifier.fillMaxWidth()
    }
    Row(
        modifier = rowModifier.padding(
            horizontal = ChalkmateDimensions.ListItemHorizontalPadding,
            vertical = ChalkmateDimensions.ListItemVerticalPadding,
        ),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(ChalkmateDimensions.BarItemSpacing),
    ) {
        if (showCheckbox) {
            Checkbox(
                checked = checked,
                onCheckedChange = null,
                enabled = enabled,
            )
        }
        PreviewRowText(
            item = item,
            checked = checked,
            enabled = enabled,
            showCheckbox = showCheckbox,
            modifier = Modifier.weight(1f),
        )
    }
}

@Composable
private fun PreviewRowText(
    item: AutopilotDraftItem,
    checked: Boolean,
    enabled: Boolean,
    showCheckbox: Boolean,
    modifier: Modifier = Modifier,
) {
    Column(
        modifier = modifier,
        verticalArrangement = Arrangement.spacedBy(ChalkmateDimensions.BarItemSpacing),
    ) {
        Text(
            text = stringResource(item.kind.labelRes()),
            style = MaterialTheme.typography.labelLarge,
            color = if (enabled || !showCheckbox) {
                MaterialTheme.colorScheme.primary
            } else {
                MaterialTheme.colorScheme.onSurfaceVariant
            },
        )
        Text(
            text = item.detail,
            style = MaterialTheme.typography.bodyMedium,
            color = if (checked || !showCheckbox) {
                MaterialTheme.colorScheme.onSurface
            } else {
                MaterialTheme.colorScheme.onSurfaceVariant
            },
        )
        if (showCheckbox && !enabled && item.dependsOnTempPageId != null) {
            Text(
                text = stringResource(R.string.autopilot_item_requires_new_page),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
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
