package com.chalkmate.e2e

import android.graphics.Point
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.filters.LargeTest
import androidx.test.uiautomator.By
import androidx.test.uiautomator.Direction
import androidx.test.uiautomator.Until
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith

/**
 * End-to-end Sprint 12 verification (`S12-08`, `HR1`, `HR2`):
 * - Settings displays Handwriting recognition language picker (`English` / `Hindi (Devanagari)`),
 *   explicit `~20 MB` offline language pack rows, and ML Kit on-device + diagnostic metrics notice;
 *   selecting `Hindi (Devanagari)` persists across force-stop without auto-downloading.
 * - Board lasso shows `"Convert to text"` on a selected stroke; when the model is not downloaded,
 *   tapping it displays `"Download English model in Settings"` with a `"Settings"` shortcut that
 *   navigates to `feature:settings`.
 */
@LargeTest
@RunWith(AndroidJUnit4::class)
class HandwritingE2eTest {
    @Test
    fun settingsShowsHandwritingLanguagePacksPrivacyNoticeAndPersistsSelection() = runCleanBoardSession {
        openSettingsFromBoard()
        assertNotNull("Expected '$SECTION_TITLE'", scrollSettingsToText(SECTION_TITLE))
        assertNotNull("Expected '$LABEL_DEFAULT_LANG'", scrollSettingsToText(LABEL_DEFAULT_LANG))
        assertNotNull("Expected '$LANG_ENGLISH'", scrollSettingsToText(LANG_ENGLISH))
        val hindiOption = scrollSettingsToSelectable(LANG_HINDI)
        assertNotNull("Expected selectable '$LANG_HINDI'", hindiOption)
        hindiOption!!.click()
        assertTrue(
            "Expected '$LANG_HINDI' selected",
            waitForSelectableChecked(LANG_HINDI),
        )

        assertNotNull("Expected '$LABEL_OFFLINE_PACKS'", scrollSettingsToText(LABEL_OFFLINE_PACKS))
        assertNotNull("Expected '$PACK_ENGLISH'", scrollSettingsToText(PACK_ENGLISH))
        assertNotNull("Expected '$PACK_HINDI'", scrollSettingsToText(PACK_HINDI))
        assertNotNull(
            "Expected ML Kit privacy disclosure",
            scrollSettingsToTextContains(PRIVACY_DISCLOSURE_SNIPPET),
        )

        forceStopAndRelaunch()
        openSettingsFromBoard()
        val persistedHindi = scrollSettingsToSelectable(LANG_HINDI)
        assertNotNull("Expected '$LANG_HINDI' after restart", persistedHindi)
        assertTrue(
            "Expected '$LANG_HINDI' persisted after restart",
            waitForSelectableChecked(LANG_HINDI),
        )
    }

    @Test
    fun boardConvertToTextShowsMissingModelPromptAndOpensSettings() = runCleanBoardSession {
        drawStroke(pageNumber = 1, pageCount = 1, expectedItemsAfter = 1, yFraction = STROKE_Y_FRACTION)
        selectTool(TOOL_LASSO)
        drawLassoAroundCenterStroke()
        assertNotNull(
            "Expected 1 item selected",
            scope.device.wait(Until.findObject(By.text(SELECTED_ONE)), UI_WAIT_MS),
        )

        val convertButton = scope.device.wait(Until.findObject(By.desc(ACTION_CONVERT_TO_TEXT)), UI_WAIT_MS)
        assertNotNull("Expected '$ACTION_CONVERT_TO_TEXT' button in lasso bar", convertButton)
        assertTrue("Expected '$ACTION_CONVERT_TO_TEXT' enabled for stroke selection", convertButton!!.isEnabled)
        convertButton.click()

        assertNotNull(
            "Expected '$PROMPT_DOWNLOAD_ENGLISH'",
            scope.device.wait(Until.findObject(By.text(PROMPT_DOWNLOAD_ENGLISH)), MODEL_STATUS_WAIT_MS),
        )
        val settingsShortcut = scope.device.wait(Until.findObject(By.text(ACTION_SETTINGS)), UI_WAIT_MS)
        assertNotNull("Expected '$ACTION_SETTINGS' action in missing-model prompt", settingsShortcut)
        settingsShortcut!!.click()

        assertNotNull(
            "Expected Settings screen header",
            scope.device.wait(Until.findObject(By.text(ACTION_SETTINGS)), UI_WAIT_MS),
        )
        assertNotNull("Expected '$SECTION_TITLE' in Settings", scrollSettingsToText(SECTION_TITLE))
    }

