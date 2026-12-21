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
 * Required cold-start board-open Macrobenchmarks (`S2-16`, `O5`, `O6`) reporting
 * `timeToFullDisplayMs`, the median of 10 cold starts, against the `< 1,000 ms` target on the
 * `SM-M526B`. `ReportDrawnWhen` is wired to `onDryPageDrawn` (`S2-12`, `S2-13`), so fully drawn means
 * the page's strokes are on screen.
 *
 * Each measure block waits for the platform's `Fully drawn` line before it ends (#85); otherwise the
 * trace stops before `reportFullyDrawn()` and no `timeToFullDisplayMs` is recorded.
 *
 * - [coldStartupEmptyBoard]: an empty single-page board.
 * - [coldStartupSeededBoard]: the 1,000-stroke board (~150 points per stroke), seeded once, so the
 *   first iteration renders the page and the rest reuse its on-disk page cache (#88), as a teacher
 *   reopening an unchanged board does.
 * - [coldStartupSeededBoardNoPageCache]: the same board with app data cleared before every
 *   iteration, so every start renders all 1,000 strokes (the first open after a change).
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
            prepareScreenForStartup()
        },
    ) {
        startActivityAndWait()
        awaitFullyDrawn()
        waitForPage(pageNumber = 1, pageCount = 1, itemCount = 0)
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
            prepareScreenForStartup()
        },
    ) {
        startActivityAndWait()
        awaitFullyDrawn()
        waitForPage(pageNumber = 1, pageCount = 1, itemCount = EXPECTED_SEEDED_STROKES)
    }

    @Test
    fun coldStartupSeededBoardNoPageCache() = benchmarkRule.measureRepeated(
        packageName = TARGET_PACKAGE,
        metrics = listOf(StartupTimingMetric()),
        compilationMode = CompilationMode.DEFAULT,
        iterations = STARTUP_BENCHMARK_ITERATIONS,
        startupMode = StartupMode.COLD,
        setupBlock = {
            // `pm clear` also deletes the on-disk page cache, so every iteration is a cache miss.
            resetToCleanBoard()
            seedThousandStrokeBoard()
            prepareScreenForStartup()
        },
    ) {
        startActivityAndWait()
        awaitFullyDrawn()
        waitForPage(pageNumber = 1, pageCount = 1, itemCount = EXPECTED_SEEDED_STROKES)
    }
}
