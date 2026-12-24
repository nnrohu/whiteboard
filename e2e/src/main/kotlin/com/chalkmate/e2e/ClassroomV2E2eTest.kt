package com.chalkmate.e2e

import android.graphics.Point
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.filters.LargeTest
import androidx.test.uiautomator.By
import androidx.test.uiautomator.Until
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith

/**
 * End-to-end Sprint 10 verification (`S10-07`, `PI1`, `CP1`, `PT1`): cross-page Copy/Paste with
 * undo/redo and force-stop persistence, Pages sheet `Import PDF` action reachability, and
 * Present-mode ephemeral lesson timer modes/start/hide/pause/reset.
 */
@LargeTest
@RunWith(AndroidJUnit4::class)
class ClassroomV2E2eTest {
    @Test
    fun copyAndPasteAcrossPagesSupportsUndoRedoAndForceStop() = runCleanBoardSession {
        drawStroke(pageNumber = 1, pageCount = 1, expectedItemsAfter = 1, yFraction = 0.5f)
        selectTool(TOOL_LASSO)
        drawLassoAroundCenterStroke()
        assertNotNull("Expected 1 item selected", waitV2Text("1 item selected"))

        findActionScrollable(ACTION_COPY_SELECTION).click()
        assertNotNull("Expected copied confirmation", waitV2Text(COPIED_1_ITEM))
        assertNotNull(
            "Expected Paste action in page bar",
            scope.device.wait(Until.findObject(By.desc(ACTION_PASTE)), UI_WAIT_MS),
        )

        findActionScrollable(ADD_PAGE_1).click()
        waitForPage(pageNumber = 2, pageCount = 2, itemCount = 0)

        findActionScrollable(ACTION_PASTE).click()
        waitForPage(pageNumber = 2, pageCount = 2, itemCount = 1)

        clickAction(BoardLabels.ACTION_UNDO)
        waitForPage(pageNumber = 2, pageCount = 2, itemCount = 0)
        clickAction(BoardLabels.ACTION_REDO)
        waitForPage(pageNumber = 2, pageCount = 2, itemCount = 1)

        forceStopAndRelaunch()
        waitForPage(pageNumber = 2, pageCount = 2, itemCount = 1)
        findActionScrollable(BoardLabels.PAGE_PREVIOUS).click()
        waitForPage(pageNumber = 1, pageCount = 2, itemCount = 1)
    }

    @Test
    fun pagesSheetExposesImportPdfAction() = runCleanBoardSession {
        clickPageCounter(pageNumber = 1, pageCount = 1)
        assertNotNull("Expected Pages sheet", waitV2Text(PAGES_SHEET_TITLE))
        val importPdf = scope.device.wait(Until.findObject(By.desc(ACTION_IMPORT_PDF)), UI_WAIT_MS)
        assertNotNull("Expected 'Import PDF' button inside Pages sheet header", importPdf)
        assertTrue("Expected 'Import PDF' button enabled", importPdf!!.isEnabled)
    }

    @Test
    fun presentLessonTimerModesTickHidePauseAndReset() = runCleanBoardSession {
        findActionScrollable(ACTION_PRESENT).click()
        assertNotNull("Expected slide 1 in Present mode", waitV2Text("Page 1 of 1"))

        val timerBtn = scope.device.wait(Until.findObject(By.descStartsWith(TIMER_DESC_PREFIX)), UI_WAIT_MS)
        assertNotNull("Expected Lesson timer button in Present HUD", timerBtn)
        timerBtn!!.click()

        assertNotNull("Expected Stopwatch mode chip", waitV2Text(MODE_STOPWATCH))
        assertNotNull("Expected 5m mode chip", waitV2Text(MODE_5M))
        assertNotNull("Expected 10m mode chip", waitV2Text(MODE_10M))
        assertNotNull("Expected 15m mode chip", waitV2Text(MODE_15M))
        assertNotNull("Expected 30m mode chip", waitV2Text(MODE_30M))

        waitV2Text(MODE_5M)!!.click()
        assertNotNull("Expected 05:00 countdown readout", waitV2Text("05:00"))

        waitV2Text(ACTION_START)!!.click()
        assertTrue(
            "Expected countdown to tick below 05:00",
            scope.device.wait(Until.findObject(By.textStartsWith("04:5")), TIMER_TICK_WAIT_MS) != null,
        )

        waitV2Text(ACTION_HIDE)!!.click()
        assertTrue(
            "Expected mode chips collapsed after Hide",
            scope.device.wait(Until.gone(By.text(MODE_STOPWATCH)), UI_WAIT_MS),
        )
        val collapsedTimer = scope.device.wait(Until.findObject(By.descStartsWith(TIMER_DESC_PREFIX)), UI_WAIT_MS)
        assertNotNull("Expected ticking timer button still visible", collapsedTimer)
        collapsedTimer!!.click()

        waitV2Text(ACTION_PAUSE)!!.click()
        waitV2Text(ACTION_RESET)!!.click()
        assertNotNull("Expected 05:00 after Reset", waitV2Text("05:00"))

        findActionScrollable(ACTION_EXIT_PRESENT).click()
        waitForPage(pageNumber = 1, pageCount = 1, itemCount = 0)
    }

    private fun BoardE2eDriver.waitV2Text(text: String) = scope.device.wait(Until.findObject(By.text(text)), UI_WAIT_MS)

    private fun BoardE2eDriver.drawLassoAroundCenterStroke() {
        val b = pageBoundsRect()
        val points = listOf(
            Point(b.left + (b.width() * 0.15f).toInt(), b.top + (b.height() * 0.25f).toInt()),
            Point(b.left + (b.width() * 0.85f).toInt(), b.top + (b.height() * 0.25f).toInt()),
            Point(b.left + (b.width() * 0.85f).toInt(), b.top + (b.height() * 0.75f).toInt()),
            Point(b.left + (b.width() * 0.15f).toInt(), b.top + (b.height() * 0.75f).toInt()),
            Point(b.left + (b.width() * 0.15f).toInt(), b.top + (b.height() * 0.25f).toInt()),
        ).toTypedArray()
        assertTrue("Lasso swipe rejected on $b", scope.device.swipe(points, LASSO_STEPS))
    }

    private companion object {
        const val TOOL_LASSO = "Lasso"
        const val ACTION_COPY_SELECTION = "Copy selection"
        const val COPIED_1_ITEM = "Copied 1 item"
        const val ACTION_PASTE = "Paste copied items"
        const val ADD_PAGE_1 = "Add page after page 1"
        const val PAGES_SHEET_TITLE = "Pages"
        const val ACTION_IMPORT_PDF = "Import PDF"
        const val ACTION_PRESENT = "Present"
        const val ACTION_EXIT_PRESENT = "Exit present mode"
        const val TIMER_DESC_PREFIX = "Lesson timer,"
        const val MODE_STOPWATCH = "Stopwatch"
        const val MODE_5M = "5m"
        const val MODE_10M = "10m"
        const val MODE_15M = "15m"
        const val MODE_30M = "30m"
        const val ACTION_START = "Start"
        const val ACTION_PAUSE = "Pause"
        const val ACTION_RESET = "Reset"
        const val ACTION_HIDE = "Hide"
        const val LASSO_STEPS = 6
        const val TIMER_TICK_WAIT_MS = 5_000L
    }
}
