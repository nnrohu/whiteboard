package com.chalkmate.feature.board.internal

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.sizeIn
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.TextRange
import androidx.compose.ui.text.input.TextFieldValue
import com.chalkmate.core.designsystem.ChalkmateDimensions
import com.chalkmate.core.designsystem.ChalkmateIcons
import com.chalkmate.core.model.CanvasOp
import com.chalkmate.core.model.PageId
import com.chalkmate.feature.board.R

@Composable
internal fun EditPageTitleIconButton(pageNumber: Int, tint: Color, onClick: () -> Unit) {
    IconButton(
        onClick = onClick,
        modifier = Modifier.sizeIn(
            minWidth = ChalkmateDimensions.TouchTargetMin,
            minHeight = ChalkmateDimensions.TouchTargetMin,
        ),
    ) {
        Icon(
            imageVector = ChalkmateIcons.EditTitle,
            contentDescription = stringResource(R.string.board_page_edit_title_description, pageNumber),
            tint = tint,
            modifier = Modifier.size(ChalkmateDimensions.IconSize),
        )
    }
}

private const val REORDER_DISABLED_ALPHA = 0.38f

@Suppress("LongParameterList")
@Composable
internal fun PageReorderButtons(
    pageNumber: Int,
    canMoveUp: Boolean,
    canMoveDown: Boolean,
    tint: Color,
    onMoveUp: () -> Unit,
    onMoveDown: () -> Unit,
) {
    val targetMin = ChalkmateDimensions.TouchTargetMin
    val disabledTint = tint.copy(alpha = REORDER_DISABLED_ALPHA)
    IconButton(
        onClick = onMoveUp,
        enabled = canMoveUp,
        modifier = Modifier.sizeIn(minWidth = targetMin, minHeight = targetMin),
    ) {
        Icon(
            imageVector = ChalkmateIcons.MoveUp,
            contentDescription = stringResource(R.string.board_page_move_up_description, pageNumber),
            tint = if (canMoveUp) tint else disabledTint,
            modifier = Modifier.size(ChalkmateDimensions.IconSize),
        )
    }
    IconButton(
        onClick = onMoveDown,
        enabled = canMoveDown,
        modifier = Modifier.sizeIn(minWidth = targetMin, minHeight = targetMin),
    ) {
        Icon(
            imageVector = ChalkmateIcons.MoveDown,
            contentDescription = stringResource(R.string.board_page_move_down_description, pageNumber),
            tint = if (canMoveDown) tint else disabledTint,
            modifier = Modifier.size(ChalkmateDimensions.IconSize),
        )
    }
}

@Composable
internal fun EditPageTitleDialog(
    pageId: PageId,
    pageNumber: Int,
    currentTitle: String?,
    onSave: (String?) -> Unit,
    onDismiss: () -> Unit,
) {
    val targetMin = ChalkmateDimensions.TouchTargetMin
    val initialText = currentTitle.orEmpty()
    val focusRequester = remember { FocusRequester() }
    var textFieldValue by remember(pageId) {
        mutableStateOf(
            TextFieldValue(
                text = initialText,
                selection = TextRange(0, initialText.length),
            ),
        )
    }

    val normalizedDraft = normalizePageTitle(textFieldValue.text)
    val validationError = validatePageTitle(
        normalized = normalizedDraft,
        fallbackMessage = stringResource(R.string.board_page_title_error_invalid, CanvasOp.BOARD_TITLE_MAX_CODE_POINTS),
    )
    val canClear = !currentTitle.isNullOrBlank()
    val canSave = validationError == null

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(text = stringResource(R.string.board_page_title_dialog_title, pageNumber)) },
        text = {
            PageTitleTextField(
                textFieldValue = textFieldValue,
                validationError = validationError,
                focusRequester = focusRequester,
                onValueChange = { textFieldValue = it },
            )
        },
        confirmButton = {
            DialogActionButton(
                label = stringResource(R.string.board_page_title_action_save),
                enabled = canSave,
                minTarget = targetMin,
                onClick = {
                    onSave(normalizedDraft)
                    onDismiss()
                },
            )
        },
        dismissButton = {
            PageTitleDismissButtons(
                canClear = canClear,
                minTarget = targetMin,
                onClear = {
                    onSave(null)
                    onDismiss()
                },
                onCancel = onDismiss,
            )
        },
    )
}

@Composable
private fun PageTitleDismissButtons(
    canClear: Boolean,
    minTarget: androidx.compose.ui.unit.Dp,
    onClear: () -> Unit,
    onCancel: () -> Unit,
) {
    Row(horizontalArrangement = Arrangement.spacedBy(ChalkmateDimensions.BarItemSpacing)) {
        DialogActionButton(
            label = stringResource(R.string.board_page_title_action_clear),
            enabled = canClear,
            minTarget = minTarget,
            onClick = onClear,
        )
        DialogActionButton(
            label = stringResource(R.string.board_page_title_action_cancel),
            enabled = true,
            minTarget = minTarget,
            onClick = onCancel,
        )
    }
}

@Composable
private fun DialogActionButton(
    label: String,
    enabled: Boolean,
    minTarget: androidx.compose.ui.unit.Dp,
    onClick: () -> Unit,
) {
    TextButton(
        onClick = onClick,
        enabled = enabled,
        modifier = Modifier.sizeIn(minWidth = minTarget, minHeight = minTarget),
    ) {
        Text(text = label)
    }
}

@Composable
private fun PageTitleTextField(
    textFieldValue: TextFieldValue,
    validationError: String?,
    focusRequester: FocusRequester,
    onValueChange: (TextFieldValue) -> Unit,
) {
    LaunchedEffect(Unit) {
        focusRequester.requestFocus()
    }
    val codePoints = textFieldValue.text.codePointCount(0, textFieldValue.text.length)
    OutlinedTextField(
        value = textFieldValue,
        onValueChange = onValueChange,
        label = { Text(text = stringResource(R.string.board_page_title_field_label)) },
        singleLine = true,
        isError = validationError != null,
        supportingText = {
            Column(verticalArrangement = Arrangement.spacedBy(ChalkmateDimensions.BarItemSpacing)) {
                if (validationError != null) {
                    Text(text = validationError)
                }
                Text(
                    text = stringResource(
                        R.string.board_page_title_counter,
                        codePoints,
                        CanvasOp.BOARD_TITLE_MAX_CODE_POINTS,
                    ),
                )
            }
        },
        modifier = Modifier
            .fillMaxWidth()
            .focusRequester(focusRequester),
    )
}

private fun normalizePageTitle(rawTitle: String): String? = rawTitle.trim().ifEmpty { null }

private fun validatePageTitle(normalized: String?, fallbackMessage: String): String? {
    if (normalized == null) return null
    return try {
        CanvasOp.requireValidBoardTitle(normalized)
        null
    } catch (e: IllegalArgumentException) {
        e.message ?: fallbackMessage
    }
}
