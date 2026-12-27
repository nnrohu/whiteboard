package com.chalkmate.feature.board.internal

import androidx.annotation.StringRes
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.sizeIn
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.RadioButton
import androidx.compose.material3.SheetValue
import androidx.compose.material3.Text
import androidx.compose.material3.rememberBottomSheetState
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
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import com.chalkmate.core.designsystem.ChalkmateDimensions
import com.chalkmate.core.designsystem.ChalkmateIcons
import com.chalkmate.core.model.Page
import com.chalkmate.core.model.PageBackground
import com.chalkmate.core.model.PageId
import com.chalkmate.feature.board.R

private const val DISABLED_CONTROL_ALPHA = 0.38f

internal fun pageBackgroundIcon(background: PageBackground): ImageVector = when (background) {
    PageBackground.PLAIN -> ChalkmateIcons.BackgroundPlain
    PageBackground.RULED -> ChalkmateIcons.BackgroundRuled
    PageBackground.GRID -> ChalkmateIcons.BackgroundGrid
    PageBackground.DOTS -> ChalkmateIcons.BackgroundDots
}

@StringRes
internal fun pageBackgroundLabelResId(background: PageBackground): Int = when (background) {
    PageBackground.PLAIN -> R.string.board_page_background_plain
    PageBackground.RULED -> R.string.board_page_background_ruled
    PageBackground.GRID -> R.string.board_page_background_grid
    PageBackground.DOTS -> R.string.board_page_background_dots
}

@Composable
internal fun PageBackgroundButton(
    currentBackground: PageBackground,
    enabled: Boolean,
    expanded: Boolean,
    onToggleMenu: () -> Unit,
    onDismissMenu: () -> Unit,
    onSelectBackground: (PageBackground) -> Unit,
    modifier: Modifier = Modifier,
) {
    val targetMin = ChalkmateDimensions.TouchTargetMin
    val iconSize = ChalkmateDimensions.IconSize
    val onSurface = MaterialTheme.colorScheme.onSurface
    val label = stringResource(R.string.board_page_background)
    val activeLabel = stringResource(pageBackgroundLabelResId(currentBackground))

    Box(modifier = modifier, contentAlignment = Alignment.Center) {
        IconButton(
            onClick = onToggleMenu,
            enabled = enabled,
            modifier = Modifier
                .sizeIn(minWidth = targetMin, minHeight = targetMin)
                .semantics {
                    contentDescription = label
                    stateDescription = activeLabel
                },
        ) {
            Icon(
                imageVector = pageBackgroundIcon(currentBackground),
                contentDescription = null,
                tint = if (enabled) onSurface else onSurface.copy(alpha = DISABLED_CONTROL_ALPHA),
                modifier = Modifier.size(iconSize),
            )
        }
        PageBackgroundPickerMenu(
            expanded = expanded,
            currentBackground = currentBackground,
            onDismiss = onDismissMenu,
            onSelectBackground = onSelectBackground,
        )
    }
}

@Composable
internal fun PageBackgroundPickerMenu(
    expanded: Boolean,
    currentBackground: PageBackground,
    onDismiss: () -> Unit,
    onSelectBackground: (PageBackground) -> Unit,
) {
    val minWidth = dimensionResource(R.dimen.board_background_menu_min_width)
    DropdownMenu(
        expanded = expanded,
        onDismissRequest = onDismiss,
    ) {
        Column(modifier = Modifier.widthIn(min = minWidth).selectableGroup()) {
            PageBackground.entries.forEach { background ->
                PageBackgroundMenuRow(
                    background = background,
                    selected = background == currentBackground,
                    onClick = {
                        onSelectBackground(background)
                        onDismiss()
                    },
                )
            }
        }
    }
}

@Composable
private fun PageBackgroundMenuRow(background: PageBackground, selected: Boolean, onClick: () -> Unit) {
    val rowContainer = if (selected) MaterialTheme.colorScheme.secondaryContainer else Color.Transparent
    val contentColor = if (selected) {
        MaterialTheme.colorScheme.onSecondaryContainer
    } else {
        MaterialTheme.colorScheme.onSurface
    }
    val itemSpacing = dimensionResource(R.dimen.board_page_list_item_spacing)

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .sizeIn(minHeight = ChalkmateDimensions.TouchTargetMin)
            .background(rowContainer)
            .selectable(
                selected = selected,
                role = Role.RadioButton,
                onClick = onClick,
            )
            .padding(
                horizontal = ChalkmateDimensions.ListItemHorizontalPadding,
                vertical = ChalkmateDimensions.ListItemVerticalPadding,
            ),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(itemSpacing),
    ) {
        Icon(
            imageVector = pageBackgroundIcon(background),
            contentDescription = null,
            tint = contentColor,
            modifier = Modifier.size(ChalkmateDimensions.IconSize),
        )
        Text(
            text = stringResource(pageBackgroundLabelResId(background)),
            style = MaterialTheme.typography.bodyLarge,
            color = contentColor,
            modifier = Modifier.weight(1f),
        )
        RadioButton(selected = selected, onClick = null)
    }
}

