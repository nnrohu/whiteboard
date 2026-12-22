package com.chalkmate.core.designsystem

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.luminance
import org.junit.jupiter.api.Test
import kotlin.math.max
import kotlin.math.min
import kotlin.math.roundToInt
import kotlin.test.assertEquals
import kotlin.test.assertNotEquals
import kotlin.test.assertTrue

class ChalkmateColorTokensTest {
    @Test
    fun `stroke token names match canvas-ops colorToken pattern and required inventory`() {
        val expectedPens = listOf("ink.default", "ink.blue", "ink.red", "ink.green", "ink.orange")
        val expectedHighlighters = listOf("highlight.yellow", "highlight.green", "highlight.pink")

        assertEquals(expectedPens, ChalkmateStrokeTokens.penTokens)
        assertEquals(expectedHighlighters, ChalkmateStrokeTokens.highlighterTokens)
        assertEquals(expectedPens + expectedHighlighters, ChalkmateStrokeTokens.allTokens)

        ChalkmateStrokeTokens.allTokens.forEach { token ->
            assertTrue(COLOR_TOKEN_REGEX.matches(token), "Invalid colorToken '$token'")
            assertTrue(FORBIDDEN_UI_ROLE_NAMES.none { token.endsWith(".$it") }, "UI alias token '$token'")
        }
        assertNotEquals(DarkChalkmateColors.inkRed, DarkChalkmateColorScheme.error)
        assertNotEquals(LightChalkmateColors.inkDefault, LightChalkmateColorScheme.primary)

        THEMES.forEach { (themeName, colors) ->
            assertEquals(expectedPens.toSet(), colors.inkColors.keys, "$themeName missing pen tokens")
            assertEquals(expectedHighlighters.toSet(), colors.highlightColors.keys, "$themeName missing highlights")
            colors.strokeColors.forEach { (token, color) ->
                assertEquals(OPAQUE_ALPHA, color.alpha, "$themeName '$token' must be opaque")
            }
        }
    }

    @Test
    fun `every pen colour has at least 3 to 1 contrast against page in both themes`() {
        THEMES.forEach { (themeName, colors) ->
            ChalkmateStrokeTokens.penTokens.forEach { token ->
                val contrast = contrastRatio(colors.penColor(token), colors.board.page)
                assertTrue(contrast >= MIN_CONTRAST, "$themeName '$token' vs page contrast $contrast < $MIN_CONTRAST")
            }
        }
    }

    @Test
    fun `every pen under every highlighter composited per ADR 0007 keeps 3 to 1 contrast in both themes`() {
        THEMES.forEach { (themeName, colors) ->
            ROUNDING_MODES.forEach { (mode, round8Bit) ->
                ChalkmateStrokeTokens.highlighterTokens.forEach { hlToken ->
                    val highlighter = colors.highlighterColor(hlToken)
                    val hlOnPage = compositeOver(colors.board.page, highlighter, colors.isDark, round8Bit)
                    assertNotEquals(colors.board.page, hlOnPage, "$themeName ($mode) '$hlToken' invisible on page")

                    ChalkmateStrokeTokens.penTokens.forEach { penToken ->
                        val penUnderHl = compositeOver(colors.penColor(penToken), highlighter, colors.isDark, round8Bit)
                        val contrast = contrastRatio(penUnderHl, hlOnPage)
                        assertTrue(
                            contrast >= MIN_CONTRAST,
                            "$themeName ($mode) '$penToken' under '$hlToken' contrast $contrast < $MIN_CONTRAST",
                        )
                    }
                }
            }
        }
    }

    @Test
    fun `page pattern tokens stay opaque, visible on page, and gentler than inkDefault in both themes`() {
        THEMES.forEach { (themeName, colors) ->
            val inkContrast = contrastRatio(colors.inkDefault, colors.board.page)
            val patterns = listOf("patternLine" to colors.board.patternLine, "patternDot" to colors.board.patternDot)
            patterns.forEach { (tokenName, tokenColor) ->
                assertEquals(OPAQUE_ALPHA, tokenColor.alpha, "$themeName $tokenName must be opaque")
                assertNotEquals(colors.board.page, tokenColor, "$themeName $tokenName must differ from page")
                val patternContrast = contrastRatio(tokenColor, colors.board.page)
                assertTrue(patternContrast > 1.0f, "$themeName $tokenName must be visible on page")
                assertTrue(
                    patternContrast < inkContrast,
                    "$themeName $tokenName contrast ($patternContrast) must stay below inkDefault ($inkContrast)",
                )
            }
        }
    }

    @Test
    fun `page and surround differ and pageEdge contrasts at least 3 to 1 against surround in both themes`() {
        THEMES.forEach { (themeName, colors) ->
            assertNotEquals(colors.board.page, colors.board.surround, "$themeName page must differ from surround")
            assertNotEquals(colors.board.pageEdge, colors.board.page, "$themeName pageEdge must differ from page")
            val contrast = contrastRatio(colors.board.pageEdge, colors.board.surround)
            assertTrue(contrast >= MIN_CONTRAST, "$themeName pageEdge vs surround $contrast < $MIN_CONTRAST")
        }
    }

    @Test
    fun `selectionIndicator contrasts at least 3 to 1 against toolbarSurface and avoids AI colour in both themes`() {
        THEMES.forEach { (themeName, colors) ->
            val contrast = contrastRatio(colors.board.selectionIndicator, colors.board.toolbarSurface)
            assertTrue(contrast >= MIN_CONTRAST, "$themeName selectionIndicator $contrast < $MIN_CONTRAST")
            assertTrue(colors.board.selectionIndicator !in AI_TOKENS, "$themeName selectionIndicator used AI colour")
        }
    }

