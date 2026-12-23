package com.chalkmate.feature.board.internal

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.dimensionResource
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import com.chalkmate.core.designsystem.ChalkmateDimensions
import com.chalkmate.core.designsystem.ChalkmateTheme
import com.chalkmate.feature.board.R
import com.chalkmate.feature.board.api.BoardUiState
import kotlinx.coroutines.delay

@Composable
internal fun boardPageAreaDescription(uiState: BoardUiState): String = if (uiState.pageCount > 0) {
    pluralStringResource(
        R.plurals.board_page_area_description,
        uiState.itemCount,
        uiState.pageNumber,
        uiState.pageCount,
        uiState.itemCount,
    )
} else {
    stringResource(R.string.board_page_area_empty)
}

private const val ANNOUNCEMENT_DURATION_MS = 3_000L

@Composable
internal fun BoardCorruptErrorContent(modifier: Modifier = Modifier) {
    val cornerRadius = ChalkmateDimensions.BarCornerRadius
    val borderStroke = dimensionResource(R.dimen.board_page_edge_stroke)
    val outerMargin = ChalkmateDimensions.ErrorOuterMargin
    val cardPadding = ChalkmateDimensions.ErrorCardPadding
    val spacing = ChalkmateDimensions.ErrorCardSpacing
    val maxWidth = ChalkmateDimensions.ErrorCardMaxWidth

    Surface(
        modifier = modifier
            .padding(outerMargin)
            .widthIn(max = maxWidth),
        color = MaterialTheme.colorScheme.surface,
        shape = RoundedCornerShape(cornerRadius),
        border = BorderStroke(borderStroke, MaterialTheme.colorScheme.error),
    ) {
        Column(
            modifier = Modifier.padding(cardPadding),
            verticalArrangement = Arrangement.spacedBy(spacing),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            Text(
                text = stringResource(R.string.board_corrupt_title),
                color = MaterialTheme.colorScheme.error,
                style = MaterialTheme.typography.titleMedium,
                textAlign = TextAlign.Center,
            )
            Text(
                text = stringResource(R.string.board_corrupt_message),
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                style = MaterialTheme.typography.bodyMedium,
                textAlign = TextAlign.Center,
            )
        }
    }
}

@Suppress("LongParameterList")
@Composable
internal fun BoardAnnouncementsOverlay(
    deletedPageNumber: Int?,
    showStylusOnlyHint: Boolean,
    showPageJumpAnnouncement: Boolean,
    pageNumber: Int,
    pageCount: Int,
    itemCount: Int,
    onDeletedPageAnnouncementShown: () -> Unit,
    onStylusOnlyHintDismissed: () -> Unit,
    onPageJumpAnnouncementShown: () -> Unit,
    modifier: Modifier = Modifier,
) {
    if (deletedPageNumber == null && !showStylusOnlyHint && !showPageJumpAnnouncement) return
    val margin = ChalkmateDimensions.AnnouncementMargin
    val spacing = ChalkmateDimensions.BarItemSpacing

    Column(
        modifier = modifier.padding(margin),
        verticalArrangement = Arrangement.spacedBy(spacing),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        if (deletedPageNumber != null) {
            LaunchedEffect(deletedPageNumber) {
                delay(ANNOUNCEMENT_DURATION_MS)
                onDeletedPageAnnouncementShown()
            }
            BoardAnnouncementPill(
                text = stringResource(R.string.board_page_deleted_announcement, deletedPageNumber),
            )
        }
        if (showStylusOnlyHint) {
            LaunchedEffect(showStylusOnlyHint) {
                delay(ANNOUNCEMENT_DURATION_MS)
                onStylusOnlyHintDismissed()
            }
            BoardAnnouncementPill(
                text = stringResource(R.string.board_stylus_only_hint),
            )
        }
        if (showPageJumpAnnouncement && pageCount > 0) {
            LaunchedEffect(showPageJumpAnnouncement, pageNumber, pageCount, itemCount) {
                delay(ANNOUNCEMENT_DURATION_MS)
                onPageJumpAnnouncementShown()
            }
            BoardAnnouncementPill(
                text = pluralStringResource(
                    R.plurals.board_page_area_description,
                    itemCount,
                    pageNumber,
                    pageCount,
                    itemCount,
                ),
            )
        }
    }
}

@Composable
private fun BoardAnnouncementPill(text: String) {
    val colors = ChalkmateTheme.colors
    val cornerRadius = ChalkmateDimensions.BarCornerRadius
    val elevation = ChalkmateDimensions.AnnouncementElevation
    val horizontalPadding = ChalkmateDimensions.AnnouncementHorizontalPadding
    val verticalPadding = ChalkmateDimensions.AnnouncementVerticalPadding

    Surface(
        modifier = Modifier.semantics(mergeDescendants = true) { liveRegion = LiveRegionMode.Polite },
        color = colors.board.selectionIndicator,
        contentColor = colors.board.toolbarSurface,
        shape = RoundedCornerShape(cornerRadius),
        shadowElevation = elevation,
    ) {
        Text(
            text = text,
            style = MaterialTheme.typography.labelLarge,
            textAlign = TextAlign.Center,
            modifier = Modifier.padding(horizontal = horizontalPadding, vertical = verticalPadding),
        )
    }
}
