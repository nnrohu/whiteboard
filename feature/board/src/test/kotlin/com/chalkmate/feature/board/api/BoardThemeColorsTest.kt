package com.chalkmate.feature.board.api

import androidx.compose.ui.unit.dp
import com.chalkmate.core.designsystem.ChalkmateStrokeTokens
import com.chalkmate.core.designsystem.ChalkmateTheme
import com.chalkmate.feature.board.R
import com.chalkmate.feature.board.internal.BoardLayoutSpec
import com.chalkmate.feature.board.internal.PageBarPlacement
import com.chalkmate.feature.board.internal.ToolbarPlacement
import org.junit.jupiter.api.Test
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
        assertTrue(tabletLandscape.inlinePalette)

        val tabletPortrait = BoardLayoutSpec.resolveLayoutConfiguration(800.dp, 1280.dp, 0.dp, 48.dp)
        assertEquals(ToolbarPlacement.BOTTOM_BAR, tabletPortrait.toolbarPlacement)
        assertEquals(PageBarPlacement.TOP_BAR, tabletPortrait.pageBarPlacement)
        assertTrue(tabletPortrait.inlinePalette)

        val phonePortrait = BoardLayoutSpec.resolveLayoutConfiguration(360.dp, 800.dp, 0.dp, 48.dp)
        assertEquals(ToolbarPlacement.BOTTOM_BAR, phonePortrait.toolbarPlacement)
        assertEquals(PageBarPlacement.BELOW_PAGE, phonePortrait.pageBarPlacement)
        assertFalse(phonePortrait.inlinePalette)

        val phoneLandscape = BoardLayoutSpec.resolveLayoutConfiguration(800.dp, 360.dp, 48.dp, 0.dp)
        assertEquals(ToolbarPlacement.START_COLUMN, phoneLandscape.toolbarPlacement)
        assertEquals(PageBarPlacement.END_COLUMN, phoneLandscape.pageBarPlacement)
        assertFalse(phoneLandscape.inlinePalette)
    }
}
