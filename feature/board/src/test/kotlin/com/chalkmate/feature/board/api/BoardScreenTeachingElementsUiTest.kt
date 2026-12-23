package com.chalkmate.feature.board.api

import androidx.activity.ComponentActivity
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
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
import androidx.compose.ui.test.performTextInput
import androidx.compose.ui.test.tryPerformAccessibilityChecks
import com.chalkmate.core.designsystem.ChalkmateTheme
import com.chalkmate.core.model.Bounds
import com.chalkmate.core.model.ColorToken
import com.chalkmate.core.model.Element
import com.chalkmate.core.model.ElementId
import com.chalkmate.core.model.PageId
import com.chalkmate.core.model.ShapeKind
import com.chalkmate.core.model.TextFont
import com.chalkmate.core.model.TextStyle
import com.chalkmate.core.testing.api.TeachingElementsFixtures
import com.chalkmate.feature.board.R
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import kotlin.test.assertEquals
import kotlin.test.assertTrue

private const val S7_MIN_TOUCH_TARGET_DP = 48f

@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [36], qualifiers = "w1280dp-h800dp-land-xhdpi")
class BoardScreenTeachingElementsUiTest {
    @get:Rule
    val composeTestRule = createAndroidComposeRule<ComponentActivity>()

    @Test
    fun `shape picker opens toggles filled and selects shape with 48dp targets`() {
        var selectedShape: ShapeKind? = null
        var filledToggles = 0
        var imageClicks = 0
        val base = BoardScreenTestFixtures.sampleUiState()

        composeTestRule.setContent {
            ChalkmateTheme(darkTheme = false) {
                BoardScreen(
                    uiState = base,
                    onSelectShape = { selectedShape = it },
                    onToggleShapeFilled = { filledToggles++ },
                    onInsertImageClick = { imageClicks++ },
                ) { slotState -> TestStrokeCanvasStandIn(slotState) }
            }
        }

        val res = composeTestRule.activity.resources
        val shapesBtn = composeTestRule.onNodeWithContentDescription(res.getString(R.string.board_tool_shapes))
        val textBtn = composeTestRule.onNodeWithContentDescription(res.getString(R.string.board_tool_text))
        val imageBtn = composeTestRule.onNodeWithContentDescription(res.getString(R.string.board_action_insert_image))
        assertMinTouchTarget(shapesBtn.getBoundsInRoot(), "Shapes tool")
        assertMinTouchTarget(textBtn.getBoundsInRoot(), "Text tool")
        assertMinTouchTarget(imageBtn.getBoundsInRoot(), "Insert image")

        imageBtn.performClick()
        assertEquals(1, imageClicks)

        shapesBtn.performClick()
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithText(res.getString(R.string.board_shape_filled)).performClick()
        composeTestRule.waitForIdle()
        assertEquals(1, filledToggles)

        composeTestRule.onNodeWithText(res.getString(R.string.board_shape_arrow)).performClick()
        composeTestRule.waitForIdle()
        assertEquals(ShapeKind.ARROW, selectedShape)
    }

    @Test
    fun `text dialog validates empty input switches font and size and emits save`() {
        var savedArgs: List<Any>? = null
        val base = BoardScreenTestFixtures.sampleUiState().copy(
            isTextToolActive = true,
            pendingTextInsertBounds = Bounds(100.0, 100.0, 420.0, 120.0),
        )

        composeTestRule.setContent {
            ChalkmateTheme(darkTheme = false) {
                BoardScreen(
                    uiState = base,
                    onSaveText = { text, font, color, size -> savedArgs = listOf(text, font, color, size) },
                ) { slotState -> TestStrokeCanvasStandIn(slotState) }
            }
        }

        val res = composeTestRule.activity.resources
        composeTestRule.onNodeWithText(res.getString(R.string.board_page_title_action_save)).assertIsNotEnabled()
        composeTestRule.onNodeWithText(res.getString(R.string.board_text_field_label))
            .performTextInput(TeachingElementsFixtures.HINDI_TEXT)
        composeTestRule.onNodeWithText(res.getString(R.string.board_text_font_hand)).performClick()
        composeTestRule.onNodeWithContentDescription(res.getString(R.string.board_text_size_option_description, 48))
            .performClick()
        composeTestRule.onNodeWithText(res.getString(R.string.board_page_title_action_save))
            .assertIsEnabled()
            .performClick()

        assertEquals(
            listOf<Any>(TeachingElementsFixtures.HINDI_TEXT, TextFont.HAND, ColorToken("ink.default"), 48.0),
            savedArgs,
        )
    }

    @Test
    fun `image alt dialog requires non-blank alt and emits save`() {
        var savedAlt: String? = null
        val base = BoardScreenTestFixtures.sampleUiState().copy(hasPendingImageInsert = true)

        composeTestRule.setContent {
            ChalkmateTheme(darkTheme = false) {
                BoardScreen(
                    uiState = base,
                    onConfirmImageAlt = { savedAlt = it },
                ) { slotState -> TestStrokeCanvasStandIn(slotState) }
            }
        }

        val res = composeTestRule.activity.resources
        composeTestRule.onNodeWithText(res.getString(R.string.board_image_alt_dialog_add_title)).assertIsDisplayed()
        composeTestRule.onNodeWithText(res.getString(R.string.board_page_title_action_save)).assertIsNotEnabled()
        composeTestRule.onNodeWithText(res.getString(R.string.board_image_alt_field_label))
            .performTextInput(TeachingElementsFixtures.IMAGE_ALT)
        composeTestRule.onNodeWithText(res.getString(R.string.board_page_title_action_save))
            .assertIsEnabled()
            .performClick()

        assertEquals(TeachingElementsFixtures.IMAGE_ALT, savedAlt)
    }

