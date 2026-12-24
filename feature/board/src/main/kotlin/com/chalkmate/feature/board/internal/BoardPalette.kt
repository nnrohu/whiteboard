package com.chalkmate.feature.board.internal

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.sizeIn
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.res.dimensionResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntRect
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.window.Popup
import androidx.compose.ui.window.PopupPositionProvider
import androidx.compose.ui.window.PopupProperties
import com.chalkmate.core.designsystem.ChalkmateDimensions
import com.chalkmate.core.designsystem.ChalkmateTheme
import com.chalkmate.core.model.ColorToken
import com.chalkmate.core.model.HighlighterWidthPreset
import com.chalkmate.core.model.PenWidthPreset
import com.chalkmate.feature.board.R
import com.chalkmate.feature.board.api.BoardUiState

private const val POPUP_ANCHOR_GAP_PX = 16
private const val POPUP_EDGE_MARGIN_PX = 16
private const val HALF_DIVISOR = 2f

@Suppress("LongParameterList")
@Composable
internal fun PaletteSection(
    uiState: BoardUiState,
    placement: ToolbarPlacement,
    inlinePalette: Boolean,
    isPopupOpen: Boolean,
    onTogglePopup: () -> Unit,
    onDismissPopup: () -> Unit,
    onSelectColor: (ColorToken) -> Unit,
    onSelectPenWidthPreset: (PenWidthPreset) -> Unit = {},
    onSelectHighlighterWidthPreset: (HighlighterWidthPreset) -> Unit = {},
) {
    if (inlinePalette) {
        PaletteSwatchGroup(
            paletteColors = uiState.paletteColors,
            selectedColor = uiState.selectedColor,
            isVertical = placement == ToolbarPlacement.START_COLUMN,
            onSelectColor = onSelectColor,
        )
        StrokeWidthMenuButton(uiState, onSelectPenWidthPreset, onSelectHighlighterWidthPreset)
    } else {
        OverflowPaletteControl(
            uiState = uiState,
            placement = placement,
            isPopupOpen = isPopupOpen,
            onTogglePopup = onTogglePopup,
            onDismissPopup = onDismissPopup,
            onSelectColor = onSelectColor,
            onSelectPenWidthPreset = onSelectPenWidthPreset,
            onSelectHighlighterWidthPreset = onSelectHighlighterWidthPreset,
        )
    }
}

@Composable
private fun PaletteSwatchGroup(
    paletteColors: List<ColorToken>,
    selectedColor: ColorToken,
    isVertical: Boolean,
    onSelectColor: (ColorToken) -> Unit,
) {
    val itemSpacing = ChalkmateDimensions.BarItemSpacing
    val groupModifier = Modifier.selectableGroup()
    val swatches: @Composable () -> Unit = {
        paletteColors.forEach { token ->
            ColorSwatchButton(
                token = token,
                selected = token == selectedColor,
                onClick = { onSelectColor(token) },
            )
        }
    }

    if (isVertical) {
        Column(
            modifier = groupModifier,
            verticalArrangement = Arrangement.spacedBy(itemSpacing),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            swatches()
        }
    } else {
        Row(
            modifier = groupModifier,
            horizontalArrangement = Arrangement.spacedBy(itemSpacing),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            swatches()
        }
    }
}

@Composable
private fun ColorSwatchButton(token: ColorToken, selected: Boolean, onClick: () -> Unit) {
    val colors = ChalkmateTheme.colors
    val targetMin = ChalkmateDimensions.TouchTargetMin
    val colorName = stringResource(BoardLayoutSpec.colorNameResId(token.value, colors.isDark))
    val swatchFill = colors.strokeColor(token.value)

    Box(
        modifier = Modifier
            .sizeIn(minWidth = targetMin, minHeight = targetMin)
            .clip(CircleShape)
            .selectable(
                selected = selected,
                role = Role.RadioButton,
                onClick = onClick,
            )
            .semantics { contentDescription = colorName },
        contentAlignment = Alignment.Center,
    ) {
        SwatchCircleVisual(
            fillColor = swatchFill,
            outlineColor = colors.board.swatchOutline,
            outerRingColor = if (selected) colors.board.selectionIndicator else null,
            outerRingStrokeWidth = dimensionResource(R.dimen.board_swatch_ring_stroke),
        )
    }
}

@Suppress("LongParameterList")
@Composable
private fun OverflowPaletteControl(
    uiState: BoardUiState,
    placement: ToolbarPlacement,
    isPopupOpen: Boolean,
    onTogglePopup: () -> Unit,
    onDismissPopup: () -> Unit,
    onSelectColor: (ColorToken) -> Unit,
    onSelectPenWidthPreset: (PenWidthPreset) -> Unit,
    onSelectHighlighterWidthPreset: (HighlighterWidthPreset) -> Unit,
) {
    val colors = ChalkmateTheme.colors
    val targetMin = ChalkmateDimensions.TouchTargetMin
    val colorName = stringResource(BoardLayoutSpec.colorNameResId(uiState.selectedColor.value, colors.isDark))
    val buttonDescription = stringResource(R.string.board_palette_button_description, colorName)
    val fillColor = colors.strokeColor(uiState.selectedColor.value)
    val ringColor = if (isPopupOpen) colors.board.selectionIndicator else colors.board.swatchOutline
    val ringStroke = if (isPopupOpen) {
        dimensionResource(R.dimen.board_swatch_ring_stroke)
    } else {
        dimensionResource(R.dimen.board_swatch_overflow_ring_stroke)
    }

    Box(contentAlignment = Alignment.Center) {
        Box(
            modifier = Modifier
                .sizeIn(minWidth = targetMin, minHeight = targetMin)
                .clip(CircleShape)
                .clickable(role = Role.Button, onClick = onTogglePopup)
                .semantics { contentDescription = buttonDescription },
            contentAlignment = Alignment.Center,
        ) {
            SwatchCircleVisual(
                fillColor = fillColor,
                outlineColor = colors.board.swatchOutline,
                outerRingColor = ringColor,
                outerRingStrokeWidth = ringStroke,
            )
        }

        if (isPopupOpen) {
            PalettePopupWindow(
                uiState = uiState,
                placement = placement,
                onDismissPopup = onDismissPopup,
                onSelectColor = { token ->
                    onSelectColor(token)
                    onDismissPopup()
                },
                onSelectPenWidthPreset = onSelectPenWidthPreset,
                onSelectHighlighterWidthPreset = onSelectHighlighterWidthPreset,
            )
        }
    }
}

