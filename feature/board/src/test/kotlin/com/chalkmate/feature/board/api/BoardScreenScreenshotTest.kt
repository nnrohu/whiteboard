package com.chalkmate.feature.board.api

import androidx.activity.ComponentActivity
import androidx.compose.runtime.Composable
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
import com.chalkmate.core.model.Viewport
import com.chalkmate.core.testing.api.ViewportFixtures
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

private const val DIALOG_FRAME_ADVANCES = 10

@OptIn(ExperimentalRoborazziApi::class)
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [36])
class BoardScreenScreenshotTest {
    @get:Rule
    val composeTestRule = createAndroidComposeRule<ComponentActivity>()

    @Config(qualifiers = "w1280dp-h800dp-land-xhdpi")
    @Test
    fun `tablet landscape light`() = captureBoard(
        name = "board_tablet_landscape_light",
        darkTheme = false,
    )

    @Config(qualifiers = "w1280dp-h800dp-land-xhdpi")
    @Test
    fun `tablet landscape dark`() = captureBoard(
        name = "board_tablet_landscape_dark",
        darkTheme = true,
    )

    @Config(qualifiers = "w360dp-h800dp-port-xhdpi")
    @Test
    fun `compact portrait light`() = captureBoard(
        name = "board_compact_portrait_light",
        darkTheme = false,
    )

    @Config(qualifiers = "w360dp-h800dp-port-xhdpi")
    @Test
    fun `compact portrait dark`() = captureBoard(
        name = "board_compact_portrait_dark",
        darkTheme = true,
    )

    @Config(qualifiers = "w800dp-h360dp-land-xhdpi")
    @Test
    fun `compact height landscape light`() = captureBoard(
        name = "board_compact_height_light",
        darkTheme = false,
    )

    @Config(qualifiers = "w800dp-h360dp-land-xhdpi")
    @Test
    fun `compact height landscape dark`() = captureBoard(
        name = "board_compact_height_dark",
        darkTheme = true,
    )

    @Config(qualifiers = "w360dp-h800dp-port-xhdpi", fontScale = 1.8f)
    @Test
    fun `compact portrait large font scale`() = captureBoard(
        name = "board_compact_portrait_large_font_light",
        darkTheme = false,
    )

    @Config(qualifiers = "w800dp-h360dp-land-xhdpi", fontScale = 1.8f)
    @Test
    fun `compact height large font scale`() = captureBoard(
        name = "board_compact_height_large_font_light",
        darkTheme = false,
    )

    @Config(qualifiers = "w1280dp-h800dp-land-xhdpi")
    @Test
    fun `tablet landscape zoomed light`() = captureBoard(
        name = "board_tablet_landscape_zoomed_light",
        darkTheme = false,
        viewport = ViewportFixtures.ZOOM_2X_CENTERED,
    )

    @Config(qualifiers = "w1280dp-h800dp-land-xhdpi")
    @Test
    fun `tablet landscape zoomed dark`() = captureBoard(
        name = "board_tablet_landscape_zoomed_dark",
        darkTheme = true,
        viewport = ViewportFixtures.ZOOM_2X_CENTERED,
    )

    @Config(qualifiers = "w360dp-h800dp-port-xhdpi")
    @Test
    fun `compact portrait zoomed light`() = captureBoard(
        name = "board_compact_portrait_zoomed_light",
        darkTheme = false,
        viewport = ViewportFixtures.ZOOM_2X_CENTERED,
    )

    @Config(qualifiers = "w360dp-h800dp-port-xhdpi")
    @Test
    fun `compact portrait zoomed dark`() = captureBoard(
        name = "board_compact_portrait_zoomed_dark",
        darkTheme = true,
        viewport = ViewportFixtures.ZOOM_2X_CENTERED,
    )

    @Config(qualifiers = "w800dp-h360dp-land-xhdpi")
    @Test
    fun `compact height landscape zoomed light`() = captureBoard(
        name = "board_compact_height_zoomed_light",
        darkTheme = false,
        viewport = ViewportFixtures.ZOOM_2X_CENTERED,
    )

