package com.chalkmate.baselineprofile

import android.view.accessibility.AccessibilityNodeInfo
import androidx.benchmark.macro.junit4.BaselineProfileRule
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.filters.LargeTest
import androidx.test.uiautomator.By
import androidx.test.uiautomator.Until
import androidx.test.uiautomator.children
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

/**
 * Generates Baseline Profiles and Startup Profiles covering Chalkmate's Sprint 3 critical user
 * journeys (`S3-15`, `F4`):
 * - cold start to the board screen (included in Startup Profile)
 * - cold start to the home screen
 * - opening a board from home
 * - drawing and erasing a stroke
 * - adding and switching pages
 *
 * Uses UI flows only (no `BenchmarkSeedProvider`, which is absent from `nonMinifiedRelease`).
 */
@LargeTest
@RunWith(AndroidJUnit4::class)
class BaselineProfileGenerator {
    @get:Rule
    val rule = BaselineProfileRule()

    @Test
    fun generateStartupProfile() = rule.collect(
        packageName = TARGET_PACKAGE,
        includeInStartupProfile = true,
    ) {
        pressHome()
        startActivityAndWait()
        waitForBoardOrHome()
    }

    @Test
    fun generateCriticalUserJourneys() = rule.collect(
        packageName = TARGET_PACKAGE,
        includeInStartupProfile = false,
    ) {
        pressHome()
        startActivityAndWait()
        ensureOnBoard()
        drawAndEraseStroke()
        addAndSwitchPages()
        navigateHomeAndOpenFirstBoard()
    }

    private fun androidx.benchmark.macro.MacrobenchmarkScope.waitForBoardOrHome() {
        device.wait(
            Until.hasObject(By.desc(LABEL_ALL_BOARDS)),
            UI_TIMEOUT_MS,
        ) || device.wait(
            Until.hasObject(By.text(LABEL_BOARDS_TITLE)),
            UI_TIMEOUT_MS,
        )
    }

    private fun androidx.benchmark.macro.MacrobenchmarkScope.ensureOnBoard() {
        if (device.wait(Until.hasObject(By.desc(LABEL_ALL_BOARDS)), SHORT_TIMEOUT_MS)) return
        val newBoardButton = device.wait(Until.findObject(By.text(LABEL_NEW_BOARD)), UI_TIMEOUT_MS)
        if (newBoardButton != null) {
            newBoardButton.click()
            device.wait(Until.hasObject(By.desc(LABEL_ALL_BOARDS)), UI_TIMEOUT_MS)
        }
    }

    private fun androidx.benchmark.macro.MacrobenchmarkScope.drawAndEraseStroke() {
        val pageNode = onElementOrNull(timeoutMs = UI_TIMEOUT_MS) { isPageArea() } ?: return
        val bounds = pageNode.visibleBounds
        val y = bounds.top + (bounds.height() * STROKE_Y_FRACTION).toInt()
        val xStart = bounds.left + (bounds.width() * STROKE_START_X).toInt()
        val xEnd = bounds.left + (bounds.width() * STROKE_END_X).toInt()
        device.swipe(xStart, y, xEnd, y, STROKE_STEPS)
        device.waitForIdle()

        selectTool(LABEL_ERASER)
        device.swipe(
            bounds.left + (bounds.width() * ERASE_START_X).toInt(),
            y,
            bounds.left + (bounds.width() * ERASE_END_X).toInt(),
            y,
            ERASE_STEPS,
        )
        device.waitForIdle()
        selectTool(LABEL_PEN)
    }

    private fun androidx.benchmark.macro.MacrobenchmarkScope.addAndSwitchPages() {
        device.findObject(By.descStartsWith(ADD_PAGE_PREFIX))?.click()
        device.wait(Until.hasObject(By.desc(LABEL_PREVIOUS_PAGE).enabled(true)), UI_TIMEOUT_MS)
        device.findObject(By.desc(LABEL_PREVIOUS_PAGE))?.click()
        device.wait(Until.hasObject(By.desc(LABEL_NEXT_PAGE).enabled(true)), UI_TIMEOUT_MS)
        device.findObject(By.desc(LABEL_NEXT_PAGE))?.click()
        device.waitForIdle()
    }

    private fun androidx.benchmark.macro.MacrobenchmarkScope.navigateHomeAndOpenFirstBoard() {
        device.findObject(By.desc(LABEL_ALL_BOARDS))?.click()
        device.wait(Until.hasObject(By.text(LABEL_BOARDS_TITLE)), UI_TIMEOUT_MS)
        device.waitForIdle()

        // Cold start directly to Home now that startOnHome is persisted.
        killProcess()
        startActivityAndWait()
        device.wait(Until.hasObject(By.text(LABEL_BOARDS_TITLE)), UI_TIMEOUT_MS)
        device.waitForIdle()

        // Reopen the first board from Home.
        device.findObject(By.descContains(EDITED_SPOKEN_TOKEN))?.click()
        device.wait(Until.hasObject(By.desc(LABEL_ALL_BOARDS)), UI_TIMEOUT_MS)
        device.waitForIdle()
    }

    private fun androidx.benchmark.macro.MacrobenchmarkScope.selectTool(label: String) {
        val node = onElementOrNull(timeoutMs = UI_TIMEOUT_MS) {
            isCheckable && listOf(this).plus(children()).any { it.contentDescription?.toString() == label }
        }
        if (node != null && !node.isChecked) {
            node.click()
            device.waitForIdle()
        }
    }

    private fun AccessibilityNodeInfo.isPageArea(): Boolean =
        contentDescription?.toString()?.let { it.startsWith("Page ") && it.contains(" item") } == true

    private companion object {
        const val TARGET_PACKAGE = "com.advik.whiteboard"
        const val LABEL_ALL_BOARDS = "All boards"
        const val LABEL_BOARDS_TITLE = "Boards"
        const val LABEL_NEW_BOARD = "New board"
        const val LABEL_PEN = "Pen"
        const val LABEL_ERASER = "Eraser"
        const val LABEL_PREVIOUS_PAGE = "Previous page"
        const val LABEL_NEXT_PAGE = "Next page"
        const val ADD_PAGE_PREFIX = "Add page after page "
        const val EDITED_SPOKEN_TOKEN = ", edited "
        const val UI_TIMEOUT_MS = 10_000L
        const val SHORT_TIMEOUT_MS = 3_000L
        const val STROKE_Y_FRACTION = 0.5f
        const val STROKE_START_X = 0.25f
        const val STROKE_END_X = 0.75f
        const val ERASE_START_X = 0.15f
        const val ERASE_END_X = 0.85f
        const val STROKE_STEPS = 16
        const val ERASE_STEPS = 24
    }
}
