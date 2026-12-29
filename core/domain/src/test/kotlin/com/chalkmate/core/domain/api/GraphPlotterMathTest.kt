package com.chalkmate.core.domain.api

import com.chalkmate.core.model.ColorToken
import com.chalkmate.core.model.Page
import kotlin.math.abs
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotNull
import kotlin.test.assertTrue

class GraphPlotterMathTest {
    @Test
    fun `detects free parameters excluding x and ans in canonical order`() {
        val state = GraphPlotterState(
            series = listOf(
                GraphSeries("f", "c + a*sin(x)", ColorToken("ink.blue")),
                GraphSeries("g", "b*x + ans", ColorToken("ink.red")),
            ),
        )
        assertEquals(listOf("a", "b", "c"), GraphPlotterMath.detectedParameters(state))
    }

    @Test
    fun `splits discontinuities for reciprocal and tangent without vertical spikes`() {
        val recip = GraphPlotterMath.sample(
            GraphPlotterState(series = listOf(GraphSeries("f", "1/x", ColorToken("ink.blue")))),
        )
        val recipSegs = recip.sampledSeries.single().segments
        assertTrue(recipSegs.size >= 2, "Expected 1/x to split across x=0")
        recipSegs.forEach { seg ->
            assertTrue(seg.all { it.x < 0.0 } || seg.all { it.x > 0.0 })
        }

        val tangent = GraphPlotterMath.sample(
            GraphPlotterState(
                series = listOf(GraphSeries("f", "tan(x)", ColorToken("ink.blue"))),
                domain = GraphDomain.MINUS_2PI_TO_2PI,
                angleUnit = AngleUnit.RAD,
            ),
        )
        val tanSegs = tangent.sampledSeries.single().segments
        assertTrue(tanSegs.size >= 4, "Expected tan(x) on [-2π, 2π] to split at asymptotes, got ${tanSegs.size}")
    }

    @Test
    fun `supports up to 3 overlaid series and isolates syntax errors`() {
        val state = GraphPlotterState(
            series = listOf(
                GraphSeries("f", "x^2", ColorToken("ink.blue")),
                GraphSeries("g", "bad(", ColorToken("ink.red")),
                GraphSeries("h", "2*x + 1", ColorToken("ink.green")),
            ),
        )
        val result = GraphPlotterMath.sample(state)
        assertEquals(3, result.sampledSeries.size)
        assertTrue(result.sampledSeries[0].segments.isNotEmpty())
        assertNotNull(result.sampledSeries[1].errorMessage)
        assertTrue(result.sampledSeries[1].segments.isEmpty())
        assertTrue(result.sampledSeries[2].segments.isNotEmpty())
    }

    @Test
    fun `computes nice ticks and clamps mapped coordinates inside bounds`() {
        val ticks = GraphPlotterMath.computeNiceTicks(-5.0, 5.0)
        assertTrue(0.0 in ticks && ticks.all { it in -5.0..5.0 })
        val vp = GraphViewport(-5.0, 5.0, -5.0, 5.0)
        val (px, py) = GraphPlotterMath.toPlotCoords(GraphPoint(0.0, 0.0), vp, CommitGraphPlotUseCase.PLOT_BOUNDS)
        assertEquals(800.0, px, 0.01)
        assertEquals(440.0, py, 0.01)
        val (clampedX, clampedY) = GraphPlotterMath.toPlotCoords(
            GraphPoint(99.0, -99.0),
            vp,
            CommitGraphPlotUseCase.PLOT_BOUNDS,
        )
        assertTrue(clampedX in 0.0..Page.WIDTH && clampedY in 0.0..Page.HEIGHT)
        assertTrue(abs(clampedX - (CommitGraphPlotUseCase.PLOT_BOUNDS.x + CommitGraphPlotUseCase.PLOT_BOUNDS.w)) < 0.01)
    }
}
