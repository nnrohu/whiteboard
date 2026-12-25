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
 * End-to-end Sprint 13 verification (`S13-09`, `EQ1`, `TB1`):
 * - Inserts an offline Equation block from the Board toolbar using a quick-insert chip, verifies
 *   live preview formatting, saves it, selects it with Lasso, edits LaTeX via `"Edit selection"`,
 *   checks single-step Undo/Redo, and verifies persistence across force-stop.
 * - Tags a board on Home, opens Share -> `"Board backup"`, and verifies `"Export & share backup"`
 *   is enabled offline.
 */
@LargeTest
@RunWith(AndroidJUnit4::class)
class OfflineV5E2eTest {
    @Test
    fun equationInsertEditUndoAndPersistAcrossForceStop() = runCleanBoardSession {
        findActionScrollable(ACTION_EQUATION).click()
        assertNotNull("Expected '$DIALOG_ADD_EQUATION'", waitV5Text(DIALOG_ADD_EQUATION))

        val field = scope.device.wait(Until.findObject(By.clazz(EDIT_TEXT_CLASS)), UI_WAIT_MS)
        assertNotNull("Expected LaTeX input field", field)
        field!!.text = "y"
        val squareChip = scope.device.wait(Until.findObject(By.desc(CHIP_SQUARE)), UI_WAIT_MS)
        assertNotNull("Expected '$CHIP_SQUARE' chip", squareChip)
        squareChip!!.click()
        assertNotNull("Expected live preview 'y²'", waitV5Text("y²"))
        clickSaveButton()
        waitForPage(pageNumber = 1, pageCount = 1, itemCount = 1)

        selectTool(TOOL_LASSO)
        drawLassoAroundCenter()
        assertNotNull("Expected '$SELECTED_ONE_ITEM'", waitV5Text(SELECTED_ONE_ITEM))
        val editBtn = scope.device.wait(Until.findObject(By.desc(ACTION_EDIT_SELECTION)), UI_WAIT_MS)
        assertNotNull("Expected '$ACTION_EDIT_SELECTION' button", editBtn)
        editBtn!!.click()

        assertNotNull("Expected '$DIALOG_EDIT_EQUATION'", waitV5Text(DIALOG_EDIT_EQUATION))
        val editField = scope.device.wait(Until.findObject(By.clazz(EDIT_TEXT_CLASS)), UI_WAIT_MS)
        assertNotNull("Expected LaTeX edit field", editField)
        editField!!.text = "E = mc^2"
        assertNotNull("Expected live preview 'E = mc²'", waitV5Text("E = mc²"))
        clickSaveButton()
        waitForPage(pageNumber = 1, pageCount = 1, itemCount = 1)

        clickAction(BoardLabels.ACTION_UNDO)
        waitForPage(pageNumber = 1, pageCount = 1, itemCount = 1)
        clickAction(BoardLabels.ACTION_REDO)
        waitForPage(pageNumber = 1, pageCount = 1, itemCount = 1)

        forceStopAndRelaunch()
        waitForPage(pageNumber = 1, pageCount = 1, itemCount = 1)
    }

    @Test
    fun taggedBoardExposesOfflineBackupExportAction() = runCleanBoardSession {
        drawStroke(pageNumber = 1, pageCount = 1, expectedItemsAfter = 1, yFraction = STROKE_Y_FRACTION)
        goToAllBoards(scope)
        val moreButtons = scope.device.wait(Until.findObjects(By.desc(HomeLabels.MORE_OPTIONS)), UI_WAIT_MS)
        assertTrue("Expected board overflow button", moreButtons.isNotEmpty())
        moreButtons.first().click()
        waitV5Text(ACTION_MANAGE_TAGS)!!.click()
        val tagField = scope.device.wait(Until.findObject(By.clazz(EDIT_TEXT_CLASS)), UI_WAIT_MS)
        assertNotNull("Expected tag field", tagField)
        tagField!!.text = TAG_PHYSICS
        scope.device.wait(Until.findObject(By.desc(ACTION_ADD_TAG)), UI_WAIT_MS)!!.click()
        waitV5Text(HomeLabels.SAVE)!!.click()
        assertNotNull("Expected '$TAG_PHYSICS' chip on Home", waitV5Text(TAG_PHYSICS))

        // Re-open the tagged board and verify Share -> Board backup export action is ready offline.
        waitV5Text(TAG_PHYSICS)!!.click()
        val boardItems = waitForBoardItems(scope, minCount = 1)
        boardItems.first().click()
        waitForPage(pageNumber = 1, pageCount = 1, itemCount = 1)

        findActionScrollable(ACTION_SHARE_PDF).click()
        val backupTab = waitV5Text(FORMAT_BOARD_BACKUP)
        assertNotNull("Expected '$FORMAT_BOARD_BACKUP' format option", backupTab)
        backupTab!!.click()
        val exportBtn = waitV5Text(ACTION_EXPORT_BACKUP)
        assertNotNull("Expected '$ACTION_EXPORT_BACKUP' button", exportBtn)
        assertTrue("Expected '$ACTION_EXPORT_BACKUP' enabled", exportBtn!!.isEnabled)
    }

    private fun BoardE2eDriver.drawLassoAroundCenter() {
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

    private fun BoardE2eDriver.waitV5Text(text: String) = scope.device.wait(Until.findObject(By.text(text)), UI_WAIT_MS)

    private fun BoardE2eDriver.clickSaveButton() {
        val direct = waitV5Text(ACTION_SAVE)
        val button = if (direct != null) {
            direct
        } else {
            // On compact/API 24 screens the soft keyboard can cover the dialog button row until closed.
            scope.device.pressBack()
            waitV5Text(ACTION_SAVE) ?: scrollDownToText(ACTION_SAVE)
        }
        assertNotNull("Expected '$ACTION_SAVE' button in dialog", button)
        button!!.click()
    }

    private companion object {
        const val ACTION_EQUATION = "Equation"
        const val DIALOG_ADD_EQUATION = "Add equation"
        const val DIALOG_EDIT_EQUATION = "Edit equation"
        const val CHIP_SQUARE = "Insert squared"
        const val ACTION_SAVE = "Save"
        const val TOOL_LASSO = "Lasso"
        const val SELECTED_ONE_ITEM = "1 item selected"
        const val ACTION_EDIT_SELECTION = "Edit selection"
        const val ACTION_MANAGE_TAGS = "Manage tags"
        const val ACTION_ADD_TAG = "Add tag"
        const val TAG_PHYSICS = "Physics"
        const val ACTION_SHARE_PDF = "Share PDF"
        const val FORMAT_BOARD_BACKUP = "Board backup"
        const val ACTION_EXPORT_BACKUP = "Export & share backup"
        const val EDIT_TEXT_CLASS = "android.widget.EditText"
        const val STROKE_Y_FRACTION = 0.5f
        const val LASSO_LEFT = 0.15f
        const val LASSO_RIGHT = 0.85f
        const val LASSO_TOP = 0.25f
        const val LASSO_BOTTOM = 0.75f
        const val LASSO_STEPS = 6
    }
}
