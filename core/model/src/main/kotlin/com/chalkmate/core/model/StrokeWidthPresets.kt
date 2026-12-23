package com.chalkmate.core.model

private const val PEN_WIDTH_FINE_PU = 2.5
private const val PEN_WIDTH_MEDIUM_PU = 4.5
private const val PEN_WIDTH_BOLD_PU = 9.0
private const val HIGHLIGHTER_WIDTH_NARROW_PU = 16.0
private const val HIGHLIGHTER_WIDTH_MEDIUM_PU = 28.0
private const val HIGHLIGHTER_WIDTH_WIDE_PU = 44.0

/** User-selectable pen width presets in 1600 x 900 page units (`PP3`). */
enum class PenWidthPreset(val widthPageUnits: Double) {
    FINE(PEN_WIDTH_FINE_PU),
    MEDIUM(PEN_WIDTH_MEDIUM_PU),
    BOLD(PEN_WIDTH_BOLD_PU),
}

/** User-selectable highlighter width presets in 1600 x 900 page units (`PP3`). */
enum class HighlighterWidthPreset(val widthPageUnits: Double) {
    NARROW(HIGHLIGHTER_WIDTH_NARROW_PU),
    MEDIUM(HIGHLIGHTER_WIDTH_MEDIUM_PU),
    WIDE(HIGHLIGHTER_WIDTH_WIDE_PU),
}