    @Test
    fun `lasso selection bar shows edit for single text element and reorder buttons move pages`() {
        var editClicks = 0
        val reorders = mutableListOf<Pair<PageId, Int>>()
        val textElement = Element.Text(
            id = ElementId("e_txt01"),
            bounds = Bounds(100.0, 100.0, 300.0, 100.0),
            text = "Hello",
            style = TextStyle(TextFont.PRINT, ColorToken("ink.default"), size = 36.0),
        )
        val base = BoardScreenTestFixtures.multiBackgroundUiState()
        val updatedPages = base.pages.mapIndexed { idx, page ->
            if (idx == 1) page.copy(elements = page.elements + textElement) else page
        }
        val state = base.copy(
            pages = updatedPages,
            currentPage = updatedPages[1],
            isLassoActive = true,
            selectedElementIds = listOf(textElement.id),
        )

        composeTestRule.setContent {
            ChalkmateTheme(darkTheme = false) {
                BoardScreen(
                    uiState = state,
                    onEditSelectedElement = { editClicks++ },
                    onReorderPage = { pageId, delta -> reorders += pageId to delta },
                ) { slotState -> TestStrokeCanvasStandIn(slotState) }
            }
        }

        val res = composeTestRule.activity.resources
        composeTestRule.onNodeWithText(res.getQuantityString(R.plurals.board_lasso_selection_count, 1, 1))
            .assertIsDisplayed()
        val editBtn = composeTestRule.onNodeWithContentDescription(res.getString(R.string.board_lasso_edit))
        assertMinTouchTarget(editBtn.getBoundsInRoot(), "Edit selection")
        editBtn.performClick()
        assertEquals(1, editClicks)

        composeTestRule.onNodeWithText(res.getString(R.string.board_page_counter, 2, 3)).performClick()
        composeTestRule.waitForIdle()

        val page1Up =
            composeTestRule.onNodeWithContentDescription(res.getString(R.string.board_page_move_up_description, 1))
        val page2Up =
            composeTestRule.onNodeWithContentDescription(res.getString(R.string.board_page_move_up_description, 2))
        val page3Down =
            composeTestRule.onNodeWithContentDescription(res.getString(R.string.board_page_move_down_description, 3))
        page1Up.assertIsNotEnabled()
        page3Down.assertIsNotEnabled()
        assertMinTouchTarget(page2Up.getBoundsInRoot(), "Move page 2 up")
        page2Up.assertIsEnabled().performClick()
        assertEquals(listOf(state.pages[1].id to -1), reorders)
    }

    @Test
    fun `accessibility checks pass for text dialog alt dialog and page reorder in both themes`() {
        composeTestRule.enableAccessibilityChecks()
        var darkTheme by mutableStateOf(false)
        var showText by mutableStateOf(true)
        var showAlt by mutableStateOf(false)
        val base = BoardScreenTestFixtures.multiBackgroundUiState()

        composeTestRule.setContent {
            ChalkmateTheme(darkTheme = darkTheme) {
                BoardScreen(
                    uiState = base.copy(
                        pendingTextInsertBounds = if (showText) Bounds(100.0, 100.0, 420.0, 120.0) else null,
                        hasPendingImageInsert = showAlt,
                    ),
                ) { slotState -> TestStrokeCanvasStandIn(slotState) }
            }
        }

        val res = composeTestRule.activity.resources
        listOf(false, true).forEach { dark ->
            darkTheme = dark
            showText = true
            showAlt = false
            composeTestRule.waitForIdle()
            composeTestRule.onAllNodes(isRoot()).tryPerformAccessibilityChecks()

            showText = false
            showAlt = true
            composeTestRule.waitForIdle()
            composeTestRule.onAllNodes(isRoot()).tryPerformAccessibilityChecks()

            showAlt = false
            composeTestRule.waitForIdle()
            composeTestRule.onNodeWithText(res.getString(R.string.board_page_counter, 2, 3)).performClick()
            composeTestRule.waitForIdle()
            composeTestRule.onAllNodes(isRoot()).tryPerformAccessibilityChecks()
            composeTestRule.onNodeWithText(res.getString(R.string.board_page_list_item_number, 2)).performClick()
            composeTestRule.waitForIdle()
        }
    }

    private fun assertMinTouchTarget(bounds: androidx.compose.ui.unit.DpRect, label: String) {
        assertTrue((bounds.right - bounds.left).value >= S7_MIN_TOUCH_TARGET_DP, "Expected >= 48dp width for $label")
        assertTrue((bounds.bottom - bounds.top).value >= S7_MIN_TOUCH_TARGET_DP, "Expected >= 48dp height for $label")
        // Verify semantic tree has contentDescription (non-empty) implicitly via node matchers above.
        assertEquals(true, bounds.right > bounds.left)
    }
}
