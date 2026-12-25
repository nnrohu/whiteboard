package com.chalkmate.core.network.internal

import com.chalkmate.core.network.api.GatewayClient
import com.chalkmate.core.network.api.GatewayConfig
import com.chalkmate.core.network.api.GatewayConfigProvider
import com.chalkmate.core.network.api.GatewayErrorKind
import com.chalkmate.core.network.api.GatewaySseEvent
import com.chalkmate.core.network.api.GatewayStreamItem
import com.chalkmate.core.network.api.GatewayTokenStore
import io.ktor.client.HttpClient
import io.ktor.client.call.body
import io.ktor.client.engine.HttpClientEngine
import io.ktor.client.plugins.HttpRequestTimeoutException
import io.ktor.client.plugins.HttpTimeout
import io.ktor.client.plugins.contentnegotiation.ContentNegotiation
import io.ktor.client.request.header
import io.ktor.client.request.post
import io.ktor.client.request.preparePost
import io.ktor.client.request.setBody
import io.ktor.client.statement.bodyAsChannel
import io.ktor.client.statement.bodyAsText
import io.ktor.http.ContentType
import io.ktor.http.HttpHeaders
import io.ktor.http.HttpStatusCode
import io.ktor.http.contentType
import io.ktor.http.isSuccess
import io.ktor.serialization.kotlinx.json.json
import io.ktor.utils.io.ByteReadChannel
import io.ktor.utils.io.readLine
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flow
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json
import java.io.IOException
import java.net.SocketTimeoutException

private const val CONNECT_TIMEOUT_MS = 10_000L
private const val SOCKET_TIMEOUT_MS = 60_000L
private const val REQUEST_TIMEOUT_MS = 90_000L

@Serializable
private data class BetaTokenRequestDto(val deviceId: String)

@Serializable
private data class BetaTokenResponseDto(val token: String)

/**
 * Ktor 3.6.3 client implementing beta JWT auth and POST SSE streaming against
 * `backend/agent-gateway` (ADR 0003, ADR 0004, ADR 0017).
 */
