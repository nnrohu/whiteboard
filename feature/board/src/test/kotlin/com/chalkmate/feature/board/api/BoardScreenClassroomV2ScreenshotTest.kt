package com.chalkmate.feature.board.api

import androidx.activity.ComponentActivity
import androidx.compose.ui.test.junit4.v2.createAndroidComposeRule
import com.chalkmate.core.designsystem.ChalkmateTheme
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
class BoardScreenClassroomV2ScreenshotTest {
    @get:Rule
    val composeTestRule = createAndroidComposeRule<ComponentActivity>()

    @Config(qualifiers = "w360dp-h800dp-port-xhdpi")
    @Test
    fun `paste and copied announcement compact light`() = capture("board_paste_copied_light", false, clipboardState())

    @Config(qualifiers = "w360dp-h800dp-port-xhdpi")
    @Test
    fun `paste and copied announcement compact dark`() = capture("board_paste_copied_dark", true, clipboardState())

    @Config(qualifiers = "w1280dp-h800dp-land-xhdpi")
    @Test
    fun `pdf import truncated notice tablet light`() = capture("board_pdf_truncated_light", false, pdfNoticeState())

    @Config(qualifiers = "w1280dp-h800dp-land-xhdpi")
    @Test
    fun `pdf import truncated notice tablet dark`() = capture("board_pdf_truncated_dark", true, pdfNoticeState())

    private fun clipboardState(): BoardUiState {
        val base = BoardScreenTestFixtures.sampleUiState(isLassoActive = true)
        return base.copy(
            selectedElementIds = base.currentStrokes.take(2).map { it.id },
            hasClipboardItems = true,
            clipboardFeedback = ClipboardFeedback.Copied(2),
        )
    }

    private fun pdfNoticeState(): BoardUiState = BoardScreenTestFixtures.sampleUiState().copy(
        hasClipboardItems = true,
        pdfImportFeedback = PdfImportFeedback.Imported(20, 25, truncated = true),
    )

    private fun capture(name: String, darkTheme: Boolean, state: BoardUiState) {
        composeTestRule.setContent {
            ChalkmateTheme(darkTheme = darkTheme) {
                BoardScreen(uiState = state) { slotState -> TestStrokeCanvasStandIn(slotState) }
            }
        }
        composeTestRule.waitForIdle()
        captureScreenRoboImage(file = File(roborazziSystemPropertyOutputDirectory(), "$name.png"))
    }
}
