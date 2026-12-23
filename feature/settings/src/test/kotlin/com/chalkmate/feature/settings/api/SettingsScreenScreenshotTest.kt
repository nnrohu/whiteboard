package com.chalkmate.feature.settings.api

import androidx.activity.ComponentActivity
import androidx.compose.ui.test.junit4.v2.createAndroidComposeRule
import com.chalkmate.core.designsystem.ChalkmateTheme
import com.chalkmate.core.domain.api.ThemeMode
import com.chalkmate.core.model.PageBackground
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
class SettingsScreenScreenshotTest {
    @get:Rule
    val composeTestRule = createAndroidComposeRule<ComponentActivity>()

    @Config(qualifiers = "w360dp-h960dp-port-xhdpi")
    @Test
    fun `settings light`() = capture(
        name = "settings_light",
        darkTheme = false,
        state = SettingsUiState(
            isLoaded = true,
            themeMode = ThemeMode.SYSTEM,
            defaultPageBackground = PageBackground.PLAIN,
            stylusOnly = false,
        ),
    )

    @Config(qualifiers = "w360dp-h960dp-port-xhdpi")
    @Test
    fun `settings dark`() = capture(
        name = "settings_dark",
        darkTheme = true,
        state = SettingsUiState(
            isLoaded = true,
            themeMode = ThemeMode.DARK,
            defaultPageBackground = PageBackground.GRID,
            stylusOnly = true,
        ),
    )

    private fun capture(name: String, darkTheme: Boolean, state: SettingsUiState) {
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
        composeTestRule.waitForIdle()
        captureScreenRoboImage(
            file = File(roborazziSystemPropertyOutputDirectory(), "$name.png"),
        )
    }
}
