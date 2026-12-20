package com.chalkmate.feature.board.api

import androidx.activity.ComponentActivity
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.assertCountEquals
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsEnabled
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.assertIsNotSelected
import androidx.compose.ui.test.assertIsSelected
import androidx.compose.ui.test.getBoundsInRoot
import androidx.compose.ui.test.isPopup
import androidx.compose.ui.test.isRoot
import androidx.compose.ui.test.junit4.accessibility.enableAccessibilityChecks
import androidx.compose.ui.test.junit4.v2.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.tryPerformAccessibilityChecks
import androidx.compose.ui.unit.DpSize
import androidx.compose.ui.unit.dp
import com.chalkmate.core.designsystem.ChalkmateTheme
import com.chalkmate.core.domain.api.DrawingTool
import com.chalkmate.core.model.ColorToken
import com.chalkmate.feature.board.R
import com.chalkmate.feature.board.internal.BoardLayoutSpec
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNotEquals
import kotlin.test.assertTrue

private val TABLET_LANDSCAPE_SIZE = DpSize(1280.dp, 800.dp)
private val COMPACT_PORTRAIT_SIZE = DpSize(360.dp, 800.dp)
private val COMPACT_HEIGHT_SIZE = DpSize(800.dp, 360.dp)
private const val MIN_TOUCH_TARGET_DP = 48f

@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [36], qualifiers = "w1280dp-h800dp-land-xhdpi")
class BoardScreenUiTest {
    @get:Rule
    val composeTestRule = createAndroidComposeRule<ComponentActivity>()

    @Test
    fun `selected tool and colour report Selected while disabled controls report Disabled`() {
        val state = BoardScreenTestFixtures.sampleUiState(
            currentPageIndex = 0,
            selectedTool = DrawingTool.PEN,
            penColor = ColorToken("ink.blue"),
            canUndo = false,
            canRedo = false,
        ).let { base ->
            base.copy(pages = listOf(base.pages.first()), currentPage = base.pages.first())
        }
        composeTestRule.setContent {
            ChalkmateTheme(darkTheme = false) {
                BoardScreen(uiState = state) { slotState -> TestStrokeCanvasStandIn(slotState) }
            }
        }

        val ctx = composeTestRule.activity
        composeTestRule.onNodeWithContentDescription(ctx.getString(R.string.board_tool_pen)).assertIsSelected()
        composeTestRule.onNodeWithContentDescription(ctx.getString(R.string.board_tool_highlighter))
            .assertIsNotSelected()
        composeTestRule.onNodeWithContentDescription(ctx.getString(R.string.board_tool_eraser)).assertIsNotSelected()
        composeTestRule.onNodeWithContentDescription(ctx.getString(R.string.board_color_ink_blue)).assertIsSelected()
        composeTestRule.onNodeWithContentDescription(ctx.getString(R.string.board_color_ink_default_light))
            .assertIsNotSelected()

        composeTestRule.onNodeWithContentDescription(ctx.getString(R.string.board_action_undo)).assertIsNotEnabled()
        composeTestRule.onNodeWithContentDescription(ctx.getString(R.string.board_action_redo)).assertIsNotEnabled()
        composeTestRule.onNodeWithContentDescription(ctx.getString(R.string.board_page_previous)).assertIsNotEnabled()
        composeTestRule.onNodeWithContentDescription(ctx.getString(R.string.board_page_next)).assertIsNotEnabled()
        composeTestRule.onNodeWithContentDescription(ctx.getString(R.string.board_page_add_description, 1))
            .assertIsEnabled()
    }

