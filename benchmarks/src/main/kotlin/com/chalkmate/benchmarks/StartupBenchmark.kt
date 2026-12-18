package com.chalkmate.benchmarks

import androidx.benchmark.macro.StartupMode
import androidx.benchmark.macro.StartupTimingMetric
import androidx.benchmark.macro.junit4.MacrobenchmarkRule
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.filters.LargeTest
import androidx.test.uiautomator.uiAutomator
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

/**
 * Placeholder Macrobenchmark (`S1-04`) verifying `:app` launches in the `benchmark` build type
 * until `S1-21` adds drawing frame-timing and seeded board-open benchmarks.
 */
@LargeTest
@RunWith(AndroidJUnit4::class)
class StartupBenchmark {
    @get:Rule
    val benchmarkRule = MacrobenchmarkRule()

    @Test
    fun startup() = benchmarkRule.measureRepeated(
        packageName = TARGET_PACKAGE,
        metrics = listOf(StartupTimingMetric()),
        iterations = PLACEHOLDER_ITERATIONS,
        startupMode = StartupMode.COLD,
    ) {
        uiAutomator {
            startApp(TARGET_PACKAGE)
            waitForAppToBeVisible(TARGET_PACKAGE)
        }
    }

    private companion object {
        const val TARGET_PACKAGE = "com.advik.whiteboard"
        const val PLACEHOLDER_ITERATIONS = 1
    }
}
