package com.chalkmate.feature.home.api

import androidx.activity.ComponentActivity
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.size
import androidx.compose.material3.ColorScheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.test.SemanticsNodeInteraction
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.getBoundsInRoot
import androidx.compose.ui.test.isRoot
import androidx.compose.ui.test.junit4.accessibility.enableAccessibilityChecks
import androidx.compose.ui.test.junit4.v2.createAndroidComposeRule
import androidx.compose.ui.test.onAllNodesWithContentDescription
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.tryPerformAccessibilityChecks
import androidx.compose.ui.unit.DpSize
import androidx.compose.ui.unit.dp
import com.chalkmate.core.designsystem.ChalkmateTheme
import com.chalkmate.core.model.BoardId
import com.chalkmate.feature.home.R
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
import kotlin.test.assertTrue

private val COMPACT_PORTRAIT = DpSize(360.dp, 800.dp)
private val FOLDABLE_MEDIUM = DpSize(673.dp, 841.dp)
private val COMPACT_HEIGHT = DpSize(800.dp, 360.dp)
private val TABLET_LANDSCAPE = DpSize(1280.dp, 800.dp)
private const val MIN_TOUCH_TARGET_DP = 48f

@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [36], qualifiers = "w1280dp-h800dp-land-xhdpi")
class HomeScreenUiTest {
    @get:Rule
    val composeTestRule = createAndroidComposeRule<ComponentActivity>()

    @Test
    fun `accessibility checks pass across layouts and themes with single focus stop and custom actions`() {
        composeTestRule.enableAccessibilityChecks()
        var windowSize by mutableStateOf(COMPACT_PORTRAIT)
        var darkTheme by mutableStateOf(false)
        val presentedBoardIds = mutableListOf<BoardId>()
        val sharedBoardIds = mutableListOf<BoardId>()
        val manageTagsBoardIds = mutableListOf<BoardId>()
        var renameClicks = 0
        var deleteClicks = 0

        composeTestRule.setContent {
            ChalkmateTheme(darkTheme = darkTheme) {
                Box(modifier = Modifier.size(windowSize)) {
                    HomeScreen(
                        uiState = HomeScreenTestFixtures.populatedState(),
                        onOpenRename = { renameClicks++ },
                        onOpenDelete = { deleteClicks++ },
                        onShareBoardClick = { sharedBoardIds += it },
                        onPresentBoardClick = { presentedBoardIds += it },
                        onOpenManageTags = { manageTagsBoardIds += it },
                    )
                }
            }
        }

        val res = composeTestRule.activity.resources
        val expectedSpoken = res.getString(
            R.string.home_board_item_description,
            "Algebra — Quadratic Equations",
            res.getQuantityString(R.plurals.home_page_count, 3, 3),
            res.getString(R.string.home_edited_today_spoken, "10:42"),
        )
        val itemNode = composeTestRule.onNodeWithContentDescription(expectedSpoken)
        itemNode.assertIsDisplayed()

        val customActions = itemNode.fetchSemanticsNode().config[SemanticsActions.CustomActions]
        assertEquals(expectedBoardCustomActionLabels(res), customActions.map { it.label })
        customActions.forEach { assertTrue(it.action()) }
        assertEquals(listOf(BoardId("b_01")), presentedBoardIds)
        assertEquals(listOf(BoardId("b_01")), sharedBoardIds)
        assertEquals(listOf(BoardId("b_01")), manageTagsBoardIds)
        assertEquals(1 to 1, renameClicks to deleteClicks)

        assertMinHeight(composeTestRule.onNodeWithText(res.getString(R.string.home_action_new_board)))
        val moreButtons = composeTestRule.onAllNodesWithContentDescription(
            res.getString(R.string.home_action_more_options),
        )
        assertMinTouchTarget(moreButtons[0])

        listOf(COMPACT_PORTRAIT, FOLDABLE_MEDIUM, COMPACT_HEIGHT, TABLET_LANDSCAPE).forEach { size ->
            listOf(false, true).forEach { dark ->
                windowSize = size
                darkTheme = dark
                composeTestRule.waitForIdle()
                composeTestRule.onAllNodes(isRoot()).tryPerformAccessibilityChecks()
            }
        }
    }

    @Config(qualifiers = "w360dp-h800dp-port-xhdpi")
    @Test
    fun `compact portrait window passes accessibility checks in light and dark themes`() {
        composeTestRule.enableAccessibilityChecks()
        var darkTheme by mutableStateOf(false)
        composeTestRule.setContent {
            ChalkmateTheme(darkTheme = darkTheme) {
                HomeScreen(uiState = HomeScreenTestFixtures.populatedState())
            }
        }
        listOf(false, true).forEach { dark ->
            darkTheme = dark
            composeTestRule.waitForIdle()
            composeTestRule.onAllNodes(isRoot()).tryPerformAccessibilityChecks()
        }
    }

    @Config(qualifiers = "w673dp-h841dp-port-xhdpi")
    @Test
    fun `foldable medium width window passes accessibility checks in light and dark themes`() {
        composeTestRule.enableAccessibilityChecks()
        var darkTheme by mutableStateOf(false)
        composeTestRule.setContent {
            ChalkmateTheme(darkTheme = darkTheme) {
                HomeScreen(uiState = HomeScreenTestFixtures.populatedState())
            }
        }
        listOf(false, true).forEach { dark ->
            darkTheme = dark
            composeTestRule.waitForIdle()
            composeTestRule.onAllNodes(isRoot()).tryPerformAccessibilityChecks()
        }
    }

