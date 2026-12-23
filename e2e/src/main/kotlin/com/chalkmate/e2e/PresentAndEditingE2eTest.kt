package com.chalkmate.e2e

import android.os.Build
import android.view.accessibility.AccessibilityNodeInfo
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.filters.LargeTest
import androidx.test.uiautomator.By
import androidx.test.uiautomator.Until
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith

/**
 * End-to-end Sprint 6 verification (`S6-11`): Present mode navigation + laser pointer + exit,
 * lasso select/duplicate/delete + undo/redo + force-stop, editable/clearable page title persistence,
 * and single-page PNG share sheet.
 */
@LargeTest
@RunWith(AndroidJUnit4::class)
class PresentAndEditingE2eTest {
    @Test
    fun presentModeNavigatesPagesTogglesLaserAndExits() = runCleanBoardSession {
        findActionScrollable(ADD_PAGE_1).click()
        waitForPage(pageNumber = 2, pageCount = 2, itemCount = 0)
        findActionScrollable(ACTION_PRESENT).click()

        assertNotNull("Expected slide 2 in Present mode", waitText("Page 2 of 2"))
        findActionScrollable(BoardLabels.PAGE_PREVIOUS).click()
        assertNotNull("Expected slide 1 in Present mode", waitText("Page 1 of 2"))

        clickPageCounter(pageNumber = 1, pageCount = 2)
        assertNotNull("Expected read-only Pages sheet", waitText(PAGES_SHEET_TITLE))
        val page2Row = waitText("Page 2")
        assertNotNull("Expected 'Page 2' row in Present sheet", page2Row)
        page2Row!!.click()
        assertNotNull("Expected slide 2 after jump", waitText("Page 2 of 2"))

        val laserBtn = findActionScrollable(ACTION_LASER)
        laserBtn.click()
        assertTrue(
            "Expected laser pointer enabled",
            waitForLaserEnabled(ACTION_LASER, LASER_ON),
        )
        val bounds = scope.device.displayWidth to scope.device.displayHeight
        scope.device.swipe(
            bounds.first / LASER_START_DIVISOR,
            bounds.second / LASER_MID_DIVISOR,
            bounds.first * LASER_END_NUMERATOR / LASER_START_DIVISOR,
            bounds.second / LASER_MID_DIVISOR,
            LASER_STEPS,
        )

        findActionScrollable(ACTION_EXIT_PRESENT).click()
        waitForPage(pageNumber = 2, pageCount = 2, itemCount = 0)
    }

    @Test
    fun lassoSelectDuplicateDeleteUndoRedoAndForceStop() = runCleanBoardSession {
        drawStroke(pageNumber = 1, pageCount = 1, expectedItemsAfter = 1, yFraction = 0.5f)
        selectTool(TOOL_LASSO)

        drawLassoAroundCenterStroke()
        assertNotNull("Expected 1 stroke selected", waitText("1 stroke selected"))

        findActionScrollable(ACTION_DUPLICATE_SELECTION).click()
        assertNotNull("Expected 1 duplicated stroke selected", waitText("1 stroke selected"))
        waitForPage(pageNumber = 1, pageCount = 1, itemCount = 2)

        findActionScrollable(ACTION_DELETE_SELECTION).click()
        waitForPage(pageNumber = 1, pageCount = 1, itemCount = 1)

        clickAction(BoardLabels.ACTION_UNDO)
        waitForPage(pageNumber = 1, pageCount = 1, itemCount = 2)
        clickAction(BoardLabels.ACTION_REDO)
        waitForPage(pageNumber = 1, pageCount = 1, itemCount = 1)

        forceStopAndRelaunch()
        waitForPage(pageNumber = 1, pageCount = 1, itemCount = 1)
    }

    @Test
    fun pageTitleEditPersistAndClearAcrossForceStop() = runCleanBoardSession {
        clickPageCounter(pageNumber = 1, pageCount = 1)
        assertNotNull("Expected Pages sheet", waitText(PAGES_SHEET_TITLE))
        findActionScrollable(EDIT_TITLE_PAGE_1).click()

        val field = scope.device.wait(Until.findObject(By.clazz(EDIT_TEXT_CLASS)), UI_WAIT_MS)
        assertNotNull("Expected page title text field", field)
        field!!.text = SAMPLE_PAGE_TITLE
        waitText(ACTION_SAVE_TITLE)!!.click()
        assertNotNull("Expected updated page title row", waitText("Page 1: $SAMPLE_PAGE_TITLE"))

        forceStopAndRelaunch()
        waitForPage(pageNumber = 1, pageCount = 1, itemCount = 0)
        clickPageCounter(pageNumber = 1, pageCount = 1)
        assertNotNull("Expected persisted page title row", waitText("Page 1: $SAMPLE_PAGE_TITLE"))

        findActionScrollable(EDIT_TITLE_PAGE_1).click()
        waitText(ACTION_CLEAR_TITLE)!!.click()
        assertNotNull("Expected untitled Page 1 row", waitText("Page 1"))
    }

