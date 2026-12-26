package com.chalkmate.feature.settings.api

import androidx.compose.foundation.layout.Arrangement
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
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.chalkmate.core.designsystem.ChalkmateDimensions
import com.chalkmate.core.designsystem.ChalkmateIcons
import com.chalkmate.core.domain.api.HandwritingLanguage
import com.chalkmate.core.domain.api.ThemeMode
import com.chalkmate.core.model.PageBackground
import com.chalkmate.feature.settings.R
import com.chalkmate.feature.settings.internal.AutopilotGatewayHealthUi
import com.chalkmate.feature.settings.internal.AutopilotGatewaySection
import com.chalkmate.feature.settings.internal.HandwritingSection
import com.chalkmate.feature.settings.internal.StorageSection

/**
 * Stateful entry wiring [SettingsViewModel] into the stateless [SettingsScreen] (`S5-08`, `ST4`).
 */
@Composable
fun SettingsRoute(
    onBackClick: () -> Unit,
    modifier: Modifier = Modifier,
    appVersionLabel: String = "",
    viewModel: SettingsViewModel = hiltViewModel(),
) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    SettingsScreen(
        uiState = uiState,
        onThemeModeSelected = viewModel::onThemeModeSelected,
        onDefaultBackgroundSelected = viewModel::onDefaultBackgroundSelected,
        onStylusOnlyChanged = viewModel::onStylusOnlyChanged,
        onBackClick = onBackClick,
        onHandwritingLanguageSelected = viewModel::onHandwritingLanguageSelected,
        onDownloadModel = viewModel::onDownloadModel,
        onDeleteModel = viewModel::onDeleteModel,
        onClearPreviewCache = viewModel::onClearPreviewCache,
        onGatewayUrlInputChanged = viewModel::onGatewayUrlInputChanged,
        onSaveGatewayUrl = viewModel::onSaveGatewayUrl,
        onClearGatewayUrl = viewModel::onClearGatewayUrl,
        onTestGatewayConnection = viewModel::onTestGatewayConnection,
        appVersionLabel = appVersionLabel,
        modifier = modifier,
    )
}

/**
 * Stateless Settings screen (`classroom-essentials`, `BG5`, `ST1`, `ST3`, `ST4`, `HR1`, `X1`).
 */
