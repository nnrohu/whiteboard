package com.chalkmate.core.ink.internal

import org.junit.jupiter.api.Test
import org.junit.jupiter.api.assertThrows
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertSame
import kotlin.test.assertTrue

class LaserTrailTest {
    private val decay = LaserTrailMath.DECAY_NANOS
    private val halfDecay = decay / 2L

    @Test
    fun `alphaAt decays linearly over 1500ms and handles edge timestamps`() {
        val unset = LaserTrailPoint(x = 100f, y = 200f)
        assertEquals(1f, LaserTrailMath.alphaAt(unset, nowNanos = 5_000_000_000L))

        val start = LaserTrailPoint(x = 100f, y = 200f, timestampNanos = 1_000_000_000L)
        assertEquals(1f, LaserTrailMath.alphaAt(start, nowNanos = 900_000_000L))
        assertEquals(1f, LaserTrailMath.alphaAt(start, nowNanos = 1_000_000_000L))
        assertEquals(
            0.5f,
            LaserTrailMath.alphaAt(start, nowNanos = 1_000_000_000L + halfDecay),
            absoluteTolerance = 1e-4f,
        )
        assertEquals(0f, LaserTrailMath.alphaAt(start, nowNanos = 1_000_000_000L + decay))
        assertEquals(0f, LaserTrailMath.alphaAt(start, nowNanos = 1_000_000_000L + decay + 50_000_000L))
        assertEquals(0f, LaserTrailMath.alphaAt(start, nowNanos = 1_000_000_000L, decayDurationNanos = 0L))
    }

    @Test
    fun `stampUnset stamps only unset samples and avoids copying when already stamped`() {
        val stamped = listOf(
            LaserTrailPoint(x = 10f, y = 20f, timestampNanos = 500L),
            LaserTrailPoint(x = 30f, y = 40f, timestampNanos = 700L),
        )
        assertSame(stamped, LaserTrailMath.stampUnset(stamped, frameNanos = 900L))

        val mixed = stamped + LaserTrailPoint(x = 50f, y = 60f, timestampNanos = UNSET_TIMESTAMP_NANOS)
        val result = LaserTrailMath.stampUnset(mixed, frameNanos = 900L)
        assertEquals(listOf(500L, 700L, 900L), result.map { it.timestampNanos })
    }

    @Test
    fun `pruneExpired drops expired prefix and keeps live suffix`() {
        val p1 = LaserTrailPoint(x = 0f, y = 0f, timestampNanos = 0L)
        val p2 = LaserTrailPoint(x = 10f, y = 10f, timestampNanos = halfDecay)
        val p3 = LaserTrailPoint(x = 20f, y = 20f, timestampNanos = decay)
        val all = listOf(p1, p2, p3)

        assertSame(all, LaserTrailMath.pruneExpired(all, nowNanos = halfDecay))
        assertEquals(listOf(p2, p3), LaserTrailMath.pruneExpired(all, nowNanos = decay))
        assertTrue(LaserTrailMath.pruneExpired(all, nowNanos = decay * 2L).isEmpty())
        assertTrue(LaserTrailMath.hasLivePoints(all, nowNanos = decay))
        assertFalse(LaserTrailMath.hasLivePoints(all, nowNanos = decay * 2L))
        assertFalse(LaserTrailMath.hasLivePoints(emptyList(), nowNanos = 0L))
    }

    @Test
    fun `append refreshes nearby sample, trims at maxPoints, and breaks segment at new head`() {
        val start = LaserTrailPoint(x = 100f, y = 100f, timestampNanos = 10L, isStrokeStart = true)
        val refreshed = LaserTrailMath.append(
            points = listOf(start),
            point = LaserTrailPoint(x = 100.2f, y = 100.2f, timestampNanos = 20L, isStrokeStart = false),
            minSpacingPageUnits = 0.5f,
        )
        assertEquals(1, refreshed.size)
        assertEquals(20L, refreshed.single().timestampNanos)
        assertTrue(refreshed.single().isStrokeStart)

        var points = emptyList<LaserTrailPoint>()
        for (i in 0..4) {
            points = LaserTrailMath.append(
                points = points,
                point = LaserTrailPoint(x = i * 10f, y = 0f, timestampNanos = i * 10L, isStrokeStart = i == 0),
                maxPoints = 3,
            )
        }
        assertEquals(3, points.size)
        assertEquals(listOf(20f, 30f, 40f), points.map { it.x })
        assertTrue(points[0].isStrokeStart)
        assertFalse(points[1].isStrokeStart)
        assertFalse(points[2].isStrokeStart)

        assertThrows<IllegalArgumentException> {
            LaserTrailMath.append(emptyList(), start, maxPoints = 0)
        }
    }

    private fun assertEquals(expected: Float, actual: Float, absoluteTolerance: Float) {
        assertTrue(
            kotlin.math.abs(expected - actual) <= absoluteTolerance,
            "Expected $expected ± $absoluteTolerance, got $actual",
        )
    }
}
