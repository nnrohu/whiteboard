package com.chalkmate.e2e

import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.filters.LargeTest
import androidx.test.uiautomator.By
import androidx.test.uiautomator.Until
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import java.io.BufferedInputStream
import java.net.InetAddress
import java.net.ServerSocket
import java.net.Socket
import java.nio.charset.StandardCharsets
import java.util.concurrent.atomic.AtomicBoolean

/**
 * End-to-end Sprint 18 verification (`S18-07`, ADR 0017, ADR 0018):
 * 1. `Open Settings` navigates from Autopilot to Settings and rejects insecure non-loopback HTTP.
 * 2. Local loopback HTTP mock gateway streams two Draft 2020-12 `add_text` tool calls -> preview ->
 *    `Accept & apply` -> `"Added by AI"` badge visible -> single-step Undo clears both items and
 *    badge -> Redo restores both items and badge -> persists across force-stop.
 */
@LargeTest
@RunWith(AndroidJUnit4::class)
class OfflineV10AutopilotUndoE2eTest {
    @Test
    fun openSettingsFromAutopilotRejectsInsecureHttpGatewayUrl() = runCleanBoardSession {
        findActionScrollable(ACTION_AUTOPILOT).click()
        assertNotNull("Expected Open Settings button", waitText(ACTION_OPEN_SETTINGS))
        findText(ACTION_OPEN_SETTINGS)!!.click()
        assertNotNull("Expected Settings title", waitText(SETTINGS_TITLE))

        assertNotNull("Expected Save URL button", scrollDownToText(ACTION_SAVE_URL))
        val urlField = findEditText()
        assertNotNull("Expected Gateway URL text field", urlField)
        urlField!!.click()
        urlField.text = "http://insecure.example.com"
        clickTextWhenSettled(ACTION_SAVE_URL)
        assertNotNull(
            "Expected HTTPS validation error (texts=${visibleTexts()})",
            waitTextContains("Gateway requires HTTPS"),
        )
    }

    @Test
    fun loopbackGatewayDraftAcceptBadgeUndoRedoAndForceStop() = runCleanBoardSession {
        LocalMockGatewayServer().use { server ->
            val gatewayUrl = "http://127.0.0.1:${server.port}"
            findActionScrollable(ACTION_AUTOPILOT).click()
            assertNotNull("Expected Open Settings button", waitText(ACTION_OPEN_SETTINGS))
            findText(ACTION_OPEN_SETTINGS)!!.click()
            assertNotNull("Expected Settings title", waitText(SETTINGS_TITLE))

            assertNotNull("Expected Save URL button", scrollDownToText(ACTION_SAVE_URL))
            val urlField = findEditText()
            assertNotNull("Expected Gateway URL field", urlField)
            urlField!!.text = gatewayUrl
            clickTextWhenSettled(ACTION_SAVE_URL)
            assertNotNull(
                "Expected Gateway URL saved feedback (texts=${visibleTexts()})",
                waitText(GATEWAY_SAVED_TEXT) ?: scrollDownToText(GATEWAY_SAVED_TEXT),
            )

            waitDesc(SETTINGS_BACK_DESC)!!.click()
            assertNotNull("Expected Autopilot screen", waitText(AUTOPILOT_TITLE))
            assertNull("Expected unconfigured banner cleared", scope.device.findObject(By.text(UNCONFIGURED_TITLE)))

            val promptField = findEditText()
            assertNotNull("Expected prompt field", promptField)
            promptField!!.text = "Add two short notes"
            scrollDownToText(ACTION_DRAFT_LESSON)!!.click()

            assertNotNull(
                "Expected proposed changes preview (addr=${server.boundAddress}, port=${server.port}, " +
                    "accepted=${server.acceptedCount.get()}, " +
                    "sawAuth=${server.sawAuthRequest.get()}, sawRun=${server.sawRunRequest.get()}, " +
                    "lastLine=${server.lastRequestLine}, err=${server.lastServerError}, " +
                    "pageId=${server.lastPageId}, texts=${visibleTexts()})",
                waitText(PREVIEW_HEADER_TWO, timeoutMs = PREVIEW_WAIT_MS) ?: scrollDownToText(PREVIEW_HEADER_TWO),
            )
            scrollDownToText(ACTION_ACCEPT)!!.click()
            waitForPage(pageNumber = 1, pageCount = 1, itemCount = 2)
            assertNotNull("Expected AI badge visible", waitDesc(AI_BADGE_DESC))

            findActionScrollable(BoardLabels.ACTION_UNDO).click()
            waitForPage(pageNumber = 1, pageCount = 1, itemCount = 0)
            assertNull("Expected AI badge removed after undo", scope.device.findObject(By.desc(AI_BADGE_DESC)))

            findActionScrollable(BoardLabels.ACTION_REDO).click()
            waitForPage(pageNumber = 1, pageCount = 1, itemCount = 2)
            assertNotNull("Expected AI badge restored after redo", waitDesc(AI_BADGE_DESC))

            forceStopAndRelaunch()
            waitForPage(pageNumber = 1, pageCount = 1, itemCount = 2)
            assertEquals(2, scope.device.findObjects(By.desc(AI_BADGE_DESC)).size)
            assertTrue("Mock gateway received run request", server.sawRunRequest.get())
        }
    }

