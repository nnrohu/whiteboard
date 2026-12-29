package com.chalkmate.feature.board.api

import androidx.activity.ComponentActivity
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.getBoundsInRoot
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.isRoot
import androidx.compose.ui.test.junit4.accessibility.enableAccessibilityChecks
import androidx.compose.ui.test.junit4.v2.createAndroidComposeRule
import androidx.compose.ui.test.onFirst
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performTextClearance
import androidx.compose.ui.test.performTextInput
import androidx.compose.ui.test.tryPerformAccessibilityChecks
import com.chalkmate.core.designsystem.ChalkmateTheme
import com.chalkmate.core.domain.api.FormulaLibrary
import com.chalkmate.core.domain.api.FormulaSubject
import com.chalkmate.core.domain.api.MathOperation
import com.chalkmate.core.model.Bounds
import com.chalkmate.feature.board.R
import com.chalkmate.feature.board.internal.FormulaLibraryDialog
import com.github.takahirom.roborazzi.ExperimentalRoborazziApi
import com.github.takahirom.roborazzi.captureScreenRoboImage
import com.github.takahirom.roborazzi.roborazziSystemPropertyOutputDirectory
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import java.io.File
import kotlin.test.assertEquals
import kotlin.test.assertTrue

private const val FORMULA_MIN_TOUCH_DP = 48f
private const val FORMULA_DIALOG_FRAMES = 6

@OptIn(ExperimentalRoborazziApi::class)
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [36], qualifiers = "w412dp-h915dp-port-xhdpi")
class BoardScreenFormulaLibraryTest {
    @get:Rule
    val composeTestRule = createAndroidComposeRule<ComponentActivity>()

    @Config(qualifiers = "w1280dp-h800dp-land-xhdpi")
    @Test
    fun `formula library filters searches inserts and prefills solver with a11y`() {
        composeTestRule.enableAccessibilityChecks()
        val res = composeTestRule.activity.resources
        var darkTheme by mutableStateOf(false)
        var open by mutableStateOf(false)
        var insertedLatex: String? = null
        var prefilled: Pair<String, MathOperation>? = null
        val solvableCard = FormulaLibrary.search(subject = FormulaSubject.MATHEMATICS)
            .first { it.sympyExpression != null }

        composeTestRule.setContent {
            ChalkmateTheme(darkTheme = darkTheme) {
                if (open) {
                    FormulaLibraryDialog(
                        onInsertFormula = { insertedLatex = it },
                        onPrefillSolver = { expr, op -> prefilled = expr to op },
                        onDismiss = {},
                    )
                }
            }
        }
        composeTestRule.waitForIdle()
        composeTestRule.mainClock.autoAdvance = false
        try {
            open = true
            advanceFrames()
            verifySearchFilterAndActions(res, solvableCard.title) { darkTheme = it }
            assertEquals(solvableCard.sympyExpression!! to solvableCard.sympyOperation, prefilled)
            assertEquals(solvableCard.latex, insertedLatex)
        } finally {
            composeTestRule.mainClock.autoAdvance = true
        }
    }

    private fun verifySearchFilterAndActions(
        res: android.content.res.Resources,
        title: String,
        setDark: (Boolean) -> Unit,
    ) {
        val searchField = composeTestRule.onNodeWithText(res.getString(R.string.board_formulas_search_label))
        composeTestRule.onNode(
            hasText(res.getString(R.string.board_formulas_subject_physics)) and
                SemanticsMatcher.expectValue(SemanticsProperties.Role, Role.Checkbox),
        ).performClick()
        advanceFrames()
        searchField.performTextInput("zzznomatch")
        advanceFrames()
        composeTestRule.onNodeWithText(res.getString(R.string.board_formulas_empty)).assertIsDisplayed()
        listOf(false, true).forEach { dark ->
            setDark(dark)
            advanceFrames()
            composeTestRule.onAllNodes(isRoot()).tryPerformAccessibilityChecks()
        }
        composeTestRule.onNode(
            hasText(res.getString(R.string.board_diagram_category_all)) and
                SemanticsMatcher.expectValue(SemanticsProperties.Role, Role.Checkbox),
        ).performClick()
        advanceFrames()
        searchField.performTextClearance()
        searchField.performTextInput(title)
        advanceFrames()
        val insertBtn = composeTestRule.onAllNodes(
            hasText(res.getString(R.string.board_formulas_insert)),
        ).onFirst()
        val insertBounds = insertBtn.getBoundsInRoot()
        assertTrue((insertBounds.bottom - insertBounds.top).value >= FORMULA_MIN_TOUCH_DP)
        composeTestRule.onAllNodes(hasText(res.getString(R.string.board_equation_solver_action)))
            .onFirst().performClick()
        advanceFrames()
        insertBtn.performClick()
        advanceFrames()
    }

    @Test
    fun `formula library dialog screenshot light`() = capture("board_formula_library_light", false)

    @Test
    fun `formula library dialog screenshot dark`() = capture("board_formula_library_dark", true)

    private fun capture(name: String, darkTheme: Boolean) {
        var open by mutableStateOf(false)
        composeTestRule.setContent {
            ChalkmateTheme(darkTheme = darkTheme) {
                BoardScreen(
                    uiState = BoardScreenTestFixtures.sampleUiState().copy(
                        pendingEquationInsertBounds = if (open) Bounds(100.0, 100.0, 520.0, 140.0) else null,
                    ),
                ) { slotState -> TestStrokeCanvasStandIn(slotState) }
            }
        }
        composeTestRule.waitForIdle()
        open = true
        composeTestRule.mainClock.autoAdvance = false
        try {
            advanceFrames()
            val res = composeTestRule.activity.resources
            composeTestRule.onNodeWithText(res.getString(R.string.board_formulas_open)).performClick()
            advanceFrames()
            composeTestRule.onNodeWithText(res.getString(R.string.board_formulas_dialog_title)).assertIsDisplayed()
            captureScreenRoboImage(file = File(roborazziSystemPropertyOutputDirectory(), "$name.png"))
        } finally {
            composeTestRule.mainClock.autoAdvance = true
        }
    }

    private fun advanceFrames(count: Int = FORMULA_DIALOG_FRAMES) {
        repeat(count) {
            composeTestRule.mainClock.advanceTimeByFrame()
            Shadows.shadowOf(android.os.Looper.getMainLooper()).idle()
        }
    }
}
