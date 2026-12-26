package com.chalkmate.e2e

import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.filters.LargeTest
import androidx.test.uiautomator.By
import androidx.test.uiautomator.Until
import com.chalkmate.e2e.OfflineV11AutopilotMultiPageE2eTest.MultiPageMockGatewayServer
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith

/**
 * End-to-end Sprint 20 verification (`S20-07`):
 * - Verifies quick-starter chip **`Math example`** pre-fills the prompt without sending a request.
 * - Verifies **`Regenerate`** re-runs generation cleanly against the loopback mock gateway.
 * - Verifies **`Accept & apply`** jumps directly to the first newly created page (`Page 2 of 2`).
 */
@LargeTest
@RunWith(AndroidJUnit4::class)
class OfflineV12AutopilotPolishE2eTest {
    @Test
    fun starterChipPrefillsWithoutSendingRegeneratesAndJumpsToNewPage() = runCleanBoardSession {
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

            clickTextWhenSettled(STARTER_MATH_LABEL)
            val prefilled = findEditText()?.text.orEmpty()
            assertTrue("Expected starter prompt pre-fill, got '$prefilled'", prefilled.contains("2x + 5 = 17"))
            assertEquals("Starter chip must not auto-send", 0, server.runRequestCount.get())

            clickTextWhenSettled(ACTION_DRAFT_LESSON)
            assertNotNull("Expected initial 4 changes", waitText(HEADER_FOUR, PREVIEW_WAIT_MS))
            assertEquals(1, server.runRequestCount.get())

            clickTextWhenSettled(ACTION_REGENERATE)
            assertTrue(
                "Expected Regenerate to send a second gateway run",
                waitForRunCount(server, expected = 2),
            )
            assertNotNull("Expected regenerated 4 changes", waitText(HEADER_FOUR, PREVIEW_WAIT_MS))

            clickTextWhenSettled(ACTION_ACCEPT)
            waitForPage(pageNumber = 2, pageCount = 2, itemCount = 2)
            assertNotNull("Expected AI badge on newly created page 2", waitDesc(AI_BADGE_DESC))
        }
    }

    private fun BoardE2eDriver.waitForRunCount(server: MultiPageMockGatewayServer, expected: Int): Boolean {
        val deadline = System.currentTimeMillis() + PREVIEW_WAIT_MS
        while (System.currentTimeMillis() < deadline) {
            if (server.runRequestCount.get() >= expected) return true
            scope.device.waitForIdle()
        }
        return false
    }

    private fun BoardE2eDriver.waitText(text: String, timeoutMs: Long = UI_WAIT_MS) =
        scope.device.wait(Until.findObject(By.text(text)), timeoutMs)
            ?: if (timeoutMs == PREVIEW_WAIT_MS) scrollDownToText(text) else null

    private fun BoardE2eDriver.waitDesc(desc: String) = scope.device.wait(Until.findObject(By.desc(desc)), UI_WAIT_MS)

    private fun BoardE2eDriver.findEditText() =
        scope.device.wait(Until.findObject(By.clazz(EDIT_TEXT_CLASS)), UI_WAIT_MS)
            ?: scope.device.wait(Until.findObject(By.clazz(TEXT_INPUT_CLASS)), UI_WAIT_MS)
            ?: findScrollableMatch { scope.device.findObject(By.clazz(EDIT_TEXT_CLASS)) }

    private companion object {
        const val PREVIEW_WAIT_MS = 12_000L
        const val ACTION_AUTOPILOT = "Autopilot"
        const val ACTION_OPEN_SETTINGS = "Open Settings"
        const val SETTINGS_TITLE = "Settings"
        const val SETTINGS_BACK_DESC = "Back"
        const val AUTOPILOT_TITLE = "Autopilot"
        const val EDIT_TEXT_CLASS = "android.widget.EditText"
        const val TEXT_INPUT_CLASS = "android.widget.AutoCompleteTextView"
        const val ACTION_SAVE_URL = "Save URL"
        const val GATEWAY_SAVED_TEXT = "Gateway URL saved"
        const val STARTER_MATH_LABEL = "Math example"
        const val ACTION_DRAFT_LESSON = "Draft lesson"
        const val ACTION_REGENERATE = "Regenerate"
        const val HEADER_FOUR = "Proposed changes (4)"
        const val ACTION_ACCEPT = "Accept & apply"
        const val AI_BADGE_DESC = "Added by AI"
    }
}
