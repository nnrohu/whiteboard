package com.chalkmate.feature.settings.internal

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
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
    healthUi: AutopilotGatewayHealthUi,
    onInputChanged: (String) -> Unit,
    onSaveClick: () -> Unit,
    onClearClick: () -> Unit,
    onTestConnectionClick: () -> Unit,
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
                healthUi = healthUi,
                onInputChanged = onInputChanged,
                onSaveClick = onSaveClick,
                onClearClick = onClearClick,
                onTestConnectionClick = onTestConnectionClick,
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
    healthUi: AutopilotGatewayHealthUi,
    onInputChanged: (String) -> Unit,
    onSaveClick: () -> Unit,
    onClearClick: () -> Unit,
    onTestConnectionClick: () -> Unit,
) {
    val isError = saveStatus == GatewaySaveStatus.ERROR
    val isBusy = isSaving || healthUi.isChecking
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
            enabled = !isBusy,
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
            canClear = !isBusy && (gatewayBaseUrl != null || gatewayUrlInput.isNotBlank()),
            canSave = !isBusy,
            canTest = !isBusy && gatewayUrlInput.isNotBlank(),
            onSaveClick = onSaveClick,
            onClearClick = onClearClick,
            onTestConnectionClick = onTestConnectionClick,
        )
        GatewayStatusLine(saveStatus = saveStatus, errorMessage = errorMessage)
        GatewayHealthLine(healthUi = healthUi)
    }
}

@Suppress("LongParameterList")
@Composable
private fun GatewayActionsRow(
    canClear: Boolean,
    canSave: Boolean,
    canTest: Boolean,
    onSaveClick: () -> Unit,
    onClearClick: () -> Unit,
    onTestConnectionClick: () -> Unit,
) {
    FlowRow(
        horizontalArrangement = Arrangement.spacedBy(ChalkmateDimensions.BarItemSpacing),
        verticalArrangement = Arrangement.spacedBy(ChalkmateDimensions.BarItemSpacing),
    ) {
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
            onClick = onTestConnectionClick,
            enabled = canTest,
            modifier = Modifier.sizeIn(
                minWidth = ChalkmateDimensions.TouchTargetMin,
                minHeight = ChalkmateDimensions.TouchTargetMin,
            ),
        ) {
            Text(text = stringResource(R.string.settings_autopilot_gateway_test))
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

@Composable
private fun GatewayHealthLine(healthUi: AutopilotGatewayHealthUi) {
    val text = when {
        healthUi.isChecking -> stringResource(R.string.settings_autopilot_gateway_testing)

        healthUi.provider != null && healthUi.schemaVersion != null -> stringResource(
            R.string.settings_autopilot_gateway_health_ok,
            healthUi.provider,
            healthUi.schemaVersion,
        )

        healthUi.errorMessage != null -> healthUi.errorMessage

        else -> return
    }
    val color = if (healthUi.errorMessage != null && !healthUi.isChecking) {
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