    @Test
    fun `swatches follow light and dark names and page area announces item count`() {
        var darkTheme by mutableStateOf(false)
        var pageIndex by mutableStateOf(1)
        composeTestRule.setContent {
            ChalkmateTheme(darkTheme = darkTheme) {
                BoardScreen(uiState = BoardScreenTestFixtures.sampleUiState(currentPageIndex = pageIndex)) { slot ->
                    TestStrokeCanvasStandIn(slot)
                }
            }
        }

        val res = composeTestRule.activity.resources
        composeTestRule.onNodeWithContentDescription(res.getString(R.string.board_color_ink_default_light))
            .assertIsDisplayed()
        composeTestRule.onNodeWithContentDescription(
            res.getQuantityString(R.plurals.board_page_area_description, 6, 2, 3, 6),
        ).assertIsDisplayed()

        darkTheme = true
        pageIndex = 0
        composeTestRule.waitForIdle()

        composeTestRule.onNodeWithContentDescription(res.getString(R.string.board_color_ink_default_dark))
            .assertIsDisplayed()
        composeTestRule.onNodeWithContentDescription(
            res.getQuantityString(R.plurals.board_page_area_description, 1, 1, 3, 1),
        ).assertIsDisplayed()
        composeTestRule.onNodeWithContentDescription(res.getString(R.string.board_page_add_description, 1))
            .assertIsDisplayed()
    }

    @Test
    fun `eraser keeps last inking palette and tapping swatch forwards selection`() {
        var lastColorSelected: ColorToken? = null
        val state = BoardScreenTestFixtures.sampleUiState(
            selectedTool = DrawingTool.ERASER,
            lastInkingTool = DrawingTool.HIGHLIGHTER,
            highlighterColor = ColorToken("highlight.yellow"),
        )
        composeTestRule.setContent {
            ChalkmateTheme(darkTheme = false) {
                BoardScreen(
                    uiState = state,
                    onSelectColor = { lastColorSelected = it },
                ) { slotState -> TestStrokeCanvasStandIn(slotState) }
            }
        }

        val res = composeTestRule.activity.resources
        composeTestRule.onNodeWithContentDescription(res.getString(R.string.board_color_highlight_yellow))
            .assertIsSelected()
        composeTestRule.onNodeWithContentDescription(res.getString(R.string.board_color_highlight_pink))
            .performClick()
        assertEquals(ColorToken("highlight.pink"), lastColorSelected)
    }

    @Config(qualifiers = "w360dp-h800dp-port-xhdpi")
    @Test
    fun `compact portrait opens focusable colour popup selects swatch and dismisses`() {
        var selectedColor by mutableStateOf(ColorToken("ink.default"))
        var selectedTool by mutableStateOf(DrawingTool.PEN)
        composeTestRule.setContent {
            ChalkmateTheme(darkTheme = false) {
                BoardScreen(
                    uiState = BoardScreenTestFixtures.sampleUiState(
                        selectedTool = selectedTool,
                        lastInkingTool = DrawingTool.PEN,
                        penColor = selectedColor,
                    ),
                    onSelectTool = { selectedTool = it },
                    onSelectColor = { selectedColor = it },
                ) { slotState -> TestStrokeCanvasStandIn(slotState) }
            }
        }

        val res = composeTestRule.activity.resources
        val overflowDesc = res.getString(
            R.string.board_palette_button_description,
            res.getString(R.string.board_color_ink_default_light),
        )
        composeTestRule.onNodeWithContentDescription(overflowDesc).performClick()
        composeTestRule.onNode(isPopup()).assertIsDisplayed()
        composeTestRule.onNodeWithContentDescription(res.getString(R.string.board_color_ink_blue)).performClick()
        composeTestRule.waitForIdle()

        assertEquals(ColorToken("ink.blue"), selectedColor)
        composeTestRule.onNode(isPopup()).assertDoesNotExist()
        val updatedDesc = res.getString(
            R.string.board_palette_button_description,
            res.getString(R.string.board_color_ink_blue),
        )
        composeTestRule.onNodeWithContentDescription(updatedDesc).assertIsDisplayed()
    }

