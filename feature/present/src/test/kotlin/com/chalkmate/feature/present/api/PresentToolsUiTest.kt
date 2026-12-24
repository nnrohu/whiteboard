package com.chalkmate.feature.present.api

import androidx.activity.ComponentActivity
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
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
import kotlin.test.assertTrue

private const val MIN_TOUCH_TARGET_DP = 48f
private const val PHONE_WIDTH_DP = 360f

@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [36], qualifiers = "w360dp-h800dp-port-xhdpi")
class PresentToolsUiTest {
    @get:Rule
    val composeTestRule = createAndroidComposeRule<ComponentActivity>()

    @Test
    fun `tools panel renders with 48dp targets, zero 360dp clipping, and passes light dark a11y`() {
        composeTestRule.enableAccessibilityChecks()
        var darkTheme by mutableStateOf(false)
        var spotClicks = 0
        var curtainClicks = 0
        var markupClicks = 0
        var clearClicks = 0
        var hideClicks = 0
        var state by mutableStateOf(stateWithTools(PresentFocusToolsState(isPanelOpen = true)))
        val res = composeTestRule.activity.resources

        composeTestRule.setContent {
            ChalkmateTheme(darkTheme = darkTheme) {
                PresentScreen(
                    uiState = state, onPreviousPage = {}, onNextPage = {}, onJumpToPage = {},
                    onToggleChrome = {}, onToggleLaser = {}, onOpenPageList = {}, onDismissPageList = {},
                    onRetryClick = {}, onExitClick = {}, onToggleSpotlight = { spotClicks++ },
                    onToggleCurtain = { curtainClicks++ }, onToggleQuickMarkup = { markupClicks++ },
                    onClearQuickMarkup = { clearClicks++ }, onHideToolsPanel = { hideClicks++ },
                    pageSurface = { _, slotMod ->
                        Box(modifier = slotMod.background(ChalkmateTheme.colors.board.page))
                    },
                )
            }
        }

        val toolsBtn = composeTestRule.onNodeWithContentDescription(res.getString(R.string.present_tools_button))
            .assertIsDisplayed()
        assertWithinPhoneAndTouchTarget(toolsBtn.getBoundsInRoot())

        val clearBtn = composeTestRule.onNodeWithText(res.getString(R.string.present_tools_clear_markup))
            .assertIsDisplayed()
            .assertIsNotEnabled()
        assertWithinPhoneAndTouchTarget(clearBtn.getBoundsInRoot())

        listOf(
            R.string.present_tools_spotlight,
            R.string.present_tools_curtain,
            R.string.present_tools_quick_markup,
            R.string.present_tools_hide,
        ).forEach { id ->
            val node = composeTestRule.onNodeWithText(res.getString(id)).assertIsDisplayed()
            assertWithinPhoneAndTouchTarget(node.getBoundsInRoot())
            node.performClick()
        }
        assertTrue(spotClicks == 1 && curtainClicks == 1 && markupClicks == 1 && hideClicks == 1)

        state = stateWithTools(PresentFocusToolsState(isPanelOpen = true, quickMarkupEnabled = true))
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithText(res.getString(R.string.present_tools_clear_markup))
            .assertIsEnabled()
            .performClick()
        assertTrue(clearClicks == 1)

        listOf(false, true).forEach { dark ->
            darkTheme = dark
            composeTestRule.waitForIdle()
            composeTestRule.onAllNodes(isRoot()).tryPerformAccessibilityChecks()
        }
    }

    private fun assertWithinPhoneAndTouchTarget(bounds: androidx.compose.ui.unit.DpRect) {
        assertTrue((bounds.right - bounds.left).value >= MIN_TOUCH_TARGET_DP)
        assertTrue((bounds.bottom - bounds.top).value >= MIN_TOUCH_TARGET_DP)
        assertTrue(bounds.left.value >= 0f && bounds.right.value <= PHONE_WIDTH_DP)
    }

    private fun stateWithTools(tools: PresentFocusToolsState): PresentUiState {
        val board = Board(
            id = BoardId("b_toolsUi"),
            title = "Geometry",
            pages = listOf(
                Page(id = PageId("p_toolsUi1"), background = PageBackground.PLAIN),
                Page(id = PageId("p_toolsUi2"), background = PageBackground.GRID),
            ),
        )
        return PresentUiState(
            isLoading = false,
            boardId = board.id,
            boardTitle = board.title,
            pages = board.pages,
            activePageIndex = 0,
            focusTools = tools,
        )
    }
}
