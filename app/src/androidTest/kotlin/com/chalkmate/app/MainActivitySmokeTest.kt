package com.chalkmate.app

import android.content.Context
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsEnabled
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.assertIsNotSelected
import androidx.compose.ui.test.assertIsSelected
import androidx.compose.ui.test.junit4.v2.createAndroidComposeRule
import androidx.compose.ui.test.onAllNodesWithContentDescription
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performTouchInput
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import org.junit.Rule
import org.junit.Test
import org.junit.rules.RuleChain
import org.junit.rules.TestRule
import org.junit.runner.Description
import org.junit.runner.RunWith
import org.junit.runners.model.Statement
import java.io.File
import kotlin.test.assertTrue
import com.chalkmate.feature.board.R as BoardR

@RunWith(AndroidJUnit4::class)
class MainActivitySmokeTest {
    private val composeTestRule = createAndroidComposeRule<MainActivity>()

    @get:Rule
    val ruleChain: RuleChain = RuleChain.outerRule(CleanAppStateRule()).around(composeTestRule)

    @Test
    fun cleanInstallLaunchesIntoEmptyBoardWithOnePageAndLiveInkSurface() {
        composeTestRule.waitUntil(WAIT_TIMEOUT_MS) {
            composeTestRule.activity.fullyDrawnReporter.isFullyDrawnReported
        }
        composeTestRule.waitForIdle()

        val res = composeTestRule.activity.resources
        composeTestRule.onNodeWithText(res.getString(BoardR.string.board_page_counter, 1, 1))
            .assertIsDisplayed()

        val emptyPageDesc = res.getQuantityString(BoardR.plurals.board_page_area_description, 0, 1, 1, 0)
        val pageArea = composeTestRule.onNodeWithContentDescription(emptyPageDesc)
        pageArea.assertIsDisplayed()

        composeTestRule.onNodeWithContentDescription(res.getString(BoardR.string.board_tool_pen))
            .assertIsSelected()
        composeTestRule.onNodeWithContentDescription(res.getString(BoardR.string.board_tool_highlighter))
            .assertIsNotSelected()
        composeTestRule.onNodeWithContentDescription(res.getString(BoardR.string.board_tool_eraser))
            .assertIsNotSelected()

        composeTestRule.onNodeWithContentDescription(res.getString(BoardR.string.board_action_undo))
            .assertIsNotEnabled()
        composeTestRule.onNodeWithContentDescription(res.getString(BoardR.string.board_action_redo))
            .assertIsNotEnabled()
        composeTestRule.onNodeWithContentDescription(res.getString(BoardR.string.board_page_previous))
            .assertIsNotEnabled()
        composeTestRule.onNodeWithContentDescription(res.getString(BoardR.string.board_page_next))
            .assertIsNotEnabled()
        composeTestRule.onNodeWithContentDescription(res.getString(BoardR.string.board_page_add_description, 1))
            .assertIsEnabled()

        assertTrue(composeTestRule.activity.fullyDrawnReporter.isFullyDrawnReported)

        // Verify InkDrawingSurface is wired into BoardRoute end-to-end through Room & BoardViewModel.
        pageArea.performTouchInput {
            down(Offset(width * STROKE_START_X_FRACTION, centerY))
            moveTo(Offset(centerX, centerY))
            moveTo(Offset(width * STROKE_END_X_FRACTION, centerY))
            up()
        }

        val oneItemDesc = res.getQuantityString(BoardR.plurals.board_page_area_description, 1, 1, 1, 1)
        composeTestRule.waitUntil(WAIT_TIMEOUT_MS) {
            composeTestRule.onAllNodesWithContentDescription(oneItemDesc)
                .fetchSemanticsNodes()
                .isNotEmpty()
        }
        composeTestRule.onNodeWithContentDescription(oneItemDesc).assertIsDisplayed()
        composeTestRule.onNodeWithContentDescription(res.getString(BoardR.string.board_action_undo))
            .assertIsEnabled()
    }

    private companion object {
        const val WAIT_TIMEOUT_MS = 10_000L
        const val STROKE_START_X_FRACTION = 0.25f
        const val STROKE_END_X_FRACTION = 0.75f
    }
}

private class CleanAppStateRule : TestRule {
    override fun apply(base: Statement, description: Description): Statement = object : Statement() {
        override fun evaluate() {
            val context = ApplicationProvider.getApplicationContext<Context>()
            context.databaseList().forEach(context::deleteDatabase)
            File(context.filesDir, "datastore").deleteRecursively()
            base.evaluate()
        }
    }
}
