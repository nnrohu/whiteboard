package com.chalkmate.core.ink.internal

/** Default fade-out lifetime for an ephemeral Present laser pointer trail (`present-and-canvas-editing`, Q3). */
internal const val LASER_TRAIL_DECAY_MS: Long = 1_500L

/** Maximum number of retained samples in a single trail to bound memory and draw cost during long drags. */
internal const val MAX_LASER_TRAIL_POINTS: Int = 512

/** Sentinel timestamp for newly recorded points waiting to be stamped on the next frame clock tick. */
internal const val UNSET_TIMESTAMP_NANOS: Long = -1L

private const val NANOS_PER_MILLISECOND: Long = 1_000_000L

/** One timestamped laser pointer sample in `1600 x 900` page coordinates. */
internal data class LaserTrailPoint(
    val x: Float,
    val y: Float,
    val timestampNanos: Long = UNSET_TIMESTAMP_NANOS,
    val isStrokeStart: Boolean = false,
)

/**
 * Pure-Kotlin state and decay math for the ephemeral Present laser pointer trail (`S6-06`, `PR3`, Q3).
 *
 * Points use `1600 x 900` page units and are never persisted or converted into `CanvasOp`s.
 */
internal object LaserTrailMath {
    const val DECAY_NANOS: Long = LASER_TRAIL_DECAY_MS * NANOS_PER_MILLISECOND

    /** Stamps any [UNSET_TIMESTAMP_NANOS] samples with [frameNanos], avoiding allocation when all are stamped. */
    fun stampUnset(points: List<LaserTrailPoint>, frameNanos: Long): List<LaserTrailPoint> {
        if (points.none { it.timestampNanos == UNSET_TIMESTAMP_NANOS }) return points
        return points.map { point ->
            if (point.timestampNanos == UNSET_TIMESTAMP_NANOS) point.copy(timestampNanos = frameNanos) else point
        }
    }

    /** Returns `[0f, 1f]` remaining opacity for [point] at [nowNanos], or `0f` once expired. */
    fun alphaAt(point: LaserTrailPoint, nowNanos: Long, decayDurationNanos: Long = DECAY_NANOS): Float = when {
        decayDurationNanos <= 0L -> 0f
        point.timestampNanos == UNSET_TIMESTAMP_NANOS -> 1f
        nowNanos <= point.timestampNanos -> 1f
        nowNanos - point.timestampNanos >= decayDurationNanos -> 0f
        else -> 1f - ((nowNanos - point.timestampNanos).toFloat() / decayDurationNanos.toFloat())
    }

    /** Drops samples at or older than [decayDurationNanos] relative to [nowNanos]. */
    fun pruneExpired(
        points: List<LaserTrailPoint>,
        nowNanos: Long,
        decayDurationNanos: Long = DECAY_NANOS,
    ): List<LaserTrailPoint> {
        if (points.isEmpty()) return points
        var firstLive = 0
        while (firstLive < points.size && alphaAt(points[firstLive], nowNanos, decayDurationNanos) <= 0f) {
            firstLive++
        }
        return when {
            firstLive == 0 -> points
            firstLive >= points.size -> emptyList()
            else -> points.subList(firstLive, points.size).toList()
        }
    }

    /**
     * Appends [point] and caps history to [maxPoints], marking the trimmed head as a new segment
     * start so no phantom line connects across dropped samples.
     */
    fun append(
        points: List<LaserTrailPoint>,
        point: LaserTrailPoint,
        maxPoints: Int = MAX_LASER_TRAIL_POINTS,
        minSpacingPageUnits: Float = 0f,
    ): List<LaserTrailPoint> {
        require(maxPoints > 0) { "maxPoints must be > 0, got $maxPoints" }
        val last = points.lastOrNull()
        val combined = if (last != null && shouldMergeWithLast(last, point, minSpacingPageUnits)) {
            points.dropLast(1) + point.copy(isStrokeStart = last.isStrokeStart)
        } else {
            points + point
        }
        return if (combined.size <= maxPoints) {
            combined
        } else {
            val trimmed = combined.subList(combined.size - maxPoints, combined.size).toMutableList()
            trimmed[0] = trimmed[0].copy(isStrokeStart = true)
            trimmed
        }
    }

    /** Returns `true` when at least one point remains visible at [nowNanos]. */
    fun hasLivePoints(points: List<LaserTrailPoint>, nowNanos: Long, decayDurationNanos: Long = DECAY_NANOS): Boolean =
        points.any { alphaAt(it, nowNanos, decayDurationNanos) > 0f }

    private fun shouldMergeWithLast(
        last: LaserTrailPoint,
        point: LaserTrailPoint,
        minSpacingPageUnits: Float,
    ): Boolean = !point.isStrokeStart &&
        minSpacingPageUnits > 0f &&
        distanceSquared(last, point) < minSpacingPageUnits * minSpacingPageUnits

    private fun distanceSquared(a: LaserTrailPoint, b: LaserTrailPoint): Float {
        val dx = b.x - a.x
        val dy = b.y - a.y
        return dx * dx + dy * dy
    }
}
