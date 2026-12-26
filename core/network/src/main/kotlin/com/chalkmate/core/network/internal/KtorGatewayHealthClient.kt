package com.chalkmate.core.network.internal

import com.chalkmate.core.network.api.GatewayConfig
import com.chalkmate.core.network.api.GatewayHealthClient
import com.chalkmate.core.network.api.GatewayHealthStatus
import com.chalkmate.core.network.api.GatewayLoopbackPolicy
import io.ktor.client.HttpClient
import io.ktor.client.engine.HttpClientEngine
import io.ktor.client.plugins.HttpRequestTimeoutException
import io.ktor.client.plugins.HttpTimeout
import io.ktor.client.request.get
import io.ktor.client.statement.bodyAsText
import io.ktor.http.isSuccess
import kotlinx.coroutines.CancellationException
import kotlinx.serialization.Serializable
import kotlinx.serialization.SerializationException
import kotlinx.serialization.json.Json
import java.io.IOException
import java.net.SocketTimeoutException

private const val HEALTH_TIMEOUT_MS = 10_000L

@Serializable
private data class HealthResponseDto(
    val status: String = "",
    val provider: String = "",
    val schemaVersion: String = "",
)

/**
 * Ktor client calling `GET <baseUrl>/healthz` to validate reachability, TLS, and schema version
 * (`S21-03`, ADR 0021).
 */
internal class KtorGatewayHealthClient(private val loopbackPolicy: GatewayLoopbackPolicy, engine: HttpClientEngine) :
    GatewayHealthClient {
    private val json = Json { ignoreUnknownKeys = true }
    private val httpClient = HttpClient(engine) {
        install(HttpTimeout) {
            connectTimeoutMillis = HEALTH_TIMEOUT_MS
            socketTimeoutMillis = HEALTH_TIMEOUT_MS
            requestTimeoutMillis = HEALTH_TIMEOUT_MS
        }
    }

    override suspend fun checkHealth(rawUrl: String): GatewayHealthStatus {
        val baseUrl = try {
            GatewayConfig(rawUrl, loopbackPolicy.allowDebugLoopback).validatedBaseUrl()
        } catch (exc: IllegalArgumentException) {
            return GatewayHealthStatus.Error(exc.message ?: "Invalid gateway URL.")
        }
        return try {
            val response = httpClient.get("$baseUrl/healthz")
            if (!response.status.isSuccess()) {
                GatewayHealthStatus.Error("Gateway returned HTTP ${response.status.value}.")
            } else {
                parseBody(response.bodyAsText())
            }
        } catch (exc: CancellationException) {
            throw exc
        } catch (_: HttpRequestTimeoutException) {
            GatewayHealthStatus.Error("Connection timed out.")
        } catch (_: SocketTimeoutException) {
            GatewayHealthStatus.Error("Connection timed out.")
        } catch (_: IOException) {
            GatewayHealthStatus.Error("Could not reach gateway.")
        }
    }

    private fun parseBody(body: String): GatewayHealthStatus = try {
        val dto = json.decodeFromString<HealthResponseDto>(body)
        if (dto.status.equals("ok", ignoreCase = true)) {
            GatewayHealthStatus.Ok(
                provider = dto.provider.ifBlank { "unknown" },
                schemaVersion = dto.schemaVersion.ifBlank { "unknown" },
            )
        } else {
            GatewayHealthStatus.Error("Gateway reported unhealthy status.")
        }
    } catch (_: SerializationException) {
        GatewayHealthStatus.Error("Unexpected response from /healthz.")
    }
}
