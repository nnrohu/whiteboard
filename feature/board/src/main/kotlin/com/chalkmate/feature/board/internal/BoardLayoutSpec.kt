package com.chalkmate.feature.board.internal

import androidx.annotation.StringRes
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.chalkmate.core.designsystem.ChalkmateColors
import com.chalkmate.core.designsystem.ChalkmateStrokeTokens
import com.chalkmate.feature.board.R

internal enum class ToolbarPlacement {
    START_COLUMN,
    BOTTOM_BAR,
}

internal enum class PageBarPlacement {
    TOP_BAR,
    BELOW_PAGE,
    END_COLUMN,
}

internal data class BoardLayoutConfiguration(
    val toolbarPlacement: ToolbarPlacement,
    val pageBarPlacement: PageBarPlacement,
    val inlinePalette: Boolean,
    val compactInsertMenu: Boolean = false,
    val compactArrangeMenu: Boolean = false,
)

internal object BoardLayoutSpec {
    val CompactWidthBreakpoint: Dp = 600.dp
    val CompactHeightBreakpoint: Dp = 480.dp

    private const val RAIL_NON_PALETTE_CONTROL_COUNT = 11
    private const val RAIL_DIVIDER_SLOT_COUNT = 5
    private const val BOTTOM_NON_PALETTE_CONTROL_COUNT = 7
    private const val BOTTOM_DIVIDER_SLOT_COUNT = 3
    private const val HORIZONTAL_OR_VERTICAL_BAR_PADDING = 16
    private const val ITEM_SPACING = 4
    private const val DIVIDER_SLOT_DP = 13
    private const val TOP_BAR_ESTIMATED_HEIGHT_DP = 64
    private const val TOUCH_TARGET_DP = 48

    val MinRequiredInlineToolbarLength: Dp = requiredInlineLength(
        nonPaletteControlCount = RAIL_NON_PALETTE_CONTROL_COUNT,
        dividerSlotCount = RAIL_DIVIDER_SLOT_COUNT,
    )

    private fun requiredInlineLength(nonPaletteControlCount: Int, dividerSlotCount: Int): Dp {
        val swatchCount = ChalkmateStrokeTokens.penTokens.size
        val totalControls = nonPaletteControlCount + swatchCount
        val controlsDp = totalControls * TOUCH_TARGET_DP
        val spacingDp = (totalControls - 1) * ITEM_SPACING
        val dividersDp = dividerSlotCount * DIVIDER_SLOT_DP
        return (controlsDp + spacingDp + dividersDp + HORIZONTAL_OR_VERTICAL_BAR_PADDING).dp
    }

    fun resolveToolbarPlacement(maxWidth: Dp, maxHeight: Dp): ToolbarPlacement =
        if (maxWidth > maxHeight) ToolbarPlacement.START_COLUMN else ToolbarPlacement.BOTTOM_BAR

    fun resolvePageBarPlacement(maxWidth: Dp, maxHeight: Dp): PageBarPlacement = when {
        maxHeight < CompactHeightBreakpoint -> PageBarPlacement.END_COLUMN
        maxWidth < CompactWidthBreakpoint -> PageBarPlacement.BELOW_PAGE
        else -> PageBarPlacement.TOP_BAR
    }

    /**
     * Decides inline vs popup palette strictly per layout (using the 5-colour pen count), never
     * per active tool, so switching between Pen and Highlighter never alters toolbar layout.
     */
    fun canFitInlinePalette(
        maxWidth: Dp,
        maxHeight: Dp,
        toolbarPlacement: ToolbarPlacement,
        pageBarPlacement: PageBarPlacement,
        horizontalSafeInsets: Dp,
        verticalSafeInsets: Dp,
    ): Boolean {
        val (availableLength, requiredLength) = when (toolbarPlacement) {
            ToolbarPlacement.START_COLUMN -> {
                val topBarAllowance = if (pageBarPlacement == PageBarPlacement.TOP_BAR) {
                    TOP_BAR_ESTIMATED_HEIGHT_DP.dp
                } else {
                    0.dp
                }
                (maxHeight - verticalSafeInsets - topBarAllowance) to MinRequiredInlineToolbarLength
            }

            ToolbarPlacement.BOTTOM_BAR -> {
                (maxWidth - horizontalSafeInsets) to requiredInlineLength(
                    nonPaletteControlCount = BOTTOM_NON_PALETTE_CONTROL_COUNT,
                    dividerSlotCount = BOTTOM_DIVIDER_SLOT_COUNT,
                )
            }
        }
        return availableLength >= requiredLength
    }

    fun resolveLayoutConfiguration(
        maxWidth: Dp,
        maxHeight: Dp,
        horizontalSafeInsets: Dp,
        verticalSafeInsets: Dp,
    ): BoardLayoutConfiguration {
        val toolbarPlacement = resolveToolbarPlacement(maxWidth, maxHeight)
        val pageBarPlacement = resolvePageBarPlacement(maxWidth, maxHeight)
        val inlinePalette = canFitInlinePalette(
            maxWidth = maxWidth,
            maxHeight = maxHeight,
            toolbarPlacement = toolbarPlacement,
            pageBarPlacement = pageBarPlacement,
            horizontalSafeInsets = horizontalSafeInsets,
            verticalSafeInsets = verticalSafeInsets,
        )
        return BoardLayoutConfiguration(
            toolbarPlacement = toolbarPlacement,
            pageBarPlacement = pageBarPlacement,
            inlinePalette = inlinePalette,
            compactInsertMenu = maxWidth < CompactWidthBreakpoint,
            compactArrangeMenu = maxWidth < CompactWidthBreakpoint,
        )
    }

    @StringRes
    fun colorNameResId(token: String, isDarkTheme: Boolean): Int =
        when (ChalkmateStrokeTokens.resolveOrFallback(token)) {
            ChalkmateStrokeTokens.INK_DEFAULT ->
                if (isDarkTheme) R.string.board_color_ink_default_dark else R.string.board_color_ink_default_light

            ChalkmateStrokeTokens.INK_BLUE -> R.string.board_color_ink_blue

            ChalkmateStrokeTokens.INK_RED -> R.string.board_color_ink_red

            ChalkmateStrokeTokens.INK_GREEN -> R.string.board_color_ink_green

            ChalkmateStrokeTokens.INK_ORANGE -> R.string.board_color_ink_orange

            ChalkmateStrokeTokens.HIGHLIGHT_YELLOW -> R.string.board_color_highlight_yellow

            ChalkmateStrokeTokens.HIGHLIGHT_GREEN -> R.string.board_color_highlight_green

            ChalkmateStrokeTokens.HIGHLIGHT_PINK -> R.string.board_color_highlight_pink

            else -> R.string.board_color_fallback
        }

    fun resolveSurfaceStrokeColors(colors: ChalkmateColors): Map<String, Color> = colors.strokeColors
}
