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
            "M9,5L5,9L9,13",
            "M5,9H14A5,5 0 0,1 14,19H11",
        ),
    )
}

private val rotateRightIcon: ImageVector by lazy {
    classroomStrokedIcon(
        name = "ChalkmateRotateRight",
        paths = listOf(
            "M15,5L19,9L15,13",
            "M19,9H10A5,5 0 0,0 10,19H13",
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
