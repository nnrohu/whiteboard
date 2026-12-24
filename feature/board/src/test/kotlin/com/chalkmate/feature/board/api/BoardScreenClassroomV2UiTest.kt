package com.chalkmate.feature.board.api

import androidx.activity.ComponentActivity
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsEnabled
import androidx.compose.ui.test.getBoundsInRoot
import androidx.compose.ui.test.isRoot
import androidx.compose.ui.test.junit4.accessibility.enableAccessibilityChecks
import androidx.compose.ui.test.junit4.v2.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.tryPerformAccessibilityChecks
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.chalkmate.core.designsystem.ChalkmateTheme
import com.chalkmate.feature.board.R
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import kotlin.test.assertTrue

private const val MIN_TOUCH_TARGET_DP = 48f

@RunWith(AndroidJUnit4::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class BoardScreenClassroomV2UiTest {
    @get:Rule
    val composeTestRule = createAndroidComposeRule<ComponentActivity>()

    @Config(qualifiers = "w360dp-h800dp-port-xhdpi")
    @Test
    fun `pages sheet exposes Import PDF with 48dp target and invokes callback`() {
        var importClicked = false
        val uiState = BoardScreenTestFixtures.sampleUiState()
        val res = composeTestRule.activity.resources
        composeTestRule.setContent {
            ChalkmateTheme(darkTheme = false) {
                BoardScreen(
                    uiState = uiState,
                    onImportPdfClick = { importClicked = true },
                ) { slotState -> TestStrokeCanvasStandIn(slotState) }
            }
        }
        composeTestRule.onNodeWithText(
            res.getString(R.string.board_page_counter, uiState.pageNumber, uiState.pageCount),
        ).performScrollTo().performClick()

        val node = composeTestRule.onNodeWithContentDescription(res.getString(R.string.board_page_import_pdf))
            .assertIsDisplayed()
            .assertIsEnabled()
        val bounds = node.getBoundsInRoot()
        assertTrue((bounds.right - bounds.left).value >= MIN_TOUCH_TARGET_DP)
        assertTrue((bounds.bottom - bounds.top).value >= MIN_TOUCH_TARGET_DP)
        node.performClick()
        assertTrue(importClicked)
    }

    @Config(qualifiers = "w360dp-h800dp-port-xhdpi")
    @Test
    fun `lasso bar Copy and toolbar Paste expose 48dp targets and announcements pass a11y checks`() {
        composeTestRule.enableAccessibilityChecks()
        var copyClicked = false
        var pasteClicked = false
        var darkTheme by mutableStateOf(false)
        val base = BoardScreenTestFixtures.sampleUiState(isLassoActive = true)
        val selected = base.currentStrokes.take(2).map { it.id }
        var state by mutableStateOf(
            base.copy(
                selectedElementIds = selected,
                hasClipboardItems = true,
                clipboardFeedback = ClipboardFeedback.Copied(2),
            ),
        )
        val res = composeTestRule.activity.resources
        composeTestRule.setContent {
            ChalkmateTheme(darkTheme = darkTheme) {
                BoardScreen(
                    uiState = state,
                    onCopySelection = { copyClicked = true },
                    onPasteClipboard = { pasteClicked = true },
                ) { slotState -> TestStrokeCanvasStandIn(slotState) }
            }
        }

        val copyNode = composeTestRule.onNodeWithContentDescription(res.getString(R.string.board_lasso_copy))
            .performScrollTo()
            .assertIsDisplayed()
            .assertIsEnabled()
        val copyBounds = copyNode.getBoundsInRoot()
        assertTrue((copyBounds.right - copyBounds.left).value >= MIN_TOUCH_TARGET_DP)
        assertTrue((copyBounds.bottom - copyBounds.top).value >= MIN_TOUCH_TARGET_DP)
        copyNode.performClick()
        assertTrue(copyClicked)

        val pasteNode = composeTestRule.onNodeWithContentDescription(res.getString(R.string.board_action_paste))
            .performScrollTo()
            .assertIsDisplayed()
            .assertIsEnabled()
        val pasteBounds = pasteNode.getBoundsInRoot()
        assertTrue((pasteBounds.right - pasteBounds.left).value >= MIN_TOUCH_TARGET_DP)
        assertTrue((pasteBounds.bottom - pasteBounds.top).value >= MIN_TOUCH_TARGET_DP)
        pasteNode.performClick()
        assertTrue(pasteClicked)

        val feedbackStates = listOf(
            state,
            base.copy(isImportingPdf = true),
            base.copy(pdfImportFeedback = PdfImportFeedback.Imported(3, 3, truncated = false)),
            base.copy(pdfImportFeedback = PdfImportFeedback.Imported(20, 25, truncated = true)),
            base.copy(pdfImportFeedback = PdfImportFeedback.Failed),
            base.copy(hasClipboardItems = true, clipboardFeedback = ClipboardFeedback.Pasted(2)),
        )
        feedbackStates.forEach { current ->
            listOf(false, true).forEach { dark ->
                state = current
                darkTheme = dark
                composeTestRule.waitForIdle()
                composeTestRule.onAllNodes(isRoot()).tryPerformAccessibilityChecks()
            }
        }
    }
}
