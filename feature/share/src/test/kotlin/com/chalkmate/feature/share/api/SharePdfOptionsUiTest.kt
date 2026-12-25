package com.chalkmate.feature.share.api

import androidx.activity.ComponentActivity
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.getBoundsInRoot
import androidx.compose.ui.test.isRoot
import androidx.compose.ui.test.junit4.accessibility.enableAccessibilityChecks
import androidx.compose.ui.test.junit4.v2.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.tryPerformAccessibilityChecks
import com.chalkmate.core.designsystem.ChalkmateTheme
import com.chalkmate.core.domain.api.PdfExportScope
import com.chalkmate.core.model.BoardId
import com.chalkmate.core.model.PageId
import com.chalkmate.feature.share.R
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import kotlin.test.assertEquals
import kotlin.test.assertTrue

@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [36], qualifiers = "w360dp-h800dp-port-xhdpi")
class SharePdfOptionsUiTest {
    @get:Rule
    val composeTestRule = createAndroidComposeRule<ComponentActivity>()

    @Test
    fun `pdf options pass accessibility checks in light and dark themes`() {
        composeTestRule.enableAccessibilityChecks()
        var darkTheme by mutableStateOf(false)
        var selectedScope: PdfExportScope? = null
        var titleHeader: Boolean? = null
        var pageNumbers: Boolean? = null
        val state = ShareUiState(
            isLoading = false,
            boardId = BoardId("b_01J9ZSHARE000000000000001"),
            boardTitle = "Optics Lesson",
            pageCount = 4,
            format = ShareFormat.PDF,
            selectedPageId = PageId("p_01J9ZPAGE0000000000000001"),
            canSelectCurrentPagePdf = true,
        )
        composeTestRule.setContent {
            ChalkmateTheme(darkTheme = darkTheme) {
                ShareScreen(
                    uiState = state,
                    onFormatSelected = {},
                    onPreviousPageClick = {},
                    onNextPageClick = {},
                    onExportClick = {},
                    onRetryClick = {},
                    onBackClick = {},
                    onPdfScopeSelected = { selectedScope = it },
                    onPdfIncludeTitleHeaderChanged = { titleHeader = it },
                    onPdfIncludePageNumbersChanged = { pageNumbers = it },
                )
            }
        }
        val activity = composeTestRule.activity
        val currentPageText = activity.getString(R.string.share_pdf_scope_current)
        val titleRowText = activity.getString(R.string.share_pdf_include_title)
        val pageNumbersText = activity.getString(R.string.share_pdf_include_page_numbers)

        listOf(false, true).forEach { isDark ->
            composeTestRule.runOnIdle { darkTheme = isDark }
            composeTestRule.waitForIdle()
            composeTestRule.onNodeWithText(currentPageText).assertIsDisplayed()
            assertTrue(
                composeTestRule.onNodeWithText(currentPageText).getBoundsInRoot().run { bottom - top }.value >= 48f,
            )
            assertTrue(composeTestRule.onNodeWithText(titleRowText).getBoundsInRoot().run { bottom - top }.value >= 48f)
            assertTrue(
                composeTestRule.onNodeWithText(pageNumbersText).getBoundsInRoot().run { bottom - top }.value >= 48f,
            )
            composeTestRule.onNode(isRoot()).tryPerformAccessibilityChecks()
        }

        composeTestRule.onNodeWithText(currentPageText).performClick()
        composeTestRule.onNodeWithText(titleRowText).performClick()
        composeTestRule.onNodeWithText(pageNumbersText).performClick()
        assertEquals(PdfExportScope.CURRENT_PAGE, selectedScope)
        assertEquals(false, titleHeader)
        assertEquals(false, pageNumbers)
    }
}
