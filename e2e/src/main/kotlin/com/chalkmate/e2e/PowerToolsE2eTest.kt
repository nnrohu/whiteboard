package com.chalkmate.e2e

import android.graphics.Point
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.filters.LargeTest
import androidx.test.uiautomator.By
import androidx.test.uiautomator.Direction
import androidx.test.uiautomator.UiObject2
import androidx.test.uiautomator.Until
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith

/**
 * End-to-end Sprint 8 verification (`S8-11`): duplicate/clear page with confirmation + undo,
 * pen/highlighter thickness presets persistence across force-stop, lasso bring-to-front/send-to-back
 * z-order actions, and Home search/sort/empty-search flows.
 */
@LargeTest
@RunWith(AndroidJUnit4::class)
class PowerToolsE2eTest {
    @Test
    fun duplicateAndClearPageSupportUndoAndForceStop() = runCleanBoardSession {
        drawStroke(pageNumber = 1, pageCount = 1, expectedItemsAfter = 1, yFraction = 0.35f)
        openShapePickerAndSelectRectangle()
        dragRectangleOnPage(yStart = 0.55f, yEnd = 0.78f, expectedPageCount = 1, expectedItemsAfter = 2)

        clickPageCounter(pageNumber = 1, pageCount = 1)
        assertNotNull("Expected Pages sheet", waitPowerText(PAGES_SHEET_TITLE))
        findActionScrollable(DUPLICATE_PAGE_1).click()
        waitForPage(pageNumber = 2, pageCount = 2, itemCount = 2)

        clickPageCounter(pageNumber = 2, pageCount = 2)
        assertNotNull("Expected Pages sheet on page 2", waitPowerText(PAGES_SHEET_TITLE))
        findActionScrollable(CLEAR_PAGE_2).click()
        assertNotNull("Expected clear confirmation dialog", waitPowerText(CLEAR_DIALOG_TITLE))
        waitPowerText(ACTION_CLEAR)!!.click()
        waitForPage(pageNumber = 2, pageCount = 2, itemCount = 0)

        clickAction(BoardLabels.ACTION_UNDO)
        waitForPage(pageNumber = 2, pageCount = 2, itemCount = 2)

        forceStopAndRelaunch()
        waitForPage(pageNumber = 2, pageCount = 2, itemCount = 2)
    }

    @Test
    fun thicknessPresetsPersistIndependentlyAcrossForceStop() = runCleanBoardSession {
        selectTool(BoardLabels.TOOL_PEN)
        selectWidthPreset(WIDTH_PEN_BOLD)
        assertWidthPresetSelected(WIDTH_PEN_BOLD)

        selectTool(BoardLabels.TOOL_HIGHLIGHTER)
        selectWidthPreset(WIDTH_HIGHLIGHTER_WIDE)
        assertWidthPresetSelected(WIDTH_HIGHLIGHTER_WIDE)

        forceStopAndRelaunch()
        waitForPage(pageNumber = 1, pageCount = 1, itemCount = 0)

        selectTool(BoardLabels.TOOL_HIGHLIGHTER)
        assertWidthPresetSelected(WIDTH_HIGHLIGHTER_WIDE)

        selectTool(BoardLabels.TOOL_PEN)
        assertWidthPresetSelected(WIDTH_PEN_BOLD)
    }

    @Test
    fun zOrderBringToFrontAndSendToBackSupportUndo() = runCleanBoardSession {
        drawStroke(pageNumber = 1, pageCount = 1, expectedItemsAfter = 1, yFraction = 0.35f)
        openShapePickerAndSelectRectangle()
        dragRectangleOnPage(yStart = 0.58f, yEnd = 0.80f, expectedPageCount = 1, expectedItemsAfter = 2)

        selectTool(TOOL_LASSO)
        drawLassoAroundUpperStroke()
        assertNotNull("Expected 1 item selected", waitPowerText("1 item selected"))

        findActionScrollable(ACTION_BRING_TO_FRONT).click()
        waitForPage(pageNumber = 1, pageCount = 1, itemCount = 2)
        findActionScrollable(ACTION_SEND_TO_BACK).click()
        waitForPage(pageNumber = 1, pageCount = 1, itemCount = 2)

        clickAction(BoardLabels.ACTION_UNDO)
        waitForPage(pageNumber = 1, pageCount = 1, itemCount = 2)
        clickAction(BoardLabels.ACTION_REDO)
        waitForPage(pageNumber = 1, pageCount = 1, itemCount = 2)
    }

