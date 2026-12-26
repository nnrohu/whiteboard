package com.chalkmate.e2e

import android.os.Build
import android.view.KeyEvent
import android.view.accessibility.AccessibilityNodeInfo
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.filters.LargeTest
import androidx.test.uiautomator.By
import androidx.test.uiautomator.Until
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith

/**
 * End-to-end Sprint 16 verification (`S16-07`, `PG2`, `PR4`, `ST4`):
 * - `PG2`: Present `"Pages"` opens cleanly with cached `16:9` thumbnails / placeholders and jumps
 *   directly to page 1.
 * - `PR4`: Hardware/clicker keys (`Escape` dismisses `"Pages"` without exiting, `PageDown`/`PageUp`
 *   step slides, `L` toggles laser pointer, `Escape` exits Present).
 * - `ST4`: Settings shows real version label, reports non-zero preview cache after drawing, clears
 *   only preview cache to `0 B` with polite `"Preview cache cleared"`, and preserves board strokes.
 */
@LargeTest
@RunWith(AndroidJUnit4::class)
class OfflineV8E2eTest {
    @Test
    fun presentPagesThumbnailsAndClickerKeysWorkCleanly() = runCleanBoardSession {
        drawStroke(pageNumber = 1, pageCount = 1, expectedItemsAfter = 1, yFraction = STROKE_Y_FRACTION)
        findActionScrollable(ADD_PAGE_1).click()
        waitForPage(pageNumber = 2, pageCount = 2, itemCount = 0)

        findActionScrollable(ACTION_PRESENT).click()
        assertNotNull("Expected 'Page 2 of 2' in Present mode", waitV8Text(PAGE_2_OF_2))

        clickPageCounter(pageNumber = 2, pageCount = 2)
        assertNotNull("Expected Present 'Pages' sheet", waitV8Text(PAGES_SHEET_TITLE))
        assertNotNull("Expected 'Page 1' row", waitV8Text(PAGE_1_LABEL))
        assertNotNull("Expected 'Page 2' row", waitV8Text(PAGE_2_LABEL))

        // Escape dismisses open Pages sheet without exiting Present mode.
        scope.device.pressKeyCode(KeyEvent.KEYCODE_ESCAPE)
        assertTrue(
            "Expected 'Pages' sheet dismissed by Escape",
            scope.device.wait(Until.gone(By.text(PAGES_SHEET_TITLE)), UI_WAIT_MS),
        )
        assertNotNull("Expected still on slide 2 after dismissing sheet", waitV8Text(PAGE_2_OF_2))

        clickPageCounter(pageNumber = 2, pageCount = 2)
        waitV8Text(PAGE_1_LABEL)!!.click()
        assertNotNull("Expected slide 1 after jumping from Pages sheet", waitV8Text(PAGE_1_OF_2))

        scope.device.pressKeyCode(KeyEvent.KEYCODE_PAGE_DOWN)
        assertNotNull("Expected PageDown -> slide 2", waitV8Text(PAGE_2_OF_2))
        scope.device.pressKeyCode(KeyEvent.KEYCODE_PAGE_UP)
        assertNotNull("Expected PageUp -> slide 1", waitV8Text(PAGE_1_OF_2))

        scope.device.pressKeyCode(KeyEvent.KEYCODE_L)
        assertTrue("Expected 'L' to enable laser pointer", waitForLaserState(expectedOn = true))
        scope.device.pressKeyCode(KeyEvent.KEYCODE_L)
        assertTrue("Expected second 'L' to disable laser pointer", waitForLaserState(expectedOn = false))

        scope.device.pressKeyCode(KeyEvent.KEYCODE_ESCAPE)
        // Present is read-only and was launched from page 2, so exiting returns to page 2.
        waitForPage(pageNumber = 2, pageCount = 2, itemCount = 0)
    }