    @Config(qualifiers = "w800dp-h360dp-land-xhdpi")
    @Test
    fun `compact height landscape zoomed dark`() = captureBoard(
        name = "board_compact_height_zoomed_dark",
        darkTheme = true,
        viewport = ViewportFixtures.ZOOM_2X_CENTERED,
    )

    @Config(qualifiers = "w360dp-h800dp-port-xhdpi")
    @Test
    fun `compact portrait colour popup open light`() {
        composeTestRule.setContent { SampleBoardContent(darkTheme = false) }
        val res = composeTestRule.activity.resources
        val overflowDesc = res.getString(
            R.string.board_palette_button_description,
            res.getString(R.string.board_color_ink_default_light),
        )
        composeTestRule.onNodeWithContentDescription(overflowDesc).performClick()
        composeTestRule.waitForIdle()
        captureScreenRoboImage(
            file = File(roborazziSystemPropertyOutputDirectory(), "board_compact_popup_open_light.png"),
        )
    }

    @Config(qualifiers = "w1280dp-h800dp-land-xhdpi")
    @Test
    fun `background picker light`() = captureBackgroundPicker(
        name = "board_background_picker_light",
        darkTheme = false,
    )

    @Config(qualifiers = "w1280dp-h800dp-land-xhdpi")
    @Test
    fun `background picker dark`() = captureBackgroundPicker(
        name = "board_background_picker_dark",
        darkTheme = true,
    )

    @Config(qualifiers = "w360dp-h800dp-port-xhdpi")
    @Test
    fun `page jump sheet light`() = capturePageJumpSheet(
        name = "board_page_jump_sheet_light",
        darkTheme = false,
    )

    @Config(qualifiers = "w360dp-h800dp-port-xhdpi")
    @Test
    fun `page jump sheet dark`() = capturePageJumpSheet(
        name = "board_page_jump_sheet_dark",
        darkTheme = true,
    )

    @Config(qualifiers = "w1280dp-h800dp-land-xhdpi")
    @Test
    fun `lasso selection bar light`() = captureLassoSelectionBar(
        name = "board_lasso_selection_bar_light",
        darkTheme = false,
    )

    @Config(qualifiers = "w1280dp-h800dp-land-xhdpi")
    @Test
    fun `lasso selection bar dark`() = captureLassoSelectionBar(
        name = "board_lasso_selection_bar_dark",
        darkTheme = true,
    )

    @Config(qualifiers = "w360dp-h800dp-port-xhdpi")
    @Test
    fun `page title dialog light`() = capturePageTitleDialog(
        name = "board_page_title_dialog_light",
        darkTheme = false,
    )

    @Config(qualifiers = "w360dp-h800dp-port-xhdpi")
    @Test
    fun `page title dialog dark`() = capturePageTitleDialog(
        name = "board_page_title_dialog_dark",
        darkTheme = true,
    )

    @Config(qualifiers = "w1280dp-h800dp-land-xhdpi")
    @Test
    fun `shape picker light`() = captureShapePicker(name = "board_shape_picker_light", darkTheme = false)

    @Config(qualifiers = "w1280dp-h800dp-land-xhdpi")
    @Test
    fun `shape picker dark`() = captureShapePicker(name = "board_shape_picker_dark", darkTheme = true)

    @Config(qualifiers = "w360dp-h800dp-port-xhdpi")
    @Test
    fun `text dialog light`() = captureTextDialog(name = "board_text_dialog_light", darkTheme = false)

    @Config(qualifiers = "w360dp-h800dp-port-xhdpi")
    @Test
    fun `text dialog dark`() = captureTextDialog(name = "board_text_dialog_dark", darkTheme = true)

    @Config(qualifiers = "w360dp-h800dp-port-xhdpi")
    @Test
    fun `image alt dialog light`() = captureImageAltDialog(name = "board_image_alt_dialog_light", darkTheme = false)

