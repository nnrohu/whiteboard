package com.chalkmate.feature.board.api

import androidx.activity.ComponentActivity
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.test.getBoundsInRoot
import androidx.compose.ui.test.junit4.v2.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performClick
import androidx.compose.ui.unit.DpSize
import androidx.compose.ui.unit.dp
import com.chalkmate.core.designsystem.ChalkmateTheme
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

private val S3_TABLET_LANDSCAPE_SIZE = DpSize(1280.dp, 800.dp)
private val S3_COMPACT_PORTRAIT_SIZE = DpSize(360.dp, 800.dp)
private val S3_COMPACT_HEIGHT_SIZE = DpSize(800.dp, 360.dp)

@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [36], qualifiers = "w1280dp-h800dp-land-xhdpi")
class BoardScreenSprint3UiTest {
    @get:Rule
    val composeTestRule = createAndroidComposeRule<ComponentActivity>()

    @Test
    fun `all boards button sits at rail top on wider layouts and page bar start on compact portrait`() {
        var clicks = 0
        var windowSize by mutableStateOf(S3_TABLET_LANDSCAPE_SIZE)
        composeTestRule.setContent {
            ChalkmateTheme(darkTheme = false) {
                Box(modifier = Modifier.size(windowSize)) {
                    BoardScreen(
                        uiState = BoardScreenTestFixtures.sampleUiState(),
                        onAllBoardsClick = { clicks++ },
                    ) { slotState -> TestStrokeCanvasStandIn(slotState) }
                }
            }
        }
        val res = composeTestRule.activity.resources
        val allBoardsNode = composeTestRule.onNodeWithContentDescription(
            res.getString(R.string.board_action_all_boards),
        )
        val penNode = composeTestRule.onNodeWithContentDescription(res.getString(R.string.board_tool_pen))
        val prevNode = composeTestRule.onNodeWithContentDescription(res.getString(R.string.board_page_previous))

        val tabletAll = allBoardsNode.getBoundsInRoot()
        val tabletPen = penNode.getBoundsInRoot()
        assertTrue(tabletAll.top < tabletPen.top, "Tablet rail places All boards above tools")
        allBoardsNode.performClick()
        assertEquals(1, clicks)

        windowSize = S3_COMPACT_HEIGHT_SIZE
        composeTestRule.waitForIdle()
        val landAll = allBoardsNode.getBoundsInRoot()
        val landPen = penNode.getBoundsInRoot()
        assertTrue(landAll.top < landPen.top, "Compact-height rail places All boards above tools")

        windowSize = S3_COMPACT_PORTRAIT_SIZE
        composeTestRule.waitForIdle()
        val phoneAll = allBoardsNode.getBoundsInRoot()
        val phonePrev = prevNode.getBoundsInRoot()
        assertTrue(phoneAll.left < phonePrev.left, "Compact portrait places All boards at start of page bar")
    }

    @Test
    fun `ReportDrawnWhen fires for saved page image while strokes are still loading`() {
        val pageId = PageId("p_cached")
        var capturedSlot: BoardPageSlotState? = null
        composeTestRule.setContent {
            ChalkmateTheme(darkTheme = false) {
                BoardScreen(
                    uiState = BoardUiState(
                        isReady = false,
                        pendingPageId = pageId,
                        pageRevision = 42L,
                        strokesLoaded = false,
                    ),
                ) { slotState ->
                    capturedSlot = slotState
                    TestStrokeCanvasStandIn(slotState)
                }
            }
        }
        dispatchDrawAndWait()
        assertFalse(composeTestRule.activity.fullyDrawnReporter.isFullyDrawnReported)
        assertFalse(requireNotNull(capturedSlot).strokesLoaded)
        assertEquals(42L, requireNotNull(capturedSlot).pageRevision)

        composeTestRule.runOnIdle { requireNotNull(capturedSlot).onDryPageDrawn(pageId) }
        dispatchDrawAndWait()
        assertTrue(composeTestRule.activity.fullyDrawnReporter.isFullyDrawnReported)
    }

    @Test
    fun `page first preview draws strokes reports fully drawn and blocks page touches until ready`() {
        var ready by mutableStateOf(false)
        var childClicks = 0
        var capturedSlot: BoardPageSlotState? = null
        val preview = BoardScreenTestFixtures.sampleUiState(isReady = false)
        val pageId = requireNotNull(preview.currentPage).id
        composeTestRule.setContent {
            ChalkmateTheme(darkTheme = false) {
                BoardScreen(
                    uiState = preview.copy(
                        isReady = ready,
                        pageRevision = 7L,
                        strokesLoaded = true,
                    ),
                ) { slotState ->
                    capturedSlot = slotState
                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .testTag("page_preview_target")
                            .clickable { childClicks++ },
                    ) {
                        TestStrokeCanvasStandIn(slotState)
                    }
                }
            }
        }
        assertTrue(requireNotNull(capturedSlot).strokesLoaded)
        assertFalse(requireNotNull(capturedSlot).inputEnabled)
        composeTestRule.onNodeWithTag("page_preview_target").performClick()
        assertEquals(0, childClicks)

        composeTestRule.runOnIdle { requireNotNull(capturedSlot).onDryPageDrawn(pageId) }
        dispatchDrawAndWait()
        assertTrue(composeTestRule.activity.fullyDrawnReporter.isFullyDrawnReported)

        ready = true
        composeTestRule.waitForIdle()
        assertTrue(requireNotNull(capturedSlot).inputEnabled)
        composeTestRule.onNodeWithTag("page_preview_target").performClick()
        assertEquals(1, childClicks)
    }

    private fun dispatchDrawAndWait() {
        composeTestRule.waitForIdle()
        composeTestRule.runOnIdle {
            composeTestRule.activity.window.decorView.viewTreeObserver.dispatchOnDraw()
        }
    }
}
