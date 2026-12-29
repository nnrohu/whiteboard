package com.chalkmate.e2e

import android.graphics.Point
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.filters.LargeTest
import androidx.test.uiautomator.By
import androidx.test.uiautomator.UiObject2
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
 * End-to-end Sprint 24 verification (`S24-12`):
 * - Opens `Shapes -> Geometry Box -> Set Square`, selects `30°–60°`, stamps triangle (`6` items),
 *   undoes atomically (`0` items), and closes the overlay.
 * - Draws a stroke, selects with `Lasso`, invokes `Flip horizontally` and `Flip vertically`
 *   (compact `Arrange` menu or wide bar), and undoes cleanly.
 * - Opens `Equation -> Formulas`, searches `"Quadratic formula"`, verifies `Solve with SymPy`
 *   pre-fills with zero `/v1/tools/math/solve` auto-send, then inserts formula (`2` items) and
 *   undoes (`1` item).
 * - Opens `Shapes -> More diagrams…`, filters `Science`, inserts `Bohr atom starter` (`9` items),
 *   and undoes atomically (`1` item).
 */
@LargeTest
@RunWith(AndroidJUnit4::class)
class OfflineV15StemLibraryAndSetSquareE2eTest {
    @Test
    fun setSquareFlipFormulaLibraryAndDiagramsWorkEndToEnd() = runCleanBoardSession {
        verifySetSquareStampUndoAndClose()
        verifyLassoFlipAndUndo()
        ZeroCallMockGatewayServer().use { server ->
            configureLoopbackGateway(port = server.port)
            verifyFormulaLibraryPrefillZeroAutoSendAndInsert(server)
        }
        verifyMoreDiagramsScienceFilterAndUndo()
    }

    private fun BoardE2eDriver.verifySetSquareStampUndoAndClose() {
        clickInsertAction(TOOL_SHAPES)
        val boxOption = waitText(GEOMETRY_BOX_LABEL) ?: scrollDownToText(GEOMETRY_BOX_LABEL)
        assertNotNull("Expected '$GEOMETRY_BOX_LABEL' row in Shapes menu", boxOption)
        boxOption!!.click()

        findTextScrollingHorizontally(TOOL_SET_SQUARE, anchorText = TOOL_RULER).click()
        findTextScrollingHorizontally(PRESET_30_60, anchorText = ACTION_SNAP).click()
        findTextScrollingHorizontally(ACTION_STAMP_TRIANGLE, anchorText = ACTION_SNAP).click()
        waitForPage(pageNumber = 1, pageCount = 1, itemCount = SET_SQUARE_ITEM_COUNT)

        clickAction(BoardLabels.ACTION_UNDO)
        waitForPage(pageNumber = 1, pageCount = 1, itemCount = 0)

        findTextScrollingHorizontally(ACTION_CLOSE, anchorText = ACTION_STAMP_TRIANGLE).click()
        assertTrue(
            "Expected Geometry Box tray closed",
            scope.device.wait(Until.gone(By.text(ACTION_STAMP_TRIANGLE)), UI_WAIT_MS),
        )
    }

    private fun BoardE2eDriver.verifyLassoFlipAndUndo() {
        drawStrokeBetween(
            x1Fraction = 0.25f,
            y1Fraction = 0.35f,
            x2Fraction = 0.75f,
            y2Fraction = 0.65f,
            expectedItemsAfter = 1,
        )
        selectTool(TOOL_LASSO)
        drawLassoAroundCenterStroke()
        assertNotNull("Expected 1 item selected", waitText(ONE_ITEM_SELECTED))

        clickArrangeAction(ACTION_FLIP_HORIZONTAL)
        assertNotNull("Expected selection retained after Flip H", waitText(ONE_ITEM_SELECTED))
        clickArrangeAction(ACTION_FLIP_VERTICAL)
        assertNotNull("Expected selection retained after Flip V", waitText(ONE_ITEM_SELECTED))

        clickAction(BoardLabels.ACTION_UNDO)
        clickAction(BoardLabels.ACTION_UNDO)
        waitForPage(pageNumber = 1, pageCount = 1, itemCount = 1)
        findActionScrollableOrNull(ACTION_CLEAR_SELECTION)?.click()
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
        scope.device.wait(Until.findObject(By.desc(SETTINGS_BACK_DESC)), UI_WAIT_MS)!!.click()
        waitForPage(pageNumber = 1, pageCount = 1, itemCount = 1)
    }

