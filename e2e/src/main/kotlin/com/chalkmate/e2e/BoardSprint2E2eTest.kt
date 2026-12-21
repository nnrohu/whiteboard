package com.chalkmate.e2e

import android.view.MotionEvent
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.filters.LargeTest
import org.junit.Test
import org.junit.runner.RunWith

/**
 * End-to-end Sprint 2 tests covering gesture-level undo (`G7`), page deletion (`DP2`, `DP5`),
 * stylus-only filtering (`SO1`, `SO4`, `SO6`), and compact layout reachability (`L3`).
 */
@LargeTest
@RunWith(AndroidJUnit4::class)
class BoardSprint2E2eTest {
    @Test
    fun eraseThreeStrokesInOneDragUndoRedoSurvivesForceStop() = runCleanBoardSession {
        drawStrokeBetween(STROKE_1_X, VERTICAL_START_Y, STROKE_1_X, VERTICAL_END_Y, expectedItemsAfter = 1)
        drawStrokeBetween(STROKE_2_X, VERTICAL_START_Y, STROKE_2_X, VERTICAL_END_Y, expectedItemsAfter = 2)
        drawStrokeBetween(STROKE_3_X, VERTICAL_START_Y, STROKE_3_X, VERTICAL_END_Y, expectedItemsAfter = 3)

        selectTool(BoardLabels.TOOL_ERASER)
        eraseAcross(yFraction = MID_Y, expectedItemsAfter = 0)

        clickAction(BoardLabels.ACTION_UNDO)
        waitForPage(pageNumber = 1, pageCount = 1, itemCount = 3)

        clickAction(BoardLabels.ACTION_REDO)
        waitForPage(pageNumber = 1, pageCount = 1, itemCount = 0)

        forceStopAndRelaunch()

        waitForPage(pageNumber = 1, pageCount = 1, itemCount = 0)
        assertActionEnabled(BoardLabels.ACTION_UNDO, expectedEnabled = true)
        clickAction(BoardLabels.ACTION_UNDO)
        waitForPage(pageNumber = 1, pageCount = 1, itemCount = 3)
    }

    @Test
    fun deletePageWithStrokesUndoAfterForceStopRestoresPageAndOrder() = runCleanBoardSession {
        waitForDeletePageEnabled(pageNumber = 1, expectedEnabled = false)

        clickAction("Add page after page 1")
        waitForPage(pageNumber = 2, pageCount = 2, itemCount = 0)
        drawStroke(pageNumber = 2, pageCount = 2, expectedItemsAfter = 1, yFraction = STROKE_A_Y)
        drawStroke(pageNumber = 2, pageCount = 2, expectedItemsAfter = 2, yFraction = STROKE_B_Y)

        deleteCurrentPage(pageNumber = 2)
        waitForPage(pageNumber = 1, pageCount = 1, itemCount = 0)

        forceStopAndRelaunch()

        waitForPage(pageNumber = 1, pageCount = 1, itemCount = 0)
        assertActionEnabled(BoardLabels.ACTION_UNDO, expectedEnabled = true)
        clickAction(BoardLabels.ACTION_UNDO)
        waitForPage(pageNumber = 2, pageCount = 2, itemCount = 2)
    }

    @Test
    fun stylusOnlyBlocksFingerAllowsStylusAndSurvivesForceStop() = runCleanBoardSession {
        toggleStylusOnly(expectedOn = true)

        injectPointerGesture(
            toolType = MotionEvent.TOOL_TYPE_FINGER,
            x1Fraction = STROKE_1_X,
            y1Fraction = STROKE_A_Y,
            x2Fraction = STROKE_3_X,
            y2Fraction = STROKE_A_Y,
        )
        assertHintVisible(BoardLabels.STYLUS_ONLY_HINT)
        assertPageItemCountUnchanged(pageNumber = 1, pageCount = 1, expectedItemCount = 0)

        injectPointerGesture(
            toolType = MotionEvent.TOOL_TYPE_STYLUS,
            x1Fraction = STROKE_1_X,
            y1Fraction = STROKE_B_Y,
            x2Fraction = STROKE_3_X,
            y2Fraction = STROKE_B_Y,
        )
        waitForPage(pageNumber = 1, pageCount = 1, itemCount = 1)

        forceStopAndRelaunch()

        waitForPage(pageNumber = 1, pageCount = 1, itemCount = 1)
        assertStylusOnly(expectedOn = true)

        injectPointerGesture(
            toolType = MotionEvent.TOOL_TYPE_FINGER,
            x1Fraction = STROKE_1_X,
            y1Fraction = MID_Y,
            x2Fraction = STROKE_3_X,
            y2Fraction = MID_Y,
        )
        assertPageItemCountUnchanged(pageNumber = 1, pageCount = 1, expectedItemCount = 1)

        toggleStylusOnly(expectedOn = false)
        injectPointerGesture(
            toolType = MotionEvent.TOOL_TYPE_FINGER,
            x1Fraction = STROKE_1_X,
            y1Fraction = MID_Y,
            x2Fraction = STROKE_3_X,
            y2Fraction = MID_Y,
        )
        waitForPage(pageNumber = 1, pageCount = 1, itemCount = 2)
    }

    @Test
    fun stylusOnlyAndDeletePageReachableInCompactPortraitAndCompactHeight() = runCleanBoardSession {
        val originalAccelerometer = readSystemSetting("accelerometer_rotation")
        val originalUserRotation = readSystemSetting("user_rotation")
        try {
            setLockedRotation(ROTATION_PORTRAIT)
            launchCleanBoard()
            clickAction("Add page after page 1")
            waitForPage(pageNumber = 2, pageCount = 2, itemCount = 0)
            waitForDeletePageEnabled(pageNumber = 2, expectedEnabled = true)
            toggleStylusOnly(expectedOn = true)
            toggleStylusOnly(expectedOn = false)

            setLockedRotation(ROTATION_LANDSCAPE)
            waitForPage(pageNumber = 2, pageCount = 2, itemCount = 0)
            waitForDeletePageEnabled(pageNumber = 2, expectedEnabled = true)
            toggleStylusOnly(expectedOn = true)
            toggleStylusOnly(expectedOn = false)
        } finally {
            restoreRotationSettings(originalAccelerometer, originalUserRotation)
        }
    }

    private companion object {
        const val STROKE_1_X = 0.25f
        const val STROKE_2_X = 0.50f
        const val STROKE_3_X = 0.75f
        const val VERTICAL_START_Y = 0.25f
        const val VERTICAL_END_Y = 0.75f
        const val STROKE_A_Y = 0.35f
        const val MID_Y = 0.50f
        const val STROKE_B_Y = 0.65f
        const val ROTATION_PORTRAIT = 0
        const val ROTATION_LANDSCAPE = 1
    }
}
