package com.chalkmate.core.domain.api

import kotlinx.coroutines.flow.Flow

/** Outcome of validating and persisting the optional Autopilot gateway base URL. */
sealed interface GatewayUrlResult {
    data class Saved(val normalizedBaseUrl: String?) : GatewayUrlResult
    data class Rejected(val reason: String) : GatewayUrlResult
}

/**
 * Persisted optional base URL for Chalkmate's Autopilot backend gateway (`ADR 0003`, `ADR 0017`).
 *
 * A `null` value keeps the app strictly offline-first with zero outbound gateway requests.
 */
interface GatewayEndpointRepository {
    /** Emits the configured normalized gateway base URL, or `null` when unconfigured. */
    fun observeBaseUrl(): Flow<String?>

    /** Returns the currently configured gateway base URL, or `null` when unconfigured. */
    suspend fun getBaseUrl(): String?

    /**
     * Validates and persists [rawUrl] (`null` or blank clears the endpoint).
     * Implementations clear any cached gateway JWT whenever the endpoint changes.
     */
    suspend fun setBaseUrl(rawUrl: String?): GatewayUrlResult
}