    @Test
    fun homeSearchSortAndEmptySearchWorkEndToEnd() = runCleanBoardSession {
        goToAllBoards(scope)
        renameBoardAt(scope, index = 0, newTitle = BOARD_ZEBRA)

        tapNewBoard(scope)
        goToAllBoards(scope)
        renameBoardAt(scope, index = 0, newTitle = BOARD_ALPHA)

        assertNotNull("Expected $BOARD_ALPHA", waitPowerText(BOARD_ALPHA))
        assertNotNull("Expected $BOARD_ZEBRA", waitPowerText(BOARD_ZEBRA))

        val searchField = scope.device.wait(Until.findObject(By.clazz(EDIT_TEXT_CLASS)), UI_WAIT_MS)
        assertNotNull("Expected Home search field", searchField)
        searchField!!.text = "algebra"
        scope.device.waitForIdle()
        assertNotNull("Expected matching $BOARD_ALPHA", waitPowerText(BOARD_ALPHA))
        assertTrue(
            "Expected non-matching $BOARD_ZEBRA filtered out",
            scope.device.wait(Until.gone(By.text(BOARD_ZEBRA)), UI_WAIT_MS),
        )

        val searchFieldAgain = scope.device.wait(Until.findObject(By.clazz(EDIT_TEXT_CLASS)), UI_WAIT_MS)
        assertNotNull("Expected Home search field for empty search", searchFieldAgain)
        searchFieldAgain!!.text = "missingtopic"
        scope.device.waitForIdle()
        assertNotNull("Expected empty search message", waitPowerText(EMPTY_SEARCH_MSG))
        waitPowerText(CLEAR_SEARCH_DESC)?.click()
            ?: scope.device.wait(Until.findObject(By.desc(CLEAR_SEARCH_DESC)), UI_WAIT_MS)!!.click()
        scope.device.waitForIdle()
        assertNotNull("Expected $BOARD_ZEBRA after clear", waitPowerText(BOARD_ZEBRA))

        val sortButton = scope.device.wait(Until.findObject(By.descContains(SORT_PREFIX)), UI_WAIT_MS)
        assertNotNull("Expected Home sort button", sortButton)
        sortButton!!.click()
        waitPowerText(SORT_TITLE_ASC)!!.click()
        scope.device.waitForIdle()

        val alphaNode = waitPowerText(BOARD_ALPHA)!!
        val zebraNode = waitPowerText(BOARD_ZEBRA)!!
        val alphaBeforeZebra = alphaNode.visibleBounds.top < zebraNode.visibleBounds.top ||
            (
                alphaNode.visibleBounds.top == zebraNode.visibleBounds.top &&
                    alphaNode.visibleBounds.left < zebraNode.visibleBounds.left
                )
        assertTrue(
            "Expected '$BOARD_ALPHA' (${alphaNode.visibleBounds}) before '$BOARD_ZEBRA' (${zebraNode.visibleBounds})",
            alphaBeforeZebra,
        )
    }

    private companion object {
        const val PAGES_SHEET_TITLE = "Pages"
        const val DUPLICATE_PAGE_1 = "Duplicate page 1"
        const val CLEAR_PAGE_2 = "Clear page 2"
        const val CLEAR_DIALOG_TITLE = "Clear all 2 items on page 2?"
        const val ACTION_CLEAR = "Clear"
        const val TOOL_LASSO = "Lasso"
        const val ACTION_BRING_TO_FRONT = "Bring to front"
        const val ACTION_SEND_TO_BACK = "Send to back"
        const val WIDTH_PEN_BOLD = "Bold"
        const val WIDTH_HIGHLIGHTER_WIDE = "Wide"
        const val BOARD_ZEBRA = "Zebra Geometry"
        const val BOARD_ALPHA = "Alpha Algebra"
        const val EMPTY_SEARCH_MSG = "No boards match 'missingtopic'"
        const val CLEAR_SEARCH_DESC = "Clear search"
        const val SORT_PREFIX = "Sort boards:"
        const val SORT_TITLE_ASC = "Title (A–Z)"
        const val EDIT_TEXT_CLASS = "android.widget.EditText"
    }
}

private const val POWER_TOOL_SHAPES = "Shapes"
private const val POWER_SHAPE_RECTANGLE = "Rectangle"
private const val POWER_WIDTH_PREFIX = "Thickness: "
private const val POWER_SHAPE_STEPS = 12
private const val POWER_LASSO_STEPS = 6
private const val POWER_PALETTE_SCROLL_ATTEMPTS = 4
private const val POWER_PALETTE_SCROLL_PERCENT = 0.8f

private fun BoardE2eDriver.openShapePickerAndSelectRectangle() {
    findActionScrollable(POWER_TOOL_SHAPES).click()
    val option = waitPowerText(POWER_SHAPE_RECTANGLE)
    assertNotNull("Expected shape option '$POWER_SHAPE_RECTANGLE'", option)
    option!!.click()
}

