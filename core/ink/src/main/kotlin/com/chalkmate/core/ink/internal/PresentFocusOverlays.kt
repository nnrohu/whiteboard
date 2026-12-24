package com.chalkmate.core.ink.internal

import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathFillType
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import com.chalkmate.core.model.Page

internal const val DEFAULT_SPOTLIGHT_RADIUS_UNITS: Float = 180f
internal const val DEFAULT_CURTAIN_FRACTION: Float = 0.5f
private const val MIN_MARKUP_MOVE_UNITS: Float = 1.5f
private const val SPOTLIGHT_DIM_ALPHA: Float = 0.72f
private const val SPOTLIGHT_RING_ALPHA: Float = 0.85f
private const val SPOTLIGHT_RING_STROKE_PX: Float = 3f
private const val CURTAIN_HANDLE_HEIGHT_PX: Float = 6f
private const val CURTAIN_HANDLE_WIDTH_FRACTION: Float = 0.16f
private const val CURTAIN_HANDLE_ALPHA: Float = 0.75f
private const val CURTAIN_EDGE_ALPHA: Float = 0.9f
private const val CURTAIN_EDGE_STROKE_PX: Float = 2f
private const val CURTAIN_FILL_ALPHA: Float = 0.94f
private const val MARKUP_STROKE_WIDTH_PAGE_UNITS: Float = 6f
private const val DOT_SEGMENT_EPSILON_PX: Float = 0.01f
private val CURTAIN_BASE_COLOR: Color = Color(0xFF111827)

/** Priority-ordered gesture mode for [com.chalkmate.core.ink.api.InkPresentSurface] (`PT2`). */
internal enum class PresentDragMode {
    NONE,
    LASER,
    SPOTLIGHT,
    CURTAIN,
    QUICK_MARKUP,
}

internal fun resolvePresentDragMode(
    quickMarkupEnabled: Boolean,
    curtainEnabled: Boolean,
    spotlightEnabled: Boolean,
    laserEnabled: Boolean,
): PresentDragMode = when {
    quickMarkupEnabled -> PresentDragMode.QUICK_MARKUP
    curtainEnabled -> PresentDragMode.CURTAIN
    spotlightEnabled -> PresentDragMode.SPOTLIGHT
    laserEnabled -> PresentDragMode.LASER
    else -> PresentDragMode.NONE
}

/** Immutable page-space polyline sample for ephemeral Present quick markup (`PT2`, `S11-04`). */
internal data class QuickMarkupPoint(val x: Float, val y: Float, val isStrokeStart: Boolean)

/** Pure math helpers clamping and appending ephemeral Present focus overlay state (`PT2`). */
internal object PresentFocusMath {
    fun defaultSpotlightCenter(): Offset = Offset(Page.WIDTH.toFloat() / 2f, Page.HEIGHT.toFloat() / 2f)

    fun defaultCurtainBottomY(): Float = Page.HEIGHT.toFloat() * DEFAULT_CURTAIN_FRACTION

    fun clampSpotlightCenter(pageX: Float, pageY: Float): Offset = Offset(
        x = pageX.coerceIn(0f, Page.WIDTH.toFloat()),
        y = pageY.coerceIn(0f, Page.HEIGHT.toFloat()),
    )

    fun clampCurtainBottomY(pageY: Float): Float = pageY.coerceIn(0f, Page.HEIGHT.toFloat())

    fun appendMarkupPoint(
        points: List<QuickMarkupPoint>,
        pageX: Float,
        pageY: Float,
        isStrokeStart: Boolean,
    ): List<QuickMarkupPoint> {
        val clampedX = pageX.coerceIn(0f, Page.WIDTH.toFloat())
        val clampedY = pageY.coerceIn(0f, Page.HEIGHT.toFloat())
        val last = points.lastOrNull()
        val tooClose = !isStrokeStart && last != null &&
            kotlin.math.hypot((clampedX - last.x).toDouble(), (clampedY - last.y).toDouble()) < MIN_MARKUP_MOVE_UNITS
        return if (tooClose) {
            points
        } else {
            points + QuickMarkupPoint(clampedX, clampedY, isStrokeStart)
        }
    }
}

/** Local Compose state container for ephemeral Spotlight, Screen Curtain, and Quick Markup (`PT2`). */
internal class PresentFocusOverlayState {
    val spotlightCenter = mutableStateOf(PresentFocusMath.defaultSpotlightCenter())
    val curtainBottomPageY = mutableFloatStateOf(PresentFocusMath.defaultCurtainBottomY())
    val markupPoints = mutableStateOf<List<QuickMarkupPoint>>(emptyList())

    fun moveSpotlight(pageX: Float, pageY: Float) {
        spotlightCenter.value = PresentFocusMath.clampSpotlightCenter(pageX, pageY)
    }

