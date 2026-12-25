package com.chalkmate.feature.board.api

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import com.chalkmate.core.designsystem.ChalkmateStrokeTokens
import com.chalkmate.core.designsystem.ChalkmateTheme
import com.chalkmate.feature.board.R
import com.chalkmate.feature.board.internal.BoardLayoutSpec
import com.chalkmate.feature.board.internal.PageBarPlacement
import com.chalkmate.feature.board.internal.ToolbarPlacement
import org.junit.jupiter.api.Test
import kotlin.math.max
import kotlin.math.min
import kotlin.math.pow
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNotEquals
import kotlin.test.assertTrue

class BoardThemeColorsTest {
    @Test
    fun `token to colour map passed to surface differs for every stroke token between light and dark themes`() {
        val lightMap = BoardLayoutSpec.resolveSurfaceStrokeColors(ChalkmateTheme.colors(darkTheme = false))
        val darkMap = BoardLayoutSpec.resolveSurfaceStrokeColors(ChalkmateTheme.colors(darkTheme = true))

        assertEquals(ChalkmateStrokeTokens.allTokens.toSet(), lightMap.keys)
        assertEquals(ChalkmateStrokeTokens.allTokens.toSet(), darkMap.keys)
        ChalkmateStrokeTokens.allTokens.forEach { token ->
            assertNotEquals(lightMap.getValue(token), darkMap.getValue(token), "Expected $token to re-colour")
        }
    }

    @Test
    fun `default ink resolves to Black name resource in light theme and White in dark theme`() {
        assertEquals(
            R.string.board_color_ink_default_light,
            BoardLayoutSpec.colorNameResId(ChalkmateStrokeTokens.INK_DEFAULT, isDarkTheme = false),
        )
        assertEquals(
            R.string.board_color_ink_default_dark,
            BoardLayoutSpec.colorNameResId(ChalkmateStrokeTokens.INK_DEFAULT, isDarkTheme = true),
        )
    }

    @Test
    fun `layout placement matches tablet landscape portrait compact portrait and compact height specs`() {
        val tabletLandscape = BoardLayoutSpec.resolveLayoutConfiguration(1280.dp, 800.dp, 0.dp, 48.dp)
        assertEquals(ToolbarPlacement.START_COLUMN, tabletLandscape.toolbarPlacement)
        assertEquals(PageBarPlacement.TOP_BAR, tabletLandscape.pageBarPlacement)
        // With zoom controls in the rail, 1280x800 collapses swatches into the popup so all buttons fit.
        assertFalse(tabletLandscape.inlinePalette)
        assertFalse(tabletLandscape.compactInsertMenu)

        // With Lasso and zoom controls in the rail, 1280x1040 fits inline swatches comfortably.
        val tallTabletLandscape = BoardLayoutSpec.resolveLayoutConfiguration(1280.dp, 1040.dp, 0.dp, 48.dp)
        assertTrue(tallTabletLandscape.inlinePalette)
        assertFalse(tallTabletLandscape.compactInsertMenu)

        val tabletPortrait = BoardLayoutSpec.resolveLayoutConfiguration(800.dp, 1280.dp, 0.dp, 48.dp)
        assertEquals(ToolbarPlacement.BOTTOM_BAR, tabletPortrait.toolbarPlacement)
        assertEquals(PageBarPlacement.TOP_BAR, tabletPortrait.pageBarPlacement)
        assertTrue(tabletPortrait.inlinePalette)
        assertFalse(tabletPortrait.compactInsertMenu)

        val phonePortrait = BoardLayoutSpec.resolveLayoutConfiguration(360.dp, 800.dp, 0.dp, 48.dp)
        assertEquals(ToolbarPlacement.BOTTOM_BAR, phonePortrait.toolbarPlacement)
        assertEquals(PageBarPlacement.BELOW_PAGE, phonePortrait.pageBarPlacement)
        assertFalse(phonePortrait.inlinePalette)
        assertTrue(phonePortrait.compactInsertMenu)

        val phoneLandscape = BoardLayoutSpec.resolveLayoutConfiguration(800.dp, 360.dp, 48.dp, 0.dp)
        assertEquals(ToolbarPlacement.START_COLUMN, phoneLandscape.toolbarPlacement)
        assertEquals(PageBarPlacement.END_COLUMN, phoneLandscape.pageBarPlacement)
        assertFalse(phoneLandscape.inlinePalette)
        assertFalse(phoneLandscape.compactInsertMenu)
    }

    @Test
    fun `stylus only selection indicator and toolbar surface meet 3 to 1 contrast in both themes`() {
        listOf(false, true).forEach { darkTheme ->
            val boardColors = ChalkmateTheme.colors(darkTheme = darkTheme).board
            val themeLabel = if (darkTheme) "dark" else "light"

            assertTrue(
                contrastRatio(boardColors.selectionIndicator, boardColors.toolbarSurface) >= 3.0,
                "Stylus-only on container on toolbarSurface ($themeLabel) must be >= 3:1",
            )
            assertTrue(
                contrastRatio(boardColors.toolbarSurface, boardColors.selectionIndicator) >= 3.0,
                "Stylus-only on icon/announcement text on selectionIndicator ($themeLabel) must be >= 3:1",
            )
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
