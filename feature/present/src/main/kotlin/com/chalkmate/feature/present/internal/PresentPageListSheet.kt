package com.chalkmate.feature.present.internal

import androidx.annotation.StringRes
import androidx.compose.foundation.background
import androidx.compose.foundation.focusable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.sizeIn
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.RadioButton
import androidx.compose.material3.SheetValue
import androidx.compose.material3.Text
import androidx.compose.material3.rememberBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.res.dimensionResource
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import com.chalkmate.core.designsystem.ChalkmateDimensions
import com.chalkmate.core.designsystem.ChalkmateIcons
import com.chalkmate.core.designsystem.ChalkmateTheme
import com.chalkmate.core.model.Page
import com.chalkmate.core.model.PageBackground
import com.chalkmate.core.model.PageId
import com.chalkmate.core.ui.api.CachedThumbnailPreview
import com.chalkmate.feature.present.R

private const val PAGE_THUMBNAIL_ASPECT_RATIO: Float = (Page.WIDTH / Page.HEIGHT).toFloat()

/**
 * Read-only modal sheet listing board pages with optional cached 16:9 thumbnails (`PG2`, `PR1`,
 * `PR2`) and zero edit controls or op-log decoding.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun PresentPageListSheet(
    pages: List<Page>,
    currentPageId: PageId?,
    pageThumbnails: Map<PageId, ByteArray>,
    onSelectPage: (PageId) -> Unit,
    onDismiss: () -> Unit,
) {
    val sheetState = rememberBottomSheetState(
        initialValue = SheetValue.Hidden,
        enabledValues = setOf(SheetValue.Hidden, SheetValue.Expanded),
    )
    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
    ) {
        PresentPageListSheetContent(
            pages = pages,
            currentPageId = currentPageId,
            pageThumbnails = pageThumbnails,
            onSelectPage = onSelectPage,
            onDismiss = onDismiss,
        )
    }
}

@Composable
private fun PresentPageListSheetContent(
    pages: List<Page>,
    currentPageId: PageId?,
    pageThumbnails: Map<PageId, ByteArray>,
    onSelectPage: (PageId) -> Unit,
    onDismiss: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val focusRequester = remember { FocusRequester() }
    LaunchedEffect(Unit) { focusRequester.requestFocus() }
    Column(
        modifier = modifier
            .fillMaxWidth()
            .focusRequester(focusRequester)
            .focusable()
            .onPreviewKeyEvent { event ->
                val isEscape = event.type == KeyEventType.KeyDown && event.key == Key.Escape
                if (isEscape) onDismiss()
                isEscape
            },
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(
                    horizontal = ChalkmateDimensions.SheetHorizontalPadding,
                    vertical = ChalkmateDimensions.SheetVerticalPadding,
                ),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(ChalkmateDimensions.ListItemVerticalPadding),
        ) {
            Icon(
                imageVector = ChalkmateIcons.PageList,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.onSurface,
                modifier = Modifier.size(ChalkmateDimensions.IconSize),
            )
            Text(
                text = stringResource(R.string.present_page_list_title),
                style = MaterialTheme.typography.titleMedium,
                color = MaterialTheme.colorScheme.onSurface,
                modifier = Modifier.semantics { heading() },
            )
        }
        LazyColumn(
            modifier = Modifier
                .fillMaxWidth()
                .selectableGroup(),
            contentPadding = PaddingValues(bottom = ChalkmateDimensions.SheetVerticalPadding),
        ) {
            itemsIndexed(
                items = pages,
                key = { _, page -> page.id.value },
            ) { index, page ->
                PresentPageListRow(
                    pageNumber = index + 1,
                    page = page,
                    thumbnailBytes = pageThumbnails[page.id],
                    isCurrent = page.id == currentPageId,
                    onClick = { onSelectPage(page.id) },
                )
            }
        }
    }
}

@Composable
private fun PresentPageListRow(
    pageNumber: Int,
    page: Page,
    thumbnailBytes: ByteArray?,
    isCurrent: Boolean,
    onClick: () -> Unit,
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

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .sizeIn(minHeight = ChalkmateDimensions.TouchTargetMin)
            .background(rowContainer)
            .selectable(selected = isCurrent, role = Role.RadioButton, onClick = onClick)
            .padding(
                horizontal = ChalkmateDimensions.SheetHorizontalPadding,
                vertical = ChalkmateDimensions.ListItemVerticalPadding,
            ),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(dimensionResource(R.dimen.present_page_row_item_spacing)),
    ) {
        CachedThumbnailPreview(
            pngBytes = thumbnailBytes,
            fallbackIcon = presentPageBackgroundIcon(page.background),
            modifier = Modifier
                .width(dimensionResource(R.dimen.present_page_thumbnail_width))
                .aspectRatio(PAGE_THUMBNAIL_ASPECT_RATIO),
            shape = RoundedCornerShape(dimensionResource(R.dimen.present_page_thumbnail_corner_radius)),
            containerColor = ChalkmateTheme.colors.board.page,
            borderColor = MaterialTheme.colorScheme.outlineVariant,
            borderWidth = dimensionResource(R.dimen.present_page_thumbnail_border_stroke),
            placeholderIconTint = MaterialTheme.colorScheme.onSurfaceVariant,
            placeholderIconSize = dimensionResource(R.dimen.present_page_thumbnail_icon_size),
        )
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = presentPageRowTitle(pageNumber, page),
                style = MaterialTheme.typography.bodyLarge,
                color = primaryColor,
            )
            Text(
                text = presentPageRowMetadata(page),
                style = MaterialTheme.typography.bodyMedium,
                color = secondaryColor,
            )
        }
        RadioButton(selected = isCurrent, onClick = null)
    }
}

@Composable
private fun presentPageRowTitle(pageNumber: Int, page: Page): String {
    val pageTitle = page.title?.takeIf(String::isNotBlank)
    return if (pageTitle != null) {
        stringResource(R.string.present_page_list_item_title, pageNumber, pageTitle)
    } else {
        stringResource(R.string.present_page_list_item_number, pageNumber)
    }
}

@Composable
private fun presentPageRowMetadata(page: Page): String {
    val backgroundLabel = stringResource(presentPageBackgroundLabelResId(page.background))
    val countLabel = pluralStringResource(
        R.plurals.present_page_list_item_count,
        page.elements.size,
        page.elements.size,
    )
    return stringResource(R.string.present_page_list_item_metadata, backgroundLabel, countLabel)
}

private fun presentPageBackgroundIcon(background: PageBackground): ImageVector = when (background) {
    PageBackground.PLAIN -> ChalkmateIcons.BackgroundPlain
    PageBackground.RULED -> ChalkmateIcons.BackgroundRuled
    PageBackground.GRID -> ChalkmateIcons.BackgroundGrid
    PageBackground.DOTS -> ChalkmateIcons.BackgroundDots
}

@StringRes
private fun presentPageBackgroundLabelResId(background: PageBackground): Int = when (background) {
    PageBackground.PLAIN -> R.string.present_page_background_plain
    PageBackground.RULED -> R.string.present_page_background_ruled
    PageBackground.GRID -> R.string.present_page_background_grid
    PageBackground.DOTS -> R.string.present_page_background_dots
}
