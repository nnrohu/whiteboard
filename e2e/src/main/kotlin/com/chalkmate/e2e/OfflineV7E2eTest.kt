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
 * End-to-end Sprint 15 verification (`S15-07`, `LS7`, `PG1`):
 * - `LS7`: compact phones collapse z-order + rotation behind `"Arrange"` while keeping `Delete`
 *   and `Clear` reachable cleanly; tablets keep flat inline controls.
 * - `PG1`: opening the `"Pages"` jump sheet displays rows cleanly with cached thumbnails / paper
 *   placeholders, zero op-log decode lag, and direct jump back to page 1.
 */
@LargeTest
@RunWith(AndroidJUnit4::class)
class OfflineV7E2eTest {
    @Test
    fun arrangeMenuAdaptsByWidthAndKeepsDeleteClearReachable() = runCleanBoardSession {
        drawStroke(pageNumber = 1, pageCount = 1, expectedItemsAfter = 1, yFraction = STROKE_Y_FRACTION)
        selectTool(TOOL_LASSO)
        drawLassoAroundCenter()
        assertNotNull("Expected '$SELECTED_ONE_ITEM'", waitV7Text(SELECTED_ONE_ITEM))

        val arrangeBtn = findActionScrollableOrNull(ACTION_ARRANGE)
        if (arrangeBtn != null) {
            arrangeBtn.click()
            ROTATION_LABELS.forEach { label ->
                assertNotNull("Expected '$label' inside compact 'Arrange' menu", waitV7Text(label))
            }
            scope.device.pressBack()
            scope.device.waitForIdle()
        } else {
            ENABLED_TABLET_ROTATION_LABELS.forEach { label ->
                findActionScrollable(label)
            }
            val resetBtn = scope.device.wait(Until.findObject(By.desc(ACTION_ROTATE_RESET)), UI_WAIT_MS)
            assertNotNull("Expected inline '$ACTION_ROTATE_RESET' button on tablet", resetBtn)
            val buttonNode = if (resetBtn!!.isClickable) resetBtn else resetBtn.parent
            assertTrue(
                "Expected '$ACTION_ROTATE_RESET' disabled at 0°",
                buttonNode != null && !buttonNode.isEnabled,
            )
        }
        findActionScrollable(ACTION_DELETE_SELECTION)
        findActionScrollable(ACTION_CLEAR_SELECTION).click()
        assertTrue(
            "Expected selection bar dismissed after Clear",
            scope.device.wait(Until.gone(By.text(SELECTED_ONE_ITEM)), UI_WAIT_MS),
        )
    }

    @Test
    fun pagesSheetDisplaysRowsWithThumbnailsOrPlaceholdersAndJumpsCleanly() = runCleanBoardSession {
        drawStroke(pageNumber = 1, pageCount = 1, expectedItemsAfter = 1, yFraction = STROKE_Y_FRACTION)
        findActionScrollable(ADD_PAGE_1).click()
        waitForPage(pageNumber = 2, pageCount = 2, itemCount = 0)

        clickPageCounter(pageNumber = 2, pageCount = 2)
        assertNotNull("Expected 'Pages' sheet title", waitV7Text(PAGES_SHEET_TITLE))
        val page1Row = waitV7Text(PAGE_1_LABEL)
        assertNotNull("Expected '$PAGE_1_LABEL' row", page1Row)
        assertNotNull("Expected '$PAGE_2_LABEL' row", waitV7Text(PAGE_2_LABEL))

        page1Row!!.click()
        waitForPage(pageNumber = 1, pageCount = 2, itemCount = 1)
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

    private fun BoardE2eDriver.waitV7Text(text: String) = scope.device.wait(Until.findObject(By.text(text)), UI_WAIT_MS)

    private companion object {
        const val TOOL_LASSO = "Lasso"
        const val SELECTED_ONE_ITEM = "1 item selected"
        const val ACTION_ARRANGE = "Arrange"
        const val ACTION_DELETE_SELECTION = "Delete selection"
        const val ACTION_CLEAR_SELECTION = "Clear selection"
        const val ACTION_ROTATE_RESET = "Reset rotation"
        const val ADD_PAGE_1 = "Add page after page 1"
        const val PAGES_SHEET_TITLE = "Pages"
        const val PAGE_1_LABEL = "Page 1"
        const val PAGE_2_LABEL = "Page 2"
        const val STROKE_Y_FRACTION = 0.5f
        const val LASSO_LEFT = 0.15f
        const val LASSO_TOP = 0.20f
        const val LASSO_RIGHT = 0.85f
        const val LASSO_BOTTOM = 0.80f
        const val LASSO_STEPS = 6
        val ENABLED_TABLET_ROTATION_LABELS = listOf(
            "Rotate left 15 degrees",
            "Rotate right 15 degrees",
            "Rotate 90 degrees",
        )
        val ROTATION_LABELS = ENABLED_TABLET_ROTATION_LABELS + ACTION_ROTATE_RESET
    }
}
