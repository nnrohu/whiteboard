package com.chalkmate.core.network

import com.chalkmate.core.network.api.GatewayConfig
import com.chalkmate.core.network.api.GatewayConfigProvider
import com.chalkmate.core.network.api.GatewayErrorKind
import com.chalkmate.core.network.api.GatewaySseEvent
import com.chalkmate.core.network.api.GatewayStreamItem
import com.chalkmate.core.network.api.GatewayTokenStore
import com.chalkmate.core.network.internal.KtorGatewayClient
import io.ktor.client.engine.mock.MockEngine
import io.ktor.client.engine.mock.respond
import io.ktor.http.ContentType
import io.ktor.http.HttpHeaders
import io.ktor.http.HttpStatusCode
import io.ktor.http.headersOf
import kotlinx.coroutines.flow.toList
import kotlinx.coroutines.test.runTest
import org.junit.jupiter.api.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertTrue

class KtorGatewayClientTest {
    @Test
    fun `GatewayConfig enforces HTTPS outside debug loopback`() {
        assertEquals("https://api.example.com", GatewayConfig("https://api.example.com/").validatedBaseUrl())
        assertEquals(
            "http://10.0.2.2:8080",
            GatewayConfig("http://10.0.2.2:8080/", allowDebugLoopback = true).validatedBaseUrl(),
        )
        assertFailsWith<IllegalArgumentException> {
            GatewayConfig("http://api.example.com", allowDebugLoopback = true).validatedBaseUrl()
        }
        assertFailsWith<IllegalArgumentException> {
            GatewayConfig("http://10.0.2.2:8080", allowDebugLoopback = false).validatedBaseUrl()
        }
        assertFailsWith<IllegalArgumentException> {
            GatewayConfig("https://user:pass@api.example.com").validatedBaseUrl()
        }
        assertFailsWith<IllegalArgumentException> {
            GatewayConfig("https://api.example.com?token=leak").validatedBaseUrl()
        }
    }

    @Test
    fun `dynamic GatewayConfigProvider updates isConfigured and target URL`() = runTest {
        var currentConfig = GatewayConfig(null)
        val seenHosts = mutableListOf<String>()
        val engine = MockEngine { request ->
            seenHosts.add(request.url.host)
            when (request.url.encodedPath) {
                "/v1/auth/beta-token" -> respond(
                    content = """{"token":"jwt_dyn","tokenType":"bearer","expiresInSeconds":900}""",
                    status = HttpStatusCode.OK,
                    headers = headersOf(HttpHeaders.ContentType, ContentType.Application.Json.toString()),
                )

                else -> respond(
                    content = buildString {
                        append("event: completed\n")
                        append("""data: {"runId":"run_d"}""")
                        append("\n\n")
                    },
                    status = HttpStatusCode.OK,
                    headers = headersOf(HttpHeaders.ContentType, ContentType.Text.EventStream.toString()),
                )
            }
        }
        val provider = object : GatewayConfigProvider {
            override fun current(): GatewayConfig = currentConfig
        }
        val client = KtorGatewayClient(provider, InMemoryTokenStore(), engine)
        assertTrue(!client.isConfigured)
        currentConfig = GatewayConfig("https://staging.chalkmate.test")
        assertTrue(client.isConfigured)
        val items = client.streamAgentRun("{}").toList()
        assertEquals(1, items.size)
        assertTrue(seenHosts.all { it == "staging.chalkmate.test" })
    }

    @Test
    fun `unconfigured client emits UNCONFIGURED without calling network`() = runTest {
        var calls = 0
        val engine = MockEngine {
            calls++
            respond("unexpected", HttpStatusCode.InternalServerError)
        }
        val client = KtorGatewayClient(GatewayConfig(null), InMemoryTokenStore(), engine)
        val items = client.streamAgentRun("{}").toList()
        assertEquals(0, calls)
        assertEquals(GatewayErrorKind.UNCONFIGURED, (items.single() as GatewayStreamItem.Failure).kind)
    }

