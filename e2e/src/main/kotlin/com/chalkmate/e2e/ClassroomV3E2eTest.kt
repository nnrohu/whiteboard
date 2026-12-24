package com.chalkmate.e2e

import android.graphics.Point
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.filters.LargeTest
import androidx.test.uiautomator.By
import androidx.test.uiautomator.Until
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith

/**
 * End-to-end Sprint 11 verification (`S11-08`, `IS1`, `PT2`, `HT2`):
 * - Lasso `Snap to shape` on a straight stroke (`"Snapped to Line"`, single undo + force-stop).
 * - Present Focus tools (`Spotlight`, `Curtain`, `Quick markup`, `Clear markup`, page change clears
 *   ephemeral markup with zero ops written).
 * - Home tags (`Manage tags` dialog, `+1` overflow chip, duplicate copies tags, filter strip
 *   composes with untagged boards, and force-stop persistence).
 */
@LargeTest
@RunWith(AndroidJUnit4::class)
class ClassroomV3E2eTest {
    @Test
    fun lassoSnapToShapeSnapsLineSupportsUndoAndPersists() = runCleanBoardSession {
        drawStroke(pageNumber = 1, pageCount = 1, expectedItemsAfter = 1, yFraction = STROKE_Y_FRACTION)
        selectTool(TOOL_LASSO)
        drawLassoAroundCenterStroke()
        assertNotNull("Expected 1 item selected", waitV3Text(SELECTED_ONE_ITEM))

        val snapButton = scope.device.wait(Until.findObject(By.desc(ACTION_SNAP_TO_SHAPE)), UI_WAIT_MS)
        assertNotNull("Expected '$ACTION_SNAP_TO_SHAPE' button in lasso bar", snapButton)
        assertTrue("Expected '$ACTION_SNAP_TO_SHAPE' enabled for single stroke", snapButton!!.isEnabled)
        snapButton.click()

        assertNotNull("Expected '$SNAPPED_TO_LINE' announcement", waitV3Text(SNAPPED_TO_LINE))
        waitForPage(pageNumber = 1, pageCount = 1, itemCount = 1)

        clickAction(BoardLabels.ACTION_UNDO)
        waitForPage(pageNumber = 1, pageCount = 1, itemCount = 1)
        clickAction(BoardLabels.ACTION_REDO)
        waitForPage(pageNumber = 1, pageCount = 1, itemCount = 1)

        forceStopAndRelaunch()
        waitForPage(pageNumber = 1, pageCount = 1, itemCount = 1)
    }

    @Test
    fun presentFocusToolsToggleDragClearAndWriteZeroOps() = runCleanBoardSession {
        drawStroke(pageNumber = 1, pageCount = 1, expectedItemsAfter = 1, yFraction = STROKE_Y_FRACTION)
        findActionScrollable(ADD_PAGE_1).click()
        waitForPage(pageNumber = 2, pageCount = 2, itemCount = 0)
        findActionScrollable(BoardLabels.PAGE_PREVIOUS).click()
        waitForPage(pageNumber = 1, pageCount = 2, itemCount = 1)

        findActionScrollable(ACTION_PRESENT).click()
        assertNotNull("Expected slide 1 in Present mode", waitV3Text(SLIDE_1_OF_2))

        val toolsBtn = scope.device.wait(Until.findObject(By.desc(ACTION_FOCUS_TOOLS)), UI_WAIT_MS)
        assertNotNull("Expected '$ACTION_FOCUS_TOOLS' button in Present HUD", toolsBtn)
        toolsBtn!!.click()

        exerciseSpotlightCurtainAndMarkup()

        waitV3Text(ACTION_HIDE)!!.click()
        assertTrue(
            "Expected Focus tools panel collapsed",
            scope.device.wait(Until.gone(By.text(TOOL_SPOTLIGHT)), UI_WAIT_MS),
        )
        findActionScrollable(BoardLabels.PAGE_NEXT).click()
        assertNotNull("Expected slide 2 in Present mode", waitV3Text(SLIDE_2_OF_2))

        findActionScrollable(ACTION_EXIT_PRESENT).click()
        waitForPage(pageNumber = 1, pageCount = 2, itemCount = 1)
        findActionScrollable(BoardLabels.PAGE_NEXT).click()
        waitForPage(pageNumber = 2, pageCount = 2, itemCount = 0)
    }

