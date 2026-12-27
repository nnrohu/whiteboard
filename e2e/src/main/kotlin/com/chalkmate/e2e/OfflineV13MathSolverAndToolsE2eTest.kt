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
import java.util.concurrent.atomic.AtomicInteger

/**
 * End-to-end Sprint 22 verification (`S22-07`, ADR 0020, ADR 0021):
 * - Replaces the built-in beta default in `Settings` with an IPv4 `127.0.0.1` loopback mock
 *   serving `POST /v1/auth/beta-token` and `POST /v1/tools/math/solve`.
 * - Verifies `Equation -> Solve with SymPy` (`2*x + 5 = 17` -> `Result: x = 6`),
 *   `Insert result & steps` inserts 2 items atomically, and a single `Undo` clears both.
 * - Verifies `Shapes -> Coordinate axes` inserts 13 editable diagram elements atomically and a
 *   single `Undo` clears them all.
 * - Verifies `"Pages"` quick-search filters by title, shows the empty state on no match, and
 *   restores all pages on `Clear page search`.
 */
@LargeTest
@RunWith(AndroidJUnit4::class)
class OfflineV13MathSolverAndToolsE2eTest {
    @Test
    fun mathSolverDiagramPresetAndPageSearchWorkEndToEnd() = runCleanBoardSession {
        MathMockGatewayServer().use { server ->
            configureLoopbackGateway(port = server.port)
            verifyEquationSymPySolveAndSingleUndo(server)
            verifyCoordinateAxesPresetAndSingleUndo()
            verifyPagesQuickSearchAndClear()
        }
    }

    private fun BoardE2eDriver.configureLoopbackGateway(port: Int) {
        findActionScrollable(ACTION_SETTINGS).click()
        assertNotNull("Expected Settings title", waitText(SETTINGS_TITLE))
        assertNotNull("Expected Save URL button", scrollDownToText(ACTION_SAVE_URL))
        val urlField = findEditText()
        assertNotNull("Expected Gateway URL field", urlField)
        urlField!!.clear()
        urlField.text = "http://127.0.0.1:$port"
        clickTextWhenSettled(ACTION_SAVE_URL)
        assertNotNull(
            "Expected Gateway URL saved feedback",
            waitText(GATEWAY_SAVED_TEXT) ?: scrollDownToText(GATEWAY_SAVED_TEXT),
        )
        waitDesc(SETTINGS_BACK_DESC)!!.click()
        waitForPage(pageNumber = 1, pageCount = 1, itemCount = 0)
    }

    private fun BoardE2eDriver.verifyEquationSymPySolveAndSingleUndo(server: MathMockGatewayServer) {
        clickInsertAction(ACTION_EQUATION)
        val latexField = findEditText()
        assertNotNull("Expected Equation LaTeX EditText", latexField)
        latexField!!.text = SAMPLE_EQUATION
        hideSoftKeyboardIfVisible()

        clickTextWhenSettled(ACTION_SOLVE_SYMPY)
        assertNotNull(
            "Expected deterministic result preview '$EXPECTED_RESULT_LINE'",
            waitText(EXPECTED_RESULT_LINE, timeoutMs = SOLVER_WAIT_MS)
                ?: scrollDownToText(EXPECTED_RESULT_LINE),
        )
        assertTrue("Mock gateway received solve request", server.solveRequestCount.get() >= 1)

        clickTextWhenSettled(ACTION_INSERT_RESULT)
        waitForPage(pageNumber = 1, pageCount = 1, itemCount = SOLVED_ITEM_COUNT)

        clickAction(BoardLabels.ACTION_UNDO)
        waitForPage(pageNumber = 1, pageCount = 1, itemCount = 0)
    }

    private fun BoardE2eDriver.verifyCoordinateAxesPresetAndSingleUndo() {
        clickInsertAction(TOOL_SHAPES)
        val axesOption = waitText(DIAGRAM_COORDINATE_AXES) ?: scrollDownToText(DIAGRAM_COORDINATE_AXES)
        assertNotNull("Expected '$DIAGRAM_COORDINATE_AXES' preset in Shapes menu", axesOption)
        axesOption!!.click()
        waitForPage(pageNumber = 1, pageCount = 1, itemCount = COORDINATE_AXES_ITEM_COUNT)

        clickAction(BoardLabels.ACTION_UNDO)
        waitForPage(pageNumber = 1, pageCount = 1, itemCount = 0)
    }

    private fun BoardE2eDriver.verifyPagesQuickSearchAndClear() {
        findActionScrollable(ADD_PAGE_1).click()
        waitForPage(pageNumber = 2, pageCount = 2, itemCount = 0)

        clickPageCounter(pageNumber = 2, pageCount = 2)
        assertNotNull("Expected Pages sheet", waitText(PAGES_SHEET_TITLE))

        findActionScrollable(EDIT_TITLE_PAGE_2).click()
        val titleField = findEditText()
        assertNotNull("Expected page title EditText", titleField)
        titleField!!.text = PAGE_TWO_TITLE
        hideSoftKeyboardIfVisible()
        clickTextWhenSettled(ACTION_SAVE)
        assertNotNull("Expected '$PAGE_TWO_ROW'", waitText(PAGE_TWO_ROW))

        val searchTrigger = waitText(SEARCH_PAGES_LABEL)
        assertNotNull("Expected Pages quick-search trigger", searchTrigger)
        searchTrigger!!.click()
        val searchField = findEditText()
        assertNotNull("Expected Pages quick-search field", searchField)
        searchField!!.text = SEARCH_MATCH_QUERY
        assertNotNull("Expected filtered '$PAGE_TWO_ROW'", waitText(PAGE_TWO_ROW))
        assertTrue(
            "Expected non-matching 'Page 1' filtered out",
            scope.device.wait(Until.gone(By.text(PAGE_ONE_ROW)), UI_WAIT_MS),
        )

        searchField.text = SEARCH_MISS_QUERY
        assertNotNull("Expected empty search message", waitText(SEARCH_EMPTY_TEXT))

        val clearBtn = waitDesc(CLEAR_PAGE_SEARCH_DESC)
        assertNotNull("Expected '$CLEAR_PAGE_SEARCH_DESC' icon button", clearBtn)
        clearBtn!!.click()
        assertNotNull("Expected '$PAGE_ONE_ROW' restored after clear", waitText(PAGE_ONE_ROW))
        assertNull("Expected empty state removed after clear", scope.device.findObject(By.text(SEARCH_EMPTY_TEXT)))
        assertEquals(1, scope.device.findObjects(By.text(PAGE_TWO_ROW)).size)

        scope.device.pressBack()
        waitForPage(pageNumber = 2, pageCount = 2, itemCount = 0)
    }