    private fun BoardE2eDriver.verifyFormulaLibraryPrefillZeroAutoSendAndInsert(server: ZeroCallMockGatewayServer) {
        clickInsertAction(ACTION_EQUATION)
        waitText(ACTION_FORMULAS)!!.click()
        assertNotNull("Expected Formula library title", waitText(FORMULA_LIBRARY_TITLE))

        val searchField = findEditText()
        assertNotNull("Expected formula search field", searchField)
        searchField!!.text = QUADRATIC_TITLE
        hideSoftKeyboardIfVisible()

        val solvePrefill = waitText(ACTION_SOLVE_SYMPY) ?: scrollDownToText(ACTION_SOLVE_SYMPY)
        assertNotNull("Expected '$ACTION_SOLVE_SYMPY' on Quadratic formula card", solvePrefill)
        solvePrefill!!.click()

        val prefilledField = findEditText()
        assertTrue(
            "Expected SymPy expression pre-filled in Equation dialog",
            prefilledField?.text?.contains(QUADRATIC_SYMPY) == true,
        )
        assertEquals("Solve pre-fill must never auto-send", 0, server.solveRequestCount.get())

        waitText(ACTION_FORMULAS)!!.click()
        assertNotNull("Expected Formula library title", waitText(FORMULA_LIBRARY_TITLE))
        findEditText()!!.text = QUADRATIC_TITLE
        hideSoftKeyboardIfVisible()
        val insertBtn = waitText(ACTION_INSERT_FORMULA) ?: scrollDownToText(ACTION_INSERT_FORMULA)
        assertNotNull("Expected '$ACTION_INSERT_FORMULA' on card", insertBtn)
        insertBtn!!.click()

        waitForPage(pageNumber = 1, pageCount = 1, itemCount = 2)
        clickAction(BoardLabels.ACTION_UNDO)
        waitForPage(pageNumber = 1, pageCount = 1, itemCount = 1)
    }

    private fun BoardE2eDriver.verifyMoreDiagramsScienceFilterAndUndo() {
        clickInsertAction(TOOL_SHAPES)
        val moreBtn = waitText(MORE_DIAGRAMS_LABEL) ?: scrollDownToText(MORE_DIAGRAMS_LABEL)
        assertNotNull("Expected '$MORE_DIAGRAMS_LABEL' row in Shapes menu", moreBtn)
        moreBtn!!.click()

        assertNotNull("Expected Diagrams dialog title", waitText(DIAGRAMS_DIALOG_TITLE))
        findTextScrollingHorizontally(CATEGORY_SCIENCE, anchorText = CATEGORY_ALL).click()
        val bohrRow = waitText(BOHR_ATOM_LABEL) ?: scrollDownToText(BOHR_ATOM_LABEL)
        assertNotNull("Expected '$BOHR_ATOM_LABEL' under Science", bohrRow)
        bohrRow!!.click()

        waitForPage(pageNumber = 1, pageCount = 1, itemCount = 1 + BOHR_ATOM_ITEM_COUNT)
        clickAction(BoardLabels.ACTION_UNDO)
        waitForPage(pageNumber = 1, pageCount = 1, itemCount = 1)
    }

    private fun BoardE2eDriver.drawLassoAroundCenterStroke() {
        val b = pageBoundsRect()
        val points = listOf(
            Point(b.left + (b.width() * 0.15f).toInt(), b.top + (b.height() * 0.20f).toInt()),
            Point(b.left + (b.width() * 0.85f).toInt(), b.top + (b.height() * 0.20f).toInt()),
            Point(b.left + (b.width() * 0.85f).toInt(), b.top + (b.height() * 0.80f).toInt()),
            Point(b.left + (b.width() * 0.15f).toInt(), b.top + (b.height() * 0.80f).toInt()),
            Point(b.left + (b.width() * 0.15f).toInt(), b.top + (b.height() * 0.20f).toInt()),
        ).toTypedArray()
        assertTrue("Lasso swipe rejected on $b", scope.device.swipe(points, LASSO_STEPS))
    }

