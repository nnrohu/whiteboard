package com.chalkmate.feature.autopilot.api

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SuggestionChip
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.chalkmate.core.designsystem.ChalkmateDimensions
import com.chalkmate.core.designsystem.ChalkmateIcons
import com.chalkmate.core.domain.api.MAX_AI_PROMPT_LENGTH
import com.chalkmate.core.model.BoardId
import com.chalkmate.core.model.PageId
import com.chalkmate.feature.autopilot.R
import com.chalkmate.feature.autopilot.internal.PreviewSection

/**
 * Stateful route wiring [AutopilotViewModel] into [AutopilotScreen] (`S17-06`, ADR 0017).
 */
@Composable
fun AutopilotRoute(
    boardId: BoardId,
    pageId: PageId,
    onBackClick: () -> Unit,
    onDraftApplied: () -> Unit,
    modifier: Modifier = Modifier,
    initialPrompt: String? = null,
    onOpenSettingsClick: () -> Unit = {},
    onDraftAppliedPage: ((PageId?) -> Unit)? = null,
    viewModel: AutopilotViewModel = hiltViewModel(),
) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    LaunchedEffect(boardId, pageId) {
        viewModel.bindBoard(boardId, pageId)
    }
    LaunchedEffect(initialPrompt) {
        viewModel.applyInitialPromptIfEmpty(initialPrompt)
    }
    LaunchedEffect(uiState.phase) {
        if (uiState.phase == AutopilotPhase.APPLIED) {
            if (onDraftAppliedPage != null) {
                onDraftAppliedPage(uiState.appliedFirstCreatedPageId)
            } else {
                onDraftApplied()
            }
        }
    }
    AutopilotScreen(
        uiState = uiState,
        onPromptChanged = viewModel::onPromptChanged,
        onGenerateClick = viewModel::onGenerate,
        onCancelClick = viewModel::onCancel,
        onDiscardClick = viewModel::onDiscard,
        onAcceptAndApplyClick = viewModel::onAcceptAndApply,
        onToggleItem = viewModel::onToggleItem,
        onBackClick = onBackClick,
        onOpenSettingsClick = onOpenSettingsClick,
        onStarterPromptSelected = viewModel::onStarterPromptSelected,
        onRegenerateClick = viewModel::onRegenerate,
        modifier = modifier,
    )
}

/**
 * Stateless Autopilot review screen: prompt -> streaming status -> structured draft preview ->
 * explicit **Accept & apply** / **Discard** / **Regenerate** (ADR 0002, ADR 0003, ADR 0017).
 */