    @Config(qualifiers = "w360dp-h800dp-port-xhdpi")
    @Test
    fun `image alt dialog dark`() = captureImageAltDialog(name = "board_image_alt_dialog_dark", darkTheme = true)

    @Config(qualifiers = "w1280dp-h800dp-land-xhdpi")
    @Test
    fun `lasso edit selection bar light`() = captureLassoEditSelectionBar(
        name = "board_lasso_edit_selection_bar_light",
        darkTheme = false,
    )

    @Config(qualifiers = "w1280dp-h800dp-land-xhdpi")
    @Test
    fun `lasso edit selection bar dark`() = captureLassoEditSelectionBar(
        name = "board_lasso_edit_selection_bar_dark",
        darkTheme = true,
    )

    @Config(qualifiers = "w360dp-h800dp-port-xhdpi")
    @Test
    fun `palette popup with thickness light`() = capturePalettePopup(
        name = "board_palette_thickness_light",
        darkTheme = false,
    )

    @Config(qualifiers = "w360dp-h800dp-port-xhdpi")
    @Test
    fun `palette popup with thickness dark`() = capturePalettePopup(
        name = "board_palette_thickness_dark",
        darkTheme = true,
    )

    @Config(qualifiers = "w360dp-h800dp-port-xhdpi")
    @Test
    fun `clear page dialog light`() = captureClearPageDialog(
        name = "board_clear_page_dialog_light",
        darkTheme = false,
    )

    @Config(qualifiers = "w360dp-h800dp-port-xhdpi")
    @Test
    fun `clear page dialog dark`() = captureClearPageDialog(
        name = "board_clear_page_dialog_dark",
        darkTheme = true,
    )

    private fun capturePalettePopup(name: String, darkTheme: Boolean) {
        val uiState = BoardScreenTestFixtures.sampleUiState()
        composeTestRule.setContent {
            ChalkmateTheme(darkTheme = darkTheme) {
                BoardScreen(uiState = uiState) { slotState -> TestStrokeCanvasStandIn(slotState) }
            }
        }
        val res = composeTestRule.activity.resources
        val colorRes = if (darkTheme) R.string.board_color_ink_default_dark else R.string.board_color_ink_default_light
        composeTestRule.onNodeWithContentDescription(
            res.getString(R.string.board_palette_button_description, res.getString(colorRes)),
        ).performScrollTo().performClick()
        composeTestRule.waitForIdle()
        captureScreenRoboImage(file = File(roborazziSystemPropertyOutputDirectory(), "$name.png"))
    }

    private fun captureClearPageDialog(name: String, darkTheme: Boolean) {
        val uiState = BoardScreenTestFixtures.sampleUiState()
        composeTestRule.setContent {
            ChalkmateTheme(darkTheme = darkTheme) {
                BoardScreen(uiState = uiState) { slotState -> TestStrokeCanvasStandIn(slotState) }
            }
        }
        val res = composeTestRule.activity.resources
        composeTestRule.onNodeWithText(
            res.getString(R.string.board_page_counter, uiState.pageNumber, uiState.pageCount),
        ).performScrollTo().performClick()
        composeTestRule.onNodeWithContentDescription(
            res.getString(R.string.board_page_clear_description, uiState.pageNumber),
        ).performClick()
        composeTestRule.waitForIdle()
        captureScreenRoboImage(file = File(roborazziSystemPropertyOutputDirectory(), "$name.png"))
    }

    private fun captureShapePicker(name: String, darkTheme: Boolean) {
        composeTestRule.setContent {
            ChalkmateTheme(darkTheme = darkTheme) {
                BoardScreen(uiState = BoardScreenTestFixtures.sampleUiState()) { slotState ->
                    TestStrokeCanvasStandIn(slotState)
                }
            }
        }
        val res = composeTestRule.activity.resources
        composeTestRule.onNodeWithContentDescription(res.getString(R.string.board_tool_shapes)).performClick()
        composeTestRule.waitForIdle()
        captureScreenRoboImage(file = File(roborazziSystemPropertyOutputDirectory(), "$name.png"))
    }