    fun moveCurtain(pageY: Float) {
        curtainBottomPageY.floatValue = PresentFocusMath.clampCurtainBottomY(pageY)
    }

    fun addMarkupSample(pageX: Float, pageY: Float, isStrokeStart: Boolean) {
        markupPoints.value = PresentFocusMath.appendMarkupPoint(markupPoints.value, pageX, pageY, isStrokeStart)
    }

    fun clearMarkup() {
        markupPoints.value = emptyList()
    }
}

internal fun DrawScope.drawPresentFocusOverlays(
    state: PresentFocusOverlayState,
    spotlightEnabled: Boolean,
    spotlightRadiusPageUnits: Float,
    curtainEnabled: Boolean,
    quickMarkupColor: Color,
) {
    if (size.width <= 0f || size.height <= 0f) return
    val scaleX = size.width / Page.WIDTH.toFloat()
    val scaleY = size.height / Page.HEIGHT.toFloat()
    if (spotlightEnabled) {
        drawSpotlightOverlay(state.spotlightCenter.value, spotlightRadiusPageUnits, scaleX, scaleY)
    }
    if (state.markupPoints.value.isNotEmpty()) {
        drawQuickMarkup(state.markupPoints.value, quickMarkupColor, scaleX, scaleY)
    }
    if (curtainEnabled) {
        drawScreenCurtain(state.curtainBottomPageY.floatValue, scaleY)
    }
}

private fun DrawScope.drawSpotlightOverlay(centerPage: Offset, radiusPageUnits: Float, scaleX: Float, scaleY: Float) {
    val cx = centerPage.x * scaleX
    val cy = centerPage.y * scaleY
    val rx = radiusPageUnits.coerceAtLeast(1f) * scaleX
    val ry = radiusPageUnits.coerceAtLeast(1f) * scaleY
    val path = Path().apply {
        fillType = PathFillType.EvenOdd
        addRect(Rect(Offset.Zero, size))
        addOval(Rect(cx - rx, cy - ry, cx + rx, cy + ry))
    }
    drawPath(path = path, color = Color.Black.copy(alpha = SPOTLIGHT_DIM_ALPHA))
    drawOval(
        color = Color.White.copy(alpha = SPOTLIGHT_RING_ALPHA),
        topLeft = Offset(cx - rx, cy - ry),
        size = Size(rx * 2f, ry * 2f),
        style = Stroke(width = SPOTLIGHT_RING_STROKE_PX),
    )
}

private fun DrawScope.drawScreenCurtain(bottomPageY: Float, scaleY: Float) {
    val heightPx = (bottomPageY * scaleY).coerceIn(0f, size.height)
    if (heightPx <= 0f) return
    drawRect(
        color = CURTAIN_BASE_COLOR.copy(alpha = CURTAIN_FILL_ALPHA),
        topLeft = Offset.Zero,
        size = Size(size.width, heightPx),
    )
    drawLine(
        color = Color.White.copy(alpha = CURTAIN_EDGE_ALPHA),
        start = Offset(0f, heightPx),
        end = Offset(size.width, heightPx),
        strokeWidth = CURTAIN_EDGE_STROKE_PX,
    )
    val handleW = size.width * CURTAIN_HANDLE_WIDTH_FRACTION
    val handleLeft = (size.width - handleW) / 2f
    val handleY = (heightPx - CURTAIN_HANDLE_HEIGHT_PX * 2f).coerceAtLeast(CURTAIN_HANDLE_HEIGHT_PX)
    drawLine(
        color = Color.White.copy(alpha = CURTAIN_HANDLE_ALPHA),
        start = Offset(handleLeft, handleY),
        end = Offset(handleLeft + handleW, handleY),
        strokeWidth = CURTAIN_HANDLE_HEIGHT_PX,
        cap = StrokeCap.Round,
    )
}

private fun DrawScope.drawQuickMarkup(points: List<QuickMarkupPoint>, color: Color, scaleX: Float, scaleY: Float) {
    val strokeWidthPx = MARKUP_STROKE_WIDTH_PAGE_UNITS * ((scaleX + scaleY) / 2f)
    val path = Path()
    points.forEachIndexed { idx, point ->
        val px = point.x * scaleX
        val py = point.y * scaleY
        if (idx == 0 || point.isStrokeStart) {
            path.moveTo(px, py)
            path.lineTo(px + DOT_SEGMENT_EPSILON_PX, py)
        } else {
            path.lineTo(px, py)
        }
    }
    drawPath(
        path = path,
        color = color,
        style = Stroke(width = strokeWidthPx, cap = StrokeCap.Round, join = StrokeJoin.Round),
    )
}
