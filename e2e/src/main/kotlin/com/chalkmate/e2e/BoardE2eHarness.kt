package com.chalkmate.e2e

import android.os.ParcelFileDescriptor
import android.os.SystemClock
import android.view.accessibility.AccessibilityNodeInfo
import androidx.test.uiautomator.By
import androidx.test.uiautomator.UiAutomatorTestScope
import androidx.test.uiautomator.Until
import androidx.test.uiautomator.children
import androidx.test.uiautomator.textAsString
import androidx.test.uiautomator.uiAutomator
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue

internal object BoardLabels {
    const val TARGET_PACKAGE = "com.advik.whiteboard"
    const val MAIN_ACTIVITY = "com.chalkmate.app.MainActivity"
    const val TOOL_PEN = "Pen"
    const val TOOL_HIGHLIGHTER = "Highlighter"
    const val TOOL_ERASER = "Eraser"
    const val ACTION_UNDO = "Undo"
    const val ACTION_REDO = "Redo"
    const val PAGE_PREVIOUS = "Previous page"
    const val PAGE_NEXT = "Next page"
    const val COLOR_BLUE = "Blue"
    const val COLOR_PINK = "Pink"
}

internal fun runCleanBoardSession(block: BoardE2eDriver.() -> Unit) = uiAutomator {
    val watcher = "chalkmate_e2e_anr"
    device.registerWatcher(watcher) {
        device.findObject(By.res("android", "aerr_wait"))?.let {
            it.click()
            true
        } ?: false
    }
    try {
        BoardE2eDriver(this).apply {
            launchCleanBoard()
            block()
        }
    } finally {
        device.removeWatcher(watcher)
    }
}

private fun runShellCommand(scope: UiAutomatorTestScope, command: String): String =
    ParcelFileDescriptor.AutoCloseInputStream(scope.uiAutomation.executeShellCommand(command))
        .bufferedReader().use { it.readText() }

private inline fun awaitCondition(timeoutMs: Long, condition: () -> Boolean): Boolean {
    val deadline = SystemClock.uptimeMillis() + timeoutMs
    while (SystemClock.uptimeMillis() < deadline) {
        if (condition()) return true
        SystemClock.sleep(POLL_INTERVAL_MS)
    }
    return condition()
}

private const val POLL_INTERVAL_MS = 100L

internal class BoardE2eDriver(private val scope: UiAutomatorTestScope) {
    fun launchCleanBoard() {
        runShellCommand(scope, "am force-stop ${BoardLabels.TARGET_PACKAGE}")
        runShellCommand(scope, "pm clear ${BoardLabels.TARGET_PACKAGE}")
        launchMainActivity()
        waitForPage(pageNumber = 1, pageCount = 1, itemCount = 0)
        assertToolSelected(BoardLabels.TOOL_PEN)
    }

    fun forceStopAndRelaunch() {
        scope.device.waitForIdle()
        SystemClock.sleep(SETTINGS_FLUSH_MS)
        runShellCommand(scope, "am force-stop ${BoardLabels.TARGET_PACKAGE}")
        val stopped = awaitCondition(STOP_TIMEOUT_MS) {
            runShellCommand(scope, "pidof ${BoardLabels.TARGET_PACKAGE}").trim().isEmpty()
        }
        assertTrue("Target process remained running after am force-stop", stopped)
        launchMainActivity()
    }

    fun drawStroke(pageNumber: Int, pageCount: Int, expectedItemsAfter: Int, yFraction: Float) {
        val b = scope.onElement(timeoutMs = UI_TIMEOUT_MS) {
            contentDescription?.toString()?.let { it.startsWith("Page ") && it.contains(" item") } == true
        }.visibleBounds
        val y = b.top + (b.height() * yFraction).toInt()
        val x1 = b.left + (b.width() * STROKE_START_X).toInt()
        val x2 = b.left + (b.width() * STROKE_END_X).toInt()
        assertTrue("Swipe rejected on $b", scope.device.swipe(x1, y, x2, y, STROKE_STEPS))
        waitForPage(pageNumber, pageCount, expectedItemsAfter)
        assertActionEnabled(BoardLabels.ACTION_UNDO, expectedEnabled = true)
    }

