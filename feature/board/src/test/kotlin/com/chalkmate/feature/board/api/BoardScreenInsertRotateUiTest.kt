package com.chalkmate.feature.board.api

import androidx.activity.ComponentActivity
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.assert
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
import androidx.compose.ui.test.tryPerformAccessibilityChecks
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.chalkmate.core.designsystem.ChalkmateTheme
import com.chalkmate.core.model.ShapeKind
import com.chalkmate.feature.board.R
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import kotlin.test.assertEquals
import kotlin.test.assertTrue

private const val S14_MIN_TOUCH_TARGET_DP = 48f

@RunWith(AndroidJUnit4::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [36])
class BoardScreenInsertRotateUiTest {
    @get:Rule
    val composeTestRule = createAndroidComposeRule<ComponentActivity>()

    @Config(qualifiers = "w360dp-h800dp-port-xhdpi")
    @Test
    fun `compact insert menu collapses four actions keeps stylus and undo accessible and opens shapes`() {
        composeTestRule.enableAccessibilityChecks()
        var darkTheme by mutableStateOf(false)
        var textSelected = 0
        var eqClicked = 0
        var imgClicked = 0
        var shapeSelected: ShapeKind? = null
        var state by mutableStateOf(BoardScreenTestFixtures.sampleUiState())
        val res = composeTestRule.activity.resources

        composeTestRule.setContent {
            ChalkmateTheme(darkTheme = darkTheme) {
                BoardScreen(
                    uiState = state,
                    onSelectShape = { shapeSelected = it },
                    onSelectTextTool = { textSelected++ },
                    onInsertEquationClick = { eqClicked++ },
                    onInsertImageClick = { imgClicked++ },
                ) { slotState -> TestStrokeCanvasStandIn(slotState) }
            }
        }

        verifyCompactToolbarCoreButtons(res)
        val insertBtn = composeTestRule.onNodeWithContentDescription(res.getString(R.string.board_action_insert_menu))
            .performScrollTo().assertIsDisplayed()
        assertMinTarget(insertBtn.getBoundsInRoot(), "Insert")
        insertBtn.performClick()
        composeTestRule.onNodeWithText(res.getString(R.string.board_tool_text)).assertIsDisplayed().performClick()
        insertBtn.performClick()
        composeTestRule.onNodeWithText(res.getString(R.string.board_action_insert_equation)).performClick()
        insertBtn.performClick()
        composeTestRule.onNodeWithText(res.getString(R.string.board_action_insert_image)).performClick()
        insertBtn.performClick()
        composeTestRule.onNodeWithText(res.getString(R.string.board_tool_shapes)).performClick()
        composeTestRule.onNodeWithText(res.getString(R.string.board_shape_triangle)).performClick()
        assertEquals(listOf(1, 1, 1, ShapeKind.TRIANGLE), listOf(textSelected, eqClicked, imgClicked, shapeSelected))

        state = state.copy(activeShapeKind = ShapeKind.TRIANGLE)
        listOf(false, true).forEach { dark ->
            darkTheme = dark
            composeTestRule.waitForIdle()
            insertBtn.assert(SemanticsMatcher.expectValue(SemanticsProperties.Selected, true))
            composeTestRule.onAllNodes(isRoot()).tryPerformAccessibilityChecks()
        }
    }

    private fun verifyCompactToolbarCoreButtons(res: android.content.res.Resources) {
        composeTestRule.onNodeWithContentDescription(res.getString(R.string.board_tool_shapes)).assertDoesNotExist()
        composeTestRule.onNodeWithContentDescription(res.getString(R.string.board_tool_text)).assertDoesNotExist()
        composeTestRule.onNodeWithContentDescription(res.getString(R.string.board_action_insert_equation))
            .assertDoesNotExist()
        composeTestRule.onNodeWithContentDescription(res.getString(R.string.board_action_insert_image))
            .assertDoesNotExist()
        listOf(
            R.string.board_tool_stylus_only to "Stylus only",
            R.string.board_action_undo to "Undo",
            R.string.board_action_redo to "Redo",
        ).forEach { (descRes, label) ->
            assertMinTarget(
                composeTestRule.onNodeWithContentDescription(res.getString(descRes))
                    .performScrollTo().assertIsDisplayed().getBoundsInRoot(),
                label,
            )
        }
    }

    @Config(qualifiers = "w1280dp-h800dp-land-xhdpi")
    @Test
    fun `tablet toolbar keeps flat insert icons without compact Insert menu`() {
        val res = composeTestRule.activity.resources
        composeTestRule.setContent {
            ChalkmateTheme(darkTheme = false) {
                BoardScreen(uiState = BoardScreenTestFixtures.sampleUiState()) { slotState ->
                    TestStrokeCanvasStandIn(slotState)
                }
            }
        }

        composeTestRule.onNodeWithContentDescription(res.getString(R.string.board_action_insert_menu))
            .assertDoesNotExist()
        composeTestRule.onNodeWithContentDescription(res.getString(R.string.board_tool_shapes)).assertIsDisplayed()
        composeTestRule.onNodeWithContentDescription(res.getString(R.string.board_tool_text)).assertIsDisplayed()
        composeTestRule.onNodeWithContentDescription(res.getString(R.string.board_action_insert_equation))
            .assertIsDisplayed()
        composeTestRule.onNodeWithContentDescription(res.getString(R.string.board_action_insert_image))
            .assertIsDisplayed()
    }

