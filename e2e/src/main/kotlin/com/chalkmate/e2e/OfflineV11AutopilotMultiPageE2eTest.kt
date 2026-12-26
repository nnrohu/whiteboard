package com.chalkmate.e2e

import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.filters.LargeTest
import androidx.test.uiautomator.By
import androidx.test.uiautomator.Until
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import java.io.BufferedInputStream
import java.net.InetAddress
import java.net.ServerSocket
import java.net.Socket
import java.nio.charset.StandardCharsets
import java.util.concurrent.atomic.AtomicBoolean
import java.util.concurrent.atomic.AtomicInteger

/**
 * End-to-end Sprint 19 verification (`S19-06`, ADR 0019):
 * IPv4 `127.0.0.1` loopback mock gateway streams an `agent-tools` `1.1` multi-page draft
 * (`tmp_page2`), verifies page-grouped preview cards, unchecks one child item, applies only the
 * 3 selected items, confirms both pages and AI badges, and verifies force-stop persistence.
 */
@LargeTest
@RunWith(AndroidJUnit4::class)
class OfflineV11AutopilotMultiPageE2eTest {
    @Test
    fun multiPageV11DraftGroupPreviewExcludeItemAndPersist() = runCleanBoardSession {
        MultiPageMockGatewayServer().use { server ->
            val gatewayUrl = "http://127.0.0.1:${server.port}"
            findActionScrollable(ACTION_AUTOPILOT).click()
            assertNotNull("Expected Open Settings button", waitText(ACTION_OPEN_SETTINGS))
            scope.device.findObject(By.text(ACTION_OPEN_SETTINGS)).click()
            assertNotNull("Expected Settings title", waitText(SETTINGS_TITLE))

            assertNotNull("Expected Save URL button", scrollDownToText(ACTION_SAVE_URL))
            val urlField = findEditText()
            assertNotNull("Expected Gateway URL field", urlField)
            urlField!!.text = gatewayUrl
            clickTextWhenSettled(ACTION_SAVE_URL)
            assertNotNull(
                "Expected Gateway URL saved feedback",
                waitText(GATEWAY_SAVED_TEXT) ?: scrollDownToText(GATEWAY_SAVED_TEXT),
            )

            waitDesc(SETTINGS_BACK_DESC)!!.click()
            assertNotNull("Expected Autopilot screen", waitText(AUTOPILOT_TITLE))

            val promptField = findEditText()
            assertNotNull("Expected prompt field", promptField)
            promptField!!.text = "Create two pages lesson"
            clickTextWhenSettled(ACTION_DRAFT_LESSON)

            assertNotNull(
                "Expected Current page group",
                waitText(GROUP_CURRENT, timeoutMs = PREVIEW_WAIT_MS),
            )
            assertNotNull("Expected New page group", waitText(GROUP_NEW_PAGE) ?: scrollDownToText(GROUP_NEW_PAGE))
            assertNotNull("Expected 4 proposed changes", waitText(HEADER_FOUR) ?: scrollDownToText(HEADER_FOUR))

            clickTextWhenSettled(SKIP_TEXT)
            assertNotNull(
                "Expected 3 of 4 selected header",
                waitText(HEADER_THREE_OF_FOUR) ?: scrollDownToText(HEADER_THREE_OF_FOUR),
            )

            clickTextWhenSettled(ACTION_ACCEPT)
            // S20-05 jumps directly to the first newly created page after Accept & apply.
            waitForPage(pageNumber = 2, pageCount = 2, itemCount = 1)
            assertNotNull("Expected AI badge on page 2", waitDesc(AI_BADGE_DESC))

            findActionScrollable(BoardLabels.PAGE_PREVIOUS).click()
            waitForPage(pageNumber = 1, pageCount = 2, itemCount = 1)
            assertNotNull("Expected AI badge on page 1", waitDesc(AI_BADGE_DESC))

            forceStopAndRelaunch()
            waitForPage(pageNumber = 1, pageCount = 2, itemCount = 1)
            assertEquals(1, scope.device.findObjects(By.desc(AI_BADGE_DESC)).size)
            assertTrue("Mock gateway received run request", server.runRequestCount.get() >= 1)
        }
    }

    private fun BoardE2eDriver.waitText(text: String, timeoutMs: Long = UI_WAIT_MS) =
        scope.device.wait(Until.findObject(By.text(text)), timeoutMs)
            ?: if (timeoutMs == PREVIEW_WAIT_MS) scrollDownToText(text) else null

    private fun BoardE2eDriver.waitDesc(desc: String) = scope.device.wait(Until.findObject(By.desc(desc)), UI_WAIT_MS)

    private fun BoardE2eDriver.findEditText() =
        scope.device.wait(Until.findObject(By.clazz(EDIT_TEXT_CLASS)), UI_WAIT_MS)
            ?: scope.device.wait(Until.findObject(By.clazz(TEXT_INPUT_CLASS)), UI_WAIT_MS)
            ?: findScrollableMatch { scope.device.findObject(By.clazz(EDIT_TEXT_CLASS)) }

