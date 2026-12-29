package com.chalkmate.core.domain.api

import com.chalkmate.core.model.Bounds
import com.chalkmate.core.model.ColorToken
import com.chalkmate.core.model.Page
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.ceil
import kotlin.math.floor
import kotlin.math.log10
import kotlin.math.pow

/** Horizontal viewport interval `[minX, maxX]` for the offline Function Graph Plotter (`S25-03`). */
data class GraphDomain(val minX: Double, val maxX: Double) {
    init {
        require(minX.isFinite() && maxX.isFinite() && minX < maxX) {
            "GraphDomain requires finite minX < maxX, got [$minX, $maxX]"
        }
    }

    companion object {
        private const val FIVE = 5.0
        private const val TEN = 10.0
        private const val TWO_PI = 2.0 * PI

        val MINUS_5_TO_5: GraphDomain = GraphDomain(-FIVE, FIVE)
        val MINUS_10_TO_10: GraphDomain = GraphDomain(-TEN, TEN)
        val MINUS_2PI_TO_2PI: GraphDomain = GraphDomain(-TWO_PI, TWO_PI)
        val PRESETS: List<GraphDomain> = listOf(MINUS_5_TO_5, MINUS_10_TO_10, MINUS_2PI_TO_2PI)
    }
}

/** One plotted function expression (`f`, `g`, or `h`) and its theme-resolved ink token (`S25-03`). */
data class GraphSeries(val id: String, val expression: String, val color: ColorToken)

/** Ephemeral UI state driving the interactive Function Graph Plotter (`S25-03`, `S25-05`). */
data class GraphPlotterState(
    val series: List<GraphSeries> = listOf(GraphSeries("f", DEFAULT_EXPRESSION, SERIES_COLORS.first())),
    val activeSeriesIndex: Int = 0,
    val params: Map<String, Double> = mapOf("a" to 1.0, "b" to 1.0, "c" to 0.0),
    val domain: GraphDomain = GraphDomain.MINUS_5_TO_5,
    val angleUnit: AngleUnit = AngleUnit.RAD,
    val includeLegend: Boolean = true,
) {
    init {
        require(series.size in 1..MAX_SERIES) { "GraphPlotterState supports 1..$MAX_SERIES series." }
    }

    val activeSeries: GraphSeries
        get() = series[activeSeriesIndex.coerceIn(0, series.lastIndex)]

    companion object {
        const val MAX_SERIES: Int = 3
        const val DEFAULT_EXPRESSION: String = "a*sin(b*x + c)"
        const val PARAM_MIN: Double = -5.0
        const val PARAM_MAX: Double = 5.0
        const val PARAM_STEP: Double = 0.5
        val PARAM_NAMES: List<String> = listOf("a", "b", "c")
        val SERIES_IDS: List<String> = listOf("f", "g", "h")
        val SERIES_COLORS: List<ColorToken> = listOf(
            ColorToken("ink.blue"),
            ColorToken("ink.red"),
            ColorToken("ink.green"),
        )
        val PRESET_EXPRESSIONS: List<String> = listOf(
            "a*sin(b*x + c)",
            "a*x^2 + b*x + c",
            "a*x + b",
            "exp(a*x)",
            "a/x",
        )
    }
}

/** Sampled math-space coordinate `(x, y)`. */
data class GraphPoint(val x: Double, val y: Double)

/** Viewport bounds spanning both math axes (`S25-03`). */
data class GraphViewport(val minX: Double, val maxX: Double, val minY: Double, val maxY: Double)

/** Sampled polyline segments for one [GraphSeries], or an inline [errorMessage]. */
data class SampledGraphSeries(
    val series: GraphSeries,
    val segments: List<List<GraphPoint>>,
    val errorMessage: String? = null,
)

/** Complete sampling output shared by the Canvas preview and [CommitGraphPlotUseCase]. */
data class GraphSampleResult(val viewport: GraphViewport, val sampledSeries: List<SampledGraphSeries>)

/**
 * Pure-Kotlin sampling, discontinuity splitting, parameter detection, and tick helpers for
 * the offline Function Graph Plotter (`S25-03`).
 */
object GraphPlotterMath {
    const val DEFAULT_SAMPLE_COUNT: Int = 200
    private const val DEFAULT_HALF_Y: Double = 5.0
    private const val MAX_AUTO_Y_ABS: Double = 20.0
    private const val MIN_Y_SPAN: Double = 2.0
    private const val Y_PADDING_RATIO: Double = 0.12
    private const val DISCONTINUITY_JUMP_RATIO: Double = 0.65
    private const val VIEWPORT_MARGIN_RATIO: Double = 0.25
    private const val NICE_TWO: Double = 2.0
    private const val NICE_FIVE: Double = 5.0
    private const val NICE_TEN: Double = 10.0
    private const val NICE_THRESHOLD_ONE_HALF: Double = 1.5
    private const val NICE_THRESHOLD_THREE: Double = 3.0
    private const val NICE_THRESHOLD_SEVEN: Double = 7.0
    private const val TICK_ZERO_EPS: Double = 1e-9
    private const val HALF: Double = 2.0

    /** Returns free parameters (`a`, `b`, `c`) referenced by any valid series, in canonical order. */
    fun detectedParameters(state: GraphPlotterState): List<String> {
        val found = mutableSetOf<String>()
        state.series.forEach { entry ->
            if (entry.expression.isNotBlank()) {
                runCatching { MathExpressionEvaluator.compile(entry.expression) }
                    .getOrNull()?.variables?.let { found += it }
            }
        }
        return GraphPlotterState.PARAM_NAMES.filter { it in found }
    }

