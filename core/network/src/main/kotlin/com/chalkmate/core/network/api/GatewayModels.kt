package com.chalkmate.core.network.api

import kotlinx.coroutines.flow.Flow
import java.net.URI
import java.net.URISyntaxException

private val DEBUG_LOOPBACK_HOSTS = setOf("localhost", "127.0.0.1", "10.0.2.2", "::1", "[::1]")

/**
 * Runtime configuration for the Chalkmate agent gateway (ADR 0003, ADR 0017).
 *
 * When [baseUrl] is `null` or blank, Autopilot treats the gateway as unconfigured and never
 * performs network requests. Non-HTTPS URLs are rejected except loopback hosts when
 * [allowDebugLoopback] is explicitly `true`.
 */
data class GatewayConfig(val baseUrl: String? = null, val allowDebugLoopback: Boolean = false) {
    /** Whether a gateway URL is configured for this build/runtime. */
    val isConfigured: Boolean
        get() = !baseUrl.isNullOrBlank()

    /**
     * Validates and returns the normalized base URL without trailing slash.
     *
     * @throws IllegalArgumentException if [baseUrl] is malformed or uses plaintext HTTP outside
     * allowed debug loopback hosts.
     */
    fun validatedBaseUrl(): String {
        val raw = baseUrl?.trim()?.trimEnd('/').orEmpty()
        require(raw.isNotEmpty()) { "Gateway base URL is not configured." }
        val uri = try {
            URI(raw)
        } catch (exc: URISyntaxException) {
            throw IllegalArgumentException("Malformed gateway base URL.", exc)
        }
        val scheme = uri.scheme?.lowercase().orEmpty()
        val host = uri.host?.lowercase().orEmpty()
        require(host.isNotEmpty()) { "Gateway base URL must include a host." }
        require(uri.userInfo == null && uri.query == null && uri.fragment == null) {
            "Gateway base URL must not contain credentials, query parameters, or fragments."
        }
        val allowed = scheme == "https" || (allowDebugLoopback && scheme == "http" && host in DEBUG_LOOPBACK_HOSTS)
        require(allowed) {
            "Gateway requires HTTPS (got scheme='$scheme', host='$host')."
        }
        return raw
    }
}

/** Typed failure categories surfaced by [GatewayClient]. */
enum class GatewayErrorKind {
    OFFLINE,
    UNCONFIGURED,
    UNAUTHORIZED,
    RATE_LIMITED,
    QUOTA_EXCEEDED,
    PAYLOAD_TOO_LARGE,
    INVALID_RESPONSE,
    TIMEOUT,
    SERVER_ERROR,
    CANCELLED,
}

/** One parsed Server-Sent Event frame emitted by `/v1/agent/run`. */
data class GatewaySseEvent(val event: String, val data: String)

/** Streamed output from [GatewayClient.streamAgentRun]. */
sealed interface GatewayStreamItem {
    data class Event(val sse: GatewaySseEvent) : GatewayStreamItem
    data class Failure(val kind: GatewayErrorKind, val message: String) : GatewayStreamItem
}

/** Encrypted storage for the anonymous device ID and short-lived beta JWT (ADR 0017). */
interface GatewayTokenStore {
    suspend fun getToken(): String?
    suspend fun saveToken(token: String)
    suspend fun clearToken()
    suspend fun getOrCreateDeviceId(): String
}

/** Policy wrapper controlling whether explicit loopback HTTP URLs are accepted (never `true` in release). */
data class GatewayLoopbackPolicy(val allowDebugLoopback: Boolean = false)

/** Optional built-in default gateway endpoint supplied by `app` (`S21-03`, ADR 0021). */
data class GatewayDefaultEndpoint(val baseUrl: String? = null)

/** Outcome of calling `GET <baseUrl>/healthz`. */
sealed interface GatewayHealthStatus {
    data class Ok(val provider: String, val schemaVersion: String) : GatewayHealthStatus
    data class Error(val message: String) : GatewayHealthStatus
}

/** Lightweight HTTP readiness probe owned by `core:network` (ADR 0004, ADR 0021). */
fun interface GatewayHealthClient {
    suspend fun checkHealth(rawUrl: String): GatewayHealthStatus
}

/** Supplies live [GatewayConfig] updates to `KtorGatewayClient` without exposing HTTP internals. */
interface GatewayConfigProvider {
    /** Non-blocking snapshot of the latest known gateway configuration. */
    fun current(): GatewayConfig

    /** Awaits the authoritative persisted gateway configuration (e.g., on cold launch before a network call). */
    suspend fun awaitCurrent(): GatewayConfig = current()
}

/** HTTP + SSE gateway client owned exclusively by `core:network` (ADR 0003, ADR 0004). */
interface GatewayClient {
    val isConfigured: Boolean

    /** Streams SSE events for a serialized `AgentRunRequest` JSON payload. */
    fun streamAgentRun(requestJson: String): Flow<GatewayStreamItem>
}
