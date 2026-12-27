package com.chalkmate.feature.board.api

import androidx.activity.ComponentActivity
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.isRoot
import androidx.compose.ui.test.junit4.accessibility.enableAccessibilityChecks
import androidx.compose.ui.test.junit4.v2.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performTextInput
import androidx.compose.ui.test.tryPerformAccessibilityChecks
import com.chalkmate.core.designsystem.ChalkmateTheme
import com.chalkmate.core.model.Bounds
import com.chalkmate.core.model.ColorToken
import com.chalkmate.core.model.Element
import com.chalkmate.core.model.ElementId
import com.chalkmate.core.model.Page
import com.chalkmate.core.model.PageBackground
import com.chalkmate.core.model.PageId
import com.chalkmate.core.model.TextFont
import com.chalkmate.core.model.TextStyle
import com.chalkmate.feature.board.R
import com.chalkmate.feature.board.internal.filterPagesForQuery
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import kotlin.test.assertEquals

@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [36], qualifiers = "w360dp-h800dp-port-xhdpi")
class BoardPageSearchTest {
    @get:Rule
    val composeTestRule = createAndroidComposeRule<ComponentActivity>()

    @Test
    fun `filterPagesForQuery matches page number title text and equation`() {
        val pages = listOf(
            Page(id = PageId("p_1"), background = PageBackground.PLAIN, title = "Warmup"),
            Page(
                id = PageId("p_2"),
                background = PageBackground.RULED,
                title = "Algebra",
                elements = listOf(
                    Element.Text(
                        ElementId("e_t1"),
                        Bounds(0.0, 0.0, 200.0, 80.0),
                        "Quadratic formula",
                        TextStyle(TextFont.PRINT, ColorToken("ink.default"), 32.0),
                    ),
                ),
            ),
            Page(
                id = PageId("p_3"),
                background = PageBackground.GRID,
                elements = listOf(
                    Element.Equation(
                        ElementId("e_q1"),
                        Bounds(0.0, 0.0, 200.0, 80.0),
                        "y = mx + b",
                        TextStyle(TextFont.PRINT, ColorToken("ink.blue"), 40.0),
                    ),
                ),
            ),
        )
        assertEquals(3, filterPagesForQuery(pages, "").size)
        assertEquals(listOf(0), filterPagesForQuery(pages, "warmup").map { it.index })
        assertEquals(listOf(1), filterPagesForQuery(pages, "quadratic").map { it.index })
        assertEquals(listOf(2), filterPagesForQuery(pages, "mx + b").map { it.index })
        assertEquals(listOf(1), filterPagesForQuery(pages, "2").map { it.index })
        assertEquals(emptyList(), filterPagesForQuery(pages, "photosynthesis"))
    }

    @Test
    fun `pages sheet search filters live clears and passes a11y`() {
        composeTestRule.enableAccessibilityChecks()
        val pages = listOf(
            Page(id = PageId("p_1"), background = PageBackground.PLAIN, title = "Intro"),
            Page(id = PageId("p_2"), background = PageBackground.RULED, title = "Quadratic Practice"),
        )
        val base = BoardScreenTestFixtures.sampleUiState().copy(
            pages = pages,
            currentPage = pages.first(),
            currentPageIndex = 0,
        )
        composeTestRule.setContent {
            ChalkmateTheme(darkTheme = false) {
                BoardScreen(uiState = base) { slotState -> TestStrokeCanvasStandIn(slotState) }
            }
        }
        val res = composeTestRule.activity.resources
        composeTestRule.onNodeWithText("Page 1 of 2").performClick()
        composeTestRule.onNodeWithText(res.getString(R.string.board_page_search_label)).performClick()
        composeTestRule.onNodeWithText(res.getString(R.string.board_page_search_label)).performTextInput("Quadratic")
        composeTestRule.onNodeWithText("Page 2: Quadratic Practice").assertIsDisplayed()
        composeTestRule.onNodeWithContentDescription(res.getString(R.string.board_page_search_clear)).performClick()
        composeTestRule.onNodeWithText("Page 1: Intro").assertIsDisplayed()
        composeTestRule.onAllNodes(isRoot()).tryPerformAccessibilityChecks()
    }
}