    /** Compiles and samples all series in [state] into contiguous discontinuity-safe segments. */
    fun sample(state: GraphPlotterState, sampleCount: Int = DEFAULT_SAMPLE_COUNT): GraphSampleResult {
        val safeSamples = sampleCount.coerceAtLeast(2)
        val compiled = state.series.map { entry -> compileSeries(entry) }
        val step = (state.domain.maxX - state.domain.minX) / safeSamples
        val rawSeriesPoints = compiled.map { (_, expr, _) ->
            expr?.let { evalSeries(it, state, safeSamples, step) }
        }
        val viewport = computeViewport(state.domain, rawSeriesPoints.filterNotNull().flatten())
        val sampled = compiled.zip(rawSeriesPoints) { (entry, _, err), pts ->
            if (pts == null) {
                SampledGraphSeries(entry, emptyList(), errorMessage = err)
            } else {
                SampledGraphSeries(entry, splitDiscontinuities(pts, viewport))
            }
        }
        return GraphSampleResult(viewport, sampled)
    }

    /** Maps a math-space [point] inside [viewport] to clamped page/canvas coordinates in [bounds]. */
    fun toPlotCoords(point: GraphPoint, viewport: GraphViewport, bounds: Bounds): Pair<Double, Double> {
        val nx = (point.x - viewport.minX) / (viewport.maxX - viewport.minX)
        val ny = 1.0 - (point.y - viewport.minY) / (viewport.maxY - viewport.minY)
        val px = (bounds.x + nx * bounds.w).coerceIn(bounds.x, bounds.x + bounds.w).coerceIn(0.0, Page.WIDTH)
        val py = (bounds.y + ny * bounds.h).coerceIn(bounds.y, bounds.y + bounds.h).coerceIn(0.0, Page.HEIGHT)
        return px to py
    }

    /** Generates clean `1 / 2 / 5 × 10^k` tick coordinates spanning `[min, max]`. */
    fun computeNiceTicks(min: Double, max: Double, targetCount: Int = 5): List<Double> {
        val span = max - min
        if (!span.isFinite() || span <= 0.0) return emptyList()
        val rawStep = span / targetCount.coerceAtLeast(2)
        val power = NICE_TEN.pow(floor(log10(rawStep)))
        val norm = rawStep / power
        val niceStep = when {
            norm <= NICE_THRESHOLD_ONE_HALF -> 1.0
            norm <= NICE_THRESHOLD_THREE -> NICE_TWO
            norm <= NICE_THRESHOLD_SEVEN -> NICE_FIVE
            else -> NICE_TEN
        } * power
        val first = ceil(min / niceStep) * niceStep
        val ticks = mutableListOf<Double>()
        var current = first
        while (current <= max + TICK_ZERO_EPS) {
            ticks += if (abs(current) < TICK_ZERO_EPS) 0.0 else current
            current += niceStep
        }
        return ticks
    }

    private fun compileSeries(entry: GraphSeries): Triple<GraphSeries, CompiledMathExpression?, String?> {
        if (entry.expression.isBlank()) return Triple(entry, null, null)
        return try {
            Triple(entry, MathExpressionEvaluator.compile(entry.expression), null)
        } catch (exc: MathExpressionException) {
            Triple(entry, null, exc.message ?: "Invalid expression.")
        }
    }

    private fun evalSeries(
        expr: CompiledMathExpression,
        state: GraphPlotterState,
        samples: Int,
        step: Double,
    ): List<GraphPoint> {
        val vars = state.params.toMutableMap()
        return (0..samples).map { i ->
            val x = state.domain.minX + i * step
            vars["x"] = x
            GraphPoint(x, expr.eval(vars, state.angleUnit))
        }
    }

    private fun computeViewport(domain: GraphDomain, allPoints: List<GraphPoint>): GraphViewport {
        val usable = allPoints.filter { it.y.isFinite() && abs(it.y) <= MAX_AUTO_Y_ABS }
        if (usable.isEmpty()) return GraphViewport(domain.minX, domain.maxX, -DEFAULT_HALF_Y, DEFAULT_HALF_Y)
        var minY = usable.minOf { it.y }
        var maxY = usable.maxOf { it.y }
        if (maxY - minY < MIN_Y_SPAN) {
            val mid = (minY + maxY) / HALF
            minY = mid - MIN_Y_SPAN / HALF
            maxY = mid + MIN_Y_SPAN / HALF
        }
        val pad = (maxY - minY) * Y_PADDING_RATIO
        return GraphViewport(
            minX = domain.minX,
            maxX = domain.maxX,
            minY = (minY - pad).coerceAtLeast(-MAX_AUTO_Y_ABS),
            maxY = (maxY + pad).coerceAtMost(MAX_AUTO_Y_ABS),
        )
    }

    private fun splitDiscontinuities(points: List<GraphPoint>, vp: GraphViewport): List<List<GraphPoint>> {
        val ySpan = (vp.maxY - vp.minY).coerceAtLeast(MIN_Y_SPAN)
        val margin = ySpan * VIEWPORT_MARGIN_RATIO
        val maxJump = ySpan * DISCONTINUITY_JUMP_RATIO
        val segments = mutableListOf<List<GraphPoint>>()
        var current = mutableListOf<GraphPoint>()
        for (pt in points) {
            val inside = pt.y.isFinite() && pt.y in (vp.minY - margin)..(vp.maxY + margin)
            val prev = current.lastOrNull()
            val jumped = prev != null && abs(pt.y - prev.y) > maxJump
            if (!inside || jumped) {
                if (current.size >= 2) segments += current
                current = mutableListOf()
            }
            if (inside) current += pt
        }
        if (current.size >= 2) segments += current
        return segments
    }
}
