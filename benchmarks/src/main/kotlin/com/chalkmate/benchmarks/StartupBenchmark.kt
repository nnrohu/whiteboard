package com.chalkmate.benchmarks

import androidx.benchmark.macro.CompilationMode
import androidx.benchmark.macro.StartupMode
import androidx.benchmark.macro.StartupTimingMetric
import androidx.benchmark.macro.junit4.MacrobenchmarkRule
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.filters.LargeTest
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

/**
 * Cold-start board-open Macrobenchmarks (`S1-21`, `F1` / stretch `F2`) covering an empty single-page
 * board and the 1,000-stroke seeded board until `ReportDrawnWhen` fires after every stroke draws.
 */
@LargeTest
@RunWith(AndroidJUnit4::class)
class StartupBenchmark {
    @get:Rule
    val benchmarkRule = MacrobenchmarkRule()

    @Test
    fun coldStartupEmptyBoard() = benchmarkRule.measureRepeated(
        packageName = TARGET_PACKAGE,
        metrics = listOf(StartupTimingMetric()),
        compilationMode = CompilationMode.DEFAULT,
        iterations = BENCHMARK_ITERATIONS,
        startupMode = StartupMode.COLD,
        setupBlock = {
            if (iteration == null || iteration == 0) {
                primeEmptyBoard()
            }
        },
    ) {
        startActivityAndWait()
        waitForPage(pageNumber = 1, pageCount = 1, itemCount = 0)
        device.waitForIdle()
    }

    @Test
    fun coldStartupSeededBoard() = benchmarkRule.measureRepeated(
        packageName = TARGET_PACKAGE,
        metrics = listOf(StartupTimingMetric()),
        compilationMode = CompilationMode.DEFAULT,
        iterations = BENCHMARK_ITERATIONS,
        startupMode = StartupMode.COLD,
        setupBlock = {
            if (iteration == null || iteration == 0) {
                resetToCleanBoard()
            }
            seedThousandStrokeBoard()
        },
    ) {
        startActivityAndWait()
        waitForPage(pageNumber = 1, pageCount = 1, itemCount = EXPECTED_SEEDED_STROKES)
        device.waitForIdle()
    }
}
