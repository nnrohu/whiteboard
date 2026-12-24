package com.chalkmate.feature.settings.api

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.chalkmate.core.domain.api.DispatcherProvider
import com.chalkmate.core.domain.api.HandwritingLanguage
import com.chalkmate.core.domain.api.HandwritingModelManager
import com.chalkmate.core.domain.api.SessionSettingsRepository
import com.chalkmate.core.domain.api.ThemeMode
import com.chalkmate.core.domain.api.UpdateDefaultPageBackgroundUseCase
import com.chalkmate.core.domain.api.UpdateHandwritingLanguageUseCase
import com.chalkmate.core.domain.api.UpdateStylusOnlyUseCase
import com.chalkmate.core.domain.api.UpdateThemeModeUseCase
import com.chalkmate.core.model.PageBackground
import com.chalkmate.feature.settings.internal.SettingsViewModelDependencies
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import javax.inject.Inject

/**
 * State holder for the Settings screen (`classroom-essentials`, `ST1`, `ST3`, `Q6`, `HR1`).
 *
 * Observes [SessionSettingsRepository] and optional [HandwritingModelManager] without ever
 * triggering automatic model downloads.
 */
@Suppress("LongParameterList")
@HiltViewModel
class SettingsViewModel(
    private val sessionSettingsRepository: SessionSettingsRepository,
    private val updateThemeMode: UpdateThemeModeUseCase,
    private val updateDefaultPageBackground: UpdateDefaultPageBackgroundUseCase,
    private val updateStylusOnly: UpdateStylusOnlyUseCase,
    dispatchers: DispatcherProvider,
    private val updateHandwritingLanguage: UpdateHandwritingLanguageUseCase =
        UpdateHandwritingLanguageUseCase(sessionSettingsRepository),
    private val handwritingModelManager: HandwritingModelManager? = null,
) : ViewModel(CoroutineScope(SupervisorJob() + dispatchers.main)) {

    @Inject
    internal constructor(dependencies: SettingsViewModelDependencies) : this(
        sessionSettingsRepository = dependencies.sessionSettingsRepository,
        updateThemeMode = dependencies.updateThemeMode,
        updateDefaultPageBackground = dependencies.updateDefaultPageBackground,
        updateStylusOnly = dependencies.updateStylusOnly,
        dispatchers = dependencies.dispatchers,
        updateHandwritingLanguage = dependencies.updateHandwritingLanguage,
        handwritingModelManager = dependencies.handwritingModelManager,
    )

    private val _uiState = MutableStateFlow(SettingsUiState())

    /** Observable state for [SettingsScreen]. */
    val uiState: StateFlow<SettingsUiState> = _uiState.asStateFlow()

    init {
        viewModelScope.launch {
            sessionSettingsRepository.observeSettings().collect { settings ->
                _uiState.update { current ->
                    current.copy(
                        isLoaded = true,
                        themeMode = settings.themeMode,
                        defaultPageBackground = settings.defaultPageBackground,
                        stylusOnly = settings.stylusOnly,
                        handwritingLanguage = settings.handwritingLanguage,
                    )
                }
            }
        }
        handwritingModelManager?.let { manager ->
            viewModelScope.launch {
                manager.observeModelStates().collect { models ->
                    _uiState.update { it.copy(handwritingModels = models) }
                }
            }
        }
    }

    /** Persists the selected app [ThemeMode] (`ST1`, `ST2`, `Q6`). */
    fun onThemeModeSelected(mode: ThemeMode) {
        if (_uiState.value.isLoaded && _uiState.value.themeMode == mode) return
        viewModelScope.launch { updateThemeMode(mode) }
    }

    /** Persists the default [PageBackground] applied to newly created pages and boards (`BG5`, `Q3`). */
    fun onDefaultBackgroundSelected(background: PageBackground) {
        if (_uiState.value.isLoaded && _uiState.value.defaultPageBackground == background) return
        viewModelScope.launch { updateDefaultPageBackground(background) }
    }

    /** Persists whether drawing input ignores finger touches (`SO1`, `Q6`). */
    fun onStylusOnlyChanged(enabled: Boolean) {
        if (_uiState.value.isLoaded && _uiState.value.stylusOnly == enabled) return
        viewModelScope.launch { updateStylusOnly(enabled) }
    }

    /** Persists the preferred [HandwritingLanguage] without auto-downloading its model (`HR1`). */
    fun onHandwritingLanguageSelected(language: HandwritingLanguage) {
        if (_uiState.value.isLoaded && _uiState.value.handwritingLanguage == language) return
        viewModelScope.launch { updateHandwritingLanguage(language) }
    }

    /** Explicitly downloads the offline handwriting model for [language] (`HR1`). */
    fun onDownloadModel(language: HandwritingLanguage) {
        val manager = handwritingModelManager ?: return
        viewModelScope.launch { manager.downloadModel(language) }
    }

    /** Deletes the downloaded offline handwriting model for [language] (`HR1`). */
    fun onDeleteModel(language: HandwritingLanguage) {
        val manager = handwritingModelManager ?: return
        viewModelScope.launch { manager.deleteModel(language) }
    }
}