private fun BoardE2eDriver.dragRectangleOnPage(
    yStart: Float,
    yEnd: Float,
    expectedPageCount: Int,
    expectedItemsAfter: Int,
) {
    val b = pageBoundsRect()
    val x1 = b.left + (b.width() * 0.25f).toInt()
    val y1 = b.top + (b.height() * yStart).toInt()
    val x2 = b.left + (b.width() * 0.75f).toInt()
    val y2 = b.top + (b.height() * yEnd).toInt()
    assertTrue("Shape drag rejected on $b", scope.device.swipe(x1, y1, x2, y2, POWER_SHAPE_STEPS))
    waitForPage(pageNumber = 1, pageCount = expectedPageCount, itemCount = expectedItemsAfter)
}

private fun BoardE2eDriver.drawLassoAroundUpperStroke() {
    val b = pageBoundsRect()
    val points = listOf(
        Point(b.left + (b.width() * 0.10f).toInt(), b.top + (b.height() * 0.18f).toInt()),
        Point(b.left + (b.width() * 0.90f).toInt(), b.top + (b.height() * 0.18f).toInt()),
        Point(b.left + (b.width() * 0.90f).toInt(), b.top + (b.height() * 0.48f).toInt()),
        Point(b.left + (b.width() * 0.10f).toInt(), b.top + (b.height() * 0.48f).toInt()),
        Point(b.left + (b.width() * 0.10f).toInt(), b.top + (b.height() * 0.18f).toInt()),
    ).toTypedArray()
    assertTrue("Lasso swipe rejected on $b", scope.device.swipe(points, POWER_LASSO_STEPS))
}

private fun BoardE2eDriver.selectWidthPreset(label: String) {
    val inlineBtn = findInlineWidthButtonOrNull()
    if (inlineBtn != null) {
        inlineBtn.click()
        val option = scope.device.wait(Until.findObject(By.text(label)), UI_WAIT_MS)
        assertNotNull("Expected width menu item '$label'", option)
        option!!.click()
    } else {
        openPalettePopup()
        val chip = scope.device.wait(Until.findObject(By.text(label)), UI_WAIT_MS)
        assertNotNull("Expected width preset chip '$label'", chip)
        chip!!.click()
        scope.device.pressBack()
    }
    scope.device.waitForIdle()
}

private fun BoardE2eDriver.assertWidthPresetSelected(label: String) {
    val inlineBtn = findInlineWidthButtonOrNull()
    if (inlineBtn != null) {
        val expected = "$POWER_WIDTH_PREFIX$label"
        assertNotNull(
            "Expected inline width button '$expected'",
            scope.device.wait(Until.findObject(By.desc(expected)), UI_WAIT_MS),
        )
    } else {
        openPalettePopup()
        val chip = scope.device.wait(
            Until.findObject(By.checkable(true).hasDescendant(By.text(label))),
            UI_WAIT_MS,
        ) ?: scope.device.wait(Until.findObject(By.text(label)), UI_WAIT_MS)
        assertNotNull("Expected width preset '$label' in palette popup", chip)
        val isSelected = chip!!.isChecked || chip.isSelected || chip.parent?.isChecked == true ||
            chip.parent?.isSelected == true
        assertTrue("Expected width preset '$label' selected/checked", isSelected)
        scope.device.pressBack()
    }
    scope.device.waitForIdle()
}

private fun BoardE2eDriver.findInlineWidthButtonOrNull(): UiObject2? =
    scope.device.findObject(By.descStartsWith(POWER_WIDTH_PREFIX))

private fun BoardE2eDriver.openPalettePopup() {
    val existing = scope.device.findObject(By.descStartsWith("Colour: ").clickable(true))
    if (existing != null) {
        existing.click()
        return
    }
    val found = scope.device.findObjects(By.scrollable(true)).firstNotNullOfOrNull { container ->
        val bounds = container.visibleBounds
        val dirs = if (bounds.height() > bounds.width()) {
            listOf(Direction.DOWN, Direction.UP)
        } else {
            listOf(Direction.RIGHT, Direction.LEFT)
        }
        dirs.firstNotNullOfOrNull { dir ->
            var match: UiObject2? = null
            repeat(POWER_PALETTE_SCROLL_ATTEMPTS) {
                if (match == null) {
                    container.scroll(dir, POWER_PALETTE_SCROLL_PERCENT)
                    match = scope.device.findObject(By.descStartsWith("Colour: ").clickable(true))
                }
            }
            match
        }
    }
    val colorBtn = found ?: scope.device.wait(
        Until.findObject(By.descStartsWith("Colour: ").clickable(true)),
        UI_WAIT_MS,
    )
    assertNotNull("Expected palette colour button", colorBtn)
    colorBtn!!.click()
}

private fun BoardE2eDriver.waitPowerText(text: String): UiObject2? =
    scope.device.wait(Until.findObject(By.text(text)), UI_WAIT_MS)
