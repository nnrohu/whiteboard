package com.chalkmate.feature.settings.api

import androidx.compose.runtime.Immutable
import com.chalkmate.core.domain.api.HandwritingLanguage
import com.chalkmate.core.domain.api.HandwritingModelState
import com.chalkmate.core.domain.api.ThemeMode
import com.chalkmate.core.model.PageBackground

/** Result status displayed in the polite live region after clearing preview cache (`ST4`). */
enum class PreviewCacheStatus {
    CLEARED,
    FAILED,
}

/** Result status displayed in the polite live region after saving or clearing the gateway URL (`S18-05`). */
enum class GatewaySaveStatus {
    SAVED,
    CLEARED,
    ERROR,
}

/** Immutable UI state exposed by [SettingsViewModel] (`classroom-essentials`, `ST1`, `ST3`, `ST4`, `HR1`, `S18-05`). */
@Immutable
data class SettingsUiState(
    val isLoaded: Boolean = false,
    val themeMode: ThemeMode = ThemeMode.SYSTEM,
    val defaultPageBackground: PageBackground = PageBackground.PLAIN,
    val stylusOnly: Boolean = false,
    val handwritingLanguage: HandwritingLanguage = HandwritingLanguage.ENGLISH,
    val handwritingModels: Map<HandwritingLanguage, HandwritingModelState> = HandwritingLanguage.entries
        .associateWith { HandwritingModelState.NotDownloaded },
    val previewCacheBytes: Long = 0L,
    val isClearingPreviewCache: Boolean = false,
    val previewCacheStatus: PreviewCacheStatus? = null,
    val gatewayBaseUrl: String? = null,
    val gatewayUrlInput: String = "",
    val isSavingGatewayUrl: Boolean = false,
    val gatewaySaveStatus: GatewaySaveStatus? = null,
    val gatewayErrorMessage: String? = null,
    val isCheckingGatewayHealth: Boolean = false,
    val gatewayHealthProvider: String? = null,
    val gatewayHealthSchemaVersion: String? = null,
    val gatewayHealthErrorMessage: String? = null,
)
