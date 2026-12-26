package com.chalkmate.e2e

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
 * End-to-end Sprint 17 / Sprint 21 verification (`S17-08`, `S21-05`, ADR 0017, ADR 0021):
 * - Confirms fresh installs pre-fill the built-in HTTPS beta gateway URL in `Settings -> Autopilot AI`.
 * - Verifies tapping `Clear` persists across force-stop so `Autopilot` shows the calm offline notice,
 *   privacy disclosure, and disabled `Draft lesson` without crashing or modifying the board.
 * - Verifies returning to the board leaves the page untouched (`Page 1 of 1`, `0 items`).
 * - E2E stays deterministic offline; live `/healthz` + Gemini checks run separately in `S21-06`/`S21-07`.
 */
@LargeTest
@RunWith(AndroidJUnit4::class)
class OfflineV9AutopilotE2eTest {
    @Test
    fun clearDefaultGatewayPersistsShowsOfflineNoticeAndLeavesBoardUntouched() = runCleanBoardSession {
        findActionScrollable(ACTION_SETTINGS).click()
        assertNotNull("Expected Settings title", waitV9Text(SETTINGS_TITLE))
        assertNotNull("Expected Clear button", scrollDownToText(ACTION_CLEAR))

        val urlField = scope.device.wait(Until.findObject(By.clazz(EDIT_TEXT_CLASS)), UI_WAIT_MS)
            ?: findScrollableMatch { scope.device.findObject(By.clazz(EDIT_TEXT_CLASS)) }
        assertNotNull("Expected pre-filled Gateway URL field", urlField)
        assertTrue(
            "Expected built-in HTTPS beta gateway default, got '${urlField!!.text}'",
            urlField.text.orEmpty() == DEFAULT_GATEWAY_URL,
        )

        clickTextWhenSettled(ACTION_CLEAR)
        assertNotNull("Expected cleared status line", waitV9Text(GATEWAY_CLEARED_TEXT))

        forceStopAndRelaunch()
        findActionScrollable(ACTION_AUTOPILOT).click()
        assertNotNull("Expected Autopilot screen title", waitV9Text(AUTOPILOT_TITLE))
        assertNotNull("Expected unconfigured banner title", waitV9Text(UNCONFIGURED_TITLE))
        assertNotNull("Expected Open Settings button", waitV9Text(ACTION_OPEN_SETTINGS))
        assertNotNull("Expected privacy disclosure note", scrollDownToTextContaining(PRIVACY_SNIPPET))

        val draftBtn = scrollDownToText(ACTION_DRAFT_LESSON)
        assertNotNull("Expected '$ACTION_DRAFT_LESSON' button", draftBtn)
        val enabled = if (draftBtn!!.isClickable) draftBtn.isEnabled else draftBtn.parent?.isEnabled == true
        assertFalse("Expected '$ACTION_DRAFT_LESSON' disabled when gateway is cleared", enabled)

        findActionScrollable(ACTION_BACK_TO_BOARD).click()
        waitForPage(pageNumber = 1, pageCount = 1, itemCount = 0)
        assertToolSelected(BoardLabels.TOOL_PEN)
    }

    @Test
    fun autopilotPreservesExistingStrokesAcrossNavigation() = runCleanBoardSession {
        drawStroke(pageNumber = 1, pageCount = 1, expectedItemsAfter = 1, yFraction = STROKE_Y_FRACTION)
        findActionScrollable(ACTION_AUTOPILOT).click()
        assertNotNull("Expected Autopilot screen title", waitV9Text(AUTOPILOT_TITLE))
        scope.device.pressBack()
        waitForPage(pageNumber = 1, pageCount = 1, itemCount = 1)
        assertTrue(
            "Expected Undo still enabled after returning from Autopilot",
            scope.device.wait(Until.findObject(By.desc(BoardLabels.ACTION_UNDO)), UI_WAIT_MS)?.isEnabled == true,
        )
    }

    private fun BoardE2eDriver.waitV9Text(text: String) = scope.device.wait(Until.findObject(By.text(text)), UI_WAIT_MS)

    private companion object {
        const val STROKE_Y_FRACTION = 0.5f
        const val DEFAULT_GATEWAY_URL = "https://3.6.120.164.sslip.io"
        const val EDIT_TEXT_CLASS = "android.widget.EditText"
        const val ACTION_CLEAR = "Clear"
        const val GATEWAY_CLEARED_TEXT = "Gateway URL cleared"
        const val ACTION_OPEN_SETTINGS = "Open Settings"
        const val ACTION_AUTOPILOT = "Autopilot"
        const val ACTION_BACK_TO_BOARD = "Back to board"
        const val AUTOPILOT_TITLE = "Autopilot"
        const val UNCONFIGURED_TITLE = "AI gateway not configured"
        const val PRIVACY_SNIPPET = "Photos and raw image bytes never leave your device."
        const val ACTION_DRAFT_LESSON = "Draft lesson"
    }
}
