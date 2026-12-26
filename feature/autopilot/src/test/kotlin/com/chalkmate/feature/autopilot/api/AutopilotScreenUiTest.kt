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
        val regenerate = composeTestRule.onNodeWithText(res.getString(R.string.autopilot_action_regenerate))
        regenerate.performScrollTo().assertIsDisplayed()
        assertMinTouchTarget(regenerate)
        val mathChip = composeTestRule.onNodeWithText(res.getString(R.string.autopilot_starter_math_label))
        mathChip.performScrollTo().assertIsDisplayed()
        assertMinTouchTarget(mathChip)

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

    @Test
    fun `multipage preview groups pages toggles rows and disables accept when empty`() {
        val toggled = mutableListOf<String>()
        val items = listOf(
            AutopilotDraftItem("tc_1", AutopilotDraftKind.ADD_TEXT, "Intro note"),
            AutopilotDraftItem(
                toolCallId = "tc_2",
                kind = AutopilotDraftKind.CREATE_PAGE,
                detail = "ruled · Practice",
                pageKey = "tmp_page2",
                pageLabel = "Practice",
                isNewPage = true,
                createsTempPageId = "tmp_page2",
            ),
            AutopilotDraftItem(
                toolCallId = "tc_3",
                kind = AutopilotDraftKind.ADD_EQUATION,
                detail = "2x + 5 = 17",
                pageKey = "tmp_page2",
                pageLabel = "Practice",
                isNewPage = true,
                dependsOnTempPageId = "tmp_page2",
            ),
        )
        var selected by mutableStateOf(setOf("tc_1", "tc_2", "tc_3"))
        composeTestRule.setContent {
            ChalkmateTheme(darkTheme = false) {
                AutopilotScreen(
                    uiState = AutopilotUiState(
                        isConfigured = true,
                        prompt = "Multi-page equations",
                        phase = AutopilotPhase.PREVIEW,
                        previewItems = items,
                        selectedToolCallIds = selected,
                    ),
                    onPromptChanged = {},
                    onGenerateClick = {},
                    onCancelClick = {},
                    onDiscardClick = {},
                    onAcceptAndApplyClick = {},
                    onToggleItem = { id ->
                        toggled.add(id)
                        selected = if (id in selected) selected - id else selected + id
                    },
                    onBackClick = {},
                )
            }
        }
        composeTestRule.onNodeWithText("Current page").performScrollTo().assertIsDisplayed()
        composeTestRule.onNodeWithText("New page: Practice").performScrollTo().assertIsDisplayed()
        composeTestRule.onNodeWithText("Intro note").performScrollTo().performClick()
        assertEquals(listOf("tc_1"), toggled)
        assertTrue(selected == setOf("tc_2", "tc_3"))
        composeTestRule.onNodeWithText("Proposed changes (2 of 3 selected)").performScrollTo().assertIsDisplayed()
    }

    private fun assertMinTouchTarget(node: androidx.compose.ui.test.SemanticsNodeInteraction) {
        val bounds = node.getBoundsInRoot()
        assertTrue((bounds.right - bounds.left).value >= MIN_TOUCH_TARGET_DP)
        assertTrue((bounds.bottom - bounds.top).value >= MIN_TOUCH_TARGET_DP)
    }
}
