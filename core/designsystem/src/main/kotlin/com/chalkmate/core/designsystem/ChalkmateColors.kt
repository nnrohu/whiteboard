package com.chalkmate.core.designsystem

import androidx.compose.runtime.Immutable
import androidx.compose.ui.graphics.Color

private val DefaultLightLaser: Color = Color(0xFFDC2626)
private val DefaultLightLaserGlow: Color = DefaultLightLaser.copy(alpha = 0.35f)
private val DefaultLightLassoStroke: Color = Color(0xFF2563EB)
private val DefaultLightLassoFill: Color = DefaultLightLassoStroke.copy(alpha = 0.12f)
private val DefaultLightSelectionStroke: Color = Color(0xFF1D4ED8)
private val DefaultLightSelectionFill: Color = DefaultLightSelectionStroke.copy(alpha = 0.08f)
private val DefaultLightPresentHudSurface: Color = Color(0xF0FFFFFF)
private val DefaultLightPresentHudBorder: Color = Color(0xFF7B8494)
private val DefaultLightResizeHandleFill: Color = Color(0xFFFFFFFF)
private val DefaultLightResizeHandleStroke: Color = Color(0xFF1D4ED8)
private val DefaultLightImagePlaceholderSurface: Color = Color(0xFFE2E8F0)
private val DefaultLightImagePlaceholderBorder: Color = Color(0xFF475569)
private val DefaultLightImagePlaceholderIcon: Color = Color(0xFF334155)

private val DarkLaser: Color = Color(0xFFFF6B6B)
private val DarkLaserGlow: Color = DarkLaser.copy(alpha = 0.40f)
private val DarkLassoStroke: Color = Color(0xFF93C5FD)
private val DarkLassoFill: Color = DarkLassoStroke.copy(alpha = 0.16f)
private val DarkSelectionStroke: Color = Color(0xFF60A5FA)
private val DarkSelectionFill: Color = DarkSelectionStroke.copy(alpha = 0.12f)
private val DarkPresentHudSurface: Color = Color(0xF0151B26)
private val DarkPresentHudBorder: Color = Color(0xFF64748B)
private val DarkResizeHandleFill: Color = Color(0xFF1B2230)
private val DarkResizeHandleStroke: Color = Color(0xFF60A5FA)
private val DarkImagePlaceholderSurface: Color = Color(0xFF283244)
private val DarkImagePlaceholderBorder: Color = Color(0xFF94A3B8)
private val DarkImagePlaceholderIcon: Color = Color(0xFFCBD5E1)

/**
 * Board surface and chrome tokens outside Material's [ColorScheme].
 */
@Immutable
data class ChalkmateBoardColors(
    val page: Color,
    val surround: Color,
    val pageEdge: Color,
    val toolbarSurface: Color,
    val selectionIndicator: Color,
    val swatchOutline: Color,
    val patternLine: Color,
    val patternDot: Color,
    val laser: Color = DefaultLightLaser,
    val laserGlow: Color = DefaultLightLaserGlow,
    val lassoStroke: Color = DefaultLightLassoStroke,
    val lassoFill: Color = DefaultLightLassoFill,
    val selectionStroke: Color = DefaultLightSelectionStroke,
    val selectionFill: Color = DefaultLightSelectionFill,
    val presentHudSurface: Color = DefaultLightPresentHudSurface,
    val presentHudBorder: Color = DefaultLightPresentHudBorder,
    val resizeHandleFill: Color = DefaultLightResizeHandleFill,
    val resizeHandleStroke: Color = DefaultLightResizeHandleStroke,
    val imagePlaceholderSurface: Color = DefaultLightImagePlaceholderSurface,
    val imagePlaceholderBorder: Color = DefaultLightImagePlaceholderBorder,
    val imagePlaceholderIcon: Color = DefaultLightImagePlaceholderIcon,
)

/**
 * Theme-resolved placeholder colour tokens for the Chalkmate board (`S1-05`).
 *
 * Stroke tokens ([inkColors], [highlightColors]) are opaque (`alpha = 1f`) per ADR 0007 and are
 * independent of UI chrome tokens in [ChalkmateTheme]'s Material `ColorScheme`.
 */
@Immutable
data class ChalkmateColors(
    val isDark: Boolean,
    val board: ChalkmateBoardColors,
    val inkColors: Map<String, Color>,
    val highlightColors: Map<String, Color>,
) {
    /** Complete token-to-colour map for all Sprint 1 pen and highlighter tokens. */
    val strokeColors: Map<String, Color> = inkColors + highlightColors

    val inkDefault: Color get() = inkColors.getValue(ChalkmateStrokeTokens.INK_DEFAULT)
    val inkBlue: Color get() = inkColors.getValue(ChalkmateStrokeTokens.INK_BLUE)
    val inkRed: Color get() = inkColors.getValue(ChalkmateStrokeTokens.INK_RED)
    val inkGreen: Color get() = inkColors.getValue(ChalkmateStrokeTokens.INK_GREEN)
    val inkOrange: Color get() = inkColors.getValue(ChalkmateStrokeTokens.INK_ORANGE)

    val highlightYellow: Color get() = highlightColors.getValue(ChalkmateStrokeTokens.HIGHLIGHT_YELLOW)
    val highlightGreen: Color get() = highlightColors.getValue(ChalkmateStrokeTokens.HIGHLIGHT_GREEN)
    val highlightPink: Color get() = highlightColors.getValue(ChalkmateStrokeTokens.HIGHLIGHT_PINK)

    /**
     * Resolves any stroke [token] to its theme [Color], falling back without throwing to
     * [highlightYellow] for unknown `highlight.*` or [inkDefault] for unknown `ink.*` and others.
     */
    fun strokeColor(token: String): Color = strokeColors[ChalkmateStrokeTokens.resolveOrFallback(token)] ?: inkDefault

    /** Resolves a pen [token], falling back to [inkDefault] if unknown. */
    fun penColor(token: String): Color = inkColors[token] ?: inkDefault

    /** Resolves a highlighter [token], falling back to [highlightYellow] if unknown. */
    fun highlighterColor(token: String): Color = highlightColors[token] ?: highlightYellow
}

