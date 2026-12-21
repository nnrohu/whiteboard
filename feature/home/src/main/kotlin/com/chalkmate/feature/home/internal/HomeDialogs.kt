package com.chalkmate.feature.home.internal

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.sizeIn
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.MaterialTheme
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
import androidx.compose.ui.res.dimensionResource
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.TextRange
import androidx.compose.ui.text.input.TextFieldValue
import com.chalkmate.core.model.CanvasOp
import com.chalkmate.feature.home.R
import com.chalkmate.feature.home.api.DeleteBoardDialogState
import com.chalkmate.feature.home.api.RenameBoardDialogState

@Composable
internal fun RenameBoardDialog(
    state: RenameBoardDialogState,
    onDraftChange: (String) -> Unit,
    onConfirm: () -> Unit,
    onDismiss: () -> Unit,
) {
    val targetMin = dimensionResource(R.dimen.home_touch_target_min)
    val dialogSpacing = dimensionResource(R.dimen.home_dialog_spacing)
    val focusRequester = remember { FocusRequester() }
    var textFieldValue by remember(state.boardId) {
        mutableStateOf(
            TextFieldValue(
                text = state.draftTitle,
                selection = TextRange(0, state.draftTitle.length),
            ),
        )
    }

    LaunchedEffect(state.draftTitle) {
        if (textFieldValue.text != state.draftTitle) {
            textFieldValue = textFieldValue.copy(
                text = state.draftTitle,
                selection = TextRange(state.draftTitle.length),
            )
        }
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(text = stringResource(R.string.home_rename_dialog_title)) },
        text = {
            RenameTitleField(
                textFieldValue = textFieldValue,
                dialogSpacing = dialogSpacing,
                focusRequester = focusRequester,
                onValueChange = { updated ->
                    textFieldValue = truncateFieldValue(updated)
                    onDraftChange(textFieldValue.text)
                },
            )
        },
        confirmButton = {
            TextButton(
                onClick = onConfirm,
                enabled = state.canSave,
                modifier = Modifier.sizeIn(minWidth = targetMin, minHeight = targetMin),
            ) {
                Text(text = stringResource(R.string.home_action_save))
            }
        },
        dismissButton = {
            TextButton(
                onClick = onDismiss,
                modifier = Modifier.sizeIn(minWidth = targetMin, minHeight = targetMin),
            ) {
                Text(text = stringResource(R.string.home_action_cancel))
            }
        },
    )
}

private fun truncateFieldValue(updated: TextFieldValue): TextFieldValue {
    val truncated = truncateToCodePoints(updated.text)
    return updated.copy(
        text = truncated,
        selection = TextRange(
            start = updated.selection.start.coerceIn(0, truncated.length),
            end = updated.selection.end.coerceIn(0, truncated.length),
        ),
    )
}

@Composable
private fun RenameTitleField(
    textFieldValue: TextFieldValue,
    dialogSpacing: androidx.compose.ui.unit.Dp,
    focusRequester: FocusRequester,
    onValueChange: (TextFieldValue) -> Unit,
) {
    LaunchedEffect(Unit) {
        focusRequester.requestFocus()
    }
    Column(verticalArrangement = Arrangement.spacedBy(dialogSpacing)) {
        OutlinedTextField(
            value = textFieldValue,
            onValueChange = onValueChange,
            label = { Text(text = stringResource(R.string.home_rename_field_label)) },
            singleLine = true,
            supportingText = {
                Text(
                    text = stringResource(
                        R.string.home_rename_counter,
                        codePointLength(textFieldValue.text),
                        CanvasOp.BOARD_TITLE_MAX_CODE_POINTS,
                    ),
                )
            },
            modifier = Modifier
                .fillMaxWidth()
                .focusRequester(focusRequester),
        )
    }
}

@Composable
internal fun DeleteBoardDialog(state: DeleteBoardDialogState, onConfirm: () -> Unit, onDismiss: () -> Unit) {
    val targetMin = dimensionResource(R.dimen.home_touch_target_min)
    val cancelFocusRequester = remember { FocusRequester() }
    LaunchedEffect(state.boardId) {
        cancelFocusRequester.requestFocus()
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(text = stringResource(R.string.home_delete_dialog_title)) },
        text = {
            Text(
                text = pluralStringResource(
                    R.plurals.home_delete_dialog_message,
                    state.pageCount,
                    state.title,
                    state.pageCount,
                ),
            )
        },
        confirmButton = {
            TextButton(
                onClick = onConfirm,
                enabled = !state.isDeleting,
                colors = ButtonDefaults.textButtonColors(
                    contentColor = MaterialTheme.colorScheme.error,
                ),
                modifier = Modifier.sizeIn(minWidth = targetMin, minHeight = targetMin),
            ) {
                Text(text = stringResource(R.string.home_action_delete))
            }
        },
        dismissButton = {
            TextButton(
                onClick = onDismiss,
                modifier = Modifier
                    .sizeIn(minWidth = targetMin, minHeight = targetMin)
                    .focusRequester(cancelFocusRequester),
            ) {
                Text(text = stringResource(R.string.home_action_cancel))
            }
        },
    )
}