    fun selectTool(label: String) {
        scope.onElement(timeoutMs = UI_TIMEOUT_MS) { isCheckable && hasDesc(label) }.also {
            if (!it.isChecked) it.click()
        }
        assertToolSelected(label)
    }

    fun assertToolSelected(label: String) = assertTrue(
        "Expected tool '$label' selected",
        awaitCondition(UI_TIMEOUT_MS) {
            scope.onElementOrNull(timeoutMs = FAST_PROBE_MS) { isCheckable && hasDesc(label) }?.isChecked == true
        },
    )

    fun selectColor(colorName: String) {
        val inline = scope.onElementOrNull(timeoutMs = FAST_PROBE_MS) { isCheckable && hasDesc(colorName) }
        if (inline != null) {
            if (!inline.isChecked) inline.click()
        } else {
            // hasDesc also matches a parent whose child has the description (the toolbar's scroll
            // container on phones); tapping that parent's centre misses the button. Match the button.
            scope.onElement(timeoutMs = UI_TIMEOUT_MS) { isClickable && hasDesc(COLOR_PREFIX, prefix = true) }.click()
            // On compact layouts the swatches live in a popup, which is its own window: search all windows.
            val swatch = scope.device.wait(Until.findObject(By.checkable(true).desc(colorName)), UI_TIMEOUT_MS)
            assertNotNull("Expected swatch '$colorName' in the palette popup", swatch)
            swatch.click()
        }
        assertColorSelected(colorName)
    }

    fun assertColorSelected(colorName: String) = assertTrue(
        "Expected colour '$colorName' selected",
        awaitCondition(UI_TIMEOUT_MS) {
            scope.onElementOrNull(timeoutMs = FAST_PROBE_MS) { isCheckable && hasDesc(colorName) }?.isChecked == true ||
                scope.onElementOrNull(timeoutMs = FAST_PROBE_MS) { hasDesc("$COLOR_PREFIX$colorName") } != null
        },
    )

    fun clickAction(label: String) =
        scope.onElement(timeoutMs = UI_TIMEOUT_MS) { isClickable && hasDesc(label) && isEnabled }.click()

    fun assertActionEnabled(label: String, expectedEnabled: Boolean) = assertNotNull(
        "Expected action '$label' enabled=$expectedEnabled",
        scope.onElementOrNull(timeoutMs = UI_TIMEOUT_MS) {
            isClickable && hasDesc(label) && isEnabled == expectedEnabled
        },
    )

    fun waitForPage(pageNumber: Int, pageCount: Int, itemCount: Int) {
        val counter = "Page $pageNumber of $pageCount"
        assertNotNull("Expected '$counter'", scope.onElementOrNull(UI_TIMEOUT_MS) { textAsString() == counter })
        val desc = "$counter, $itemCount ${if (itemCount == 1) "item" else "items"}"
        assertNotNull(
            "Expected '$desc'",
            scope.onElementOrNull(UI_TIMEOUT_MS) { contentDescription?.toString() == desc },
        )
    }

    private fun launchMainActivity() {
        val component = "${BoardLabels.TARGET_PACKAGE}/${BoardLabels.MAIN_ACTIVITY}"
        val cmd = "am start -W -a android.intent.action.MAIN -c android.intent.category.LAUNCHER -n $component"
        runShellCommand(scope, cmd)
        scope.device.findObject(By.res("android", "aerr_wait"))?.click()
        assertTrue("App not visible", scope.waitForAppToBeVisible(BoardLabels.TARGET_PACKAGE, UI_TIMEOUT_MS))
    }

    private companion object {
        const val UI_TIMEOUT_MS = 10_000L
        const val STOP_TIMEOUT_MS = 5_000L
        const val SETTINGS_FLUSH_MS = 800L
        const val FAST_PROBE_MS = 300L
        const val STROKE_START_X = 0.25f
        const val STROKE_END_X = 0.75f
        const val STROKE_STEPS = 12
        const val COLOR_PREFIX = "Colour: "

        fun AccessibilityNodeInfo.hasDesc(label: String, prefix: Boolean = false): Boolean =
            listOf(this).plus(children()).any { node ->
                node.contentDescription?.toString()?.let { if (prefix) it.startsWith(label) else it == label } == true
            }
    }
}
