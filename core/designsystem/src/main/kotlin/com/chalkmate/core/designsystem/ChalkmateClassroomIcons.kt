package com.chalkmate.core.designsystem

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.graphics.vector.addPathNodes

private const val CLASSROOM_VIEWPORT_SIZE: Float = 24f
private const val CLASSROOM_STROKE_WIDTH: Float = 2f

private val insertIcon: ImageVector by lazy {
    classroomStrokedIcon(
        name = "ChalkmateInsert",
        paths = listOf(
            "M4,4H20V20H4Z",
            "M12,8V16",
            "M8,12H16",
        ),
    )
}

private val rotateLeftIcon: ImageVector by lazy {
    classroomStrokedIcon(
        name = "ChalkmateRotateLeft",
        paths = listOf(
            "M7,7.2A7,7 0 1,1 5,12",
            "M7,3V7.2H11.2",
            "M10,10H14V14H10Z",
        ),
    )
}

private val rotateRightIcon: ImageVector by lazy {
    classroomStrokedIcon(
        name = "ChalkmateRotateRight",
        paths = listOf(
            "M17,7.2A7,7 0 1,0 19,12",
            "M17,3V7.2H12.8",
            "M10,10H14V14H10Z",
        ),
    )
}

private val arrangeIcon: ImageVector by lazy {
    classroomStrokedIcon(
        name = "ChalkmateArrange",
        paths = listOf(
            "M12,3L20,7.5L12,12L4,7.5Z",
            "M4,12L12,16.5L20,12",
            "M4,16.5L12,21L20,16.5",
        ),
    )
}

private val rotateResetIcon: ImageVector by lazy {
    classroomStrokedIcon(
        name = "ChalkmateRotateReset",
        paths = listOf(
            "M19,12A7,7 0 1,1 17,7",
            "M17,3V7.5H12.5",
        ),
    )
}

private val autopilotIcon: ImageVector by lazy {
    classroomStrokedIcon(
        name = "ChalkmateAutopilot",
        paths = listOf(
            "M12,3L14.2,9.8L21,12L14.2,14.2L12,21L9.8,14.2L3,12L9.8,9.8Z",
            "M19,3L19.8,5.2L22,6L19.8,6.8L19,9L18.2,6.8L16,6L18.2,5.2Z",
        ),
    )
}

/** Compact toolbar `"Insert"` icon (`TB2`, `S14-01`). */
val ChalkmateIcons.Insert: ImageVector
    get() = insertIcon

/** Rotate counter-clockwise icon (`RT1`, `S14-01`). */
val ChalkmateIcons.RotateLeft: ImageVector
    get() = rotateLeftIcon

/** Rotate clockwise icon (`RT1`, `S14-01`). */
val ChalkmateIcons.RotateRight: ImageVector
    get() = rotateRightIcon

/** Reset element rotation to 0° icon (`RT1`, `S14-01`). */
val ChalkmateIcons.RotateReset: ImageVector
    get() = rotateResetIcon

/** Compact selection bar `"Arrange"` layers icon (`LS7`, `S15-01`). */
val ChalkmateIcons.Arrange: ImageVector
    get() = arrangeIcon

/** Autopilot draft-and-review sparkle icon (`S17-07`, ADR 0017). */
val ChalkmateIcons.Autopilot: ImageVector
    get() = autopilotIcon

private fun classroomStrokedIcon(name: String, paths: List<String>): ImageVector = ImageVector.Builder(
    name = name,
    defaultWidth = ChalkmateDimensions.IconSize,
    defaultHeight = ChalkmateDimensions.IconSize,
    viewportWidth = CLASSROOM_VIEWPORT_SIZE,
    viewportHeight = CLASSROOM_VIEWPORT_SIZE,
).apply {
    paths.forEach { data ->
        addPath(
            pathData = addPathNodes(data),
            stroke = SolidColor(Color.Black),
            strokeLineWidth = CLASSROOM_STROKE_WIDTH,
            strokeLineCap = StrokeCap.Round,
            strokeLineJoin = StrokeJoin.Round,
        )
    }
}.build()
