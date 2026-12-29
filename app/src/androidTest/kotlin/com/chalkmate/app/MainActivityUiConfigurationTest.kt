package com.chalkmate.app

import android.app.UiAutomation
import android.app.UiModeManager
import android.content.res.Configuration
import android.os.Build
import android.os.ParcelFileDescriptor
import androidx.annotation.StringRes
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.semantics.getOrNull
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsEnabled
import androidx.compose.ui.test.assertIsSelected
import androidx.compose.ui.test.getBoundsInRoot
import androidx.compose.ui.test.hasClickAction
import androidx.compose.ui.test.hasContentDescription
import androidx.compose.ui.test.isEnabled
import androidx.compose.ui.test.junit4.v2.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performTouchInput
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import kotlin.math.roundToInt
import kotlin.test.assertTrue
import com.chalkmate.feature.board.R as BoardR

/**
 * Verifies [S3] across rotation, window resize, and dark/light theme changes on an active [MainActivity].
 */
@RunWith(AndroidJUnit4::class)
class MainActivityUiConfigurationTest {
    @get:Rule
    val composeTestRule = createAndroidComposeRule<MainActivity>()

    @Test
    fun rotationResizeAndThemeSwitchPreserveBoardToolsColoursAndUndoHistory() {
        composeTestRule.waitUntil(WAIT_TIMEOUT_MS) {
            findPageSnapshot() != null &&
                composeTestRule.onAllNodes(hasContentDescription(ADD_PAGE_PREFIX, substring = true) and isEnabled())
                    .fetchSemanticsNodes().isNotEmpty()
        }
        composeTestRule.waitForIdle()
        val initial = checkNotNull(findPageSnapshot())
        val cfg = composeTestRule.activity.resources
        val density = cfg.displayMetrics.density
        val initialOrientation = cfg.configuration.orientation
        val workPage = initial.pageNumber + 1
        val workTotal = initial.pageCount + 1

        try {
            onDesc(BoardR.string.board_tool_pen).performScrollTo().performClick()
            selectColor(BoardR.string.board_color_ink_blue)
            onDesc(BoardR.string.board_page_add_description, initial.pageNumber).performScrollTo().performClick()
            awaitPage(workPage, workTotal, items = 0)
            onDesc(BoardR.string.board_tool_highlighter).performScrollTo().performClick()
            selectColor(BoardR.string.board_color_highlight_pink)
            drawStroke(workPage, workTotal, itemsAfter = 1, yFraction = STROKE_A_Y)
            drawStroke(workPage, workTotal, itemsAfter = 2, yFraction = STROKE_B_Y)
            onDesc(BoardR.string.board_action_undo).performScrollTo().performClick()
            awaitPage(workPage, workTotal, items = 1)

            val opposite = if (initialOrientation == Configuration.ORIENTATION_LANDSCAPE) {
                Configuration.ORIENTATION_PORTRAIT
            } else {
                Configuration.ORIENTATION_LANDSCAPE
            }
            awaitRecreation(expectedOrientation = opposite) {
                uiAutomation.setRotation(UiAutomation.ROTATION_FREEZE_90)
            }
            assertBoardPreserved(workPage, workTotal, items = 1, palette = PaletteForm.EITHER)
            awaitRecreation(expectedOrientation = initialOrientation) {
                uiAutomation.setRotation(UiAutomation.ROTATION_FREEZE_0)
            }
            assertBoardPreserved(workPage, workTotal, items = 1, palette = PaletteForm.EITHER)
            uiAutomation.setRotation(UiAutomation.ROTATION_UNFREEZE)

            verifyResize(density, workPage, workTotal)
            verifyThemeAndUndo(workPage, workTotal)
        } finally {
            runSafely { uiAutomation.setRotation(UiAutomation.ROTATION_UNFREEZE) }
            runSafely { runShell("wm size reset") }
            runSafely { setNightMode(dark = false) }
        }
    }

