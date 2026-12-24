package com.chalkmate.feature.home.internal

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.sizeIn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.res.dimensionResource
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.CustomAccessibilityAction
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.customActions
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextOverflow
import com.chalkmate.core.designsystem.ChalkmateIcons
import com.chalkmate.feature.home.R
import com.chalkmate.feature.home.api.HomeBoardItem

@Suppress("LongParameterList")
@Composable
internal fun HomeBoardItemCard(
    item: HomeBoardItem,
    shouldRestoreFocus: Boolean,
    onFocusRestored: () -> Unit,
    onClick: () -> Unit,
    onPresentClick: () -> Unit,
    onShareClick: () -> Unit,
    onDuplicateClick: () -> Unit,
    onRenameClick: () -> Unit,
    onDeleteClick: () -> Unit,
    modifier: Modifier = Modifier,
    thumbnailPngBytes: ByteArray? = null,
    stackedLayout: Boolean = false,
    onThumbnailVisible: () -> Unit = {},
    onManageTagsClick: () -> Unit = {},
) {
    val cornerRadius = dimensionResource(R.dimen.home_card_corner_radius)
    val borderStroke = dimensionResource(R.dimen.home_card_border_stroke)
    val cardPadding = dimensionResource(R.dimen.home_card_padding)
    val metaSpacing = dimensionResource(R.dimen.home_meta_spacing)
    val focusRequester = remember { FocusRequester() }
    LaunchedEffect(item.id) { onThumbnailVisible() }
    LaunchedEffect(shouldRestoreFocus) {
        if (shouldRestoreFocus) {
            focusRequester.requestFocus()
            onFocusRestored()
        }
    }

    Surface(
        modifier = modifier.fillMaxWidth(),
        shape = RoundedCornerShape(cornerRadius),
        color = MaterialTheme.colorScheme.surface,
        border = BorderStroke(borderStroke, MaterialTheme.colorScheme.outlineVariant),
    ) {
        Column(modifier = Modifier.fillMaxWidth()) {
            if (stackedLayout) {
                BoardThumbnailPreview(
                    pngBytes = thumbnailPngBytes,
                    fillWidth = true,
                    modifier = Modifier
                        .padding(start = metaSpacing, end = metaSpacing, top = metaSpacing)
                        .clickable(onClick = onClick),
                )
            }
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(start = cardPadding, top = metaSpacing, bottom = metaSpacing, end = metaSpacing),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                BoardItemSummaryBody(
                    item, thumbnailPngBytes.takeUnless { stackedLayout }, !stackedLayout, focusRequester,
                    onClick, onPresentClick, onShareClick, onDuplicateClick, onManageTagsClick,
                    onRenameClick, onDeleteClick, Modifier.weight(1f),
                )
                BoardItemOverflowMenu(
                    onPresentClick,
                    onShareClick,
                    onDuplicateClick,
                    onManageTagsClick,
                    onRenameClick,
                    onDeleteClick,
                )
            }
        }
    }
}

