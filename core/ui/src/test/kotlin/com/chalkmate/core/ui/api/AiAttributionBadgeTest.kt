package com.chalkmate.core.ui.api

import androidx.activity.ComponentActivity
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Surface
import androidx.compose.ui.Modifier
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.isRoot
import androidx.compose.ui.test.junit4.accessibility.enableAccessibilityChecks
import androidx.compose.ui.test.junit4.v2.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.tryPerformAccessibilityChecks
import com.chalkmate.core.designsystem.ChalkmateDimensions
import com.chalkmate.core.designsystem.ChalkmateTheme
import com.chalkmate.core.ui.R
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
@Config(sdk = [36], qualifiers = "w240dp-h120dp-port-xhdpi")
class AiAttributionBadgeTest {
    @get:Rule
    val composeTestRule = createAndroidComposeRule<ComponentActivity>()

    @Test
    fun `ai badge light`() = verifyAndCapture("core_ui_ai_badge_light", false)

    @Test
    fun `ai badge dark`() = verifyAndCapture("core_ui_ai_badge_dark", true)

    private fun verifyAndCapture(name: String, darkTheme: Boolean) {
        composeTestRule.enableAccessibilityChecks()
        composeTestRule.setContent {
            ChalkmateTheme(darkTheme = darkTheme) {
                Surface {
                    Box(modifier = Modifier.padding(ChalkmateDimensions.BarPadding)) {
                        AiAttributionBadge()
                    }
                }
            }
        }
        val description = composeTestRule.activity.getString(R.string.ui_ai_attribution_description)
        composeTestRule.onNodeWithContentDescription(description).assertIsDisplayed()
        composeTestRule.onAllNodes(isRoot()).tryPerformAccessibilityChecks()
        captureScreenRoboImage(file = File(roborazziSystemPropertyOutputDirectory(), "$name.png"))
    }
}
