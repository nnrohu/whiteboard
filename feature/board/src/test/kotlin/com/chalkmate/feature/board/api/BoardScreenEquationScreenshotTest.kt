package com.chalkmate.feature.board.api

import androidx.activity.ComponentActivity
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.v2.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import com.chalkmate.core.designsystem.ChalkmateTheme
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

private const val EQ_DIALOG_FRAME_ADVANCES = 6

@OptIn(ExperimentalRoborazziApi::class)
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [36], qualifiers = "w360dp-h800dp-port-xhdpi")
class BoardScreenEquationScreenshotTest {
    @get:Rule
    val composeTestRule = createAndroidComposeRule<ComponentActivity>()

    @Test
    fun `equation editor dialog compact light`() = capture("board_equation_dialog_light", false)

    @Test
    fun `equation editor dialog compact dark`() = capture("board_equation_dialog_dark", true)

    private fun capture(name: String, darkTheme: Boolean) {
        val eq = Element.Equation(
            id = ElementId("e_eqShot"),
            bounds = Bounds(200.0, 200.0, 520.0, 140.0),
            latex = """x = \frac{-b \pm \sqrt{b^2 - 4ac}}{2a}""",
            style = TextStyle(TextFont.PRINT, ColorToken("ink.blue"), size = 48.0),
        )
        val base = BoardScreenTestFixtures.sampleUiState()
        val page = base.currentPage!!.copy(elements = base.currentPage.elements + eq)
        val closedState = base.copy(
            pages = base.pages.map { if (it.id == page.id) page else it },
            currentPage = page,
        )
        val openState = closedState.copy(editingEquationElementId = eq.id)
        var open by mutableStateOf(false)
        composeTestRule.setContent {
            ChalkmateTheme(darkTheme = darkTheme) {
                BoardScreen(
                    uiState = if (open) openState else closedState,
                    onInsertEquationClick = { open = true },
                ) { slotState -> TestStrokeCanvasStandIn(slotState) }
            }
        }
        composeTestRule.waitForIdle()
        val res = composeTestRule.activity.resources
        composeTestRule.onNodeWithContentDescription(res.getString(R.string.board_action_insert_menu))
            .performScrollTo()
            .performClick()
        composeTestRule.waitForIdle()
        val trigger = composeTestRule.onNodeWithText(res.getString(R.string.board_action_insert_equation))
        composeTestRule.mainClock.autoAdvance = false
        try {
            trigger.performClick()
            repeat(EQ_DIALOG_FRAME_ADVANCES) {
                composeTestRule.mainClock.advanceTimeByFrame()
                Shadows.shadowOf(android.os.Looper.getMainLooper()).idle()
            }
            composeTestRule.onNodeWithText(res.getString(R.string.board_equation_dialog_edit_title))
                .assertIsDisplayed()
            captureScreenRoboImage(file = File(roborazziSystemPropertyOutputDirectory(), "$name.png"))
        } finally {
            composeTestRule.mainClock.autoAdvance = true
        }
    }
}
