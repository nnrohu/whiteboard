package com.chalkmate.benchmarks

import android.net.Uri
import android.os.ParcelFileDescriptor
import android.os.SystemClock
import android.view.accessibility.AccessibilityNodeInfo
import androidx.benchmark.macro.MacrobenchmarkScope
import androidx.test.platform.app.InstrumentationRegistry
import androidx.test.uiautomator.UiObject2
import androidx.test.uiautomator.children
import org.junit.Assert.assertTrue
import org.junit.Assert.fail

internal const val TARGET_PACKAGE: String = "com.advik.whiteboard"
internal const val BENCHMARK_ITERATIONS: Int = 5
internal const val STARTUP_BENCHMARK_ITERATIONS: Int = 10
internal const val TOOL_PEN: String = "Pen"
internal const val TOOL_HIGHLIGHTER: String = "Highlighter"
internal const val EXPECTED_SEEDED_STROKES: Int = 1_000

private const val SEED_AUTHORITY: String = "com.advik.whiteboard.benchmark.seed"
private const val METHOD_SEED: String = "seed"
private const val KEY_OP_COUNT: String = "opCount"
private const val KEY_STROKE_COUNT: String = "strokeCount"
private const val EXPECTED_SEEDED_OPS: Int = 1_001

private const val PROFILE_SKIP_COMMAND: String =
    "am broadcast -a androidx.profileinstaller.action.SKIP_FILE " +
        "-e EXTRA_SKIP_FILE_OPERATION WRITE_SKIP_FILE " +
        "com.advik.whiteboard/androidx.profileinstaller.ProfileInstallReceiver"

private const val UI_TIMEOUT_MS: Long = 10_000L
private const val FAST_PROBE_MS: Long = 300L
private const val POLL_INTERVAL_MS: Long = 50L
private const val STROKE_START_X: Float = 0.15f
private const val STROKE_END_X: Float = 0.85f
private const val STROKE_BASE_Y: Float = 0.20f
private const val STROKE_STEP_Y: Float = 0.16f
private const val STROKE_DELTA_Y: Float = 0.08f
private const val STROKE_ITER_SHIFT_Y: Float = 0.02f
private const val ITER_SHIFT_MOD: Int = 2
private const val STROKES_PER_ITERATION: Int = 4
private const val STROKE_STEPS: Int = 40

private val SEED_PROVIDER_URI: Uri = Uri.Builder()
    .scheme("content")
    .authority(SEED_AUTHORITY)
    .build()

internal fun MacrobenchmarkScope.resetToCleanBoard(skipProfileInstall: Boolean = true) {
    killProcess()
    executeShellCommand("pm clear $TARGET_PACKAGE")
    if (skipProfileInstall) {
        executeShellCommand(PROFILE_SKIP_COMMAND)
    }
    killProcess()
}

internal fun MacrobenchmarkScope.primeEmptyBoard(skipProfileInstall: Boolean = true) {
    resetToCleanBoard(skipProfileInstall = skipProfileInstall)
    startActivityAndWait()
    waitForPage(pageNumber = 1, pageCount = 1, itemCount = 0)
    device.waitForIdle()
}

internal fun MacrobenchmarkScope.prepareDrawingBoard(toolLabel: String) {
    val isPageNode: AccessibilityNodeInfo.() -> Boolean = {
        contentDescription?.toString()?.let { it.startsWith("Page ") && it.contains(" item") } == true
    }
    if (iteration == null || iteration == 0) {
        resetToCleanBoard()
        startActivityAndWait()
        waitForPage(pageNumber = 1, pageCount = 1, itemCount = 0)
    } else if (onElementOrNull(timeoutMs = FAST_PROBE_MS, block = isPageNode) == null) {
        startActivityAndWait()
        onElement(timeoutMs = UI_TIMEOUT_MS, block = isPageNode)
    }
    ensureToolSelected(toolLabel)
    device.waitForIdle()
}

