package com.chalkmate.feature.present.api

import androidx.activity.ComponentActivity
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Box
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.ui.Alignment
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
class PresentTimerScreenshotTest {
    @get:Rule
    val composeTestRule = createAndroidComposeRule<ComponentActivity>()

    @Test
    fun `timer panel running light`() = capture("present_timer_running_light", false, runningState())

    @Test
    fun `timer panel running dark`() = capture("present_timer_running_dark", true, runningState())

    @Test
    fun `timer expired light`() = capture("present_timer_expired_light", false, expiredState())

    @Test
    fun `timer expired dark`() = capture("present_timer_expired_dark", true, expiredState())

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
        captureScreenRoboImage(file = File(roborazziSystemPropertyOutputDirectory(), "$name.png"))
    }

    private fun runningState(): PresentUiState = readyState(
        PresentTimerState(
            mode = PresentTimerMode.MIN_5,
            isPanelOpen = true,
            remainingSeconds = 295,
            isRunning = true,
        ),
    )

    private fun expiredState(): PresentUiState = readyState(
        PresentTimerState(
            mode = PresentTimerMode.MIN_5,
            isPanelOpen = true,
            remainingSeconds = 0,
            isExpired = true,
        ),
    )

    private fun readyState(timer: PresentTimerState): PresentUiState {
        val board = Board(
            id = BoardId("b_present01"),
            title = "Cell Biology",
            pages = listOf(
                Page(id = PageId("p_present01"), background = PageBackground.PLAIN, title = "Overview"),
                Page(id = PageId("p_present02"), background = PageBackground.RULED, title = "Mitosis"),
            ),
        )
        return PresentUiState(
            isLoading = false,
            boardId = board.id,
            boardTitle = board.title,
            pages = board.pages,
            activePageIndex = 1,
            timer = timer,
        )
    }
}