    private fun BoardE2eDriver.openSettingsFromBoard() {
        findActionScrollable(ACTION_SETTINGS).click()
        assertNotNull(
            "Expected Settings screen title",
            scope.device.wait(Until.findObject(By.text(ACTION_SETTINGS)), UI_WAIT_MS),
        )
    }

    private fun BoardE2eDriver.scrollSettingsToText(text: String) =
        scrollSettingsUntil { scope.device.findObject(By.text(text)) }

    private fun BoardE2eDriver.scrollSettingsToTextContains(snippet: String) =
        scrollSettingsUntil { scope.device.findObject(By.textContains(snippet)) }

    private fun BoardE2eDriver.scrollSettingsToSelectable(label: String) = scrollSettingsUntil {
        scope.device.findObject(By.checkable(true).hasDescendant(By.text(label)))
            ?: scope.device.findObject(By.text(label).clickable(true))
    }

    private fun BoardE2eDriver.scrollSettingsUntil(
        probe: () -> androidx.test.uiautomator.UiObject2?,
    ): androidx.test.uiautomator.UiObject2? {
        var found = probe()
        val scrollable = if (found ==
            null
        ) {
            scope.device.wait(Until.findObject(By.scrollable(true)), UI_WAIT_MS)
        } else {
            null
        }
        if (scrollable != null) {
            val directions = listOf(Direction.DOWN, Direction.UP)
            for (dir in directions) {
                var attempts = 0
                while (found == null && attempts < MAX_SCROLLS) {
                    scrollable.scroll(dir, SCROLL_PERCENT)
                    scope.device.waitForIdle()
                    found = probe()
                    attempts++
                }
            }
        }
        return found
    }

    private fun BoardE2eDriver.waitForSelectableChecked(label: String): Boolean {
        val deadline = android.os.SystemClock.uptimeMillis() + UI_WAIT_MS
        while (android.os.SystemClock.uptimeMillis() < deadline) {
            val node = scope.device.findObject(By.checkable(true).hasDescendant(By.text(label)))
            if (node?.isChecked == true) return true
            android.os.SystemClock.sleep(POLL_MS)
        }
        return false
    }

    private fun BoardE2eDriver.drawLassoAroundCenterStroke() {
        val b = pageBoundsRect()
        val points = listOf(
            Point(b.left + (b.width() * LASSO_LEFT).toInt(), b.top + (b.height() * LASSO_TOP).toInt()),
            Point(b.left + (b.width() * LASSO_RIGHT).toInt(), b.top + (b.height() * LASSO_TOP).toInt()),
            Point(b.left + (b.width() * LASSO_RIGHT).toInt(), b.top + (b.height() * LASSO_BOTTOM).toInt()),
            Point(b.left + (b.width() * LASSO_LEFT).toInt(), b.top + (b.height() * LASSO_BOTTOM).toInt()),
            Point(b.left + (b.width() * LASSO_LEFT).toInt(), b.top + (b.height() * LASSO_TOP).toInt()),
        ).toTypedArray()
        assertTrue("Lasso swipe rejected on $b", scope.device.swipe(points, LASSO_STEPS))
    }

    private companion object {
        const val ACTION_SETTINGS = "Settings"
        const val SECTION_TITLE = "Handwriting recognition"
        const val LABEL_DEFAULT_LANG = "Default language"
        const val LANG_ENGLISH = "English"
        const val LANG_HINDI = "Hindi (Devanagari)"
        const val LABEL_OFFLINE_PACKS = "Offline language packs"
        const val PACK_ENGLISH = "English (~20 MB)"
        const val PACK_HINDI = "Hindi (Devanagari) (~20 MB)"
        const val PRIVACY_DISCLOSURE_SNIPPET = "ML Kit sends SDK diagnostic metrics"
        const val TOOL_LASSO = "Lasso"
        const val SELECTED_ONE = "1 item selected"
        const val ACTION_CONVERT_TO_TEXT = "Convert to text"
        const val PROMPT_DOWNLOAD_ENGLISH = "Download English model in Settings"
        const val STROKE_Y_FRACTION = 0.5f
        const val LASSO_LEFT = 0.15f
        const val LASSO_RIGHT = 0.85f
        const val LASSO_TOP = 0.25f
        const val LASSO_BOTTOM = 0.75f
        const val LASSO_STEPS = 6
        const val MAX_SCROLLS = 5
        const val SCROLL_PERCENT = 0.8f
        const val POLL_MS = 100L
        const val MODEL_STATUS_WAIT_MS = 20_000L
    }
}