@Suppress("LongParameterList")
@Composable
private fun PalettePopupWindow(
    uiState: BoardUiState,
    placement: ToolbarPlacement,
    onDismissPopup: () -> Unit,
    onSelectColor: (ColorToken) -> Unit,
    onSelectPenWidthPreset: (PenWidthPreset) -> Unit,
    onSelectHighlighterWidthPreset: (HighlighterWidthPreset) -> Unit,
) {
    val colors = ChalkmateTheme.colors
    val cornerRadius = ChalkmateDimensions.PopupCornerRadius
    val elevation = dimensionResource(R.dimen.board_popup_elevation)
    val barPadding = ChalkmateDimensions.BarPadding
    val edgeStroke = dimensionResource(R.dimen.board_page_edge_stroke)
    val positionProvider = remember(placement) { ToolbarPalettePopupPositionProvider(placement) }

    Popup(
        popupPositionProvider = positionProvider,
        onDismissRequest = onDismissPopup,
        properties = PopupProperties(focusable = true),
    ) {
        Surface(
            color = colors.board.toolbarSurface,
            shape = RoundedCornerShape(cornerRadius),
            shadowElevation = elevation,
            border = BorderStroke(edgeStroke, MaterialTheme.colorScheme.outlineVariant),
        ) {
            Column(
                modifier = Modifier
                    .width(IntrinsicSize.Max)
                    .padding(barPadding),
                verticalArrangement = Arrangement.spacedBy(barPadding),
            ) {
                PaletteSwatchGroup(
                    paletteColors = uiState.paletteColors,
                    selectedColor = uiState.selectedColor,
                    isVertical = false,
                    onSelectColor = onSelectColor,
                )
                HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                StrokeWidthPresetRow(uiState, onSelectPenWidthPreset, onSelectHighlighterWidthPreset)
            }
        }
    }
}

@Composable
private fun SwatchCircleVisual(
    fillColor: Color,
    outlineColor: Color,
    outerRingColor: Color?,
    outerRingStrokeWidth: Dp,
) {
    val ringDiameter = dimensionResource(R.dimen.board_swatch_ring_diameter)
    val fillDiameter = dimensionResource(R.dimen.board_swatch_fill_diameter)
    val outlineStroke = dimensionResource(R.dimen.board_swatch_outline_stroke)

    Canvas(modifier = Modifier.size(ringDiameter)) {
        val fillRadius = fillDiameter.toPx() / HALF_DIVISOR
        drawCircle(color = fillColor, radius = fillRadius)

        val outlinePx = outlineStroke.toPx()
        drawCircle(
            color = outlineColor,
            radius = fillRadius - outlinePx / HALF_DIVISOR,
            style = Stroke(width = outlinePx),
        )

        if (outerRingColor != null) {
            val ringPx = outerRingStrokeWidth.toPx()
            drawCircle(
                color = outerRingColor,
                radius = size.minDimension / HALF_DIVISOR - ringPx / HALF_DIVISOR,
                style = Stroke(width = ringPx),
            )
        }
    }
}

private class ToolbarPalettePopupPositionProvider(private val placement: ToolbarPlacement) : PopupPositionProvider {
    override fun calculatePosition(
        anchorBounds: IntRect,
        windowSize: IntSize,
        layoutDirection: LayoutDirection,
        popupContentSize: IntSize,
    ): IntOffset {
        val maxX = (windowSize.width - popupContentSize.width - POPUP_EDGE_MARGIN_PX)
            .coerceAtLeast(POPUP_EDGE_MARGIN_PX)
        val maxY = (windowSize.height - popupContentSize.height - POPUP_EDGE_MARGIN_PX)
            .coerceAtLeast(POPUP_EDGE_MARGIN_PX)

        return if (placement == ToolbarPlacement.BOTTOM_BAR) {
            val centeredX = anchorBounds.left + (anchorBounds.width - popupContentSize.width) / 2
            val aboveY = anchorBounds.top - popupContentSize.height - POPUP_ANCHOR_GAP_PX
            IntOffset(
                x = centeredX.coerceIn(POPUP_EDGE_MARGIN_PX, maxX),
                y = aboveY.coerceIn(POPUP_EDGE_MARGIN_PX, maxY),
            )
        } else {
            val besideX = if (layoutDirection == LayoutDirection.Ltr) {
                anchorBounds.right + POPUP_ANCHOR_GAP_PX
            } else {
                anchorBounds.left - popupContentSize.width - POPUP_ANCHOR_GAP_PX
            }
            val centeredY = anchorBounds.top + (anchorBounds.height - popupContentSize.height) / 2
            IntOffset(
                x = besideX.coerceIn(POPUP_EDGE_MARGIN_PX, maxX),
                y = centeredY.coerceIn(POPUP_EDGE_MARGIN_PX, maxY),
            )
        }
    }
}
