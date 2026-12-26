package com.chalkmate.core.ink.internal

import com.chalkmate.core.model.ShapeKind
import org.junit.jupiter.api.Test
import kotlin.math.PI
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.hypot
import kotlin.math.sin
import kotlin.test.assertEquals
import kotlin.test.assertTrue

class ShapeAngleSnapTest {
    @Test
    fun snapsLineAndArrowNearCanonicalGuides() {
        val cases = listOf(3.0 to 0.0, 13.0 to 15.0, 42.0 to 45.0, 87.0 to 90.0, -47.0 to -45.0, 177.0 to 180.0)
        for ((inputDeg, expectedDeg) in cases) {
            val rad = inputDeg * PI / 180.0
            val (sx, sy) = snapLineEndpoint(
                ShapeKind.LINE,
                100.0,
                200.0,
                100.0 + cos(rad) * 200.0,
                200.0 + sin(rad) * 200.0,
            )
            val actualDeg = atan2(sy - 200.0, sx - 100.0) * 180.0 / PI
            assertEquals(expectedDeg, actualDeg, absoluteTolerance = 0.01, message = "LINE $inputDeg -> $expectedDeg")
            assertEquals(200.0, hypot(sx - 100.0, sy - 200.0), absoluteTolerance = 0.01)

            val (ax, ay) = snapLineEndpoint(
                ShapeKind.ARROW,
                100.0,
                200.0,
                100.0 + cos(rad) * 200.0,
                200.0 + sin(rad) * 200.0,
            )
            val arrowDeg = atan2(ay - 200.0, ax - 100.0) * 180.0 / PI
            assertEquals(expectedDeg, arrowDeg, absoluteTolerance = 0.01, message = "ARROW $inputDeg -> $expectedDeg")
        }
    }

    @Test
    fun leavesFreehandAnglesAndNonLineShapesUnchanged() {
        val freeRad = 28.0 * PI / 180.0
        val ex = 100.0 + cos(freeRad) * 200.0
        val ey = 200.0 + sin(freeRad) * 200.0
        val (fx, fy) = snapLineEndpoint(ShapeKind.LINE, 100.0, 200.0, ex, ey)
        assertEquals(ex, fx, absoluteTolerance = 0.001)
        assertEquals(ey, fy, absoluteTolerance = 0.001)

        val rectRad = 3.0 * PI / 180.0
        val rex = 100.0 + cos(rectRad) * 200.0
        val rey = 200.0 + sin(rectRad) * 200.0
        val (rx, ry) = snapLineEndpoint(ShapeKind.RECTANGLE, 100.0, 200.0, rex, rey)
        assertTrue(rx == rex && ry == rey)
    }
}
