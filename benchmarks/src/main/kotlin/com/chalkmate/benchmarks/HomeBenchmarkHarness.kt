package com.chalkmate.benchmarks

import android.net.Uri
import android.os.SystemClock
import android.view.accessibility.AccessibilityNodeInfo
import androidx.benchmark.macro.MacrobenchmarkScope
import androidx.test.platform.app.InstrumentationRegistry
import org.junit.Assert.assertTrue

internal const val EXPECTED_HOME_BOARD_COUNT: Int = 50

private const val SEED_AUTHORITY: String = "com.advik.whiteboard.benchmark.seed"
private const val METHOD_SEED_BOARDS: String = "seed_boards"
private const val KEY_BOARD_COUNT: String = "boardCount"
private const val KEY_OP_COUNT: String = "opCount"
private const val KEY_STROKE_COUNT: String = "strokeCount"
private const val EXPECTED_HOME_OPS: Int = 1_100
private const val EXPECTED_HOME_STROKES: Int = 1_000
private const val HOME_UI_TIMEOUT_MS: Long = 10_000L
private const val TTI_FAST_PROBE_MS: Long = 300L
private const val TTI_POLL_INTERVAL_MS: Long = 50L
private const val TTI_STROKE_START_X: Float = 0.15f
private const val TTI_STROKE_END_X: Float = 0.85f
private const val TTI_STROKE_Y: Float = 0.25f
private const val TTI_STROKE_STEPS: Int = 8

private val HOME_SEED_PROVIDER_URI: Uri = Uri.Builder()
    .scheme("content")
    .authority(SEED_AUTHORITY)
    .build()

internal fun seedFiftyBoards() {
    val resolver = InstrumentationRegistry.getInstrumentation().targetContext.contentResolver
    val result = requireNotNull(resolver.call(HOME_SEED_PROVIDER_URI, METHOD_SEED_BOARDS, null, null)) {
        "BenchmarkSeedProvider returned null bundle for $METHOD_SEED_BOARDS"
    }
    val boardCount = result.getInt(KEY_BOARD_COUNT)
    val strokeCount = result.getInt(KEY_STROKE_COUNT)
    val opCount = result.getInt(KEY_OP_COUNT)
    check(boardCount == EXPECTED_HOME_BOARD_COUNT) {
        "Expected $EXPECTED_HOME_BOARD_COUNT boards, got $boardCount"
    }
    check(strokeCount == EXPECTED_HOME_STROKES) {
        "Expected $EXPECTED_HOME_STROKES total strokes, got $strokeCount"
    }
    check(opCount == EXPECTED_HOME_OPS) {
        "Expected $EXPECTED_HOME_OPS total ops, got $opCount"
    }
}

internal fun MacrobenchmarkScope.waitForHomeBoardsScreen() {
    val hasTitle = onElementOrNull(timeoutMs = HOME_UI_TIMEOUT_MS) { text?.toString() == "Boards" } != null
    val hasBoard = onElementOrNull(timeoutMs = HOME_UI_TIMEOUT_MS) {
        contentDescription?.toString()?.contains(", edited ") == true
    } != null
    assertTrue("Expected Home 'Boards' title on screen (foreground: ${device.currentPackageName})", hasTitle)
    assertTrue("Expected at least one board summary item on Home screen", hasBoard)
}

internal fun MacrobenchmarkScope.measureStrokeAcceptedAfterLaunch(expectedBefore: Int): Long {
    val isPageNode: AccessibilityNodeInfo.() -> Boolean = {
        contentDescription?.toString()?.let { it.startsWith("Page ") && it.contains(" item") } == true
    }
    val startMs = SystemClock.uptimeMillis()
    val pageArea = onElement(timeoutMs = HOME_UI_TIMEOUT_MS, block = isPageNode)
    val bounds = pageArea.visibleBounds
    val y = bounds.top + (bounds.height() * TTI_STROKE_Y).toInt()
    val xStart = bounds.left + (bounds.width() * TTI_STROKE_START_X).toInt()
    val xEnd = bounds.left + (bounds.width() * TTI_STROKE_END_X).toInt()
    var acceptedMs = -1L
    val deadline = startMs + HOME_UI_TIMEOUT_MS
    while (SystemClock.uptimeMillis() < deadline) {
        device.swipe(xStart, y, xEnd, y, TTI_STROKE_STEPS)
        val desc = onElementOrNull(timeoutMs = TTI_FAST_PROBE_MS, block = isPageNode)?.contentDescription
        val count = desc?.substringAfter(", ", "")?.substringBefore(' ')?.toIntOrNull() ?: -1
        if (count > expectedBefore) {
            acceptedMs = SystemClock.uptimeMillis() - startMs
            break
        }
        SystemClock.sleep(TTI_POLL_INTERVAL_MS)
    }
    assertTrue("Page did not accept a stroke within $HOME_UI_TIMEOUT_MS ms", acceptedMs >= 0L)
    return acceptedMs
}