    private fun captureTextDialog(name: String, darkTheme: Boolean) {
        val base = BoardScreenTestFixtures.sampleUiState().copy(isTextToolActive = true)
        val openState = base.copy(pendingTextInsertBounds = Bounds(100.0, 100.0, 420.0, 120.0))
        captureFocusedDialog(
            name = name,
            darkTheme = darkTheme,
            closedState = base,
            openState = openState,
            triggerDescRes = R.string.board_tool_text,
            titleDescRes = R.string.board_text_dialog_add_title,
        )
    }

    private fun captureImageAltDialog(name: String, darkTheme: Boolean) {
        val base = BoardScreenTestFixtures.sampleUiState()
        val openState = base.copy(hasPendingImageInsert = true)
        captureFocusedDialog(
            name = name,
            darkTheme = darkTheme,
            closedState = base,
            openState = openState,
            triggerDescRes = R.string.board_action_insert_image,
            titleDescRes = R.string.board_image_alt_dialog_add_title,
        )
    }

    @Suppress("LongParameterList")
    private fun captureFocusedDialog(
        name: String,
        darkTheme: Boolean,
        closedState: BoardUiState,
        openState: BoardUiState,
        triggerDescRes: Int,
        titleDescRes: Int,
    ) {
        var open by mutableStateOf(false)
        composeTestRule.setContent {
            ChalkmateTheme(darkTheme = darkTheme) {
                BoardScreen(
                    uiState = if (open) openState else closedState,
                    onSelectTextTool = { open = true },
                    onInsertImageClick = { open = true },
                ) { slotState ->
                    TestStrokeCanvasStandIn(slotState)
                }
            }
        }
        composeTestRule.waitForIdle()
        val res = composeTestRule.activity.resources
        composeTestRule.onNodeWithContentDescription(res.getString(R.string.board_action_insert_menu))
            .performScrollTo()
            .performClick()
        composeTestRule.waitForIdle()
        val trigger = composeTestRule.onNodeWithText(res.getString(triggerDescRes))
        try {
            composeTestRule.mainClock.autoAdvance = false
            trigger.performClick()
            repeat(DIALOG_FRAME_ADVANCES) {
                composeTestRule.mainClock.advanceTimeByFrame()
                Shadows.shadowOf(android.os.Looper.getMainLooper()).idle()
            }
            composeTestRule.onNodeWithText(res.getString(titleDescRes)).assertIsDisplayed()
            captureScreenRoboImage(file = File(roborazziSystemPropertyOutputDirectory(), "$name.png"))
        } finally {
            composeTestRule.mainClock.autoAdvance = true
        }
    }

    private fun captureLassoEditSelectionBar(name: String, darkTheme: Boolean) {
        val textElement = Element.Text(
            id = ElementId("e_shotTxt"),
            bounds = Bounds(120.0, 140.0, 320.0, 100.0),
            text = "Title",
            style = TextStyle(TextFont.PRINT, ColorToken("ink.default"), size = 36.0),
        )
        val base = BoardScreenTestFixtures.sampleUiState(isLassoActive = true)
        val pages = base.pages.mapIndexed { idx, page ->
            if (idx == base.currentPageIndex) page.copy(elements = page.elements + textElement) else page
        }
        val state = base.copy(
            pages = pages,
            currentPage = pages[base.currentPageIndex],
            selectedElementIds = listOf(textElement.id),
        )
        composeTestRule.setContent {
            ChalkmateTheme(darkTheme = darkTheme) {
                BoardScreen(uiState = state) { slotState -> TestStrokeCanvasStandIn(slotState) }
            }
        }
        composeTestRule.waitForIdle()
        captureScreenRoboImage(file = File(roborazziSystemPropertyOutputDirectory(), "$name.png"))
    }

