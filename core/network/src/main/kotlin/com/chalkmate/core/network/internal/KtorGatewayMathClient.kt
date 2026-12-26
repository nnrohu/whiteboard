package com.chalkmate.core.network.internal

import com.chalkmate.core.network.api.GatewayConfig
import com.chalkmate.core.network.api.GatewayConfigProvider
import com.chalkmate.core.network.api.GatewayErrorKind
import com.chalkmate.core.network.api.GatewayMathClient
import com.chalkmate.core.network.api.GatewayMathRequest
import com.chalkmate.core.network.api.GatewayMathResponse
import com.chalkmate.core.network.api.GatewayMathStatus
import com.chalkmate.core.network.api.GatewayTokenStore
import io.ktor.client.HttpClient
import io.ktor.client.call.body
import io.ktor.client.engine.HttpClientEngine
import io.ktor.client.plugins.HttpRequestTimeoutException
import io.ktor.client.plugins.HttpTimeout
import io.ktor.client.plugins.contentnegotiation.ContentNegotiation
import io.ktor.client.request.header
import io.ktor.client.request.post
import io.ktor.client.request.setBody
import io.ktor.client.statement.HttpResponse
import io.ktor.client.statement.bodyAsText
import io.ktor.http.ContentType
import io.ktor.http.HttpHeaders
import io.ktor.http.HttpStatusCode
import io.ktor.http.contentType
import io.ktor.http.isSuccess
import io.ktor.serialization.kotlinx.json.json
import kotlinx.coroutines.CancellationException
import kotlinx.serialization.Serializable
import kotlinx.serialization.SerializationException
import kotlinx.serialization.json.Json
import java.io.IOException
import java.net.SocketTimeoutException

private const val MATH_TIMEOUT_MS = 10_000L

@Serializable
private data class MathTokenRequestDto(val deviceId: String)

@Serializable
private data class MathTokenResponseDto(val token: String)

@Serializable
private data class MathSolveRequestDto(val expression: String, val operation: String, val variable: String? = null)

@Serializable
private data class MathSolveResponseDto(
    val operation: String,
    val variable: String? = null,
    val result: String,
    val latex: String,
    val steps: List<String> = emptyList(),
)

@Serializable
private data class FastApiDetailDto(val detail: String? = null)

/**
 * Ktor client calling `POST <baseUrl>/v1/tools/math/solve` with beta JWT auth and a single
 * HTTP 401 refresh retry (`S22-02`, ADR 0003, ADR 0020).
 */
