package com.chalkmate.feature.board.api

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
import androidx.compose.ui.test.tryPerformAccessibilityChecks
import com.chalkmate.core.designsystem.ChalkmateTheme
import com.chalkmate.core.domain.api.GraphPlotterState
import com.chalkmate.feature.board.R
import com.chalkmate.feature.board.internal.GraphPlotterDialog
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

private const val GRAPH_MIN_TOUCH_DP = 48f
private const val GRAPH_DIALOG_FRAMES = 6

@OptIn(ExperimentalRoborazziApi::class)
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [36], qualifiers = "w412dp-h915dp-port-xhdpi")
class BoardScreenGraphPlotterTest {
    @get:Rule
    val composeTestRule = createAndroidComposeRule<ComponentActivity>()

    @Config(qualifiers = "w1280dp-h800dp-land-xhdpi")
    @Test
    fun `graph plotter adjusts parameter adds series inserts and prefills solver with a11y`() {
        composeTestRule.enableAccessibilityChecks()
        val res = composeTestRule.activity.resources
        var darkTheme by mutableStateOf(false)
        var open by mutableStateOf(false)
        var state by mutableStateOf(GraphPlotterState())
        var inserted: GraphPlotterState? = null
        var solvedExpr: String? = null
        composeTestRule.setContent {
            ChalkmateTheme(darkTheme = darkTheme) {
                if (open) {
                    GraphPlotterDialog(
                        state = state,
                        onStateChange = { state = it },
                        onInsertGraph = { inserted = it },
                        onSolveWithSymPy = { solvedExpr = it },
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
            val incNode = composeTestRule.onNodeWithContentDescription(
                res.getString(R.string.board_graph_param_increase_desc, "a"),
            )
            val bounds = incNode.getBoundsInRoot()
            assertTrue((bounds.bottom - bounds.top).value >= GRAPH_MIN_TOUCH_DP)
            assertTrue((bounds.right - bounds.left).value >= GRAPH_MIN_TOUCH_DP)
            incNode.performClick()
            advanceFrames()
            assertEquals(1.5, state.params["a"])
            listOf(false, true).forEach { dark ->
                darkTheme = dark
                advanceFrames()
                composeTestRule.onAllNodes(isRoot()).tryPerformAccessibilityChecks()
            }
            composeTestRule.onNodeWithText(res.getString(R.string.board_equation_solver_action)).performClick()
            advanceFrames()
            assertEquals(GraphPlotterState.DEFAULT_EXPRESSION, solvedExpr)
            composeTestRule.onNodeWithText(res.getString(R.string.board_graph_add_series)).performClick()
            advanceFrames()
            assertEquals(2, state.series.size)
            composeTestRule.onNodeWithText(res.getString(R.string.board_graph_insert)).performClick()
            advanceFrames()
            assertEquals(2, inserted?.series?.size)
        } finally {
            composeTestRule.mainClock.autoAdvance = true
        }
    }

    @Test
    fun `graph plotter dialog screenshot light`() = capture("board_graph_plotter_light", false)

    @Test
    fun `graph plotter dialog screenshot dark`() = capture("board_graph_plotter_dark", true)

    private fun capture(name: String, darkTheme: Boolean) {
        var open by mutableStateOf(false)
        composeTestRule.setContent {
            ChalkmateTheme(darkTheme = darkTheme) {
                if (open) {
                    GraphPlotterDialog(
                        state = GraphPlotterState(),
                        onStateChange = {},
                        onInsertGraph = {},
                        onSolveWithSymPy = {},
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
            val res = composeTestRule.activity.resources
            composeTestRule.onNodeWithText(res.getString(R.string.board_graph_title)).assertIsDisplayed()
            captureScreenRoboImage(file = File(roborazziSystemPropertyOutputDirectory(), "$name.png"))
        } finally {
            composeTestRule.mainClock.autoAdvance = true
        }
    }

    private fun advanceFrames(count: Int = GRAPH_DIALOG_FRAMES) {
        repeat(count) {
            composeTestRule.mainClock.advanceTimeByFrame()
            Shadows.shadowOf(android.os.Looper.getMainLooper()).idle()
        }
    }
}