@Suppress("LongParameterList")
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SettingsScreen(
    uiState: SettingsUiState,
    onThemeModeSelected: (ThemeMode) -> Unit,
    onDefaultBackgroundSelected: (PageBackground) -> Unit,
    onStylusOnlyChanged: (Boolean) -> Unit,
    onBackClick: () -> Unit,
    modifier: Modifier = Modifier,
    onHandwritingLanguageSelected: (HandwritingLanguage) -> Unit = {},
    onDownloadModel: (HandwritingLanguage) -> Unit = {},
    onDeleteModel: (HandwritingLanguage) -> Unit = {},
    onClearPreviewCache: () -> Unit = {},
    onGatewayUrlInputChanged: (String) -> Unit = {},
    onSaveGatewayUrl: () -> Unit = {},
    onClearGatewayUrl: () -> Unit = {},
    onTestGatewayConnection: () -> Unit = {},
    appVersionLabel: String = "",
) {
    Scaffold(
        modifier = modifier.fillMaxSize(),
        containerColor = MaterialTheme.colorScheme.background,
        contentWindowInsets = WindowInsets.safeDrawing,
        topBar = { SettingsTopBar(onBackClick = onBackClick) },
    ) { innerPadding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
                .verticalScroll(rememberScrollState())
                .padding(
                    horizontal = ChalkmateDimensions.ListItemHorizontalPadding,
                    vertical = ChalkmateDimensions.SheetVerticalPadding,
                ),
            verticalArrangement = Arrangement.spacedBy(ChalkmateDimensions.SectionSpacing),
        ) {
            ThemeSection(uiState.themeMode, onThemeModeSelected)
            DefaultBackgroundSection(uiState.defaultPageBackground, onDefaultBackgroundSelected)
            InputSection(uiState.stylusOnly, onStylusOnlyChanged)
            HandwritingSection(
                selectedLanguage = uiState.handwritingLanguage,
                modelStates = uiState.handwritingModels,
                onLanguageSelected = onHandwritingLanguageSelected,
                onDownloadModel = onDownloadModel,
                onDeleteModel = onDeleteModel,
            )
            StorageSection(
                cacheBytes = uiState.previewCacheBytes,
                isClearing = uiState.isClearingPreviewCache,
                statusMessage = uiState.previewCacheStatus,
                onClearCache = onClearPreviewCache,
            )
            AutopilotGatewaySection(
                gatewayBaseUrl = uiState.gatewayBaseUrl,
                gatewayUrlInput = uiState.gatewayUrlInput,
                isSaving = uiState.isSavingGatewayUrl,
                saveStatus = uiState.gatewaySaveStatus,
                errorMessage = uiState.gatewayErrorMessage,
                healthUi = AutopilotGatewayHealthUi(
                    isChecking = uiState.isCheckingGatewayHealth,
                    provider = uiState.gatewayHealthProvider,
                    schemaVersion = uiState.gatewayHealthSchemaVersion,
                    errorMessage = uiState.gatewayHealthErrorMessage,
                ),
                onInputChanged = onGatewayUrlInputChanged,
                onSaveClick = onSaveGatewayUrl,
                onClearClick = onClearGatewayUrl,
                onTestConnectionClick = onTestGatewayConnection,
            )
            AboutPrivacySection(appVersionLabel = appVersionLabel)
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun SettingsTopBar(onBackClick: () -> Unit) {
    Column(modifier = Modifier.fillMaxWidth()) {
        TopAppBar(
            title = {
                Text(
                    text = stringResource(R.string.settings_title),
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
                        contentDescription = stringResource(R.string.settings_action_back),
                        tint = MaterialTheme.colorScheme.onSurface,
                        modifier = Modifier.size(ChalkmateDimensions.IconSize),
                    )
                }
            },
            windowInsets = WindowInsets.safeDrawing.only(WindowInsetsSides.Top + WindowInsetsSides.Horizontal),
            colors = TopAppBarDefaults.topAppBarColors(
                containerColor = MaterialTheme.colorScheme.surface,
            ),
        )
        HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
    }
}

@Composable
private fun ThemeSection(selectedMode: ThemeMode, onThemeModeSelected: (ThemeMode) -> Unit) {
    val options = listOf(
        ThemeOption(ThemeMode.SYSTEM, R.string.settings_theme_system),
        ThemeOption(ThemeMode.LIGHT, R.string.settings_theme_light),
        ThemeOption(ThemeMode.DARK, R.string.settings_theme_dark),
    )
    SettingsSection(
        title = stringResource(R.string.settings_section_appearance),
        subtitle = stringResource(R.string.settings_theme_label),
    ) {
        Column(modifier = Modifier.selectableGroup()) {
            options.forEachIndexed { index, option ->
                if (index > 0) {
                    HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                }
                SettingsRadioRow(
                    label = stringResource(option.labelRes),
                    selected = selectedMode == option.mode,
                    onClick = { onThemeModeSelected(option.mode) },
                )
            }
        }
    }
}

@Composable
private fun DefaultBackgroundSection(
    selectedBackground: PageBackground,
    onDefaultBackgroundSelected: (PageBackground) -> Unit,
) {
    val options = listOf(
        BackgroundOption(
            PageBackground.PLAIN,
            R.string.settings_background_plain,
            ChalkmateIcons.BackgroundPlain,
        ),
        BackgroundOption(
            PageBackground.RULED,
            R.string.settings_background_ruled,
            ChalkmateIcons.BackgroundRuled,
        ),
        BackgroundOption(
            PageBackground.GRID,
            R.string.settings_background_grid,
            ChalkmateIcons.BackgroundGrid,
        ),
        BackgroundOption(
            PageBackground.DOTS,
            R.string.settings_background_dots,
            ChalkmateIcons.BackgroundDots,
        ),
    )
    SettingsSection(
        title = stringResource(R.string.settings_section_new_pages),
        subtitle = stringResource(R.string.settings_default_background_label),
    ) {
        Column(modifier = Modifier.selectableGroup()) {
            options.forEachIndexed { index, option ->
                if (index > 0) {
                    HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                }
                SettingsRadioRow(
                    label = stringResource(option.labelRes),
                    selected = selectedBackground == option.background,
                    leadingIcon = option.icon,
                    onClick = { onDefaultBackgroundSelected(option.background) },
                )
            }
        }
    }
}

@Composable
private fun InputSection(stylusOnly: Boolean, onStylusOnlyChanged: (Boolean) -> Unit) {
    SettingsSection(title = stringResource(R.string.settings_section_input)) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .sizeIn(minHeight = ChalkmateDimensions.TouchTargetMin)
                .toggleable(
                    value = stylusOnly,
                    role = Role.Switch,
                    onValueChange = onStylusOnlyChanged,
                )
                .padding(
                    horizontal = ChalkmateDimensions.ListItemHorizontalPadding,
                    vertical = ChalkmateDimensions.ListItemVerticalPadding,
                ),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Icon(
                imageVector = ChalkmateIcons.StylusOnly,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.size(ChalkmateDimensions.IconSize),
            )
            Spacer(modifier = Modifier.width(ChalkmateDimensions.ListItemHorizontalPadding))
            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(ChalkmateDimensions.BarItemSpacing),
            ) {
                Text(
                    text = stringResource(R.string.settings_stylus_only_title),
                    style = MaterialTheme.typography.bodyLarge,
                    color = MaterialTheme.colorScheme.onSurface,
                )
                Text(
                    text = stringResource(R.string.settings_stylus_only_description),
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            Spacer(modifier = Modifier.width(ChalkmateDimensions.ListItemHorizontalPadding))
            Switch(
                checked = stylusOnly,
                onCheckedChange = null,
            )
        }
    }
}

