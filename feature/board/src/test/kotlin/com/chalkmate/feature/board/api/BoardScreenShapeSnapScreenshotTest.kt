package com.chalkmate.feature.board.api

import androidx.activity.ComponentActivity
import androidx.compose.ui.test.junit4.v2.createAndroidComposeRule
import com.chalkmate.core.designsystem.ChalkmateTheme
import com.chalkmate.core.model.ShapeKind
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
@Config(sdk = [36])
class BoardScreenShapeSnapScreenshotTest {
    @get:Rule
    val composeTestRule = createAndroidComposeRule<ComponentActivity>()

    @Config(qualifiers = "w360dp-h800dp-port-xhdpi")
    @Test
    fun `snap to shape action compact light`() = capture("board_snap_to_shape_light", false, snappedState())

    @Config(qualifiers = "w360dp-h800dp-port-xhdpi")
    @Test
    fun `snap to shape action compact dark`() = capture("board_snap_to_shape_dark", true, snappedState())

    @Config(qualifiers = "w360dp-h800dp-port-xhdpi")
    @Test
    fun `snap unrecognized notice compact light`() =
        capture("board_snap_unrecognized_light", false, unrecognizedState())

    @Config(qualifiers = "w360dp-h800dp-port-xhdpi")
    @Test
    fun `snap unrecognized notice compact dark`() = capture("board_snap_unrecognized_dark", true, unrecognizedState())

    private fun snappedState(): BoardUiState {
        val base = BoardScreenTestFixtures.sampleUiState(isLassoActive = true)
        return base.copy(
            selectedElementIds = listOf(base.currentStrokes.first().id),
            shapeSnapFeedback = ShapeSnapFeedback.Snapped(ShapeKind.RECTANGLE),
        )
    }

    private fun unrecognizedState(): BoardUiState {
        val base = BoardScreenTestFixtures.sampleUiState(isLassoActive = true)
        return base.copy(
            selectedElementIds = listOf(base.currentStrokes.first().id),
            shapeSnapFeedback = ShapeSnapFeedback.Unrecognized,
        )
    }

    private fun capture(name: String, darkTheme: Boolean, state: BoardUiState) {
        composeTestRule.setContent {
            ChalkmateTheme(darkTheme = darkTheme) {
                BoardScreen(uiState = state) { slotState -> TestStrokeCanvasStandIn(slotState) }
            }
        }
        composeTestRule.waitForIdle()
        captureScreenRoboImage(file = File(roborazziSystemPropertyOutputDirectory(), "$name.png"))
    }
}