@Suppress("LongParameterList")
@Composable
private fun BoardItemSummaryBody(
    item: HomeBoardItem,
    thumbnailPngBytes: ByteArray?,
    showInlineThumbnail: Boolean,
    focusRequester: FocusRequester,
    onClick: () -> Unit,
    onPresentClick: () -> Unit,
    onShareClick: () -> Unit,
    onDuplicateClick: () -> Unit,
    onManageTagsClick: () -> Unit,
    onRenameClick: () -> Unit,
    onDeleteClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val cardPadding = dimensionResource(R.dimen.home_card_padding)
    val metaSpacing = dimensionResource(R.dimen.home_meta_spacing)
    val itemSpacing = dimensionResource(R.dimen.home_item_spacing)
    val targetMin = dimensionResource(R.dimen.home_touch_target_min)
    val pageCountLabel = pluralStringResource(R.plurals.home_page_count, item.pageCount, item.pageCount)
    val editedLabel = editedDisplayLabel(item)
    val spokenDescription = stringResource(
        R.string.home_board_item_description,
        item.title,
        pageCountLabel,
        editedSpokenLabel(item),
    )
    val customActionsList = boardItemCustomActions(
        onPresentClick,
        onShareClick,
        onDuplicateClick,
        onManageTagsClick,
        onRenameClick,
        onDeleteClick,
    )

    Row(
        modifier = modifier
            .sizeIn(minHeight = targetMin)
            .focusRequester(focusRequester)
            .clickable(onClick = onClick)
            .padding(vertical = cardPadding - metaSpacing)
            .semantics(mergeDescendants = true) {
                contentDescription = spokenDescription
                customActions = customActionsList
            },
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(itemSpacing),
    ) {
        if (showInlineThumbnail) {
            BoardThumbnailPreview(pngBytes = thumbnailPngBytes)
        }
        Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(metaSpacing)) {
            Text(
                text = item.title,
                style = MaterialTheme.typography.titleMedium,
                color = MaterialTheme.colorScheme.onSurface,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
            )
            Text(
                pageCountLabel,
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            Text(
                editedLabel,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            HomeBoardTagChips(tags = item.tags)
        }
    }
}

@Suppress("LongParameterList")
@Composable
private fun boardItemCustomActions(
    onPresentClick: () -> Unit,
    onShareClick: () -> Unit,
    onDuplicateClick: () -> Unit,
    onManageTagsClick: () -> Unit,
    onRenameClick: () -> Unit,
    onDeleteClick: () -> Unit,
): List<CustomAccessibilityAction> = listOf(
    CustomAccessibilityAction(stringResource(R.string.home_action_present)) {
        onPresentClick()
        true
    },
    CustomAccessibilityAction(stringResource(R.string.home_action_share_pdf)) {
        onShareClick()
        true
    },
    CustomAccessibilityAction(stringResource(R.string.home_action_duplicate)) {
        onDuplicateClick()
        true
    },
    CustomAccessibilityAction(stringResource(R.string.home_action_manage_tags)) {
        onManageTagsClick()
        true
    },
    CustomAccessibilityAction(stringResource(R.string.home_action_rename)) {
        onRenameClick()
        true
    },
    CustomAccessibilityAction(stringResource(R.string.home_action_delete)) {
        onDeleteClick()
        true
    },
)

@Suppress("LongParameterList")
@Composable
private fun BoardItemOverflowMenu(
    onPresentClick: () -> Unit,
    onShareClick: () -> Unit,
    onDuplicateClick: () -> Unit,
    onManageTagsClick: () -> Unit,
    onRenameClick: () -> Unit,
    onDeleteClick: () -> Unit,
) {
    val targetMin = dimensionResource(R.dimen.home_touch_target_min)
    val iconSize = dimensionResource(R.dimen.home_icon_size)
    var menuExpanded by remember { mutableStateOf(false) }
    val runAndDismiss: (() -> Unit) -> () -> Unit = { action ->
        {
            menuExpanded = false
            action()
        }
    }

    Box {
        IconButton(
            onClick = { menuExpanded = true },
            modifier = Modifier.sizeIn(minWidth = targetMin, minHeight = targetMin),
        ) {
            Icon(
                imageVector = ChalkmateIcons.MoreOptions,
                contentDescription = stringResource(R.string.home_action_more_options),
                tint = MaterialTheme.colorScheme.onSurface,
                modifier = Modifier.size(iconSize),
            )
        }
        DropdownMenu(
            expanded = menuExpanded,
            onDismissRequest = { menuExpanded = false },
        ) {
            BoardOverflowMenuItem(
                label = stringResource(R.string.home_action_present),
                icon = ChalkmateIcons.Present,
                onClick = runAndDismiss(onPresentClick),
            )
            BoardOverflowMenuItem(
                label = stringResource(R.string.home_action_share_pdf),
                icon = ChalkmateIcons.Share,
                onClick = runAndDismiss(onShareClick),
            )
            BoardOverflowMenuItem(
                label = stringResource(R.string.home_action_duplicate),
                icon = ChalkmateIcons.Duplicate,
                onClick = runAndDismiss(onDuplicateClick),
            )
            BoardOverflowMenuItem(
                label = stringResource(R.string.home_action_manage_tags),
                icon = ChalkmateIcons.Tag,
                onClick = runAndDismiss(onManageTagsClick),
            )
            BoardOverflowMenuItem(
                label = stringResource(R.string.home_action_rename),
                onClick = runAndDismiss(onRenameClick),
            )
            BoardOverflowMenuItem(
                label = stringResource(R.string.home_action_delete),
                isDestructive = true,
                onClick = runAndDismiss(onDeleteClick),
            )
        }
    }
}

@Composable
private fun BoardOverflowMenuItem(
    label: String,
    onClick: () -> Unit,
    icon: ImageVector? = null,
    isDestructive: Boolean = false,
) {
    val targetMin = dimensionResource(R.dimen.home_touch_target_min)
    val iconSize = dimensionResource(R.dimen.home_icon_size)
    val textColor = if (isDestructive) MaterialTheme.colorScheme.error else Color.Unspecified
    DropdownMenuItem(
        text = { Text(text = label, color = textColor) },
        leadingIcon = icon?.let { vector ->
            {
                Icon(
                    imageVector = vector,
                    contentDescription = null,
                    modifier = Modifier.size(iconSize),
                )
            }
        },
        onClick = onClick,
        modifier = Modifier.sizeIn(minHeight = targetMin),
    )
}

@Composable
private fun editedDisplayLabel(item: HomeBoardItem): String = if (item.editedToday) {
    stringResource(R.string.home_edited_today, item.editedWhen)
} else {
    stringResource(R.string.home_edited_date, item.editedWhen)
}

@Composable
private fun editedSpokenLabel(item: HomeBoardItem): String = if (item.editedToday) {
    stringResource(R.string.home_edited_today_spoken, item.editedWhen)
} else {
    stringResource(R.string.home_edited_date_spoken, item.editedWhen)
}
