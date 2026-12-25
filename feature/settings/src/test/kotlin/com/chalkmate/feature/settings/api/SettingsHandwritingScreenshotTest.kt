package com.chalkmate.feature.settings.api

import androidx.activity.ComponentActivity
import androidx.compose.ui.test.junit4.v2.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performScrollTo
import com.chalkmate.core.designsystem.ChalkmateTheme
import com.chalkmate.core.domain.api.HandwritingLanguage
import com.chalkmate.core.domain.api.HandwritingModelState
import com.chalkmate.feature.settings.R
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
@Config(sdk = [36], qualifiers = "w360dp-h1000dp-port-xhdpi")
class SettingsHandwritingScreenshotTest {
    @get:Rule
    val composeTestRule = createAndroidComposeRule<ComponentActivity>()

    @Test
    fun `settings handwriting light`() = capture("settings_handwriting_light", false, defaultStates())

    @Test
    fun `settings handwriting dark`() = capture("settings_handwriting_dark", true, defaultStates())

    @Test
    fun `settings handwriting checking light`() =
        capture("settings_handwriting_checking_light", false, checkingStates())

    @Test
    fun `settings handwriting checking dark`() = capture("settings_handwriting_checking_dark", true, checkingStates())

    private fun defaultStates(): Map<HandwritingLanguage, HandwritingModelState> = mapOf(
        HandwritingLanguage.ENGLISH to HandwritingModelState.Ready,
        HandwritingLanguage.HINDI to HandwritingModelState.DownloadFailed,
    )

    private fun checkingStates(): Map<HandwritingLanguage, HandwritingModelState> = mapOf(
        HandwritingLanguage.ENGLISH to HandwritingModelState.Checking,
        HandwritingLanguage.HINDI to HandwritingModelState.NotDownloaded,
    )

    private fun capture(name: String, darkTheme: Boolean, models: Map<HandwritingLanguage, HandwritingModelState>) {
        val state = SettingsUiState(
            isLoaded = true,
            handwritingLanguage = HandwritingLanguage.HINDI,
            handwritingModels = models,
        )
        composeTestRule.setContent {
            ChalkmateTheme(darkTheme = darkTheme) {
                SettingsScreen(
                    uiState = state,
                    onThemeModeSelected = {},
                    onDefaultBackgroundSelected = {},
                    onStylusOnlyChanged = {},
                    onBackClick = {},
                )
            }
        }
        composeTestRule.onNodeWithText(
            composeTestRule.activity.getString(R.string.settings_privacy_offline_note),
        ).performScrollTo()
        composeTestRule.waitForIdle()
        captureScreenRoboImage(file = File(roborazziSystemPropertyOutputDirectory(), "$name.png"))
    }
}
