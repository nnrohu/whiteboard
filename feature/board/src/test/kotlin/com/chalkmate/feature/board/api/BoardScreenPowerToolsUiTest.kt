package com.chalkmate.feature.board.api

import androidx.activity.ComponentActivity
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsEnabled
import androidx.compose.ui.test.junit4.v2.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.chalkmate.core.designsystem.ChalkmateTheme
import com.chalkmate.core.model.ElementId
import com.chalkmate.core.model.PenWidthPreset
import com.chalkmate.feature.board.R
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import kotlin.test.assertEquals
import kotlin.test.assertTrue

@RunWith(AndroidJUnit4::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class BoardScreenPowerToolsUiTest {
    @get:Rule
    val composeTestRule = createAndroidComposeRule<ComponentActivity>()

    @Config(qualifiers = "w360dp-h800dp-port-xhdpi")
    @Test
    fun `pages sheet triggers duplicate and clear confirmation dialog`() {
        var duplicated = false
        var cleared = false
        val uiState = BoardScreenTestFixtures.sampleUiState()
        val res = composeTestRule.activity.resources
        composeTestRule.setContent {
            ChalkmateTheme(darkTheme = false) {
                BoardScreen(
                    uiState = uiState,
                    onDuplicatePage = { duplicated = true },
                    onClearPage = { cleared = true },
                ) { slotState -> TestStrokeCanvasStandIn(slotState) }
            }
        }
        composeTestRule.onNodeWithText(
            res.getString(R.string.board_page_counter, uiState.pageNumber, uiState.pageCount),
        ).performScrollTo().performClick()
        composeTestRule.onNodeWithContentDescription(
            res.getString(R.string.board_page_duplicate_description, uiState.pageNumber),
        ).assertIsDisplayed().assertIsEnabled().performClick()
        assertTrue(duplicated)

        composeTestRule.onNodeWithText(
            res.getString(R.string.board_page_counter, uiState.pageNumber, uiState.pageCount),
        ).performScrollTo().performClick()
        composeTestRule.onNodeWithContentDescription(
            res.getString(R.string.board_page_clear_description, uiState.pageNumber),
        ).assertIsDisplayed().assertIsEnabled().performClick()
        composeTestRule.onNodeWithText(
            res.getString(R.string.board_clear_page_dialog_title, uiState.itemCount, uiState.pageNumber),
        ).assertIsDisplayed()
        composeTestRule.onNodeWithText(res.getString(R.string.board_clear_page_action_confirm)).performClick()
        assertTrue(cleared)
    }

    @Config(qualifiers = "w360dp-h800dp-port-xhdpi")
    @Test
    fun `palette popup exposes pen thickness presets and lasso bar exposes z-order actions`() {
        var pickedPreset: PenWidthPreset? = null
        var broughtToFront = false
        var sentToBack = false
        val base = BoardScreenTestFixtures.sampleUiState()
        val firstId: ElementId = base.currentElements.first().id
        val uiState = base.copy(selectedElementIds = listOf(firstId))
        val res = composeTestRule.activity.resources
        composeTestRule.setContent {
            ChalkmateTheme(darkTheme = false) {
                BoardScreen(
                    uiState = uiState,
                    onSelectPenWidthPreset = { pickedPreset = it },
                    onBringSelectionToFront = { broughtToFront = true },
                    onSendSelectionToBack = { sentToBack = true },
                ) { slotState -> TestStrokeCanvasStandIn(slotState) }
            }
        }
        composeTestRule.onNodeWithContentDescription(
            res.getString(
                R.string.board_palette_button_description,
                res.getString(R.string.board_color_ink_default_light),
            ),
        ).performScrollTo().performClick()
        composeTestRule.onNodeWithText(res.getString(R.string.board_width_pen_bold)).assertIsDisplayed().performClick()
        assertEquals(PenWidthPreset.BOLD, pickedPreset)

        composeTestRule.onNodeWithContentDescription(res.getString(R.string.board_lasso_arrange))
            .performScrollTo().assertIsDisplayed().performClick()
        composeTestRule.onNodeWithText(res.getString(R.string.board_lasso_bring_to_front))
            .assertIsDisplayed().performClick()
        composeTestRule.onNodeWithContentDescription(res.getString(R.string.board_lasso_arrange))
            .performScrollTo().performClick()
        composeTestRule.onNodeWithText(res.getString(R.string.board_lasso_send_to_back))
            .assertIsDisplayed().performClick()
        assertTrue(broughtToFront)
        assertTrue(sentToBack)
    }
}
