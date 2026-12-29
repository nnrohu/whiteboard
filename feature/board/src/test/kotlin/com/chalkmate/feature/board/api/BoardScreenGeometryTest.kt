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
import com.chalkmate.core.domain.api.CompassState
import com.chalkmate.core.domain.api.GeometryToolKind
import com.chalkmate.core.domain.api.GeometryToolboxState
import com.chalkmate.core.domain.api.SetSquarePreset
import com.chalkmate.core.domain.api.SetSquareState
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

private const val GEOMETRY_MIN_TOUCH_DP = 48f

@OptIn(ExperimentalRoborazziApi::class)
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [36], qualifiers = "w1280dp-h800dp-land-xhdpi")
class BoardScreenGeometryTest {
    @get:Rule
    val composeTestRule = createAndroidComposeRule<ComponentActivity>()

    @Test
    fun `geometry menu and tray controls meet 48dp trigger callbacks and pass a11y`() {
        composeTestRule.enableAccessibilityChecks()
        var darkTheme by mutableStateOf(false)
        var toolbox by mutableStateOf(GeometryToolboxState())
        var openCount = 0
        var commitCount = 0
        var closeCount = 0
        var snapCount = 0
        val selectedTools = mutableListOf<GeometryToolKind>()
        val selectedSweeps = mutableListOf<Double>()
        val selectedPresets = mutableListOf<SetSquarePreset>()

        composeTestRule.setContent {
            ChalkmateTheme(darkTheme = darkTheme) {
                BoardScreen(
                    uiState = BoardScreenTestFixtures.sampleUiState().copy(geometryToolbox = toolbox),
                    geometryActions = BoardGeometryActions(
                        onOpenGeometryBox = {
                            openCount++
                            toolbox = toolbox.copy(activeTool = GeometryToolKind.RULER)
                        },
                        onSelectTool = {
                            selectedTools += it
                            toolbox = toolbox.copy(activeTool = it)
                        },
                        onToggleSnap = {
                            snapCount++
                            toolbox = toolbox.copy(snapEnabled = !toolbox.snapEnabled)
                        },
                        onSetCompassSweep = {
                            selectedSweeps += it
                            toolbox = toolbox.copy(compass = toolbox.compass.copy(sweepAngleDegrees = it))
                        },
                        onSetSquarePreset = {
                            selectedPresets += it
                            toolbox = toolbox.copy(setSquare = toolbox.setSquare.copy(preset = it))
                        },
                        onCommit = { commitCount++ },
                        onClose = {
                            closeCount++
                            toolbox = toolbox.copy(activeTool = null)
                        },
                    ),
                ) { slotState -> TestStrokeCanvasStandIn(slotState) }
            }
        }

        val res = composeTestRule.activity.resources
        openGeometryAndCheckPrimaryControls(res)
        assertEquals(1, openCount)
        checkToolSwitchesAndA11y(res) { darkTheme = it }
        val closeBtn = composeTestRule.onNodeWithText(res.getString(R.string.board_geometry_close)).assertIsDisplayed()
        assertMinHeight(closeBtn.getBoundsInRoot())
        closeBtn.performClick()

        val expectedTools = listOf(GeometryToolKind.PERIGON, GeometryToolKind.COMPASS, GeometryToolKind.SET_SQUARE)
        assertEquals(listOf(1, 1, 1), listOf(commitCount, snapCount, closeCount))
        assertEquals(expectedTools, selectedTools)
        assertEquals(listOf(90.0) to listOf(SetSquarePreset.SQUARE_30_60), selectedSweeps to selectedPresets)
    }

    private fun openGeometryAndCheckPrimaryControls(res: android.content.res.Resources) {
        composeTestRule.onNodeWithContentDescription(res.getString(R.string.board_tool_shapes)).performClick()
        val boxRow = composeTestRule.onNodeWithText(res.getString(R.string.board_geometry_box)).assertIsDisplayed()
        assertMinHeight(boxRow.getBoundsInRoot())
        boxRow.performClick()
        val drawEdge = composeTestRule.onNodeWithText(res.getString(R.string.board_geometry_action_draw_edge))
            .assertIsDisplayed()
        assertMinHeight(drawEdge.getBoundsInRoot())
        drawEdge.performClick()
        val snapChip = composeTestRule.onNodeWithText(res.getString(R.string.board_geometry_snap)).assertIsDisplayed()
        assertMinHeight(snapChip.getBoundsInRoot())
        snapChip.performClick()
    }

