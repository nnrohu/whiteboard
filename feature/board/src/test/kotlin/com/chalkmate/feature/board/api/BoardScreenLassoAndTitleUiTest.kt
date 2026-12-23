package com.chalkmate.feature.board.api

import androidx.activity.ComponentActivity
import androidx.compose.material3.ColorScheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsEnabled
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.assertIsNotSelected
import androidx.compose.ui.test.assertIsSelected
import androidx.compose.ui.test.getBoundsInRoot
import androidx.compose.ui.test.isRoot
import androidx.compose.ui.test.junit4.accessibility.enableAccessibilityChecks
import androidx.compose.ui.test.junit4.v2.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performTextClearance
import androidx.compose.ui.test.performTextInput
import androidx.compose.ui.test.tryPerformAccessibilityChecks
import com.chalkmate.core.designsystem.ChalkmateTheme
import com.chalkmate.core.model.CanvasOp
import com.chalkmate.core.model.PageId
import com.chalkmate.feature.board.R
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import kotlin.math.max
import kotlin.math.min
import kotlin.math.pow
import kotlin.test.assertEquals
import kotlin.test.assertTrue

private const val S6_MIN_TOUCH_TARGET_DP = 48f

@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [36], qualifiers = "w1280dp-h800dp-land-xhdpi")
class BoardScreenLassoAndTitleUiTest {
    @get:Rule
    val composeTestRule = createAndroidComposeRule<ComponentActivity>()

    @Test
    fun `lasso button sits in tool selectable group forwards selection and populates slot state`() {
        var lassoActive by mutableStateOf(false)
        var capturedSlot: BoardPageSlotState? = null
        val base = BoardScreenTestFixtures.sampleUiState()
        val selected = base.currentStrokes.take(2).map { it.id }

        composeTestRule.setContent {
            ChalkmateTheme(darkTheme = false) {
                BoardScreen(
                    uiState = base.copy(
                        isLassoActive = lassoActive,
                        selectedElementIds = if (lassoActive) selected else emptyList(),
                    ),
                    onSelectLasso = { lassoActive = true },
                ) { slotState ->
                    capturedSlot = slotState
                    TestStrokeCanvasStandIn(slotState)
                }
            }
        }

        val res = composeTestRule.activity.resources
        val lassoButton = composeTestRule.onNodeWithContentDescription(res.getString(R.string.board_tool_lasso))
        assertMinTouchTarget(lassoButton.getBoundsInRoot(), "Lasso tool")
        assertEquals(Role.RadioButton, lassoButton.fetchSemanticsNode().config[SemanticsProperties.Role])
        lassoButton.assertIsNotSelected()
        composeTestRule.onNodeWithContentDescription(res.getString(R.string.board_tool_pen)).assertIsSelected()

        lassoButton.performClick()
        composeTestRule.waitForIdle()
        lassoButton.assertIsSelected()
        composeTestRule.onNodeWithContentDescription(res.getString(R.string.board_tool_pen)).assertIsNotSelected()
        val slot = requireNotNull(capturedSlot)
        assertTrue(slot.lassoEnabled)
        assertEquals(selected, slot.selectedElementIds)
    }

