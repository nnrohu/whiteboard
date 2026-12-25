package com.chalkmate.feature.board.api

import androidx.activity.ComponentActivity
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsEnabled
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.assertIsNotSelected
import androidx.compose.ui.test.assertIsSelected
import androidx.compose.ui.test.getBoundsInRoot
import androidx.compose.ui.test.isRoot
import androidx.compose.ui.test.junit4.accessibility.enableAccessibilityChecks
import androidx.compose.ui.test.junit4.v2.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.tryPerformAccessibilityChecks
import com.chalkmate.core.designsystem.ChalkmateTheme
import com.chalkmate.core.model.PageBackground
import com.chalkmate.core.model.PageId
import com.chalkmate.feature.board.R
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

private const val S5_MIN_TOUCH_TARGET_DP = 48f

@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [36], qualifiers = "w1280dp-h800dp-land-xhdpi")
class BoardScreenBackgroundAndJumpUiTest {
    @get:Rule
    val composeTestRule = createAndroidComposeRule<ComponentActivity>()

    @Test
    fun `background picker button reports active state shows radio choices selects and disables`() {
        var isReady by mutableStateOf(true)
        var isCorrupt by mutableStateOf(false)
        val picked = mutableListOf<PageBackground>()
        var capturedSlot: BoardPageSlotState? = null
        composeTestRule.setContent {
            ChalkmateTheme(darkTheme = false) {
                BoardScreen(
                    uiState = BoardScreenTestFixtures.multiBackgroundUiState(
                        currentPageIndex = 1,
                        isReady = isReady,
                        isCorrupt = isCorrupt,
                    ),
                    onPageBackgroundSelected = { picked += it },
                ) { slotState ->
                    capturedSlot = slotState
                    TestStrokeCanvasStandIn(slotState)
                }
            }
        }

        val res = composeTestRule.activity.resources
        val slot = requireNotNull(capturedSlot)
        assertEquals(PageBackground.RULED, slot.pageBackground)
        assertEquals(ChalkmateTheme.colors(darkTheme = false).board.patternLine, slot.patternLineColor)
        assertEquals(ChalkmateTheme.colors(darkTheme = false).board.patternDot, slot.patternDotColor)

        val bgButton = composeTestRule.onNodeWithContentDescription(res.getString(R.string.board_page_background))
        assertMinTouchTarget(bgButton.getBoundsInRoot(), "Page background")
        assertEquals(
            res.getString(R.string.board_page_background_ruled),
            bgButton.fetchSemanticsNode().config[SemanticsProperties.StateDescription],
        )

        bgButton.performClick()
        composeTestRule.waitForIdle()
        val plain = composeTestRule.onNodeWithText(res.getString(R.string.board_page_background_plain))
        val ruled = composeTestRule.onNodeWithText(res.getString(R.string.board_page_background_ruled))
        val grid = composeTestRule.onNodeWithText(res.getString(R.string.board_page_background_grid))
        val dots = composeTestRule.onNodeWithText(res.getString(R.string.board_page_background_dots))

        plain.assertIsNotSelected()
        ruled.assertIsSelected()
        grid.assertIsNotSelected()
        dots.assertIsNotSelected()
        assertEquals(Role.RadioButton, ruled.fetchSemanticsNode().config[SemanticsProperties.Role])
        assertMinTouchTarget(grid.getBoundsInRoot(), "Grid option")

        grid.performClick()
        composeTestRule.waitForIdle()
        assertEquals(listOf(PageBackground.GRID), picked)
        composeTestRule.onNodeWithText(res.getString(R.string.board_page_background_dots)).assertDoesNotExist()

        isReady = false
        composeTestRule.waitForIdle()
        bgButton.assertIsNotEnabled()

        isReady = true
        isCorrupt = true
        composeTestRule.waitForIdle()
        bgButton.assertIsNotEnabled()
    }

    @Test
    fun `page counter opens metadata page jump sheet selects page closes and disables when unavailable`() {
        var isReady by mutableStateOf(true)
        var isCorrupt by mutableStateOf(false)
        val jumped = mutableListOf<PageId>()
        var loadThumbnailsCalls = 0
        val state = BoardScreenTestFixtures.multiBackgroundUiState(currentPageIndex = 1)
        val page3Id = state.pages[2].id
        composeTestRule.setContent {
            ChalkmateTheme(darkTheme = false) {
                BoardScreen(
                    uiState = state.copy(isReady = isReady, isCorrupt = isCorrupt),
                    onJumpToPage = { jumped += it },
                    onLoadPageThumbnails = { loadThumbnailsCalls++ },
                ) { slotState -> TestStrokeCanvasStandIn(slotState) }
            }
        }

        val res = composeTestRule.activity.resources
        val counter = composeTestRule.onNodeWithText(res.getString(R.string.board_page_counter, 2, 3))
        counter.assertIsEnabled()
        assertEquals(Role.Button, counter.fetchSemanticsNode().config[SemanticsProperties.Role])
        assertMinTouchTarget(counter.getBoundsInRoot(), "Page counter")

        counter.performClick()
        composeTestRule.waitForIdle()
        assertEquals(1, loadThumbnailsCalls)
        composeTestRule.onNodeWithText(res.getString(R.string.board_page_list_title)).assertIsDisplayed()

        val page1Row = composeTestRule.onNodeWithText(res.getString(R.string.board_page_list_item_title, 1, "Warm-up"))
        val page2Row = composeTestRule.onNodeWithText(res.getString(R.string.board_page_list_item_number, 2))
        val page3Row = composeTestRule.onNodeWithText(res.getString(R.string.board_page_list_item_number, 3))
        page1Row.assertIsNotSelected()
        page2Row.assertIsSelected()
        page3Row.assertIsNotSelected()
        assertMinTouchTarget(page3Row.getBoundsInRoot(), "Page 3 row")
        assertPageMetadataDisplayed(R.string.board_page_background_plain, 1)
        assertPageMetadataDisplayed(R.string.board_page_background_ruled, 6)
        assertPageMetadataDisplayed(R.string.board_page_background_grid, 0)

        page3Row.performClick()
        composeTestRule.waitForIdle()
        assertEquals(listOf(page3Id), jumped)
        composeTestRule.onNodeWithText(res.getString(R.string.board_page_list_title)).assertDoesNotExist()

        isReady = false
        composeTestRule.waitForIdle()
        counter.assertIsNotEnabled()

        isReady = true
        isCorrupt = true
        composeTestRule.waitForIdle()
        counter.assertIsNotEnabled()
    }

