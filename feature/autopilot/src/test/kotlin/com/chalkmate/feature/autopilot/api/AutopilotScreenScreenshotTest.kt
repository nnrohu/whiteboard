package com.chalkmate.feature.autopilot.api

import androidx.activity.ComponentActivity
import androidx.compose.ui.test.junit4.v2.createAndroidComposeRule
import com.chalkmate.core.designsystem.ChalkmateTheme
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
class AutopilotScreenScreenshotTest {
    @get:Rule
    val composeTestRule = createAndroidComposeRule<ComponentActivity>()

    @Config(qualifiers = "w360dp-h960dp-port-xhdpi")
    @Test
    fun `autopilot offline light`() = capture(
        name = "autopilot_offline_light",
        darkTheme = false,
        state = AutopilotUiState(isConfigured = false),
    )

    @Config(qualifiers = "w360dp-h960dp-port-xhdpi")
    @Test
    fun `autopilot offline dark`() = capture(
        name = "autopilot_offline_dark",
        darkTheme = true,
        state = AutopilotUiState(isConfigured = false),
    )

    @Config(qualifiers = "w360dp-h960dp-port-xhdpi")
    @Test
    fun `autopilot preview light`() = capture(
        name = "autopilot_preview_light",
        darkTheme = false,
        state = samplePreviewState(),
    )

    @Config(qualifiers = "w360dp-h960dp-port-xhdpi")
    @Test
    fun `autopilot preview dark`() = capture(
        name = "autopilot_preview_dark",
        darkTheme = true,
        state = samplePreviewState(),
    )

    private fun samplePreviewState() = AutopilotUiState(
        isConfigured = true,
        prompt = "Explain linear equations to grade 8",
        phase = AutopilotPhase.PREVIEW,
        previewItems = listOf(
            AutopilotDraftItem("tc_1", AutopilotDraftKind.SET_TITLE, "Linear Equations"),
            AutopilotDraftItem("tc_2", AutopilotDraftKind.ADD_TEXT, "Lesson Overview: Slope and intercept"),
            AutopilotDraftItem("tc_3", AutopilotDraftKind.ADD_SHAPE, "line"),
            AutopilotDraftItem("tc_4", AutopilotDraftKind.ADD_EQUATION, "y = mx + b"),
        ),
    )

    private fun capture(name: String, darkTheme: Boolean, state: AutopilotUiState) {
        composeTestRule.setContent {
            ChalkmateTheme(darkTheme = darkTheme) {
                AutopilotScreen(
                    uiState = state,
                    onPromptChanged = {},
                    onGenerateClick = {},
                    onCancelClick = {},
                    onDiscardClick = {},
                    onAcceptAndApplyClick = {},
                    onBackClick = {},
                )
            }
        }
        composeTestRule.waitForIdle()
        captureScreenRoboImage(
            file = File(roborazziSystemPropertyOutputDirectory(), "$name.png"),
        )
    }
}
