package com.chalkmate.feature.board.internal

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.sizeIn
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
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
import com.chalkmate.core.domain.api.HandwritingLanguage
import com.chalkmate.core.model.ShapeKind
import com.chalkmate.feature.board.R
import com.chalkmate.feature.board.api.BoardUiState
import com.chalkmate.feature.board.api.ClipboardFeedback
import com.chalkmate.feature.board.api.HandwritingFeedback
import com.chalkmate.feature.board.api.PdfImportFeedback
import com.chalkmate.feature.board.api.RotationFeedback
import com.chalkmate.feature.board.api.ShapeSnapFeedback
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
private const val ACTION_PROMPT_DURATION_MS = 6_000L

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
    isImportingPdf: Boolean = false,
    pdfImportFeedback: PdfImportFeedback? = null,
    clipboardFeedback: ClipboardFeedback? = null,
    onPdfImportFeedbackShown: () -> Unit = {},
    onClipboardFeedbackShown: () -> Unit = {},
    shapeSnapFeedback: ShapeSnapFeedback? = null,
    onShapeSnapFeedbackShown: () -> Unit = {},
    isCheckingHandwritingModel: Boolean = false,
    handwritingFeedback: HandwritingFeedback? = null,
    onHandwritingFeedbackShown: () -> Unit = {},
    onOpenSettingsClick: () -> Unit = {},
    rotationFeedback: RotationFeedback? = null,
    onRotationFeedbackShown: () -> Unit = {},
) {
    val hasAny = deletedPageNumber != null ||
        showStylusOnlyHint ||
        showPageJumpAnnouncement ||
        isImportingPdf ||
        pdfImportFeedback != null ||
        clipboardFeedback != null ||
        shapeSnapFeedback != null ||
        isCheckingHandwritingModel ||
        handwritingFeedback != null ||
        rotationFeedback != null
    if (!hasAny) return
    val margin = ChalkmateDimensions.AnnouncementMargin
    val spacing = ChalkmateDimensions.BarItemSpacing

    Column(
        modifier = modifier.padding(margin),
        verticalArrangement = Arrangement.spacedBy(spacing),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        BoardCoreAnnouncementPills(
            deletedPageNumber, showStylusOnlyHint, showPageJumpAnnouncement, pageNumber, pageCount, itemCount,
            onDeletedPageAnnouncementShown, onStylusOnlyHintDismissed, onPageJumpAnnouncementShown,
        )
        BoardClassroomV2AnnouncementPills(
            isImportingPdf = isImportingPdf,
            pdfImportFeedback = pdfImportFeedback,
            clipboardFeedback = clipboardFeedback,
            onPdfImportFeedbackShown = onPdfImportFeedbackShown,
            onClipboardFeedbackShown = onClipboardFeedbackShown,
        )
        BoardShapeSnapAnnouncementPill(
            feedback = shapeSnapFeedback,
            onShown = onShapeSnapFeedbackShown,
        )
        if (isCheckingHandwritingModel) {
            BoardAnnouncementPill(text = stringResource(R.string.board_handwriting_checking_model_announcement))
        }
        BoardHandwritingAnnouncementPill(
            feedback = handwritingFeedback,
            onShown = onHandwritingFeedbackShown,
            onOpenSettingsClick = onOpenSettingsClick,
        )
        BoardRotationAnnouncementPill(
            feedback = rotationFeedback,
            onShown = onRotationFeedbackShown,
        )
    }
}

@Composable
private fun BoardRotationAnnouncementPill(feedback: RotationFeedback?, onShown: () -> Unit) {
    if (feedback == null) return
    LaunchedEffect(feedback) {
        delay(ANNOUNCEMENT_DURATION_MS)
        onShown()
    }
    val text = when (feedback) {
        is RotationFeedback.Rotated -> stringResource(R.string.board_rotate_announcement, feedback.angleDegrees)
        RotationFeedback.Reset -> stringResource(R.string.board_rotate_reset_announcement)
    }
    BoardAnnouncementPill(text = text)
}

@Composable
private fun BoardHandwritingAnnouncementPill(
    feedback: HandwritingFeedback?,
    onShown: () -> Unit,
    onOpenSettingsClick: () -> Unit,
) {
    if (feedback == null) return
    val durationMs = if (feedback is HandwritingFeedback.ModelNotDownloaded) {
        ACTION_PROMPT_DURATION_MS
    } else {
        ANNOUNCEMENT_DURATION_MS
    }
    LaunchedEffect(feedback) {
        delay(durationMs)
        onShown()
    }
    when (feedback) {
        HandwritingFeedback.Converted ->
            BoardAnnouncementPill(text = stringResource(R.string.board_handwriting_converted_announcement))

        HandwritingFeedback.Unrecognized ->
            BoardAnnouncementPill(text = stringResource(R.string.board_handwriting_unrecognized_announcement))

        is HandwritingFeedback.ModelNotDownloaded ->
            BoardModelMissingPromptPill(
                language = feedback.language,
                onOpenSettingsClick = {
                    onShown()
                    onOpenSettingsClick()
                },
            )
    }
}