    @Test
    fun `lasso selection bar announces count with polite live region and invokes actions`() {
        val base = BoardScreenTestFixtures.sampleUiState(isLassoActive = true)
        var selectedCount by mutableStateOf(2)
        var duplicateClicks = 0
        var deleteClicks = 0
        var clearClicks = 0

        composeTestRule.setContent {
            ChalkmateTheme(darkTheme = false) {
                BoardScreen(
                    uiState = base.copy(selectedElementIds = base.currentStrokes.take(selectedCount).map { it.id }),
                    onDuplicateSelection = { duplicateClicks++ },
                    onDeleteSelection = { deleteClicks++ },
                    onClearSelection = { clearClicks++ },
                ) { slotState -> TestStrokeCanvasStandIn(slotState) }
            }
        }

        val res = composeTestRule.activity.resources
        val twoLabel = res.getQuantityString(R.plurals.board_lasso_selection_count, 2, 2)
        val countNode = composeTestRule.onNodeWithText(twoLabel)
        countNode.assertIsDisplayed()
        assertEquals(LiveRegionMode.Polite, countNode.fetchSemanticsNode().config[SemanticsProperties.LiveRegion])

        val duplicateBtn = composeTestRule.onNodeWithContentDescription(res.getString(R.string.board_lasso_duplicate))
        val deleteBtn = composeTestRule.onNodeWithContentDescription(res.getString(R.string.board_lasso_delete))
        val clearBtn = composeTestRule.onNodeWithContentDescription(res.getString(R.string.board_lasso_clear))
        assertMinTouchTarget(duplicateBtn.getBoundsInRoot(), "Duplicate selection")
        assertMinTouchTarget(deleteBtn.getBoundsInRoot(), "Delete selection")
        assertMinTouchTarget(clearBtn.getBoundsInRoot(), "Clear selection")

        duplicateBtn.performClick()
        deleteBtn.performClick()
        clearBtn.performClick()
        assertEquals(1, duplicateClicks)
        assertEquals(1, deleteClicks)
        assertEquals(1, clearClicks)

        selectedCount = 1
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithText(res.getQuantityString(R.plurals.board_lasso_selection_count, 1, 1))
            .assertIsDisplayed()

        selectedCount = 0
        composeTestRule.waitForIdle()
        duplicateBtn.assertDoesNotExist()
    }

    @Test
    fun `present button meets 48dp target and invokes callback`() {
        var presentClicks = 0
        composeTestRule.setContent {
            ChalkmateTheme(darkTheme = false) {
                BoardScreen(
                    uiState = BoardScreenTestFixtures.multiBackgroundUiState(),
                    onPresentClick = { presentClicks++ },
                ) { slotState -> TestStrokeCanvasStandIn(slotState) }
            }
        }

        val res = composeTestRule.activity.resources
        val presentBtn = composeTestRule.onNodeWithContentDescription(res.getString(R.string.board_action_present))
        assertMinTouchTarget(presentBtn.getBoundsInRoot(), "Present")
        presentBtn.performClick()
        assertEquals(1, presentClicks)
    }

    @Test
    fun `edit title dialog validates 80 chars toggles clear button and emits save and clear`() {
        val state = BoardScreenTestFixtures.multiBackgroundUiState()
        val page1Id = state.pages[0].id
        val page2Id = state.pages[1].id
        val saved = mutableListOf<Pair<PageId, String?>>()

        composeTestRule.setContent {
            ChalkmateTheme(darkTheme = false) {
                BoardScreen(
                    uiState = state,
                    onSetPageTitle = { pageId, title -> saved += pageId to title },
                ) { slotState -> TestStrokeCanvasStandIn(slotState) }
            }
        }

        val res = composeTestRule.activity.resources
        composeTestRule.onNodeWithText(res.getString(R.string.board_page_counter, 2, 3)).performClick()
        composeTestRule.waitForIdle()

        // Untitled page 2: Clear disabled.
        val editPage2 = composeTestRule.onNodeWithContentDescription(
            res.getString(R.string.board_page_edit_title_description, 2),
        )
        assertMinTouchTarget(editPage2.getBoundsInRoot(), "Edit title page 2")
        editPage2.performClick()
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithText(res.getString(R.string.board_page_title_action_clear)).assertIsNotEnabled()

        val fieldLabel = res.getString(R.string.board_page_title_field_label)
        val tooLong = "x".repeat(CanvasOp.BOARD_TITLE_MAX_CODE_POINTS + 1)
        composeTestRule.onNodeWithText(fieldLabel).performTextInput(tooLong)
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithText(
            res.getString(R.string.board_page_title_counter, 81, CanvasOp.BOARD_TITLE_MAX_CODE_POINTS),
        ).assertIsDisplayed()
        composeTestRule.onNodeWithText(res.getString(R.string.board_page_title_action_save)).assertIsNotEnabled()
        composeTestRule.onNodeWithText("Board title length must be 1..80 code points, got 81").assertIsDisplayed()

        composeTestRule.onNodeWithText(fieldLabel).performTextClearance()
        composeTestRule.onNodeWithText(fieldLabel).performTextInput("Quadratics")
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithText(res.getString(R.string.board_page_title_action_save))
            .assertIsEnabled()
            .performClick()
        composeTestRule.waitForIdle()
        assertEquals(listOf<Pair<PageId, String?>>(page2Id to "Quadratics"), saved)

        // Titled page 1: Clear enabled and passes null.
        composeTestRule.onNodeWithContentDescription(res.getString(R.string.board_page_edit_title_description, 1))
            .performClick()
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithText(res.getString(R.string.board_page_title_action_clear))
            .assertIsEnabled()
            .performClick()
        composeTestRule.waitForIdle()
        assertEquals(listOf<Pair<PageId, String?>>(page2Id to "Quadratics", page1Id to null), saved)
    }

