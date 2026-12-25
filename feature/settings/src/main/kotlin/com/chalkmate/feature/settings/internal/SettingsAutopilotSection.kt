package com.chalkmate.feature.settings.internal

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.sizeIn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.Button
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.input.KeyboardType
import com.chalkmate.core.designsystem.ChalkmateDimensions
import com.chalkmate.feature.settings.R
import com.chalkmate.feature.settings.api.GatewaySaveStatus

@Suppress("LongParameterList")
@Composable
internal fun AutopilotGatewaySection(
    gatewayBaseUrl: String?,
    gatewayUrlInput: String,
    isSaving: Boolean,
    saveStatus: GatewaySaveStatus?,
    errorMessage: String?,
    onInputChanged: (String) -> Unit,
    onSaveClick: () -> Unit,
    onClearClick: () -> Unit,
) {
    Column(
        modifier = Modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(ChalkmateDimensions.ErrorCardSpacing),
    ) {
        Text(
            text = stringResource(R.string.settings_section_autopilot),
            style = MaterialTheme.typography.titleSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.semantics { heading() },
        )
        Surface(
            modifier = Modifier.fillMaxWidth(),
            shape = RoundedCornerShape(ChalkmateDimensions.BarCornerRadius),
            color = MaterialTheme.colorScheme.surface,
        ) {
            AutopilotGatewayCardContent(
                gatewayBaseUrl = gatewayBaseUrl,
                gatewayUrlInput = gatewayUrlInput,
                isSaving = isSaving,
                saveStatus = saveStatus,
                errorMessage = errorMessage,
                onInputChanged = onInputChanged,
                onSaveClick = onSaveClick,
                onClearClick = onClearClick,
            )
        }
    }
}

@Suppress("LongParameterList")
@Composable
private fun AutopilotGatewayCardContent(
    gatewayBaseUrl: String?,
    gatewayUrlInput: String,
    isSaving: Boolean,
    saveStatus: GatewaySaveStatus?,
    errorMessage: String?,
    onInputChanged: (String) -> Unit,
    onSaveClick: () -> Unit,
    onClearClick: () -> Unit,
) {
    val isError = saveStatus == GatewaySaveStatus.ERROR
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(
                horizontal = ChalkmateDimensions.ListItemHorizontalPadding,
                vertical = ChalkmateDimensions.SheetVerticalPadding,
            ),
        verticalArrangement = Arrangement.spacedBy(ChalkmateDimensions.ErrorCardSpacing),
    ) {
        OutlinedTextField(
            value = gatewayUrlInput,
            onValueChange = onInputChanged,
            enabled = !isSaving,
            singleLine = true,
            isError = isError,
            label = { Text(text = stringResource(R.string.settings_autopilot_gateway_label)) },
            placeholder = { Text(text = stringResource(R.string.settings_autopilot_gateway_placeholder)) },
            supportingText = {
                Text(
                    text = if (isError) {
                        errorMessage ?: stringResource(R.string.settings_autopilot_gateway_error_generic)
                    } else {
                        stringResource(R.string.settings_autopilot_gateway_help)
                    },
                )
            },
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Uri),
            modifier = Modifier.fillMaxWidth(),
        )
        GatewayActionsRow(
            canClear = !isSaving && (gatewayBaseUrl != null || gatewayUrlInput.isNotBlank()),
            canSave = !isSaving,
            onSaveClick = onSaveClick,
            onClearClick = onClearClick,
        )
        GatewayStatusLine(saveStatus = saveStatus, errorMessage = errorMessage)
    }
}

@Composable
private fun GatewayActionsRow(canClear: Boolean, canSave: Boolean, onSaveClick: () -> Unit, onClearClick: () -> Unit) {
    Row(horizontalArrangement = Arrangement.spacedBy(ChalkmateDimensions.BarItemSpacing)) {
        Button(
            onClick = onSaveClick,
            enabled = canSave,
            modifier = Modifier.sizeIn(
                minWidth = ChalkmateDimensions.TouchTargetMin,
                minHeight = ChalkmateDimensions.TouchTargetMin,
            ),
        ) {
            Text(text = stringResource(R.string.settings_autopilot_gateway_save))
        }
        OutlinedButton(
            onClick = onClearClick,
            enabled = canClear,
            modifier = Modifier.sizeIn(
                minWidth = ChalkmateDimensions.TouchTargetMin,
                minHeight = ChalkmateDimensions.TouchTargetMin,
            ),
        ) {
            Text(text = stringResource(R.string.settings_autopilot_gateway_clear))
        }
    }
}

@Composable
private fun GatewayStatusLine(saveStatus: GatewaySaveStatus?, errorMessage: String?) {
    if (saveStatus == null) return
    val text = when (saveStatus) {
        GatewaySaveStatus.SAVED -> stringResource(R.string.settings_autopilot_gateway_saved)
        GatewaySaveStatus.CLEARED -> stringResource(R.string.settings_autopilot_gateway_cleared)
        GatewaySaveStatus.ERROR -> errorMessage ?: stringResource(R.string.settings_autopilot_gateway_error_generic)
    }
    val color = if (saveStatus == GatewaySaveStatus.ERROR) {
        MaterialTheme.colorScheme.error
    } else {
        MaterialTheme.colorScheme.onSurfaceVariant
    }
    Text(
        text = text,
        style = MaterialTheme.typography.bodyMedium,
        color = color,
        modifier = Modifier.semantics { liveRegion = LiveRegionMode.Polite },
    )
}
