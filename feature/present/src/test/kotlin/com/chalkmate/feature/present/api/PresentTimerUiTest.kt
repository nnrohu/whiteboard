package com.chalkmate.feature.present.api

import androidx.activity.ComponentActivity
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.getBoundsInRoot
import androidx.compose.ui.test.isRoot
import androidx.compose.ui.test.junit4.accessibility.enableAccessibilityChecks
import androidx.compose.ui.test.junit4.v2.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.tryPerformAccessibilityChecks
import com.chalkmate.core.designsystem.ChalkmateTheme
import com.chalkmate.core.model.Board
import com.chalkmate.core.model.BoardId
import com.chalkmate.core.model.Page
import com.chalkmate.core.model.PageBackground
import com.chalkmate.core.model.PageId
import com.chalkmate.feature.present.R
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import kotlin.test.assertEquals
import kotlin.test.assertTrue

private const val MIN_TOUCH_TARGET_DP = 48f

@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [36], qualifiers = "w360dp-h800dp-port-xhdpi")
class PresentTimerUiTest {
    @get:Rule
    val composeTestRule = createAndroidComposeRule<ComponentActivity>()

    @Test
    fun `timer panel controls meet 48dp targets and invoke callbacks`() {
        var pickedMode: PresentTimerMode? = null
        var toggledRunning = 0
        var resetClicks = 0
        var hideClicks = 0
        var chipClicks = 0
        val state = readyState(
            PresentTimerState(
                mode = PresentTimerMode.MIN_5,
                isPanelOpen = true,
                remainingSeconds = 295,
                isRunning = true,
            ),
        )
        val res = composeTestRule.activity.resources
        composeTestRule.setContent {
            ChalkmateTheme(darkTheme = false) {
                PresentScreen(
                    uiState = state,
                    onPreviousPage = {}, onNextPage = {}, onJumpToPage = {}, onToggleChrome = {},
                    onToggleLaser = {}, onOpenPageList = {}, onDismissPageList = {}, onRetryClick = {},
                    onExitClick = {},
                    onToggleTimerPanel = { chipClicks++ }, onHideTimerPanel = { hideClicks++ },
                    onSelectTimerMode = { pickedMode = it }, onToggleTimerRunning = { toggledRunning++ },
                    onResetTimer = { resetClicks++ },
                    pageSurface = { _, mod -> Box(mod.background(ChalkmateTheme.colors.board.page)) },
                )
            }
        }
        assertMinTargetAndClick(
            composeTestRule.onNodeWithContentDescription(
                res.getString(R.string.present_timer_button_description, "04:55"),
            ),
        )
        assertMinTargetAndClick(
            composeTestRule.onNodeWithText(res.getString(R.string.present_timer_mode_10m)),
        )
        assertMinTargetAndClick(
            composeTestRule.onNodeWithText(res.getString(R.string.present_timer_pause)).performScrollTo(),
        )
        assertMinTargetAndClick(
            composeTestRule.onNodeWithText(res.getString(R.string.present_timer_reset)).performScrollTo(),
        )
        assertMinTargetAndClick(
            composeTestRule.onNodeWithText(res.getString(R.string.present_timer_hide)).performScrollTo(),
        )
        assertEquals(1, chipClicks)
        assertEquals(PresentTimerMode.MIN_10, pickedMode)
        assertEquals(1, toggledRunning)
        assertEquals(1, resetClicks)
        assertEquals(1, hideClicks)
    }

    @Test
    fun `timer panel and expired states pass light and dark accessibility checks`() {
        composeTestRule.enableAccessibilityChecks()
        var darkTheme by mutableStateOf(false)
        var state by mutableStateOf(
            readyState(
                PresentTimerState(
                    mode = PresentTimerMode.MIN_5,
                    isPanelOpen = true,
                    remainingSeconds = 295,
                    isRunning = true,
                ),
            ),
        )
        val res = composeTestRule.activity.resources
        composeTestRule.setContent {
            ChalkmateTheme(darkTheme = darkTheme) {
                PresentScreen(
                    uiState = state,
                    onPreviousPage = {}, onNextPage = {}, onJumpToPage = {}, onToggleChrome = {},
                    onToggleLaser = {}, onOpenPageList = {}, onDismissPageList = {}, onRetryClick = {},
                    onExitClick = {},
                    pageSurface = { _, mod -> Box(mod.background(ChalkmateTheme.colors.board.page)) },
                )
            }
        }
        val states = listOf(
            state,
            readyState(
                PresentTimerState(
                    mode = PresentTimerMode.MIN_5,
                    isPanelOpen = true,
                    remainingSeconds = 0,
                    isExpired = true,
                ),
            ),
            readyState(
                PresentTimerState(
                    mode = PresentTimerMode.MIN_5,
                    isPanelOpen = false,
                    remainingSeconds = 0,
                    isExpired = true,
                ),
            ),
        )
        states.forEach { current ->
            listOf(false, true).forEach { dark ->
                state = current
                darkTheme = dark
                composeTestRule.waitForIdle()
                if (current.timer.isPanelOpen && current.timer.isExpired) {
                    composeTestRule.onNodeWithText(res.getString(R.string.present_timer_times_up)).assertIsDisplayed()
                }
                composeTestRule.onAllNodes(isRoot()).tryPerformAccessibilityChecks()
            }
        }
    }

    private fun assertMinTargetAndClick(node: androidx.compose.ui.test.SemanticsNodeInteraction) {
        val bounds = node.assertIsDisplayed().getBoundsInRoot()
        assertTrue((bounds.right - bounds.left).value >= MIN_TOUCH_TARGET_DP)
        assertTrue((bounds.bottom - bounds.top).value >= MIN_TOUCH_TARGET_DP)
        node.performClick()
    }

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