    private fun BoardE2eDriver.findTextScrollingHorizontally(targetText: String, anchorText: String): UiObject2 {
        waitText(targetText)?.let { return it }
        var node = waitText(anchorText)
        var row: UiObject2? = null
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
        error("Could not find '$targetText' after horizontal scrolling from '$anchorText'")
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

    private fun BoardE2eDriver.findEditText() =
        scope.device.wait(Until.findObject(By.clazz(EDIT_TEXT_CLASS)), UI_WAIT_MS)
            ?: scope.device.wait(Until.findObject(By.clazz(TEXT_INPUT_CLASS)), UI_WAIT_MS)

    private class ZeroCallMockGatewayServer : AutoCloseable {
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
                val response = if (requestLine.startsWith("POST /v1/tools/math/solve")) {
                    solveRequestCount.incrementAndGet()
                    "HTTP/1.1 500 Unexpected" + CRLF + "Content-Length: 0" + CRLF + "Connection: close" + CRLF + CRLF
                } else {
                    "HTTP/1.1 404 Not Found" + CRLF + "Content-Length: 0" + CRLF + "Connection: close" + CRLF + CRLF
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
                    val n = headerBytes.size
                    done = n >= TERMINATOR_LEN &&
                        headerBytes[n - TERMINATOR_LEN] == CR &&
                        headerBytes[n - OFFSET_THREE] == LF &&
                        headerBytes[n - OFFSET_TWO] == CR &&
                        headerBytes[n - 1] == LF
                }
            }
            return String(headerBytes.toByteArray(), StandardCharsets.UTF_8).substringBefore(CRLF)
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
        const val LASSO_STEPS = 12
        const val SHORT_WAIT_MS = 1_000L
        const val MAX_HORIZONTAL_SCROLLS = 5
        const val SCROLL_STEPS = 12
        const val SCROLL_MARGIN_FRACTION = 0.15f
        const val TOOL_SHAPES = "Shapes"
        const val GEOMETRY_BOX_LABEL = "Geometry Box"
        const val TOOL_RULER = "Ruler"
        const val TOOL_SET_SQUARE = "Set Square"
        const val PRESET_30_60 = "30°–60°"
        const val ACTION_SNAP = "Snap 5°"
        const val ACTION_STAMP_TRIANGLE = "Stamp triangle"
        const val ACTION_CLOSE = "Close"
        const val SET_SQUARE_ITEM_COUNT = 6
        const val TOOL_LASSO = "Lasso"
        const val ONE_ITEM_SELECTED = "1 item selected"
        const val ACTION_FLIP_HORIZONTAL = "Flip horizontally"
        const val ACTION_FLIP_VERTICAL = "Flip vertically"
        const val ACTION_CLEAR_SELECTION = "Clear selection"
        const val ACTION_SAVE_URL = "Save URL"
        const val GATEWAY_SAVED_TEXT = "Gateway URL saved"
        const val SETTINGS_BACK_DESC = "Back"
        const val ACTION_EQUATION = "Equation"
        const val ACTION_FORMULAS = "Formulas"
        const val FORMULA_LIBRARY_TITLE = "Formula library"
        const val QUADRATIC_TITLE = "Quadratic formula"
        const val QUADRATIC_SYMPY = "a*x^2 + b*x + c = 0"
        const val ACTION_SOLVE_SYMPY = "Solve with SymPy"
        const val ACTION_INSERT_FORMULA = "Insert formula"
        const val MORE_DIAGRAMS_LABEL = "More diagrams…"
        const val DIAGRAMS_DIALOG_TITLE = "Classroom diagrams"
        const val CATEGORY_ALL = "All"
        const val CATEGORY_SCIENCE = "Science"
        const val BOHR_ATOM_LABEL = "Bohr atom starter"
        const val BOHR_ATOM_ITEM_COUNT = 8
        const val EDIT_TEXT_CLASS = "android.widget.EditText"
        const val TEXT_INPUT_CLASS = "android.widget.AutoCompleteTextView"
    }
}
