package com.chalkmate.feature.board.internal

import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.sizeIn
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import com.chalkmate.core.designsystem.ChalkmateDimensions
import com.chalkmate.core.designsystem.ChalkmateIcons
import com.chalkmate.core.model.Element
import com.chalkmate.core.model.Page
import com.chalkmate.feature.board.R

@Composable
internal fun PageSearchField(query: String, onQueryChange: (String) -> Unit, onClear: () -> Unit) {
    OutlinedTextField(
        value = query,
        onValueChange = onQueryChange,
        singleLine = true,
        label = { Text(text = stringResource(R.string.board_page_search_label)) },
        trailingIcon = if (query.isNotEmpty()) {
            {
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
            }
        } else {
            null
        },
        modifier = Modifier
            .fillMaxWidth()
            .padding(
                horizontal = ChalkmateDimensions.ListItemHorizontalPadding,
                vertical = ChalkmateDimensions.BarItemSpacing,
            ),
    )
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
