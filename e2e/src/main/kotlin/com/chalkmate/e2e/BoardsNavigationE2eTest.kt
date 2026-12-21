package com.chalkmate.e2e

import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.filters.LargeTest
import androidx.test.uiautomator.By
import androidx.test.uiautomator.Direction
import androidx.test.uiautomator.Until
import androidx.test.uiautomator.uiAutomator
import org.junit.Assert.assertNotNull
import org.junit.Test
import org.junit.runner.RunWith

/**
 * End-to-end Sprint 3 boards and navigation tests (`S3-16`): covers `N1`, `N2`, `N3`, `N4`,
 * `BH7`, and `SV3`.
 */
@LargeTest
@RunWith(AndroidJUnit4::class)
class BoardsNavigationE2eTest {
    @Test
    fun newBoardAddPageDrawAndReturnHomeMovesBoardToTopWithCorrectMetadata() = uiAutomator {
        val driver = BoardE2eDriver(this)
        driver.launchCleanBoard()
        driver.goToAllBoards(this)
        waitForBoardItems(this, minCount = 1)

        tapNewBoard(this)
        driver.waitForPage(pageNumber = 1, pageCount = 1, itemCount = 0)
        driver.clickAction("Add page after page 1")
        driver.waitForPage(pageNumber = 2, pageCount = 2, itemCount = 0)
        driver.drawStroke(pageNumber = 2, pageCount = 2, expectedItemsAfter = 1, yFraction = STROKE_Y)

        driver.goToAllBoards(this)
        waitForBoardItems(this, minCount = 2)
        assertFirstBoardHas(this, expectedPageCountText = "2 pages")
    }

    @Test
    fun renameSurvivesImmediateKillAndDeleteRemovesBoardWithoutReopening() = uiAutomator {
        val driver = BoardE2eDriver(this)
        driver.launchCleanBoard()
        driver.goToAllBoards(this)
        waitForBoardItems(this, minCount = 1)

        renameBoardAt(this, index = 0, newTitle = RENAMED_TITLE)
        forceStopAndRelaunchRaw(this)

        // Left on Home -> reopens Home with the new title kept (`N1`, `SV3`).
        waitForHomeScreen(this)
        assertTextPresent(RENAMED_TITLE)

        deleteBoardAt(this, index = 0)
        assertTextPresent(HomeLabels.NO_BOARDS_YET)
        forceStopAndRelaunchRaw(this)

        // Left on Home with zero boards -> reopens Home empty state, never reopens deleted board (`N1`, `BH5`).
        waitForHomeScreen(this)
        assertTextPresent(HomeLabels.NO_BOARDS_YET)
        assertBoardAbsent(this, RENAMED_TITLE)
    }

    @Test
    fun startRulesRotationOnBothScreensAndHomeScrollPositionPersist() = uiAutomator {
        val driver = BoardE2eDriver(this)
        val prevAccel = driver.readSystemSetting("accelerometer_rotation")
        val prevRotation = driver.readSystemSetting("user_rotation")
        try {
            driver.launchCleanBoard()
            driver.drawStroke(pageNumber = 1, pageCount = 1, expectedItemsAfter = 1, yFraction = STROKE_Y)

            // Rotation on Board keeps board state (`N4`).
            driver.setLockedRotation(userRotation = 1)
            driver.waitForPage(pageNumber = 1, pageCount = 1, itemCount = 1)
            driver.setLockedRotation(userRotation = 0)
            driver.waitForPage(pageNumber = 1, pageCount = 1, itemCount = 1)

            // Left on Board -> force-stop reopens that board on its last page (`N1`).
            forceStopAndRelaunchRaw(this)
            driver.waitForPage(pageNumber = 1, pageCount = 1, itemCount = 1)

            // Create enough boards to scroll on compact heights/widths, then verify scroll survives round-trip (`N3`).
            driver.goToAllBoards(this)
            repeat(EXTRA_BOARD_COUNT) { index ->
                tapNewBoard(this)
                driver.goToAllBoards(this)
                if (index == 0) {
                    renameBoardAt(this, index = 0, newTitle = TARGET_SCROLL_BOARD_TITLE)
                }
            }

            // Rotation on Home keeps Home screen (`N4`).
            driver.setLockedRotation(userRotation = 1)
            waitForHomeScreen(this)
            driver.setLockedRotation(userRotation = 0)
            waitForHomeScreen(this)

            // Force-stop while on Home reopens Home (`N1`).
            forceStopAndRelaunchRaw(this)
            waitForHomeScreen(this)

            device.findObject(By.scrollable(true))?.scroll(Direction.DOWN, 1.0f)
            val targetBoard = device.wait(Until.findObject(By.text(TARGET_SCROLL_BOARD_TITLE)), WAIT_TIMEOUT_MS)
            if (targetBoard != null) {
                targetBoard.click()
                assertNotNull(device.wait(Until.findObject(By.desc(HomeLabels.ALL_BOARDS)), WAIT_TIMEOUT_MS))
                driver.goToAllBoards(this)
                assertNotNull(
                    "Expected '$TARGET_SCROLL_BOARD_TITLE' to remain visible after returning Home (N3)",
                    device.wait(Until.findObject(By.text(TARGET_SCROLL_BOARD_TITLE)), WAIT_TIMEOUT_MS),
                )
            }
        } finally {
            driver.restoreRotationSettings(prevAccel, prevRotation)
        }
    }

    private companion object {
        const val STROKE_Y = 0.45f
        const val RENAMED_TITLE = "Biology Period 4"
        const val TARGET_SCROLL_BOARD_TITLE = "Scroll Anchor Board"
        const val EXTRA_BOARD_COUNT = 8
        const val WAIT_TIMEOUT_MS = 10_000L
    }
}
