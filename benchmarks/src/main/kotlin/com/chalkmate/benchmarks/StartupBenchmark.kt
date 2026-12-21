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
 * Required cold-start board-open Macrobenchmarks (`S2-16`, `O5`, `O6`; no longer a Sprint 1 stretch
 * goal) covering an empty single-page board and the 1,000-stroke seeded board (~150 points per
 * stroke). Reports `timeToFullDisplayMs` (median of 10 cold starts) via `ReportDrawnWhen` wired to
 * `onDryPageDrawn` (`S2-12`/`S2-13`) on `SM-M526B` against the `< 1,000 ms` target (`S2-05`
 * baseline: `3,015.3 ms` median over 5 cold starts).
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
        iterations = STARTUP_BENCHMARK_ITERATIONS,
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
        iterations = STARTUP_BENCHMARK_ITERATIONS,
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