    @Test
    fun homeTagsAddDuplicateFilterAndPersistAcrossForceStop() = runCleanBoardSession {
        drawStroke(pageNumber = 1, pageCount = 1, expectedItemsAfter = 1, yFraction = STROKE_Y_FRACTION)
        goToAllBoards(scope)
        renameBoardAt(scope, index = 0, newTitle = SOURCE_BOARD_TITLE)
        assertNotNull("Expected '$SOURCE_BOARD_TITLE'", waitV3Text(SOURCE_BOARD_TITLE))

        addTagsToFirstBoard(listOf(TAG_MATH, TAG_GRADE_8, TAG_REVISION))
        assertNotNull("Expected '$OVERFLOW_PLUS_1' chip on card", waitV3Text(OVERFLOW_PLUS_1))
        assertNotNull("Expected '$FILTER_ALL' chip", waitV3Text(FILTER_ALL))

        duplicateFirstBoard()
        assertNotNull("Expected '$COPY_BOARD_TITLE'", waitV3Text(COPY_BOARD_TITLE))

        tapNewBoard(scope)
        goToAllBoards(scope)
        assertEquals(THREE_BOARDS, waitForBoardItems(scope, minCount = THREE_BOARDS).size)

        val mathChip = findFilterChip(TAG_MATH)
        assertNotNull("Expected '$TAG_MATH' filter chip", mathChip)
        mathChip!!.click()
        waitForExactBoardCount(TWO_BOARDS)
        assertNotNull("Expected '$SOURCE_BOARD_TITLE' visible when filtered", waitV3Text(SOURCE_BOARD_TITLE))
        assertNotNull("Expected '$COPY_BOARD_TITLE' visible when filtered", waitV3Text(COPY_BOARD_TITLE))

        forceStopAndRelaunchRaw(scope)
        scope.device.wait(Until.findObject(By.desc(HomeLabels.ALL_BOARDS)), UI_WAIT_MS)?.click()
        waitForHomeScreen(scope)
        assertNotNull("Expected '$FILTER_ALL' after restart", waitV3Text(FILTER_ALL))
        assertNotNull("Expected '$TAG_MATH' persisted after restart", waitV3Text(TAG_MATH))
        assertNotNull("Expected '$OVERFLOW_PLUS_1' persisted after restart", waitV3Text(OVERFLOW_PLUS_1))
    }

    private fun BoardE2eDriver.exerciseSpotlightCurtainAndMarkup() {
        listOf(TOOL_SPOTLIGHT, TOOL_CURTAIN, TOOL_QUICK_MARKUP, ACTION_CLEAR_MARKUP).forEach { label ->
            assertNotNull("Expected '$label' in Focus tools panel", waitV3Text(label))
        }

        clickV3Text(TOOL_SPOTLIGHT)
        dragAcrossSlide(startY = DRAG_TOP_FRACTION, endY = DRAG_MID_FRACTION)
        clickV3Text(TOOL_SPOTLIGHT)

        clickV3Text(TOOL_CURTAIN)
        dragAcrossSlide(startY = DRAG_CURTAIN_START, endY = DRAG_MID_FRACTION)
        clickV3Text(TOOL_CURTAIN)

        clickV3Text(TOOL_QUICK_MARKUP)
        dragAcrossSlide(startY = DRAG_TOP_FRACTION, endY = DRAG_TOP_FRACTION + MARKUP_OFFSET)
        val clearMarkup = waitV3Text(ACTION_CLEAR_MARKUP)
        assertTrue("Expected '$ACTION_CLEAR_MARKUP' enabled during quick markup", clearMarkup!!.isEnabled)
        clickV3Text(ACTION_CLEAR_MARKUP)
        dragAcrossSlide(startY = DRAG_MID_FRACTION, endY = DRAG_MID_FRACTION + MARKUP_OFFSET)
    }

    private fun BoardE2eDriver.clickV3Text(text: String) {
        val node = waitV3Text(text)
        assertNotNull("Expected '$text'", node)
        try {
            node!!.click()
        } catch (_: androidx.test.uiautomator.StaleObjectException) {
            val retried = waitV3Text(text)
            assertNotNull("Expected '$text' after retry", retried)
            retried!!.click()
        }
    }

    private fun BoardE2eDriver.addTagsToFirstBoard(tags: List<String>) {
        val moreButtons = scope.device.wait(Until.findObjects(By.desc(HomeLabels.MORE_OPTIONS)), UI_WAIT_MS)
        assertTrue("Expected board overflow button", moreButtons.isNotEmpty())
        moreButtons.first().click()
        val manageTags = waitV3Text(ACTION_MANAGE_TAGS)
        assertNotNull("Expected '$ACTION_MANAGE_TAGS' menu item", manageTags)
        manageTags!!.click()

        tags.forEach { tag ->
            val field = scope.device.wait(Until.findObject(By.clazz(EDIT_TEXT_CLASS)), UI_WAIT_MS)
            assertNotNull("Expected tag text field", field)
            field!!.text = tag
            val addBtn = scope.device.wait(Until.findObject(By.desc(ACTION_ADD_TAG)), UI_WAIT_MS)
            assertNotNull("Expected '$ACTION_ADD_TAG' button", addBtn)
            addBtn!!.click()
        }
        val save = waitV3Text(HomeLabels.SAVE)
        assertNotNull("Expected '${HomeLabels.SAVE}' button", save)
        save!!.click()
    }