@Composable
private fun BoardModelMissingPromptPill(language: HandwritingLanguage, onOpenSettingsClick: () -> Unit) {
    val colors = ChalkmateTheme.colors
    val langLabel = stringResource(
        when (language) {
            HandwritingLanguage.ENGLISH -> R.string.board_handwriting_lang_english
            HandwritingLanguage.HINDI -> R.string.board_handwriting_lang_hindi
        },
    )
    Surface(
        color = colors.board.selectionIndicator,
        contentColor = colors.board.toolbarSurface,
        shape = RoundedCornerShape(ChalkmateDimensions.BarCornerRadius),
        shadowElevation = ChalkmateDimensions.AnnouncementElevation,
    ) {
        Row(
            modifier = Modifier.padding(
                start = ChalkmateDimensions.AnnouncementHorizontalPadding,
                end = ChalkmateDimensions.BarPadding,
                top = ChalkmateDimensions.BarPadding,
                bottom = ChalkmateDimensions.BarPadding,
            ),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(ChalkmateDimensions.BarItemSpacing),
        ) {
            Text(
                text = stringResource(R.string.board_handwriting_model_missing_prompt, langLabel),
                style = MaterialTheme.typography.labelLarge,
                modifier = Modifier
                    .weight(1f, fill = false)
                    .semantics { liveRegion = LiveRegionMode.Polite },
            )
            TextButton(
                onClick = onOpenSettingsClick,
                modifier = Modifier.sizeIn(
                    minWidth = ChalkmateDimensions.TouchTargetMin,
                    minHeight = ChalkmateDimensions.TouchTargetMin,
                ),
            ) {
                Text(
                    text = stringResource(R.string.board_action_settings),
                    style = MaterialTheme.typography.labelLarge,
                    color = colors.board.toolbarSurface,
                    maxLines = 1,
                )
            }
        }
    }
}

@Composable
private fun BoardShapeSnapAnnouncementPill(feedback: ShapeSnapFeedback?, onShown: () -> Unit) {
    if (feedback == null) return
    LaunchedEffect(feedback) {
        delay(ANNOUNCEMENT_DURATION_MS)
        onShown()
    }
    val text = when (feedback) {
        is ShapeSnapFeedback.Snapped -> stringResource(
            R.string.board_snap_success_announcement,
            stringResource(shapeLabelRes(feedback.shapeKind)),
        )

        ShapeSnapFeedback.Unrecognized -> stringResource(R.string.board_snap_unrecognized_announcement)
    }
    BoardAnnouncementPill(text = text)
}

private fun shapeLabelRes(kind: ShapeKind): Int = when (kind) {
    ShapeKind.LINE -> R.string.board_shape_line
    ShapeKind.ARROW -> R.string.board_shape_arrow
    ShapeKind.RECTANGLE -> R.string.board_shape_rectangle
    ShapeKind.ELLIPSE -> R.string.board_shape_ellipse
    ShapeKind.TRIANGLE -> R.string.board_shape_triangle
}

@Suppress("LongParameterList")
@Composable
private fun BoardCoreAnnouncementPills(
    deletedPageNumber: Int?,
    showStylusOnlyHint: Boolean,
    showPageJumpAnnouncement: Boolean,
    pageNumber: Int,
    pageCount: Int,
    itemCount: Int,
    onDeletedPageAnnouncementShown: () -> Unit,
    onStylusOnlyHintDismissed: () -> Unit,
    onPageJumpAnnouncementShown: () -> Unit,
) {
    if (deletedPageNumber != null) {
        LaunchedEffect(deletedPageNumber) {
            delay(ANNOUNCEMENT_DURATION_MS)
            onDeletedPageAnnouncementShown()
        }
        BoardAnnouncementPill(text = stringResource(R.string.board_page_deleted_announcement, deletedPageNumber))
    }
    if (showStylusOnlyHint) {
        LaunchedEffect(showStylusOnlyHint) {
            delay(ANNOUNCEMENT_DURATION_MS)
            onStylusOnlyHintDismissed()
        }
        BoardAnnouncementPill(text = stringResource(R.string.board_stylus_only_hint))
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

@Composable
private fun BoardClassroomV2AnnouncementPills(
    isImportingPdf: Boolean,
    pdfImportFeedback: PdfImportFeedback?,
    clipboardFeedback: ClipboardFeedback?,
    onPdfImportFeedbackShown: () -> Unit,
    onClipboardFeedbackShown: () -> Unit,
) {
    if (isImportingPdf) {
        BoardAnnouncementPill(text = stringResource(R.string.board_pdf_importing_announcement))
    }
    if (pdfImportFeedback != null) {
        LaunchedEffect(pdfImportFeedback) {
            delay(ANNOUNCEMENT_DURATION_MS)
            onPdfImportFeedbackShown()
        }
        val text = when (pdfImportFeedback) {
            is PdfImportFeedback.Imported -> if (pdfImportFeedback.truncated) {
                stringResource(
                    R.string.board_pdf_import_truncated_announcement,
                    pdfImportFeedback.importedCount,
                    pdfImportFeedback.totalSourcePages,
                )
            } else {
                pluralStringResource(
                    R.plurals.board_pdf_import_success_announcement,
                    pdfImportFeedback.importedCount,
                    pdfImportFeedback.importedCount,
                )
            }

            PdfImportFeedback.Failed -> stringResource(R.string.board_pdf_import_failed_announcement)
        }
        BoardAnnouncementPill(text = text)
    }
    if (clipboardFeedback != null) {
        LaunchedEffect(clipboardFeedback) {
            delay(ANNOUNCEMENT_DURATION_MS)
            onClipboardFeedbackShown()
        }
        val text = when (clipboardFeedback) {
            is ClipboardFeedback.Copied -> pluralStringResource(
                R.plurals.board_clipboard_copied_announcement,
                clipboardFeedback.count,
                clipboardFeedback.count,
            )

            is ClipboardFeedback.Pasted -> pluralStringResource(
                R.plurals.board_clipboard_pasted_announcement,
                clipboardFeedback.count,
                clipboardFeedback.count,
            )
        }
        BoardAnnouncementPill(text = text)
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
