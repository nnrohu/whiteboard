package com.chalkmate.feature.board.api

import androidx.activity.ComponentActivity
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.size
import androidx.compose.material3.MaterialTheme
import androidx.compose.ui.Modifier
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.isRoot
import androidx.compose.ui.test.junit4.accessibility.enableAccessibilityChecks
import androidx.compose.ui.test.junit4.v2.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.tryPerformAccessibilityChecks
import com.chalkmate.core.designsystem.ChalkmateDimensions
import com.chalkmate.core.designsystem.ChalkmateTheme
import com.chalkmate.core.domain.api.SessionSettings
import com.chalkmate.core.model.Author
import com.chalkmate.core.model.BoardId
import com.chalkmate.core.model.Bounds
import com.chalkmate.core.model.CanvasOp
import com.chalkmate.core.model.ColorToken
import com.chalkmate.core.model.Element
import com.chalkmate.core.model.ElementId
import com.chalkmate.core.model.OpId
import com.chalkmate.core.model.Page
import com.chalkmate.core.model.PageBackground
import com.chalkmate.core.model.PageId
import com.chalkmate.core.model.PageSpec
import com.chalkmate.core.model.RunId
import com.chalkmate.core.model.SystemReason
import com.chalkmate.core.model.TextFont
import com.chalkmate.core.model.TextStyle
import com.chalkmate.core.model.UndoRedoHistory
import com.chalkmate.feature.board.internal.projectBoardUiState
import com.github.takahirom.roborazzi.ExperimentalRoborazziApi
import com.github.takahirom.roborazzi.captureScreenRoboImage
import com.github.takahirom.roborazzi.roborazziSystemPropertyOutputDirectory
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import java.io.File
import kotlin.test.assertEquals
import kotlin.time.Instant
import com.chalkmate.core.ui.R as UiR

@OptIn(ExperimentalRoborazziApi::class)
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [36], qualifiers = "w1024dp-h600dp-land-mdpi")
class BoardAiBadgeTest {
    @get:Rule
    val composeTestRule = createAndroidComposeRule<ComponentActivity>()

    @Test
    fun `projectBoardUiState surfaces aiAuthoredElementIds on current page`() {
        val boardId = BoardId("b_ai01")
        val pageId = PageId("p_ai01")
        val elementId = ElementId("e_ai01")
        val t0 = Instant.parse("2026-12-26T00:00:00Z")
        val ops = listOf(
            CanvasOp.CreatePage(
                OpId("01ARZ3NDEKTSV4RRFFQ69G5FAV"),
                boardId,
                pageId,
                Author.System(SystemReason.TEMPLATE),
                PageSpec(0, PageBackground.PLAIN),
                t0,
            ),
            CanvasOp.AddElement(
                OpId("01ARZ3NDEKTSV4RRFFQ69G5FAW"),
                boardId,
                pageId,
                Author.Ai(RunId("run_badge01")),
                Element.Text(
                    elementId,
                    Bounds(200.0, 140.0, 600.0, 120.0),
                    "Pythagorean Theorem",
                    TextStyle(TextFont.PRINT, ColorToken("ink.default"), 36.0),
                ),
                t0,
            ),
        )
        val snapshot = UndoRedoHistory.rebuild(boardId, ops)
        val uiState = projectBoardUiState(snapshot, pageId, SessionSettings(), isReady = true)
        assertEquals(setOf(elementId), uiState.aiAuthoredElementIds)
        assertEquals(listOf(elementId), uiState.currentPageAiElements.map { it.id })
    }

    @Test
    fun `board ai badge light`() = verifyAndCapture("board_ai_badge_light", false)

    @Test
    fun `board ai badge dark`() = verifyAndCapture("board_ai_badge_dark", true)

    private fun verifyAndCapture(name: String, darkTheme: Boolean) {
        composeTestRule.enableAccessibilityChecks()
        val aiElement = Element.Text(
            ElementId("e_ai02"),
            Bounds(200.0, 140.0, 600.0, 120.0),
            "Pythagorean Theorem",
            TextStyle(TextFont.PRINT, ColorToken("ink.default"), 36.0),
        )
        val page = Page(PageId("p_ai02"), PageBackground.PLAIN, elements = listOf(aiElement))
        val uiState = BoardUiState(
            boardId = BoardId("b_ai02"),
            pages = listOf(page),
            currentPage = page,
            currentPageIndex = 0,
            isReady = true,
            canUndo = true,
            aiAuthoredElementIds = setOf(aiElement.id),
        )
        composeTestRule.setContent {
            ChalkmateTheme(darkTheme = darkTheme) {
                BoardScreen(uiState = uiState) { _ ->
                    BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
                        val leftDp = maxWidth * (aiElement.bounds.x / Page.WIDTH).toFloat()
                        val topDp = maxHeight * (aiElement.bounds.y / Page.HEIGHT).toFloat()
                        val widthDp = maxWidth * (aiElement.bounds.w / Page.WIDTH).toFloat()
                        val heightDp = maxHeight * (aiElement.bounds.h / Page.HEIGHT).toFloat()
                        Box(
                            modifier = Modifier
                                .offset(x = leftDp, y = topDp)
                                .size(width = widthDp, height = heightDp)
                                .border(
                                    ChalkmateDimensions.ToggleBorderStroke,
                                    MaterialTheme.colorScheme.outlineVariant,
                                ),
                        )
                    }
                }
            }
        }
        val desc = composeTestRule.activity.getString(UiR.string.ui_ai_attribution_description)
        composeTestRule.onNodeWithContentDescription(desc).assertIsDisplayed()
        composeTestRule.onAllNodes(isRoot()).tryPerformAccessibilityChecks()
        captureScreenRoboImage(file = File(roborazziSystemPropertyOutputDirectory(), "$name.png"))
    }
}
