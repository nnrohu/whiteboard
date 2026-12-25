package com.chalkmate.feature.board.api

import androidx.activity.ComponentActivity
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsEnabled
import androidx.compose.ui.test.getBoundsInRoot
import androidx.compose.ui.test.isRoot
import androidx.compose.ui.test.junit4.accessibility.enableAccessibilityChecks
import androidx.compose.ui.test.junit4.v2.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.tryPerformAccessibilityChecks
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.chalkmate.core.designsystem.ChalkmateTheme
import com.chalkmate.core.domain.api.HandwritingLanguage
import com.chalkmate.core.model.Bounds
import com.chalkmate.core.model.ColorToken
import com.chalkmate.core.model.Element
import com.chalkmate.core.model.ElementId
import com.chalkmate.core.model.ShapeKind
import com.chalkmate.core.model.ShapeStyle
import com.chalkmate.feature.board.R
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import kotlin.test.assertTrue

private const val MIN_TOUCH_TARGET_DP = 48f

@RunWith(AndroidJUnit4::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class BoardScreenHandwritingUiTest {
    @get:Rule
    val composeTestRule = createAndroidComposeRule<ComponentActivity>()

    @Config(qualifiers = "w360dp-h800dp-port-xhdpi")
    @Test
    fun `pure stroke selection shows 48dp Convert to text and hides on mixed or non-stroke selection`() {
        composeTestRule.enableAccessibilityChecks()
        var convertClicked = false
        val base = BoardScreenTestFixtures.sampleUiState(isLassoActive = true)
        val page = base.currentPage!!
        val shape = sampleShape()
        val twoStrokes = base.currentStrokes.take(2).map { it.id }
        val withShape = base.copy(
            pages = base.pages.map { if (it.id == page.id) page.copy(elements = page.elements + shape) else it },
            currentPage = page.copy(elements = page.elements + shape),
        )
        var state by mutableStateOf(base.copy(selectedElementIds = twoStrokes))
        val res = composeTestRule.activity.resources

        composeTestRule.setContent {
            ChalkmateTheme {
                BoardScreen(
                    uiState = state,
                    onConvertToText = { convertClicked = true },
                ) { slotState -> TestStrokeCanvasStandIn(slotState) }
            }
        }

        val convertNode = composeTestRule
            .onNodeWithContentDescription(res.getString(R.string.board_lasso_convert_to_text))
            .assertIsDisplayed()
            .assertIsEnabled()
        assertMinTouchTarget(convertNode.getBoundsInRoot())
        convertNode.performClick()
        assertTrue(convertClicked)

        state = withShape.copy(selectedElementIds = twoStrokes + shape.id)
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithContentDescription(res.getString(R.string.board_lasso_convert_to_text))
            .assertDoesNotExist()
        state = withShape.copy(selectedElementIds = listOf(shape.id))
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithContentDescription(res.getString(R.string.board_lasso_convert_to_text))
            .assertDoesNotExist()
    }

    @Config(qualifiers = "w360dp-h800dp-port-xhdpi")
    @Test
    fun `missing model prompt opens Settings and all handwriting announcements pass light and dark a11y`() {
        composeTestRule.enableAccessibilityChecks()
        var settingsClicked = false
        var feedbackCleared = false
        var darkTheme by mutableStateOf(false)
        val base = BoardScreenTestFixtures.sampleUiState(isLassoActive = true)
        val twoStrokes = base.currentStrokes.take(2).map { it.id }
        var state by mutableStateOf(
            base.copy(
                selectedElementIds = twoStrokes,
                handwritingFeedback = HandwritingFeedback.ModelNotDownloaded(HandwritingLanguage.ENGLISH),
            ),
        )
        val res = composeTestRule.activity.resources

        composeTestRule.setContent {
            ChalkmateTheme(darkTheme = darkTheme) {
                BoardScreen(
                    uiState = state,
                    onHandwritingFeedbackShown = { feedbackCleared = true },
                    onSettingsClick = { settingsClicked = true },
                ) { slotState -> TestStrokeCanvasStandIn(slotState) }
            }
        }

        val prompt = res.getString(
            R.string.board_handwriting_model_missing_prompt,
            res.getString(R.string.board_handwriting_lang_english),
        )
        composeTestRule.onNodeWithText(prompt).assertIsDisplayed()
        val settingsAction = composeTestRule.onNodeWithText(res.getString(R.string.board_action_settings))
            .assertIsDisplayed()
        assertMinTouchTarget(settingsAction.getBoundsInRoot())
        settingsAction.performClick()
        assertTrue(feedbackCleared)
        assertTrue(settingsClicked)

        val feedbackStates = listOf(
            HandwritingFeedback.Converted,
            HandwritingFeedback.ModelNotDownloaded(HandwritingLanguage.HINDI),
            HandwritingFeedback.Unrecognized,
        )
        feedbackStates.forEach { feedback ->
            listOf(false, true).forEach { dark ->
                state = base.copy(selectedElementIds = twoStrokes, handwritingFeedback = feedback)
                darkTheme = dark
                composeTestRule.waitForIdle()
                composeTestRule.onAllNodes(isRoot()).tryPerformAccessibilityChecks()
            }
        }

        val checkingText = res.getString(R.string.board_handwriting_checking_model_announcement)
        listOf(false, true).forEach { dark ->
            state = base.copy(selectedElementIds = twoStrokes, isCheckingHandwritingModel = true)
            darkTheme = dark
            composeTestRule.waitForIdle()
            composeTestRule.onNodeWithText(checkingText).assertIsDisplayed()
            composeTestRule.onAllNodes(isRoot()).tryPerformAccessibilityChecks()
        }
    }

    private fun sampleShape(): Element.Shape = Element.Shape(
        id = ElementId("e_MixedShape1"),
        bounds = Bounds(x = 500.0, y = 200.0, w = 120.0, h = 80.0),
        shape = ShapeKind.RECTANGLE,
        style = ShapeStyle(stroke = ColorToken("ink.default"), fill = null, strokeWidth = 4.0),
    )

    private fun assertMinTouchTarget(bounds: androidx.compose.ui.unit.DpRect) {
        assertTrue((bounds.right - bounds.left).value >= MIN_TOUCH_TARGET_DP)
        assertTrue((bounds.bottom - bounds.top).value >= MIN_TOUCH_TARGET_DP)
    }
}
