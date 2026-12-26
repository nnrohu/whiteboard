package com.chalkmate.core.network.internal

import com.chalkmate.core.network.api.GatewayHealthStatus
import com.chalkmate.core.network.api.GatewayLoopbackPolicy
import io.ktor.client.engine.mock.MockEngine
import io.ktor.client.engine.mock.respond
import io.ktor.http.HttpHeaders
import io.ktor.http.HttpStatusCode
import io.ktor.http.headersOf
import kotlinx.coroutines.test.runTest
import org.junit.jupiter.api.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

class KtorGatewayHealthClientTest {
    @Test
    fun parsesHealthyResponseAndRejectsInsecureHttpWhenDisallowed() = runTest {
        val engine = MockEngine { request ->
            assertEquals("/healthz", request.url.encodedPath)
            respond(
                content = """{"status":"ok","provider":"gemini","schemaVersion":"1.1"}""",
                status = HttpStatusCode.OK,
                headers = headersOf(HttpHeaders.ContentType, "application/json"),
            )
        }
        val client = KtorGatewayHealthClient(
            loopbackPolicy = GatewayLoopbackPolicy(allowDebugLoopback = false),
            engine = engine,
        )

        val ok = client.checkHealth("https://3.6.120.164.sslip.io/")
        assertEquals(GatewayHealthStatus.Ok(provider = "gemini", schemaVersion = "1.1"), ok)

        val rejected = client.checkHealth("http://insecure.example.com")
        assertTrue(rejected is GatewayHealthStatus.Error)
    }

    @Test
    fun mapsHttpErrorsAndMalformedJsonToError() = runTest {
        val serverErr = KtorGatewayHealthClient(
            loopbackPolicy = GatewayLoopbackPolicy(allowDebugLoopback = true),
            engine = MockEngine {
                respond(content = "fail", status = HttpStatusCode.ServiceUnavailable)
            },
        )
        assertTrue(serverErr.checkHealth("http://127.0.0.1:8080") is GatewayHealthStatus.Error)

        val badJson = KtorGatewayHealthClient(
            loopbackPolicy = GatewayLoopbackPolicy(allowDebugLoopback = true),
            engine = MockEngine {
                respond(content = "not-json", status = HttpStatusCode.OK)
            },
        )
        assertTrue(badJson.checkHealth("http://127.0.0.1:8080") is GatewayHealthStatus.Error)
    }
}