    @Test
    fun `window resize moves bars while keeping tool colours and page and never flips palette per tool`() {
        var windowSize by mutableStateOf(TABLET_LANDSCAPE_SIZE)
        var tool by mutableStateOf(DrawingTool.HIGHLIGHTER)
        val pink = ColorToken("highlight.pink")
        composeTestRule.setContent {
            ChalkmateTheme(darkTheme = false) {
                Box(modifier = Modifier.size(windowSize)) {
                    BoardScreen(
                        uiState = BoardScreenTestFixtures.sampleUiState(
                            currentPageIndex = 1,
                            selectedTool = tool,
                            lastInkingTool = DrawingTool.HIGHLIGHTER,
                            penColor = ColorToken("ink.green"),
                            highlighterColor = pink,
                        ),
                        onSelectTool = { tool = it },
                    ) { slotState -> TestStrokeCanvasStandIn(slotState) }
                }
            }
        }

        val res = composeTestRule.activity.resources
        val pageDesc = res.getQuantityString(R.plurals.board_page_area_description, 6, 2, 3, 6)
        val undoNode = composeTestRule.onNodeWithContentDescription(res.getString(R.string.board_action_undo))
        val prevNode = composeTestRule.onNodeWithContentDescription(res.getString(R.string.board_page_previous))

        val tabletUndo = undoNode.getBoundsInRoot()
        val tabletPrev = prevNode.getBoundsInRoot()
        assertTrue(tabletUndo.left < tabletPrev.left, "Tablet toolbar sits at start edge")
        assertTrue(tabletPrev.top < tabletUndo.top, "Tablet page bar sits above toolbar")

        windowSize = COMPACT_PORTRAIT_SIZE
        composeTestRule.waitForIdle()
        val phoneUndo = undoNode.getBoundsInRoot()
        val phonePrev = prevNode.getBoundsInRoot()
        val phonePage = composeTestRule.onNodeWithContentDescription(pageDesc).getBoundsInRoot()
        assertTrue(phonePrev.top >= phonePage.bottom, "Compact portrait page bar sits below page")
        assertTrue(phoneUndo.top > phonePrev.bottom, "Compact portrait toolbar sits at bottom below page bar")
        composeTestRule.onNodeWithContentDescription(res.getString(R.string.board_tool_highlighter))
            .assertIsSelected()
        val pinkName = res.getString(R.string.board_color_highlight_pink)
        composeTestRule.onNodeWithContentDescription(
            res.getString(R.string.board_palette_button_description, pinkName),
        ).assertIsDisplayed()

        windowSize = COMPACT_HEIGHT_SIZE
        composeTestRule.waitForIdle()
        val landUndo = undoNode.getBoundsInRoot()
        val landPrev = prevNode.getBoundsInRoot()
        assertTrue(landPrev.left > landUndo.right, "Compact height puts toolbar on left and page bar on right")
    }

    @Test
    fun `inline versus overflow palette decision stays fixed across tool switches`() {
        var tool by mutableStateOf(DrawingTool.PEN)
        composeTestRule.setContent {
            ChalkmateTheme(darkTheme = false) {
                Box(modifier = Modifier.size(DpSize(540.dp, 400.dp))) {
                    BoardScreen(
                        uiState = BoardScreenTestFixtures.sampleUiState(
                            selectedTool = tool,
                            lastInkingTool = DrawingTool.HIGHLIGHTER,
                        ),
                    ) { slotState -> TestStrokeCanvasStandIn(slotState) }
                }
            }
        }
        val res = composeTestRule.activity.resources
        val defaultDesc = res.getString(
            R.string.board_palette_button_description,
            res.getString(R.string.board_color_ink_default_light),
        )
        composeTestRule.onNodeWithContentDescription(defaultDesc).assertIsDisplayed()

        tool = DrawingTool.HIGHLIGHTER
        composeTestRule.waitForIdle()
        val yellowDesc = res.getString(
            R.string.board_palette_button_description,
            res.getString(R.string.board_color_highlight_yellow),
        )
        composeTestRule.onNodeWithContentDescription(yellowDesc).assertIsDisplayed()
        assertFalse(
            BoardLayoutSpec.resolveLayoutConfiguration(540.dp, 400.dp, 0.dp, 0.dp).inlinePalette,
        )
    }