    @Test
    fun settingsShowsVersionAndClearsPreviewCacheWithoutLosingBoards() = runCleanBoardSession {
        drawStroke(pageNumber = 1, pageCount = 1, expectedItemsAfter = 1, yFraction = STROKE_Y_FRACTION)
        findActionScrollable(ADD_PAGE_1).click()
        waitForPage(pageNumber = 2, pageCount = 2, itemCount = 0)
        // Switching back ensures dry_pages/ has flushed the page 1 PNG before Settings reads cache size once.
        findActionScrollable(BoardLabels.PAGE_PREVIOUS).click()
        waitForPage(pageNumber = 1, pageCount = 2, itemCount = 1)
        android.os.SystemClock.sleep(CACHE_SETTLE_MS)

        findActionScrollable(ACTION_SETTINGS).click()
        assertNotNull("Expected Settings screen", waitV8Text(SETTINGS_TITLE))

        val clearBtn = scrollDownToText(ACTION_CLEAR_CACHE)
        assertNotNull("Expected '$ACTION_CLEAR_CACHE' button", clearBtn)
        assertTrue(
            "Expected '$ACTION_CLEAR_CACHE' enabled after drawing a cached page",
            waitForButtonEnabled(ACTION_CLEAR_CACHE, expectedEnabled = true),
        )
        clickTextWhenSettled(ACTION_CLEAR_CACHE)

        assertNotNull(
            "Expected '$CACHE_CLEARED_MSG'",
            waitV8Text(CACHE_CLEARED_MSG) ?: scrollDownToText(CACHE_CLEARED_MSG),
        )
        assertNotNull("Expected '$ZERO_BYTES' after clearing preview cache", scrollDownToText(ZERO_BYTES))
        assertFalse(
            "Expected '$ACTION_CLEAR_CACHE' disabled at 0 B",
            waitForButtonEnabled(ACTION_CLEAR_CACHE, expectedEnabled = true, timeoutMs = DISABLED_CHECK_MS),
        )

        val versionLabel = scrollDownToTextContaining(VERSION_PREFIX)
        assertNotNull("Expected app version row starting with '$VERSION_PREFIX'", versionLabel)

        findActionScrollable(ACTION_BACK).click()
        waitForPage(pageNumber = 1, pageCount = 2, itemCount = 1)
    }

    private fun BoardE2eDriver.scrollDownToTextContaining(substring: String) =
        scope.device.wait(Until.findObject(By.textContains(substring)), UI_WAIT_MS)
            ?: findScrollableMatch { scope.device.findObject(By.textContains(substring)) }

    private fun BoardE2eDriver.waitForButtonEnabled(
        label: String,
        expectedEnabled: Boolean,
        timeoutMs: Long = UI_WAIT_MS,
    ): Boolean {
        val deadline = System.currentTimeMillis() + timeoutMs
        while (System.currentTimeMillis() < deadline) {
            val node = scope.device.findObject(By.text(label))
            val button = if (node != null) {
                if (node.isClickable) node else node.parent
            } else {
                null
            }
            if (button != null && button.isEnabled == expectedEnabled) return true
            scope.device.waitForIdle()
        }
        return false
    }

    private fun BoardE2eDriver.waitForLaserState(expectedOn: Boolean): Boolean {
        val deadline = System.currentTimeMillis() + UI_WAIT_MS
        while (System.currentTimeMillis() < deadline) {
            val matched = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
                val expected = if (expectedOn) LASER_ON else LASER_OFF
                readNodeState(scope.uiAutomation.rootInActiveWindow, ACTION_LASER) == expected
            } else {
                findActionScrollable(ACTION_LASER).isChecked == expectedOn
            }
            if (matched) return true
            scope.device.waitForIdle()
        }
        return false
    }

    private fun readNodeState(node: AccessibilityNodeInfo?, target: String): String? {
        var result: String? = null
        if (node != null) {
            val isTarget = node.matchesActionDesc(target) && node.isClickable
            result = if (isTarget && Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
                node.stateDescription?.toString()
            } else {
                (0 until node.childCount).firstNotNullOfOrNull { readNodeState(node.getChild(it), target) }
            }
        }
        return result
    }

    private fun AccessibilityNodeInfo.matchesActionDesc(target: String): Boolean =
        contentDescription?.toString() == target ||
            (0 until childCount).any { getChild(it)?.contentDescription?.toString() == target }

    private fun BoardE2eDriver.waitV8Text(text: String) = scope.device.wait(Until.findObject(By.text(text)), UI_WAIT_MS)

    private companion object {
        const val STROKE_Y_FRACTION = 0.5f
        const val ADD_PAGE_1 = "Add page after page 1"
        const val ACTION_PRESENT = "Present"
        const val ACTION_LASER = "Laser pointer"
        const val LASER_ON = "On"
        const val LASER_OFF = "Off"
        const val PAGE_1_LABEL = "Page 1"
        const val PAGE_2_LABEL = "Page 2"
        const val PAGE_1_OF_2 = "Page 1 of 2"
        const val PAGE_2_OF_2 = "Page 2 of 2"
        const val ACTION_CLEAR_CACHE = "Clear preview cache"
        const val CACHE_CLEARED_MSG = "Preview cache cleared"
        const val ZERO_BYTES = "0 B"
        const val VERSION_PREFIX = "Version "
        const val DISABLED_CHECK_MS = 1_500L
        const val CACHE_SETTLE_MS = 1_500L
    }
}
