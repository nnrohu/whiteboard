package com.chalkmate.feature.share.api

import androidx.activity.ComponentActivity
import androidx.compose.material3.ColorScheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsEnabled
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.getBoundsInRoot
import androidx.compose.ui.test.isRoot
import androidx.compose.ui.test.junit4.accessibility.enableAccessibilityChecks
import androidx.compose.ui.test.junit4.v2.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.tryPerformAccessibilityChecks
import com.chalkmate.core.designsystem.ChalkmateTheme
import com.chalkmate.core.model.BoardId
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
                    onExportClick = { exportClicks++ },
                    onRetryClick = { retryClicks++ },
                    onBackClick = { backClicks++ },
                )
            }
        }

        val res = composeTestRule.activity.resources
        val backNode = composeTestRule.onNodeWithContentDescription(res.getString(R.string.share_action_back))
        val backBounds = backNode.getBoundsInRoot()
        assertTrue((backBounds.right - backBounds.left).value >= MIN_TOUCH_TARGET_DP)
        assertTrue((backBounds.bottom - backBounds.top).value >= MIN_TOUCH_TARGET_DP)
        backNode.performClick()
        assertEquals(1, backClicks)

        val exportLabel = res.getString(R.string.share_action_export)
        val exportNode = composeTestRule.onNodeWithText(exportLabel)
        val exportBounds = exportNode.getBoundsInRoot()
        assertTrue((exportBounds.bottom - exportBounds.top).value >= MIN_TOUCH_TARGET_DP)
        exportNode.assertIsEnabled().performClick()
        assertEquals(1, exportClicks)

        composeTestRule.onNodeWithText(res.getQuantityString(R.plurals.share_page_count, 1, 1)).assertIsDisplayed()
        composeTestRule.onNodeWithText(res.getString(R.string.share_paper_summary)).assertIsDisplayed()

        val states = listOf(
            readyState(pageCount = 4),
            readyState(pageCount = 4, isExporting = true),
            readyState(pageCount = 4, errorKind = ShareErrorKind.EXPORT_FAILED),
            ShareUiState(isLoading = false, boardId = SAMPLE_BOARD_ID, errorKind = ShareErrorKind.CORRUPT_BOARD),
            ShareUiState(isLoading = false, errorKind = ShareErrorKind.MISSING_BOARD),
        )
        states.forEach { current ->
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
        val retryBounds = retryNode.getBoundsInRoot()
        assertTrue((retryBounds.bottom - retryBounds.top).value >= MIN_TOUCH_TARGET_DP)
        retryNode.assertIsDisplayed().performClick()
        assertEquals(1, retryClicks)
    }

    @Test
    fun `button enablement, plural copy, progress, and error cards match UI state`() {
        var state by mutableStateOf(readyState(pageCount = 3))
        composeTestRule.setContent {
            ChalkmateTheme(darkTheme = false) {
                ShareScreen(
                    uiState = state,
                    onExportClick = {},
                    onRetryClick = {},
                    onBackClick = {},
                )
            }
        }
        val res = composeTestRule.activity.resources
        val exportLabel = res.getString(R.string.share_action_export)
        val retryLabel = res.getString(R.string.share_action_retry)

        composeTestRule.onNodeWithText(res.getQuantityString(R.plurals.share_page_count, 3, 3)).assertIsDisplayed()
        composeTestRule.onNodeWithText(exportLabel).assertIsEnabled()

        state = readyState(pageCount = 3, isExporting = true)
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithText(res.getString(R.string.share_exporting_message)).assertIsDisplayed()
        composeTestRule.onNodeWithText(exportLabel).assertIsNotEnabled()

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

    private companion object {
        val SAMPLE_BOARD_ID = BoardId("b_share01")

        fun readyState(pageCount: Int, isExporting: Boolean = false, errorKind: ShareErrorKind? = null) = ShareUiState(
            isLoading = false,
            boardId = SAMPLE_BOARD_ID,
            boardTitle = "Algebra — Quadratic Equations",
            pageCount = pageCount,
            isExporting = isExporting,
            errorKind = errorKind,
        )
    }
}