    @Test
    fun `accessibility checks pass and traversal order runs page bar then toolbar then page area`() {
        composeTestRule.enableAccessibilityChecks()
        var windowSize by mutableStateOf(TABLET_LANDSCAPE_SIZE)
        var darkTheme by mutableStateOf(false)
        composeTestRule.setContent {
            ChalkmateTheme(darkTheme = darkTheme) {
                Box(modifier = Modifier.size(windowSize)) {
                    BoardScreen(uiState = BoardScreenTestFixtures.sampleUiState()) { slotState ->
                        TestStrokeCanvasStandIn(slotState)
                    }
                }
            }
        }

        val traversalNodes = composeTestRule
            .onAllNodes(SemanticsMatcher.keyIsDefined(SemanticsProperties.TraversalIndex))
        traversalNodes.assertCountEquals(3)
        val indices = List(3) { i ->
            traversalNodes[i].fetchSemanticsNode().config[SemanticsProperties.TraversalIndex]
        }
        assertEquals(listOf(0f, 1f, 2f), indices)

        val res = composeTestRule.activity.resources
        listOf(
            R.string.board_tool_pen,
            R.string.board_tool_highlighter,
            R.string.board_tool_eraser,
            R.string.board_action_undo,
            R.string.board_action_redo,
            R.string.board_page_previous,
            R.string.board_page_next,
        ).forEach { id ->
            val bounds = composeTestRule.onNodeWithContentDescription(res.getString(id)).getBoundsInRoot()
            assertTrue((bounds.right - bounds.left).value >= MIN_TOUCH_TARGET_DP, "Expected >= 48dp width for $id")
            assertTrue((bounds.bottom - bounds.top).value >= MIN_TOUCH_TARGET_DP, "Expected >= 48dp height for $id")
        }

        listOf(TABLET_LANDSCAPE_SIZE, COMPACT_PORTRAIT_SIZE, COMPACT_HEIGHT_SIZE).forEach { size ->
            listOf(false, true).forEach { dark ->
                windowSize = size
                darkTheme = dark
                composeTestRule.waitForIdle()
                composeTestRule.onAllNodes(isRoot()).tryPerformAccessibilityChecks()
                composeTestRule.onNodeWithText(res.getString(R.string.board_page_counter, 2, 3)).assertIsDisplayed()
            }
        }
    }

    @Test
    fun `ReportDrawnWhen waits until isReady is true and passes theme resolved stroke colours to slot`() {
        var ready by mutableStateOf(false)
        var darkTheme by mutableStateOf(false)
        var capturedSlot: BoardPageSlotState? = null

        composeTestRule.setContent {
            val state = if (ready) {
                BoardScreenTestFixtures.sampleUiState(isReady = true)
            } else {
                BoardUiState(isReady = false)
            }
            ChalkmateTheme(darkTheme = darkTheme) {
                BoardScreen(uiState = state) { slotState ->
                    capturedSlot = slotState
                    TestStrokeCanvasStandIn(slotState)
                }
            }
        }
        composeTestRule.waitForIdle()
        composeTestRule.runOnIdle {
            composeTestRule.activity.window.decorView.viewTreeObserver.dispatchOnDraw()
        }
        assertFalse(composeTestRule.activity.fullyDrawnReporter.isFullyDrawnReported)

        ready = true
        composeTestRule.waitForIdle()
        composeTestRule.runOnIdle {
            composeTestRule.activity.window.decorView.viewTreeObserver.dispatchOnDraw()
        }
        assertTrue(composeTestRule.activity.fullyDrawnReporter.isFullyDrawnReported)
        val lightColors = requireNotNull(capturedSlot).strokeColors

        darkTheme = true
        composeTestRule.waitForIdle()
        val darkSlot = requireNotNull(capturedSlot)
        assertTrue(darkSlot.isDarkTheme)
        assertNotEquals(lightColors, darkSlot.strokeColors)
    }
}
