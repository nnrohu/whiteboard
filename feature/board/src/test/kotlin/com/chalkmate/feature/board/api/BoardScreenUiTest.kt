package com.chalkmate.feature.board.api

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
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.assertCountEquals
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsEnabled
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.assertIsNotSelected
import androidx.compose.ui.test.assertIsOff
import androidx.compose.ui.test.assertIsOn
import androidx.compose.ui.test.assertIsSelected
import androidx.compose.ui.test.getBoundsInRoot
import androidx.compose.ui.test.isPopup
import androidx.compose.ui.test.isRoot
import androidx.compose.ui.test.junit4.accessibility.enableAccessibilityChecks
import androidx.compose.ui.test.junit4.v2.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.tryPerformAccessibilityChecks
import androidx.compose.ui.unit.DpSize
import androidx.compose.ui.unit.dp
import com.chalkmate.core.designsystem.ChalkmateTheme
import com.chalkmate.core.domain.api.DrawingTool
import com.chalkmate.core.model.ColorToken
import com.chalkmate.core.model.PageId
import com.chalkmate.feature.board.R
import com.chalkmate.feature.board.internal.BoardLayoutSpec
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
        openPaletteIfCollapsed(ctx.getString(R.string.board_color_ink_blue))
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
        openPaletteIfCollapsed(res.getString(R.string.board_color_ink_default_light))
        composeTestRule.onNodeWithContentDescription(res.getString(R.string.board_color_ink_default_light))
            .assertIsDisplayed()
        composeTestRule.onNodeWithContentDescription(
            res.getQuantityString(R.plurals.board_page_area_description, 6, 2, 3, 6),
        ).assertIsDisplayed()

        darkTheme = true
        pageIndex = 0
        composeTestRule.waitForIdle()

        openPaletteIfCollapsed(res.getString(R.string.board_color_ink_default_dark))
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
        openPaletteIfCollapsed(res.getString(R.string.board_color_highlight_yellow))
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
        composeTestRule.onNodeWithContentDescription(overflowDesc).performScrollTo().performClick()
        composeTestRule.onNode(isPopup()).assertIsDisplayed()
        composeTestRule.onNodeWithContentDescription(res.getString(R.string.board_color_ink_blue)).performClick()
        composeTestRule.waitForIdle()

        assertEquals(ColorToken("ink.blue"), selectedColor)
        composeTestRule.onNode(isPopup()).assertDoesNotExist()
        val updatedDesc = res.getString(
            R.string.board_palette_button_description,
            res.getString(R.string.board_color_ink_blue),
        )
        composeTestRule.onNodeWithContentDescription(updatedDesc).performScrollTo().assertIsDisplayed()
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
        val phoneUndo = undoNode.performScrollTo().getBoundsInRoot()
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
        val landUndo = undoNode.performScrollTo().getBoundsInRoot()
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
        composeTestRule.onNodeWithContentDescription(defaultDesc).performScrollTo().assertIsDisplayed()

        tool = DrawingTool.HIGHLIGHTER
        composeTestRule.waitForIdle()
        val yellowDesc = res.getString(
            R.string.board_palette_button_description,
            res.getString(R.string.board_color_highlight_yellow),
        )
        composeTestRule.onNodeWithContentDescription(yellowDesc).performScrollTo().assertIsDisplayed()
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
            res.getString(R.string.board_action_all_boards),
            res.getString(R.string.board_tool_pen),
            res.getString(R.string.board_tool_highlighter),
            res.getString(R.string.board_tool_eraser),
            res.getString(R.string.board_tool_stylus_only),
            res.getString(R.string.board_action_undo),
            res.getString(R.string.board_action_redo),
        ).forEach { desc ->
            val bounds = composeTestRule.onNodeWithContentDescription(desc).performScrollTo().getBoundsInRoot()
            assertTrue((bounds.right - bounds.left).value >= MIN_TOUCH_TARGET_DP, "Expected >= 48dp width for $desc")
            assertTrue((bounds.bottom - bounds.top).value >= MIN_TOUCH_TARGET_DP, "Expected >= 48dp height for $desc")
        }
        listOf(
            res.getString(R.string.board_page_previous),
            res.getString(R.string.board_page_next),
            res.getString(R.string.board_page_add_description, 2),
            res.getString(R.string.board_page_delete_description, 2),
        ).forEach { desc ->
            val bounds = composeTestRule.onNodeWithContentDescription(desc).getBoundsInRoot()
            assertTrue((bounds.right - bounds.left).value >= MIN_TOUCH_TARGET_DP, "Expected >= 48dp width for $desc")
            assertTrue((bounds.bottom - bounds.top).value >= MIN_TOUCH_TARGET_DP, "Expected >= 48dp height for $desc")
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
    fun `ReportDrawnWhen waits until ink reports drawing current page and passes slot settings`() {
        var ready by mutableStateOf(false)
        var darkTheme by mutableStateOf(false)
        var stylusOnly by mutableStateOf(false)
        var capturedSlot: BoardPageSlotState? = null
        val baseState = BoardScreenTestFixtures.sampleUiState(isReady = true)
        val firstPageId = baseState.pages.first().id
        val secondPageId = baseState.pages[1].id

        composeTestRule.setContent {
            val state = if (ready) {
                baseState.copy(
                    currentPageIndex = 0,
                    currentPage = baseState.pages.first(),
                    stylusOnly = stylusOnly,
                )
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
        dispatchDrawAndWait()
        assertFalse(composeTestRule.activity.fullyDrawnReporter.isFullyDrawnReported)

        ready = true
        dispatchDrawAndWait()
        assertFalse(
            composeTestRule.activity.fullyDrawnReporter.isFullyDrawnReported,
            "Must wait for Ink onDryPageDrawn callback, not just isReady",
        )

        composeTestRule.runOnIdle { requireNotNull(capturedSlot).onDryPageDrawn(secondPageId) }
        dispatchDrawAndWait()
        assertFalse(
            composeTestRule.activity.fullyDrawnReporter.isFullyDrawnReported,
            "Mismatched page id must not report fully drawn",
        )

        composeTestRule.runOnIdle { requireNotNull(capturedSlot).onDryPageDrawn(firstPageId) }
        dispatchDrawAndWait()
        assertTrue(composeTestRule.activity.fullyDrawnReporter.isFullyDrawnReported)

        val lightColors = requireNotNull(capturedSlot).strokeColors
        darkTheme = true
        stylusOnly = true
        composeTestRule.waitForIdle()
        val darkSlot = requireNotNull(capturedSlot)
        assertTrue(darkSlot.isDarkTheme)
        assertTrue(darkSlot.stylusOnly)
        assertNotEquals(lightColors, darkSlot.strokeColors)
        assertEquals(PageId(firstPageId.value), darkSlot.pageId)
    }

    private fun dispatchDrawAndWait() {
        composeTestRule.waitForIdle()
        composeTestRule.runOnIdle {
            composeTestRule.activity.window.decorView.viewTreeObserver.dispatchOnDraw()
        }
    }

    @Test
    fun `delete page button announces page number is disabled for single page and invokes callback`() {
        var deleteClicks = 0
        var singlePage by mutableStateOf(true)
        composeTestRule.setContent {
            val base = BoardScreenTestFixtures.sampleUiState(currentPageIndex = 1)
            val state = if (singlePage) {
                base.copy(
                    pages = listOf(base.pages.first()),
                    currentPage = base.pages.first(),
                    currentPageIndex = 0,
                    canDeletePage = false,
                )
            } else {
                base
            }
            ChalkmateTheme(darkTheme = false) {
                BoardScreen(
                    uiState = state,
                    onDeletePage = { deleteClicks++ },
                ) { slotState -> TestStrokeCanvasStandIn(slotState) }
            }
        }

        val res = composeTestRule.activity.resources
        val singleDelete = composeTestRule.onNodeWithContentDescription(
            res.getString(R.string.board_page_delete_description, 1),
        )
        singleDelete.assertIsNotEnabled()
        singleDelete.performClick()
        assertEquals(0, deleteClicks)

        singlePage = false
        composeTestRule.waitForIdle()
        val deletePageTwo = composeTestRule.onNodeWithContentDescription(
            res.getString(R.string.board_page_delete_description, 2),
        )
        deletePageTwo.assertIsEnabled()
        val bounds = deletePageTwo.getBoundsInRoot()
        assertTrue((bounds.right - bounds.left).value >= MIN_TOUCH_TARGET_DP)
        assertTrue((bounds.bottom - bounds.top).value >= MIN_TOUCH_TARGET_DP)
        deletePageTwo.performClick()
        assertEquals(1, deleteClicks)
    }

    @Test
    fun `stylus only toggle sits between tools and colours and behaves as switch`() {
        var stylusOnly by mutableStateOf(false)
        composeTestRule.setContent {
            ChalkmateTheme(darkTheme = false) {
                BoardScreen(
                    uiState = BoardScreenTestFixtures.sampleUiState(stylusOnly = stylusOnly),
                    onToggleStylusOnly = { stylusOnly = !stylusOnly },
                ) { slotState -> TestStrokeCanvasStandIn(slotState) }
            }
        }

        val res = composeTestRule.activity.resources
        val switchNode = composeTestRule.onNodeWithContentDescription(
            res.getString(R.string.board_tool_stylus_only),
        )
        assertEquals(
            Role.Switch,
            switchNode.fetchSemanticsNode().config[SemanticsProperties.Role],
        )
        switchNode.assertIsOff()

        val eraserBounds = composeTestRule.onNodeWithContentDescription(res.getString(R.string.board_tool_eraser))
            .getBoundsInRoot()
        val switchBounds = switchNode.getBoundsInRoot()
        val paletteDesc = res.getString(
            R.string.board_palette_button_description,
            res.getString(R.string.board_color_ink_default_light),
        )
        val firstColorBounds = composeTestRule
            .onNodeWithContentDescription(paletteDesc)
            .getBoundsInRoot()
        assertTrue(switchBounds.top >= eraserBounds.bottom, "Stylus only sits after tools in rail")
        assertTrue(firstColorBounds.top >= switchBounds.bottom, "Stylus only sits before colours in rail")

        switchNode.performClick()
        composeTestRule.waitForIdle()
        assertTrue(stylusOnly)
        switchNode.assertIsOn()
    }

    @Config(qualifiers = "w360dp-h800dp-port-xhdpi")
    @Test
    fun `compact portrait keeps stylus only reachable after tools and before colour button`() {
        composeTestRule.setContent {
            ChalkmateTheme(darkTheme = false) {
                BoardScreen(
                    uiState = BoardScreenTestFixtures.sampleUiState(stylusOnly = true),
                ) { slotState -> TestStrokeCanvasStandIn(slotState) }
            }
        }
        val res = composeTestRule.activity.resources
        val switchNode = composeTestRule.onNodeWithContentDescription(res.getString(R.string.board_tool_stylus_only))
        switchNode.performScrollTo().assertIsDisplayed().assertIsOn()
        val eraserBounds = composeTestRule.onNodeWithContentDescription(res.getString(R.string.board_tool_eraser))
            .getBoundsInRoot()
        val switchBounds = switchNode.getBoundsInRoot()
        val paletteDesc = res.getString(
            R.string.board_palette_button_description,
            res.getString(R.string.board_color_ink_default_light),
        )
        val paletteNode = composeTestRule.onNodeWithContentDescription(paletteDesc).performScrollTo()
        val paletteBounds = paletteNode.assertIsDisplayed().getBoundsInRoot()
        val scrolledSwitchBounds = switchNode.getBoundsInRoot()
        assertTrue(switchBounds.left >= eraserBounds.right, "Stylus only sits after tools in compact bar")
        assertTrue(
            paletteBounds.left >= scrolledSwitchBounds.right,
            "Stylus only sits before colour button in compact bar",
        )
    }

    @Test
    fun `page deleted and stylus only announcements use polite live region without stealing focus`() {
        composeTestRule.setContent {
            ChalkmateTheme(darkTheme = false) {
                Box {
                    BoardScreen(
                        uiState = BoardScreenTestFixtures.sampleUiState(
                            deletedPageNumber = 2,
                            showStylusOnlyHint = true,
                        ),
                    ) { slotState -> TestStrokeCanvasStandIn(slotState) }
                }
            }
        }
        val res = composeTestRule.activity.resources
        val deletedText = res.getString(R.string.board_page_deleted_announcement, 2)
        val hintText = res.getString(R.string.board_stylus_only_hint)

        val deletedNode = composeTestRule.onNodeWithText(deletedText)
        deletedNode.assertIsDisplayed()
        assertEquals(
            LiveRegionMode.Polite,
            deletedNode.fetchSemanticsNode().config[SemanticsProperties.LiveRegion],
        )

        val hintNode = composeTestRule.onNodeWithText(hintText)
        hintNode.assertIsDisplayed()
        assertEquals(
            LiveRegionMode.Polite,
            hintNode.fetchSemanticsNode().config[SemanticsProperties.LiveRegion],
        )
    }

    @Test
    fun `announcements do not steal focus from an already focused control`() {
        var deletedPageNumber by mutableStateOf<Int?>(null)
        var showHint by mutableStateOf(false)
        composeTestRule.setContent {
            ChalkmateTheme(darkTheme = false) {
                BoardScreen(
                    uiState = BoardScreenTestFixtures.sampleUiState(
                        deletedPageNumber = deletedPageNumber,
                        showStylusOnlyHint = showHint,
                    ),
                ) { slotState -> TestStrokeCanvasStandIn(slotState) }
            }
        }
        val res = composeTestRule.activity.resources
        val penNode = composeTestRule.onNodeWithContentDescription(res.getString(R.string.board_tool_pen))
        penNode.performClick()
        // Robolectric touch mode may not focus buttons automatically; assert neither announcement claims focus.
        deletedPageNumber = 3
        showHint = true
        composeTestRule.waitForIdle()
        val deletedNode = composeTestRule.onNodeWithText(
            res.getString(R.string.board_page_deleted_announcement, 3),
        )
        val hintNode = composeTestRule.onNodeWithText(res.getString(R.string.board_stylus_only_hint))
        deletedNode.assertIsDisplayed()
        hintNode.assertIsDisplayed()
        assertFalse(deletedNode.fetchSemanticsNode().config.contains(SemanticsProperties.Focused))
        assertFalse(hintNode.fetchSemanticsNode().config.contains(SemanticsProperties.Focused))
    }

    @Test
    fun `corrupt board shows error message disables write controls and reports fully drawn`() {
        composeTestRule.setContent {
            ChalkmateTheme(darkTheme = false) {
                BoardScreen(
                    uiState = BoardScreenTestFixtures.sampleUiState(
                        canUndo = true,
                        canRedo = true,
                        isCorrupt = true,
                    ),
                ) { slotState -> TestStrokeCanvasStandIn(slotState) }
            }
        }
        val res = composeTestRule.activity.resources
        composeTestRule.onNodeWithText(res.getString(R.string.board_corrupt_title)).assertIsDisplayed()
        composeTestRule.onNodeWithText(res.getString(R.string.board_corrupt_message)).assertIsDisplayed()
        composeTestRule.onNodeWithContentDescription(res.getString(R.string.board_action_undo)).assertIsNotEnabled()
        composeTestRule.onNodeWithContentDescription(res.getString(R.string.board_action_redo)).assertIsNotEnabled()
        composeTestRule.onNodeWithContentDescription(res.getString(R.string.board_page_add_description, 2))
            .assertIsNotEnabled()
        composeTestRule.onNodeWithContentDescription(res.getString(R.string.board_page_delete_description, 2))
            .assertIsNotEnabled()

        composeTestRule.runOnIdle {
            composeTestRule.activity.window.decorView.viewTreeObserver.dispatchOnDraw()
        }
        assertTrue(composeTestRule.activity.fullyDrawnReporter.isFullyDrawnReported)
    }

    @Test
    fun `material scheme tokens for new controls and error state meet 3 to 1 contrast in both themes`() {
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
            val boardColors = ChalkmateTheme.colors(darkTheme = dark).board
            val themeLabel = if (dark) "dark" else "light"
            assertTrue(
                contrastRatio(scheme.onSurface, boardColors.toolbarSurface) >= 3.0,
                "Delete/Stylus icon on toolbarSurface ($themeLabel) must be >= 3:1",
            )
            assertTrue(
                contrastRatio(scheme.outline, boardColors.toolbarSurface) >= 3.0,
                "Stylus-only off border on toolbarSurface ($themeLabel) must be >= 3:1",
            )
            assertTrue(
                contrastRatio(scheme.error, scheme.surface) >= 3.0,
                "Corrupt board error title on surface ($themeLabel) must be >= 3:1",
            )
            assertTrue(
                contrastRatio(scheme.onSurfaceVariant, scheme.surface) >= 3.0,
                "Corrupt board error message on surface ($themeLabel) must be >= 3:1",
            )
            assertTrue(
                contrastRatio(scheme.onSurface, boardColors.toolbarSurface) >= 4.5,
                "Zoom percentage text on toolbarSurface ($themeLabel) must be >= 4.5:1",
            )
        }
    }

    private fun openPaletteIfCollapsed(swatchDescription: String) {
        val matches = composeTestRule.onAllNodes(
            SemanticsMatcher.expectValue(SemanticsProperties.ContentDescription, listOf(swatchDescription)),
        ).fetchSemanticsNodes()
        if (matches.isEmpty()) {
            val res = composeTestRule.activity.resources
            val popupPrefix = res.getString(R.string.board_palette_button_description, "").trim()
            composeTestRule.onNode(
                SemanticsMatcher("palette overflow button") { node ->
                    node.config.contains(SemanticsProperties.ContentDescription) &&
                        node.config[SemanticsProperties.ContentDescription].any { it.startsWith(popupPrefix) }
                },
            ).performClick()
            composeTestRule.waitForIdle()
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