/**
 * Modal sheet listing board pages in order with cache-only 16:9 mini-thumbnails and calm
 * paper-background placeholders for unvisited pages (`PG1`, `S15-05`).
 */
@OptIn(ExperimentalMaterial3Api::class)
@Suppress("LongParameterList")
@Composable
internal fun PageJumpBottomSheet(
    pages: List<Page>,
    currentPageId: PageId?,
    onSelectPage: (PageId) -> Unit,
    onEditTitle: (PageId) -> Unit = {},
    canReorderPages: Boolean = false,
    onReorderPage: (PageId, Int) -> Unit = { _, _ -> },
    canImportPdf: Boolean = false,
    onImportPdf: () -> Unit = {},
    canDuplicatePage: Boolean = false,
    onDuplicatePage: () -> Unit = {},
    canClearPage: Boolean = false,
    onRequestClearPage: () -> Unit = {},
    pageThumbnails: Map<PageId, ByteArray> = emptyMap(),
    onSheetOpened: () -> Unit = {},
    onDismiss: () -> Unit,
) {
    LaunchedEffect(pages.map { it.id }) {
        onSheetOpened()
    }
    val sheetState = rememberBottomSheetState(
        initialValue = SheetValue.Hidden,
        enabledValues = setOf(SheetValue.Hidden, SheetValue.Expanded),
    )
    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
    ) {
        PageJumpSheetContent(
            pages = pages,
            currentPageId = currentPageId,
            pageThumbnails = pageThumbnails,
            onSelectPage = { pageId ->
                onSelectPage(pageId)
                onDismiss()
            },
            onEditTitle = onEditTitle,
            canReorderPages = canReorderPages,
            onReorderPage = onReorderPage,
            canImportPdf = canImportPdf,
            onImportPdf = {
                onDismiss()
                onImportPdf()
            },
            canDuplicatePage = canDuplicatePage,
            onDuplicatePage = {
                onDuplicatePage()
                onDismiss()
            },
            canClearPage = canClearPage,
            onRequestClearPage = {
                onDismiss()
                onRequestClearPage()
            },
        )
    }
}

@Suppress("LongParameterList")
@Composable
private fun PageJumpSheetContent(
    pages: List<Page>,
    currentPageId: PageId?,
    pageThumbnails: Map<PageId, ByteArray>,
    onSelectPage: (PageId) -> Unit,
    onEditTitle: (PageId) -> Unit,
    canReorderPages: Boolean,
    onReorderPage: (PageId, Int) -> Unit,
    canImportPdf: Boolean,
    onImportPdf: () -> Unit,
    canDuplicatePage: Boolean,
    onDuplicatePage: () -> Unit,
    canClearPage: Boolean,
    onRequestClearPage: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val currentPageNumber = (pages.indexOfFirst { it.id == currentPageId } + 1).coerceAtLeast(1)
    var searchQuery by remember { mutableStateOf("") }
    var isSearchExpanded by remember { mutableStateOf(false) }
    val filteredPages = remember(pages, searchQuery) { filterPagesForQuery(pages, searchQuery) }
    val isFiltering = searchQuery.isNotBlank()
    Column(modifier = modifier.fillMaxWidth()) {
        PageJumpSheetHeader(
            currentPageNumber = currentPageNumber,
            canImportPdf = canImportPdf,
            canDuplicatePage = canDuplicatePage,
            canClearPage = canClearPage,
            onImportPdf = onImportPdf,
            onDuplicatePage = onDuplicatePage,
            onRequestClearPage = onRequestClearPage,
        )
        if (pages.size >= 2) {
            PageSearchField(
                query = searchQuery,
                expanded = isSearchExpanded,
                onExpand = { isSearchExpanded = true },
                onQueryChange = { searchQuery = it },
                onClear = {
                    searchQuery = ""
                    isSearchExpanded = false
                },
            )
        }
        if (filteredPages.isEmpty()) {
            PageSearchEmptyState(query = searchQuery)
        } else {
            LazyColumn(
                modifier = Modifier
                    .fillMaxWidth()
                    .selectableGroup(),
                contentPadding = PaddingValues(bottom = ChalkmateDimensions.SheetVerticalPadding),
            ) {
                itemsIndexed(
                    items = filteredPages,
                    key = { _, indexed -> indexed.value.id.value },
                ) { _, indexed ->
                    val page = indexed.value
                    PageJumpSheetRow(
                        pageNumber = indexed.index + 1,
                        page = page,
                        isCurrent = page.id == currentPageId,
                        thumbnailPng = pageThumbnails[page.id],
                        showReorderControls = !isFiltering && pages.size >= 2,
                        canMoveUp = canReorderPages && indexed.index > 0,
                        canMoveDown = canReorderPages && indexed.index < pages.lastIndex,
                        onClick = { onSelectPage(page.id) },
                        onEditTitle = { onEditTitle(page.id) },
                        onMoveUp = { onReorderPage(page.id, -1) },
                        onMoveDown = { onReorderPage(page.id, 1) },
                    )
                }
            }
        }
    }
}

