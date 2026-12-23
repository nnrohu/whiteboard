package com.chalkmate.feature.settings.api

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.chalkmate.core.domain.api.DispatcherProvider
import com.chalkmate.core.domain.api.SessionSettingsRepository
import com.chalkmate.core.domain.api.ThemeMode
import com.chalkmate.core.domain.api.UpdateDefaultPageBackgroundUseCase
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
import kotlinx.coroutines.launch
import javax.inject.Inject

/**
 * State holder for the offline Settings screen (`classroom-essentials`, `ST1`, `ST3`, `Q6`).
 *
 * Observes [SessionSettingsRepository] as the single source of truth and persists updates through
 * domain use cases without blocking cold start.
 */
@HiltViewModel
class SettingsViewModel(
    private val sessionSettingsRepository: SessionSettingsRepository,
    private val updateThemeMode: UpdateThemeModeUseCase,
    private val updateDefaultPageBackground: UpdateDefaultPageBackgroundUseCase,
    private val updateStylusOnly: UpdateStylusOnlyUseCase,
    dispatchers: DispatcherProvider,
) : ViewModel(CoroutineScope(SupervisorJob() + dispatchers.main)) {

    @Inject
    internal constructor(dependencies: SettingsViewModelDependencies) : this(
        sessionSettingsRepository = dependencies.sessionSettingsRepository,
        updateThemeMode = dependencies.updateThemeMode,
        updateDefaultPageBackground = dependencies.updateDefaultPageBackground,
        updateStylusOnly = dependencies.updateStylusOnly,
        dispatchers = dependencies.dispatchers,
    )

    private val _uiState = MutableStateFlow(SettingsUiState())

    /** Observable state for [SettingsScreen]. */
    val uiState: StateFlow<SettingsUiState> = _uiState.asStateFlow()

    init {
        viewModelScope.launch {
            sessionSettingsRepository.observeSettings().collect { settings ->
                _uiState.value = SettingsUiState(
                    isLoaded = true,
                    themeMode = settings.themeMode,
                    defaultPageBackground = settings.defaultPageBackground,
                    stylusOnly = settings.stylusOnly,
                )
            }
        }
    }

    /** Persists the selected app [ThemeMode] (`ST1`, `ST2`, `Q6`). */
    fun onThemeModeSelected(mode: ThemeMode) {
        if (_uiState.value.isLoaded && _uiState.value.themeMode == mode) return
        viewModelScope.launch {
            updateThemeMode(mode)
        }
    }

    /** Persists the default [PageBackground] applied to newly created pages and boards (`BG5`, `Q3`). */
    fun onDefaultBackgroundSelected(background: PageBackground) {
        if (_uiState.value.isLoaded && _uiState.value.defaultPageBackground == background) return
        viewModelScope.launch {
            updateDefaultPageBackground(background)
        }
    }

    /** Persists whether drawing input ignores finger touches (`SO1`, `Q6`). */
    fun onStylusOnlyChanged(enabled: Boolean) {
        if (_uiState.value.isLoaded && _uiState.value.stylusOnly == enabled) return
        viewModelScope.launch {
            updateStylusOnly(enabled)
        }
    }
}
