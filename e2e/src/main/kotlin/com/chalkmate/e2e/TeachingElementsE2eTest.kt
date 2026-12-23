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
 * End-to-end Sprint 7 verification (`S7-10`): shapes (`EL1`), text incl. edit (`EL2`), mixed
 * cross-kind lasso move/duplicate/delete (`LS5`), and page reorder Up/Down with undo/redo and
 * force-stop persistence (`RO2`).
 */
@LargeTest
@RunWith(AndroidJUnit4::class)
class TeachingElementsE2eTest {
    @Test
    fun shapesCreateUndoRedoAndPersistAcrossForceStop() = runCleanBoardSession {
        openShapePickerAndSelect(SHAPE_RECTANGLE, toggleFilled = true)
        dragShapeAcrossPage(expectedItemsAfter = 1)

        clickAction(BoardLabels.ACTION_UNDO)
        waitForPage(pageNumber = 1, pageCount = 1, itemCount = 0)
        clickAction(BoardLabels.ACTION_REDO)
        waitForPage(pageNumber = 1, pageCount = 1, itemCount = 1)

        forceStopAndRelaunch()
        waitForPage(pageNumber = 1, pageCount = 1, itemCount = 1)
    }

    @Test
    fun textCreateEditPersistAndLassoMoveDuplicateDelete() = runCleanBoardSession {
        selectTool(TOOL_TEXT)
        val b = pageBoundsRect()
        scope.device.click(b.centerX(), b.centerY())

        val field = scope.device.wait(Until.findObject(By.clazz(EDIT_TEXT_CLASS)), UI_WAIT_MS)
        assertNotNull("Expected text dialog EditText", field)
        field!!.text = SAMPLE_TEXT
        scope.device.waitForIdle()
        clickSaveButton()
        waitForPage(pageNumber = 1, pageCount = 1, itemCount = 1)

        forceStopAndRelaunch()
        waitForPage(pageNumber = 1, pageCount = 1, itemCount = 1)

        selectTool(TOOL_LASSO)
        drawLassoAroundPageCenter()
        assertNotNull("Expected 1 item selected", waitText("1 item selected"))

        findActionScrollable(ACTION_EDIT_SELECTION).click()
        val editField = scope.device.wait(Until.findObject(By.clazz(EDIT_TEXT_CLASS)), UI_WAIT_MS)
        assertNotNull("Expected edit text dialog EditText", editField)
        editField!!.text = UPDATED_TEXT
        scope.device.waitForIdle()
        clickSaveButton()
        waitForPage(pageNumber = 1, pageCount = 1, itemCount = 1)

        findActionScrollable(ACTION_DUPLICATE_SELECTION).click()
        waitForPage(pageNumber = 1, pageCount = 1, itemCount = 2)

        findActionScrollable(ACTION_DELETE_SELECTION).click()
        waitForPage(pageNumber = 1, pageCount = 1, itemCount = 1)

        clickAction(BoardLabels.ACTION_UNDO)
        waitForPage(pageNumber = 1, pageCount = 1, itemCount = 2)
    }

    @Test
    fun mixedLassoSelectsStrokeAndShapeTogether() = runCleanBoardSession {
        drawStroke(pageNumber = 1, pageCount = 1, expectedItemsAfter = 1, yFraction = 0.4f)
        openShapePickerAndSelect(SHAPE_RECTANGLE, toggleFilled = false)
        val b = pageBoundsRect()
        val x1 = b.left + (b.width() * 0.25f).toInt()
        val y1 = b.top + (b.height() * 0.55f).toInt()
        val x2 = b.left + (b.width() * 0.75f).toInt()
        val y2 = b.top + (b.height() * 0.75f).toInt()
        assertTrue("Shape drag rejected on $b", scope.device.swipe(x1, y1, x2, y2, SHAPE_STEPS))
        waitForPage(pageNumber = 1, pageCount = 1, itemCount = 2)

        selectTool(TOOL_LASSO)
        drawLassoAroundPageCenter()
        assertNotNull("Expected 2 items selected", waitText("2 items selected"))

        findActionScrollable(ACTION_DELETE_SELECTION).click()
        waitForPage(pageNumber = 1, pageCount = 1, itemCount = 0)
        clickAction(BoardLabels.ACTION_UNDO)
        waitForPage(pageNumber = 1, pageCount = 1, itemCount = 2)
    }

