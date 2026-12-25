package com.chalkmate.feature.autopilot.api

import androidx.activity.ComponentActivity
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.getBoundsInRoot
import androidx.compose.ui.test.isRoot
import androidx.compose.ui.test.junit4.accessibility.enableAccessibilityChecks
import androidx.compose.ui.test.junit4.v2.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.tryPerformAccessibilityChecks
import com.chalkmate.core.designsystem.ChalkmateTheme
import com.chalkmate.feature.autopilot.R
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
@Config(sdk = [36], qualifiers = "w360dp-h960dp-port-xhdpi")
class AutopilotScreenUiTest {
    @get:Rule
    val composeTestRule = createAndroidComposeRule<ComponentActivity>()

    @Test
    fun `preview accessibility checks pass in light and dark themes with 48dp targets`() {
        composeTestRule.enableAccessibilityChecks()
        var darkTheme by mutableStateOf(false)
        val state = AutopilotUiState(
            isConfigured = true,
            prompt = "Explain linear equations",
            phase = AutopilotPhase.PREVIEW,
            previewItems = listOf(
                AutopilotDraftItem("tc_1", AutopilotDraftKind.SET_TITLE, "Linear Equations"),
                AutopilotDraftItem("tc_2", AutopilotDraftKind.ADD_EQUATION, "y = mx + b"),
            ),
        )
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
        val res = composeTestRule.activity.resources
        assertMinTouchTarget(
            composeTestRule.onNodeWithContentDescription(res.getString(R.string.autopilot_action_back)),
        )
        val discard = composeTestRule.onNodeWithText(res.getString(R.string.autopilot_action_discard))
        discard.performScrollTo().assertIsDisplayed()
        assertMinTouchTarget(discard)
        val accept = composeTestRule.onNodeWithText(res.getString(R.string.autopilot_action_accept))
        accept.performScrollTo().assertIsDisplayed()
        assertMinTouchTarget(accept)

        listOf(false, true).forEach { dark ->
            darkTheme = dark
            composeTestRule.waitForIdle()
            composeTestRule.onAllNodes(isRoot()).tryPerformAccessibilityChecks()
        }
    }

    @Test
    fun `clicking Discard and Accept invokes explicit callbacks`() {
        var discards = 0
        var accepts = 0
        var backs = 0
        composeTestRule.setContent {
            ChalkmateTheme(darkTheme = false) {
                AutopilotScreen(
                    uiState = AutopilotUiState(
                        isConfigured = true,
                        prompt = "Linear equations",
                        phase = AutopilotPhase.PREVIEW,
                        previewItems = listOf(
                            AutopilotDraftItem("tc_1", AutopilotDraftKind.ADD_TEXT, "Lesson Overview"),
                        ),
                    ),
                    onPromptChanged = {},
                    onGenerateClick = {},
                    onCancelClick = {},
                    onDiscardClick = { discards++ },
                    onAcceptAndApplyClick = { accepts++ },
                    onBackClick = { backs++ },
                )
            }
        }
        val res = composeTestRule.activity.resources
        composeTestRule.onNodeWithContentDescription(res.getString(R.string.autopilot_action_back)).performClick()
        composeTestRule.onNodeWithText(res.getString(R.string.autopilot_action_discard))
            .performScrollTo()
            .performClick()
        composeTestRule.onNodeWithText(res.getString(R.string.autopilot_action_accept))
            .performScrollTo()
            .performClick()
        assertEquals(1, backs)
        assertEquals(1, discards)
        assertEquals(1, accepts)
    }

    private fun assertMinTouchTarget(node: androidx.compose.ui.test.SemanticsNodeInteraction) {
        val bounds = node.getBoundsInRoot()
        assertTrue((bounds.right - bounds.left).value >= MIN_TOUCH_TARGET_DP)
        assertTrue((bounds.bottom - bounds.top).value >= MIN_TOUCH_TARGET_DP)
    }
}
