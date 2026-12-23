package com.chalkmate.feature.board.api

import androidx.activity.ComponentActivity
import androidx.compose.foundation.focusable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsEnabled
import androidx.compose.ui.test.assertIsFocused
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.getBoundsInRoot
import androidx.compose.ui.test.isRoot
import androidx.compose.ui.test.junit4.accessibility.enableAccessibilityChecks
import androidx.compose.ui.test.junit4.v2.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performKeyInput
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performSemanticsAction
import androidx.compose.ui.test.pressKey
import androidx.compose.ui.test.tryPerformAccessibilityChecks
import androidx.compose.ui.test.withKeyDown
import androidx.compose.ui.unit.DpSize
import androidx.compose.ui.unit.dp
import com.chalkmate.core.designsystem.ChalkmateTheme
import com.chalkmate.core.model.PanDirection
import com.chalkmate.core.model.Viewport
import com.chalkmate.core.testing.api.ViewportFixtures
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

private val ZOOM_TABLET_LANDSCAPE_SIZE = DpSize(1280.dp, 800.dp)
private val ZOOM_COMPACT_PORTRAIT_SIZE = DpSize(360.dp, 800.dp)
private val ZOOM_COMPACT_HEIGHT_SIZE = DpSize(800.dp, 360.dp)
private const val ZOOM_MIN_TOUCH_TARGET_DP = 48f

@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [36], qualifiers = "w1280dp-h800dp-land-xhdpi")
class BoardScreenZoomUiTest {
    @get:Rule
    val composeTestRule = createAndroidComposeRule<ComponentActivity>()

    @Test
    fun `zoom controls report level live state disabled states and 48dp targets`() {
        var viewport by mutableStateOf(Viewport.FIT)
        var zoomInCalls = 0
        var zoomOutCalls = 0
        var fitCalls = 0
        composeTestRule.setContent {
            ChalkmateTheme(darkTheme = false) {
                BoardScreen(
                    uiState = BoardScreenTestFixtures.sampleUiState(viewport = viewport),
                    onZoomOut = { zoomOutCalls++ },
                    onFitPage = { fitCalls++ },
                    onZoomIn = { zoomInCalls++ },
                ) { slotState -> TestStrokeCanvasStandIn(slotState) }
            }
        }

        val res = composeTestRule.activity.resources
        val zoomOut = composeTestRule.onNodeWithContentDescription(res.getString(R.string.board_zoom_out))
        val fitPage = composeTestRule.onNodeWithContentDescription(res.getString(R.string.board_zoom_fit))
        val zoomIn = composeTestRule.onNodeWithContentDescription(res.getString(R.string.board_zoom_in))

        zoomOut.assertIsNotEnabled()
        fitPage.assertIsNotEnabled()
        zoomIn.assertIsEnabled()
        assertEquals(
            res.getString(R.string.board_zoom_state, 100),
            fitPage.fetchSemanticsNode().config[SemanticsProperties.StateDescription],
        )
        assertEquals(
            LiveRegionMode.Polite,
            fitPage.fetchSemanticsNode().config[SemanticsProperties.LiveRegion],
        )
        listOf(zoomOut, fitPage, zoomIn).forEach { node ->
            val bounds = node.performScrollTo().getBoundsInRoot()
            assertTrue((bounds.right - bounds.left).value >= ZOOM_MIN_TOUCH_TARGET_DP)
            assertTrue((bounds.bottom - bounds.top).value >= ZOOM_MIN_TOUCH_TARGET_DP)
        }

        zoomIn.performScrollTo().performClick()
        assertEquals(1, zoomInCalls)

        viewport = Viewport.FIT.zoomAroundCenter(2.5)
        composeTestRule.waitForIdle()
        zoomOut.performScrollTo().assertIsEnabled()
        fitPage.performScrollTo().assertIsEnabled()
        zoomIn.performScrollTo().assertIsEnabled()
        composeTestRule.onNodeWithText(res.getString(R.string.board_zoom_percent, 250))
            .performScrollTo()
            .assertIsDisplayed()
        assertEquals(
            res.getString(R.string.board_zoom_state, 250),
            fitPage.fetchSemanticsNode().config[SemanticsProperties.StateDescription],
        )
        zoomOut.performScrollTo().performClick()
        fitPage.performScrollTo().performClick()
        assertEquals(1, zoomOutCalls)
        assertEquals(1, fitCalls)

        viewport = ViewportFixtures.ZOOM_4X_TOP_LEFT
        composeTestRule.waitForIdle()
        zoomIn.assertIsNotEnabled()
        zoomOut.assertIsEnabled()
    }

