package com.chalkmate.feature.board.internal

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.sizeIn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.res.stringResource
import com.chalkmate.core.designsystem.ChalkmateDimensions
import com.chalkmate.core.designsystem.ChalkmateIcons
import com.chalkmate.core.model.Element
import com.chalkmate.core.model.Page
import com.chalkmate.feature.board.R

/**
 * Calm search trigger that expands to a focused `OutlinedTextField` only on user tap (`S22-06`,
 * `S22-07b`), preventing `ModalBottomSheet` from auto-focusing an `EditText` on open or after a
 * child dialog dismisses.
 */
@Composable
internal fun PageSearchField(
    query: String,
    expanded: Boolean,
    onExpand: () -> Unit,
    onQueryChange: (String) -> Unit,
    onClear: () -> Unit,
) {
    val fieldPadding = Modifier
        .fillMaxWidth()
        .padding(
            horizontal = ChalkmateDimensions.ListItemHorizontalPadding,
            vertical = ChalkmateDimensions.BarItemSpacing,
        )
    if (!expanded && query.isEmpty()) {
        PageSearchTrigger(onClick = onExpand, modifier = fieldPadding)
    } else {
        val focusRequester = remember { FocusRequester() }
        LaunchedEffect(Unit) { focusRequester.requestFocus() }
        OutlinedTextField(
            value = query,
            onValueChange = onQueryChange,
            singleLine = true,
            label = { Text(text = stringResource(R.string.board_page_search_label)) },
            leadingIcon = {
                Icon(
                    imageVector = ChalkmateIcons.Search,
                    contentDescription = null,
                    modifier = Modifier.size(ChalkmateDimensions.IconSize),
                )
            },
            trailingIcon = {
                IconButton(
                    onClick = onClear,
                    modifier = Modifier.sizeIn(
                        minWidth = ChalkmateDimensions.TouchTargetMin,
                        minHeight = ChalkmateDimensions.TouchTargetMin,
                    ),
                ) {
                    Icon(
                        imageVector = ChalkmateIcons.Close,
                        contentDescription = stringResource(R.string.board_page_search_clear),
                    )
                }
            },
            modifier = fieldPadding.focusRequester(focusRequester),
        )
    }
}

@Composable
private fun PageSearchTrigger(onClick: () -> Unit, modifier: Modifier = Modifier) {
    Surface(
        onClick = onClick,
        modifier = modifier.sizeIn(minHeight = ChalkmateDimensions.TouchTargetMin),
        shape = RoundedCornerShape(ChalkmateDimensions.PopupCornerRadius),
        color = MaterialTheme.colorScheme.surface,
        border = BorderStroke(ChalkmateDimensions.ToggleBorderStroke, MaterialTheme.colorScheme.outline),
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = ChalkmateDimensions.ListItemHorizontalPadding),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(ChalkmateDimensions.BarPadding),
        ) {
            Icon(
                imageVector = ChalkmateIcons.Search,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.size(ChalkmateDimensions.IconSize),
            )
            Text(
                text = stringResource(R.string.board_page_search_label),
                style = MaterialTheme.typography.bodyLarge,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }
}

@Composable
internal fun PageSearchEmptyState(query: String) {
    Text(
        text = stringResource(R.string.board_page_search_empty, query.trim()),
        style = MaterialTheme.typography.bodyMedium,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
        modifier = Modifier.padding(
            horizontal = ChalkmateDimensions.ListItemHorizontalPadding,
            vertical = ChalkmateDimensions.SheetVerticalPadding,
        ),
    )
}

/** Filters pages by 1-based page number, title, or on-page text/equation content (`S22-06`). */
internal fun filterPagesForQuery(pages: List<Page>, rawQuery: String): List<IndexedValue<Page>> {
    val query = rawQuery.trim().lowercase()
    if (query.isEmpty()) return pages.withIndex().toList()
    return pages.withIndex().filter { (index, page) ->
        val pageLabel = "page ${index + 1}"
        pageLabel.contains(query) ||
            (index + 1).toString() == query ||
            page.title.orEmpty().lowercase().contains(query) ||
            page.elements.any { element ->
                when (element) {
                    is Element.Text -> element.text.lowercase().contains(query)
                    is Element.Equation -> element.latex.lowercase().contains(query)
                    else -> false
                }
            }
    }
}
