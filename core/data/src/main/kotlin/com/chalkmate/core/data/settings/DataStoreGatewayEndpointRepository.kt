package com.chalkmate.core.data.settings

import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.emptyPreferences
import androidx.datastore.preferences.core.stringPreferencesKey
import com.chalkmate.core.domain.api.DispatcherProvider
import com.chalkmate.core.domain.api.GatewayEndpointRepository
import com.chalkmate.core.domain.api.GatewayUrlResult
import com.chalkmate.core.network.api.GatewayConfig
import com.chalkmate.core.network.api.GatewayConfigProvider
import com.chalkmate.core.network.api.GatewayLoopbackPolicy
import com.chalkmate.core.network.api.GatewayTokenStore
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.IOException

/**
 * DataStore-backed optional Autopilot gateway base URL store (`ADR 0003`, `ADR 0017`, `S18-03`).
 *
 * Defaults to `null` (strictly offline-first). Enforces [GatewayConfig.validatedBaseUrl] before
 * persisting, and clears any cached beta JWT whenever the endpoint changes or is cleared.
 */
internal class DataStoreGatewayEndpointRepository(
    private val dataStore: DataStore<Preferences>,
    private val tokenStore: GatewayTokenStore,
    private val loopbackPolicy: GatewayLoopbackPolicy,
    scope: CoroutineScope,
    private val dispatchers: DispatcherProvider,
) : GatewayEndpointRepository,
    GatewayConfigProvider {
    private val latestConfig = MutableStateFlow(
        GatewayConfig(baseUrl = null, allowDebugLoopback = loopbackPolicy.allowDebugLoopback),
    )

    init {
        scope.launch {
            observeBaseUrl().collect { baseUrl ->
                latestConfig.value = GatewayConfig(baseUrl, loopbackPolicy.allowDebugLoopback)
            }
        }
    }

    override fun current(): GatewayConfig = latestConfig.value

    override suspend fun awaitCurrent(): GatewayConfig = withContext(dispatchers.io) {
        val baseUrl = safePreferences().first()[KEY_BASE_URL]
        GatewayConfig(baseUrl, loopbackPolicy.allowDebugLoopback).also { latestConfig.value = it }
    }

    override fun observeBaseUrl(): Flow<String?> = safePreferences()
        .map { prefs -> prefs[KEY_BASE_URL]?.takeIf { it.isNotBlank() } }
        .distinctUntilChanged()

    override suspend fun getBaseUrl(): String? = withContext(dispatchers.io) {
        safePreferences().first()[KEY_BASE_URL]?.takeIf { it.isNotBlank() }
    }

    override suspend fun setBaseUrl(rawUrl: String?): GatewayUrlResult = withContext(dispatchers.io) {
        val trimmed = rawUrl?.trim()?.takeIf { it.isNotEmpty() }
        val normalized = if (trimmed == null) {
            null
        } else {
            try {
                GatewayConfig(trimmed, loopbackPolicy.allowDebugLoopback).validatedBaseUrl()
            } catch (exc: IllegalArgumentException) {
                return@withContext GatewayUrlResult.Rejected(exc.message ?: "Invalid gateway URL.")
            }
        }

        val previous = getBaseUrl()
        dataStore.edit { prefs ->
            if (normalized == null) {
                prefs.remove(KEY_BASE_URL)
            } else {
                prefs[KEY_BASE_URL] = normalized
            }
        }
        latestConfig.value = GatewayConfig(normalized, loopbackPolicy.allowDebugLoopback)
        if (previous != normalized) {
            tokenStore.clearToken()
        }
        GatewayUrlResult.Saved(normalized)
    }

    private fun safePreferences(): Flow<Preferences> = dataStore.data.catch { exc ->
        if (exc is IOException) {
            emit(emptyPreferences())
        } else {
            throw exc
        }
    }

    companion object {
        private val KEY_BASE_URL = stringPreferencesKey("gateway_base_url")
    }
}