    @Test
    fun `move page buttons hide at fit respect edge bounds meet 48dp and forward clicks`() {
        var viewport by mutableStateOf(Viewport.FIT)
        val moves = mutableListOf<PanDirection>()
        composeTestRule.setContent {
            ChalkmateTheme(darkTheme = false) {
                BoardScreen(
                    uiState = BoardScreenTestFixtures.sampleUiState(viewport = viewport),
                    onMovePage = { moves += it },
                ) { slotState -> TestStrokeCanvasStandIn(slotState) }
            }
        }

        val res = composeTestRule.activity.resources
        val up = composeTestRule.onNodeWithContentDescription(res.getString(R.string.board_move_up))
        val down = composeTestRule.onNodeWithContentDescription(res.getString(R.string.board_move_down))
        val left = composeTestRule.onNodeWithContentDescription(res.getString(R.string.board_move_left))
        val right = composeTestRule.onNodeWithContentDescription(res.getString(R.string.board_move_right))

        up.assertDoesNotExist()
        down.assertDoesNotExist()
        left.assertDoesNotExist()
        right.assertDoesNotExist()

        viewport = ViewportFixtures.ZOOM_2X_CENTERED
        composeTestRule.waitForIdle()
        listOf(up, down, left, right).forEach { node ->
            node.assertIsDisplayed().assertIsEnabled()
            val bounds = node.getBoundsInRoot()
            assertTrue((bounds.right - bounds.left).value >= ZOOM_MIN_TOUCH_TARGET_DP)
            assertTrue((bounds.bottom - bounds.top).value >= ZOOM_MIN_TOUCH_TARGET_DP)
        }
        up.performClick()
        right.performClick()
        assertEquals(listOf(PanDirection.UP, PanDirection.RIGHT), moves)

        viewport = ViewportFixtures.ZOOM_4X_TOP_LEFT
        composeTestRule.waitForIdle()
        up.assertIsNotEnabled()
        left.assertIsNotEnabled()
        down.assertIsEnabled()
        right.assertIsEnabled()

        viewport = ViewportFixtures.ZOOM_4X_BOTTOM_RIGHT
        composeTestRule.waitForIdle()
        down.assertIsNotEnabled()
        right.assertIsNotEnabled()
        up.assertIsEnabled()
        left.assertIsEnabled()
    }

    @OptIn(ExperimentalTestApi::class)
    @Test
    fun `ctrl plus minus and zero shortcuts invoke zoom callbacks`() {
        var zoomInCalls = 0
        var zoomOutCalls = 0
        var fitCalls = 0
        val focusRequester = FocusRequester()
        composeTestRule.setContent {
            ChalkmateTheme(darkTheme = false) {
                BoardScreen(
                    uiState = BoardScreenTestFixtures.sampleUiState(viewport = ViewportFixtures.ZOOM_2X_CENTERED),
                    onZoomIn = { zoomInCalls++ },
                    onZoomOut = { zoomOutCalls++ },
                    onFitPage = { fitCalls++ },
                ) { slotState ->
                    Box(
                        modifier = Modifier
                            .testTag("board_key_target")
                            .focusRequester(focusRequester)
                            .focusable(),
                    ) {
                        TestStrokeCanvasStandIn(slotState)
                    }
                }
            }
        }
        composeTestRule.runOnIdle { focusRequester.requestFocus() }
        composeTestRule.waitForIdle()
        val target = composeTestRule.onNodeWithTag("board_key_target")
        target.assertIsFocused()
        target.performKeyInput {
            withKeyDown(Key.CtrlLeft) {
                pressKey(Key.Equals)
                pressKey(Key.Minus)
                pressKey(Key.Zero)
            }
        }
        assertEquals(1, zoomInCalls)
        assertEquals(1, zoomOutCalls)
        assertEquals(1, fitCalls)
    }

