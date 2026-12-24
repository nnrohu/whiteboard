package com.chalkmate.feature.board.api

import androidx.activity.ComponentActivity
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsEnabled
import androidx.compose.ui.test.getBoundsInRoot
import androidx.compose.ui.test.isRoot
import androidx.compose.ui.test.junit4.accessibility.enableAccessibilityChecks
import androidx.compose.ui.test.junit4.v2.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.tryPerformAccessibilityChecks
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.chalkmate.core.designsystem.ChalkmateTheme
import com.chalkmate.core.model.ShapeKind
import com.chalkmate.feature.board.R
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import kotlin.test.assertTrue

private const val MIN_TOUCH_TARGET_DP = 48f

@RunWith(AndroidJUnit4::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class BoardScreenShapeSnapUiTest {
    @get:Rule
    val composeTestRule = createAndroidComposeRule<ComponentActivity>()

    @Config(qualifiers = "w360dp-h800dp-port-xhdpi")
    @Test
    fun `single stroke shows 48dp Snap to shape action, hides on multi-select, and announcements pass a11y`() {
        composeTestRule.enableAccessibilityChecks()
        var snapClicked = false
        var darkTheme by mutableStateOf(false)
        val base = BoardScreenTestFixtures.sampleUiState(isLassoActive = true)
        val oneStroke = listOf(base.currentStrokes.first().id)
        val twoStrokes = base.currentStrokes.take(2).map { it.id }
        var state by mutableStateOf(base.copy(selectedElementIds = oneStroke))
        val res = composeTestRule.activity.resources

        composeTestRule.setContent {
            ChalkmateTheme(darkTheme = darkTheme) {
                BoardScreen(
                    uiState = state,
                    onSnapToShape = { snapClicked = true },
                ) { slotState -> TestStrokeCanvasStandIn(slotState) }
            }
        }

        val snapNode = composeTestRule.onNodeWithContentDescription(res.getString(R.string.board_lasso_snap_to_shape))
            .assertIsDisplayed()
            .assertIsEnabled()
        val bounds = snapNode.getBoundsInRoot()
        assertTrue((bounds.right - bounds.left).value >= MIN_TOUCH_TARGET_DP)
        assertTrue((bounds.bottom - bounds.top).value >= MIN_TOUCH_TARGET_DP)
        snapNode.performClick()
        assertTrue(snapClicked)

        // Multi-selection hides Snap to shape.
        state = base.copy(selectedElementIds = twoStrokes)
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithContentDescription(res.getString(R.string.board_lasso_snap_to_shape))
            .assertDoesNotExist()

        val states = listOf(
            base.copy(
                selectedElementIds = oneStroke,
                shapeSnapFeedback = ShapeSnapFeedback.Snapped(ShapeKind.RECTANGLE),
            ),
            base.copy(
                selectedElementIds = oneStroke,
                shapeSnapFeedback = ShapeSnapFeedback.Unrecognized,
            ),
        )
        states.forEach { current ->
            listOf(false, true).forEach { dark ->
                state = current
                darkTheme = dark
                composeTestRule.waitForIdle()
                composeTestRule.onAllNodes(isRoot()).tryPerformAccessibilityChecks()
            }
        }
        composeTestRule.onNodeWithText(res.getString(R.string.board_snap_unrecognized_announcement))
            .assertIsDisplayed()
    }
}