    private fun BoardE2eDriver.hideSoftKeyboardIfVisible() {
        val imeState = shell("dumpsys input_method")
        if (imeState.contains("mInputShown=true")) {
            scope.device.pressBack()
            scope.device.waitForIdle()
        }
    }

    private fun BoardE2eDriver.waitText(text: String, timeoutMs: Long = UI_WAIT_MS) =
        scope.device.wait(Until.findObject(By.text(text)), timeoutMs)

    private fun BoardE2eDriver.waitDesc(desc: String) = scope.device.wait(Until.findObject(By.desc(desc)), UI_WAIT_MS)

    private fun BoardE2eDriver.findEditText() =
        scope.device.wait(Until.findObject(By.clazz(EDIT_TEXT_CLASS)), UI_WAIT_MS)
            ?: scope.device.wait(Until.findObject(By.clazz(TEXT_INPUT_CLASS)), UI_WAIT_MS)

    private class MathMockGatewayServer : AutoCloseable {
        private val socket = ServerSocket(0, 4, InetAddress.getByName("127.0.0.1"))
        private val running = AtomicBoolean(true)
        val solveRequestCount = AtomicInteger(0)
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
                val requestLine = readRequestLine(BufferedInputStream(conn.getInputStream()))
                val response = when {
                    requestLine.startsWith("POST /v1/auth/beta-token") -> jsonResponse(
                        """{"token":"jwt_e2e_v13","tokenType":"bearer","expiresInSeconds":900}""",
                    )

                    requestLine.startsWith("POST /v1/tools/math/solve") -> {
                        solveRequestCount.incrementAndGet()
                        jsonResponse(
                            """{"operation":"solve","variable":"x","result":"x = 6",""" +
                                """"latex":"x = 6",""" +
                                """"steps":["Subtract 5 from both sides","Divide both sides by 2"]}""",
                        )
                    }

                    else ->
                        "HTTP/1.1 404 Not Found" + CRLF + "Content-Length: 0" + CRLF +
                            "Connection: close" + CRLF + CRLF
                }
                conn.getOutputStream().write(response.toByteArray(StandardCharsets.UTF_8))
                conn.getOutputStream().flush()
            }
        }

        private fun readRequestLine(input: BufferedInputStream): String {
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
            val headers = String(headerBytes.toByteArray(), StandardCharsets.UTF_8).split(CRLF)
            val contentLength = headers
                .firstOrNull { it.startsWith("Content-Length:", ignoreCase = true) }
                ?.substringAfter(":")
                ?.trim()
                ?.toIntOrNull()
                ?: 0
            val drain = ByteArray(contentLength)
            var offset = 0
            while (offset < contentLength) {
                val read = input.read(drain, offset, contentLength - offset)
                if (read == -1) break
                offset += read
            }
            return headers.firstOrNull().orEmpty()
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
        const val SOLVER_WAIT_MS = 10_000L
        const val ACTION_SAVE_URL = "Save URL"
        const val GATEWAY_SAVED_TEXT = "Gateway URL saved"
        const val SETTINGS_BACK_DESC = "Back"
        const val ACTION_EQUATION = "Equation"
        const val SAMPLE_EQUATION = "2*x + 5 = 17"
        const val ACTION_SOLVE_SYMPY = "Solve with SymPy"
        const val EXPECTED_RESULT_LINE = "Result: x = 6"
        const val ACTION_INSERT_RESULT = "Insert result & steps"
        const val SOLVED_ITEM_COUNT = 2
        const val TOOL_SHAPES = "Shapes"
        const val DIAGRAM_COORDINATE_AXES = "Coordinate axes"
        const val COORDINATE_AXES_ITEM_COUNT = 13
        const val ADD_PAGE_1 = "Add page after page 1"
        const val EDIT_TITLE_PAGE_2 = "Edit title for page 2"
        const val PAGE_TWO_TITLE = "Fractions"
        const val ACTION_SAVE = "Save"
        const val PAGE_ONE_ROW = "Page 1"
        const val PAGE_TWO_ROW = "Page 2: Fractions"
        const val SEARCH_PAGES_LABEL = "Search pages"
        const val SEARCH_MATCH_QUERY = "Frac"
        const val SEARCH_MISS_QUERY = "no_such_topic"
        const val SEARCH_EMPTY_TEXT = "No pages match \"no_such_topic\""
        const val CLEAR_PAGE_SEARCH_DESC = "Clear page search"
        const val EDIT_TEXT_CLASS = "android.widget.EditText"
        const val TEXT_INPUT_CLASS = "android.widget.AutoCompleteTextView"
    }
}