    private fun verifyResize(density: Float, page: Int, total: Int) {
        val longPx = (COMPACT_LONG_DP * density).roundToInt()
        val shortPx = (COMPACT_SHORT_DP * density).roundToInt()
        awaitRecreation(expectedOrientation = Configuration.ORIENTATION_LANDSCAPE) {
            runShell("wm size ${longPx}x$shortPx")
        }
        assertBoardPreserved(page, total, items = 1, palette = PaletteForm.POPUP)
        val undoLand = onDesc(BoardR.string.board_action_undo).performScrollTo().getBoundsInRoot()
        val prevLand = onDesc(BoardR.string.board_page_previous).performScrollTo().getBoundsInRoot()
        assertTrue(
            prevLand.left > undoLand.right,
            "Compact-height places toolbar left ($undoLand) and page bar right ($prevLand)",
        )

        awaitRecreation(expectedOrientation = Configuration.ORIENTATION_PORTRAIT) {
            runShell("wm size ${shortPx}x$longPx")
        }
        assertBoardPreserved(page, total, items = 1, palette = PaletteForm.POPUP)
        val pagePort = composeTestRule.onNodeWithContentDescription(pageDesc(page, total, items = 1)).getBoundsInRoot()
        val prevPort = onDesc(BoardR.string.board_page_previous).performScrollTo().getBoundsInRoot()
        val undoPort = onDesc(BoardR.string.board_action_undo).performScrollTo().getBoundsInRoot()
        assertTrue(
            prevPort.top >= pagePort.bottom && undoPort.top > prevPort.bottom,
            "Compact-portrait stacks page ($pagePort), page bar ($prevPort), and toolbar ($undoPort)",
        )

        runShell("wm size reset")
        assertBoardPreserved(page, total, items = 1, palette = PaletteForm.EITHER)
    }

    private fun verifyThemeAndUndo(page: Int, total: Int) {
        awaitRecreation(expectedNightMask = Configuration.UI_MODE_NIGHT_YES) { setNightMode(dark = true) }
        assertBoardPreserved(page, total, items = 1, palette = PaletteForm.EITHER)
        onDesc(BoardR.string.board_tool_pen).performScrollTo().performClick()
        assertColorSelected(BoardR.string.board_color_ink_blue)
        selectColor(BoardR.string.board_color_ink_default_dark)

        awaitRecreation(expectedNightMask = Configuration.UI_MODE_NIGHT_NO) { setNightMode(dark = false) }
        awaitPage(page, total, items = 1)
        onDesc(BoardR.string.board_tool_pen).assertIsSelected()
        assertColorSelected(BoardR.string.board_color_ink_default_light)
        onDesc(BoardR.string.board_tool_highlighter).performScrollTo().performClick()
        assertColorSelected(BoardR.string.board_color_highlight_pink)
        onDesc(BoardR.string.board_action_redo).performScrollTo().performClick()
        awaitPage(page, total, items = 2)
        onDesc(BoardR.string.board_action_undo).performScrollTo().performClick()
        awaitPage(page, total, items = 1)
        onDesc(BoardR.string.board_action_undo).performScrollTo().performClick()
        awaitPage(page, total, items = 0)
    }

    private fun awaitRecreation(expectedOrientation: Int? = null, expectedNightMask: Int? = null, trigger: () -> Unit) {
        val before = composeTestRule.activity
        trigger()
        composeTestRule.waitUntil(RECREATION_TIMEOUT_MS) {
            val snapshot = runCatching {
                val current = composeTestRule.activity
                current to current.resources.configuration
            }.getOrNull() ?: return@waitUntil false
            val (current, cfg) = snapshot
            current !== before && !current.isDestroyed &&
                (expectedOrientation == null || cfg.orientation == expectedOrientation) &&
                (expectedNightMask == null || (cfg.uiMode and Configuration.UI_MODE_NIGHT_MASK) == expectedNightMask)
        }
        composeTestRule.waitForIdle()
    }

    private fun assertBoardPreserved(page: Int, total: Int, items: Int, palette: PaletteForm) {
        awaitPage(page, total, items)
        val r = composeTestRule.activity.resources
        composeTestRule.onNodeWithContentDescription(pageDesc(page, total, items)).assertIsDisplayed()
        composeTestRule.onNodeWithText(r.getString(BoardR.string.board_page_counter, page, total)).assertIsDisplayed()
        onDesc(BoardR.string.board_tool_highlighter).assertIsSelected()
        onDesc(BoardR.string.board_action_undo).assertIsEnabled()
        onDesc(BoardR.string.board_action_redo).assertIsEnabled()
        val pink = r.getString(BoardR.string.board_color_highlight_pink)
        when (palette) {
            PaletteForm.POPUP -> onDesc(BoardR.string.board_palette_button_description, pink)
                .performScrollTo()
                .assertIsDisplayed()

            PaletteForm.EITHER -> assertColorSelected(BoardR.string.board_color_highlight_pink)
        }
    }

    /**
     * Picks a colour in whichever palette form the current window shows: the inline swatch, or the
     * "Colour: name" button and then the swatch in its popup (compact windows, such as any phone).
     */
    private fun selectColor(@StringRes colorName: Int) {
        if (!isInlinePalette()) {
            composeTestRule.onNode(hasContentDescription(paletteButtonPrefix(), substring = true) and hasClickAction())
                .performScrollTo()
                .performClick()
        }
        onDesc(colorName).performClick()
        composeTestRule.waitForIdle()
    }

