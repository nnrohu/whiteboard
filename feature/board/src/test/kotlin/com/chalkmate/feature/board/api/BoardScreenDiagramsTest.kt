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
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.tryPerformAccessibilityChecks
import com.chalkmate.core.designsystem.ChalkmateTheme
import com.chalkmate.core.domain.api.ClassroomDiagramKind
import com.chalkmate.feature.board.R
import com.github.takahirom.roborazzi.ExperimentalRoborazziApi
import com.github.takahirom.roborazzi.captureScreenRoboImage
import com.github.takahirom.roborazzi.roborazziSystemPropertyOutputDirectory
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import java.io.File
import kotlin.test.assertEquals
import kotlin.test.assertTrue

private const val DIAGRAM_MIN_TOUCH_DP = 48f

@OptIn(ExperimentalRoborazziApi::class)
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [36], qualifiers = "w1280dp-h800dp-land-xhdpi")
class BoardScreenDiagramsTest {
    @get:Rule
    val composeTestRule = createAndroidComposeRule<ComponentActivity>()

    @Test
    fun `shapes menu diagrams trigger callbacks meet 48dp and pass a11y`() {
        composeTestRule.enableAccessibilityChecks()
        var darkTheme by mutableStateOf(false)
        val inserted = mutableListOf<ClassroomDiagramKind>()
        composeTestRule.setContent {
            ChalkmateTheme(darkTheme = darkTheme) {
                BoardScreen(
                    uiState = BoardScreenTestFixtures.sampleUiState(),
                    onInsertDiagram = { inserted.add(it) },
                ) { slotState -> TestStrokeCanvasStandIn(slotState) }
            }
        }
        val res = composeTestRule.activity.resources
        composeTestRule.onNodeWithContentDescription(res.getString(R.string.board_tool_shapes)).performClick()
        val axesRow = composeTestRule.onNodeWithText(res.getString(R.string.board_diagram_coordinate_axes))
            .assertIsDisplayed()
        val bounds = axesRow.getBoundsInRoot()
        assertTrue((bounds.bottom - bounds.top).value >= DIAGRAM_MIN_TOUCH_DP)
        axesRow.performClick()
        assertEquals(listOf(ClassroomDiagramKind.COORDINATE_AXES), inserted)

        listOf(false, true).forEach { dark ->
            darkTheme = dark
            composeTestRule.waitForIdle()
            composeTestRule.onAllNodes(isRoot()).tryPerformAccessibilityChecks()
        }
    }

    @Test
    fun `more diagrams dialog filters by category triggers callback and passes a11y`() {
        composeTestRule.enableAccessibilityChecks()
        var darkTheme by mutableStateOf(false)
        val inserted = mutableListOf<ClassroomDiagramKind>()
        composeTestRule.setContent {
            ChalkmateTheme(darkTheme = darkTheme) {
                BoardScreen(
                    uiState = BoardScreenTestFixtures.sampleUiState(),
                    onInsertDiagram = { inserted.add(it) },
                ) { slotState -> TestStrokeCanvasStandIn(slotState) }
            }
        }
        val res = composeTestRule.activity.resources
        composeTestRule.onNodeWithContentDescription(res.getString(R.string.board_tool_shapes)).performClick()
        composeTestRule.onNodeWithText(res.getString(R.string.board_diagrams_more)).assertIsDisplayed().performClick()
        composeTestRule.onNode(
            hasText(res.getString(R.string.board_diagram_category_science)) and
                SemanticsMatcher.expectValue(SemanticsProperties.Role, Role.Checkbox),
        ).performClick()
        val bohrRow =
            composeTestRule.onNodeWithText(res.getString(R.string.board_diagram_bohr_atom)).assertIsDisplayed()
        assertTrue((bohrRow.getBoundsInRoot().bottom - bohrRow.getBoundsInRoot().top).value >= DIAGRAM_MIN_TOUCH_DP)
        listOf(false, true).forEach { dark ->
            darkTheme = dark
            composeTestRule.waitForIdle()
            composeTestRule.onAllNodes(isRoot()).tryPerformAccessibilityChecks()
        }
        bohrRow.performClick()
        assertEquals(listOf(ClassroomDiagramKind.BOHR_ATOM), inserted)
    }

    @Test
    fun `diagrams menu screenshot light`() = capture("board_diagrams_menu_light", false)

    @Test
    fun `diagrams menu screenshot dark`() = capture("board_diagrams_menu_dark", true)

    @Test
    fun `diagrams dialog screenshot light`() = captureDialog("board_diagrams_dialog_light", false)

    @Test
    fun `diagrams dialog screenshot dark`() = captureDialog("board_diagrams_dialog_dark", true)

    private fun captureDialog(name: String, darkTheme: Boolean) {
        composeTestRule.setContent {
            ChalkmateTheme(darkTheme = darkTheme) {
                BoardScreen(
                    uiState = BoardScreenTestFixtures.sampleUiState(),
                ) { slotState -> TestStrokeCanvasStandIn(slotState) }
            }
        }
        val res = composeTestRule.activity.resources
        composeTestRule.onNodeWithContentDescription(res.getString(R.string.board_tool_shapes)).performClick()
        composeTestRule.onNodeWithText(res.getString(R.string.board_diagrams_more)).performClick()
        composeTestRule.onNodeWithText(res.getString(R.string.board_diagrams_dialog_title)).assertIsDisplayed()
        captureScreenRoboImage(file = File(roborazziSystemPropertyOutputDirectory(), "$name.png"))
    }

    private fun capture(name: String, darkTheme: Boolean) {
        composeTestRule.setContent {
            ChalkmateTheme(darkTheme = darkTheme) {
                BoardScreen(
                    uiState = BoardScreenTestFixtures.sampleUiState(),
                ) { slotState -> TestStrokeCanvasStandIn(slotState) }
            }
        }
        val res = composeTestRule.activity.resources
        composeTestRule.onNodeWithContentDescription(res.getString(R.string.board_tool_shapes)).performClick()
        composeTestRule.onNodeWithText(res.getString(R.string.board_diagram_table_3x3)).assertIsDisplayed()
        captureScreenRoboImage(file = File(roborazziSystemPropertyOutputDirectory(), "$name.png"))
    }
}