internal class KtorGatewayMathClient(
    private val configProvider: GatewayConfigProvider,
    private val tokenStore: GatewayTokenStore,
    engine: HttpClientEngine,
) : GatewayMathClient {
    private val json = Json { ignoreUnknownKeys = true }
    private val httpClient = HttpClient(engine) {
        install(ContentNegotiation) { json(json) }
        install(HttpTimeout) {
            connectTimeoutMillis = MATH_TIMEOUT_MS
            socketTimeoutMillis = MATH_TIMEOUT_MS
            requestTimeoutMillis = MATH_TIMEOUT_MS
        }
    }

    override suspend fun solve(request: GatewayMathRequest): GatewayMathStatus {
        val baseUrl = resolveBaseUrl(configProvider.awaitCurrent()) ?: return GatewayMathStatus.Error(
            GatewayErrorKind.UNCONFIGURED,
            "Math solver requires a configured gateway URL in Settings.",
        )
        return try {
            executeWithAuth(baseUrl, request)
        } catch (exc: CancellationException) {
            throw exc
        } catch (_: HttpRequestTimeoutException) {
            GatewayMathStatus.Error(GatewayErrorKind.TIMEOUT, "Math solver timed out.")
        } catch (_: SocketTimeoutException) {
            GatewayMathStatus.Error(GatewayErrorKind.TIMEOUT, "Math solver timed out.")
        } catch (_: IOException) {
            GatewayMathStatus.Error(GatewayErrorKind.OFFLINE, "No connection to math solver gateway.")
        }
    }

    private suspend fun executeWithAuth(baseUrl: String, request: GatewayMathRequest): GatewayMathStatus {
        val firstToken = resolveToken(baseUrl)
        if (firstToken is GatewayMathStatus.Error) return firstToken
        val first = postSolve(baseUrl, (firstToken as TokenOk).token, request)
        return if (first.status != HttpStatusCode.Unauthorized) {
            parseSolveResponse(first)
        } else {
            tokenStore.clearToken()
            when (val refreshed = resolveToken(baseUrl)) {
                is GatewayMathStatus.Error -> refreshed
                else -> parseSolveResponse(postSolve(baseUrl, (refreshed as TokenOk).token, request))
            }
        }
    }

    private fun resolveBaseUrl(config: GatewayConfig): String? = if (!config.isConfigured) {
        null
    } else {
        runCatching { config.validatedBaseUrl() }.getOrNull()
    }

    private suspend fun resolveToken(baseUrl: String): Any {
        tokenStore.getToken()?.takeIf { it.isNotBlank() }?.let { return TokenOk(it) }
        val deviceId = tokenStore.getOrCreateDeviceId()
        val response = httpClient.post("$baseUrl/v1/auth/beta-token") {
            contentType(ContentType.Application.Json)
            setBody(MathTokenRequestDto(deviceId))
        }
        return if (!response.status.isSuccess()) {
            mapFailure(response.status, runCatching { response.bodyAsText() }.getOrDefault(""))
        } else {
            val token = response.body<MathTokenResponseDto>().token
            tokenStore.saveToken(token)
            TokenOk(token)
        }
    }

    private suspend fun postSolve(baseUrl: String, bearerToken: String, request: GatewayMathRequest): HttpResponse =
        httpClient.post("$baseUrl/v1/tools/math/solve") {
            header(HttpHeaders.Authorization, "Bearer $bearerToken")
            contentType(ContentType.Application.Json)
            setBody(MathSolveRequestDto(request.expression, request.operation, request.variable))
        }

    private suspend fun parseSolveResponse(response: HttpResponse): GatewayMathStatus {
        val rawBody = runCatching { response.bodyAsText() }.getOrDefault("")
        if (!response.status.isSuccess()) return mapFailure(response.status, rawBody)
        return try {
            val dto = json.decodeFromString<MathSolveResponseDto>(rawBody)
            GatewayMathStatus.Ok(
                GatewayMathResponse(
                    operation = dto.operation,
                    variable = dto.variable,
                    result = dto.result,
                    latex = dto.latex,
                    steps = dto.steps,
                ),
            )
        } catch (_: SerializationException) {
            GatewayMathStatus.Error(GatewayErrorKind.INVALID_RESPONSE, "Unexpected math solver response.")
        }
    }

    private fun mapFailure(status: HttpStatusCode, body: String): GatewayMathStatus.Error {
        val detail = runCatching { json.decodeFromString<FastApiDetailDto>(body).detail }
            .getOrNull()
            ?.takeIf(String::isNotBlank)
        return when (status) {
            HttpStatusCode.Unauthorized -> GatewayMathStatus.Error(
                GatewayErrorKind.UNAUTHORIZED,
                "Authentication failed.",
            )

            HttpStatusCode.TooManyRequests -> GatewayMathStatus.Error(
                GatewayErrorKind.RATE_LIMITED,
                detail ?: "Too many requests. Try again shortly.",
            )

            HttpStatusCode.UnprocessableEntity, HttpStatusCode.BadRequest -> GatewayMathStatus.Error(
                GatewayErrorKind.INVALID_RESPONSE,
                detail ?: "Could not solve this expression.",
            )

            HttpStatusCode.GatewayTimeout -> GatewayMathStatus.Error(
                GatewayErrorKind.TIMEOUT,
                detail ?: "Math solver timed out.",
            )

            else -> GatewayMathStatus.Error(
                GatewayErrorKind.SERVER_ERROR,
                detail ?: "Math solver returned HTTP ${status.value}.",
            )
        }
    }

    private data class TokenOk(val token: String)
}
