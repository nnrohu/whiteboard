package com.chalkmate.feature.share.api

import androidx.activity.ComponentActivity
import androidx.compose.material3.ColorScheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsEnabled
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.assertIsSelected
import androidx.compose.ui.test.getBoundsInRoot
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.isRoot
import androidx.compose.ui.test.junit4.accessibility.enableAccessibilityChecks
import androidx.compose.ui.test.junit4.v2.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.tryPerformAccessibilityChecks
import com.chalkmate.core.designsystem.ChalkmateTheme
import com.chalkmate.core.model.BoardId
import com.chalkmate.core.model.PageBackground
import com.chalkmate.core.model.PageId
import com.chalkmate.feature.share.R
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

private const val MIN_TOUCH_TARGET_DP = 48f

@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [36], qualifiers = "w360dp-h800dp-port-xhdpi")
class ShareScreenUiTest {
    @get:Rule
    val composeTestRule = createAndroidComposeRule<ComponentActivity>()

    @Test
    fun `accessibility checks pass across states and themes with 48dp touch targets`() {
        composeTestRule.enableAccessibilityChecks()
        var darkTheme by mutableStateOf(false)
        var state by mutableStateOf(readyState(pageCount = 1))
        var exportClicks = 0
        var retryClicks = 0
        var backClicks = 0

        composeTestRule.setContent {
            ChalkmateTheme(darkTheme = darkTheme) {
                ShareScreen(
                    uiState = state,
                    onFormatSelected = {},
                    onPreviousPageClick = {},
                    onNextPageClick = {},
                    onExportClick = { exportClicks++ },
                    onRetryClick = { retryClicks++ },
                    onBackClick = { backClicks++ },
                )
            }
        }

        val res = composeTestRule.activity.resources
        val backNode = composeTestRule.onNodeWithContentDescription(res.getString(R.string.share_action_back))
        assertMinTarget(backNode.getBoundsInRoot(), width = true, height = true)
        backNode.performClick()
        assertEquals(1, backClicks)

        val exportNode = composeTestRule.onNodeWithText(res.getString(R.string.share_action_export))
        assertMinTarget(exportNode.getBoundsInRoot(), width = false, height = true)
        exportNode.assertIsEnabled().performClick()
        assertEquals(1, exportClicks)

        composeTestRule.onNodeWithText(res.getQuantityString(R.plurals.share_page_count, 1, 1)).assertIsDisplayed()
        composeTestRule.onNodeWithText(res.getString(R.string.share_paper_summary)).assertIsDisplayed()

        shareAccessibilityStates().forEach { current ->
            listOf(false, true).forEach { dark ->
                state = current
                darkTheme = dark
                composeTestRule.waitForIdle()
                composeTestRule.onAllNodes(isRoot()).tryPerformAccessibilityChecks()
            }
        }

        state = readyState(pageCount = 3, errorKind = ShareErrorKind.EXPORT_FAILED)
        darkTheme = false
        composeTestRule.waitForIdle()
        val retryNode = composeTestRule.onNodeWithText(res.getString(R.string.share_action_retry))
        assertMinTarget(retryNode.getBoundsInRoot(), width = false, height = true)
        retryNode.assertIsDisplayed().performClick()
        assertEquals(1, retryClicks)
    }

