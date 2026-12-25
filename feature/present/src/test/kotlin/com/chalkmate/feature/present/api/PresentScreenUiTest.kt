package com.chalkmate.feature.present.api

import android.view.WindowManager
import androidx.activity.ComponentActivity
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.material3.ColorScheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.getBoundsInRoot
import androidx.compose.ui.test.isRoot
import androidx.compose.ui.test.junit4.accessibility.enableAccessibilityChecks
import androidx.compose.ui.test.junit4.v2.createAndroidComposeRule
import androidx.compose.ui.test.onFirst
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performKeyInput
import androidx.compose.ui.test.pressKey
import androidx.compose.ui.test.tryPerformAccessibilityChecks
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsControllerCompat
import androidx.lifecycle.SavedStateHandle
import com.chalkmate.core.designsystem.ChalkmateColors
import com.chalkmate.core.designsystem.ChalkmateTheme
import com.chalkmate.core.model.Board
import com.chalkmate.core.model.BoardId
import com.chalkmate.core.model.Page
import com.chalkmate.core.model.PageBackground
import com.chalkmate.core.model.PageId
import com.chalkmate.core.testing.api.FakeBoardReader
import com.chalkmate.core.testing.api.FakeDispatcherProvider
import com.chalkmate.feature.present.R
import kotlinx.coroutines.Dispatchers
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
import kotlin.test.assertFalse
import kotlin.test.assertTrue

private const val MIN_TOUCH_TARGET_DP = 48f

@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [36], qualifiers = "w360dp-h800dp-port-xhdpi")
class PresentScreenUiTest {
    @get:Rule
    val composeTestRule = createAndroidComposeRule<ComponentActivity>()

    @Test
    fun `accessibility checks pass across states and themes with 48dp HUD targets`() {
        composeTestRule.enableAccessibilityChecks()
        var darkTheme by mutableStateOf(false)
        var state by mutableStateOf(readyState(activePageIndex = 1))
        var prevClicks = 0
        var nextClicks = 0
        var pageListClicks = 0
        var laserClicks = 0
        var exitClicks = 0

        composeTestRule.setContent {
            ChalkmateTheme(darkTheme = darkTheme) {
                PresentScreen(
                    uiState = state,
                    onPreviousPage = { prevClicks++ },
                    onNextPage = { nextClicks++ },
                    onJumpToPage = {},
                    onToggleChrome = {},
                    onToggleLaser = { laserClicks++ },
                    onOpenPageList = { pageListClicks++ },
                    onDismissPageList = {},
                    onRetryClick = {},
                    onExitClick = { exitClicks++ },
                    pageSurface = { _, slotMod ->
                        Box(modifier = slotMod.background(ChalkmateTheme.colors.board.page))
                    },
                )
            }
        }

        assertHudTouchTargetsAndClicks(
            onExpected = {
                assertEquals(1, prevClicks)
                assertEquals(1, pageListClicks)
                assertEquals(1, nextClicks)
                assertEquals(1, laserClicks)
                assertEquals(1, exitClicks)
            },
        )

        val states = listOf(
            readyState(activePageIndex = 0),
            readyState(activePageIndex = 1, isLaserEnabled = true),
            readyState(activePageIndex = 1, isChromeVisible = false),
            readyState(activePageIndex = 1, isPageListOpen = true),
            PresentUiState(isLoading = true),
            PresentUiState(isLoading = false, errorKind = PresentErrorKind.CORRUPT_BOARD),
            PresentUiState(isLoading = false, errorKind = PresentErrorKind.MISSING_BOARD),
            PresentUiState(isLoading = false, errorKind = PresentErrorKind.LOAD_FAILED),
        )
        states.forEach { current ->
            listOf(false, true).forEach { dark ->
                state = current
                darkTheme = dark
                composeTestRule.waitForIdle()
                composeTestRule.onAllNodes(isRoot()).tryPerformAccessibilityChecks()
            }
        }
    }

    private fun assertHudTouchTargetsAndClicks(onExpected: () -> Unit) {
        val res = composeTestRule.activity.resources
        val nodes = listOf(
            composeTestRule.onNodeWithContentDescription(res.getString(R.string.present_page_previous)),
            composeTestRule.onNodeWithText(res.getString(R.string.present_page_counter, 2, 3)),
            composeTestRule.onNodeWithContentDescription(res.getString(R.string.present_page_next)),
            composeTestRule.onNodeWithContentDescription(res.getString(R.string.present_laser_pointer)),
            composeTestRule.onNodeWithContentDescription(res.getString(R.string.present_exit)),
        )
        nodes.forEach { node ->
            val bounds = node.getBoundsInRoot()
            assertTrue((bounds.right - bounds.left).value >= MIN_TOUCH_TARGET_DP)
            assertTrue((bounds.bottom - bounds.top).value >= MIN_TOUCH_TARGET_DP)
            node.performClick()
        }
        onExpected()
    }

