package com.chalkmate.feature.share.api

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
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
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Scaffold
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
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextOverflow
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.chalkmate.core.designsystem.ChalkmateDimensions
import com.chalkmate.core.designsystem.ChalkmateIcons
import com.chalkmate.core.domain.api.ExportedPdf
import com.chalkmate.feature.share.R

/**
 * Stateful entry binding [ShareViewModel] into [ShareScreen] (`S5-09`).
 *
 * Emits [onSharePdf] once whenever [ShareUiState.pendingShare] becomes non-null, then clears it
 * via [ShareViewModel.onShareHandled] so configuration changes never re-open the share sheet.
 */
@Composable
fun ShareRoute(
    onBackClick: () -> Unit,
    onSharePdf: (ExportedPdf) -> Unit,
    modifier: Modifier = Modifier,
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
    ShareScreen(
        uiState = uiState,
        onExportClick = viewModel::onExportClicked,
        onRetryClick = viewModel::onRetryClicked,
        onBackClick = onBackClick,
        modifier = modifier,
    )
}

/**
 * Stateless offline Notes PDF export screen (`S5-09`, `PDF2`, `PDF3`, `X1`).
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ShareScreen(
    uiState: ShareUiState,
    onExportClick: () -> Unit,
    onRetryClick: () -> Unit,
    onBackClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Scaffold(
        modifier = modifier.fillMaxSize(),
        containerColor = MaterialTheme.colorScheme.background,
        contentWindowInsets = WindowInsets.safeDrawing,
        topBar = { ShareTopBar(onBackClick = onBackClick) },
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
                    onExportClick = onExportClick,
                    onRetryClick = onRetryClick,
                )
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun ShareTopBar(onBackClick: () -> Unit) {
    Column(modifier = Modifier.fillMaxWidth()) {
        TopAppBar(
            title = {
                Text(
                    text = stringResource(R.string.share_title),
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

@Composable
private fun ShareBody(uiState: ShareUiState, onExportClick: () -> Unit, onRetryClick: () -> Unit) {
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
        BoardSummaryCard(boardTitle = boardTitle, pageCount = uiState.pageCount)
    }

    if (uiState.isExporting) {
        ShareProgressCard(message = stringResource(R.string.share_exporting_message))
    }

    if (errorKind != null) {
        ShareErrorCard(
            errorKind = errorKind,
            hasBoardSummary = showSummary,
            onRetryClick = onRetryClick,
        )
    }

    ExportPrimaryButton(enabled = uiState.canExport, onClick = onExportClick)
}

@Composable
private fun BoardSummaryCard(boardTitle: String, pageCount: Int) {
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
                text = stringResource(R.string.share_board_summary_label),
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
            Text(
                text = stringResource(R.string.share_offline_note),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }
}

@Composable
private fun ShareProgressCard(message: String) {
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

@Composable
private fun ShareErrorCard(errorKind: ShareErrorKind, hasBoardSummary: Boolean, onRetryClick: () -> Unit) {
    val (titleRes, messageRes, isRetryable) = when (errorKind) {
        ShareErrorKind.CORRUPT_BOARD -> Triple(
            R.string.share_error_corrupt_title,
            R.string.share_error_corrupt_message,
            false,
        )

        ShareErrorKind.MISSING_BOARD -> Triple(
            R.string.share_error_missing_title,
            R.string.share_error_missing_message,
            false,
        )

        ShareErrorKind.EXPORT_FAILED -> if (hasBoardSummary) {
            Triple(R.string.share_error_export_title, R.string.share_error_export_message, true)
        } else {
            Triple(R.string.share_error_load_title, R.string.share_error_load_message, true)
        }
    }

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
                text = stringResource(titleRes),
                style = MaterialTheme.typography.titleMedium,
                color = MaterialTheme.colorScheme.error,
                modifier = Modifier.semantics { heading() },
            )
            Text(
                text = stringResource(messageRes),
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            if (isRetryable) {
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

@Composable
private fun ExportPrimaryButton(enabled: Boolean, onClick: () -> Unit) {
    Button(
        onClick = onClick,
        enabled = enabled,
        modifier = Modifier
            .fillMaxWidth()
            .sizeIn(minHeight = ChalkmateDimensions.TouchTargetMin),
    ) {
        Icon(
            imageVector = ChalkmateIcons.Share,
            contentDescription = null,
            modifier = Modifier.size(ChalkmateDimensions.IconSize),
        )
        Spacer(modifier = Modifier.width(ChalkmateDimensions.BarPadding))
        Text(text = stringResource(R.string.share_action_export))
    }
}