    private fun checkToolSwitchesAndA11y(res: android.content.res.Resources, setDark: (Boolean) -> Unit) {
        composeTestRule.onNodeWithText(res.getString(R.string.board_geometry_perigon)).performClick()
        composeTestRule.onNodeWithText(res.getString(R.string.board_geometry_action_stamp_angle)).assertIsDisplayed()
        composeTestRule.onNodeWithText(res.getString(R.string.board_geometry_compass)).performClick()
        composeTestRule.onNodeWithText(res.getString(R.string.board_geometry_action_draw_circle)).assertIsDisplayed()
        composeTestRule.onNodeWithText(res.getString(R.string.board_geometry_sweep_90)).performClick()
        composeTestRule.onNodeWithText(res.getString(R.string.board_geometry_action_draw_arc)).assertIsDisplayed()
        composeTestRule.onNodeWithText(res.getString(R.string.board_geometry_set_square)).performClick()
        composeTestRule.onNodeWithText(res.getString(R.string.board_geometry_set_square_30_60)).performClick()
        composeTestRule.onNodeWithText(res.getString(R.string.board_geometry_action_stamp_triangle))
            .assertIsDisplayed()
        listOf(false, true).forEach { dark ->
            setDark(dark)
            composeTestRule.waitForIdle()
            composeTestRule.onAllNodes(isRoot()).tryPerformAccessibilityChecks()
        }
    }

    @Test
    fun `geometry ruler tray screenshot light`() = capture(
        name = "board_geometry_ruler_light",
        darkTheme = false,
        state = GeometryToolboxState(activeTool = GeometryToolKind.RULER),
    )

    @Test
    fun `geometry ruler tray screenshot dark`() = capture(
        name = "board_geometry_ruler_dark",
        darkTheme = true,
        state = GeometryToolboxState(activeTool = GeometryToolKind.RULER),
    )

    @Test
    fun `geometry compass tray screenshot light`() = capture(
        name = "board_geometry_compass_light",
        darkTheme = false,
        state = GeometryToolboxState(
            activeTool = GeometryToolKind.COMPASS,
            compass = CompassState(sweepAngleDegrees = 180.0),
        ),
    )

    @Test
    fun `geometry compass tray screenshot dark`() = capture(
        name = "board_geometry_compass_dark",
        darkTheme = true,
        state = GeometryToolboxState(
            activeTool = GeometryToolKind.COMPASS,
            compass = CompassState(sweepAngleDegrees = 180.0),
        ),
    )

    @Test
    fun `geometry set square tray screenshot light`() = capture(
        name = "board_geometry_set_square_light",
        darkTheme = false,
        state = GeometryToolboxState(
            activeTool = GeometryToolKind.SET_SQUARE,
            setSquare = SetSquareState(preset = SetSquarePreset.SQUARE_30_60),
        ),
    )

    @Test
    fun `geometry set square tray screenshot dark`() = capture(
        name = "board_geometry_set_square_dark",
        darkTheme = true,
        state = GeometryToolboxState(
            activeTool = GeometryToolKind.SET_SQUARE,
            setSquare = SetSquareState(preset = SetSquarePreset.SQUARE_30_60),
        ),
    )

    private fun capture(name: String, darkTheme: Boolean, state: GeometryToolboxState) {
        composeTestRule.setContent {
            ChalkmateTheme(darkTheme = darkTheme) {
                BoardScreen(
                    uiState = BoardScreenTestFixtures.sampleUiState().copy(geometryToolbox = state),
                ) { slotState -> TestStrokeCanvasStandIn(slotState) }
            }
        }
        val res = composeTestRule.activity.resources
        composeTestRule.onNodeWithText(res.getString(R.string.board_geometry_compass)).assertIsDisplayed()
        captureScreenRoboImage(file = File(roborazziSystemPropertyOutputDirectory(), "$name.png"))
    }

    private fun assertMinHeight(bounds: androidx.compose.ui.unit.DpRect) {
        assertTrue((bounds.bottom - bounds.top).value >= GEOMETRY_MIN_TOUCH_DP)
    }
}
