package com.chalkmate.benchmarks

import androidx.benchmark.macro.CompilationMode
import androidx.benchmark.macro.FrameTimingMetric
import androidx.benchmark.macro.junit4.MacrobenchmarkRule
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.filters.LargeTest
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

/**
 * Macrobenchmarks measuring frame timing while drawing strokes on the board (`S1-21`, `F1`).
 */
@LargeTest
@RunWith(AndroidJUnit4::class)
class DrawingBenchmark {
    @get:Rule
    val benchmarkRule = MacrobenchmarkRule()

    @Test
    fun drawPenStrokes() = benchmarkRule.measureRepeated(
        packageName = TARGET_PACKAGE,
        metrics = listOf(FrameTimingMetric()),
        compilationMode = CompilationMode.DEFAULT,
        startupMode = null,
        iterations = BENCHMARK_ITERATIONS,
        setupBlock = { prepareDrawingBoard(TOOL_PEN) },
    ) {
        drawBoardStrokes()
    }

    @Test
    fun drawHighlighterStrokes() = benchmarkRule.measureRepeated(
        packageName = TARGET_PACKAGE,
        metrics = listOf(FrameTimingMetric()),
        compilationMode = CompilationMode.DEFAULT,
        startupMode = null,
        iterations = BENCHMARK_ITERATIONS,
        setupBlock = { prepareDrawingBoard(TOOL_HIGHLIGHTER) },
    ) {
        drawBoardStrokes()
    }
}