/** Light-theme placeholder board and stroke tokens (`BlendMode.Modulate` highlighters). */
val LightChalkmateColors: ChalkmateColors = ChalkmateColors(
    isDark = false,
    board = ChalkmateBoardColors(
        page = Color(0xFFFFFFFF),
        surround = Color(0xFFF3F5F9),
        pageEdge = Color(0xFF7B8494),
        toolbarSurface = Color(0xFFFFFFFF),
        selectionIndicator = Color(0xFF111827),
        swatchOutline = Color(0xFF7C8594),
        patternLine = Color(0xFFD5DCE6),
        patternDot = Color(0xFFBAC4D4),
        laser = DefaultLightLaser,
        laserGlow = DefaultLightLaserGlow,
        lassoStroke = DefaultLightLassoStroke,
        lassoFill = DefaultLightLassoFill,
        selectionStroke = DefaultLightSelectionStroke,
        selectionFill = DefaultLightSelectionFill,
        presentHudSurface = DefaultLightPresentHudSurface,
        presentHudBorder = DefaultLightPresentHudBorder,
        resizeHandleFill = DefaultLightResizeHandleFill,
        resizeHandleStroke = DefaultLightResizeHandleStroke,
        imagePlaceholderSurface = DefaultLightImagePlaceholderSurface,
        imagePlaceholderBorder = DefaultLightImagePlaceholderBorder,
        imagePlaceholderIcon = DefaultLightImagePlaceholderIcon,
    ),
    inkColors = mapOf(
        ChalkmateStrokeTokens.INK_DEFAULT to Color(0xFF111827),
        ChalkmateStrokeTokens.INK_BLUE to Color(0xFF1D4ED8),
        ChalkmateStrokeTokens.INK_RED to Color(0xFFB91C1C),
        ChalkmateStrokeTokens.INK_GREEN to Color(0xFF15803D),
        ChalkmateStrokeTokens.INK_ORANGE to Color(0xFFC2570C),
    ),
    highlightColors = mapOf(
        ChalkmateStrokeTokens.HIGHLIGHT_YELLOW to Color(0xFFFEF08A),
        ChalkmateStrokeTokens.HIGHLIGHT_GREEN to Color(0xFFBBF7D0),
        ChalkmateStrokeTokens.HIGHLIGHT_PINK to Color(0xFFFBCFE8),
    ),
)

/** Dark-theme placeholder board and stroke tokens (`BlendMode.Screen` highlighters). */
val DarkChalkmateColors: ChalkmateColors = ChalkmateColors(
    isDark = true,
    board = ChalkmateBoardColors(
        page = Color(0xFF1B2230),
        surround = Color(0xFF0B0F17),
        pageEdge = Color(0xFF64748B),
        toolbarSurface = Color(0xFF151B26),
        selectionIndicator = Color(0xFFF1F5F9),
        swatchOutline = Color(0xFF64748B),
        patternLine = Color(0xFF2D3748),
        patternDot = Color(0xFF3E4B61),
        laser = DarkLaser,
        laserGlow = DarkLaserGlow,
        lassoStroke = DarkLassoStroke,
        lassoFill = DarkLassoFill,
        selectionStroke = DarkSelectionStroke,
        selectionFill = DarkSelectionFill,
        presentHudSurface = DarkPresentHudSurface,
        presentHudBorder = DarkPresentHudBorder,
        resizeHandleFill = DarkResizeHandleFill,
        resizeHandleStroke = DarkResizeHandleStroke,
        imagePlaceholderSurface = DarkImagePlaceholderSurface,
        imagePlaceholderBorder = DarkImagePlaceholderBorder,
        imagePlaceholderIcon = DarkImagePlaceholderIcon,
    ),
    inkColors = mapOf(
        ChalkmateStrokeTokens.INK_DEFAULT to Color(0xFFF1F5F9),
        ChalkmateStrokeTokens.INK_BLUE to Color(0xFF60A5FA),
        ChalkmateStrokeTokens.INK_RED to Color(0xFFF87171),
        ChalkmateStrokeTokens.INK_GREEN to Color(0xFF4ADE80),
        ChalkmateStrokeTokens.INK_ORANGE to Color(0xFFFB923C),
    ),
    highlightColors = mapOf(
        ChalkmateStrokeTokens.HIGHLIGHT_YELLOW to Color(0xFF503B00),
        ChalkmateStrokeTokens.HIGHLIGHT_GREEN to Color(0xFF0E4E2E),
        ChalkmateStrokeTokens.HIGHLIGHT_PINK to Color(0xFF6A1E44),
    ),
)