internal class KtorGatewayClient(
    private val configProvider: GatewayConfigProvider,
    private val tokenStore: GatewayTokenStore,
    engine: HttpClientEngine,
) : GatewayClient {
    internal constructor(
        config: GatewayConfig,
        tokenStore: GatewayTokenStore,
        engine: HttpClientEngine,
    ) : this(
        configProvider = object : GatewayConfigProvider {
            override fun current(): GatewayConfig = config
        },
        tokenStore = tokenStore,
        engine = engine,
    )

    private val httpClient = HttpClient(engine) {
        install(ContentNegotiation) {
            json(Json { ignoreUnknownKeys = true })
        }
        install(HttpTimeout) {
            connectTimeoutMillis = CONNECT_TIMEOUT_MS
            socketTimeoutMillis = SOCKET_TIMEOUT_MS
            requestTimeoutMillis = REQUEST_TIMEOUT_MS
        }
    }

    override val isConfigured: Boolean
        get() = configProvider.current().isConfigured

    override fun streamAgentRun(requestJson: String): Flow<GatewayStreamItem> = flow {
        val config = configProvider.awaitCurrent()
        val baseUrl = resolveBaseUrlOrEmitFailure(config) { emit(it) } ?: return@flow
        val token = resolveTokenOrEmitFailure(baseUrl) { emit(it) } ?: return@flow
        try {
            val unauthorized = executeRunStream(baseUrl, token, requestJson) { emit(it) }
            if (unauthorized) {
                tokenStore.clearToken()
                val refreshed = resolveTokenOrEmitFailure(baseUrl) { emit(it) } ?: return@flow
                val retryUnauthorized = executeRunStream(baseUrl, refreshed, requestJson) { emit(it) }
                if (retryUnauthorized) {
                    emit(GatewayStreamItem.Failure(GatewayErrorKind.UNAUTHORIZED, "Session expired."))
                }
            }
        } catch (exc: CancellationException) {
            throw exc
        } catch (exc: HttpRequestTimeoutException) {
            emit(GatewayStreamItem.Failure(GatewayErrorKind.TIMEOUT, exc.message ?: "Request timed out."))
        } catch (_: SocketTimeoutException) {
            emit(GatewayStreamItem.Failure(GatewayErrorKind.TIMEOUT, "Gateway timed out."))
        } catch (_: IOException) {
            emit(GatewayStreamItem.Failure(GatewayErrorKind.OFFLINE, "No connection to Autopilot gateway."))
        }
    }

    private suspend fun resolveBaseUrlOrEmitFailure(
        config: GatewayConfig,
        emitFailure: suspend (GatewayStreamItem.Failure) -> Unit,
    ): String? = if (!config.isConfigured) {
        emitFailure(GatewayStreamItem.Failure(GatewayErrorKind.UNCONFIGURED, "Gateway is not configured."))
        null
    } else {
        try {
            config.validatedBaseUrl()
        } catch (exc: IllegalArgumentException) {
            emitFailure(
                GatewayStreamItem.Failure(
                    GatewayErrorKind.UNCONFIGURED,
                    exc.message ?: "Invalid gateway configuration.",
                ),
            )
            null
        }
    }

    private suspend fun resolveTokenOrEmitFailure(
        baseUrl: String,
        emitFailure: suspend (GatewayStreamItem.Failure) -> Unit,
    ): String? {
        tokenStore.getToken()?.takeIf { it.isNotBlank() }?.let { return it }
        return try {
            val deviceId = tokenStore.getOrCreateDeviceId()
            val response = httpClient.post("$baseUrl/v1/auth/beta-token") {
                contentType(ContentType.Application.Json)
                setBody(BetaTokenRequestDto(deviceId))
            }
            if (!response.status.isSuccess()) {
                val detail = runCatching { response.bodyAsText() }.getOrDefault("")
                emitFailure(mapHttpFailure(response.status, detail))
                null
            } else {
                val token = response.body<BetaTokenResponseDto>().token
                tokenStore.saveToken(token)
                token
            }
        } catch (exc: CancellationException) {
            throw exc
        } catch (_: HttpRequestTimeoutException) {
            emitFailure(GatewayStreamItem.Failure(GatewayErrorKind.TIMEOUT, "Auth request timed out."))
            null
        } catch (_: SocketTimeoutException) {
            emitFailure(GatewayStreamItem.Failure(GatewayErrorKind.TIMEOUT, "Auth request timed out."))
            null
        } catch (_: IOException) {
            emitFailure(GatewayStreamItem.Failure(GatewayErrorKind.OFFLINE, "No connection to Autopilot gateway."))
            null
        }
    }

    /** Returns `true` if the server responded with HTTP 401 so the caller can refresh once. */
    private suspend fun executeRunStream(
        baseUrl: String,
        bearerToken: String,
        requestJson: String,
        emitItem: suspend (GatewayStreamItem) -> Unit,
    ): Boolean {
        var unauthorized = false
        httpClient.preparePost("$baseUrl/v1/agent/run") {
            header(HttpHeaders.Authorization, "Bearer $bearerToken")
            header(HttpHeaders.Accept, ContentType.Text.EventStream.toString())
            contentType(ContentType.Application.Json)
            setBody(requestJson)
        }.execute { response ->
            when {
                response.status == HttpStatusCode.Unauthorized -> unauthorized = true

                !response.status.isSuccess() -> {
                    val detail = runCatching { response.bodyAsText() }.getOrDefault("")
                    emitItem(mapHttpFailure(response.status, detail))
                }

                else -> readSseEvents(response.bodyAsChannel()) { event ->
                    emitItem(GatewayStreamItem.Event(event))
                }
            }
        }
        return unauthorized
    }

    private suspend fun readSseEvents(channel: ByteReadChannel, onEvent: suspend (GatewaySseEvent) -> Unit) {
        var eventName = "message"
        val dataLines = mutableListOf<String>()
        while (!channel.isClosedForRead) {
            val line = channel.readLine() ?: break
            when {
                line.startsWith(":") -> Unit

                line.startsWith("event:") -> eventName = line.removePrefix("event:").trim()

                line.startsWith("data:") -> dataLines.add(line.removePrefix("data:").trimStart())

                line.isEmpty() && dataLines.isNotEmpty() -> {
                    onEvent(GatewaySseEvent(eventName, dataLines.joinToString("\n")))
                    eventName = "message"
                    dataLines.clear()
                }
            }
        }
        if (dataLines.isNotEmpty()) {
            onEvent(GatewaySseEvent(eventName, dataLines.joinToString("\n")))
        }
    }

    private fun mapHttpFailure(status: HttpStatusCode, body: String): GatewayStreamItem.Failure = when (status) {
        HttpStatusCode.Unauthorized -> GatewayStreamItem.Failure(
            GatewayErrorKind.UNAUTHORIZED,
            "Authentication failed.",
        )

        HttpStatusCode.PayloadTooLarge -> GatewayStreamItem.Failure(
            GatewayErrorKind.PAYLOAD_TOO_LARGE,
            "Board snapshot is too large for Autopilot.",
        )

        HttpStatusCode.TooManyRequests -> {
            val kind = if (body.contains("budget", ignoreCase = true)) {
                GatewayErrorKind.QUOTA_EXCEEDED
            } else {
                GatewayErrorKind.RATE_LIMITED
            }
            val message = if (kind == GatewayErrorKind.QUOTA_EXCEEDED) {
                "Daily AI budget reached for this device."
            } else {
                "Too many requests. Try again shortly."
            }
            GatewayStreamItem.Failure(kind, message)
        }

        HttpStatusCode.UnprocessableEntity, HttpStatusCode.BadRequest -> GatewayStreamItem.Failure(
            GatewayErrorKind.INVALID_RESPONSE,
            "Gateway rejected the request.",
        )

        else -> GatewayStreamItem.Failure(
            GatewayErrorKind.SERVER_ERROR,
            "Autopilot gateway returned HTTP ${status.value}.",
        )
    }
}
