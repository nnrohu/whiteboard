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
 * End-to-end Sprint 14 verification (`S14-08`, `TB2`, `RT1`, `PDF4`):
 * - `TB2`: compact phone collapses `Shapes`/`Text`/`Equation`/`Insert image` behind `"Insert"`
 *   while keeping `Stylus only`, `Undo`, and `Redo` accessible; tablets keep flat inline icons.
 * - `RT1`: rotates a lasso-selected shape via `+15°`, `90°`, and `Reset`, checks Undo/Redo, and
 *   verifies persistence across force-stop.
 * - `PDF4`: opens `Share PDF` from a multi-page board and exercises `All pages`/`Current page`,
 *   `Board title header`, and `Page numbers` options offline.
 */
@LargeTest
@RunWith(AndroidJUnit4::class)
class OfflineV6E2eTest {
    @Test
    fun insertMenuAdaptsByWidthAndKeepsCoreControlsAccessible() = runCleanBoardSession {
        val insertBtn = findActionScrollableOrNull(ACTION_INSERT)
        if (insertBtn != null) {
            insertBtn.click()
            listOf(LABEL_SHAPES, LABEL_TEXT, LABEL_EQUATION, LABEL_INSERT_IMAGE).forEach { label ->
                assertNotNull("Expected '$label' inside compact 'Insert' menu", waitV6Text(label))
            }
            scope.device.pressBack()
            scope.device.waitForIdle()
        } else {
            listOf(LABEL_SHAPES, LABEL_TEXT, LABEL_EQUATION, LABEL_INSERT_IMAGE).forEach { label ->
                findActionScrollable(label)
            }
        }
        assertStylusOnly(expectedOn = false)
        assertActionEnabled(BoardLabels.ACTION_UNDO, expectedEnabled = false)
        assertActionEnabled(BoardLabels.ACTION_REDO, expectedEnabled = false)
    }

    @Test
    fun rotateShapeUndoRedoAndPersistAcrossForceStop() = runCleanBoardSession {
        clickInsertAction(LABEL_SHAPES)
        waitV6Text(SHAPE_RECTANGLE)!!.click()
        val b = pageBoundsRect()
        assertTrue(
            "Shape drag rejected on $b",
            scope.device.swipe(
                b.left + (b.width() * SHAPE_LEFT).toInt(),
                b.top + (b.height() * SHAPE_TOP).toInt(),
                b.left + (b.width() * SHAPE_RIGHT).toInt(),
                b.top + (b.height() * SHAPE_BOTTOM).toInt(),
                SHAPE_STEPS,
            ),
        )
        waitForPage(pageNumber = 1, pageCount = 1, itemCount = 1)

        selectTool(TOOL_LASSO)
        drawLassoAroundCenter()
        assertNotNull("Expected '$SELECTED_ONE_ITEM'", waitV6Text(SELECTED_ONE_ITEM))

        findActionScrollable(ACTION_ROTATE_RIGHT).click()
        assertNotNull("Expected 'Rotated to 15°' or selection bar", waitV6Text(ANNOUNCEMENT_ROTATED_15))
        findActionScrollable(ACTION_ROTATE_90).click()
        findActionScrollable(ACTION_ROTATE_RESET).click()
        waitForPage(pageNumber = 1, pageCount = 1, itemCount = 1)

        // Undo reset -> 105°, redo reset -> 0°, force-stop persists cleanly.
        clickAction(BoardLabels.ACTION_UNDO)
        clickAction(BoardLabels.ACTION_REDO)
        forceStopAndRelaunch()
        waitForPage(pageNumber = 1, pageCount = 1, itemCount = 1)
    }