    @Test
    fun `format selector and PNG stepper controls meet 48dp touch targets and emit callbacks`() {
        var previousClicks = 0
        var nextClicks = 0
        val selectedFormats = mutableListOf<ShareFormat>()
        composeTestRule.setContent {
            ChalkmateTheme(darkTheme = false) {
                ShareScreen(
                    uiState = pngReadyState(),
                    onFormatSelected = { selectedFormats += it },
                    onPreviousPageClick = { previousClicks++ },
                    onNextPageClick = { nextClicks++ },
                    onExportClick = {},
                    onRetryClick = {},
                    onBackClick = {},
                )
            }
        }
        val res = composeTestRule.activity.resources
        val radioRole = SemanticsMatcher.expectValue(SemanticsProperties.Role, Role.RadioButton)
        val pdfSegment = composeTestRule.onNode(hasText(res.getString(R.string.share_format_pdf)) and radioRole)
        val pngSegment = composeTestRule.onNode(hasText(res.getString(R.string.share_format_png)) and radioRole)
        val backupSegment = composeTestRule.onNode(hasText(res.getString(R.string.share_format_backup)) and radioRole)
        assertMinTarget(pdfSegment.getBoundsInRoot(), width = false, height = true)
        assertMinTarget(pngSegment.getBoundsInRoot(), width = false, height = true)
        assertMinTarget(backupSegment.getBoundsInRoot(), width = false, height = true)
        pngSegment.assertIsSelected()
        pdfSegment.performClick()
        backupSegment.performClick()
        assertEquals(listOf(ShareFormat.PDF, ShareFormat.BACKUP), selectedFormats)

        val prevNode = composeTestRule.onNodeWithContentDescription(res.getString(R.string.share_action_previous_page))
        val nextNode = composeTestRule.onNodeWithContentDescription(res.getString(R.string.share_action_next_page))
        assertMinTarget(prevNode.getBoundsInRoot(), width = true, height = true)
        assertMinTarget(nextNode.getBoundsInRoot(), width = true, height = true)
        prevNode.performClick()
        nextNode.performClick()
        assertEquals(1, previousClicks)
        assertEquals(1, nextClicks)
    }

    @Test
    fun `button enablement, plural copy, progress, PNG picker, and error cards match UI state`() {
        var state by mutableStateOf(readyState(pageCount = 3))
        composeTestRule.setContent {
            ChalkmateTheme(darkTheme = false) {
                ShareScreen(
                    uiState = state,
                    onFormatSelected = {},
                    onPreviousPageClick = {},
                    onNextPageClick = {},
                    onExportClick = {},
                    onRetryClick = {},
                    onBackClick = {},
                )
            }
        }
        val res = composeTestRule.activity.resources
        val exportLabel = res.getString(R.string.share_action_export)
        val exportPngLabel = res.getString(R.string.share_action_export_png)
        val retryLabel = res.getString(R.string.share_action_retry)

        composeTestRule.onNodeWithText(res.getQuantityString(R.plurals.share_page_count, 3, 3)).assertIsDisplayed()
        composeTestRule.onNodeWithText(exportLabel).assertIsEnabled()

        state = readyState(pageCount = 3, isExporting = true)
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithText(res.getString(R.string.share_exporting_message)).assertIsDisplayed()
        composeTestRule.onNodeWithText(exportLabel).assertIsNotEnabled()

        state = pngReadyState()
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithText(res.getString(R.string.share_png_summary)).assertIsDisplayed()
        composeTestRule.onNodeWithText(res.getString(R.string.share_page_position, 2, 4)).assertIsDisplayed()
        composeTestRule.onNodeWithText("Worked Examples").assertIsDisplayed()
        composeTestRule.onNodeWithText(exportPngLabel).assertIsEnabled()

        state = pngReadyState(isExporting = true)
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithText(res.getString(R.string.share_exporting_message_png)).assertIsDisplayed()
        composeTestRule.onNodeWithText(exportPngLabel).assertIsNotEnabled()
        composeTestRule.onNodeWithContentDescription(res.getString(R.string.share_action_previous_page))
            .assertIsNotEnabled()
        composeTestRule.onNodeWithContentDescription(res.getString(R.string.share_action_next_page))
            .assertIsNotEnabled()

        state = pngReadyState(errorKind = ShareErrorKind.EXPORT_FAILED)
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithText(res.getString(R.string.share_error_export_title_png)).assertIsDisplayed()
        composeTestRule.onNodeWithText(retryLabel).assertIsDisplayed()

        state = ShareUiState(isLoading = false, boardId = SAMPLE_BOARD_ID, errorKind = ShareErrorKind.CORRUPT_BOARD)
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithText(res.getString(R.string.share_error_corrupt_title)).assertIsDisplayed()
        composeTestRule.onNodeWithText(exportLabel).assertIsNotEnabled()
        composeTestRule.onNodeWithText(retryLabel).assertDoesNotExist()

        state = ShareUiState(isLoading = false, errorKind = ShareErrorKind.MISSING_BOARD)
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithText(res.getString(R.string.share_error_missing_title)).assertIsDisplayed()
        composeTestRule.onNodeWithText(exportLabel).assertIsNotEnabled()
        composeTestRule.onNodeWithText(retryLabel).assertDoesNotExist()
    }