    @Test
    fun `every swatch fill or swatchOutline contrasts at least 3 to 1 against toolbarSurface in both themes`() {
        THEMES.forEach { (themeName, colors) ->
            val outlineContrast = contrastRatio(colors.board.swatchOutline, colors.board.toolbarSurface)
            assertTrue(outlineContrast >= MIN_CONTRAST, "$themeName swatchOutline $outlineContrast < $MIN_CONTRAST")
            ChalkmateStrokeTokens.allTokens.forEach { token ->
                val fillContrast = contrastRatio(colors.strokeColor(token), colors.board.toolbarSurface)
                assertTrue(
                    max(fillContrast, outlineContrast) >= MIN_CONTRAST,
                    "$themeName swatch '$token' edge contrast < $MIN_CONTRAST",
                )
            }
        }
    }

    @Test
    fun `unknown ink and highlight tokens resolve to defined fallbacks without throwing`() {
        val unknownInk = listOf("ink.retired", "ink.purple", "ink.", "marker.blue", "unknown", "")
        val unknownHighlight = listOf("highlight.cyan", "highlight.retired", "highlight.")

        unknownInk.forEach { token ->
            assertEquals(ChalkmateStrokeTokens.INK_DEFAULT, ChalkmateStrokeTokens.resolveOrFallback(token))
        }
        unknownHighlight.forEach {
            assertEquals(ChalkmateStrokeTokens.HIGHLIGHT_YELLOW, ChalkmateStrokeTokens.resolveOrFallback(it))
        }

        THEMES.forEach { (themeName, colors) ->
            unknownInk.forEach { token ->
                assertEquals(colors.inkDefault, colors.strokeColor(token), "$themeName strokeColor('$token')")
                assertEquals(colors.inkDefault, colors.penColor(token), "$themeName penColor('$token')")
            }
            unknownHighlight.forEach { token ->
                assertEquals(colors.highlightYellow, colors.strokeColor(token), "$themeName strokeColor('$token')")
                assertEquals(
                    colors.highlightYellow,
                    colors.highlighterColor(token),
                    "$themeName highlighterColor('$token')",
                )
            }
            assertEquals(colors.inkDefault, colors.penColor(ChalkmateStrokeTokens.HIGHLIGHT_YELLOW))
            assertEquals(colors.highlightYellow, colors.highlighterColor(ChalkmateStrokeTokens.INK_BLUE))
        }
    }

    @Test
    fun `switching between light and dark theme re-colours strokes and exposes theme tokens`() {
        assertEquals(LightChalkmateColors, ChalkmateTheme.colors(darkTheme = false))
        assertEquals(DarkChalkmateColors, ChalkmateTheme.colors(darkTheme = true))
        assertEquals(LightChalkmateColorScheme, ChalkmateTheme.colorScheme(darkTheme = false))
        assertEquals(DarkChalkmateColorScheme, ChalkmateTheme.colorScheme(darkTheme = true))
        assertNotEquals(LightChalkmateColorScheme.background, DarkChalkmateColorScheme.background)

        ChalkmateStrokeTokens.allTokens.forEach { token ->
            assertNotEquals(
                LightChalkmateColors.strokeColor(token),
                DarkChalkmateColors.strokeColor(token),
                "Theme switch should re-colour '$token'",
            )
        }
    }

    private fun compositeOver(background: Color, highlighter: Color, isDark: Boolean, round8Bit: Boolean): Color {
        fun blendChannel(dst: Float, hl: Float): Float = if (!round8Bit) {
            if (isDark) MAX_CHANNEL - (MAX_CHANNEL - hl) * (MAX_CHANNEL - dst) else hl * dst
        } else {
            val dst8 = (dst * CHANNEL_MAX_8BIT).roundToInt()
            val hl8 = (hl * CHANNEL_MAX_8BIT).roundToInt()
            val out8 = if (isDark) {
                hl8 + dst8 - (hl8 * dst8 / CHANNEL_MAX_8BIT.toDouble()).roundToInt()
            } else {
                (hl8 * dst8 / CHANNEL_MAX_8BIT.toDouble()).roundToInt()
            }
            out8 / CHANNEL_MAX_8BIT
        }

        return Color(
            red = blendChannel(background.red, highlighter.red),
            green = blendChannel(background.green, highlighter.green),
            blue = blendChannel(background.blue, highlighter.blue),
            alpha = OPAQUE_ALPHA,
        )
    }

    private fun contrastRatio(first: Color, second: Color): Float {
        val l1 = first.luminance()
        val l2 = second.luminance()
        return (max(l1, l2) + WCAG_OFFSET) / (min(l1, l2) + WCAG_OFFSET)
    }

    private companion object {
        const val MIN_CONTRAST = 3.0f
        const val WCAG_OFFSET = 0.05f
        const val OPAQUE_ALPHA = 1.0f
        const val MAX_CHANNEL = 1.0f
        const val CHANNEL_MAX_8BIT = 255f

        val COLOR_TOKEN_REGEX = Regex("^[a-z][a-zA-Z0-9]*(\\.[a-z][a-zA-Z0-9]*)+$")
        val FORBIDDEN_UI_ROLE_NAMES = setOf("primary", "danger", "error")
        val AI_TOKENS = setOf(Color(0xFF7C3AED), Color(0xFFA78BFA))
        val THEMES = listOf("light" to LightChalkmateColors, "dark" to DarkChalkmateColors)
        val ROUNDING_MODES = listOf("float" to false, "8-bit" to true)
    }
}
