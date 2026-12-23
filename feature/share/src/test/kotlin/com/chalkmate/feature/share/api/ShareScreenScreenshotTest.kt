package com.chalkmate.feature.share.api

import androidx.activity.ComponentActivity
import androidx.compose.ui.test.junit4.v2.createAndroidComposeRule
import com.chalkmate.core.designsystem.ChalkmateTheme
import com.chalkmate.core.model.BoardId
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
@Config(sdk = [36], qualifiers = "w360dp-h800dp-port-xhdpi")
class ShareScreenScreenshotTest {
    @get:Rule
    val composeTestRule = createAndroidComposeRule<ComponentActivity>()

    @Test
    fun `ready state light`() = capture("share_ready_light", false, readyState())

    @Test
    fun `ready state dark`() = capture("share_ready_dark", true, readyState())

    @Test
    fun `exporting state light`() = capture("share_exporting_light", false, readyState(isExporting = true))

    @Test
    fun `exporting state dark`() = capture("share_exporting_dark", true, readyState(isExporting = true))

    @Test
    fun `export failed error state light`() =
        capture("share_error_export_failed_light", false, readyState(errorKind = ShareErrorKind.EXPORT_FAILED))

    @Test
    fun `export failed error state dark`() =
        capture("share_error_export_failed_dark", true, readyState(errorKind = ShareErrorKind.EXPORT_FAILED))

    @Test
    fun `corrupt board error state light`() = capture("share_error_corrupt_light", false, corruptState())

    @Test
    fun `corrupt board error state dark`() = capture("share_error_corrupt_dark", true, corruptState())

    private fun capture(name: String, darkTheme: Boolean, state: ShareUiState) {
        composeTestRule.setContent {
            ChalkmateTheme(darkTheme = darkTheme) {
                ShareScreen(
                    uiState = state,
                    onExportClick = {},
                    onRetryClick = {},
                    onBackClick = {},
                )
            }
        }
        composeTestRule.waitForIdle()
        captureScreenRoboImage(
            file = File(roborazziSystemPropertyOutputDirectory(), "$name.png"),
        )
    }

    private companion object {
        val SAMPLE_BOARD_ID = BoardId("b_share01")

        fun readyState(isExporting: Boolean = false, errorKind: ShareErrorKind? = null) = ShareUiState(
            isLoading = false,
            boardId = SAMPLE_BOARD_ID,
            boardTitle = "Algebra — Quadratic Equations",
            pageCount = 4,
            isExporting = isExporting,
            errorKind = errorKind,
        )

        fun corruptState() = ShareUiState(
            isLoading = false,
            boardId = SAMPLE_BOARD_ID,
            errorKind = ShareErrorKind.CORRUPT_BOARD,
        )
    }
}