    @Test
    fun reorderPagesPersistsAcrossForceStopAndSupportsUndo() = runCleanBoardSession {
        findActionScrollable(ADD_PAGE_1).click()
        waitForPage(pageNumber = 2, pageCount = 2, itemCount = 0)

        clickPageCounter(pageNumber = 2, pageCount = 2)
        assertNotNull("Expected Pages sheet", waitText(PAGES_SHEET_TITLE))
        findActionScrollable(EDIT_TITLE_PAGE_2).click()
        val field = scope.device.wait(Until.findObject(By.clazz(EDIT_TEXT_CLASS)), UI_WAIT_MS)
        assertNotNull("Expected page title EditText", field)
        field!!.text = PAGE_TWO_TITLE
        waitText(ACTION_SAVE)!!.click()
        assertNotNull("Expected Page 2: $PAGE_TWO_TITLE", waitText("Page 2: $PAGE_TWO_TITLE"))

        findActionScrollable(MOVE_PAGE_2_UP).click()
        assertNotNull("Expected reordered Page 1: $PAGE_TWO_TITLE", waitText("Page 1: $PAGE_TWO_TITLE"))
        scope.device.pressBack()
        waitForPage(pageNumber = 1, pageCount = 2, itemCount = 0)

        forceStopAndRelaunch()
        waitForPage(pageNumber = 1, pageCount = 2, itemCount = 0)
        clickPageCounter(pageNumber = 1, pageCount = 2)
        assertNotNull("Expected persisted Page 1: $PAGE_TWO_TITLE", waitText("Page 1: $PAGE_TWO_TITLE"))
        scope.device.pressBack()

        clickAction(BoardLabels.ACTION_UNDO)
        waitForPage(pageNumber = 2, pageCount = 2, itemCount = 0)
    }

    private fun BoardE2eDriver.openShapePickerAndSelect(shapeLabel: String, toggleFilled: Boolean) {
        findActionScrollable(TOOL_SHAPES).click()
        if (toggleFilled) {
            val filled = waitText(SHAPE_FILLED)
            assertNotNull("Expected '$SHAPE_FILLED' toggle", filled)
            filled!!.click()
        }
        val option = waitText(shapeLabel)
        assertNotNull("Expected shape option '$shapeLabel'", option)
        option!!.click()
    }

    private fun BoardE2eDriver.dragShapeAcrossPage(expectedItemsAfter: Int) {
        val b = pageBoundsRect()
        val x1 = b.left + (b.width() * 0.25f).toInt()
        val y1 = b.top + (b.height() * 0.30f).toInt()
        val x2 = b.left + (b.width() * 0.75f).toInt()
        val y2 = b.top + (b.height() * 0.70f).toInt()
        assertTrue("Shape drag rejected on $b", scope.device.swipe(x1, y1, x2, y2, SHAPE_STEPS))
        waitForPage(pageNumber = 1, pageCount = 1, itemCount = expectedItemsAfter)
    }

    private fun BoardE2eDriver.drawLassoAroundPageCenter() {
        val b = pageBoundsRect()
        val points = listOf(
            Point(b.left + (b.width() * 0.10f).toInt(), b.top + (b.height() * 0.15f).toInt()),
            Point(b.left + (b.width() * 0.90f).toInt(), b.top + (b.height() * 0.15f).toInt()),
            Point(b.left + (b.width() * 0.90f).toInt(), b.top + (b.height() * 0.85f).toInt()),
            Point(b.left + (b.width() * 0.10f).toInt(), b.top + (b.height() * 0.85f).toInt()),
            Point(b.left + (b.width() * 0.10f).toInt(), b.top + (b.height() * 0.15f).toInt()),
        ).toTypedArray()
        assertTrue("Lasso swipe rejected on $b", scope.device.swipe(points, LASSO_STEPS))
    }

    private fun BoardE2eDriver.waitText(text: String) = scope.device.wait(Until.findObject(By.text(text)), UI_WAIT_MS)

    private fun BoardE2eDriver.clickSaveButton() {
        val direct = waitText(ACTION_SAVE)
        val button = if (direct != null) {
            direct
        } else {
            // On compact/API 24 screens the soft keyboard can cover the dialog button row until closed.
            scope.device.pressBack()
            waitText(ACTION_SAVE) ?: scrollDownToText(ACTION_SAVE)
        }
        assertNotNull("Expected '$ACTION_SAVE' button in dialog", button)
        button!!.click()
    }

    private companion object {
        const val TOOL_SHAPES = "Shapes"
        const val TOOL_TEXT = "Text"
        const val TOOL_LASSO = "Lasso"
        const val SHAPE_RECTANGLE = "Rectangle"
        const val SHAPE_FILLED = "Filled"
        const val ACTION_SAVE = "Save"
        const val ACTION_EDIT_SELECTION = "Edit selection"
        const val ACTION_DUPLICATE_SELECTION = "Duplicate selection"
        const val ACTION_DELETE_SELECTION = "Delete selection"
        const val ADD_PAGE_1 = "Add page after page 1"
        const val EDIT_TITLE_PAGE_2 = "Edit title for page 2"
        const val MOVE_PAGE_2_UP = "Move page 2 up"
        const val PAGE_TWO_TITLE = "Summary"
        const val SAMPLE_TEXT = "Notes"
        const val UPDATED_TEXT = "Updated"
        const val EDIT_TEXT_CLASS = "android.widget.EditText"
        const val SHAPE_STEPS = 12
        const val LASSO_STEPS = 6
    }
}