    @Test
    fun `accessibility checks pass for lasso selection bar and page title dialog in both themes`() {
        composeTestRule.enableAccessibilityChecks()
        var darkTheme by mutableStateOf(false)
        val base = BoardScreenTestFixtures.multiBackgroundUiState()
        val selected = base.currentStrokes.take(2).map { it.id }

        composeTestRule.setContent {
            ChalkmateTheme(darkTheme = darkTheme) {
                BoardScreen(
                    uiState = base.copy(isLassoActive = true, selectedElementIds = selected),
                ) { slotState -> TestStrokeCanvasStandIn(slotState) }
            }
        }

        val res = composeTestRule.activity.resources
        listOf(false, true).forEach { dark ->
            darkTheme = dark
            composeTestRule.waitForIdle()
            composeTestRule.onAllNodes(isRoot()).tryPerformAccessibilityChecks()

            composeTestRule.onNodeWithText(res.getString(R.string.board_page_counter, 2, 3)).performClick()
            composeTestRule.waitForIdle()
            composeTestRule.onAllNodes(isRoot()).tryPerformAccessibilityChecks()

            composeTestRule.onNodeWithContentDescription(res.getString(R.string.board_page_edit_title_description, 1))
                .performClick()
            composeTestRule.waitForIdle()
            composeTestRule.onAllNodes(isRoot()).tryPerformAccessibilityChecks()

            composeTestRule.onNodeWithText(res.getString(R.string.board_page_title_action_cancel)).performClick()
            composeTestRule.waitForIdle()
            composeTestRule.onNodeWithText(res.getString(R.string.board_page_list_item_number, 2)).performClick()
            composeTestRule.waitForIdle()
        }
    }

    @Test
    fun `lasso selection bar tokens meet contrast ratios in light and dark themes`() {
        var darkTheme by mutableStateOf(false)
        var capturedScheme: ColorScheme? = null
        composeTestRule.setContent {
            ChalkmateTheme(darkTheme = darkTheme) {
                capturedScheme = MaterialTheme.colorScheme
            }
        }
        listOf(false, true).forEach { dark ->
            darkTheme = dark
            composeTestRule.waitForIdle()
            val scheme = requireNotNull(capturedScheme)
            val surface = ChalkmateTheme.colors(darkTheme = dark).board.toolbarSurface
            val label = if (dark) "dark" else "light"
            assertTrue(
                contrastRatio(scheme.onSurface, surface) >= 4.5,
                "Selection count text on toolbarSurface ($label) must be >= 4.5:1",
            )
            assertTrue(
                contrastRatio(scheme.error, surface) >= 3.0,
                "Delete selection icon on toolbarSurface ($label) must be >= 3:1",
            )
        }
    }

    private fun assertMinTouchTarget(bounds: androidx.compose.ui.unit.DpRect, label: String) {
        assertTrue((bounds.right - bounds.left).value >= S6_MIN_TOUCH_TARGET_DP, "Expected >= 48dp width for $label")
        assertTrue((bounds.bottom - bounds.top).value >= S6_MIN_TOUCH_TARGET_DP, "Expected >= 48dp height for $label")
    }

    private fun contrastRatio(foreground: Color, background: Color): Double {
        val l1 = relativeLuminance(foreground)
        val l2 = relativeLuminance(background)
        return (max(l1, l2) + 0.05) / (min(l1, l2) + 0.05)
    }

    private fun relativeLuminance(color: Color): Double {
        fun linearize(channel: Float): Double {
            val c = channel.toDouble()
            return if (c <= 0.04045) c / 12.92 else ((c + 0.055) / 1.055).pow(2.4)
        }
        return 0.2126 * linearize(color.red) +
            0.7152 * linearize(color.green) +
            0.0722 * linearize(color.blue)
    }
}