@Suppress("LongParameterList")
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AutopilotScreen(
    uiState: AutopilotUiState,
    onPromptChanged: (String) -> Unit,
    onGenerateClick: () -> Unit,
    onCancelClick: () -> Unit,
    onDiscardClick: () -> Unit,
    onAcceptAndApplyClick: () -> Unit,
    onBackClick: () -> Unit,
    modifier: Modifier = Modifier,
    onToggleItem: (String) -> Unit = {},
    onOpenSettingsClick: () -> Unit = {},
    onStarterPromptSelected: (String) -> Unit = onPromptChanged,
    onRegenerateClick: () -> Unit = onGenerateClick,
) {
    Scaffold(
        modifier = modifier.fillMaxSize(),
        containerColor = MaterialTheme.colorScheme.background,
        contentWindowInsets = WindowInsets.safeDrawing,
        topBar = { AutopilotTopBar(onBackClick = onBackClick) },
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
            if (!uiState.isConfigured) {
                UnconfiguredBanner(onOpenSettingsClick = onOpenSettingsClick)
            }
            PromptSection(
                uiState = uiState,
                onPromptChanged = onPromptChanged,
                onStarterPromptSelected = onStarterPromptSelected,
                onGenerateClick = onGenerateClick,
                onCancelClick = onCancelClick,
            )
            if (uiState.phase == AutopilotPhase.STREAMING || uiState.phase == AutopilotPhase.APPLYING) {
                StreamingStatusCard(uiState = uiState)
            }
            if (uiState.phase == AutopilotPhase.ERROR && !uiState.errorMessage.isNullOrBlank()) {
                ErrorBanner(
                    message = uiState.errorMessage,
                    canRetry = uiState.canGenerate,
                    onRetryClick = onRegenerateClick,
                )
            }
            if (uiState.previewItems.isNotEmpty()) {
                PreviewSection(
                    items = uiState.previewItems,
                    selectedIds = uiState.selectedToolCallIds,
                    summary = uiState.draft?.summary,
                    showActions = uiState.phase == AutopilotPhase.PREVIEW,
                    canAccept = uiState.canAccept,
                    canRegenerate = uiState.canGenerate,
                    onToggleItem = onToggleItem,
                    onDiscardClick = onDiscardClick,
                    onRegenerateClick = onRegenerateClick,
                    onAcceptAndApplyClick = onAcceptAndApplyClick,
                )
            }
            if (uiState.phase == AutopilotPhase.APPLIED) {
                AppliedBanner()
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun AutopilotTopBar(onBackClick: () -> Unit) {
    Column(modifier = Modifier.fillMaxWidth()) {
        TopAppBar(
            title = {
                Text(
                    text = stringResource(R.string.autopilot_title),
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
                        contentDescription = stringResource(R.string.autopilot_action_back),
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
private fun UnconfiguredBanner(onOpenSettingsClick: () -> Unit) {
    Surface(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(ChalkmateDimensions.BarCornerRadius),
        color = MaterialTheme.colorScheme.secondaryContainer,
    ) {
        Column(
            modifier = Modifier.padding(ChalkmateDimensions.ListItemHorizontalPadding),
            verticalArrangement = Arrangement.spacedBy(ChalkmateDimensions.BarItemSpacing),
        ) {
            Text(
                text = stringResource(R.string.autopilot_unconfigured_title),
                style = MaterialTheme.typography.titleSmall,
                color = MaterialTheme.colorScheme.onSecondaryContainer,
                modifier = Modifier.semantics { heading() },
            )
            Text(
                text = stringResource(R.string.autopilot_unconfigured_body),
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSecondaryContainer,
            )
            OutlinedButton(
                onClick = onOpenSettingsClick,
                colors = ButtonDefaults.outlinedButtonColors(
                    contentColor = MaterialTheme.colorScheme.onSecondaryContainer,
                ),
                border = BorderStroke(
                    width = ChalkmateDimensions.ToggleBorderStroke,
                    color = MaterialTheme.colorScheme.outline,
                ),
                modifier = Modifier.sizeIn(
                    minWidth = ChalkmateDimensions.TouchTargetMin,
                    minHeight = ChalkmateDimensions.TouchTargetMin,
                ),
            ) {
                Text(text = stringResource(R.string.autopilot_action_open_settings))
            }
        }
    }
}

@Composable
private fun PromptSection(
    uiState: AutopilotUiState,
    onPromptChanged: (String) -> Unit,
    onStarterPromptSelected: (String) -> Unit,
    onGenerateClick: () -> Unit,
    onCancelClick: () -> Unit,
) {
    val isBusy = uiState.phase == AutopilotPhase.STREAMING || uiState.phase == AutopilotPhase.APPLYING
    Column(
        modifier = Modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(ChalkmateDimensions.ErrorCardSpacing),
    ) {
        Text(
            text = stringResource(R.string.autopilot_prompt_section),
            style = MaterialTheme.typography.titleSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.semantics { heading() },
        )
        Surface(
            modifier = Modifier.fillMaxWidth(),
            shape = RoundedCornerShape(ChalkmateDimensions.BarCornerRadius),
            color = MaterialTheme.colorScheme.surface,
        ) {
            Column(
                modifier = Modifier.padding(ChalkmateDimensions.ListItemHorizontalPadding),
                verticalArrangement = Arrangement.spacedBy(ChalkmateDimensions.ListItemVerticalPadding),
            ) {
                OutlinedTextField(
                    value = uiState.prompt,
                    onValueChange = onPromptChanged,
                    modifier = Modifier.fillMaxWidth(),
                    enabled = !isBusy,
                    minLines = 3,
                    maxLines = 6,
                    placeholder = { Text(text = stringResource(R.string.autopilot_prompt_placeholder)) },
                    supportingText = {
                        Text(
                            text = stringResource(
                                R.string.autopilot_prompt_counter,
                                uiState.prompt.length,
                                MAX_AI_PROMPT_LENGTH,
                            ),
                        )
                    },
                )
                StarterPromptChips(
                    enabled = !isBusy,
                    onStarterPromptSelected = onStarterPromptSelected,
                )
                Text(
                    text = stringResource(R.string.autopilot_privacy_note),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                PromptPrimaryButton(
                    isStreaming = uiState.phase == AutopilotPhase.STREAMING,
                    canGenerate = uiState.canGenerate,
                    onGenerateClick = onGenerateClick,
                    onCancelClick = onCancelClick,
                )
            }
        }
    }
}

@Composable
private fun StarterPromptChips(enabled: Boolean, onStarterPromptSelected: (String) -> Unit) {
    val conceptPrompt = stringResource(R.string.autopilot_starter_concept_prompt)
    val mathPrompt = stringResource(R.string.autopilot_starter_math_prompt)
    val quizPrompt = stringResource(R.string.autopilot_starter_quiz_prompt)
    Column(
        modifier = Modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(ChalkmateDimensions.BarItemSpacing),
    ) {
        Text(
            text = stringResource(R.string.autopilot_starter_label),
            style = MaterialTheme.typography.labelMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        FlowRow(
            horizontalArrangement = Arrangement.spacedBy(ChalkmateDimensions.BarItemSpacing),
            verticalArrangement = Arrangement.spacedBy(ChalkmateDimensions.BarItemSpacing),
        ) {
            listOf(
                R.string.autopilot_starter_concept_label to conceptPrompt,
                R.string.autopilot_starter_quiz_label to quizPrompt,
                R.string.autopilot_starter_math_label to mathPrompt,
            ).forEach { (labelRes, promptText) ->
                SuggestionChip(
                    onClick = { onStarterPromptSelected(promptText) },
                    enabled = enabled,
                    label = { Text(text = stringResource(labelRes)) },
                    modifier = Modifier.sizeIn(minHeight = ChalkmateDimensions.TouchTargetMin),
                )
            }
        }
    }
}

@Composable
private fun PromptPrimaryButton(
    isStreaming: Boolean,
    canGenerate: Boolean,
    onGenerateClick: () -> Unit,
    onCancelClick: () -> Unit,
) {
    if (isStreaming) {
        OutlinedButton(
            onClick = onCancelClick,
            modifier = Modifier
                .fillMaxWidth()
                .sizeIn(minHeight = ChalkmateDimensions.TouchTargetMin),
        ) {
            Text(text = stringResource(R.string.autopilot_action_cancel))
        }
    } else {
        Button(
            onClick = onGenerateClick,
            enabled = canGenerate,
            modifier = Modifier
                .fillMaxWidth()
                .sizeIn(minHeight = ChalkmateDimensions.TouchTargetMin),
        ) {
            Text(text = stringResource(R.string.autopilot_action_generate))
        }
    }
}

@Composable
private fun StreamingStatusCard(uiState: AutopilotUiState) {
    val label = when {
        uiState.phase == AutopilotPhase.APPLYING -> stringResource(R.string.autopilot_applying)
        !uiState.statusMessage.isNullOrBlank() -> uiState.statusMessage
        else -> stringResource(R.string.autopilot_streaming_default)
    }
    Surface(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(ChalkmateDimensions.BarCornerRadius),
        color = MaterialTheme.colorScheme.surface,
    ) {
        Row(
            modifier = Modifier.padding(ChalkmateDimensions.ListItemHorizontalPadding),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            CircularProgressIndicator(
                modifier = Modifier.size(ChalkmateDimensions.IconSize),
                color = MaterialTheme.colorScheme.primary,
            )
            Spacer(modifier = Modifier.width(ChalkmateDimensions.ListItemHorizontalPadding))
            Text(
                text = label,
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurface,
            )
        }
    }
}

@Composable
private fun ErrorBanner(message: String, canRetry: Boolean, onRetryClick: () -> Unit) {
    Surface(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(ChalkmateDimensions.BarCornerRadius),
        color = MaterialTheme.colorScheme.errorContainer,
    ) {
        Column(
            modifier = Modifier.padding(ChalkmateDimensions.ListItemHorizontalPadding),
            verticalArrangement = Arrangement.spacedBy(ChalkmateDimensions.BarItemSpacing),
        ) {
            Text(
                text = message,
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onErrorContainer,
            )
            if (canRetry) {
                OutlinedButton(
                    onClick = onRetryClick,
                    colors = ButtonDefaults.outlinedButtonColors(
                        contentColor = MaterialTheme.colorScheme.onErrorContainer,
                    ),
                    border = BorderStroke(
                        width = ChalkmateDimensions.ToggleBorderStroke,
                        color = MaterialTheme.colorScheme.error,
                    ),
                    modifier = Modifier.sizeIn(
                        minWidth = ChalkmateDimensions.TouchTargetMin,
                        minHeight = ChalkmateDimensions.TouchTargetMin,
                    ),
                ) {
                    Text(text = stringResource(R.string.autopilot_action_retry))
                }
            }
        }
    }
}

@Composable
private fun AppliedBanner() {
    Surface(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(ChalkmateDimensions.BarCornerRadius),
        color = MaterialTheme.colorScheme.secondaryContainer,
    ) {
        Text(
            text = stringResource(R.string.autopilot_applied),
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSecondaryContainer,
            modifier = Modifier.padding(ChalkmateDimensions.ListItemHorizontalPadding),
        )
    }
}
