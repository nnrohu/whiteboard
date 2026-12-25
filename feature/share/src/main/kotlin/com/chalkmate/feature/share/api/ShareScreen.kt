package com.chalkmate.feature.share.api

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.sizeIn
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.dimensionResource
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.chalkmate.core.designsystem.ChalkmateDimensions
import com.chalkmate.core.designsystem.ChalkmateIcons
import com.chalkmate.core.domain.api.ExportedBackup
import com.chalkmate.core.domain.api.ExportedImage
import com.chalkmate.core.domain.api.ExportedPdf
import com.chalkmate.core.domain.api.PdfExportScope
import com.chalkmate.feature.share.R
import com.chalkmate.feature.share.internal.PdfExportOptionsCard
import com.chalkmate.feature.share.internal.PngPageSection
import com.chalkmate.feature.share.internal.ShareErrorCard
import com.chalkmate.feature.share.internal.ShareProgressCard

/**
 * Stateful entry binding [ShareViewModel] into [ShareScreen] (`S5-09`, `S6-09`).
 *
 * Emits [onSharePdf] or [onShareImage] once whenever the matching pending share descriptor becomes
 * non-null, then clears it so configuration changes never re-open the share sheet.
 */
@Composable
fun ShareRoute(
    onBackClick: () -> Unit,
    onSharePdf: (ExportedPdf) -> Unit,
    modifier: Modifier = Modifier,
    onShareImage: (ExportedImage) -> Unit = {},
    onShareBackup: (ExportedBackup) -> Unit = {},
    viewModel: ShareViewModel = hiltViewModel(),
) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    val pendingShare = uiState.pendingShare
    LaunchedEffect(pendingShare) {
        if (pendingShare != null) {
            onSharePdf(pendingShare)
            viewModel.onShareHandled()
        }
    }
    val pendingShareImage = uiState.pendingShareImage
    LaunchedEffect(pendingShareImage) {
        if (pendingShareImage != null) {
            onShareImage(pendingShareImage)
            viewModel.onShareImageHandled()
        }
    }
    val pendingShareBackup = uiState.pendingShareBackup
    LaunchedEffect(pendingShareBackup) {
        if (pendingShareBackup != null) {
            onShareBackup(pendingShareBackup)
            viewModel.onShareBackupHandled()
        }
    }
    ShareScreen(
        uiState = uiState,
        onFormatSelected = viewModel::onFormatSelected,
        onPreviousPageClick = viewModel::onPreviousPage,
        onNextPageClick = viewModel::onNextPage,
        onExportClick = viewModel::onExportClicked,
        onRetryClick = viewModel::onRetryClicked,
        onBackClick = onBackClick,
        onPdfScopeSelected = viewModel::onPdfScopeSelected,
        onPdfIncludeTitleHeaderChanged = viewModel::onPdfIncludeTitleHeaderChanged,
        onPdfIncludePageNumbersChanged = viewModel::onPdfIncludePageNumbersChanged,
        modifier = modifier,
    )
}

/**
 * Stateless offline Notes PDF and single-page PNG export screen (`S5-09`, `S6-09`, `PDF2`–`PDF4`,
 * `PNG2`, `X1`).
 */