    @Test
    fun `empty state shows title and new board button and dialogs handle plural copy and save state`() {
        var state by mutableStateOf(HomeScreenTestFixtures.emptyState())
        var dismissed = 0
        composeTestRule.setContent {
            ChalkmateTheme(darkTheme = false) {
                HomeScreen(
                    uiState = state,
                    onDismissRename = { dismissed++ },
                )
            }
        }
        val res = composeTestRule.activity.resources
        composeTestRule.onNodeWithText(res.getString(R.string.home_empty_title)).assertIsDisplayed()

        state = HomeScreenTestFixtures.renameDialogState().let { base ->
            base.copy(renameDialog = base.renameDialog?.copy(draftTitle = "   "))
        }
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithText(res.getString(R.string.home_action_save)).assertIsNotEnabled()
        composeTestRule.onNodeWithText(res.getString(R.string.home_action_cancel)).performClick()
        assertEquals(1, dismissed)

        state = HomeScreenTestFixtures.deleteDialogState(pageCount = 1)
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithText(
            res.getQuantityString(R.plurals.home_delete_dialog_message, 1, "Algebra — Quadratic Equations", 1),
        ).assertIsDisplayed()

        state = HomeScreenTestFixtures.deleteDialogState(pageCount = 3)
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithText(
            res.getQuantityString(R.plurals.home_delete_dialog_message, 3, "Algebra — Quadratic Equations", 3),
        ).assertIsDisplayed()
    }

    @Test
    fun `settings icon and share pdf overflow menu invoke callbacks with board id`() {
        var settingsClicks = 0
        val sharedBoardIds = mutableListOf<BoardId>()
        composeTestRule.setContent {
            ChalkmateTheme(darkTheme = false) {
                HomeScreen(
                    uiState = HomeScreenTestFixtures.populatedState(),
                    onSettingsClick = { settingsClicks++ },
                    onShareBoardClick = { sharedBoardIds += it },
                )
            }
        }
        val res = composeTestRule.activity.resources
        val settingsButton = composeTestRule.onNodeWithContentDescription(res.getString(R.string.home_action_settings))
        assertMinTouchTarget(settingsButton)
        settingsButton.performClick()
        assertEquals(1, settingsClicks)

        val moreButtons = composeTestRule.onAllNodesWithContentDescription(
            res.getString(R.string.home_action_more_options),
        )
        moreButtons[1].performClick()
        val shareMenuItem = composeTestRule.onNodeWithText(res.getString(R.string.home_action_share_pdf))
        assertMinHeight(shareMenuItem)
        shareMenuItem.performClick()
        assertEquals(listOf(BoardId("b_02")), sharedBoardIds)
    }

    @Test
    fun `present overflow menu invokes callback with board id and meets touch target`() {
        val presentedBoardIds = mutableListOf<BoardId>()
        composeTestRule.setContent {
            ChalkmateTheme(darkTheme = false) {
                HomeScreen(
                    uiState = HomeScreenTestFixtures.populatedState(),
                    onPresentBoardClick = { presentedBoardIds += it },
                )
            }
        }
        val res = composeTestRule.activity.resources
        val moreButtons = composeTestRule.onAllNodesWithContentDescription(
            res.getString(R.string.home_action_more_options),
        )
        moreButtons[1].performClick()
        val presentMenuItem = composeTestRule.onNodeWithText(res.getString(R.string.home_action_present))
        assertMinHeight(presentMenuItem)
        presentMenuItem.performClick()
        assertEquals(listOf(BoardId("b_02")), presentedBoardIds)
    }

    private fun expectedBoardCustomActionLabels(res: android.content.res.Resources): List<String> = listOf(
        R.string.home_action_present,
        R.string.home_action_share_pdf,
        R.string.home_action_duplicate,
        R.string.home_action_manage_tags,
        R.string.home_action_rename,
        R.string.home_action_delete,
    ).map(res::getString)

    private fun assertMinTouchTarget(node: SemanticsNodeInteraction) {
        val bounds = node.getBoundsInRoot()
        assertTrue((bounds.right - bounds.left).value >= MIN_TOUCH_TARGET_DP)
        assertTrue((bounds.bottom - bounds.top).value >= MIN_TOUCH_TARGET_DP)
    }

    private fun assertMinHeight(node: SemanticsNodeInteraction) {
        val bounds = node.getBoundsInRoot()
        assertTrue((bounds.bottom - bounds.top).value >= MIN_TOUCH_TARGET_DP)
    }

    @Test
    fun `text meets 4_5 to 1 and icons meet 3 to 1 contrast in light and dark themes`() {
        var darkTheme by mutableStateOf(false)
        var capturedScheme: ColorScheme? = null
        composeTestRule.setContent {
            ChalkmateTheme(darkTheme = darkTheme) {
                capturedScheme = MaterialTheme.colorScheme
            }
        }
        listOf(false, true).forEach { dark ->
            darkTheme = dark
            composeTestRule.waitForIdle()
            val scheme = requireNotNull(capturedScheme)
            val theme = if (dark) "dark" else "light"
            assertTrue(contrastRatio(scheme.onSurface, scheme.surface) >= 4.5, "onSurface/surface ($theme)")
            assertTrue(
                contrastRatio(scheme.onSurfaceVariant, scheme.surface) >= 4.5,
                "onSurfaceVariant/surface ($theme)",
            )
            assertTrue(contrastRatio(scheme.onPrimary, scheme.primary) >= 4.5, "onPrimary/primary ($theme)")
            assertTrue(contrastRatio(scheme.onSurface, scheme.surface) >= 3.0, "icon onSurface/surface ($theme)")
            assertTrue(contrastRatio(scheme.error, scheme.surface) >= 4.5, "error/surface ($theme)")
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
}
