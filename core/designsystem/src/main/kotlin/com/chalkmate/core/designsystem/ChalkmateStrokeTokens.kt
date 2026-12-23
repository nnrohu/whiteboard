package com.chalkmate.core.designsystem

/**
 * Canonical `colorToken` names stored in `CanvasOp` payloads for Sprint 1 pen and highlighter
 * brushes. Every token name conforms to `contracts/canvas-ops.schema.json`'s `colorToken` pattern.
 */
object ChalkmateStrokeTokens {
    const val INK_DEFAULT: String = "ink.default"
    const val INK_BLUE: String = "ink.blue"
    const val INK_RED: String = "ink.red"
    const val INK_GREEN: String = "ink.green"
    const val INK_ORANGE: String = "ink.orange"

    const val HIGHLIGHT_YELLOW: String = "highlight.yellow"
    const val HIGHLIGHT_GREEN: String = "highlight.green"
    const val HIGHLIGHT_PINK: String = "highlight.pink"

    const val PEN_WIDTH_FINE: Double = 2.5
    const val PEN_WIDTH_MEDIUM: Double = 4.5
    const val PEN_WIDTH_BOLD: Double = 9.0

    const val HIGHLIGHTER_WIDTH_NARROW: Double = 16.0
    const val HIGHLIGHTER_WIDTH_MEDIUM: Double = 28.0
    const val HIGHLIGHTER_WIDTH_WIDE: Double = 44.0

    private const val INK_PREFIX: String = "ink."
    private const val HIGHLIGHT_PREFIX: String = "highlight."

    /** Ordered pen palette tokens for the board toolbar. */
    val penTokens: List<String> = listOf(
        INK_DEFAULT,
        INK_BLUE,
        INK_RED,
        INK_GREEN,
        INK_ORANGE,
    )

    /** Ordered highlighter palette tokens for the board toolbar. */
    val highlighterTokens: List<String> = listOf(
        HIGHLIGHT_YELLOW,
        HIGHLIGHT_GREEN,
        HIGHLIGHT_PINK,
    )

    /** All supported stroke tokens in toolbar display order. */
    val allTokens: List<String> = penTokens + highlighterTokens

    /** Ordered pen width presets in 1600 x 900 page units (Fine, Medium, Bold). */
    val penWidths: List<Double> = listOf(PEN_WIDTH_FINE, PEN_WIDTH_MEDIUM, PEN_WIDTH_BOLD)

    /** Ordered highlighter width presets in 1600 x 900 page units (Narrow, Medium, Wide). */
    val highlighterWidths: List<Double> = listOf(
        HIGHLIGHTER_WIDTH_NARROW,
        HIGHLIGHTER_WIDTH_MEDIUM,
        HIGHLIGHTER_WIDTH_WIDE,
    )

    /**
     * Maps any known or unknown token string to a valid canonical token without throwing. Unknown
     * `highlight.*` tokens fall back to [HIGHLIGHT_YELLOW]; unknown `ink.*` and all other unknown
     * strings fall back to [INK_DEFAULT].
     */
    fun resolveOrFallback(token: String): String = when {
        token in allTokens -> token
        token.startsWith(HIGHLIGHT_PREFIX) -> HIGHLIGHT_YELLOW
        token.startsWith(INK_PREFIX) -> INK_DEFAULT
        else -> INK_DEFAULT
    }
}