    @Test
    fun `text meets 4_5 to 1 and icons and segment borders meet 3 to 1 contrast in light and dark themes`() {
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
            assertTrue(
                contrastRatio(scheme.onSecondaryContainer, scheme.secondaryContainer) >= 4.5,
                "onSecondaryContainer/secondaryContainer ($theme)",
            )
            assertTrue(contrastRatio(scheme.onPrimary, scheme.primary) >= 4.5, "onPrimary/primary ($theme)")
            assertTrue(contrastRatio(scheme.onSurface, scheme.surface) >= 3.0, "icon onSurface/surface ($theme)")
            assertTrue(contrastRatio(scheme.outline, scheme.surface) >= 3.0, "outline/surface ($theme)")
            assertTrue(contrastRatio(scheme.error, scheme.surface) >= 4.5, "error/surface ($theme)")
        }
    }

    private fun assertMinTarget(bounds: androidx.compose.ui.unit.DpRect, width: Boolean, height: Boolean) {
        if (width) assertTrue((bounds.right - bounds.left).value >= MIN_TOUCH_TARGET_DP)
        if (height) assertTrue((bounds.bottom - bounds.top).value >= MIN_TOUCH_TARGET_DP)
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

    private companion object {
        val SAMPLE_BOARD_ID = BoardId("b_share01")
        val SAMPLE_PAGES = listOf(
            SharePageOption(PageId("p_share01"), 1, "Overview", PageBackground.PLAIN),
            SharePageOption(PageId("p_share02"), 2, "Worked Examples", PageBackground.RULED),
            SharePageOption(PageId("p_share03"), 3, "Practice Grid", PageBackground.GRID),
            SharePageOption(PageId("p_share04"), 4, null, PageBackground.DOTS),
        )

        fun readyState(pageCount: Int, isExporting: Boolean = false, errorKind: ShareErrorKind? = null) = ShareUiState(
            isLoading = false,
            boardId = SAMPLE_BOARD_ID,
            boardTitle = "Algebra — Quadratic Equations",
            pageCount = pageCount,
            isExporting = isExporting,
            errorKind = errorKind,
        )

        fun shareAccessibilityStates(): List<ShareUiState> = listOf(
            readyState(pageCount = 4),
            readyState(pageCount = 4, isExporting = true),
            readyState(pageCount = 4, errorKind = ShareErrorKind.EXPORT_FAILED),
            pngReadyState(),
            pngReadyState(isLoadingPages = true),
            pngReadyState(isExporting = true),
            pngReadyState(errorKind = ShareErrorKind.EXPORT_FAILED),
            backupReadyState(),
            backupReadyState(isExporting = true),
            backupReadyState(errorKind = ShareErrorKind.EXPORT_FAILED),
            ShareUiState(isLoading = false, boardId = SAMPLE_BOARD_ID, errorKind = ShareErrorKind.CORRUPT_BOARD),
            ShareUiState(isLoading = false, errorKind = ShareErrorKind.MISSING_BOARD),
        )

        fun backupReadyState(isExporting: Boolean = false, errorKind: ShareErrorKind? = null) = ShareUiState(
            isLoading = false,
            boardId = SAMPLE_BOARD_ID,
            boardTitle = "Algebra — Quadratic Equations",
            pageCount = SAMPLE_PAGES.size,
            format = ShareFormat.BACKUP,
            isExporting = isExporting,
            errorKind = errorKind,
        )

        fun pngReadyState(
            isLoadingPages: Boolean = false,
            isExporting: Boolean = false,
            errorKind: ShareErrorKind? = null,
        ) = ShareUiState(
            isLoading = false,
            isLoadingPages = isLoadingPages,
            boardId = SAMPLE_BOARD_ID,
            boardTitle = "Algebra — Quadratic Equations",
            pageCount = SAMPLE_PAGES.size,
            format = ShareFormat.PNG,
            pages = if (isLoadingPages) emptyList() else SAMPLE_PAGES,
            selectedPageId = if (isLoadingPages) null else SAMPLE_PAGES[1].pageId,
            isExporting = isExporting,
            errorKind = errorKind,
        )
    }
}
