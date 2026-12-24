package com.chalkmate.feature.home.internal

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.sizeIn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.dimensionResource
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import com.chalkmate.core.designsystem.ChalkmateIcons
import com.chalkmate.core.domain.api.MAX_TAGS_PER_BOARD
import com.chalkmate.core.domain.api.MAX_TAG_LENGTH
import com.chalkmate.feature.home.R
import com.chalkmate.feature.home.api.ManageTagsDialogState
import com.chalkmate.feature.home.api.ManageTagsErrorKind

private const val MAX_VISIBLE_CARD_TAGS: Int = 2

@Composable
internal fun HomeTagFilterStrip(
    availableTags: List<String>,
    activeTag: String?,
    onSelectTag: (String?) -> Unit,
    modifier: Modifier = Modifier,
) {
    if (availableTags.isEmpty()) return
    val screenPadding = dimensionResource(R.dimen.home_screen_padding)
    val spacing = dimensionResource(R.dimen.home_top_bar_action_spacing)
    val targetMin = dimensionResource(R.dimen.home_touch_target_min)
    val activeKey = activeTag?.trim()?.lowercase()

    LazyRow(
        modifier = modifier.fillMaxWidth(),
        contentPadding = PaddingValues(horizontal = screenPadding),
        horizontalArrangement = Arrangement.spacedBy(spacing),
    ) {
        item(key = "tag_all") {
            FilterChip(
                selected = activeKey.isNullOrEmpty(),
                onClick = { onSelectTag(null) },
                label = { Text(text = stringResource(R.string.home_tag_filter_all), maxLines = 1) },
                modifier = Modifier.sizeIn(minHeight = targetMin),
            )
        }
        items(items = availableTags, key = { "tag_${it.lowercase()}" }) { tag ->
            val selected = activeKey == tag.lowercase()
            FilterChip(
                selected = selected,
                onClick = { onSelectTag(if (selected) null else tag) },
                label = { Text(text = tag, maxLines = 1, overflow = TextOverflow.Ellipsis) },
                modifier = Modifier.sizeIn(minHeight = targetMin),
            )
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun HomeBoardTagChips(tags: List<String>, modifier: Modifier = Modifier) {
    if (tags.isEmpty()) return
    val visibleTags = tags.take(MAX_VISIBLE_CARD_TAGS)
    val overflowCount = (tags.size - visibleTags.size).coerceAtLeast(0)
    val metaSpacing = dimensionResource(R.dimen.home_meta_spacing)
    val cornerRadius = dimensionResource(R.dimen.home_card_corner_radius)
    val chipHorizontalPadding = dimensionResource(R.dimen.home_top_bar_action_spacing)

    FlowRow(
        modifier = modifier,
        horizontalArrangement = Arrangement.spacedBy(metaSpacing),
        verticalArrangement = Arrangement.spacedBy(metaSpacing),
    ) {
        visibleTags.forEach { tag ->
            Surface(
                shape = RoundedCornerShape(cornerRadius),
                color = MaterialTheme.colorScheme.secondaryContainer,
                contentColor = MaterialTheme.colorScheme.onSecondaryContainer,
            ) {
                Text(
                    text = tag,
                    style = MaterialTheme.typography.labelSmall,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.padding(horizontal = chipHorizontalPadding, vertical = metaSpacing),
                )
            }
        }
        if (overflowCount > 0) {
            Text(
                text = stringResource(R.string.home_tag_overflow_count, overflowCount),
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
                modifier = Modifier
                    .align(Alignment.CenterVertically)
                    .padding(horizontal = metaSpacing),
            )
        }
    }
}

@Suppress("LongParameterList")
@Composable
internal fun ManageTagsDialog(
    state: ManageTagsDialogState,
    onDraftChange: (String) -> Unit,
    onToggleTag: (String) -> Unit,
    onAddDraftTag: () -> Unit,
    onSave: () -> Unit,
    onDismiss: () -> Unit,
) {
    val targetMin = dimensionResource(R.dimen.home_touch_target_min)
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(text = stringResource(R.string.home_manage_tags_title)) },
        text = {
            ManageTagsDialogContent(
                state = state,
                onDraftChange = onDraftChange,
                onToggleTag = onToggleTag,
                onAddDraftTag = onAddDraftTag,
            )
        },
        confirmButton = {
            TextButton(
                onClick = onSave,
                enabled = !state.isSaving,
                modifier = Modifier.sizeIn(minWidth = targetMin, minHeight = targetMin),
            ) { Text(text = stringResource(R.string.home_action_save)) }
        },
        dismissButton = {
            TextButton(
                onClick = onDismiss,
                modifier = Modifier.sizeIn(minWidth = targetMin, minHeight = targetMin),
            ) { Text(text = stringResource(R.string.home_action_cancel)) }
        },
    )
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun ManageTagsDialogContent(
    state: ManageTagsDialogState,
    onDraftChange: (String) -> Unit,
    onToggleTag: (String) -> Unit,
    onAddDraftTag: () -> Unit,
) {
    val spacing = dimensionResource(R.dimen.home_dialog_spacing)
    val metaSpacing = dimensionResource(R.dimen.home_meta_spacing)
    val targetMin = dimensionResource(R.dimen.home_touch_target_min)
    val iconSize = dimensionResource(R.dimen.home_icon_size)
    val selectedKeys = state.selectedTags.mapTo(HashSet()) { it.lowercase() }
    val allTags = (state.availableTags + state.selectedTags)
        .distinctBy { it.lowercase() }
        .sortedBy { it.lowercase() }

    Column(verticalArrangement = Arrangement.spacedBy(spacing)) {
        if (allTags.isNotEmpty()) {
            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(metaSpacing),
                verticalArrangement = Arrangement.spacedBy(metaSpacing),
            ) {
                allTags.forEach { tag ->
                    FilterChip(
                        selected = tag.lowercase() in selectedKeys,
                        onClick = { onToggleTag(tag) },
                        label = { Text(text = tag, maxLines = 1, overflow = TextOverflow.Ellipsis) },
                        modifier = Modifier.sizeIn(minHeight = targetMin),
                    )
                }
            }
        }
        ManageTagsAddField(state, targetMin, iconSize, metaSpacing, onDraftChange, onAddDraftTag)
        state.errorKind?.let { kind ->
            Text(
                text = tagErrorText(kind),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.error,
            )
        }
    }
}

@Suppress("LongParameterList")
@Composable
private fun ManageTagsAddField(
    state: ManageTagsDialogState,
    targetMin: androidx.compose.ui.unit.Dp,
    iconSize: androidx.compose.ui.unit.Dp,
    metaSpacing: androidx.compose.ui.unit.Dp,
    onDraftChange: (String) -> Unit,
    onAddDraftTag: () -> Unit,
) {
    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(metaSpacing)) {
        OutlinedTextField(
            value = state.draftTag,
            onValueChange = onDraftChange,
            singleLine = true,
            label = { Text(text = stringResource(R.string.home_manage_tags_add_label)) },
            supportingText = {
                Text(
                    text = stringResource(
                        R.string.home_manage_tags_counter,
                        state.selectedTags.size,
                        MAX_TAGS_PER_BOARD,
                        state.draftTag.length,
                        MAX_TAG_LENGTH,
                    ),
                )
            },
            modifier = Modifier.weight(1f),
        )
        IconButton(onClick = onAddDraftTag, modifier = Modifier.sizeIn(minWidth = targetMin, minHeight = targetMin)) {
            Icon(
                imageVector = ChalkmateIcons.Add,
                contentDescription = stringResource(R.string.home_manage_tags_add_action),
                modifier = Modifier.size(iconSize),
            )
        }
    }
}

@Composable
private fun tagErrorText(kind: ManageTagsErrorKind): String = when (kind) {
    ManageTagsErrorKind.BLANK_OR_INVALID -> stringResource(R.string.home_manage_tags_error_invalid)

    ManageTagsErrorKind.MAX_TAGS_REACHED ->
        pluralStringResource(R.plurals.home_manage_tags_error_max, MAX_TAGS_PER_BOARD, MAX_TAGS_PER_BOARD)

    ManageTagsErrorKind.TOO_LONG ->
        pluralStringResource(R.plurals.home_manage_tags_error_length, MAX_TAG_LENGTH, MAX_TAG_LENGTH)
}
