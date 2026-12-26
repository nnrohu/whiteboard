package com.chalkmate.core.network.internal

import com.chalkmate.core.network.api.GatewayConfig
import com.chalkmate.core.network.api.GatewayConfigProvider
import com.chalkmate.core.network.api.GatewayErrorKind
import com.chalkmate.core.network.api.GatewayMathRequest
import com.chalkmate.core.network.api.GatewayMathStatus
import com.chalkmate.core.network.api.GatewayTokenStore
import io.ktor.client.engine.mock.MockEngine
import io.ktor.client.engine.mock.respond
import io.ktor.http.HttpHeaders
import io.ktor.http.HttpStatusCode
import io.ktor.http.headersOf
import kotlinx.coroutines.test.runTest
import org.junit.jupiter.api.Test
import java.io.IOException
import kotlin.test.assertEquals
import kotlin.test.assertTrue

class KtorGatewayMathClientTest {
    private class MemoryTokenStore(var token: String? = null) : GatewayTokenStore {
        var clearCount = 0
        override suspend fun getToken(): String? = token
        override suspend fun saveToken(token: String) {
            this.token = token
        }
        override suspend fun clearToken() {
            clearCount++
            token = null
        }
        override suspend fun getOrCreateDeviceId(): String = "dev_test123456"
    }

    private fun provider(baseUrl: String?) = object : GatewayConfigProvider {
        override fun current(): GatewayConfig = GatewayConfig(baseUrl = baseUrl, allowDebugLoopback = true)
    }

    @Test
    fun mintsTokenAndSolvesEquation() = runTest {
        val store = MemoryTokenStore()
        val seenPaths = mutableListOf<String>()
        val engine = MockEngine { request ->
            seenPaths.add(request.url.encodedPath)
            when (request.url.encodedPath) {
                "/v1/auth/beta-token" -> respond(
                    content = """{"token":"jwt_1","tokenType":"bearer","expiresInSeconds":900}""",
                    status = HttpStatusCode.OK,
                    headers = headersOf(HttpHeaders.ContentType, "application/json"),
                )

                "/v1/tools/math/solve" -> {
                    assertEquals("Bearer jwt_1", request.headers[HttpHeaders.Authorization])
                    respond(
                        content = """{"operation":"solve","variable":"x","result":"x = 6",""" +
                            """"latex":"x = 6","steps":["Start","Subtract 5","Divide by 2"]}""",
                        status = HttpStatusCode.OK,
                        headers = headersOf(HttpHeaders.ContentType, "application/json"),
                    )
                }

                else -> respond(content = "nope", status = HttpStatusCode.NotFound)
            }
        }
        val client = KtorGatewayMathClient(provider("https://3.6.120.164.sslip.io"), store, engine)
        val result = client.solve(GatewayMathRequest("2*x + 5 = 17", "solve"))
        assertTrue(result is GatewayMathStatus.Ok)
        assertEquals("x = 6", result.response.result)
        assertEquals(3, result.response.steps.size)
        assertEquals(listOf("/v1/auth/beta-token", "/v1/tools/math/solve"), seenPaths)
    }

    @Test
    fun refreshesOnceOn401AndExtracts422Detail() = runTest {
        val store = MemoryTokenStore(token = "stale_jwt")
        var solveCalls = 0
        val engine = MockEngine { request ->
            when (request.url.encodedPath) {
                "/v1/auth/beta-token" -> respond(
                    content = """{"token":"fresh_jwt","tokenType":"bearer","expiresInSeconds":900}""",
                    status = HttpStatusCode.OK,
                    headers = headersOf(HttpHeaders.ContentType, "application/json"),
                )

                "/v1/tools/math/solve" -> {
                    solveCalls++
                    if (solveCalls == 1) {
                        respond(content = "expired", status = HttpStatusCode.Unauthorized)
                    } else if (solveCalls == 2) {
                        assertEquals("Bearer fresh_jwt", request.headers[HttpHeaders.Authorization])
                        respond(
                            content = """{"operation":"simplify","variable":null,"result":"2*x",""" +
                                """"latex":"2 x","steps":["Combine like terms"]}""",
                            status = HttpStatusCode.OK,
                            headers = headersOf(HttpHeaders.ContentType, "application/json"),
                        )
                    } else {
                        respond(
                            content = """{"detail":"Unsupported syntax"}""",
                            status = HttpStatusCode.UnprocessableEntity,
                            headers = headersOf(HttpHeaders.ContentType, "application/json"),
                        )
                    }
                }

                else -> respond(content = "nope", status = HttpStatusCode.NotFound)
            }
        }
        val client = KtorGatewayMathClient(provider("http://127.0.0.1:8080"), store, engine)
        val ok = client.solve(GatewayMathRequest("x + x", "simplify"))
        assertTrue(ok is GatewayMathStatus.Ok)
        assertEquals(1, store.clearCount)

        val rejected = client.solve(GatewayMathRequest("__import__('os')", "evaluate"))
        assertTrue(rejected is GatewayMathStatus.Error)
        assertEquals(GatewayErrorKind.INVALID_RESPONSE, rejected.kind)
        assertEquals("Unsupported syntax", rejected.message)
    }

    @Test
    fun returnsUnconfiguredWithoutHttpWhenClearedAndMapsOffline() = runTest {
        var calls = 0
        val unconfigured = KtorGatewayMathClient(
            provider(null),
            MemoryTokenStore(),
            MockEngine {
                calls++
                respond(content = "should not happen", status = HttpStatusCode.OK)
            },
        )
        val res = unconfigured.solve(GatewayMathRequest("2+2", "evaluate"))
        assertTrue(res is GatewayMathStatus.Error)
        assertEquals(GatewayErrorKind.UNCONFIGURED, res.kind)
        assertEquals(0, calls)

        val offline = KtorGatewayMathClient(
            provider("https://3.6.120.164.sslip.io"),
            MemoryTokenStore(token = "jwt"),
            MockEngine { throw IOException("offline") },
        )
        val offRes = offline.solve(GatewayMathRequest("2+2", "evaluate"))
        assertTrue(offRes is GatewayMathStatus.Error)
        assertEquals(GatewayErrorKind.OFFLINE, offRes.kind)
    }
}
