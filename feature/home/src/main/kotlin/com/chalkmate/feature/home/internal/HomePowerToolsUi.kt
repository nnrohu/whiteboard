package com.chalkmate.feature.home.internal

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.sizeIn
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.dimensionResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import com.chalkmate.core.designsystem.ChalkmateIcons
import com.chalkmate.core.domain.api.BoardSortOrder
import com.chalkmate.feature.home.R

internal fun sortOrderLabelRes(order: BoardSortOrder): Int = when (order) {
    BoardSortOrder.RECENTLY_EDITED -> R.string.home_sort_recently_edited
    BoardSortOrder.TITLE_ASC -> R.string.home_sort_title_asc
    BoardSortOrder.MOST_PAGES -> R.string.home_sort_most_pages
}

@Suppress("LongParameterList")
@Composable
internal fun HomeSearchAndSortBar(
    searchQuery: String,
    sortOrder: BoardSortOrder,
    onSearchQueryChanged: (String) -> Unit,
    onClearSearch: () -> Unit,
    onSortOrderSelected: (BoardSortOrder) -> Unit,
    modifier: Modifier = Modifier,
    showTemplatesButton: Boolean = false,
    templatesEnabled: Boolean = true,
    onOpenTemplates: () -> Unit = {},
) {
    val screenPadding = dimensionResource(R.dimen.home_screen_padding)
    val spacing = dimensionResource(R.dimen.home_top_bar_action_spacing)
    val iconSize = dimensionResource(R.dimen.home_icon_size)
    val targetMin = dimensionResource(R.dimen.home_touch_target_min)

    Row(
        modifier = modifier
            .fillMaxWidth()
            .padding(horizontal = screenPadding, vertical = spacing),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(spacing),
    ) {
        OutlinedTextField(
            value = searchQuery,
            onValueChange = onSearchQueryChanged,
            singleLine = true,
            placeholder = { Text(text = stringResource(R.string.home_search_placeholder)) },
            leadingIcon = {
                Icon(
                    imageVector = ChalkmateIcons.Search,
                    contentDescription = null,
                    modifier = Modifier.size(iconSize),
                )
            },
            trailingIcon = if (searchQuery.isNotEmpty()) {
                {
                    IconButton(
                        onClick = onClearSearch,
                        modifier = Modifier.sizeIn(minWidth = targetMin, minHeight = targetMin),
                    ) {
                        Icon(
                            imageVector = ChalkmateIcons.Close,
                            contentDescription = stringResource(R.string.home_search_clear),
                            modifier = Modifier.size(iconSize),
                        )
                    }
                }
            } else {
                null
            },
            modifier = Modifier
                .weight(1f)
                .sizeIn(minHeight = targetMin),
        )
        if (showTemplatesButton) {
            HomeTemplatesIconButton(enabled = templatesEnabled, onClick = onOpenTemplates)
        }
        HomeSortMenuButton(sortOrder = sortOrder, onSortOrderSelected = onSortOrderSelected)
    }
}

@Composable
private fun HomeSortMenuButton(sortOrder: BoardSortOrder, onSortOrderSelected: (BoardSortOrder) -> Unit) {
    val iconSize = dimensionResource(R.dimen.home_icon_size)
    val targetMin = dimensionResource(R.dimen.home_touch_target_min)
    var sortExpanded by remember { mutableStateOf(false) }
    val activeSortLabel = stringResource(sortOrderLabelRes(sortOrder))
    val sortDescription = stringResource(R.string.home_sort_button_description, activeSortLabel)

    Box(contentAlignment = Alignment.Center) {
        IconButton(
            onClick = { sortExpanded = true },
            modifier = Modifier
                .sizeIn(minWidth = targetMin, minHeight = targetMin)
                .semantics { contentDescription = sortDescription },
        ) {
            Icon(
                imageVector = ChalkmateIcons.Sort,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.onSurface,
                modifier = Modifier.size(iconSize),
            )
        }
        DropdownMenu(expanded = sortExpanded, onDismissRequest = { sortExpanded = false }) {
            BoardSortOrder.entries.forEach { order ->
                DropdownMenuItem(
                    text = { Text(text = stringResource(sortOrderLabelRes(order))) },
                    leadingIcon = { RadioButton(selected = order == sortOrder, onClick = null) },
                    onClick = {
                        onSortOrderSelected(order)
                        sortExpanded = false
                    },
                    modifier = Modifier.sizeIn(minHeight = targetMin),
                )
            }
        }
    }
}

@Composable
internal fun HomeEmptySearchState(query: String, onClearSearch: () -> Unit, modifier: Modifier = Modifier) {
    val emptySpacing = dimensionResource(R.dimen.home_empty_spacing)
    val emptyIconSize = dimensionResource(R.dimen.home_empty_icon_size)
    val targetMin = dimensionResource(R.dimen.home_touch_target_min)
    val screenPadding = dimensionResource(R.dimen.home_screen_padding)

    Box(modifier = modifier.padding(screenPadding), contentAlignment = Alignment.Center) {
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(emptySpacing),
        ) {
            Icon(
                imageVector = ChalkmateIcons.Search,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.size(emptyIconSize),
            )
            Text(
                text = if (query.isBlank()) {
                    stringResource(R.string.home_tag_empty_title)
                } else {
                    stringResource(R.string.home_search_empty_title, query.trim())
                },
                style = MaterialTheme.typography.titleMedium,
                color = MaterialTheme.colorScheme.onSurface,
                textAlign = TextAlign.Center,
            )
            FilledTonalButton(
                onClick = onClearSearch,
                modifier = Modifier.sizeIn(minWidth = targetMin, minHeight = targetMin),
            ) {
                Text(
                    text = stringResource(
                        if (query.isBlank()) R.string.home_action_clear_filters else R.string.home_search_clear,
                    ),
                )
            }
        }
    }
}
