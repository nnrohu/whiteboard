package com.chalkmate.core.ink.api

import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.pointer.AwaitPointerEventScope
import androidx.compose.ui.input.pointer.PointerInputChange
import androidx.compose.ui.input.pointer.changedToDownIgnoreConsumed
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.Layout
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.unit.IntSize
import com.chalkmate.core.ink.internal.GeometryDragHandle
import com.chalkmate.core.ink.internal.GeometryDragSample
import com.chalkmate.core.ink.internal.GeometryOverlayMath
import com.chalkmate.core.ink.internal.buildPointerToPageMatrix
import com.chalkmate.core.ink.internal.buildViewportPageToCanvasMatrix
import com.chalkmate.core.ink.internal.drawGeometryToolOverlay
import com.chalkmate.core.model.Viewport

/** Ephemeral drafting tool displayed by [InkGeometryOverlay] (`S23-03`). */
enum class GeometryOverlayTool {
    RULER,
    PROTRACTOR,
    PERIGON,
    COMPASS,
    SET_SQUARE,
}

/**
 * Page-space (`1600×900`) state rendered and manipulated by [InkGeometryOverlay].
 * Kept independent of `core:domain` so `core:ink` depends only on `core:model`.
 */
@Immutable
data class GeometryOverlayState(
    val tool: GeometryOverlayTool,
    val centerX: Double,
    val centerY: Double,
    val primarySize: Double,
    val primaryAngleDegrees: Double,
    val secondaryAngleDegrees: Double,
    val snapEnabled: Boolean,
)

/** Theme-resolved colors forwarded from `core:designsystem` into [InkGeometryOverlay]. */
@Immutable
data class GeometryOverlayStyle(
    val accentColor: Color,
    val surfaceColor: Color,
    val borderColor: Color,
    val labelColor: Color,
    val labelBackgroundColor: Color,
    val inkPreviewColor: Color,
)

/**
 * Interactive ephemeral **Geometry Box** overlay (`Ruler`, `Protractor 180°`, `Perigon 360°`,
 * `Compass`) with live measurement readouts (`r`, `d`, `C`, `s`, `L`, `θ`, `rad`) scaling 1:1
 * with [viewport] (`S23-03`). Touches outside the tool pass straight through to the board.
 */
@Composable
fun InkGeometryOverlay(
    state: GeometryOverlayState,
    viewport: Viewport,
    style: GeometryOverlayStyle,
    onStateChange: (GeometryOverlayState) -> Unit,
    modifier: Modifier = Modifier,
) {
    val latestState by rememberUpdatedState(state)
    val latestViewport by rememberUpdatedState(viewport)
    val latestOnChange by rememberUpdatedState(onStateChange)
    var canvasSize by remember { mutableStateOf(IntSize.Zero) }

    Layout(
        content = {},
        modifier = modifier
            .onSizeChanged { canvasSize = it }
            .pointerInput(state.tool) {
                awaitPointerEventScope {
                    while (true) {
                        val downEvent = awaitPointerEvent()
                        val down = downEvent.changes.firstOrNull { it.changedToDownIgnoreConsumed() }
                        if (down != null && canvasSize.width > 0 && canvasSize.height > 0) {
                            handleGeometryPointerDown(
                                down = down,
                                canvasSize = canvasSize,
                                viewport = latestViewport,
                                initialState = latestState,
                                onStateChange = latestOnChange,
                            )
                        }
                    }
                }
            }
            .drawBehind {
                if (size.width <= 0f || size.height <= 0f) return@drawBehind
                val pageToCanvas = buildViewportPageToCanvasMatrix(
                    canvasSize = IntSize(size.width.toInt(), size.height.toInt()),
                    viewport = viewport,
                )
                drawGeometryToolOverlay(state = state, style = style, pageToCanvasMatrix = pageToCanvas)
            },
    ) { _, constraints ->
        layout(constraints.maxWidth, constraints.maxHeight) {}
    }
}

private suspend fun AwaitPointerEventScope.handleGeometryPointerDown(
    down: PointerInputChange,
    canvasSize: IntSize,
    viewport: Viewport,
    initialState: GeometryOverlayState,
    onStateChange: (GeometryOverlayState) -> Unit,
) {
    val toPage = buildPointerToPageMatrix(canvasSize, viewport)
    val downPage = toPage.map(down.position)
    val active = GeometryOverlayMath.hitTestHandle(
        state = initialState,
        pageX = downPage.x.toDouble(),
        pageY = downPage.y.toDouble(),
    )
    if (active == GeometryDragHandle.NONE) return
    down.consume()
    var current = initialState
    var lastX = downPage.x.toDouble()
    var lastY = downPage.y.toDouble()
    var dragging = true
    while (dragging) {
        val event = awaitPointerEvent()
        val change = event.changes.firstOrNull { it.id == down.id }
        if (change == null || !change.pressed) {
            dragging = false
        } else {
            val mapped = toPage.map(change.position)
            val px = mapped.x.toDouble()
            val py = mapped.y.toDouble()
            current = GeometryOverlayMath.applyDrag(
                state = current,
                handle = active,
                sample = GeometryDragSample(pageX = px, pageY = py, deltaX = px - lastX, deltaY = py - lastY),
            )
            lastX = px
            lastY = py
            change.consume()
            onStateChange(current)
        }
    }
}