    @OptIn(ExperimentalTestApi::class)
    @Test
    fun `keyboard left, right, and escape drive navigation and exit`() {
        var prevCount = 0
        var nextCount = 0
        var exitCount = 0
        var state by mutableStateOf(readyState(activePageIndex = 1))

        composeTestRule.setContent {
            ChalkmateTheme(darkTheme = false) {
                PresentScreen(
                    uiState = state,
                    onPreviousPage = { prevCount++ },
                    onNextPage = { nextCount++ },
                    onJumpToPage = {},
                    onToggleChrome = {},
                    onToggleLaser = {},
                    onOpenPageList = {},
                    onDismissPageList = {},
                    onRetryClick = {},
                    onExitClick = { exitCount++ },
                    pageSurface = { _, slotMod ->
                        Box(modifier = slotMod.background(ChalkmateTheme.colors.board.page))
                    },
                )
            }
        }

        composeTestRule.onRoot().performKeyInput {
            pressKey(Key.DirectionLeft)
            pressKey(Key.DirectionRight)
            pressKey(Key.Escape)
        }
        assertEquals(1, prevCount)
        assertEquals(1, nextCount)
        assertEquals(1, exitCount)

        // When page list is open, left/right/escape are left to the sheet.
        state = readyState(activePageIndex = 1, isPageListOpen = true)
        composeTestRule.waitForIdle()
        composeTestRule.onAllNodes(isRoot()).onFirst().performKeyInput {
            pressKey(Key.DirectionLeft)
            pressKey(Key.DirectionRight)
            pressKey(Key.Escape)
        }
        assertEquals(1, prevCount)
        assertEquals(1, nextCount)
        assertEquals(1, exitCount)
    }

    @OptIn(ExperimentalTestApi::class)
    @Test
    fun `clicker keys drive slide stepping, laser toggle, and sheet dismiss`() {
        var prevCount = 0
        var nextCount = 0
        var laserCount = 0
        var dismissCount = 0
        var exitCount = 0
        var state by mutableStateOf(readyState(activePageIndex = 1))

        composeTestRule.setContent {
            ChalkmateTheme(darkTheme = false) {
                PresentScreen(
                    uiState = state,
                    onPreviousPage = { prevCount++ },
                    onNextPage = { nextCount++ },
                    onJumpToPage = {},
                    onToggleChrome = {},
                    onToggleLaser = { laserCount++ },
                    onOpenPageList = {},
                    onDismissPageList = { dismissCount++ },
                    onRetryClick = {},
                    onExitClick = { exitCount++ },
                    pageSurface = { _, slotMod ->
                        Box(modifier = slotMod.background(ChalkmateTheme.colors.board.page))
                    },
                )
            }
        }

        composeTestRule.onRoot().performKeyInput {
            pressKey(Key.PageUp)
            pressKey(Key.PageDown)
            pressKey(Key.Spacebar)
            pressKey(Key.Enter)
            pressKey(Key.L)
        }
        assertEquals(1, prevCount)
        assertEquals(3, nextCount)
        assertEquals(1, laserCount)
        assertEquals(0, dismissCount)
        assertEquals(0, exitCount)

        // When page list is open, clicker/laser keys are ignored and Escape only dismisses the sheet.
        state = readyState(activePageIndex = 1, isPageListOpen = true)
        composeTestRule.waitForIdle()
        composeTestRule.onAllNodes(isRoot()).onFirst().performKeyInput {
            pressKey(Key.PageUp)
            pressKey(Key.PageDown)
            pressKey(Key.Spacebar)
            pressKey(Key.Enter)
            pressKey(Key.L)
            pressKey(Key.Escape)
        }
        assertEquals(1, prevCount)
        assertEquals(3, nextCount)
        assertEquals(1, laserCount)
        assertEquals(1, dismissCount)
        assertEquals(0, exitCount)

        // Closing the sheet restores Escape -> exit.
        state = readyState(activePageIndex = 1, isPageListOpen = false)
        composeTestRule.waitForIdle()
        composeTestRule.onRoot().performKeyInput {
            pressKey(Key.Escape)
        }
        assertEquals(1, exitCount)
    }