    private fun BoardE2eDriver.waitText(text: String, timeoutMs: Long = UI_WAIT_MS) =
        scope.device.wait(Until.findObject(By.text(text)), timeoutMs)

    private fun BoardE2eDriver.waitTextContains(sub: String) =
        scope.device.wait(Until.findObject(By.textContains(sub)), UI_WAIT_MS)
            ?: findScrollableMatch { scope.device.findObject(By.textContains(sub)) }

    private fun BoardE2eDriver.waitDesc(desc: String) = scope.device.wait(Until.findObject(By.desc(desc)), UI_WAIT_MS)

    private fun BoardE2eDriver.findText(text: String) = scope.device.wait(Until.findObject(By.text(text)), UI_WAIT_MS)
        ?: findScrollableMatch { scope.device.findObject(By.text(text)) }

    private fun BoardE2eDriver.findEditText() =
        scope.device.wait(Until.findObject(By.clazz(EDIT_TEXT_CLASS)), UI_WAIT_MS)
            ?: scope.device.wait(Until.findObject(By.clazz(TEXT_INPUT_CLASS)), UI_WAIT_MS)
            ?: findScrollableMatch { scope.device.findObject(By.clazz(EDIT_TEXT_CLASS)) }

    private fun BoardE2eDriver.visibleTexts(): List<String> = scope.device
        .findObjects(By.text(java.util.regex.Pattern.compile(".*")))
        .mapNotNull { obj ->
            try {
                obj.text?.takeIf(String::isNotBlank)
            } catch (_: androidx.test.uiautomator.StaleObjectException) {
                null
            }
        }
        .take(MAX_DIAGNOSTIC_TEXTS)

    private class LocalMockGatewayServer : AutoCloseable {
        private val socket = ServerSocket(0, 4, InetAddress.getByName("127.0.0.1"))
        private val running = AtomicBoolean(true)
        val acceptedCount = java.util.concurrent.atomic.AtomicInteger(0)
        val sawAuthRequest = AtomicBoolean(false)
        val sawRunRequest = AtomicBoolean(false)

        @Volatile var lastRequestLine: String = ""

        @Volatile var lastServerError: String = ""

        @Volatile var lastPageId: String = ""
        val boundAddress: String get() = socket.inetAddress?.hostAddress.orEmpty()
        val port: Int get() = socket.localPort

        private val thread = Thread {
            while (running.get()) {
                val client = try {
                    socket.accept()
                } catch (exc: java.io.IOException) {
                    if (running.get()) lastServerError = "accept:${exc.javaClass.simpleName}:${exc.message}"
                    break
                }
                acceptedCount.incrementAndGet()
                Thread {
                    try {
                        handleClient(client)
                    } catch (exc: java.io.IOException) {
                        lastServerError = "handle:${exc.javaClass.simpleName}:${exc.message}"
                    }
                }.apply {
                    isDaemon = true
                    start()
                }
            }
        }.apply {
            isDaemon = true
            start()
        }

        private fun handleClient(client: Socket) {
            client.use { conn ->
                val input = BufferedInputStream(conn.getInputStream())
                val (requestLine, body) = readHttpRequest(input)
                lastRequestLine = requestLine
                val response = when {
                    requestLine.startsWith("POST /v1/auth/beta-token") -> {
                        sawAuthRequest.set(true)
                        jsonResponse(
                            """{"token":"jwt_e2e_ok","tokenType":"bearer","expiresInSeconds":900}""",
                        )
                    }

                    requestLine.startsWith("POST /v1/agent/run") -> {
                        sawRunRequest.set(true)
                        val pageId = ACTIVE_PAGE_REGEX.find(body)?.groupValues?.get(1) ?: "p_fallback"
                        lastPageId = pageId
                        sseResponse(pageId)
                    }

                    else ->
                        "HTTP/1.1 404 Not Found" + CRLF + "Content-Length: 0" + CRLF + "Connection: close" + CRLF +
                            CRLF
                }
                conn.getOutputStream().write(response.toByteArray(StandardCharsets.UTF_8))
                conn.getOutputStream().flush()
            }
        }

