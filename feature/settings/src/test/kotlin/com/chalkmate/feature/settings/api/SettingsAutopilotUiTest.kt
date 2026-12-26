package com.chalkmate.feature.settings.api

import androidx.activity.ComponentActivity
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.assert
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsEnabled
import androidx.compose.ui.test.getBoundsInRoot
import androidx.compose.ui.test.isRoot
import androidx.compose.ui.test.junit4.accessibility.enableAccessibilityChecks
import androidx.compose.ui.test.junit4.v2.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.tryPerformAccessibilityChecks
import com.chalkmate.core.designsystem.ChalkmateTheme
import com.chalkmate.feature.settings.R
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import kotlin.test.assertEquals
import kotlin.test.assertTrue

private const val MIN_TOUCH_TARGET_DP = 48f

@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [36], qualifiers = "w360dp-h1200dp-port-xhdpi")
class SettingsAutopilotUiTest {
    @get:Rule
    val composeTestRule = createAndroidComposeRule<ComponentActivity>()

    @Test
    fun `gateway URL buttons meet 48dp, announce politely, and pass a11y light and dark`() {
        composeTestRule.enableAccessibilityChecks()
        var darkTheme by mutableStateOf(false)
        var saveClicks = 0
        var testClicks = 0
        var clearClicks = 0
        var state by mutableStateOf(
            SettingsUiState(
                isLoaded = true,
                gatewayBaseUrl = "https://gateway.example.com",
                gatewayUrlInput = "https://gateway.example.com",
            ),
        )
        val res = composeTestRule.activity.resources

        composeTestRule.setContent {
            ChalkmateTheme(darkTheme = darkTheme) {
                SettingsScreen(
                    uiState = state,
                    onThemeModeSelected = {},
                    onDefaultBackgroundSelected = {},
                    onStylusOnlyChanged = {},
                    onBackClick = {},
                    onSaveGatewayUrl = {
                        saveClicks++
                        state = state.copy(gatewaySaveStatus = GatewaySaveStatus.SAVED)
                    },
                    onTestGatewayConnection = {
                        testClicks++
                        state = state.copy(gatewayHealthProvider = "gemini", gatewayHealthSchemaVersion = "1.1")
                    },
                    onClearGatewayUrl = {
                        clearClicks++
                        state = state.copy(
                            gatewayBaseUrl = null,
                            gatewayUrlInput = "",
                            gatewaySaveStatus = GatewaySaveStatus.CLEARED,
                            gatewayHealthProvider = null,
                            gatewayHealthSchemaVersion = null,
                        )
                    },
                )
            }
        }

        assertMinTouchTargetEnabled(res.getString(R.string.settings_autopilot_gateway_save)).performClick()
        assertEquals(1, saveClicks)
        assertPoliteLiveText(res.getString(R.string.settings_autopilot_gateway_saved))

        assertMinTouchTargetEnabled(res.getString(R.string.settings_autopilot_gateway_test)).performClick()
        assertEquals(1, testClicks)
        assertPoliteLiveText(res.getString(R.string.settings_autopilot_gateway_health_ok, "gemini", "1.1"))

        assertMinTouchTargetEnabled(res.getString(R.string.settings_autopilot_gateway_clear)).performClick()
        assertEquals(1, clearClicks)

        listOf(false, true).forEach { dark ->
            darkTheme = dark
            composeTestRule.waitForIdle()
            composeTestRule.onAllNodes(isRoot()).tryPerformAccessibilityChecks()
        }
    }

    private fun assertMinTouchTargetEnabled(label: String) = composeTestRule.onNodeWithText(label)
        .performScrollTo()
        .assertIsEnabled()
        .also { node ->
            val bounds = node.getBoundsInRoot()
            assertTrue((bounds.bottom - bounds.top).value >= MIN_TOUCH_TARGET_DP)
        }

    private fun assertPoliteLiveText(text: String) {
        composeTestRule.onNodeWithText(text)
            .performScrollTo()
            .assertIsDisplayed()
            .assert(SemanticsMatcher.expectValue(SemanticsProperties.LiveRegion, LiveRegionMode.Polite))
    }
}
