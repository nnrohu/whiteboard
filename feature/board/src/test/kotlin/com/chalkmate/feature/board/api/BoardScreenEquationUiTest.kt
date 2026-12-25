package com.chalkmate.feature.board.api

import androidx.activity.ComponentActivity
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsEnabled
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.getBoundsInRoot
import androidx.compose.ui.test.isRoot
import androidx.compose.ui.test.junit4.accessibility.enableAccessibilityChecks
import androidx.compose.ui.test.junit4.v2.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performTextInput
import androidx.compose.ui.test.tryPerformAccessibilityChecks
import com.chalkmate.core.designsystem.ChalkmateTheme
import com.chalkmate.core.model.Bounds
import com.chalkmate.core.model.ColorToken
import com.chalkmate.core.model.Element
import com.chalkmate.core.model.ElementId
import com.chalkmate.core.model.TextFont
import com.chalkmate.core.model.TextStyle
import com.chalkmate.feature.board.R
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import kotlin.test.assertEquals
import kotlin.test.assertTrue

private const val EQ_MIN_TOUCH_TARGET_DP = 48f

@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [36], qualifiers = "w1280dp-h800dp-land-xhdpi")
class BoardScreenEquationUiTest {
    @get:Rule
    val composeTestRule = createAndroidComposeRule<ComponentActivity>()

    @Test
    fun `equation toolbar button and dialog chips live preview and validation work`() {
        var openClicks = 0
        var savedArgs: Triple<String, ColorToken, Double>? = null
        val base = BoardScreenTestFixtures.sampleUiState()
        var state by mutableStateOf(base)

        composeTestRule.setContent {
            ChalkmateTheme(darkTheme = false) {
                BoardScreen(
                    uiState = state,
                    onInsertEquationClick = { openClicks++ },
                    onSaveEquation = { latex, color, size -> savedArgs = Triple(latex, color, size) },
                ) { slotState -> TestStrokeCanvasStandIn(slotState) }
            }
        }

        val res = composeTestRule.activity.resources
        val eqBtn = composeTestRule.onNodeWithContentDescription(res.getString(R.string.board_action_insert_equation))
            .performScrollTo()
            .assertIsDisplayed()
        assertMinTarget(eqBtn.getBoundsInRoot(), "Equation toolbar button")
        eqBtn.performClick()
        assertEquals(1, openClicks)

        state = base.copy(pendingEquationInsertBounds = Bounds(540.0, 380.0, 520.0, 140.0))
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithText(res.getString(R.string.board_page_title_action_save)).assertIsNotEnabled()
        composeTestRule.onNodeWithText(res.getString(R.string.board_equation_field_label)).performTextInput("y")
        composeTestRule.onNodeWithContentDescription(res.getString(R.string.board_equation_chip_square)).performClick()
        composeTestRule.onNodeWithText("y²").assertIsDisplayed()
        composeTestRule.onNodeWithContentDescription(res.getString(R.string.board_text_size_option_description, 64))
            .performClick()
        composeTestRule.onNodeWithText(res.getString(R.string.board_page_title_action_save))
            .assertIsEnabled()
            .performClick()
        assertEquals(Triple("y^2", ColorToken("ink.default"), 64.0), savedArgs)
    }

    @Test
    fun `equation lasso Edit button and light dark dialog accessibility checks pass`() {
        composeTestRule.enableAccessibilityChecks()
        var darkTheme by mutableStateOf(false)
        var editClicks = 0
        val eq = Element.Equation(
            id = ElementId("e_eq01"),
            bounds = Bounds(200.0, 200.0, 400.0, 120.0),
            latex = """\frac{1}{2} + \pi""",
            style = TextStyle(TextFont.PRINT, ColorToken("ink.blue"), size = 48.0),
        )
        val base = BoardScreenTestFixtures.sampleUiState(isLassoActive = true)
        val page = base.currentPage!!.copy(elements = base.currentPage.elements + eq)
        var state by mutableStateOf(
            base.copy(
                pages = base.pages.map { if (it.id == page.id) page else it },
                currentPage = page,
                selectedElementIds = listOf(eq.id),
            ),
        )
        composeTestRule.setContent {
            ChalkmateTheme(darkTheme = darkTheme) {
                BoardScreen(
                    uiState = state,
                    onEditSelectedElement = { editClicks++ },
                ) { slotState -> TestStrokeCanvasStandIn(slotState) }
            }
        }
        val res = composeTestRule.activity.resources
        val editBtn = composeTestRule.onNodeWithContentDescription(res.getString(R.string.board_lasso_edit))
            .assertIsDisplayed()
        assertMinTarget(editBtn.getBoundsInRoot(), "Edit equation")
        editBtn.performClick()
        assertEquals(1, editClicks)

        state = state.copy(editingEquationElementId = eq.id)
        listOf(false, true).forEach { dark ->
            darkTheme = dark
            composeTestRule.waitForIdle()
            composeTestRule.onAllNodes(isRoot()).tryPerformAccessibilityChecks()
        }
    }

    private fun assertMinTarget(bounds: androidx.compose.ui.unit.DpRect, label: String) {
        assertTrue((bounds.right - bounds.left).value >= EQ_MIN_TOUCH_TARGET_DP, "Expected >= 48dp width for $label")
        assertTrue((bounds.bottom - bounds.top).value >= EQ_MIN_TOUCH_TARGET_DP, "Expected >= 48dp height for $label")
    }
}
