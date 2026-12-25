package com.chalkmate.feature.board.api

import androidx.activity.ComponentActivity
import androidx.compose.ui.test.junit4.v2.createAndroidComposeRule
import com.chalkmate.core.designsystem.ChalkmateTheme
import com.chalkmate.core.domain.api.HandwritingLanguage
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
class BoardScreenHandwritingScreenshotTest {
    @get:Rule
    val composeTestRule = createAndroidComposeRule<ComponentActivity>()

    @Config(qualifiers = "w360dp-h800dp-port-xhdpi")
    @Test
    fun `convert to text action compact light`() = capture("board_convert_to_text_light", false, convertedState())

    @Config(qualifiers = "w360dp-h800dp-port-xhdpi")
    @Test
    fun `convert to text action compact dark`() = capture("board_convert_to_text_dark", true, convertedState())

    @Config(qualifiers = "w360dp-h800dp-port-xhdpi")
    @Test
    fun `handwriting model missing prompt compact light`() =
        capture("board_handwriting_model_missing_light", false, missingModelState())

    @Config(qualifiers = "w360dp-h800dp-port-xhdpi")
    @Test
    fun `handwriting model missing prompt compact dark`() =
        capture("board_handwriting_model_missing_dark", true, missingModelState())

    @Config(qualifiers = "w360dp-h800dp-port-xhdpi")
    @Test
    fun `handwriting checking pill compact light`() =
        capture("board_handwriting_checking_light", false, checkingState())

    @Config(qualifiers = "w360dp-h800dp-port-xhdpi")
    @Test
    fun `handwriting checking pill compact dark`() = capture("board_handwriting_checking_dark", true, checkingState())

    private fun convertedState(): BoardUiState {
        val base = BoardScreenTestFixtures.sampleUiState(isLassoActive = true)
        return base.copy(
            selectedElementIds = base.currentStrokes.take(2).map { it.id },
            handwritingFeedback = HandwritingFeedback.Converted,
        )
    }

    private fun missingModelState(): BoardUiState {
        val base = BoardScreenTestFixtures.sampleUiState(isLassoActive = true)
        return base.copy(
            selectedElementIds = base.currentStrokes.take(2).map { it.id },
            handwritingFeedback = HandwritingFeedback.ModelNotDownloaded(HandwritingLanguage.HINDI),
        )
    }

    private fun checkingState(): BoardUiState {
        val base = BoardScreenTestFixtures.sampleUiState(isLassoActive = true)
        return base.copy(
            selectedElementIds = base.currentStrokes.take(2).map { it.id },
            isCheckingHandwritingModel = true,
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
