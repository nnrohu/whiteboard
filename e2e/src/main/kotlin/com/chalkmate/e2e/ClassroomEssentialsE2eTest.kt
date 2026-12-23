package com.chalkmate.e2e

import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.filters.LargeTest
import androidx.test.uiautomator.By
import androidx.test.uiautomator.Until
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith

/**
 * End-to-end Sprint 5 verification (`S5-11`): page backgrounds (`1.3`, undo/redo, force-stop),
 * direct page jump sheet, Settings persistence across force-stop, and offline Notes PDF share sheet.
 */
@LargeTest
@RunWith(AndroidJUnit4::class)
class ClassroomEssentialsE2eTest {
    @Test
    fun pageBackgroundPersistsUndoRedoAndForceStop() = runCleanBoardSession {
        assertBackgroundState(BG_PLAIN)
        selectPageBackground(BG_RULED)
        assertBackgroundState(BG_RULED)

        clickAction(BoardLabels.ACTION_UNDO)
        assertBackgroundState(BG_PLAIN)
        clickAction(BoardLabels.ACTION_REDO)
        assertBackgroundState(BG_RULED)

        forceStopAndRelaunch()
        waitForPage(pageNumber = 1, pageCount = 1, itemCount = 0)
        assertBackgroundState(BG_RULED)
    }

    @Test
    fun pageJumpSheetSwitchesDirectlyToSelectedPage() = runCleanBoardSession {
        findActionScrollable("Add page after page 1").click()
        waitForPage(pageNumber = 2, pageCount = 2, itemCount = 0)
        findActionScrollable("Add page after page 2").click()
        waitForPage(pageNumber = 3, pageCount = 3, itemCount = 0)

        clickPageCounter(pageNumber = 3, pageCount = 3)
        val sheetTitle = scope.device.wait(Until.findObject(By.text(PAGES_SHEET_TITLE)), UI_WAIT_MS)
        assertNotNull("Expected '$PAGES_SHEET_TITLE' sheet title", sheetTitle)
        val page1Row = scope.device.wait(Until.findObject(By.text("Page 1")), UI_WAIT_MS)
        assertNotNull("Expected 'Page 1' row in page-jump sheet", page1Row)
        page1Row.click()

        waitForPage(pageNumber = 1, pageCount = 3, itemCount = 0)
    }

    @Test
    fun settingsPersistThemeAndDefaultBackgroundAcrossForceStop() = runCleanBoardSession {
        findActionScrollable(ACTION_SETTINGS).click()
        assertNotNull(
            "Expected Settings screen",
            scope.device.wait(Until.findObject(By.text(SETTINGS_TITLE)), UI_WAIT_MS),
        )

        selectSettingsOption(THEME_DARK)
        selectSettingsOption(BG_GRID)

        forceStopAndRelaunch()
        waitForPage(pageNumber = 1, pageCount = 1, itemCount = 0)

        findActionScrollable(ACTION_SETTINGS).click()
        assertNotNull(
            "Expected Settings screen",
            scope.device.wait(Until.findObject(By.text(SETTINGS_TITLE)), UI_WAIT_MS),
        )
        assertSettingsOptionSelected(THEME_DARK)
        assertSettingsOptionSelected(BG_GRID)

        findActionScrollable(ACTION_BACK).click()
        waitForPage(pageNumber = 1, pageCount = 1, itemCount = 0)

        findActionScrollable("Add page after page 1").click()
        waitForPage(pageNumber = 2, pageCount = 2, itemCount = 0)
        assertBackgroundState(BG_GRID)
    }

    @Test
    fun sharePdfOpensSystemShareSheet() = runCleanBoardSession {
        drawStroke(pageNumber = 1, pageCount = 1, expectedItemsAfter = 1, yFraction = 0.5f)
        findActionScrollable(ACTION_SHARE_PDF).click()

        val shareTitle = scope.device.wait(Until.findObject(By.text(ACTION_SHARE_PDF)), UI_WAIT_MS)
        assertNotNull("Expected Share PDF screen", shareTitle)
        assertNotNull(
            "Expected paper summary on Share PDF screen",
            scope.device.wait(Until.findObject(By.text(PAPER_SUMMARY)), UI_WAIT_MS),
        )
        assertNotNull(
            "Expected 1 page label on Share PDF screen",
            scope.device.wait(Until.findObject(By.text("1 page")), UI_WAIT_MS),
        )

        val exportButton = scope.device.wait(Until.findObject(By.text(ACTION_EXPORT_SHARE)), UI_WAIT_MS)
        assertNotNull("Expected '$ACTION_EXPORT_SHARE' button", exportButton)
        exportButton.click()

        val chooserShown = scope.device.wait(
            Until.findObject(By.textContains(CHOOSER_TITLE)),
            SHARE_WAIT_MS,
        ) != null || scope.device.wait(
            Until.findObject(By.pkg(ANDROID_CHOOSER_PKG)),
            SHARE_WAIT_MS,
        ) != null || scope.device.currentPackageName != BoardLabels.TARGET_PACKAGE
        assertTrue(
            "Expected Android share chooser after exporting PDF (current pkg=${scope.device.currentPackageName})",
            chooserShown,
        )
    }
}