internal fun MacrobenchmarkScope.drawBoardStrokes() {
    val isPageNode: AccessibilityNodeInfo.() -> Boolean = {
        contentDescription?.toString()?.let { it.startsWith("Page ") && it.contains(" item") } == true
    }
    val pageArea: UiObject2 = onElement(timeoutMs = UI_TIMEOUT_MS, block = isPageNode)
    val startItems = parsePageItemCount(pageArea.contentDescription)
    check(startItems >= 0) { "Unable to parse item count from '${pageArea.contentDescription}'" }
    val bounds = pageArea.visibleBounds
    val iterShift = ((iteration ?: 0) % ITER_SHIFT_MOD) * STROKE_ITER_SHIFT_Y

    repeat(STROKES_PER_ITERATION) { index ->
        val yStart = bounds.top + (bounds.height() * (STROKE_BASE_Y + index * STROKE_STEP_Y + iterShift)).toInt()
        val yEnd = yStart + (bounds.height() * STROKE_DELTA_Y).toInt()
        val xStart = bounds.left + (bounds.width() * STROKE_START_X).toInt()
        val xEnd = bounds.left + (bounds.width() * STROKE_END_X).toInt()
        assertTrue("Stroke swipe rejected inside $bounds", device.swipe(xStart, yStart, xEnd, yEnd, STROKE_STEPS))
    }

    val expectedItems = startItems + STROKES_PER_ITERATION
    assertTrue(
        "Expected at least $expectedItems items after drawing $STROKES_PER_ITERATION strokes",
        awaitCondition(UI_TIMEOUT_MS) {
            val desc = onElementOrNull(timeoutMs = FAST_PROBE_MS, block = isPageNode)?.contentDescription
            parsePageItemCount(desc) >= expectedItems
        },
    )
    device.waitForIdle()
}

internal fun seedThousandStrokeBoard() {
    val resolver = InstrumentationRegistry.getInstrumentation().targetContext.contentResolver
    val result = requireNotNull(resolver.call(SEED_PROVIDER_URI, METHOD_SEED, null, null)) {
        "BenchmarkSeedProvider returned null bundle for $SEED_PROVIDER_URI"
    }
    val strokeCount = result.getInt(KEY_STROKE_COUNT)
    val opCount = result.getInt(KEY_OP_COUNT)
    check(strokeCount == EXPECTED_SEEDED_STROKES) {
        "Expected $EXPECTED_SEEDED_STROKES seeded strokes, got $strokeCount"
    }
    check(opCount == EXPECTED_SEEDED_OPS) {
        "Expected $EXPECTED_SEEDED_OPS seeded ops, got $opCount"
    }
}

internal fun MacrobenchmarkScope.waitForPage(pageNumber: Int, pageCount: Int, itemCount: Int) {
    val suffix = if (itemCount == 1) "item" else "items"
    val expectedDescription = "Page $pageNumber of $pageCount, $itemCount $suffix"
    val pageArea = onElementOrNull(timeoutMs = UI_TIMEOUT_MS) {
        contentDescription?.toString() == expectedDescription
    }
    if (pageArea == null) {
        // Say what is on screen instead, so a flaky miss (#85, iter006) can be diagnosed from the report.
        val actual = onElementOrNull(timeoutMs = FAST_PROBE_MS) {
            contentDescription?.toString()?.startsWith("Page ") == true
        }?.contentDescription
        fail(
            "Expected page area description '$expectedDescription' but found " +
                (actual?.let { "'$it'" } ?: "no page area") +
                " (foreground package: ${device.currentPackageName})",
        )
    }
}

private fun MacrobenchmarkScope.ensureToolSelected(toolLabel: String) {
    val hasLabel: AccessibilityNodeInfo.() -> Boolean = {
        listOf(this).plus(children()).any { it.contentDescription?.toString() == toolLabel }
    }
    onElement(timeoutMs = UI_TIMEOUT_MS) { isCheckable && hasLabel() }.also { button ->
        if (!button.isChecked) button.click()
    }
    assertTrue(
        "Expected tool '$toolLabel' selected",
        awaitCondition(UI_TIMEOUT_MS) {
            onElementOrNull(timeoutMs = FAST_PROBE_MS) { isCheckable && hasLabel() }?.isChecked == true
        },
    )
}

/** Runs [command] as the shell user. No shell parses it: arguments are split on spaces, with no quoting. */
internal fun MacrobenchmarkScope.executeShellCommand(command: String): String =
    ParcelFileDescriptor.AutoCloseInputStream(uiAutomation.executeShellCommand(command))
        .bufferedReader()
        .use { it.readText() }

private fun parsePageItemCount(description: String?): Int {
    val afterComma = description?.substringAfter(", ", missingDelimiterValue = "") ?: return -1
    return afterComma.substringBefore(' ').toIntOrNull() ?: -1
}

private inline fun awaitCondition(timeoutMs: Long, condition: () -> Boolean): Boolean {
    val deadline = SystemClock.uptimeMillis() + timeoutMs
    while (SystemClock.uptimeMillis() < deadline) {
        if (condition()) return true
        SystemClock.sleep(POLL_INTERVAL_MS)
    }
    return condition()
}