    /** Checks the selected colour on the inline swatch, or on the palette button that names it. */
    private fun assertColorSelected(@StringRes colorName: Int) {
        if (isInlinePalette()) {
            onDesc(colorName).assertIsSelected()
        } else {
            val name = composeTestRule.activity.resources.getString(colorName)
            onDesc(BoardR.string.board_palette_button_description, name).performScrollTo().assertIsDisplayed()
        }
    }

    private fun isInlinePalette(): Boolean = composeTestRule
        .onAllNodes(hasContentDescription(paletteButtonPrefix(), substring = true) and hasClickAction())
        .fetchSemanticsNodes()
        .isEmpty()

    private fun paletteButtonPrefix(): String =
        composeTestRule.activity.resources.getString(BoardR.string.board_palette_button_description, "")

    /** Which palette form a step must show: [POPUP] when the window size forces it, else either. */
    private enum class PaletteForm { POPUP, EITHER }

    private fun drawStroke(page: Int, total: Int, itemsAfter: Int, yFraction: Float) {
        composeTestRule.onNodeWithContentDescription(pageDesc(page, total, itemsAfter - 1)).performTouchInput {
            down(Offset(width * STROKE_START_X_FRACTION, height * yFraction))
            moveTo(Offset(centerX, height * yFraction))
            moveTo(Offset(width * STROKE_END_X_FRACTION, height * yFraction))
            up()
        }
        awaitPage(page, total, itemsAfter)
    }

    private fun pageDesc(page: Int, total: Int, items: Int): String = composeTestRule.activity.resources
        .getQuantityString(BoardR.plurals.board_page_area_description, items, page, total, items)

    private fun onDesc(@StringRes id: Int, vararg args: Any) = composeTestRule.onNodeWithContentDescription(
        composeTestRule.activity.resources.let { r -> if (args.isEmpty()) r.getString(id) else r.getString(id, *args) },
    )

    private fun awaitPage(page: Int, total: Int, items: Int) =
        composeTestRule.waitUntil(WAIT_TIMEOUT_MS) { findPageSnapshot() == PageSnapshot(page, total, items) }

    private fun findPageSnapshot(): PageSnapshot? = composeTestRule
        .onAllNodes(SemanticsMatcher.keyIsDefined(SemanticsProperties.ContentDescription))
        .fetchSemanticsNodes()
        .firstNotNullOfOrNull { node ->
            val desc = node.config.getOrNull(SemanticsProperties.ContentDescription)
                ?.firstOrNull { PAGE_AREA_REGEX.matches(it) } ?: return@firstNotNullOfOrNull null
            PAGE_AREA_REGEX.matchEntire(desc)?.destructured?.let { (p, t, i) ->
                PageSnapshot(p.toInt(), t.toInt(), i.toInt())
            }
        }

    private fun setNightMode(dark: Boolean) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            runShell(if (dark) "cmd uimode night yes" else "cmd uimode night no")
        } else {
            val manager = InstrumentationRegistry.getInstrumentation().targetContext
                .getSystemService(UiModeManager::class.java)
            composeTestRule.runOnUiThread {
                manager.nightMode = if (dark) UiModeManager.MODE_NIGHT_YES else UiModeManager.MODE_NIGHT_NO
                if (!dark) manager.disableCarMode(0)
            }
        }
    }

    private data class PageSnapshot(val pageNumber: Int, val pageCount: Int, val itemCount: Int)

    private companion object {
        const val WAIT_TIMEOUT_MS = 10_000L
        const val RECREATION_TIMEOUT_MS = 20_000L
        const val COMPACT_LONG_DP = 800
        const val COMPACT_SHORT_DP = 360
        const val STROKE_START_X_FRACTION = 0.25f
        const val STROKE_END_X_FRACTION = 0.75f
        const val STROKE_A_Y = 0.35f
        const val STROKE_B_Y = 0.65f
        const val ADD_PAGE_PREFIX = "Add page after page "
        val PAGE_AREA_REGEX = Regex("""^Page (\d+) of (\d+), (\d+) items?$""")
    }
}

private val uiAutomation: UiAutomation get() = InstrumentationRegistry.getInstrumentation().uiAutomation

private fun runShell(command: String) {
    ParcelFileDescriptor.AutoCloseInputStream(uiAutomation.executeShellCommand(command))
        .bufferedReader().use { reader -> reader.forEachLine {} }
}

@Suppress("TooGenericExceptionCaught") // Best-effort test teardown must not mask the original failure.
private inline fun runSafely(block: () -> Unit) {
    try {
        block()
    } catch (_: RuntimeException) {
        // Ignore teardown errors when resetting device rotation, size, or theme.
    }
}
