package com.chalkmate.feature.settings.internal

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.sizeIn
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import com.chalkmate.core.designsystem.ChalkmateDimensions
import com.chalkmate.core.designsystem.ChalkmateIcons
import com.chalkmate.core.domain.api.HandwritingLanguage
import com.chalkmate.core.domain.api.HandwritingModelState
import com.chalkmate.feature.settings.R

@Suppress("LongParameterList")
@Composable
internal fun HandwritingSection(
    selectedLanguage: HandwritingLanguage,
    modelStates: Map<HandwritingLanguage, HandwritingModelState>,
    onLanguageSelected: (HandwritingLanguage) -> Unit,
    onDownloadModel: (HandwritingLanguage) -> Unit,
    onDeleteModel: (HandwritingLanguage) -> Unit,
) {
    Column(
        modifier = Modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(ChalkmateDimensions.ErrorCardSpacing),
    ) {
        Text(
            text = stringResource(R.string.settings_section_handwriting),
            style = MaterialTheme.typography.titleSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.semantics { heading() },
        )
        Text(
            text = stringResource(R.string.settings_handwriting_language_label),
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        HandwritingLanguageCard(selectedLanguage, onLanguageSelected)
        Text(
            text = stringResource(R.string.settings_handwriting_models_label),
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        HandwritingModelsCard(modelStates, onDownloadModel, onDeleteModel)
        Text(
            text = stringResource(R.string.settings_handwriting_privacy_note),
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
}

@Composable
private fun HandwritingLanguageCard(
    selectedLanguage: HandwritingLanguage,
    onLanguageSelected: (HandwritingLanguage) -> Unit,
) {
    Surface(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(ChalkmateDimensions.BarCornerRadius),
        color = MaterialTheme.colorScheme.surface,
    ) {
        Column(modifier = Modifier.selectableGroup()) {
            HandwritingLanguage.entries.forEachIndexed { index, language ->
                if (index > 0) HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                HandwritingLanguageRow(
                    label = handwritingLanguageLabel(language),
                    selected = selectedLanguage == language,
                    onClick = { onLanguageSelected(language) },
                )
            }
        }
    }
}

@Composable
private fun HandwritingLanguageRow(label: String, selected: Boolean, onClick: () -> Unit) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .sizeIn(minHeight = ChalkmateDimensions.TouchTargetMin)
            .selectable(selected = selected, onClick = onClick, role = Role.RadioButton)
            .padding(
                horizontal = ChalkmateDimensions.ListItemHorizontalPadding,
                vertical = ChalkmateDimensions.ListItemVerticalPadding,
            ),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Icon(
            imageVector = ChalkmateIcons.HandwritingToText,
            contentDescription = null,
            tint = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.size(ChalkmateDimensions.IconSize),
        )
        Spacer(modifier = Modifier.width(ChalkmateDimensions.ListItemHorizontalPadding))
        Text(
            text = label,
            style = MaterialTheme.typography.bodyLarge,
            color = MaterialTheme.colorScheme.onSurface,
            modifier = Modifier.weight(1f),
        )
        Spacer(modifier = Modifier.width(ChalkmateDimensions.ListItemHorizontalPadding))
        RadioButton(selected = selected, onClick = null)
    }
}

@Composable
private fun HandwritingModelsCard(
    modelStates: Map<HandwritingLanguage, HandwritingModelState>,
    onDownloadModel: (HandwritingLanguage) -> Unit,
    onDeleteModel: (HandwritingLanguage) -> Unit,
) {
    Surface(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(ChalkmateDimensions.BarCornerRadius),
        color = MaterialTheme.colorScheme.surface,
    ) {
        Column {
            HandwritingLanguage.entries.forEachIndexed { index, language ->
                if (index > 0) HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                HandwritingModelRow(
                    language = language,
                    state = modelStates[language] ?: HandwritingModelState.NotDownloaded,
                    onDownload = { onDownloadModel(language) },
                    onDelete = { onDeleteModel(language) },
                )
            }
        }
    }
}

@Composable
private fun HandwritingModelRow(
    language: HandwritingLanguage,
    state: HandwritingModelState,
    onDownload: () -> Unit,
    onDelete: () -> Unit,
) {
    val label = handwritingLanguageLabel(language)
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .sizeIn(minHeight = ChalkmateDimensions.TouchTargetMin)
            .padding(
                horizontal = ChalkmateDimensions.ListItemHorizontalPadding,
                vertical = ChalkmateDimensions.ListItemVerticalPadding,
            ),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(
            modifier = Modifier.weight(1f),
            verticalArrangement = Arrangement.spacedBy(ChalkmateDimensions.BarItemSpacing),
        ) {
            Text(
                text = stringResource(R.string.settings_handwriting_pack_size, label),
                style = MaterialTheme.typography.bodyLarge,
                color = MaterialTheme.colorScheme.onSurface,
            )
            Text(
                text = stringResource(modelStateStringRes(state)),
                style = MaterialTheme.typography.bodyMedium,
                color = if (state == HandwritingModelState.DownloadFailed) {
                    MaterialTheme.colorScheme.error
                } else {
                    MaterialTheme.colorScheme.onSurfaceVariant
                },
            )
        }
        Spacer(modifier = Modifier.width(ChalkmateDimensions.ListItemHorizontalPadding))
        HandwritingModelAction(label = label, state = state, onDownload = onDownload, onDelete = onDelete)
    }
}

@Composable
private fun HandwritingModelAction(
    label: String,
    state: HandwritingModelState,
    onDownload: () -> Unit,
    onDelete: () -> Unit,
) {
    val targetMin = ChalkmateDimensions.TouchTargetMin
    val iconSize = ChalkmateDimensions.IconSize
    when (state) {
        HandwritingModelState.Checking,
        HandwritingModelState.Downloading,
        -> CircularProgressIndicator(modifier = Modifier.size(iconSize))

        HandwritingModelState.Ready -> IconButton(
            onClick = onDelete,
            modifier = Modifier.sizeIn(minWidth = targetMin, minHeight = targetMin),
        ) {
            Icon(
                imageVector = ChalkmateIcons.DeletePage,
                contentDescription = stringResource(R.string.settings_handwriting_action_delete, label),
                tint = MaterialTheme.colorScheme.error,
                modifier = Modifier.size(iconSize),
            )
        }

        HandwritingModelState.NotDownloaded,
        HandwritingModelState.DownloadFailed,
        -> IconButton(
            onClick = onDownload,
            modifier = Modifier.sizeIn(minWidth = targetMin, minHeight = targetMin),
        ) {
            Icon(
                imageVector = ChalkmateIcons.ModelDownload,
                contentDescription = stringResource(R.string.settings_handwriting_action_download, label),
                tint = MaterialTheme.colorScheme.primary,
                modifier = Modifier.size(iconSize),
            )
        }
    }
}

@Composable
private fun handwritingLanguageLabel(language: HandwritingLanguage): String = stringResource(
    when (language) {
        HandwritingLanguage.ENGLISH -> R.string.settings_handwriting_language_english
        HandwritingLanguage.HINDI -> R.string.settings_handwriting_language_hindi
    },
)

private fun modelStateStringRes(state: HandwritingModelState): Int = when (state) {
    HandwritingModelState.Checking -> R.string.settings_handwriting_state_checking
    HandwritingModelState.NotDownloaded -> R.string.settings_handwriting_state_not_downloaded
    HandwritingModelState.Downloading -> R.string.settings_handwriting_state_downloading
    HandwritingModelState.Ready -> R.string.settings_handwriting_state_ready
    HandwritingModelState.DownloadFailed -> R.string.settings_handwriting_state_failed
}