    @Config(qualifiers = "w360dp-h800dp-port-xhdpi")
    @Test
    fun `rotation controls appear for single selection enforce 48dp targets reset enablement and a11y`() {
        composeTestRule.enableAccessibilityChecks()
        var leftClicks = 0
        var rightClicks = 0
        var qtrClicks = 0
        var resetClicks = 0
        var darkTheme by mutableStateOf(false)
        val base = BoardScreenTestFixtures.sampleUiState(isLassoActive = true)
        val unrotatedStroke = base.currentStrokes.first()
        val rotatedStroke = unrotatedStroke.copy(rotation = 30.0)
        val rotatedPage = base.currentPage!!.copy(
            elements = listOf(rotatedStroke) + base.currentPage.elements.drop(1),
        )
        var state by mutableStateOf(base.copy(selectedElementIds = listOf(unrotatedStroke.id)))
        val res = composeTestRule.activity.resources

        composeTestRule.setContent {
            ChalkmateTheme(darkTheme = darkTheme) {
                BoardScreen(
                    uiState = state,
                    onRotateLeft = { leftClicks++ },
                    onRotateRight = { rightClicks++ },
                    onRotate90 = { qtrClicks++ },
                    onResetRotation = { resetClicks++ },
                ) { slotState -> TestStrokeCanvasStandIn(slotState) }
            }
        }

        val resetBtn = assertRotateButtonsAndTargets(res)
        leftBtnClicks(res)
        assertEquals(listOf(1, 1, 1), listOf(leftClicks, rightClicks, qtrClicks))

        state = base.copy(
            pages = base.pages.map { if (it.id == rotatedPage.id) rotatedPage else it },
            currentPage = rotatedPage,
            selectedElementIds = listOf(rotatedStroke.id),
            rotationFeedback = RotationFeedback.Rotated(30),
        )
        listOf(false, true).forEach { dark ->
            darkTheme = dark
            composeTestRule.waitForIdle()
            composeTestRule.onAllNodes(isRoot()).tryPerformAccessibilityChecks()
        }
        composeTestRule.onNodeWithText(res.getString(R.string.board_rotate_announcement, 30)).assertIsDisplayed()
        resetBtn.performScrollTo().assertIsEnabled().performClick()
        assertEquals(1, resetClicks)
        state = base.copy(selectedElementIds = base.currentStrokes.take(2).map { it.id })
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithContentDescription(res.getString(R.string.board_lasso_rotate_left))
            .assertDoesNotExist()
    }

    private fun assertRotateButtonsAndTargets(
        res: android.content.res.Resources,
    ): androidx.compose.ui.test.SemanticsNodeInteraction {
        listOf(
            R.string.board_lasso_rotate_left to "Rotate left",
            R.string.board_lasso_rotate_right to "Rotate right",
            R.string.board_lasso_rotate_90 to "Rotate 90",
        ).forEach { (descRes, label) ->
            assertMinTarget(
                composeTestRule.onNodeWithContentDescription(res.getString(descRes))
                    .performScrollTo().assertIsDisplayed().assertIsEnabled().getBoundsInRoot(),
                label,
            )
        }
        val resetBtn = composeTestRule.onNodeWithContentDescription(res.getString(R.string.board_lasso_rotate_reset))
            .performScrollTo().assertIsDisplayed().assertIsNotEnabled()
        assertMinTarget(resetBtn.getBoundsInRoot(), "Reset rotation")
        return resetBtn
    }

    private fun leftBtnClicks(res: android.content.res.Resources) {
        composeTestRule.onNodeWithContentDescription(res.getString(R.string.board_lasso_rotate_left))
            .performScrollTo().performClick()
        composeTestRule.onNodeWithContentDescription(res.getString(R.string.board_lasso_rotate_right))
            .performScrollTo().performClick()
        composeTestRule.onNodeWithContentDescription(res.getString(R.string.board_lasso_rotate_90))
            .performScrollTo().performClick()
    }

    private fun assertMinTarget(bounds: androidx.compose.ui.unit.DpRect, label: String) {
        assertTrue((bounds.right - bounds.left).value >= S14_MIN_TOUCH_TARGET_DP, "Expected >= 48dp width for $label")
        assertTrue((bounds.bottom - bounds.top).value >= S14_MIN_TOUCH_TARGET_DP, "Expected >= 48dp height for $label")
    }
}