@Composable
private fun AboutPrivacySection(appVersionLabel: String) {
    SettingsSection(title = stringResource(R.string.settings_section_about_privacy)) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(
                    horizontal = ChalkmateDimensions.ListItemHorizontalPadding,
                    vertical = ChalkmateDimensions.SheetVerticalPadding,
                ),
            verticalArrangement = Arrangement.spacedBy(ChalkmateDimensions.ErrorCardSpacing),
        ) {
            Text(
                text = stringResource(R.string.settings_privacy_offline_note),
                style = MaterialTheme.typography.bodyLarge,
                color = MaterialTheme.colorScheme.onSurface,
            )
            if (appVersionLabel.isNotBlank()) {
                Text(
                    text = stringResource(R.string.settings_version_label, appVersionLabel),
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }
    }
}

@Composable
private fun SettingsSection(title: String, subtitle: String? = null, content: @Composable () -> Unit) {
    Column(
        modifier = Modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(ChalkmateDimensions.ErrorCardSpacing),
    ) {
        Column(verticalArrangement = Arrangement.spacedBy(ChalkmateDimensions.BarItemSpacing)) {
            Text(
                text = title,
                style = MaterialTheme.typography.titleSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.semantics { heading() },
            )
            if (subtitle != null) {
                Text(
                    text = subtitle,
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }
        Surface(
            modifier = Modifier.fillMaxWidth(),
            shape = RoundedCornerShape(ChalkmateDimensions.BarCornerRadius),
            color = MaterialTheme.colorScheme.surface,
            content = content,
        )
    }
}

@Composable
private fun SettingsRadioRow(label: String, selected: Boolean, onClick: () -> Unit, leadingIcon: ImageVector? = null) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .sizeIn(minHeight = ChalkmateDimensions.TouchTargetMin)
            .selectable(
                selected = selected,
                onClick = onClick,
                role = Role.RadioButton,
            )
            .padding(
                horizontal = ChalkmateDimensions.ListItemHorizontalPadding,
                vertical = ChalkmateDimensions.ListItemVerticalPadding,
            ),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        if (leadingIcon != null) {
            Icon(
                imageVector = leadingIcon,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.size(ChalkmateDimensions.IconSize),
            )
            Spacer(modifier = Modifier.width(ChalkmateDimensions.ListItemHorizontalPadding))
        }
        Text(
            text = label,
            style = MaterialTheme.typography.bodyLarge,
            color = MaterialTheme.colorScheme.onSurface,
            modifier = Modifier.weight(1f),
        )
        Spacer(modifier = Modifier.width(ChalkmateDimensions.ListItemHorizontalPadding))
        RadioButton(
            selected = selected,
            onClick = null,
        )
    }
}

private data class ThemeOption(val mode: ThemeMode, val labelRes: Int)

private data class BackgroundOption(val background: PageBackground, val labelRes: Int, val icon: ImageVector)
