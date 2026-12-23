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
    fun `laser, lasso, and selection tokens meet non-text contrast and translucency rules`() {
        THEMES.forEach { (themeName, colors) ->
            val board = colors.board
            listOf(
                "laser" to board.laser,
                "lassoStroke" to board.lassoStroke,
                "selectionStroke" to board.selectionStroke,
            ).forEach { (name, tokenColor) ->
                assertEquals(OPAQUE_ALPHA, tokenColor.alpha, "$themeName $name must be opaque")
                assertTrue(tokenColor !in AI_TOKENS, "$themeName $name must not use AI colour")
                val contrast = contrastRatio(tokenColor, board.page)
                assertTrue(contrast >= MIN_CONTRAST, "$themeName $name vs page contrast $contrast < $MIN_CONTRAST")
            }

            listOf(
                "laserGlow" to board.laserGlow,
                "lassoFill" to board.lassoFill,
                "selectionFill" to board.selectionFill,
            ).forEach { (name, tokenColor) ->
                assertTrue(tokenColor.alpha > 0f && tokenColor.alpha < OPAQUE_ALPHA, "$themeName $name translucent")
            }
        }

        assertNotEquals(LightChalkmateColors.board.laser, DarkChalkmateColors.board.laser)
        assertNotEquals(LightChalkmateColors.board.laserGlow, DarkChalkmateColors.board.laserGlow)
        assertNotEquals(LightChalkmateColors.board.lassoStroke, DarkChalkmateColors.board.lassoStroke)
        assertNotEquals(LightChalkmateColors.board.lassoFill, DarkChalkmateColors.board.lassoFill)
        assertNotEquals(LightChalkmateColors.board.selectionStroke, DarkChalkmateColors.board.selectionStroke)
        assertNotEquals(LightChalkmateColors.board.selectionFill, DarkChalkmateColors.board.selectionFill)
    }

    @Test
    fun `present HUD tokens meet contrast rules and board defaults match light palette`() {
        listOf(
            "light" to (LightChalkmateColors to LightChalkmateColorScheme.onSurface),
            "dark" to (DarkChalkmateColors to DarkChalkmateColorScheme.onSurface),
        ).forEach { (themeName, entry) ->
            val colors = entry.first
            val onSurface = entry.second
            val board = colors.board

            assertEquals(OPAQUE_ALPHA, board.presentHudBorder.alpha, "$themeName presentHudBorder must be opaque")
            assertNotEquals(board.presentHudSurface, board.presentHudBorder, "$themeName HUD border must differ")
            assertNotEquals(board.page, board.presentHudBorder, "$themeName HUD border must differ from page")

            val opaqueHud = compositeAlphaOver(board.presentHudSurface, board.page)
            val borderContrast = contrastRatio(board.presentHudBorder, opaqueHud)
            assertTrue(
                borderContrast >= MIN_CONTRAST,
                "$themeName presentHudBorder vs HUD surface contrast $borderContrast < $MIN_CONTRAST",
            )

            listOf(
                "page" to board.page,
                "surround" to board.surround,
                "inkDefault" to colors.inkDefault,
            ).forEach { (bgName, bg) ->
                val compositedHud = compositeAlphaOver(board.presentHudSurface, bg)
                val hudContrast = contrastRatio(onSurface, compositedHud)
                assertTrue(
                    hudContrast >= MIN_TEXT_CONTRAST,
                    "$themeName onSurface vs presentHudSurface over $bgName $hudContrast < $MIN_TEXT_CONTRAST",
                )
            }
        }

        val defaultBoard = ChalkmateBoardColors(
            page = LightChalkmateColors.board.page,
            surround = LightChalkmateColors.board.surround,
            pageEdge = LightChalkmateColors.board.pageEdge,
            toolbarSurface = LightChalkmateColors.board.toolbarSurface,
            selectionIndicator = LightChalkmateColors.board.selectionIndicator,
            swatchOutline = LightChalkmateColors.board.swatchOutline,
            patternLine = LightChalkmateColors.board.patternLine,
            patternDot = LightChalkmateColors.board.patternDot,
        )
        assertEquals(LightChalkmateColors.board, defaultBoard)
        assertNotEquals(LightChalkmateColors.board.presentHudSurface, DarkChalkmateColors.board.presentHudSurface)
        assertNotEquals(LightChalkmateColors.board.presentHudBorder, DarkChalkmateColors.board.presentHudBorder)
    }

    @Test
    fun `resize handle tokens meet non-text contrast rules in both themes`() {
        THEMES.forEach { (themeName, colors) ->
            val board = colors.board
            assertEquals(OPAQUE_ALPHA, board.resizeHandleFill.alpha, "$themeName resizeHandleFill must be opaque")
            assertEquals(OPAQUE_ALPHA, board.resizeHandleStroke.alpha, "$themeName resizeHandleStroke must be opaque")
            assertTrue(board.resizeHandleStroke !in AI_TOKENS, "$themeName resizeHandleStroke must not use AI colour")

            val strokeVsPage = contrastRatio(board.resizeHandleStroke, board.page)
            assertTrue(strokeVsPage >= MIN_CONTRAST, "$themeName handle stroke vs page $strokeVsPage < $MIN_CONTRAST")
            val strokeVsFill = contrastRatio(board.resizeHandleStroke, board.resizeHandleFill)
            assertTrue(strokeVsFill >= MIN_CONTRAST, "$themeName handle stroke vs fill $strokeVsFill < $MIN_CONTRAST")
        }

        assertNotEquals(LightChalkmateColors.board.resizeHandleFill, DarkChalkmateColors.board.resizeHandleFill)
        assertNotEquals(LightChalkmateColors.board.resizeHandleStroke, DarkChalkmateColors.board.resizeHandleStroke)
    }

    @Test
    fun `image placeholder tokens meet non-text contrast rules in both themes`() {
        THEMES.forEach { (themeName, colors) ->
            val board = colors.board
            listOf(
                "imagePlaceholderSurface" to board.imagePlaceholderSurface,
                "imagePlaceholderBorder" to board.imagePlaceholderBorder,
                "imagePlaceholderIcon" to board.imagePlaceholderIcon,
            ).forEach { (name, tokenColor) ->
                assertEquals(OPAQUE_ALPHA, tokenColor.alpha, "$themeName $name must be opaque")
            }

            assertNotEquals(
                board.page,
                board.imagePlaceholderSurface,
                "$themeName imagePlaceholderSurface must differ from page",
            )
            val borderVsPage = contrastRatio(board.imagePlaceholderBorder, board.page)
            assertTrue(
                borderVsPage >= MIN_CONTRAST,
                "$themeName placeholder border vs page $borderVsPage < $MIN_CONTRAST",
            )
            val borderVsSurface = contrastRatio(board.imagePlaceholderBorder, board.imagePlaceholderSurface)
            assertTrue(
                borderVsSurface >= MIN_CONTRAST,
                "$themeName placeholder border vs surface $borderVsSurface < $MIN_CONTRAST",
            )
            val iconVsSurface = contrastRatio(board.imagePlaceholderIcon, board.imagePlaceholderSurface)
            assertTrue(
                iconVsSurface >= MIN_CONTRAST,
                "$themeName placeholder icon vs surface $iconVsSurface < $MIN_CONTRAST",
            )
        }

        assertNotEquals(
            LightChalkmateColors.board.imagePlaceholderSurface,
            DarkChalkmateColors.board.imagePlaceholderSurface,
        )
        assertNotEquals(
            LightChalkmateColors.board.imagePlaceholderBorder,
            DarkChalkmateColors.board.imagePlaceholderBorder,
        )
        assertNotEquals(
            LightChalkmateColors.board.imagePlaceholderIcon,
            DarkChalkmateColors.board.imagePlaceholderIcon,
        )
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

    private fun compositeAlphaOver(foreground: Color, background: Color): Color {
        val alpha = foreground.alpha
        val inv = OPAQUE_ALPHA - alpha
        return Color(
            red = foreground.red * alpha + background.red * inv,
            green = foreground.green * alpha + background.green * inv,
            blue = foreground.blue * alpha + background.blue * inv,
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
        const val MIN_TEXT_CONTRAST = 4.5f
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
