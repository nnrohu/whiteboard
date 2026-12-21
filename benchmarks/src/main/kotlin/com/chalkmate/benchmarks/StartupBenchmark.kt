package com.chalkmate.benchmarks

import android.os.Bundle
import android.os.SystemClock
import android.util.Log
import androidx.benchmark.macro.BaselineProfileMode
import androidx.benchmark.macro.CompilationMode
import androidx.benchmark.macro.StartupMode
import androidx.benchmark.macro.StartupTimingMetric
import androidx.benchmark.macro.junit4.MacrobenchmarkRule
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.filters.LargeTest
import androidx.test.platform.app.InstrumentationRegistry
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

/**
 * Cold-start Macrobenchmarks (`S2-16`, `S3-15`, `F1`–`F4`, `F8`):
 * - Every startup case runs with [CompilationMode.Partial] requiring the checked-in Baseline Profile
 *   (fails if missing from the APK, `F4`) and with [CompilationMode.None] for reference (`F2`).
 * - Includes the 50-board home screen startup benchmark (`seed_boards`, `S3-14`).
 * - Reports time to interactive (first moment the seeded board accepts a stroke, `F8`, `Q6`).
 */
@LargeTest
@RunWith(AndroidJUnit4::class)
class StartupBenchmark {
    @get:Rule
    val benchmarkRule = MacrobenchmarkRule()

    @Test
    fun coldStartupEmptyBoardProfile() = benchmarkRule.runEmptyBoard(PROFILE_REQUIRED, skipProfileInstall = false)

    @Test
    fun coldStartupEmptyBoardNone() = benchmarkRule.runEmptyBoard(CompilationMode.None(), skipProfileInstall = true)

    @Test
    fun coldStartupSeededBoardProfile() =
        benchmarkRule.runSeededBoardReopen(PROFILE_REQUIRED, skipProfileInstall = false)

    @Test
    fun coldStartupSeededBoardNone() =
        benchmarkRule.runSeededBoardReopen(CompilationMode.None(), skipProfileInstall = true)

    @Test
    fun coldStartupSeededBoardNoPageCacheProfile() =
        benchmarkRule.runSeededBoardNoCache(PROFILE_REQUIRED, skipProfileInstall = false)

    @Test
    fun coldStartupSeededBoardNoPageCacheNone() =
        benchmarkRule.runSeededBoardNoCache(CompilationMode.None(), skipProfileInstall = true)

    @Test
    fun coldStartupHomeFiftyBoardsProfile() =
        benchmarkRule.runHomeFiftyBoards(PROFILE_REQUIRED, skipProfileInstall = false)

    @Test
    fun coldStartupHomeFiftyBoardsNone() =
        benchmarkRule.runHomeFiftyBoards(CompilationMode.None(), skipProfileInstall = true)

    @Test
    fun coldStartupSeededBoardTimeToInteractive() {
        val samples = mutableListOf<Long>()
        benchmarkRule.measureRepeated(
            packageName = TARGET_PACKAGE,
            metrics = listOf(StartupTimingMetric()),
            compilationMode = PROFILE_REQUIRED,
            iterations = STARTUP_BENCHMARK_ITERATIONS,
            startupMode = StartupMode.COLD,
            setupBlock = {
                resetToCleanBoard(skipProfileInstall = false)
                seedThousandStrokeBoard()
                prepareScreenForStartup()
            },
        ) {
            val launchMs = SystemClock.uptimeMillis()
            startActivityAndWait()
            val ttiMs = measureStrokeAcceptedAfterLaunch(expectedBefore = EXPECTED_SEEDED_STROKES)
            val totalFromLaunchMs = SystemClock.uptimeMillis() - launchMs
            samples += maxOf(ttiMs, totalFromLaunchMs)
        }
        val sorted = samples.sorted()
        val median = if (sorted.isNotEmpty()) sorted[sorted.size / 2] else -1L
        val summary = "TTI_MEDIAN_MS=$median samples=$sorted"
        Log.i(TAG, summary)
        InstrumentationRegistry.getInstrumentation().sendStatus(
            0,
            Bundle().apply { putString(KEY_TTI_SUMMARY, summary) },
        )
    }

    private companion object {
        const val TAG = "StartupBenchmark"
        const val KEY_TTI_SUMMARY = "timeToInteractiveSummary"
        val PROFILE_REQUIRED = CompilationMode.Partial(baselineProfileMode = BaselineProfileMode.Require)
    }
}

private fun MacrobenchmarkRule.runEmptyBoard(mode: CompilationMode, skipProfileInstall: Boolean) = measureRepeated(
    packageName = TARGET_PACKAGE,
    metrics = listOf(StartupTimingMetric()),
    compilationMode = mode,
    iterations = STARTUP_BENCHMARK_ITERATIONS,
    startupMode = StartupMode.COLD,
    setupBlock = {
        if (iteration == null || iteration == 0) {
            primeEmptyBoard(skipProfileInstall = skipProfileInstall)
        }
        prepareScreenForStartup()
    },
) {
    startActivityAndWait()
    awaitFullyDrawn()
    waitForPage(pageNumber = 1, pageCount = 1, itemCount = 0)
}

private fun MacrobenchmarkRule.runSeededBoardReopen(mode: CompilationMode, skipProfileInstall: Boolean) =
    measureRepeated(
        packageName = TARGET_PACKAGE,
        metrics = listOf(StartupTimingMetric()),
        compilationMode = mode,
        iterations = STARTUP_BENCHMARK_ITERATIONS,
        startupMode = StartupMode.COLD,
        setupBlock = {
            if (iteration == null || iteration == 0) {
                resetToCleanBoard(skipProfileInstall = skipProfileInstall)
            }
            seedThousandStrokeBoard()
            prepareScreenForStartup()
        },
    ) {
        startActivityAndWait()
        awaitFullyDrawn()
        waitForPage(pageNumber = 1, pageCount = 1, itemCount = EXPECTED_SEEDED_STROKES)
    }

private fun MacrobenchmarkRule.runSeededBoardNoCache(mode: CompilationMode, skipProfileInstall: Boolean) =
    measureRepeated(
        packageName = TARGET_PACKAGE,
        metrics = listOf(StartupTimingMetric()),
        compilationMode = mode,
        iterations = STARTUP_BENCHMARK_ITERATIONS,
        startupMode = StartupMode.COLD,
        setupBlock = {
            resetToCleanBoard(skipProfileInstall = skipProfileInstall)
            seedThousandStrokeBoard()
            prepareScreenForStartup()
        },
    ) {
        startActivityAndWait()
        awaitFullyDrawn()
        waitForPage(pageNumber = 1, pageCount = 1, itemCount = EXPECTED_SEEDED_STROKES)
    }

private fun MacrobenchmarkRule.runHomeFiftyBoards(mode: CompilationMode, skipProfileInstall: Boolean) = measureRepeated(
    packageName = TARGET_PACKAGE,
    metrics = listOf(StartupTimingMetric()),
    compilationMode = mode,
    iterations = STARTUP_BENCHMARK_ITERATIONS,
    startupMode = StartupMode.COLD,
    setupBlock = {
        if (iteration == null || iteration == 0) {
            resetToCleanBoard(skipProfileInstall = skipProfileInstall)
            seedFiftyBoards()
        }
        prepareScreenForStartup()
    },
) {
    startActivityAndWait()
    awaitFullyDrawn()
    waitForHomeBoardsScreen()
}