    @Test
    fun `error states disable retry for corrupt and missing boards and show retry for load failed`() {
        var state by mutableStateOf(PresentUiState(isLoading = false, errorKind = PresentErrorKind.CORRUPT_BOARD))
        var retryClicks = 0
        var exitClicks = 0

        composeTestRule.setContent {
            ChalkmateTheme(darkTheme = false) {
                PresentScreen(
                    uiState = state,
                    onPreviousPage = {},
                    onNextPage = {},
                    onJumpToPage = {},
                    onToggleChrome = {},
                    onToggleLaser = {},
                    onOpenPageList = {},
                    onDismissPageList = {},
                    onRetryClick = { retryClicks++ },
                    onExitClick = { exitClicks++ },
                    pageSurface = { _, slotMod -> Box(modifier = slotMod) },
                )
            }
        }

        val res = composeTestRule.activity.resources
        composeTestRule.onNodeWithText(res.getString(R.string.present_error_corrupt_title)).assertIsDisplayed()
        composeTestRule.onNodeWithText(res.getString(R.string.present_action_retry)).assertDoesNotExist()
        composeTestRule.onNodeWithText(res.getString(R.string.present_action_exit)).performClick()
        assertEquals(1, exitClicks)

        state = PresentUiState(isLoading = false, errorKind = PresentErrorKind.MISSING_BOARD)
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithText(res.getString(R.string.present_error_missing_title)).assertIsDisplayed()
        composeTestRule.onNodeWithText(res.getString(R.string.present_action_retry)).assertDoesNotExist()

        state = PresentUiState(isLoading = false, errorKind = PresentErrorKind.LOAD_FAILED)
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithText(res.getString(R.string.present_error_load_title)).assertIsDisplayed()
        composeTestRule.onNodeWithText(res.getString(R.string.present_action_retry)).performClick()
        assertEquals(1, retryClicks)

        state = readyState(activePageIndex = 0)
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithContentDescription(res.getString(R.string.present_page_previous))
            .assertIsNotEnabled()
    }

    @Test
    fun `PresentRoute sets FLAG_KEEP_SCREEN_ON while composed and restores it on dispose`() {
        val board = sampleBoard()
        val viewModel = PresentViewModel(
            savedStateHandle = SavedStateHandle(mapOf(PRESENT_BOARD_ID_ARG to board.id.value)),
            boardReader = FakeBoardReader(listOf(board)),
            dispatchers = FakeDispatcherProvider(
                main = Dispatchers.Main.immediate,
                io = Dispatchers.Main.immediate,
                default = Dispatchers.Main.immediate,
            ),
        )
        var showRoute by mutableStateOf(true)
        val flag = WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON
        val window = composeTestRule.activity.window
        window.clearFlags(flag)
        val controller = WindowCompat.getInsetsController(window, window.decorView)
        val initialBehavior = controller.systemBarsBehavior

        composeTestRule.setContent {
            ChalkmateTheme(darkTheme = false) {
                if (showRoute) {
                    PresentRoute(
                        onExitClick = { showRoute = false },
                        pageSurface = { _, slotMod -> Box(modifier = slotMod) },
                        viewModel = viewModel,
                    )
                }
            }
        }
        composeTestRule.waitForIdle()
        assertTrue((window.attributes.flags and flag) != 0)
        assertEquals(WindowInsetsControllerCompat.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE, controller.systemBarsBehavior)

        showRoute = false
        composeTestRule.waitForIdle()
        assertFalse((window.attributes.flags and flag) != 0)
        assertEquals(initialBehavior, controller.systemBarsBehavior)
    }

    @Test
    fun `HUD text, icons, laser toggle, and error cards meet contrast thresholds`() {
        var darkTheme by mutableStateOf(false)
        var capturedScheme: ColorScheme? = null
        var capturedColors: ChalkmateColors? = null
        composeTestRule.setContent {
            ChalkmateTheme(darkTheme = darkTheme) {
                capturedScheme = MaterialTheme.colorScheme
                capturedColors = ChalkmateTheme.colors
            }
        }
        listOf(false, true).forEach { dark ->
            darkTheme = dark
            composeTestRule.waitForIdle()
            val scheme = requireNotNull(capturedScheme)
            val boardColors = requireNotNull(capturedColors).board
            val hudBg = boardColors.presentHudSurface.copy(alpha = 1f)
            val theme = if (dark) "dark" else "light"
            assertTrue(contrastRatio(scheme.onSurface, hudBg) >= 4.5, "onSurface/hud ($theme)")
            assertTrue(contrastRatio(boardColors.laser, scheme.secondaryContainer) >= 3.0, "laser/selected ($theme)")
            assertTrue(contrastRatio(scheme.error, scheme.surface) >= 4.5, "error/surface ($theme)")
            assertTrue(contrastRatio(scheme.onSurfaceVariant, scheme.surface) >= 4.5, "variant/surface ($theme)")
        }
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

        fun readyState(
            activePageIndex: Int,
            isChromeVisible: Boolean = true,
            isLaserEnabled: Boolean = false,
            isPageListOpen: Boolean = false,
        ): PresentUiState {
            val board = sampleBoard()
            return PresentUiState(
                isLoading = false,
                boardId = board.id,
                boardTitle = board.title,
                pages = board.pages,
                activePageIndex = activePageIndex,
                isChromeVisible = isChromeVisible,
                isLaserEnabled = isLaserEnabled,
                isPageListOpen = isPageListOpen,
            )
        }
    }
}
