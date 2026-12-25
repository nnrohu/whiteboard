package com.chalkmate.feature.board.api

import androidx.activity.ComponentActivity
import androidx.compose.ui.test.junit4.v2.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import com.chalkmate.core.designsystem.ChalkmateTheme
import com.chalkmate.feature.board.R
import com.github.takahirom.roborazzi.ExperimentalRoborazziApi
import com.github.takahirom.roborazzi.captureScreenRoboImage
import com.github.takahirom.roborazzi.roborazziSystemPropertyOutputDirectory
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import java.io.File

@OptIn(ExperimentalRoborazziApi::class)
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [36], qualifiers = "w360dp-h800dp-port-xhdpi")
class BoardScreenInsertRotateScreenshotTest {
    @get:Rule
    val composeTestRule = createAndroidComposeRule<ComponentActivity>()

    @Test
    fun `compact insert menu open light`() = captureInsertMenu("board_insert_menu_light", false)

    @Test
    fun `compact insert menu open dark`() = captureInsertMenu("board_insert_menu_dark", true)

    @Test
    fun `lasso rotate controls light`() = captureRotate("board_lasso_rotate_light", false)

    @Test
    fun `lasso rotate controls dark`() = captureRotate("board_lasso_rotate_dark", true)

    @Test
    fun `compact arrange menu open light`() = captureArrangeMenu("board_arrange_menu_light", false)

    @Test
    fun `compact arrange menu open dark`() = captureArrangeMenu("board_arrange_menu_dark", true)

    private fun captureInsertMenu(name: String, darkTheme: Boolean) {
        composeTestRule.setContent {
            ChalkmateTheme(darkTheme = darkTheme) {
                BoardScreen(uiState = BoardScreenTestFixtures.sampleUiState()) { slotState ->
                    TestStrokeCanvasStandIn(slotState)
                }
            }
        }
        val res = composeTestRule.activity.resources
        composeTestRule.onNodeWithContentDescription(res.getString(R.string.board_action_insert_menu))
            .performScrollTo()
            .performClick()
        composeTestRule.waitForIdle()
        captureScreenRoboImage(file = File(roborazziSystemPropertyOutputDirectory(), "$name.png"))
    }

    private fun captureRotate(name: String, darkTheme: Boolean) {
        val base = BoardScreenTestFixtures.sampleUiState(isLassoActive = true)
        val rotated = base.currentStrokes.first().copy(rotation = 30.0)
        val page = base.currentPage!!.copy(elements = listOf(rotated) + base.currentPage.elements.drop(1))
        val state = base.copy(
            pages = base.pages.map { if (it.id == page.id) page else it },
            currentPage = page,
            selectedElementIds = listOf(rotated.id),
            rotationFeedback = RotationFeedback.Rotated(30),
        )
        composeTestRule.setContent {
            ChalkmateTheme(darkTheme = darkTheme) {
                BoardScreen(uiState = state) { slotState -> TestStrokeCanvasStandIn(slotState) }
            }
        }
        composeTestRule.waitForIdle()
        captureScreenRoboImage(file = File(roborazziSystemPropertyOutputDirectory(), "$name.png"))
    }

    private fun captureArrangeMenu(name: String, darkTheme: Boolean) {
        val base = BoardScreenTestFixtures.sampleUiState(isLassoActive = true)
        val rotated = base.currentStrokes.first().copy(rotation = 30.0)
        val page = base.currentPage!!.copy(elements = listOf(rotated) + base.currentPage.elements.drop(1))
        val state = base.copy(
            pages = base.pages.map { if (it.id == page.id) page else it },
            currentPage = page,
            selectedElementIds = listOf(rotated.id),
        )
        composeTestRule.setContent {
            ChalkmateTheme(darkTheme = darkTheme) {
                BoardScreen(uiState = state) { slotState -> TestStrokeCanvasStandIn(slotState) }
            }
        }
        val res = composeTestRule.activity.resources
        composeTestRule.onNodeWithContentDescription(res.getString(R.string.board_lasso_arrange))
            .performScrollTo()
            .performClick()
        composeTestRule.waitForIdle()
        captureScreenRoboImage(file = File(roborazziSystemPropertyOutputDirectory(), "$name.png"))
    }
}