    @Config(qualifiers = "w800dp-h1280dp-port-xhdpi")
    @Test
    fun `tablet portrait places zoom controls in top bar`() {
        composeTestRule.setContent {
            ChalkmateTheme(darkTheme = false) {
                BoardScreen(uiState = BoardScreenTestFixtures.sampleUiState()) { slotState ->
                    TestStrokeCanvasStandIn(slotState)
                }
            }
        }
        val res = composeTestRule.activity.resources
        val zoomOut = composeTestRule.onNodeWithContentDescription(res.getString(R.string.board_zoom_out))
            .assertIsDisplayed()
            .getBoundsInRoot()
        val prevPage = composeTestRule.onNodeWithContentDescription(res.getString(R.string.board_page_previous))
            .getBoundsInRoot()
        assertTrue(zoomOut.top < prevPage.bottom, "Zoom controls sit in tablet portrait top bar")
    }

    @Test
    fun `zoomed page exposes scroll axis ranges and scrollBy moves viewport`() {
        var viewport by mutableStateOf(Viewport.FIT)
        val changes = mutableListOf<Viewport>()
        composeTestRule.setContent {
            ChalkmateTheme(darkTheme = false) {
                BoardScreen(
                    uiState = BoardScreenTestFixtures.sampleUiState(viewport = viewport),
                    onViewportChange = { changes += it },
                ) { slotState -> TestStrokeCanvasStandIn(slotState) }
            }
        }
        val res = composeTestRule.activity.resources
        val pageDesc = res.getQuantityString(R.plurals.board_page_area_description, 6, 2, 3, 6)
        val pageNode = composeTestRule.onNodeWithContentDescription(pageDesc)
        assertFalse(
            pageNode.fetchSemanticsNode().config.contains(SemanticsProperties.HorizontalScrollAxisRange),
        )

        viewport = ViewportFixtures.ZOOM_2X_CENTERED
        composeTestRule.waitForIdle()
        val config = pageNode.fetchSemanticsNode().config
        assertTrue(config.contains(SemanticsProperties.HorizontalScrollAxisRange))
        assertTrue(config.contains(SemanticsProperties.VerticalScrollAxisRange))

        pageNode.performSemanticsAction(SemanticsActions.ScrollBy) { action ->
            assertTrue(action(120f, 80f))
        }
        assertEquals(1, changes.size)
        assertEquals(viewport.panByPageDelta(120.0, 80.0), changes.single())
    }

    @Test
    fun `zoomed accessibility checks pass across layouts and themes`() {
        composeTestRule.enableAccessibilityChecks()
        var windowSize by mutableStateOf(ZOOM_TABLET_LANDSCAPE_SIZE)
        var darkTheme by mutableStateOf(false)
        composeTestRule.setContent {
            ChalkmateTheme(darkTheme = darkTheme) {
                Box(modifier = Modifier.size(windowSize)) {
                    BoardScreen(
                        uiState = BoardScreenTestFixtures.sampleUiState(
                            viewport = ViewportFixtures.ZOOM_2X_CENTERED,
                        ),
                    ) { slotState -> TestStrokeCanvasStandIn(slotState) }
                }
            }
        }
        listOf(ZOOM_TABLET_LANDSCAPE_SIZE, ZOOM_COMPACT_PORTRAIT_SIZE, ZOOM_COMPACT_HEIGHT_SIZE).forEach { size ->
            listOf(false, true).forEach { dark ->
                windowSize = size
                darkTheme = dark
                composeTestRule.waitForIdle()
                composeTestRule.onAllNodes(isRoot()).tryPerformAccessibilityChecks()
            }
        }
    }
}
