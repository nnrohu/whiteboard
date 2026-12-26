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
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.tryPerformAccessibilityChecks
import com.chalkmate.core.designsystem.ChalkmateTheme
import com.chalkmate.core.domain.api.MathOperation
import com.chalkmate.core.domain.api.MathSolveResult
import com.chalkmate.core.model.Bounds
import com.chalkmate.core.model.ColorToken
import com.chalkmate.core.model.Element
import com.chalkmate.core.model.ElementId
import com.chalkmate.core.model.TextFont
import com.chalkmate.core.model.TextStyle
import com.chalkmate.feature.board.R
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

private const val SOLVER_MIN_TOUCH_DP = 48f
private const val SOLVER_DIALOG_FRAME_ADVANCES = 6

@OptIn(ExperimentalRoborazziApi::class)
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [36], qualifiers = "w360dp-h1080dp-port-xhdpi")
class BoardScreenEquationSolverTest {
    @get:Rule
    val composeTestRule = createAndroidComposeRule<ComponentActivity>()

    @Test
    fun `equation solver section handles actions 48dp targets and light dark a11y`() {
        composeTestRule.enableAccessibilityChecks()
        var darkTheme by mutableStateOf(false)
        var open by mutableStateOf(false)
        var solveCount = 0
        var insertCount = 0
        var selectedOp: MathOperation? = null
        val sampleResult = sampleResult()
        val eq = sampleEquation("e_eqSolve")
        val base = BoardScreenTestFixtures.sampleUiState()
        val page = base.currentPage!!.copy(elements = base.currentPage.elements + eq)
        val closed = base.copy(pages = base.pages.map { if (it.id == page.id) page else it }, currentPage = page)
        var solverState by mutableStateOf(EquationSolverUiState(result = sampleResult))

        composeTestRule.setContent {
            ChalkmateTheme(darkTheme = darkTheme) {
                BoardScreen(
                    uiState = if (open) {
                        closed.copy(editingEquationElementId = eq.id, equationSolver = solverState)
                    } else {
                        closed
                    },
                    onSelectSolverOperation = {
                        selectedOp = it
                        solverState = solverState.copy(operation = it)
                    },
                    onSolveExpression = { solveCount++ },
                    onInsertSolvedSteps = { _, _ -> insertCount++ },
                ) { slotState -> TestStrokeCanvasStandIn(slotState) }
            }
        }
        composeTestRule.waitForIdle()
        composeTestRule.mainClock.autoAdvance = false
        try {
            open = true
            advanceFrames()
            val res = composeTestRule.activity.resources
            composeTestRule.onNodeWithText(res.getString(R.string.board_equation_solver_op_simplify)).performClick()
            advanceFrames()
            assertEquals(MathOperation.SIMPLIFY, selectedOp)

            val solveBtn = composeTestRule.onNodeWithText(res.getString(R.string.board_equation_solver_action))
                .assertIsEnabled()
            assertMinHeight(solveBtn.getBoundsInRoot())
            solveBtn.performClick()
            advanceFrames()
            assertEquals(1, solveCount)

            val insertBtn = composeTestRule.onNodeWithText(res.getString(R.string.board_equation_solver_insert))
                .assertIsDisplayed()
            assertMinHeight(insertBtn.getBoundsInRoot())
            insertBtn.performClick()
            advanceFrames()
            assertEquals(1, insertCount)

            listOf(false, true).forEach { dark ->
                darkTheme = dark
                advanceFrames()
                composeTestRule.onAllNodes(isRoot()).tryPerformAccessibilityChecks()
            }
        } finally {
            composeTestRule.mainClock.autoAdvance = true
        }
    }

    private fun advanceFrames(count: Int = SOLVER_DIALOG_FRAME_ADVANCES) {
        repeat(count) {
            composeTestRule.mainClock.advanceTimeByFrame()
            Shadows.shadowOf(android.os.Looper.getMainLooper()).idle()
        }
    }

    @Test
    fun `equation solver preview screenshot light`() = capture("board_equation_solver_light", false)

    @Test
    fun `equation solver preview screenshot dark`() = capture("board_equation_solver_dark", true)

    private fun capture(name: String, darkTheme: Boolean) {
        val sampleResult = sampleResult()
        val eq = sampleEquation("e_eqShot2")
        val base = BoardScreenTestFixtures.sampleUiState()
        val page = base.currentPage!!.copy(elements = base.currentPage.elements + eq)
        val closed = base.copy(pages = base.pages.map { if (it.id == page.id) page else it }, currentPage = page)
        var open by mutableStateOf(false)
        composeTestRule.setContent {
            ChalkmateTheme(darkTheme = darkTheme) {
                BoardScreen(
                    uiState = if (open) {
                        closed.copy(
                            editingEquationElementId = eq.id,
                            equationSolver = EquationSolverUiState(result = sampleResult),
                        )
                    } else {
                        closed
                    },
                ) { slotState -> TestStrokeCanvasStandIn(slotState) }
            }
        }
        composeTestRule.waitForIdle()
        open = true
        composeTestRule.mainClock.autoAdvance = false
        try {
            repeat(SOLVER_DIALOG_FRAME_ADVANCES) {
                composeTestRule.mainClock.advanceTimeByFrame()
                Shadows.shadowOf(android.os.Looper.getMainLooper()).idle()
            }
            val res = composeTestRule.activity.resources
            composeTestRule.onNodeWithText(res.getString(R.string.board_equation_solver_insert))
                .assertIsDisplayed()
            captureScreenRoboImage(file = File(roborazziSystemPropertyOutputDirectory(), "$name.png"))
        } finally {
            composeTestRule.mainClock.autoAdvance = true
        }
    }

    private fun sampleEquation(id: String) = Element.Equation(
        id = ElementId(id),
        bounds = Bounds(120.0, 120.0, 520.0, 140.0),
        latex = "2*x + 5 = 17",
        style = TextStyle(TextFont.PRINT, ColorToken("ink.blue"), size = 48.0),
    )

    private fun sampleResult() = MathSolveResult(
        operation = MathOperation.SOLVE,
        variable = "x",
        result = "x = 6",
        latex = "x = 6",
        steps = listOf("Start with 2x + 5 = 17", "Subtract 5 from both sides", "Divide by 2"),
    )

    private fun assertMinHeight(bounds: androidx.compose.ui.unit.DpRect) {
        assertTrue((bounds.bottom - bounds.top).value >= SOLVER_MIN_TOUCH_DP)
    }
}
