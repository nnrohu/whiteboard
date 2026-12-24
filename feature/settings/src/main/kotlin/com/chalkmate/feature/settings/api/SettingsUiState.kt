package com.chalkmate.feature.settings.api

import androidx.compose.runtime.Immutable
import com.chalkmate.core.domain.api.HandwritingLanguage
import com.chalkmate.core.domain.api.HandwritingModelState
import com.chalkmate.core.domain.api.ThemeMode
import com.chalkmate.core.model.PageBackground

/** Immutable UI state exposed by [SettingsViewModel] (`classroom-essentials`, `ST1`, `ST3`, `HR1`). */
@Immutable
data class SettingsUiState(
    val isLoaded: Boolean = false,
    val themeMode: ThemeMode = ThemeMode.SYSTEM,
    val defaultPageBackground: PageBackground = PageBackground.PLAIN,
    val stylusOnly: Boolean = false,
    val handwritingLanguage: HandwritingLanguage = HandwritingLanguage.ENGLISH,
    val handwritingModels: Map<HandwritingLanguage, HandwritingModelState> = HandwritingLanguage.entries
        .associateWith { HandwritingModelState.NotDownloaded },
)