    private fun assertPageMetadataDisplayed(backgroundRes: Int, itemCount: Int) {
        val res = composeTestRule.activity.resources
        composeTestRule.onNodeWithText(
            res.getString(
                R.string.board_page_list_item_metadata,
                res.getString(backgroundRes),
                res.getQuantityString(R.plurals.board_page_list_item_count, itemCount, itemCount),
            ),
        ).assertIsDisplayed()
    }

    @Test
    fun `page jump announcement uses polite live region without stealing focus`() {
        composeTestRule.setContent {
            ChalkmateTheme(darkTheme = false) {
                BoardScreen(
                    uiState = BoardScreenTestFixtures.multiBackgroundUiState(
                        currentPageIndex = 1,
                        showPageJumpAnnouncement = true,
                    ),
                ) { slotState -> TestStrokeCanvasStandIn(slotState) }
            }
        }
        val res = composeTestRule.activity.resources
        val pill = composeTestRule.onNodeWithText(
            res.getQuantityString(R.plurals.board_page_area_description, 6, 2, 3, 6),
        )
        pill.assertIsDisplayed()
        assertEquals(LiveRegionMode.Polite, pill.fetchSemanticsNode().config[SemanticsProperties.LiveRegion])
        assertFalse(pill.fetchSemanticsNode().config.contains(SemanticsProperties.Focused))
    }

    @Test
    fun `share pdf and settings buttons meet 48dp targets and invoke callbacks`() {
        var shareClicks = 0
        var settingsClicks = 0
        composeTestRule.setContent {
            ChalkmateTheme(darkTheme = false) {
                BoardScreen(
                    uiState = BoardScreenTestFixtures.multiBackgroundUiState(),
                    onShareClick = { shareClicks++ },
                    onSettingsClick = { settingsClicks++ },
                ) { slotState -> TestStrokeCanvasStandIn(slotState) }
            }
        }
        val res = composeTestRule.activity.resources
        val shareButton = composeTestRule.onNodeWithContentDescription(res.getString(R.string.board_action_share_pdf))
        val settingsButton = composeTestRule.onNodeWithContentDescription(res.getString(R.string.board_action_settings))
        assertMinTouchTarget(shareButton.getBoundsInRoot(), "Share PDF")
        assertMinTouchTarget(settingsButton.getBoundsInRoot(), "Settings")

        shareButton.performClick()
        settingsButton.performClick()
        assertEquals(1, shareClicks)
        assertEquals(1, settingsClicks)
    }

    @Test
    fun `accessibility checks pass for background picker and page jump sheet in both themes`() {
        composeTestRule.enableAccessibilityChecks()
        var darkTheme by mutableStateOf(false)
        composeTestRule.setContent {
            ChalkmateTheme(darkTheme = darkTheme) {
                BoardScreen(uiState = BoardScreenTestFixtures.multiBackgroundUiState()) { slotState ->
                    TestStrokeCanvasStandIn(slotState)
                }
            }
        }
        val res = composeTestRule.activity.resources
        listOf(false, true).forEach { dark ->
            darkTheme = dark
            composeTestRule.waitForIdle()
            composeTestRule.onNodeWithContentDescription(res.getString(R.string.board_page_background)).performClick()
            composeTestRule.waitForIdle()
            composeTestRule.onAllNodes(isRoot()).tryPerformAccessibilityChecks()
            composeTestRule.onNodeWithText(res.getString(R.string.board_page_background_ruled)).performClick()
            composeTestRule.waitForIdle()

            composeTestRule.onNodeWithText(res.getString(R.string.board_page_counter, 2, 3)).performClick()
            composeTestRule.waitForIdle()
            composeTestRule.onAllNodes(isRoot()).tryPerformAccessibilityChecks()
            composeTestRule.onNodeWithText(res.getString(R.string.board_page_list_item_number, 2)).performClick()
            composeTestRule.waitForIdle()
        }
    }

    private fun assertMinTouchTarget(bounds: androidx.compose.ui.unit.DpRect, label: String) {
        assertTrue((bounds.right - bounds.left).value >= S5_MIN_TOUCH_TARGET_DP, "Expected >= 48dp width for $label")
        assertTrue((bounds.bottom - bounds.top).value >= S5_MIN_TOUCH_TARGET_DP, "Expected >= 48dp height for $label")
    }
}
