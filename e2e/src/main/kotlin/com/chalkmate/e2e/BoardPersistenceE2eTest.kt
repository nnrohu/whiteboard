package com.chalkmate.e2e

import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.filters.LargeTest
import org.junit.Test
import org.junit.runner.RunWith

/**
 * End-to-end persistence and restart history tests verifying S1, S2, and U5 across `am force-stop`.
 */
@LargeTest
@RunWith(AndroidJUnit4::class)
class BoardPersistenceE2eTest {
    @Test
    fun committedStrokesPageSelectedToolAndRememberedColoursSurviveForceStop() = runCleanBoardSession {
        selectColor(BoardLabels.COLOR_BLUE)
        drawStroke(pageNumber = 1, pageCount = 1, expectedItemsAfter = 1, yFraction = STROKE_A_Y)
        drawStroke(pageNumber = 1, pageCount = 1, expectedItemsAfter = 2, yFraction = STROKE_B_Y)
        selectTool(BoardLabels.TOOL_HIGHLIGHTER)
        selectColor(BoardLabels.COLOR_PINK)
        clickAction("Add page after page 1")
        waitForPage(pageNumber = 2, pageCount = 2, itemCount = 0)
        drawStroke(pageNumber = 2, pageCount = 2, expectedItemsAfter = 1, yFraction = STROKE_A_Y)
        selectTool(BoardLabels.TOOL_ERASER)

        forceStopAndRelaunch()

        waitForPage(pageNumber = 2, pageCount = 2, itemCount = 1)
        assertActionEnabled(BoardLabels.PAGE_PREVIOUS, expectedEnabled = true)
        assertActionEnabled(BoardLabels.PAGE_NEXT, expectedEnabled = false)
        assertToolSelected(BoardLabels.TOOL_ERASER)
        assertColorSelected(BoardLabels.COLOR_PINK)
        selectTool(BoardLabels.TOOL_PEN)
        assertColorSelected(BoardLabels.COLOR_BLUE)
        selectTool(BoardLabels.TOOL_HIGHLIGHTER)
        assertColorSelected(BoardLabels.COLOR_PINK)
        clickAction(BoardLabels.PAGE_PREVIOUS)
        waitForPage(pageNumber = 1, pageCount = 2, itemCount = 2)
        assertActionEnabled(BoardLabels.PAGE_PREVIOUS, expectedEnabled = false)
        assertActionEnabled(BoardLabels.PAGE_NEXT, expectedEnabled = true)
    }

    @Test
    fun undoRedoHistorySurvivesForceStopExactSequence() = runCleanBoardSession {
        drawStroke(pageNumber = 1, pageCount = 1, expectedItemsAfter = 1, yFraction = STROKE_A_Y)
        drawStroke(pageNumber = 1, pageCount = 1, expectedItemsAfter = 2, yFraction = STROKE_B_Y)
        clickAction(BoardLabels.ACTION_UNDO)
        waitForPage(pageNumber = 1, pageCount = 1, itemCount = 1)
        clickAction(BoardLabels.ACTION_UNDO)
        waitForPage(pageNumber = 1, pageCount = 1, itemCount = 0)
        clickAction(BoardLabels.ACTION_REDO)
        waitForPage(pageNumber = 1, pageCount = 1, itemCount = 1)

        forceStopAndRelaunch()

        waitForPage(pageNumber = 1, pageCount = 1, itemCount = 1)
        assertActionEnabled(BoardLabels.ACTION_UNDO, expectedEnabled = true)
        assertActionEnabled(BoardLabels.ACTION_REDO, expectedEnabled = true)
        clickAction(BoardLabels.ACTION_REDO)
        waitForPage(pageNumber = 1, pageCount = 1, itemCount = 2)
        assertActionEnabled(BoardLabels.ACTION_REDO, expectedEnabled = false)
        assertActionEnabled(BoardLabels.ACTION_UNDO, expectedEnabled = true)
        clickAction(BoardLabels.ACTION_UNDO)
        waitForPage(pageNumber = 1, pageCount = 1, itemCount = 1)
        clickAction(BoardLabels.ACTION_UNDO)
        waitForPage(pageNumber = 1, pageCount = 1, itemCount = 0)
        assertActionEnabled(BoardLabels.ACTION_UNDO, expectedEnabled = false)
        assertActionEnabled(BoardLabels.ACTION_REDO, expectedEnabled = true)
    }

    private companion object {
        const val STROKE_A_Y = 0.35f
        const val STROKE_B_Y = 0.65f
    }
}
