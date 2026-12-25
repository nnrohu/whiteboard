package com.chalkmate.core.testing.api

import com.chalkmate.core.domain.api.GatewayEndpointRepository
import com.chalkmate.core.domain.api.GatewayUrlResult
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow

/**
 * Deterministic in-memory [GatewayEndpointRepository] fake enforcing HTTPS URLs (and optional
 * loopback HTTP when [allowDebugLoopback] is `true`) for unit and UI tests.
 */
class FakeGatewayEndpointRepository(initialBaseUrl: String? = null, private val allowDebugLoopback: Boolean = false) :
    GatewayEndpointRepository {
    private val state = MutableStateFlow(initialBaseUrl)
    var clearTokenCallCount: Int = 0
        private set

    override fun observeBaseUrl(): Flow<String?> = state.asStateFlow()

    override suspend fun getBaseUrl(): String? = state.value

    override suspend fun setBaseUrl(rawUrl: String?): GatewayUrlResult {
        val trimmed = rawUrl?.trim()?.trimEnd('/').orEmpty()
        if (trimmed.isEmpty()) {
            if (state.value != null) clearTokenCallCount += 1
            state.value = null
            return GatewayUrlResult.Saved(null)
        }
        val isHttps = trimmed.startsWith("https://", ignoreCase = true)
        val isAllowedLoopback = allowDebugLoopback && (
            trimmed.startsWith("http://localhost", ignoreCase = true) ||
                trimmed.startsWith("http://127.0.0.1", ignoreCase = true) ||
                trimmed.startsWith("http://10.0.2.2", ignoreCase = true)
            )
        return if (!isHttps && !isAllowedLoopback) {
            GatewayUrlResult.Rejected("Gateway URL must use https://.")
        } else {
            if (state.value != trimmed) clearTokenCallCount += 1
            state.value = trimmed
            GatewayUrlResult.Saved(trimmed)
        }
    }

    fun reset(baseUrl: String? = null) {
        state.value = baseUrl
        clearTokenCallCount = 0
    }
}
