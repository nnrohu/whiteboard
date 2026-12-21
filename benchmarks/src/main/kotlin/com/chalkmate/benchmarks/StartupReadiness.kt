package com.chalkmate.benchmarks

import androidx.benchmark.macro.MacrobenchmarkScope
import org.junit.Assert.assertTrue

private const val FULLY_DRAWN_TIMEOUT_S: Int = 20

/**
 * `ActivityTaskManager` (API 29+) and `ActivityManager` (API 24-28) log
 * `Fully drawn <package>/<activity>: +<n>ms` when the app reports fully drawn. The pattern has no
 * spaces because [executeShellCommand] does not run a shell: `.` stands for the space.
 */
private val FULLY_DRAWN_PATTERN: String = "Fully.drawn.${TARGET_PACKAGE.replace(".", "\\.")}/"
private val FULLY_DRAWN_MARKER: String = "Fully drawn $TARGET_PACKAGE/"

/**
 * Wakes the screen, dismisses a non-secure keyguard and clears the main and system log buffers, so a
 * cold start is measured on a visible screen and [awaitFullyDrawn] sees only this launch's line.
 * Call it last in a startup benchmark's `setupBlock`.
 */
internal fun MacrobenchmarkScope.prepareScreenForStartup() {
    executeShellCommand("input keyevent KEYCODE_WAKEUP")
    executeShellCommand("wm dismiss-keyguard")
    executeShellCommand("logcat -b main -b system -c")
}

/**
 * Blocks until the platform logs `Fully drawn` for [TARGET_PACKAGE], so the measure block is still
 * running when `reportFullyDrawn()` arrives and `StartupTimingMetric` records `timeToFullDisplayMs`
 * (#85). Uses one blocking `logcat -e ... -m 1` under `timeout` instead of polling, so the wait
 * adds no CPU load to the startup being measured.
 */
internal fun MacrobenchmarkScope.awaitFullyDrawn() {
    val output = executeShellCommand(
        "timeout $FULLY_DRAWN_TIMEOUT_S logcat -b main -b system -s ActivityTaskManager:I ActivityManager:I " +
            "-e $FULLY_DRAWN_PATTERN -m 1",
    )
    assertTrue(
        "Expected '$FULLY_DRAWN_MARKER' in logcat within $FULLY_DRAWN_TIMEOUT_S s; got: '${output.trim()}'",
        output.contains(FULLY_DRAWN_MARKER),
    )
}
