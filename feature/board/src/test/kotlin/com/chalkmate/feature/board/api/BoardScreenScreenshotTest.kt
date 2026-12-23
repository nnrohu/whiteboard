package com.chalkmate.feature.board.api

import androidx.activity.ComponentActivity
import androidx.compose.runtime.Composable
import androidx.compose.ui.test.junit4.v2.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import com.chalkmate.core.designsystem.ChalkmateTheme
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
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import java.io.File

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