        private fun readHttpRequest(input: BufferedInputStream): Pair<String, String> {
            val headerBytes = ArrayList<Byte>(INITIAL_HEADER_CAPACITY)
            var done = false
            while (!done) {
                val next = input.read()
                if (next == -1) {
                    done = true
                } else {
                    headerBytes.add(next.toByte())
                    if (endsWithHeaderTerminator(headerBytes)) {
                        done = true
                    }
                }
            }
            val headerText = String(headerBytes.toByteArray(), StandardCharsets.UTF_8)
            val lines = headerText.split(CRLF)
            val requestLine = lines.firstOrNull().orEmpty()
            val contentLength = lines
                .firstOrNull { it.startsWith("Content-Length:", ignoreCase = true) }
                ?.substringAfter(":")
                ?.trim()
                ?.toIntOrNull()
                ?: 0
            val bodyBuf = ByteArray(contentLength)
            var offset = 0
            while (offset < contentLength) {
                val read = input.read(bodyBuf, offset, contentLength - offset)
                if (read == -1) break
                offset += read
            }
            return requestLine to String(bodyBuf, 0, offset, StandardCharsets.UTF_8)
        }

        private fun endsWithHeaderTerminator(bytes: List<Byte>): Boolean {
            val n = bytes.size
            return n >= TERMINATOR_LEN &&
                bytes[n - TERMINATOR_LEN] == CR &&
                bytes[n - OFFSET_THREE] == LF &&
                bytes[n - OFFSET_TWO] == CR &&
                bytes[n - 1] == LF
        }

        private fun jsonResponse(body: String): String {
            val bytes = body.toByteArray(StandardCharsets.UTF_8)
            return buildString {
                append("HTTP/1.1 200 OK").append(CRLF)
                append("Content-Type: application/json").append(CRLF)
                append("Content-Length: ").append(bytes.size).append(CRLF)
                append("Connection: close").append(CRLF).append(CRLF)
                append(body)
            }
        }

        private fun sseResponse(pageId: String): String {
            val sseBody = buildString {
                append("event: run_started\n")
                append("""data: {"runId":"run_e2e18"}""")
                append("\n\n")
                append("event: status\n")
                append("""data: {"message":"Drafting notes..."}""")
                append("\n\n")
                append("event: tool_call\n")
                append(
                    """data: {"schemaVersion":"1.0","toolCallId":"tc_e2e1","tool":"add_text",""" +
                        """"args":{"pageId":"$pageId",""" +
                        """"bounds":{"x":120,"y":120,"w":520,"h":120},"text":"Idea 1",""" +
                        """"style":{"font":"print","size":36,"color":"ink.default"}}}""",
                )
                append("\n\n")
                append("event: tool_call\n")
                append(
                    """data: {"schemaVersion":"1.0","toolCallId":"tc_e2e2","tool":"add_text",""" +
                        """"args":{"pageId":"$pageId",""" +
                        """"bounds":{"x":120,"y":300,"w":520,"h":120},"text":"Idea 2",""" +
                        """"style":{"font":"print","size":36,"color":"ink.default"}}}""",
                )
                append("\n\n")
                append("event: completed\n")
                append("""data: {"runId":"run_e2e18","summary":"Added 2 notes"}""")
                append("\n\n")
            }
            val bytes = sseBody.toByteArray(StandardCharsets.UTF_8)
            return buildString {
                append("HTTP/1.1 200 OK").append(CRLF)
                append("Content-Type: text/event-stream").append(CRLF)
                append("Content-Length: ").append(bytes.size).append(CRLF)
                append("Connection: close").append(CRLF).append(CRLF)
                append(sseBody)
            }
        }

        override fun close() {
            running.set(false)
            try {
                socket.close()
            } catch (_: java.io.IOException) {
                // Server socket already closed during shutdown.
            }
            thread.join(JOIN_TIMEOUT_MS)
        }
    }

    private companion object {
        const val CRLF = "\r\n"
        const val CR: Byte = '\r'.code.toByte()
        const val LF: Byte = '\n'.code.toByte()
        const val TERMINATOR_LEN = 4
        const val OFFSET_THREE = 3
        const val OFFSET_TWO = 2
        const val INITIAL_HEADER_CAPACITY = 512
        const val JOIN_TIMEOUT_MS = 2_000L
        const val PREVIEW_WAIT_MS = 12_000L
        const val MAX_DIAGNOSTIC_TEXTS = 20
        val ACTIVE_PAGE_REGEX = Regex(""""activePageId"\s*:\s*"([^"]+)"""")
        const val ACTION_AUTOPILOT = "Autopilot"
        const val ACTION_OPEN_SETTINGS = "Open Settings"
        const val SETTINGS_TITLE = "Settings"
        const val SETTINGS_BACK_DESC = "Back"
        const val AUTOPILOT_TITLE = "Autopilot"
        const val UNCONFIGURED_TITLE = "AI gateway not configured"
        const val EDIT_TEXT_CLASS = "android.widget.EditText"
        const val TEXT_INPUT_CLASS = "android.widget.AutoCompleteTextView"
        const val ACTION_SAVE_URL = "Save URL"
        const val GATEWAY_SAVED_TEXT = "Gateway URL saved"
        const val ACTION_DRAFT_LESSON = "Draft lesson"
        const val PREVIEW_HEADER_TWO = "Proposed changes (2)"
        const val ACTION_ACCEPT = "Accept & apply"
        const val AI_BADGE_DESC = "Added by AI"
    }
}