    private fun captureLassoSelectionBar(name: String, darkTheme: Boolean) {
        val base = BoardScreenTestFixtures.sampleUiState(isLassoActive = true)
        val selected = base.currentStrokes.take(2).map { it.id }
        composeTestRule.setContent {
            ChalkmateTheme(darkTheme = darkTheme) {
                BoardScreen(uiState = base.copy(selectedElementIds = selected)) { slotState ->
                    TestStrokeCanvasStandIn(slotState)
                }
            }
        }
        composeTestRule.waitForIdle()
        captureScreenRoboImage(
            file = File(roborazziSystemPropertyOutputDirectory(), "$name.png"),
        )
    }

    private fun capturePageTitleDialog(name: String, darkTheme: Boolean) {
        composeTestRule.setContent {
            ChalkmateTheme(darkTheme = darkTheme) {
                BoardScreen(uiState = BoardScreenTestFixtures.multiBackgroundUiState()) { slotState ->
                    TestStrokeCanvasStandIn(slotState)
                }
            }
        }
        val res = composeTestRule.activity.resources
        composeTestRule.onNodeWithText(res.getString(R.string.board_page_counter, 2, 3)).performClick()
        composeTestRule.waitForIdle()
        try {
            composeTestRule.mainClock.autoAdvance = false
            composeTestRule.onNodeWithContentDescription(res.getString(R.string.board_page_edit_title_description, 1))
                .performClick()
            repeat(DIALOG_FRAME_ADVANCES) {
                composeTestRule.mainClock.advanceTimeByFrame()
                Shadows.shadowOf(android.os.Looper.getMainLooper()).idle()
            }
            composeTestRule.onNodeWithText(res.getString(R.string.board_page_title_dialog_title, 1))
                .assertIsDisplayed()
            captureScreenRoboImage(
                file = File(roborazziSystemPropertyOutputDirectory(), "$name.png"),
            )
        } finally {
            composeTestRule.mainClock.autoAdvance = true
        }
    }

    private fun captureBackgroundPicker(name: String, darkTheme: Boolean) {
        composeTestRule.setContent {
            ChalkmateTheme(darkTheme = darkTheme) {
                BoardScreen(uiState = BoardScreenTestFixtures.multiBackgroundUiState()) { slotState ->
                    TestStrokeCanvasStandIn(slotState)
                }
            }
        }
        val res = composeTestRule.activity.resources
        composeTestRule.onNodeWithContentDescription(res.getString(R.string.board_page_background)).performClick()
        composeTestRule.waitForIdle()
        captureScreenRoboImage(
            file = File(roborazziSystemPropertyOutputDirectory(), "$name.png"),
        )
    }

    private fun capturePageJumpSheet(name: String, darkTheme: Boolean) {
        composeTestRule.setContent {
            ChalkmateTheme(darkTheme = darkTheme) {
                BoardScreen(uiState = BoardScreenTestFixtures.multiBackgroundUiState()) { slotState ->
                    TestStrokeCanvasStandIn(slotState)
                }
            }
        }
        val res = composeTestRule.activity.resources
        composeTestRule.onNodeWithText(res.getString(R.string.board_page_counter, 2, 3)).performClick()
        composeTestRule.waitForIdle()
        captureScreenRoboImage(
            file = File(roborazziSystemPropertyOutputDirectory(), "$name.png"),
        )
    }

    private fun captureBoard(name: String, darkTheme: Boolean, viewport: Viewport = Viewport.FIT) {
        composeTestRule.setContent { SampleBoardContent(darkTheme = darkTheme, viewport = viewport) }
        composeTestRule.waitForIdle()
        captureScreenRoboImage(
            file = File(roborazziSystemPropertyOutputDirectory(), "$name.png"),
        )
    }

    @Composable
    private fun SampleBoardContent(darkTheme: Boolean, viewport: Viewport = Viewport.FIT) {
        ChalkmateTheme(darkTheme = darkTheme) {
            BoardScreen(uiState = BoardScreenTestFixtures.sampleUiState(viewport = viewport)) { slotState ->
                TestStrokeCanvasStandIn(slotState)
            }
        }
    }
}
