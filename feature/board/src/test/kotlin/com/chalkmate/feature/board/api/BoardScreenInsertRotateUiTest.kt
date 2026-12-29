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
    fun `compact lasso bar collapses z-order and rotation into Arrange menu with 48dp targets and a11y`() {
        composeTestRule.enableAccessibilityChecks()
        var darkTheme by mutableStateOf(false)
        val counts = mutableMapOf(
            "front" to 0,
            "back" to 0,
            "left" to 0,
            "right" to 0,
            "qtr" to 0,
            "reset" to 0,
            "flipH" to 0,
            "flipV" to 0,
        )
        val base = BoardScreenTestFixtures.sampleUiState(isLassoActive = true)
        val unrotatedStroke = base.currentStrokes.first()
        val rotatedStroke = unrotatedStroke.copy(rotation = 30.0)
        val rotatedPage = base.currentPage!!.copy(elements = listOf(rotatedStroke) + base.currentPage.elements.drop(1))
        var state by mutableStateOf(base.copy(selectedElementIds = listOf(unrotatedStroke.id)))
        val res = composeTestRule.activity.resources

        composeTestRule.setContent {
            ChalkmateTheme(darkTheme = darkTheme) {
                BoardScreen(
                    uiState = state,
                    onBringSelectionToFront = { counts["front"] = counts.getValue("front") + 1 },
                    onSendSelectionToBack = { counts["back"] = counts.getValue("back") + 1 },
                    onRotateLeft = { counts["left"] = counts.getValue("left") + 1 },
                    onRotateRight = { counts["right"] = counts.getValue("right") + 1 },
                    onRotate90 = { counts["qtr"] = counts.getValue("qtr") + 1 },
                    onResetRotation = { counts["reset"] = counts.getValue("reset") + 1 },
                    onFlipHorizontal = { counts["flipH"] = counts.getValue("flipH") + 1 },
                    onFlipVertical = { counts["flipV"] = counts.getValue("flipV") + 1 },
                ) { slotState -> TestStrokeCanvasStandIn(slotState) }
            }
        }

        verifyCompactArrangeClicksAndCounts(res, counts)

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
        clickArrangeAction(res, R.string.board_lasso_rotate_reset)
        assertEquals(1, counts.getValue("reset"))

        state = base.copy(selectedElementIds = base.currentStrokes.take(2).map { it.id })
        composeTestRule.waitForIdle()
        verifyMultiSelectionArrangeMenu(res)
    }

    private fun verifyCompactArrangeClicksAndCounts(res: android.content.res.Resources, counts: Map<String, Int>) {
        assertCompactArrangeCollapsedAndReachable(res)
        clickArrangeAction(res, R.string.board_lasso_bring_to_front)
        clickArrangeAction(res, R.string.board_lasso_send_to_back)
        clickArrangeAction(res, R.string.board_lasso_rotate_left)
        clickArrangeAction(res, R.string.board_lasso_rotate_right)
        clickArrangeAction(res, R.string.board_lasso_rotate_90)
        clickArrangeAction(res, R.string.board_lasso_flip_horizontal)
        clickArrangeAction(res, R.string.board_lasso_flip_vertical)
        val expected = mapOf(
            "front" to 1,
            "back" to 1,
            "left" to 1,
            "right" to 1,
            "qtr" to 1,
            "reset" to 0,
            "flipH" to 1,
            "flipV" to 1,
        )
        assertEquals(expected, counts)
    }

    private fun verifyMultiSelectionArrangeMenu(res: android.content.res.Resources) {
        composeTestRule.onNodeWithContentDescription(res.getString(R.string.board_lasso_arrange))
            .performScrollTo().performClick()
        composeTestRule.onNodeWithText(res.getString(R.string.board_lasso_bring_to_front)).assertIsDisplayed()
        composeTestRule.onNodeWithText(res.getString(R.string.board_lasso_flip_horizontal)).assertIsEnabled()
        composeTestRule.onNodeWithText(res.getString(R.string.board_lasso_flip_vertical)).assertIsEnabled()
        composeTestRule.onNodeWithText(res.getString(R.string.board_lasso_rotate_left)).assertDoesNotExist()
    }

    @Config(qualifiers = "w360dp-h800dp-port-xhdpi")
    @Test
    fun `compact arrange menu disables flip with talkback reason for lone shape`() {
        composeTestRule.enableAccessibilityChecks()
        val res = composeTestRule.activity.resources
        val shape = com.chalkmate.core.model.Element.Shape(
            id = com.chalkmate.core.testing.api.FakeIdGenerator().nextElementId(),
            shape = ShapeKind.RECTANGLE,
            bounds = com.chalkmate.core.model.Bounds(100.0, 100.0, 200.0, 120.0),
            style = com.chalkmate.core.model.ShapeStyle(
                stroke = com.chalkmate.core.model.ColorToken("ink.default"),
                strokeWidth = 4.0,
            ),
        )
        val base = BoardScreenTestFixtures.sampleUiState(isLassoActive = true)
        val page = base.currentPage!!.copy(elements = listOf(shape))
        val state = base.copy(
            pages = base.pages.map { if (it.id == page.id) page else it },
            currentPage = page,
            selectedElementIds = listOf(shape.id),
        )
        composeTestRule.setContent {
            ChalkmateTheme(darkTheme = false) {
                BoardScreen(uiState = state) { slotState -> TestStrokeCanvasStandIn(slotState) }
            }
        }
        composeTestRule.onNodeWithContentDescription(res.getString(R.string.board_lasso_arrange))
            .performScrollTo().performClick()
        val expectedReason = res.getString(R.string.board_lasso_flip_disabled_reason)
        listOf(R.string.board_lasso_flip_horizontal, R.string.board_lasso_flip_vertical).forEach { labelRes ->
            composeTestRule.onNodeWithText(res.getString(labelRes))
                .assertIsDisplayed()
                .assertIsNotEnabled()
                .assert(SemanticsMatcher.expectValue(SemanticsProperties.StateDescription, expectedReason))
        }
        composeTestRule.onAllNodes(isRoot()).tryPerformAccessibilityChecks()
    }

    @Config(qualifiers = "w1280dp-h800dp-land-xhdpi")
    @Test
    fun `tablet lasso bar keeps flat z-order and rotation buttons without Arrange menu`() {
        val base = BoardScreenTestFixtures.sampleUiState(isLassoActive = true)
        val state = base.copy(selectedElementIds = listOf(base.currentStrokes.first().id))
        val res = composeTestRule.activity.resources
        composeTestRule.setContent {
            ChalkmateTheme(darkTheme = false) {
                BoardScreen(uiState = state) { slotState -> TestStrokeCanvasStandIn(slotState) }
            }
        }
        composeTestRule.onNodeWithContentDescription(res.getString(R.string.board_lasso_arrange)).assertDoesNotExist()
        listOf(
            R.string.board_lasso_bring_to_front,
            R.string.board_lasso_send_to_back,
            R.string.board_lasso_rotate_left,
            R.string.board_lasso_rotate_right,
            R.string.board_lasso_rotate_90,
            R.string.board_lasso_rotate_reset,
            R.string.board_lasso_flip_horizontal,
            R.string.board_lasso_flip_vertical,
        ).forEach { descRes ->
            composeTestRule.onNodeWithContentDescription(res.getString(descRes)).assertIsDisplayed()
        }
    }

    private fun assertCompactArrangeCollapsedAndReachable(res: android.content.res.Resources) {
        listOf(
            R.string.board_lasso_bring_to_front,
            R.string.board_lasso_send_to_back,
            R.string.board_lasso_rotate_left,
            R.string.board_lasso_rotate_right,
            R.string.board_lasso_rotate_90,
            R.string.board_lasso_rotate_reset,
            R.string.board_lasso_flip_horizontal,
            R.string.board_lasso_flip_vertical,
        ).forEach { descRes ->
            composeTestRule.onNodeWithContentDescription(res.getString(descRes)).assertDoesNotExist()
        }
        val arrangeBtn = composeTestRule.onNodeWithContentDescription(res.getString(R.string.board_lasso_arrange))
            .performScrollTo().assertIsDisplayed().assertIsEnabled()
        assertMinTarget(arrangeBtn.getBoundsInRoot(), "Arrange")
        composeTestRule.onNodeWithContentDescription(res.getString(R.string.board_lasso_delete))
            .performScrollTo().assertIsDisplayed()
        composeTestRule.onNodeWithContentDescription(res.getString(R.string.board_lasso_clear))
            .performScrollTo().assertIsDisplayed()
        arrangeBtn.performClick()
        assertMinTarget(
            composeTestRule.onNodeWithText(res.getString(R.string.board_lasso_rotate_reset))
                .assertIsDisplayed().assertIsNotEnabled().getBoundsInRoot(),
            "Reset rotation row",
        )
        composeTestRule.onNodeWithText(res.getString(R.string.board_lasso_bring_to_front)).assertIsDisplayed()
        composeTestRule.onNodeWithText(res.getString(R.string.board_lasso_send_to_back)).assertIsDisplayed()
        arrangeBtn.performClick()
    }

    private fun clickArrangeAction(res: android.content.res.Resources, labelRes: Int) {
        composeTestRule.onNodeWithContentDescription(res.getString(R.string.board_lasso_arrange))
            .performScrollTo().performClick()
        composeTestRule.onNodeWithText(res.getString(labelRes)).assertIsDisplayed().assertIsEnabled().performClick()
    }

    private fun assertMinTarget(bounds: androidx.compose.ui.unit.DpRect, label: String) {
        assertTrue((bounds.right - bounds.left).value >= S14_MIN_TOUCH_TARGET_DP, "Expected >= 48dp width for $label")
        assertTrue((bounds.bottom - bounds.top).value >= S14_MIN_TOUCH_TARGET_DP, "Expected >= 48dp height for $label")
    }
}
