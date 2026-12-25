package com.chalkmate.feature.share.internal

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.sizeIn
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.dimensionResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import com.chalkmate.core.designsystem.ChalkmateDimensions
import com.chalkmate.core.designsystem.ChalkmateIcons
import com.chalkmate.core.domain.api.PdfExportScope
import com.chalkmate.feature.share.R
import com.chalkmate.feature.share.api.ShareErrorKind
import com.chalkmate.feature.share.api.ShareFormat
import com.chalkmate.feature.share.api.SharePageOption
import com.chalkmate.feature.share.api.ShareUiState

@Composable
internal fun PdfExportOptionsCard(
    uiState: ShareUiState,
    onPdfScopeSelected: (PdfExportScope) -> Unit,
    onIncludeTitleHeaderChanged: (Boolean) -> Unit,
    onIncludePageNumbersChanged: (Boolean) -> Unit,
) {
    val enabled = !uiState.isExporting
    Surface(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(ChalkmateDimensions.BarCornerRadius),
        color = MaterialTheme.colorScheme.surface,
        border = BorderStroke(ChalkmateDimensions.ToggleBorderStroke, MaterialTheme.colorScheme.outlineVariant),
    ) {
        Column(
            modifier = Modifier.padding(
                horizontal = ChalkmateDimensions.ListItemHorizontalPadding,
                vertical = ChalkmateDimensions.ListItemVerticalPadding,
            ),
            verticalArrangement = Arrangement.spacedBy(ChalkmateDimensions.BarItemSpacing),
        ) {
            Text(
                text = stringResource(R.string.share_pdf_options_title),
                style = MaterialTheme.typography.labelLarge,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(ChalkmateDimensions.BarPadding),
            ) {
                FilterChip(
                    selected = uiState.pdfScope == PdfExportScope.ALL_PAGES,
                    onClick = { onPdfScopeSelected(PdfExportScope.ALL_PAGES) },
                    enabled = enabled,
                    label = { Text(text = stringResource(R.string.share_pdf_scope_all)) },
                    modifier = Modifier.sizeIn(minHeight = ChalkmateDimensions.TouchTargetMin),
                )
                FilterChip(
                    selected = uiState.pdfScope == PdfExportScope.CURRENT_PAGE && uiState.canSelectCurrentPagePdf,
                    onClick = { onPdfScopeSelected(PdfExportScope.CURRENT_PAGE) },
                    enabled = enabled && uiState.canSelectCurrentPagePdf,
                    label = { Text(text = stringResource(R.string.share_pdf_scope_current)) },
                    modifier = Modifier.sizeIn(minHeight = ChalkmateDimensions.TouchTargetMin),
                )
            }
            PdfOptionToggleRow(
                label = stringResource(R.string.share_pdf_include_title),
                checked = uiState.pdfIncludeTitleHeader,
                enabled = enabled,
                onCheckedChange = onIncludeTitleHeaderChanged,
            )
            PdfOptionToggleRow(
                label = stringResource(R.string.share_pdf_include_page_numbers),
                checked = uiState.pdfIncludePageNumbers,
                enabled = enabled,
                onCheckedChange = onIncludePageNumbersChanged,
            )
        }
    }
}

@Composable
private fun PdfOptionToggleRow(label: String, checked: Boolean, enabled: Boolean, onCheckedChange: (Boolean) -> Unit) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .sizeIn(minHeight = ChalkmateDimensions.TouchTargetMin)
            .toggleable(
                value = checked,
                enabled = enabled,
                role = Role.Switch,
                onValueChange = onCheckedChange,
            ),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween,
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurface,
            modifier = Modifier
                .weight(1f)
                .padding(end = ChalkmateDimensions.BarPadding),
        )
        Switch(checked = checked, onCheckedChange = null, enabled = enabled)
    }
}