    internal class MultiPageMockGatewayServer : AutoCloseable {
        private val socket = ServerSocket(0, 4, InetAddress.getByName("127.0.0.1"))
        private val running = AtomicBoolean(true)
        val runRequestCount = AtomicInteger(0)
        val port: Int get() = socket.localPort

        private val thread = Thread {
            while (running.get()) {
                val client = try {
                    socket.accept()
                } catch (_: java.io.IOException) {
                    break
                }
                Thread {
                    try {
                        handleClient(client)
                    } catch (_: java.io.IOException) {
                        // Client closed early.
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
                val (requestLine, body) = readHttpRequest(BufferedInputStream(conn.getInputStream()))
                val response = when {
                    requestLine.startsWith("POST /v1/auth/beta-token") -> jsonResponse(
                        """{"token":"jwt_e2e_v11","tokenType":"bearer","expiresInSeconds":900}""",
                    )

                    requestLine.startsWith("POST /v1/agent/run") -> {
                        runRequestCount.incrementAndGet()
                        val pageId = ACTIVE_PAGE_REGEX.find(body)?.groupValues?.get(1) ?: "p_fallback"
                        sseResponse(pageId)
                    }

                    else ->
                        "HTTP/1.1 404 Not Found" + CRLF + "Content-Length: 0" + CRLF +
                            "Connection: close" + CRLF + CRLF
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
                    done = endsWithHeaderTerminator(headerBytes)
                }
            }
            val lines = String(headerBytes.toByteArray(), StandardCharsets.UTF_8).split(CRLF)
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
                append("""data: {"runId":"run_e2e19"}""").append("\n\n")
                append("event: tool_call\n")
                append(
                    """data: {"schemaVersion":"1.0","toolCallId":"tc_p1keep","tool":"add_text",""" +
                        """"args":{"pageId":"$pageId",""" +
                        """"bounds":{"x":120,"y":120,"w":520,"h":120},"text":"Keep on page 1",""" +
                        """"style":{"font":"print","size":36,"color":"ink.default"}}}""",
                ).append("\n\n")
                append("event: tool_call\n")
                append(
                    """data: {"schemaVersion":"1.1","toolCallId":"tc_newpg","tool":"create_page",""" +
                        """"args":{"background":"ruled","title":"Practice","tempPageId":"tmp_page2"}}""",
                ).append("\n\n")
                append("event: tool_call\n")
                append(
                    """data: {"schemaVersion":"1.1","toolCallId":"tc_p2keep","tool":"add_text",""" +
                        """"args":{"pageId":"tmp_page2",""" +
                        """"bounds":{"x":120,"y":120,"w":520,"h":120},"text":"Keep on page 2",""" +
                        """"style":{"font":"print","size":36,"color":"ink.default"}}}""",
                ).append("\n\n")
                append("event: tool_call\n")
                append(
                    """data: {"schemaVersion":"1.1","toolCallId":"tc_p2skip","tool":"add_text",""" +
                        """"args":{"pageId":"tmp_page2",""" +
                        """"bounds":{"x":120,"y":280,"w":520,"h":120},"text":"Skip me",""" +
                        """"style":{"font":"print","size":36,"color":"ink.default"}}}""",
                ).append("\n\n")
                append("event: completed\n")
                append("""data: {"runId":"run_e2e19","summary":"Two-page draft ready"}""").append("\n\n")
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
                // Socket already closed.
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
        val ACTIVE_PAGE_REGEX = Regex(""""activePageId"\s*:\s*"([^"]+)"""")
        const val ACTION_AUTOPILOT = "Autopilot"
        const val ACTION_OPEN_SETTINGS = "Open Settings"
        const val SETTINGS_TITLE = "Settings"
        const val SETTINGS_BACK_DESC = "Back"
        const val AUTOPILOT_TITLE = "Autopilot"
        const val EDIT_TEXT_CLASS = "android.widget.EditText"
        const val TEXT_INPUT_CLASS = "android.widget.AutoCompleteTextView"
        const val ACTION_SAVE_URL = "Save URL"
        const val GATEWAY_SAVED_TEXT = "Gateway URL saved"
        const val ACTION_DRAFT_LESSON = "Draft lesson"
        const val GROUP_CURRENT = "Current page"
        const val GROUP_NEW_PAGE = "New page: Practice"
        const val HEADER_FOUR = "Proposed changes (4)"
        const val HEADER_THREE_OF_FOUR = "Proposed changes (3 of 4 selected)"
        const val SKIP_TEXT = "Skip me"
        const val ACTION_ACCEPT = "Accept & apply"
        const val AI_BADGE_DESC = "Added by AI"
    }
}
