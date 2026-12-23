package com.chalkmate.app

import android.Manifest
import android.content.Context
import android.content.pm.PackageManager
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsEnabled
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.junit4.v2.createEmptyComposeRule
import androidx.compose.ui.test.onAllNodesWithContentDescription
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.test.core.app.ActivityScenario
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TestRule
import org.junit.runner.Description
import org.junit.runner.RunWith
import org.junit.runners.model.Statement
import java.io.File
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import com.chalkmate.feature.board.R as BoardR
import com.chalkmate.feature.home.R as HomeR

/**
 * Verifies Navigation 3 restoration across activity recreation on both the Board and Home screens,
 * and checks the app requests no `INTERNET` permission (`S3-12`, `N4`, `SV1`).
 *
 * `scenario.recreate()` is a configuration-change recreate in the same process. Real process death
 * (background kill, then restore from saved state) is covered by `ProcessDeathE2eTest` in `:e2e`.
 */
@RunWith(AndroidJUnit4::class)
class MainActivityProcessDeathTest {
    @get:Rule
    val cleanState: TestRule = object : TestRule {
        override fun apply(base: Statement, description: Description): Statement = object : Statement() {
            override fun evaluate() {
                val context = ApplicationProvider.getApplicationContext<Context>()
                context.databaseList().forEach(context::deleteDatabase)
                File(context.filesDir, "datastore").deleteRecursively()
                base.evaluate()
            }
        }
    }

    @get:Rule
    val composeTestRule = createEmptyComposeRule()

    @Test
    fun appDoesNotRequestInternetPermission() {
        val context = ApplicationProvider.getApplicationContext<Context>()

        @Suppress("DEPRECATION")
        val info = context.packageManager.getPackageInfo(
            context.packageName,
            PackageManager.GET_PERMISSIONS,
        )
        val permissions = info.requestedPermissions?.toSet().orEmpty()
        assertFalse(Manifest.permission.INTERNET in permissions, "Chalkmate must remain offline-only (SV1)")
    }

    @Test
    fun recreationAndColdRestartRestoreBoardAndHomeScreens() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val allBoardsDesc = context.getString(BoardR.string.board_action_all_boards)
        val boardsTitle = context.getString(HomeR.string.home_title)

        // First launch creates a board and opens it directly (`N1`).
        ActivityScenario.launch(MainActivity::class.java).use { scenario ->
            composeTestRule.waitUntil(WAIT_TIMEOUT_MS) {
                composeTestRule.onAllNodesWithContentDescription(allBoardsDesc)
                    .fetchSemanticsNodes().isNotEmpty()
            }
            composeTestRule.onNodeWithContentDescription(allBoardsDesc).assertIsDisplayed()

            // Simulate state save + recreate on Board screen (`N4`).
            scenario.recreate()
            composeTestRule.waitUntil(WAIT_TIMEOUT_MS) {
                composeTestRule.onAllNodesWithContentDescription(allBoardsDesc)
                    .fetchSemanticsNodes().isNotEmpty()
            }
            composeTestRule.onNodeWithContentDescription(allBoardsDesc).assertIsDisplayed()

            // Navigate to Home via 'All boards' (`N2`).
            composeTestRule.onNodeWithContentDescription(allBoardsDesc).performClick()
            composeTestRule.waitUntil(WAIT_TIMEOUT_MS) {
                composeTestRule.onAllNodesWithText(boardsTitle)
                    .fetchSemanticsNodes().isNotEmpty()
            }
            composeTestRule.onNodeWithText(boardsTitle).assertIsDisplayed()

            // Simulate state save + recreate on Home screen (`N4`).
            scenario.recreate()
            composeTestRule.waitUntil(WAIT_TIMEOUT_MS) {
                composeTestRule.onAllNodesWithText(boardsTitle)
                    .fetchSemanticsNodes().isNotEmpty()
            }
            composeTestRule.onNodeWithText(boardsTitle).assertIsDisplayed()
        }

        // Fresh Activity launch after leaving on Home opens Home directly (`N1` start rules).
        ActivityScenario.launch(MainActivity::class.java).use {
            composeTestRule.waitUntil(WAIT_TIMEOUT_MS) {
                composeTestRule.onAllNodesWithText(boardsTitle)
                    .fetchSemanticsNodes().isNotEmpty()
            }
            composeTestRule.onNodeWithText(boardsTitle).assertIsDisplayed()
        }
    }

    @Test
    fun zoomAndPanSurviveActivityRecreation() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val zoomInDesc = context.getString(BoardR.string.board_zoom_in)
        val fitDesc = context.getString(BoardR.string.board_zoom_fit)
        val moveRightDesc = context.getString(BoardR.string.board_move_right)
        val moveLeftDesc = context.getString(BoardR.string.board_move_left)

        ActivityScenario.launch(MainActivity::class.java).use { scenario ->
            composeTestRule.waitUntil(WAIT_TIMEOUT_MS) {
                composeTestRule.onAllNodesWithContentDescription(zoomInDesc)
                    .fetchSemanticsNodes().isNotEmpty()
            }
            // Step 100% -> 150% -> 200%, then pan right until reaching the right edge.
            composeTestRule.onNodeWithContentDescription(zoomInDesc).performScrollTo().performClick()
            composeTestRule.onNodeWithContentDescription(zoomInDesc).performScrollTo().performClick()
            composeTestRule.waitUntil(WAIT_TIMEOUT_MS) {
                composeTestRule.onAllNodesWithContentDescription(moveRightDesc)
                    .fetchSemanticsNodes().isNotEmpty()
            }
            composeTestRule.onNodeWithContentDescription(moveRightDesc).performClick()
            composeTestRule.onNodeWithContentDescription(moveRightDesc).performClick()
            composeTestRule.waitForIdle()
            composeTestRule.onNodeWithContentDescription(moveLeftDesc).assertIsEnabled()
            composeTestRule.onNodeWithContentDescription(moveRightDesc).assertIsNotEnabled()
            val expectedState = context.getString(BoardR.string.board_zoom_state, 200)
            assertEquals(
                expectedState,
                composeTestRule.onNodeWithContentDescription(fitDesc)
                    .fetchSemanticsNode().config[SemanticsProperties.StateDescription],
            )

            // Recreate Activity (simulates rotation / saved-state restore) and verify zoom & pan persist.
            scenario.recreate()
            composeTestRule.waitUntil(WAIT_TIMEOUT_MS) {
                composeTestRule.onAllNodesWithContentDescription(moveLeftDesc)
                    .fetchSemanticsNodes().isNotEmpty()
            }
            assertEquals(
                expectedState,
                composeTestRule.onNodeWithContentDescription(fitDesc)
                    .fetchSemanticsNode().config[SemanticsProperties.StateDescription],
            )
            composeTestRule.onNodeWithContentDescription(moveLeftDesc).assertIsEnabled()
            composeTestRule.onNodeWithContentDescription(moveRightDesc).assertIsNotEnabled()
        }
    }

    private companion object {
        const val WAIT_TIMEOUT_MS = 10_000L
    }
}
