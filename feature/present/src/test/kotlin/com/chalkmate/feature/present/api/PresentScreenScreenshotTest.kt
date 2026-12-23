package com.chalkmate.feature.present.api

import androidx.activity.ComponentActivity
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Box
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.test.junit4.v2.createAndroidComposeRule
import com.chalkmate.core.designsystem.ChalkmateDimensions
import com.chalkmate.core.designsystem.ChalkmateTheme
import com.chalkmate.core.model.Board
import com.chalkmate.core.model.BoardId
import com.chalkmate.core.model.Page
import com.chalkmate.core.model.PageBackground
import com.chalkmate.core.model.PageId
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
class PresentScreenScreenshotTest {
    @get:Rule
    val composeTestRule = createAndroidComposeRule<ComponentActivity>()

    @Test
    fun `hud shown light`() = capture("present_hud_light", false, readyState())

    @Test
    fun `hud shown dark`() = capture("present_hud_dark", true, readyState())

    @Test
    fun `laser active light`() = capture("present_laser_light", false, readyState(isLaserEnabled = true))

    @Test
    fun `laser active dark`() = capture("present_laser_dark", true, readyState(isLaserEnabled = true))

    @Test
    fun `page list sheet light`() = capture("present_page_list_light", false, readyState(isPageListOpen = true))

    @Test
    fun `page list sheet dark`() = capture("present_page_list_dark", true, readyState(isPageListOpen = true))

    @Test
    fun `error state light`() = capture("present_error_corrupt_light", false, corruptState())

    @Test
    fun `error state dark`() = capture("present_error_corrupt_dark", true, corruptState())

    private fun capture(name: String, darkTheme: Boolean, state: PresentUiState) {
        composeTestRule.setContent {
            ChalkmateTheme(darkTheme = darkTheme) {
                PresentScreen(
                    uiState = state,
                    onPreviousPage = {},
                    onNextPage = {},
                    onJumpToPage = {},
                    onToggleChrome = {},
                    onToggleLaser = {},
                    onOpenPageList = {},
                    onDismissPageList = {},
                    onRetryClick = {},
                    onExitClick = {},
                    pageSurface = { slot, slotMod ->
                        val colors = ChalkmateTheme.colors
                        Box(
                            modifier = slotMod
                                .background(colors.board.page)
                                .border(BorderStroke(ChalkmateDimensions.ToggleBorderStroke, colors.board.pageEdge)),
                            contentAlignment = Alignment.Center,
                        ) {
                            Text(
                                text = slot.page.title.orEmpty(),
                                style = MaterialTheme.typography.titleLarge,
                                color = MaterialTheme.colorScheme.onSurface,
                            )
                        }
                    },
                )
            }
        }
        composeTestRule.waitForIdle()
        captureScreenRoboImage(
            file = File(roborazziSystemPropertyOutputDirectory(), "$name.png"),
        )
    }

    private companion object {
        fun sampleBoard() = Board(
            id = BoardId("b_present01"),
            title = "Cell Biology",
            pages = listOf(
                Page(id = PageId("p_present01"), background = PageBackground.PLAIN, title = "Overview"),
                Page(id = PageId("p_present02"), background = PageBackground.RULED, title = "Mitosis"),
                Page(id = PageId("p_present03"), background = PageBackground.GRID),
            ),
        )

        fun readyState(isLaserEnabled: Boolean = false, isPageListOpen: Boolean = false): PresentUiState {
            val board = sampleBoard()
            return PresentUiState(
                isLoading = false,
                boardId = board.id,
                boardTitle = board.title,
                pages = board.pages,
                activePageIndex = 1,
                isLaserEnabled = isLaserEnabled,
                isPageListOpen = isPageListOpen,
            )
        }

        fun corruptState() = PresentUiState(
            isLoading = false,
            boardId = BoardId("b_present01"),
            errorKind = PresentErrorKind.CORRUPT_BOARD,
        )
    }
}