@Suppress("LongParameterList")
@Composable
private fun PageJumpSheetRow(
    pageNumber: Int,
    page: Page,
    isCurrent: Boolean,
    thumbnailPng: ByteArray?,
    showReorderControls: Boolean,
    canMoveUp: Boolean,
    canMoveDown: Boolean,
    onClick: () -> Unit,
    onEditTitle: () -> Unit,
    onMoveUp: () -> Unit,
    onMoveDown: () -> Unit,
) {
    val rowContainer = if (isCurrent) MaterialTheme.colorScheme.secondaryContainer else Color.Transparent
    val primaryColor = if (isCurrent) {
        MaterialTheme.colorScheme.onSecondaryContainer
    } else {
        MaterialTheme.colorScheme.onSurface
    }
    val secondaryColor = if (isCurrent) {
        MaterialTheme.colorScheme.onSecondaryContainer
    } else {
        MaterialTheme.colorScheme.onSurfaceVariant
    }
    val itemSpacing = dimensionResource(R.dimen.board_page_row_item_spacing)
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .background(rowContainer)
            .padding(end = ChalkmateDimensions.BarPadding),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        PageJumpRowSelectableBody(
            pageNumber = pageNumber,
            page = page,
            isCurrent = isCurrent,
            thumbnailPng = thumbnailPng,
            primaryColor = primaryColor,
            secondaryColor = secondaryColor,
            itemSpacing = itemSpacing,
            onClick = onClick,
            modifier = Modifier.weight(1f),
        )
        if (showReorderControls) {
            PageReorderButtons(
                pageNumber = pageNumber,
                canMoveUp = canMoveUp,
                canMoveDown = canMoveDown,
                tint = secondaryColor,
                onMoveUp = onMoveUp,
                onMoveDown = onMoveDown,
            )
        }
        EditPageTitleIconButton(
            pageNumber = pageNumber,
            tint = secondaryColor,
            onClick = onEditTitle,
        )
    }
}

@Suppress("LongParameterList")
@Composable
private fun PageJumpRowSelectableBody(
    pageNumber: Int,
    page: Page,
    isCurrent: Boolean,
    thumbnailPng: ByteArray?,
    primaryColor: Color,
    secondaryColor: Color,
    itemSpacing: androidx.compose.ui.unit.Dp,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Row(
        modifier = modifier
            .sizeIn(minHeight = ChalkmateDimensions.TouchTargetMin)
            .selectable(selected = isCurrent, role = Role.RadioButton, onClick = onClick)
            .padding(
                start = ChalkmateDimensions.ListItemHorizontalPadding,
                top = ChalkmateDimensions.ListItemVerticalPadding,
                bottom = ChalkmateDimensions.ListItemVerticalPadding,
                end = ChalkmateDimensions.BarItemSpacing,
            ),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(itemSpacing),
    ) {
        PageJumpThumbnailPreview(
            pngBytes = thumbnailPng,
            background = page.background,
        )
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = pageJumpRowTitle(pageNumber, page),
                style = MaterialTheme.typography.bodyLarge,
                color = primaryColor,
            )
            Text(
                text = pageJumpRowMetadata(page),
                style = MaterialTheme.typography.bodyMedium,
                color = secondaryColor,
            )
        }
        RadioButton(selected = isCurrent, onClick = null)
    }
}

@Composable
private fun pageJumpRowTitle(pageNumber: Int, page: Page): String {
    val pageTitle = page.title?.takeIf { it.isNotBlank() }
    return if (pageTitle != null) {
        stringResource(R.string.board_page_list_item_title, pageNumber, pageTitle)
    } else {
        stringResource(R.string.board_page_list_item_number, pageNumber)
    }
}

@Composable
private fun pageJumpRowMetadata(page: Page): String {
    val backgroundLabel = stringResource(pageBackgroundLabelResId(page.background))
    val countLabel = pluralStringResource(
        R.plurals.board_page_list_item_count,
        page.elements.size,
        page.elements.size,
    )
    return stringResource(R.string.board_page_list_item_metadata, backgroundLabel, countLabel)
}
