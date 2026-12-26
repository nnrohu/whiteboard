package com.chalkmate.feature.settings.internal

import com.chalkmate.core.domain.api.GatewayEndpointRepository
import com.chalkmate.core.domain.api.GatewayHealthChecker
import com.chalkmate.core.domain.api.GatewayHealthResult
import com.chalkmate.core.domain.api.GatewayUrlResult
import com.chalkmate.feature.settings.api.GatewaySaveStatus
import com.chalkmate.feature.settings.api.SettingsUiState
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

/** Manages optional Autopilot gateway URL observation, validation, persistence, and `/healthz` checks. */
internal class SettingsGatewayController(
    private val repository: GatewayEndpointRepository?,
    private val healthChecker: GatewayHealthChecker?,
    private val uiState: MutableStateFlow<SettingsUiState>,
    private val scope: CoroutineScope,
) {
    fun startObserving() {
        val repo = repository ?: return
        var initialized = false
        scope.launch {
            repo.observeBaseUrl().collect { url ->
                uiState.update { current ->
                    current.copy(
                        gatewayBaseUrl = url,
                        gatewayUrlInput = if (!initialized) url.orEmpty() else current.gatewayUrlInput,
                    )
                }
                initialized = true
            }
        }
    }

    fun onInputChanged(next: String) {
        uiState.update {
            it.copy(
                gatewayUrlInput = next,
                gatewaySaveStatus = null,
                gatewayErrorMessage = null,
                gatewayHealthProvider = null,
                gatewayHealthSchemaVersion = null,
                gatewayHealthErrorMessage = null,
            )
        }
    }

    fun persist(rawUrl: String?) {
        val repo = repository ?: return
        if (uiState.value.isSavingGatewayUrl) return
        uiState.update {
            it.copy(
                isSavingGatewayUrl = true,
                gatewaySaveStatus = null,
                gatewayErrorMessage = null,
                gatewayHealthProvider = null,
                gatewayHealthSchemaVersion = null,
                gatewayHealthErrorMessage = null,
            )
        }
        scope.launch {
            when (val result = repo.setBaseUrl(rawUrl)) {
                is GatewayUrlResult.Saved -> uiState.update {
                    it.copy(
                        gatewayBaseUrl = result.normalizedBaseUrl,
                        gatewayUrlInput = result.normalizedBaseUrl.orEmpty(),
                        isSavingGatewayUrl = false,
                        gatewaySaveStatus = if (result.normalizedBaseUrl == null) {
                            GatewaySaveStatus.CLEARED
                        } else {
                            GatewaySaveStatus.SAVED
                        },
                        gatewayErrorMessage = null,
                    )
                }

                is GatewayUrlResult.Rejected -> uiState.update {
                    it.copy(
                        isSavingGatewayUrl = false,
                        gatewaySaveStatus = GatewaySaveStatus.ERROR,
                        gatewayErrorMessage = result.reason,
                    )
                }
            }
        }
    }

    fun checkHealth() {
        val checker = healthChecker ?: return
        val candidate = uiState.value.gatewayUrlInput.trim()
        if (candidate.isEmpty() || uiState.value.isCheckingGatewayHealth) return
        uiState.update {
            it.copy(
                isCheckingGatewayHealth = true,
                gatewayHealthProvider = null,
                gatewayHealthSchemaVersion = null,
                gatewayHealthErrorMessage = null,
            )
        }
        scope.launch {
            when (val result = checker.checkHealth(candidate)) {
                is GatewayHealthResult.Ok -> uiState.update {
                    it.copy(
                        isCheckingGatewayHealth = false,
                        gatewayHealthProvider = result.provider,
                        gatewayHealthSchemaVersion = result.schemaVersion,
                        gatewayHealthErrorMessage = null,
                    )
                }

                is GatewayHealthResult.Error -> uiState.update {
                    it.copy(
                        isCheckingGatewayHealth = false,
                        gatewayHealthProvider = null,
                        gatewayHealthSchemaVersion = null,
                        gatewayHealthErrorMessage = result.message,
                    )
                }
            }
        }
    }
}