    private fun BoardE2eDriver.duplicateFirstBoard() {
        val moreButtons = scope.device.wait(Until.findObjects(By.desc(HomeLabels.MORE_OPTIONS)), UI_WAIT_MS)
        assertTrue("Expected board overflow button", moreButtons.isNotEmpty())
        moreButtons.first().click()
        val duplicate = waitV3Text(ACTION_DUPLICATE)
        assertNotNull("Expected '$ACTION_DUPLICATE' menu item", duplicate)
        duplicate!!.click()
    }

    private fun BoardE2eDriver.findFilterChip(label: String) =
        scope.device.wait(Until.findObject(By.checkable(true).hasDescendant(By.text(label))), UI_WAIT_MS)
            ?: scope.device.wait(Until.findObject(By.text(label).clickable(true)), UI_WAIT_MS)

    private fun BoardE2eDriver.dragAcrossSlide(startY: Float, endY: Float) {
        val slide = scope.device.wait(Until.findObject(By.descStartsWith(SLIDE_DESC_PREFIX)), UI_WAIT_MS)
        assertNotNull("Expected Present slide surface", slide)
        val b = slide!!.visibleBounds
        assertTrue(
            "Slide drag rejected on $b",
            scope.device.swipe(
                b.left + (b.width() * DRAG_START_X).toInt(),
                b.top + (b.height() * startY).toInt(),
                b.left + (b.width() * DRAG_END_X).toInt(),
                b.top + (b.height() * endY).toInt(),
                DRAG_STEPS,
            ),
        )
        scope.device.waitForIdle()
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

    private fun BoardE2eDriver.waitV3Text(text: String) = scope.device.wait(Until.findObject(By.text(text)), UI_WAIT_MS)

    private companion object {
        const val TOOL_LASSO = "Lasso"
        const val SELECTED_ONE_ITEM = "1 item selected"
        const val ACTION_SNAP_TO_SHAPE = "Snap to shape"
        const val SNAPPED_TO_LINE = "Snapped to Line"
        const val ADD_PAGE_1 = "Add page after page 1"
        const val ACTION_PRESENT = "Present"
        const val ACTION_EXIT_PRESENT = "Exit present mode"
        const val ACTION_FOCUS_TOOLS = "Focus tools"
        const val SLIDE_1_OF_2 = "Page 1 of 2"
        const val SLIDE_2_OF_2 = "Page 2 of 2"
        const val SLIDE_DESC_PREFIX = "Slide "
        const val TOOL_SPOTLIGHT = "Spotlight"
        const val TOOL_CURTAIN = "Curtain"
        const val TOOL_QUICK_MARKUP = "Quick markup"
        const val ACTION_CLEAR_MARKUP = "Clear markup"
        const val ACTION_HIDE = "Hide"
        const val ACTION_MANAGE_TAGS = "Manage tags"
        const val ACTION_ADD_TAG = "Add tag"
        const val ACTION_DUPLICATE = "Duplicate"
        const val FILTER_ALL = "All"
        const val TAG_MATH = "Math"
        const val TAG_GRADE_8 = "Grade 8"
        const val TAG_REVISION = "Revision"
        const val OVERFLOW_PLUS_1 = "+1"
        const val SOURCE_BOARD_TITLE = "Fractions"
        const val COPY_BOARD_TITLE = "Fractions copy"
        const val EDIT_TEXT_CLASS = "android.widget.EditText"
        const val TWO_BOARDS = 2
        const val THREE_BOARDS = 3
        const val STROKE_Y_FRACTION = 0.5f
        const val LASSO_LEFT = 0.15f
        const val LASSO_RIGHT = 0.85f
        const val LASSO_TOP = 0.25f
        const val LASSO_BOTTOM = 0.75f
        const val LASSO_STEPS = 6
        const val DRAG_START_X = 0.30f
        const val DRAG_END_X = 0.70f
        const val DRAG_TOP_FRACTION = 0.30f
        const val DRAG_CURTAIN_START = 0.18f
        const val DRAG_MID_FRACTION = 0.45f
        const val MARKUP_OFFSET = 0.05f
        const val DRAG_STEPS = 10
    }
}

private fun BoardE2eDriver.waitForExactBoardCount(expected: Int) {
    val deadline = android.os.SystemClock.uptimeMillis() + UI_WAIT_MS
    var count = 0
    while (android.os.SystemClock.uptimeMillis() < deadline) {
        count = scope.device.findObjects(By.descContains(HomeLabels.EDITED_SPOKEN_TOKEN)).size
        if (count == expected) return
        android.os.SystemClock.sleep(FILTER_POLL_MS)
    }
    assertEquals("Expected filtered board count $expected", expected, count)
}

private const val FILTER_POLL_MS = 100L