@Composable
internal fun PngPageSection(uiState: ShareUiState, onPreviousPageClick: () -> Unit, onNextPageClick: () -> Unit) {
    if (uiState.isLoadingPages) {
        ShareProgressCard(message = stringResource(R.string.share_loading_pages_message))
        return
    }
    val selectedPage = uiState.selectedPage ?: return
    Surface(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(ChalkmateDimensions.BarCornerRadius),
        color = MaterialTheme.colorScheme.surface,
        border = BorderStroke(ChalkmateDimensions.ToggleBorderStroke, MaterialTheme.colorScheme.outlineVariant),
    ) {
        Column(
            modifier = Modifier.padding(
                horizontal = ChalkmateDimensions.ListItemHorizontalPadding,
                vertical = ChalkmateDimensions.ListItemVerticalPadding,
            ),
            verticalArrangement = Arrangement.spacedBy(ChalkmateDimensions.ErrorCardSpacing),
        ) {
            Text(
                text = stringResource(R.string.share_page_picker_label),
                style = MaterialTheme.typography.labelLarge,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            PageStepperRow(
                selectedPage = selectedPage,
                pageCount = uiState.pages.size,
                canSelectPrevious = uiState.canSelectPreviousPage,
                canSelectNext = uiState.canSelectNextPage,
                onPreviousPageClick = onPreviousPageClick,
                onNextPageClick = onNextPageClick,
            )
        }
    }
}

@Composable
private fun PageStepperRow(
    selectedPage: SharePageOption,
    pageCount: Int,
    canSelectPrevious: Boolean,
    canSelectNext: Boolean,
    onPreviousPageClick: () -> Unit,
    onNextPageClick: () -> Unit,
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween,
    ) {
        IconButton(
            onClick = onPreviousPageClick,
            enabled = canSelectPrevious,
            modifier = Modifier.sizeIn(
                minWidth = ChalkmateDimensions.TouchTargetMin,
                minHeight = ChalkmateDimensions.TouchTargetMin,
            ),
        ) {
            Icon(
                imageVector = ChalkmateIcons.PreviousPage,
                contentDescription = stringResource(R.string.share_action_previous_page),
                modifier = Modifier.size(ChalkmateDimensions.IconSize),
            )
        }
        PagePositionLabel(
            selectedPage = selectedPage,
            pageCount = pageCount,
            modifier = Modifier
                .weight(1f)
                .padding(horizontal = ChalkmateDimensions.BarPadding),
        )
        IconButton(
            onClick = onNextPageClick,
            enabled = canSelectNext,
            modifier = Modifier.sizeIn(
                minWidth = ChalkmateDimensions.TouchTargetMin,
                minHeight = ChalkmateDimensions.TouchTargetMin,
            ),
        ) {
            Icon(
                imageVector = ChalkmateIcons.NextPage,
                contentDescription = stringResource(R.string.share_action_next_page),
                modifier = Modifier.size(ChalkmateDimensions.IconSize),
            )
        }
    }
}

@Composable
private fun PagePositionLabel(selectedPage: SharePageOption, pageCount: Int, modifier: Modifier = Modifier) {
    Column(
        modifier = modifier.semantics(mergeDescendants = true) { liveRegion = LiveRegionMode.Polite },
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Text(
            text = stringResource(R.string.share_page_position, selectedPage.pageNumber, pageCount),
            style = MaterialTheme.typography.titleMedium,
            color = MaterialTheme.colorScheme.onSurface,
            textAlign = TextAlign.Center,
        )
        val pageTitle = selectedPage.title
        if (!pageTitle.isNullOrBlank()) {
            Text(
                text = pageTitle,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                textAlign = TextAlign.Center,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
            )
        }
    }
}

@Composable
internal fun ShareProgressCard(message: String) {
    val progressStroke = dimensionResource(R.dimen.share_progress_stroke)
    Surface(
        modifier = Modifier
            .fillMaxWidth()
            .semantics(mergeDescendants = true) { liveRegion = LiveRegionMode.Polite },
        shape = RoundedCornerShape(ChalkmateDimensions.BarCornerRadius),
        color = MaterialTheme.colorScheme.surface,
        border = BorderStroke(ChalkmateDimensions.ToggleBorderStroke, MaterialTheme.colorScheme.outlineVariant),
    ) {
        Row(
            modifier = Modifier.padding(
                horizontal = ChalkmateDimensions.ListItemHorizontalPadding,
                vertical = ChalkmateDimensions.ListItemVerticalPadding,
            ),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(ChalkmateDimensions.ListItemHorizontalPadding),
        ) {
            CircularProgressIndicator(
                modifier = Modifier.size(ChalkmateDimensions.IconSize),
                color = MaterialTheme.colorScheme.primary,
                strokeWidth = progressStroke,
            )
            Text(
                text = message,
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurface,
            )
        }
    }
}