@Suppress("LongParameterList")
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ShareScreen(
    uiState: ShareUiState,
    onFormatSelected: (ShareFormat) -> Unit,
    onPreviousPageClick: () -> Unit,
    onNextPageClick: () -> Unit,
    onExportClick: () -> Unit,
    onRetryClick: () -> Unit,
    onBackClick: () -> Unit,
    modifier: Modifier = Modifier,
    onPdfScopeSelected: (PdfExportScope) -> Unit = {},
    onPdfIncludeTitleHeaderChanged: (Boolean) -> Unit = {},
    onPdfIncludePageNumbersChanged: (Boolean) -> Unit = {},
) {
    Scaffold(
        modifier = modifier.fillMaxSize(),
        containerColor = MaterialTheme.colorScheme.background,
        contentWindowInsets = WindowInsets.safeDrawing,
        topBar = { ShareTopBar(format = uiState.format, onBackClick = onBackClick) },
    ) { innerPadding ->
        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
                .verticalScroll(rememberScrollState()),
            contentAlignment = Alignment.TopCenter,
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .widthIn(max = ChalkmateDimensions.ErrorCardMaxWidth)
                    .padding(
                        horizontal = ChalkmateDimensions.SheetHorizontalPadding,
                        vertical = ChalkmateDimensions.SheetVerticalPadding,
                    ),
                verticalArrangement = Arrangement.spacedBy(ChalkmateDimensions.SectionSpacing),
            ) {
                ShareBody(
                    uiState = uiState,
                    onFormatSelected = onFormatSelected,
                    onPreviousPageClick = onPreviousPageClick,
                    onNextPageClick = onNextPageClick,
                    onExportClick = onExportClick,
                    onRetryClick = onRetryClick,
                    onPdfScopeSelected = onPdfScopeSelected,
                    onPdfIncludeTitleHeaderChanged = onPdfIncludeTitleHeaderChanged,
                    onPdfIncludePageNumbersChanged = onPdfIncludePageNumbersChanged,
                )
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun ShareTopBar(format: ShareFormat, onBackClick: () -> Unit) {
    val titleRes = when (format) {
        ShareFormat.PDF -> R.string.share_title
        ShareFormat.PNG -> R.string.share_title_png
        ShareFormat.BACKUP -> R.string.share_title_backup
    }
    Column(modifier = Modifier.fillMaxWidth()) {
        TopAppBar(
            title = {
                Text(
                    text = stringResource(titleRes),
                    color = MaterialTheme.colorScheme.onSurface,
                )
            },
            navigationIcon = {
                IconButton(
                    onClick = onBackClick,
                    modifier = Modifier.sizeIn(
                        minWidth = ChalkmateDimensions.TouchTargetMin,
                        minHeight = ChalkmateDimensions.TouchTargetMin,
                    ),
                ) {
                    Icon(
                        imageVector = ChalkmateIcons.AllBoards,
                        contentDescription = stringResource(R.string.share_action_back),
                        tint = MaterialTheme.colorScheme.onSurface,
                        modifier = Modifier.size(ChalkmateDimensions.IconSize),
                    )
                }
            },
            windowInsets = WindowInsets.safeDrawing.only(WindowInsetsSides.Top + WindowInsetsSides.Horizontal),
            colors = TopAppBarDefaults.topAppBarColors(containerColor = MaterialTheme.colorScheme.surface),
        )
        HorizontalDivider(
            thickness = ChalkmateDimensions.ToggleBorderStroke,
            color = MaterialTheme.colorScheme.outlineVariant,
        )
    }
}

@Suppress("LongParameterList")
@Composable
private fun ShareBody(
    uiState: ShareUiState,
    onFormatSelected: (ShareFormat) -> Unit,
    onPreviousPageClick: () -> Unit,
    onNextPageClick: () -> Unit,
    onExportClick: () -> Unit,
    onRetryClick: () -> Unit,
    onPdfScopeSelected: (PdfExportScope) -> Unit,
    onPdfIncludeTitleHeaderChanged: (Boolean) -> Unit,
    onPdfIncludePageNumbersChanged: (Boolean) -> Unit,
) {
    if (uiState.isLoading) {
        ShareProgressCard(message = stringResource(R.string.share_loading_message))
        return
    }

    val errorKind = uiState.errorKind
    val boardTitle = uiState.boardTitle
    val showSummary = boardTitle != null &&
        errorKind != ShareErrorKind.CORRUPT_BOARD &&
        errorKind != ShareErrorKind.MISSING_BOARD

    if (showSummary) {
        ShareFormatSelector(
            selectedFormat = uiState.format,
            enabled = !uiState.isExporting,
            onFormatSelected = onFormatSelected,
        )
        BoardSummaryCard(
            boardTitle = boardTitle,
            pageCount = if (uiState.format == ShareFormat.PDF) uiState.effectivePdfPageCount else uiState.pageCount,
            format = uiState.format,
        )
        if (uiState.format == ShareFormat.PDF) {
            PdfExportOptionsCard(
                uiState = uiState,
                onPdfScopeSelected = onPdfScopeSelected,
                onIncludeTitleHeaderChanged = onPdfIncludeTitleHeaderChanged,
                onIncludePageNumbersChanged = onPdfIncludePageNumbersChanged,
            )
        }
        if (uiState.format == ShareFormat.PNG) {
            PngPageSection(
                uiState = uiState,
                onPreviousPageClick = onPreviousPageClick,
                onNextPageClick = onNextPageClick,
            )
        }
    }

    if (uiState.isExporting) {
        val exportingRes = when (uiState.format) {
            ShareFormat.PDF -> R.string.share_exporting_message
            ShareFormat.PNG -> R.string.share_exporting_message_png
            ShareFormat.BACKUP -> R.string.share_exporting_message_backup
        }
        ShareProgressCard(message = stringResource(exportingRes))
    }

    if (errorKind != null) {
        ShareErrorCard(
            errorKind = errorKind,
            format = uiState.format,
            hasBoardSummary = showSummary,
            needsPageReload = uiState.format == ShareFormat.PNG && uiState.pages.isEmpty(),
            onRetryClick = onRetryClick,
        )
    }

    ExportPrimaryButton(format = uiState.format, enabled = uiState.canExport, onClick = onExportClick)
}

@Composable
private fun ShareFormatSelector(
    selectedFormat: ShareFormat,
    enabled: Boolean,
    onFormatSelected: (ShareFormat) -> Unit,
) {
    val formats = ShareFormat.entries
    val segmentHorizontalPadding = dimensionResource(R.dimen.share_segment_horizontal_padding)
    val segmentVerticalPadding = dimensionResource(R.dimen.share_segment_vertical_padding)
    SingleChoiceSegmentedButtonRow(
        modifier = Modifier
            .fillMaxWidth()
            .height(IntrinsicSize.Max),
    ) {
        formats.forEachIndexed { index, format ->
            val labelRes = when (format) {
                ShareFormat.PDF -> R.string.share_format_pdf
                ShareFormat.PNG -> R.string.share_format_png
                ShareFormat.BACKUP -> R.string.share_format_backup
            }
            val selected = format == selectedFormat
            SegmentedButton(
                shape = SegmentedButtonDefaults.itemShape(index = index, count = formats.size),
                onClick = { onFormatSelected(format) },
                selected = selected,
                enabled = enabled,
                contentPadding = PaddingValues(
                    horizontal = segmentHorizontalPadding,
                    vertical = segmentVerticalPadding,
                ),
                icon = {},
                modifier = Modifier
                    .fillMaxHeight()
                    .sizeIn(minHeight = ChalkmateDimensions.TouchTargetMin),
                label = {
                    Text(
                        text = stringResource(labelRes),
                        style = MaterialTheme.typography.labelLarge,
                        textAlign = TextAlign.Center,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis,
                    )
                },
            )
        }
    }
}

@Composable
private fun BoardSummaryCard(boardTitle: String, pageCount: Int, format: ShareFormat) {
    val labelRes = when (format) {
        ShareFormat.PDF -> R.string.share_board_summary_label
        ShareFormat.PNG -> R.string.share_board_summary_label_png
        ShareFormat.BACKUP -> R.string.share_board_summary_label_backup
    }
    val offlineRes = when (format) {
        ShareFormat.PDF -> R.string.share_offline_note
        ShareFormat.PNG -> R.string.share_png_offline_note
        ShareFormat.BACKUP -> R.string.share_backup_offline_note
    }
    Surface(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(ChalkmateDimensions.BarCornerRadius),
        color = MaterialTheme.colorScheme.surface,
        border = BorderStroke(ChalkmateDimensions.ToggleBorderStroke, MaterialTheme.colorScheme.outlineVariant),
    ) {
        Column(
            modifier = Modifier.padding(ChalkmateDimensions.ErrorCardPadding),
            verticalArrangement = Arrangement.spacedBy(ChalkmateDimensions.ErrorCardSpacing),
        ) {
            Text(
                text = stringResource(labelRes),
                style = MaterialTheme.typography.labelLarge,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            Text(
                text = boardTitle,
                style = MaterialTheme.typography.titleLarge,
                color = MaterialTheme.colorScheme.onSurface,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.semantics { heading() },
            )
            BoardSummaryDetails(pageCount = pageCount, format = format)
            Text(
                text = stringResource(offlineRes),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }
}

@Composable
private fun BoardSummaryDetails(pageCount: Int, format: ShareFormat) {
    when (format) {
        ShareFormat.PDF -> {
            Text(
                text = pluralStringResource(R.plurals.share_page_count, pageCount, pageCount),
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            Text(
                text = stringResource(R.string.share_paper_summary),
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }

        ShareFormat.PNG -> Text(
            text = stringResource(R.string.share_png_summary),
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )

        ShareFormat.BACKUP -> {
            Text(
                text = pluralStringResource(R.plurals.share_page_count, pageCount, pageCount),
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            Text(
                text = stringResource(R.string.share_backup_summary),
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }
}

@Composable
private fun ExportPrimaryButton(format: ShareFormat, enabled: Boolean, onClick: () -> Unit) {
    val icon = when (format) {
        ShareFormat.PDF -> ChalkmateIcons.Share
        ShareFormat.PNG -> ChalkmateIcons.ExportImage
        ShareFormat.BACKUP -> ChalkmateIcons.Backup
    }
    val labelRes = when (format) {
        ShareFormat.PDF -> R.string.share_action_export
        ShareFormat.PNG -> R.string.share_action_export_png
        ShareFormat.BACKUP -> R.string.share_action_export_backup
    }
    Button(
        onClick = onClick,
        enabled = enabled,
        modifier = Modifier
            .fillMaxWidth()
            .sizeIn(minHeight = ChalkmateDimensions.TouchTargetMin),
    ) {
        Icon(
            imageVector = icon,
            contentDescription = null,
            modifier = Modifier.size(ChalkmateDimensions.IconSize),
        )
        Spacer(modifier = Modifier.width(ChalkmateDimensions.BarPadding))
        Text(text = stringResource(labelRes))
    }
}