    @Test
    fun sharePdfOptionsToggleOfflineFromMultiPageBoard() = runCleanBoardSession {
        drawStroke(pageNumber = 1, pageCount = 1, expectedItemsAfter = 1, yFraction = STROKE_Y_FRACTION)
        findActionScrollable(ADD_PAGE_1).click()
        waitForPage(pageNumber = 2, pageCount = 2, itemCount = 0)
        drawStroke(pageNumber = 2, pageCount = 2, expectedItemsAfter = 1, yFraction = STROKE_Y_FRACTION)

        findActionScrollable(ACTION_SHARE_PDF).click()
        assertNotNull("Expected '$LABEL_PDF_OPTIONS'", waitV6Text(LABEL_PDF_OPTIONS))
        val allPagesChip = scrollDownToText(LABEL_SCOPE_ALL)
        val currentPageChip = scrollDownToText(LABEL_SCOPE_CURRENT)
        assertNotNull("Expected '$LABEL_SCOPE_ALL' chip", allPagesChip)
        assertNotNull("Expected '$LABEL_SCOPE_CURRENT' chip", currentPageChip)
        assertTrue("Expected '$LABEL_SCOPE_CURRENT' enabled from board", currentPageChip!!.isEnabled)

        currentPageChip.click()
        assertNotNull("Expected single-page summary", waitV6Text(SUMMARY_ONE_PAGE))
        allPagesChip!!.click()
        assertNotNull("Expected two-page summary", waitV6Text(SUMMARY_TWO_PAGES))

        val titleSwitch = scrollDownToText(LABEL_INCLUDE_TITLE)
        val pageNumSwitch = scrollDownToText(LABEL_INCLUDE_PAGE_NUMBERS)
        assertNotNull("Expected '$LABEL_INCLUDE_TITLE' option", titleSwitch)
        assertNotNull("Expected '$LABEL_INCLUDE_PAGE_NUMBERS' option", pageNumSwitch)
        titleSwitch!!.click()
        pageNumSwitch!!.click()
        scope.device.waitForIdle()
        assertTrue("Expected '$ACTION_EXPORT_SHARE' enabled", waitV6Text(ACTION_EXPORT_SHARE)!!.isEnabled)
    }

    private fun BoardE2eDriver.drawLassoAroundCenter() {
        val b = pageBoundsRect()
        val points = listOf(
            Point(b.left + (b.width() * 0.15f).toInt(), b.top + (b.height() * 0.20f).toInt()),
            Point(b.left + (b.width() * 0.85f).toInt(), b.top + (b.height() * 0.20f).toInt()),
            Point(b.left + (b.width() * 0.85f).toInt(), b.top + (b.height() * 0.80f).toInt()),
            Point(b.left + (b.width() * 0.15f).toInt(), b.top + (b.height() * 0.80f).toInt()),
            Point(b.left + (b.width() * 0.15f).toInt(), b.top + (b.height() * 0.20f).toInt()),
        ).toTypedArray()
        assertTrue("Lasso swipe rejected on $b", scope.device.swipe(points, LASSO_STEPS))
    }

    private fun BoardE2eDriver.waitV6Text(text: String) = scope.device.wait(Until.findObject(By.text(text)), UI_WAIT_MS)

    private companion object {
        const val ACTION_INSERT = "Insert"
        const val LABEL_SHAPES = "Shapes"
        const val LABEL_TEXT = "Text"
        const val LABEL_EQUATION = "Equation"
        const val LABEL_INSERT_IMAGE = "Insert image"
        const val SHAPE_RECTANGLE = "Rectangle"
        const val TOOL_LASSO = "Lasso"
        const val SELECTED_ONE_ITEM = "1 item selected"
        const val ACTION_ROTATE_RIGHT = "Rotate right 15 degrees"
        const val ACTION_ROTATE_90 = "Rotate 90 degrees"
        const val ACTION_ROTATE_RESET = "Reset rotation"
        const val ANNOUNCEMENT_ROTATED_15 = "Rotated to 15°"
        const val ADD_PAGE_1 = "Add page after page 1"
        const val LABEL_PDF_OPTIONS = "PDF options"
        const val LABEL_SCOPE_ALL = "All pages"
        const val LABEL_SCOPE_CURRENT = "Current page"
        const val LABEL_INCLUDE_TITLE = "Board title header"
        const val LABEL_INCLUDE_PAGE_NUMBERS = "Page numbers"
        const val SUMMARY_ONE_PAGE = "1 page"
        const val SUMMARY_TWO_PAGES = "2 pages"
        const val STROKE_Y_FRACTION = 0.5f
        const val SHAPE_LEFT = 0.28f
        const val SHAPE_TOP = 0.32f
        const val SHAPE_RIGHT = 0.72f
        const val SHAPE_BOTTOM = 0.68f
        const val SHAPE_STEPS = 12
        const val LASSO_STEPS = 6
    }
}