    @Test
    fun `mints beta token and parses SSE events including keep-alive comments`() = runTest {
        val seenAuth = mutableListOf<String>()
        val engine = MockEngine { request ->
            when (request.url.encodedPath) {
                "/v1/auth/beta-token" -> respond(
                    content = """{"token":"jwt_first","tokenType":"bearer","expiresInSeconds":900}""",
                    status = HttpStatusCode.OK,
                    headers = headersOf(HttpHeaders.ContentType, ContentType.Application.Json.toString()),
                )

                "/v1/agent/run" -> {
                    seenAuth.add(request.headers[HttpHeaders.Authorization].orEmpty())
                    respond(
                        content = buildString {
                            append(": keep-alive\n\n")
                            append("event: run_started\n")
                            append("""data: {"runId":"run_1"}""")
                            append("\n\n")
                            append("event: completed\n")
                            append("""data: {"runId":"run_1","summary":"Ready"}""")
                            append("\n\n")
                        },
                        status = HttpStatusCode.OK,
                        headers = headersOf(HttpHeaders.ContentType, ContentType.Text.EventStream.toString()),
                    )
                }

                else -> respond("not found", HttpStatusCode.NotFound)
            }
        }
        val store = InMemoryTokenStore()
        val client = KtorGatewayClient(GatewayConfig("https://gateway.chalkmate.test"), store, engine)
        val items = client.streamAgentRun("""{"prompt":"hi"}""").toList()
        assertEquals(listOf("Bearer jwt_first"), seenAuth)
        assertEquals<List<GatewayStreamItem>>(
            listOf(
                GatewayStreamItem.Event(GatewaySseEvent("run_started", """{"runId":"run_1"}""")),
                GatewayStreamItem.Event(GatewaySseEvent("completed", """{"runId":"run_1","summary":"Ready"}""")),
            ),
            items,
        )
        assertEquals("jwt_first", store.getToken())
    }

    @Test
    fun `refreshes beta token once on HTTP 401`() = runTest {
        var tokenCount = 0
        var runCount = 0
        val engine = MockEngine { request ->
            when (request.url.encodedPath) {
                "/v1/auth/beta-token" -> {
                    tokenCount++
                    respond(
                        content = """{"token":"jwt_$tokenCount"}""",
                        status = HttpStatusCode.OK,
                        headers = headersOf(HttpHeaders.ContentType, ContentType.Application.Json.toString()),
                    )
                }

                "/v1/agent/run" -> {
                    runCount++
                    if (runCount == 1) {
                        respond("expired", HttpStatusCode.Unauthorized)
                    } else {
                        respond(
                            content = """event: completed
data: {"runId":"run_ok"}

""",
                            status = HttpStatusCode.OK,
                            headers = headersOf(HttpHeaders.ContentType, ContentType.Text.EventStream.toString()),
                        )
                    }
                }

                else -> respond("not found", HttpStatusCode.NotFound)
            }
        }
        val store = InMemoryTokenStore(initialToken = "stale_jwt")
        val client = KtorGatewayClient(GatewayConfig("https://gateway.chalkmate.test"), store, engine)
        val items = client.streamAgentRun("{}").toList()
        assertEquals(1, tokenCount)
        assertEquals(2, runCount)
        assertEquals("jwt_1", store.getToken())
        assertTrue(items.single() is GatewayStreamItem.Event)
    }

    @Test
    fun `maps 429 budget vs rate limit and 413 payload too large`() = runTest {
        val statuses = ArrayDeque(
            listOf(
                HttpStatusCode.TooManyRequests to """{"detail":"Daily AI budget reached"}""",
                HttpStatusCode.TooManyRequests to """{"detail":"Rate limit exceeded"}""",
                HttpStatusCode.PayloadTooLarge to """{"detail":"Too large"}""",
            ),
        )
        val engine = MockEngine {
            val (code, body) = statuses.removeFirst()
            respond(body, code)
        }
        val client = KtorGatewayClient(
            GatewayConfig("https://gateway.chalkmate.test"),
            InMemoryTokenStore("valid_jwt"),
            engine,
        )
        assertEquals(
            GatewayErrorKind.QUOTA_EXCEEDED,
            (client.streamAgentRun("{}").toList().single() as GatewayStreamItem.Failure).kind,
        )
        assertEquals(
            GatewayErrorKind.RATE_LIMITED,
            (client.streamAgentRun("{}").toList().single() as GatewayStreamItem.Failure).kind,
        )
        assertEquals(
            GatewayErrorKind.PAYLOAD_TOO_LARGE,
            (client.streamAgentRun("{}").toList().single() as GatewayStreamItem.Failure).kind,
        )
    }

    private class InMemoryTokenStore(initialToken: String? = null) : GatewayTokenStore {
        private var token: String? = initialToken
        private var deviceId: String = "dev_testdevice01"
        override suspend fun getToken(): String? = token
        override suspend fun saveToken(token: String) {
            this.token = token
        }

        override suspend fun clearToken() {
            token = null
        }

        override suspend fun getOrCreateDeviceId(): String = deviceId
    }
}