private data class ShareErrorCopy(val titleRes: Int, val messageRes: Int, val isRetryable: Boolean)

private fun resolveErrorCopy(
    errorKind: ShareErrorKind,
    format: ShareFormat,
    hasBoardSummary: Boolean,
    needsPageReload: Boolean,
): ShareErrorCopy = when (errorKind) {
    ShareErrorKind.CORRUPT_BOARD -> ShareErrorCopy(
        titleRes = R.string.share_error_corrupt_title,
        messageRes = when (format) {
            ShareFormat.PDF -> R.string.share_error_corrupt_message
            ShareFormat.PNG -> R.string.share_error_corrupt_message_png
            ShareFormat.BACKUP -> R.string.share_error_corrupt_message_backup
        },
        isRetryable = false,
    )

    ShareErrorKind.MISSING_BOARD -> ShareErrorCopy(
        titleRes = R.string.share_error_missing_title,
        messageRes = R.string.share_error_missing_message,
        isRetryable = false,
    )

    ShareErrorKind.EXPORT_FAILED -> when {
        !hasBoardSummary || needsPageReload -> ShareErrorCopy(
            titleRes = R.string.share_error_load_title,
            messageRes = R.string.share_error_load_message,
            isRetryable = true,
        )

        format == ShareFormat.PNG -> ShareErrorCopy(
            titleRes = R.string.share_error_export_title_png,
            messageRes = R.string.share_error_export_message,
            isRetryable = true,
        )

        format == ShareFormat.BACKUP -> ShareErrorCopy(
            titleRes = R.string.share_error_export_title_backup,
            messageRes = R.string.share_error_export_message,
            isRetryable = true,
        )

        else -> ShareErrorCopy(
            titleRes = R.string.share_error_export_title,
            messageRes = R.string.share_error_export_message,
            isRetryable = true,
        )
    }
}

@Composable
internal fun ShareErrorCard(
    errorKind: ShareErrorKind,
    format: ShareFormat,
    hasBoardSummary: Boolean,
    needsPageReload: Boolean,
    onRetryClick: () -> Unit,
) {
    val copy = resolveErrorCopy(errorKind, format, hasBoardSummary, needsPageReload)
    Surface(
        modifier = Modifier
            .fillMaxWidth()
            .semantics { liveRegion = LiveRegionMode.Polite },
        shape = RoundedCornerShape(ChalkmateDimensions.BarCornerRadius),
        color = MaterialTheme.colorScheme.surface,
        border = BorderStroke(ChalkmateDimensions.ToggleBorderStroke, MaterialTheme.colorScheme.error),
    ) {
        Column(
            modifier = Modifier.padding(ChalkmateDimensions.ErrorCardPadding),
            verticalArrangement = Arrangement.spacedBy(ChalkmateDimensions.ErrorCardSpacing),
        ) {
            Text(
                text = stringResource(copy.titleRes),
                style = MaterialTheme.typography.titleMedium,
                color = MaterialTheme.colorScheme.error,
                modifier = Modifier.semantics { heading() },
            )
            Text(
                text = stringResource(copy.messageRes),
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            if (copy.isRetryable) {
                OutlinedButton(
                    onClick = onRetryClick,
                    modifier = Modifier
                        .padding(top = ChalkmateDimensions.BarItemSpacing)
                        .sizeIn(
                            minWidth = ChalkmateDimensions.TouchTargetMin,
                            minHeight = ChalkmateDimensions.TouchTargetMin,
                        ),
                ) {
                    Text(text = stringResource(R.string.share_action_retry))
                }
            }
        }
    }
}
