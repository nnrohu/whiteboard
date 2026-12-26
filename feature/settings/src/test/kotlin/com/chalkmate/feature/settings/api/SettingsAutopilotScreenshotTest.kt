package com.chalkmate.feature.settings.api

import androidx.activity.ComponentActivity
import androidx.compose.ui.test.junit4.v2.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performScrollTo
import com.chalkmate.core.designsystem.ChalkmateTheme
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
@Config(sdk = [36], qualifiers = "w360dp-h960dp-port-xhdpi")
class SettingsAutopilotScreenshotTest {
    @get:Rule
    val composeTestRule = createAndroidComposeRule<ComponentActivity>()

    @Test
    fun `autopilot gateway settings light`() = capture("settings_autopilot_light", false)

    @Test
    fun `autopilot gateway settings dark`() = capture("settings_autopilot_dark", true)

    private fun capture(name: String, darkTheme: Boolean) {
        val state = SettingsUiState(
            isLoaded = true,
            gatewayBaseUrl = "https://gateway.example.com",
            gatewayUrlInput = "https://gateway.example.com",
            gatewaySaveStatus = GatewaySaveStatus.SAVED,
            gatewayHealthProvider = "gemini",
            gatewayHealthSchemaVersion = "1.1",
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
        val res = composeTestRule.activity.resources
        composeTestRule.onNodeWithText(
            res.getString(R.string.settings_autopilot_gateway_health_ok, "gemini", "1.1"),
        ).performScrollTo()
        composeTestRule.waitForIdle()
        captureScreenRoboImage(file = File(roborazziSystemPropertyOutputDirectory(), "$name.png"))
    }
}
