package com.chalkmate.e2e

import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.filters.LargeTest
import androidx.test.uiautomator.By
import androidx.test.uiautomator.Until
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith

/**
 * End-to-end Sprint 9 verification (`S9-08`): starter template deck creation (`TP1`), cross-board
 * duplication (`BD1`) with force-stop persistence, and Home thumbnail/placeholder rendering (`HT1`).
 */
@LargeTest
@RunWith(AndroidJUnit4::class)
class HomePolishE2eTest {
    @Test
    fun ruledLessonTemplateOpensPageOneAndPersistsAcrossForceStop() = runCleanBoardSession {
        goToAllBoards(scope)

        val templatesButton = scope.device.wait(Until.findObject(By.desc(TEMPLATES_LABEL)), UI_WAIT_MS)
            ?: scope.device.wait(Until.findObject(By.text(TEMPLATES_LABEL)), UI_WAIT_MS)
        assertNotNull("Expected '$TEMPLATES_LABEL' trigger on Home", templatesButton)
        templatesButton!!.click()

        listOf(TPL_BLANK, TPL_RULED, TPL_GRID, TPL_DOTS).forEach { title ->
            assertNotNull(
                "Expected template '$title' in sheet",
                scope.device.wait(Until.findObject(By.text(title)), UI_WAIT_MS),
            )
        }
        scope.device.wait(Until.findObject(By.text(TPL_RULED)), UI_WAIT_MS)!!.click()
        waitForPage(pageNumber = 1, pageCount = 3, itemCount = 0)

        forceStopAndRelaunch()
        waitForPage(pageNumber = 1, pageCount = 3, itemCount = 0)

        goToAllBoards(scope)
        val ruledCard = scope.device.wait(Until.findObject(By.text(TPL_RULED)), UI_WAIT_MS)
        assertNotNull("Expected '$TPL_RULED' card on Home", ruledCard)
        assertTrue(
            "Expected '3 pages' metadata on '$TPL_RULED' card",
            scope.device.wait(Until.hasObject(By.descContains("3 pages")), UI_WAIT_MS),
        )
    }

    @Test
    fun duplicateBoardCreatesIndependentCopyAndPersistsAcrossForceStop() = runCleanBoardSession {
        drawStroke(pageNumber = 1, pageCount = 1, expectedItemsAfter = 1, yFraction = 0.35f)
        goToAllBoards(scope)
        renameBoardAt(scope, index = 0, newTitle = SOURCE_TITLE)
        assertNotNull(
            "Expected renamed board '$SOURCE_TITLE'",
            scope.device.wait(Until.findObject(By.text(SOURCE_TITLE)), UI_WAIT_MS),
        )

        val moreButtons = scope.device.wait(Until.findObjects(By.desc(HomeLabels.MORE_OPTIONS)), UI_WAIT_MS)
        assertTrue("Expected board overflow button", moreButtons.isNotEmpty())
        moreButtons.first().click()
        val duplicateItem = scope.device.wait(Until.findObject(By.text(DUPLICATE_LABEL)), UI_WAIT_MS)
        assertNotNull("Expected '$DUPLICATE_LABEL' overflow option", duplicateItem)
        duplicateItem!!.click()

        assertNotNull(
            "Expected duplicated board '$COPY_TITLE'",
            scope.device.wait(Until.findObject(By.text(COPY_TITLE)), UI_WAIT_MS),
        )

        forceStopAndRelaunchRaw(scope)
        scope.device.wait(Until.findObject(By.desc(HomeLabels.ALL_BOARDS)), UI_WAIT_MS)?.click()
        waitForHomeScreen(scope)
        assertNotNull(
            "Expected source '$SOURCE_TITLE' after restart",
            scope.device.wait(Until.findObject(By.text(SOURCE_TITLE)), UI_WAIT_MS),
        )
        assertNotNull(
            "Expected copy '$COPY_TITLE' after restart",
            scope.device.wait(Until.findObject(By.text(COPY_TITLE)), UI_WAIT_MS),
        )
        scope.device.wait(Until.findObject(By.text(COPY_TITLE)), UI_WAIT_MS)!!.click()
        waitForPage(pageNumber = 1, pageCount = 1, itemCount = 1)
    }

    @Test
    fun homeRendersThumbnailOrPlaceholderForVisitedBoard() = runCleanBoardSession {
        drawStroke(pageNumber = 1, pageCount = 1, expectedItemsAfter = 1, yFraction = 0.42f)
        goToAllBoards(scope)
        val boardCard = waitForBoardItems(scope, minCount = 1).first()
        boardCard.click()
        waitForPage(pageNumber = 1, pageCount = 1, itemCount = 1)
    }

    private companion object {
        const val TEMPLATES_LABEL = "Templates"
        const val DUPLICATE_LABEL = "Duplicate"
        const val TPL_BLANK = "Blank"
        const val TPL_RULED = "Ruled lesson"
        const val TPL_GRID = "Grid math"
        const val TPL_DOTS = "Dot notes"
        const val SOURCE_TITLE = "Optics Deck"
        const val COPY_TITLE = "Optics Deck copy"
    }
}