    @Test
    fun sharePngOpensSystemShareSheet() = runCleanBoardSession {
        drawStroke(pageNumber = 1, pageCount = 1, expectedItemsAfter = 1, yFraction = 0.5f)
        findActionScrollable(ACTION_SHARE_PDF).click()

        assertNotNull("Expected Share format toggle", waitText(FORMAT_PNG))
        waitText(FORMAT_PNG)!!.click()
        assertNotNull("Expected PNG paper summary", waitText(PNG_SUMMARY))

        val exportPng = waitText(ACTION_EXPORT_PNG)
        assertNotNull("Expected '$ACTION_EXPORT_PNG' button", exportPng)
        exportPng!!.click()

        val chooserShown = scope.device.wait(
            Until.findObject(By.textContains(PNG_CHOOSER_TITLE)),
            SHARE_WAIT_MS,
        ) != null || scope.device.wait(
            Until.findObject(By.pkg(ANDROID_CHOOSER_PKG)),
            SHARE_WAIT_MS,
        ) != null || scope.device.currentPackageName != BoardLabels.TARGET_PACKAGE
        assertTrue(
            "Expected Android share chooser after exporting PNG (current pkg=${scope.device.currentPackageName})",
            chooserShown,
        )
    }

    private fun BoardE2eDriver.waitText(text: String) = scope.device.wait(Until.findObject(By.text(text)), UI_WAIT_MS)

    private fun BoardE2eDriver.drawLassoAroundCenterStroke() {
        val b = pageBoundsRect()
        val points = listOf(
            b.left + (b.width() * 0.15f).toInt() to b.top + (b.height() * 0.25f).toInt(),
            b.left + (b.width() * 0.85f).toInt() to b.top + (b.height() * 0.25f).toInt(),
            b.left + (b.width() * 0.85f).toInt() to b.top + (b.height() * 0.75f).toInt(),
            b.left + (b.width() * 0.15f).toInt() to b.top + (b.height() * 0.75f).toInt(),
            b.left + (b.width() * 0.15f).toInt() to b.top + (b.height() * 0.25f).toInt(),
        )
        val flat = points.map { android.graphics.Point(it.first, it.second) }.toTypedArray()
        assertTrue("Lasso swipe rejected on $b", scope.device.swipe(flat, LASSO_SEGMENT_STEPS))
    }

    private fun BoardE2eDriver.waitForLaserEnabled(label: String, expectedState: String): Boolean {
        val deadline = System.currentTimeMillis() + UI_WAIT_MS
        while (System.currentTimeMillis() < deadline) {
            val matched = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
                readNodeState(scope.uiAutomation.rootInActiveWindow, label) == expectedState
            } else {
                // API 24-29 lack AccessibilityNodeInfo.stateDescription; IconToggleButton exposes isChecked.
                findActionScrollable(label).isChecked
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

    private companion object {
        const val ADD_PAGE_1 = "Add page after page 1"
        const val ACTION_PRESENT = "Present"
        const val ACTION_LASER = "Laser pointer"
        const val LASER_ON = "On"
        const val ACTION_EXIT_PRESENT = "Exit present mode"
        const val TOOL_LASSO = "Lasso"
        const val ACTION_DUPLICATE_SELECTION = "Duplicate selection"
        const val ACTION_DELETE_SELECTION = "Delete selection"
        const val EDIT_TITLE_PAGE_1 = "Edit title for page 1"
        const val ACTION_SAVE_TITLE = "Save"
        const val ACTION_CLEAR_TITLE = "Clear"
        const val SAMPLE_PAGE_TITLE = "Fractions"
        const val EDIT_TEXT_CLASS = "android.widget.EditText"
        const val FORMAT_PNG = "Page image (PNG)"
        const val PNG_SUMMARY = "1600 × 900 · PNG · light paper"
        const val ACTION_EXPORT_PNG = "Export & share PNG"
        const val PNG_CHOOSER_TITLE = "Share page PNG"
        const val LASER_START_DIVISOR = 4
        const val LASER_END_NUMERATOR = 3
        const val LASER_MID_DIVISOR = 2
        const val LASER_STEPS = 12
        const val LASSO_SEGMENT_STEPS = 6
    }
}
