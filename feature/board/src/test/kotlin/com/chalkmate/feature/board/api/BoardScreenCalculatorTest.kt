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
import com.chalkmate.core.domain.api.AngleUnit
import com.chalkmate.core.domain.api.CalculatorHistoryEntry
import com.chalkmate.core.domain.api.CalculatorState
import com.chalkmate.feature.board.R
import com.chalkmate.feature.board.internal.FloatingCalculatorCard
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

private const val CALC_MIN_TOUCH_DP = 48f
private const val CALC_DIALOG_FRAMES = 6

@OptIn(ExperimentalRoborazziApi::class)
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [36], qualifiers = "w412dp-h915dp-port-xhdpi")
class BoardScreenCalculatorTest {
    @get:Rule
    val composeTestRule = createAndroidComposeRule<ComponentActivity>()

    @Config(qualifiers = "w1280dp-h800dp-land-xhdpi")
    @Test
    fun `calculator computes sin 30 in DEG evaluates Ans and inserts result with a11y`() {
        composeTestRule.enableAccessibilityChecks()
        val res = composeTestRule.activity.resources
        var darkTheme by mutableStateOf(false)
        var state by mutableStateOf(CalculatorState())
        var inserted: String? = null
        composeTestRule.setContent {
            ChalkmateTheme(darkTheme = darkTheme) {
                FloatingCalculatorCard(
                    state = state,
                    isFloating = true,
                    onStateChange = { state = it },
                    onInsertResult = { inserted = it },
                    onDismiss = {},
                )
            }
        }
        composeTestRule.waitForIdle()
        composeTestRule.mainClock.autoAdvance = false
        try {
            listOf("sin", "3", "0", ")").forEach { key ->
                composeTestRule.onNodeWithText(key).performClick()
                advanceFrames()
            }
            assertEquals("0.5", state.previewResult)
            val eqBounds = composeTestRule.onNodeWithContentDescription(
                res.getString(R.string.board_calc_equals_desc),
            ).getBoundsInRoot()
            assertTrue((eqBounds.bottom - eqBounds.top).value >= CALC_MIN_TOUCH_DP)
            listOf(false, true).forEach { dark ->
                darkTheme = dark
                advanceFrames()
                composeTestRule.onAllNodes(isRoot()).tryPerformAccessibilityChecks()
            }
            composeTestRule.onNodeWithText(res.getString(R.string.board_calc_insert)).performClick()
            advanceFrames()
            assertEquals("sin(30) = 0.5", inserted)

            composeTestRule.onNodeWithContentDescription(res.getString(R.string.board_calc_equals_desc)).performClick()
            advanceFrames()
            assertEquals(0.5, state.lastAnswer, 1e-9)
            assertEquals(1, state.history.size)

            composeTestRule.onNodeWithText(res.getString(R.string.board_graph_angle_deg)).performClick()
            advanceFrames()
            assertEquals(AngleUnit.RAD, state.angleUnit)
        } finally {
            composeTestRule.mainClock.autoAdvance = true
        }
    }

    @Test
    fun `calculator dialog screenshot light`() = capture("board_calculator_light", false)

    @Test
    fun `calculator dialog screenshot dark`() = capture("board_calculator_dark", true)

    private fun capture(name: String, darkTheme: Boolean) {
        var open by mutableStateOf(false)
        val previewState = CalculatorState(
            expression = "sin(30)",
            previewResult = "0.5",
            history = listOf(CalculatorHistoryEntry("2^8", "256")),
        )
        composeTestRule.setContent {
            ChalkmateTheme(darkTheme = darkTheme) {
                if (open) {
                    FloatingCalculatorCard(
                        state = previewState,
                        isFloating = false,
                        onStateChange = {},
                        onInsertResult = {},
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
            composeTestRule.onNodeWithText(res.getString(R.string.board_calc_title)).assertIsDisplayed()
            captureScreenRoboImage(file = File(roborazziSystemPropertyOutputDirectory(), "$name.png"))
        } finally {
            composeTestRule.mainClock.autoAdvance = true
        }
    }

    private fun advanceFrames(count: Int = CALC_DIALOG_FRAMES) {
        repeat(count) {
            composeTestRule.mainClock.advanceTimeByFrame()
            Shadows.shadowOf(android.os.Looper.getMainLooper()).idle()
        }
    }
}
