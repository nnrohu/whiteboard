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
 * End-to-end Sprint 23 verification (`S23-08`):
 * - Opens `Shapes -> Geometry Box`, commits `Ruler` (`Draw edge`, 1 item), `Perigon 360°`
 *   (`Stamp angle`, 4 items in 1 group), and `Compass` (`Draw circle`, 1 item), undoing each in
 *   one step, then closes the overlay.
 * - Configures a `127.0.0.1` loopback mock gateway, opens `Equation`, runs `Factor` on
 *   `x^2 - 5*x + 6`, verifies `Use as input` replaces the field, re-solves, and taps
 *   `Ask Autopilot to explain`, asserting `Autopilot` opens pre-filled with zero auto-send.
 */
@LargeTest
@RunWith(AndroidJUnit4::class)
class OfflineV14GeometryToolboxE2eTest {
    @Test
    fun geometryToolboxAndMathSolverV2AutopilotHandoffWorkEndToEnd() = runCleanBoardSession {
        verifyGeometryToolboxSingleUndoAndClose()
        SolverV2MockGatewayServer().use { server ->
            configureLoopbackGateway(port = server.port)
            verifyFactorUseAsInputAndAutopilotHandoff(server)
        }
    }

    private fun BoardE2eDriver.verifyGeometryToolboxSingleUndoAndClose() {
        clickInsertAction(TOOL_SHAPES)
        val boxOption = waitText(GEOMETRY_BOX_LABEL) ?: scrollDownToText(GEOMETRY_BOX_LABEL)
        assertNotNull("Expected '$GEOMETRY_BOX_LABEL' row in Shapes menu", boxOption)
        boxOption!!.click()

        val drawEdge = waitText(ACTION_DRAW_EDGE)
        assertNotNull("Expected '$ACTION_DRAW_EDGE' on Ruler tray", drawEdge)
        drawEdge!!.click()
        waitForPage(pageNumber = 1, pageCount = 1, itemCount = 1)
        clickAction(BoardLabels.ACTION_UNDO)
        waitForPage(pageNumber = 1, pageCount = 1, itemCount = 0)

        findTextScrollingHorizontally(TOOL_PERIGON, anchorText = ACTION_DRAW_EDGE).click()
        val stampAngle = findTextScrollingHorizontally(ACTION_STAMP_ANGLE, anchorText = ACTION_SNAP)
        assertNotNull("Expected '$ACTION_STAMP_ANGLE' on Perigon tray", stampAngle)
        stampAngle.click()
        waitForPage(pageNumber = 1, pageCount = 1, itemCount = ANGLE_STAMP_ITEM_COUNT)
        clickAction(BoardLabels.ACTION_UNDO)
        waitForPage(pageNumber = 1, pageCount = 1, itemCount = 0)

        findTextScrollingHorizontally(TOOL_COMPASS, anchorText = TOOL_PERIGON).click()
        val drawCircle = findTextScrollingHorizontally(ACTION_DRAW_CIRCLE, anchorText = ACTION_SNAP)
        drawCircle.click()
        waitForPage(pageNumber = 1, pageCount = 1, itemCount = 1)
        clickAction(BoardLabels.ACTION_UNDO)
        waitForPage(pageNumber = 1, pageCount = 1, itemCount = 0)

        findTextScrollingHorizontally(ACTION_CLOSE, anchorText = ACTION_DRAW_CIRCLE).click()
        assertTrue(
            "Expected Geometry Box tray closed",
            scope.device.wait(Until.gone(By.text(ACTION_DRAW_CIRCLE)), UI_WAIT_MS),
        )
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

    private fun BoardE2eDriver.verifyFactorUseAsInputAndAutopilotHandoff(server: SolverV2MockGatewayServer) {
        clickInsertAction(ACTION_EQUATION)
        val latexField = findEditText()
        assertNotNull("Expected Equation LaTeX EditText", latexField)
        latexField!!.text = SAMPLE_POLYNOMIAL
        hideSoftKeyboardIfVisible()

        val factorChip = waitText(OP_FACTOR) ?: scrollDownToText(OP_FACTOR)
        assertNotNull("Expected '$OP_FACTOR' chip in Equation solver", factorChip)
        factorChip!!.click()
        clickTextWhenSettled(ACTION_SOLVE_SYMPY)
        assertNotNull(
            "Expected factored result '$EXPECTED_RESULT_LINE'",
            waitText(EXPECTED_RESULT_LINE, timeoutMs = SOLVER_WAIT_MS)
                ?: scrollDownToText(EXPECTED_RESULT_LINE),
        )
        assertEquals(1, server.solveRequestCount.get())

        val useAsInput = waitText(ACTION_USE_AS_INPUT) ?: scrollDownToText(ACTION_USE_AS_INPUT)
        assertNotNull("Expected '$ACTION_USE_AS_INPUT' button", useAsInput)
        useAsInput!!.click()
        assertTrue(
            "Expected stale solver card cleared after Use as input",
            scope.device.wait(Until.gone(By.text(EXPECTED_RESULT_LINE)), UI_WAIT_MS),
        )
        val updatedField = findEditText()
        assertTrue(
            "Expected factored expression placed in LaTeX input",
            updatedField?.text?.contains(EXPECTED_RESULT) == true,
        )

        clickTextWhenSettled(ACTION_SOLVE_SYMPY)
        assertNotNull(
            "Expected second factored result '$EXPECTED_RESULT_LINE'",
            waitText(EXPECTED_RESULT_LINE, timeoutMs = SOLVER_WAIT_MS)
                ?: scrollDownToText(EXPECTED_RESULT_LINE),
        )
        val askAutopilot = waitText(ACTION_ASK_AUTOPILOT) ?: scrollDownToText(ACTION_ASK_AUTOPILOT)
        assertNotNull("Expected '$ACTION_ASK_AUTOPILOT' button", askAutopilot)
        askAutopilot!!.click()

        assertNotNull("Expected Autopilot screen after handoff", waitText(AUTOPILOT_TITLE))
        val promptField = findEditText()
        assertTrue(
            "Expected Autopilot prompt pre-filled with factored result",
            promptField?.text?.contains(EXPECTED_RESULT) == true,
        )
        assertEquals("Autopilot handoff must never auto-send", 0, server.agentRunCount.get())
    }

    private fun BoardE2eDriver.findTextScrollingHorizontally(
        targetText: String,
        anchorText: String,
    ): androidx.test.uiautomator.UiObject2 {
        waitText(targetText)?.let { return it }
        val anchor = waitText(anchorText)
        var node = anchor
        var row: androidx.test.uiautomator.UiObject2? = null
        while (node != null && row == null) {
            if (node.isScrollable) row = node else node = node.parent
        }
        val targetRow = row ?: scope.device.findObject(By.scrollable(true))
        if (targetRow != null) {
            val bounds = targetRow.visibleBounds
            val y = bounds.centerY()
            val startX = (bounds.right - (bounds.width() * SCROLL_MARGIN_FRACTION).toInt()).coerceAtLeast(1)
            val endX = (bounds.left + (bounds.width() * SCROLL_MARGIN_FRACTION).toInt()).coerceAtLeast(1)
            repeat(MAX_HORIZONTAL_SCROLLS) {
                scope.device.swipe(startX, y, endX, y, SCROLL_STEPS)
                waitText(targetText, timeoutMs = SHORT_WAIT_MS)?.let { return it }
            }
        }
        error("Could not find '$targetText' even after horizontal scrolling from '$anchorText'")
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

    private class SolverV2MockGatewayServer : AutoCloseable {
        private val socket = ServerSocket(0, 4, InetAddress.getByName("127.0.0.1"))
        private val running = AtomicBoolean(true)
        val solveRequestCount = AtomicInteger(0)
        val agentRunCount = AtomicInteger(0)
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
                        """{"token":"jwt_e2e_v14","tokenType":"bearer","expiresInSeconds":900}""",
                    )

                    requestLine.startsWith("POST /v1/tools/math/solve") -> {
                        solveRequestCount.incrementAndGet()
                        jsonResponse(
                            """{"operation":"factor","variable":null,"result":"(x - 3)*(x - 2)",""" +
                                """"latex":"\\left(x - 3\\right) \\left(x - 2\\right)",""" +
                                """"steps":["Expression: x^2 - 5*x + 6","Factored: (x - 3)*(x - 2)"]}""",
                        )
                    }

                    requestLine.startsWith("POST /v1/agent/runs") -> {
                        agentRunCount.incrementAndGet()
                        "HTTP/1.1 500 Unexpected" + CRLF + "Content-Length: 0" + CRLF +
                            "Connection: close" + CRLF + CRLF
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
        const val ANGLE_STAMP_ITEM_COUNT = 4
        const val TOOL_SHAPES = "Shapes"
        const val GEOMETRY_BOX_LABEL = "Geometry Box"
        const val TOOL_PERIGON = "Perigon 360°"
        const val TOOL_COMPASS = "Compass"
        const val ACTION_DRAW_EDGE = "Draw edge"
        const val ACTION_STAMP_ANGLE = "Stamp angle"
        const val ACTION_DRAW_CIRCLE = "Draw circle"
        const val ACTION_SNAP = "Snap 5°"
        const val ACTION_CLOSE = "Close"
        const val SHORT_WAIT_MS = 1_000L
        const val MAX_HORIZONTAL_SCROLLS = 4
        const val SCROLL_STEPS = 12
        const val SCROLL_MARGIN_FRACTION = 0.15f
        const val ACTION_SAVE_URL = "Save URL"
        const val GATEWAY_SAVED_TEXT = "Gateway URL saved"
        const val SETTINGS_BACK_DESC = "Back"
        const val ACTION_EQUATION = "Equation"
        const val SAMPLE_POLYNOMIAL = "x^2 - 5*x + 6"
        const val OP_FACTOR = "Factor"
        const val ACTION_SOLVE_SYMPY = "Solve with SymPy"
        const val EXPECTED_RESULT = "(x - 3)*(x - 2)"
        const val EXPECTED_RESULT_LINE = "Result: (x - 3)*(x - 2)"
        const val ACTION_USE_AS_INPUT = "Use as input"
        const val ACTION_ASK_AUTOPILOT = "Ask Autopilot to explain"
        const val AUTOPILOT_TITLE = "Autopilot"
        const val EDIT_TEXT_CLASS = "android.widget.EditText"
        const val TEXT_INPUT_CLASS = "android.widget.AutoCompleteTextView"
    }
}
