package com.chalkmate.e2e

import android.graphics.Rect
import android.os.ParcelFileDescriptor
import android.os.SystemClock
import android.view.InputDevice
import android.view.MotionEvent
import android.view.accessibility.AccessibilityNodeInfo
import androidx.test.uiautomator.By
import androidx.test.uiautomator.Direction
import androidx.test.uiautomator.UiAutomatorTestScope
import androidx.test.uiautomator.UiObject2
import androidx.test.uiautomator.Until
import androidx.test.uiautomator.children
import androidx.test.uiautomator.textAsString
import androidx.test.uiautomator.uiAutomator
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue

internal object BoardLabels {
    const val TARGET_PACKAGE = "com.advik.whiteboard"
    const val MAIN_ACTIVITY = "com.chalkmate.app.MainActivity"
    const val TOOL_PEN = "Pen"
    const val TOOL_HIGHLIGHTER = "Highlighter"
    const val TOOL_ERASER = "Eraser"
    const val TOOL_STYLUS_ONLY = "Stylus only"
    const val STYLUS_ONLY_HINT = "Stylus only is on"
    const val ACTION_UNDO = "Undo"
    const val ACTION_REDO = "Redo"
    const val PAGE_PREVIOUS = "Previous page"
    const val PAGE_NEXT = "Next page"
    const val COLOR_BLUE = "Blue"
    const val COLOR_PINK = "Pink"

    fun deletePageLabel(pageNumber: Int): String = "Delete page $pageNumber"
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

@Suppress("TooManyFunctions")
internal class BoardE2eDriver(val scope: UiAutomatorTestScope) {
    fun launchCleanBoard() {
        runShellCommand(scope, "am force-stop ${BoardLabels.TARGET_PACKAGE}")
        runShellCommand(scope, "pm clear ${BoardLabels.TARGET_PACKAGE}")
        scope.device.pressHome()
        scope.device.waitForIdle()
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
        drawStrokeBetween(
            x1Fraction = STROKE_START_X,
            y1Fraction = yFraction,
            x2Fraction = STROKE_END_X,
            y2Fraction = yFraction,
            expectedItemsAfter = expectedItemsAfter,
            pageNumber = pageNumber,
            pageCount = pageCount,
        )
    }

    @Suppress("LongParameterList")
    fun drawStrokeBetween(
        x1Fraction: Float,
        y1Fraction: Float,
        x2Fraction: Float,
        y2Fraction: Float,
        expectedItemsAfter: Int,
        pageNumber: Int = 1,
        pageCount: Int = 1,
    ) {
        val b = pageBounds()
        val x1 = b.left + (b.width() * x1Fraction).toInt()
        val y1 = b.top + (b.height() * y1Fraction).toInt()
        val x2 = b.left + (b.width() * x2Fraction).toInt()
        val y2 = b.top + (b.height() * y2Fraction).toInt()
        assertTrue("Swipe rejected on $b", scope.device.swipe(x1, y1, x2, y2, STROKE_STEPS))
        waitForPage(pageNumber, pageCount, expectedItemsAfter)
        assertActionEnabled(BoardLabels.ACTION_UNDO, expectedEnabled = true)
    }

    @Suppress("LongParameterList")
    fun eraseAcross(
        yFraction: Float,
        xStartFraction: Float = ERASE_START_X,
        xEndFraction: Float = ERASE_END_X,
        expectedItemsAfter: Int,
        pageNumber: Int = 1,
        pageCount: Int = 1,
    ) {
        val b = pageBounds()
        val y = b.top + (b.height() * yFraction).toInt()
        val x1 = b.left + (b.width() * xStartFraction).toInt()
        val x2 = b.left + (b.width() * xEndFraction).toInt()
        assertTrue("Eraser swipe rejected on $b", scope.device.swipe(x1, y, x2, y, ERASE_STEPS))
        waitForPage(pageNumber, pageCount, expectedItemsAfter)
    }

    @Suppress("LongParameterList")
    fun injectPointerGesture(
        toolType: Int,
        x1Fraction: Float,
        y1Fraction: Float,
        x2Fraction: Float,
        y2Fraction: Float,
        steps: Int = STROKE_STEPS,
    ) {
        val b = pageBounds()
        val x1 = b.left + b.width() * x1Fraction
        val y1 = b.top + b.height() * y1Fraction
        val x2 = b.left + b.width() * x2Fraction
        val y2 = b.top + b.height() * y2Fraction
        val source = pointerSourceFor(toolType)
        val downTime = SystemClock.uptimeMillis()

        dispatchPointerEvent(downTime, downTime, MotionEvent.ACTION_DOWN, toolType, source, x1, y1)
        for (step in 1..steps) {
            SystemClock.sleep(POINTER_STEP_MS)
            val fraction = step.toFloat() / steps.toFloat()
            val x = x1 + (x2 - x1) * fraction
            val y = y1 + (y2 - y1) * fraction
            dispatchPointerEvent(downTime, SystemClock.uptimeMillis(), MotionEvent.ACTION_MOVE, toolType, source, x, y)
        }
        SystemClock.sleep(POINTER_STEP_MS)
        dispatchPointerEvent(downTime, SystemClock.uptimeMillis(), MotionEvent.ACTION_UP, toolType, source, x2, y2)
    }

    fun assertPageItemCountUnchanged(
        pageNumber: Int,
        pageCount: Int,
        expectedItemCount: Int,
        settleMs: Long = ITEM_UNCHANGED_SETTLE_MS,
    ) {
        val expectedDesc = pageDescription(pageNumber, pageCount, expectedItemCount)
        val changed = awaitCondition(settleMs) {
            val current = scope.onElementOrNull(timeoutMs = FAST_PROBE_MS) {
                contentDescription?.toString()?.let { it.startsWith("Page ") && it.contains(" item") } == true
            }?.contentDescription
            current != null && current != expectedDesc
        }
        assertFalse("Expected item count to stay at '$expectedDesc'", changed)
        waitForPage(pageNumber, pageCount, expectedItemCount)
    }

    fun toggleStylusOnly(expectedOn: Boolean) {
        val toggle = findStylusOnlyToggle()
        if (toggle.isChecked != expectedOn) {
            toggle.click()
        }
        assertStylusOnly(expectedOn)
    }

    fun assertStylusOnly(expectedOn: Boolean) = assertTrue(
        "Expected '${BoardLabels.TOOL_STYLUS_ONLY}' checked=$expectedOn",
        awaitCondition(UI_TIMEOUT_MS) {
            findStylusOnlyToggleOrNull()?.isChecked == expectedOn
        },
    )

    fun assertHintVisible(text: String) = assertNotNull(
        "Expected hint '$text'",
        scope.onElementOrNull(timeoutMs = UI_TIMEOUT_MS) { textAsString() == text },
    )

    fun deleteCurrentPage(pageNumber: Int) = clickAction(BoardLabels.deletePageLabel(pageNumber))

    fun waitForDeletePageEnabled(pageNumber: Int, expectedEnabled: Boolean) =
        assertActionEnabled(BoardLabels.deletePageLabel(pageNumber), expectedEnabled = expectedEnabled)

    fun readSystemSetting(key: String): String = runShellCommand(scope, "settings get system $key").trim()

    fun setLockedRotation(userRotation: Int) {
        runShellCommand(scope, "settings put system accelerometer_rotation 0")
        runShellCommand(scope, "settings put system user_rotation $userRotation")
        val settled = awaitCondition(UI_TIMEOUT_MS) { scope.device.displayRotation == userRotation }
        assertTrue("Display rotation did not settle to $userRotation", settled)
        scope.device.waitForIdle()
        SystemClock.sleep(ROTATION_SETTLE_MS)
    }

    fun shell(command: String): String = runShellCommand(scope, command)

    fun pageBoundsRect(): Rect = pageBounds()

    fun restoreRotationSettings(accelerometerRotation: String, userRotation: String) {
        restoreSystemSetting("accelerometer_rotation", accelerometerRotation)
        restoreSystemSetting("user_rotation", userRotation)
        scope.device.waitForIdle()
    }

    fun selectTool(label: String) {
        val findTool: () -> UiObject2? = {
            scope.onElementOrNull(timeoutMs = SCROLL_PROBE_MS) { isCheckable && hasDesc(label) }
        }
        val tool = findTool() ?: scrollAnyContainerFor(findTool)
            ?: scope.onElement(timeoutMs = UI_TIMEOUT_MS) { isCheckable && hasDesc(label) }
        if (!tool.isChecked) tool.click()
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
            val findColorButton: () -> UiObject2? = {
                scope.onElementOrNull(timeoutMs = SCROLL_PROBE_MS) {
                    isClickable && hasDesc(COLOR_PREFIX, prefix = true)
                }
            }
            val colorBtn = findColorButton() ?: scrollAnyContainerFor(findColorButton)
                ?: scope.onElement(timeoutMs = UI_TIMEOUT_MS) {
                    isClickable && hasDesc(COLOR_PREFIX, prefix = true)
                }
            colorBtn.click()
            // On compact layouts the swatches live in a popup, which is its own window: search all windows.
            val swatch = scope.device.wait(Until.findObject(By.checkable(true).desc(colorName)), UI_TIMEOUT_MS)
            assertNotNull("Expected swatch '$colorName' in the palette popup", swatch)
            swatch.click()
        }
        assertColorSelected(colorName)
    }

    fun assertColorSelected(colorName: String) {
        val findSelected: () -> UiObject2? = {
            scope.onElementOrNull(timeoutMs = FAST_PROBE_MS) { isCheckable && hasDesc(colorName) }
                ?.takeIf(UiObject2::isChecked)
                ?: scope.onElementOrNull(timeoutMs = FAST_PROBE_MS) { hasDesc("$COLOR_PREFIX$colorName") }
        }
        assertNotNull(
            "Expected colour '$colorName' selected",
            findSelected() ?: scrollAnyContainerFor(findSelected),
        )
    }

    fun clickAction(label: String) = findActionButton(label, expectedEnabled = true).click()

    fun assertActionEnabled(label: String, expectedEnabled: Boolean) = assertNotNull(
        "Expected action '$label' enabled=$expectedEnabled",
        findActionButtonOrNull(label, expectedEnabled = expectedEnabled),
    )

    private fun findActionButton(label: String, expectedEnabled: Boolean): UiObject2 =
        findActionButtonOrNull(label, expectedEnabled = expectedEnabled)
            ?: scope.onElement(timeoutMs = UI_TIMEOUT_MS) {
                isClickable && hasDesc(label) && isEnabled == expectedEnabled
            }

    private fun findActionButtonOrNull(label: String, expectedEnabled: Boolean): UiObject2? {
        val quickProbe: () -> UiObject2? = {
            scope.onElementOrNull(timeoutMs = SCROLL_PROBE_MS) {
                isClickable && hasDesc(label) && isEnabled == expectedEnabled
            }
        }
        return quickProbe() ?: scrollAnyContainerFor(quickProbe)
    }

    private fun scrollAnyContainerFor(probe: () -> UiObject2?): UiObject2? =
        scope.device.findObjects(By.scrollable(true)).firstNotNullOfOrNull { container ->
            // On compact phones (360-411 dp), toolbar/page-bar buttons (Undo/Redo/Zoom/Colour) can scroll off-screen.
            val bounds = container.visibleBounds
            val dirs = if (bounds.height() > bounds.width()) {
                listOf(Direction.DOWN, Direction.UP)
            } else {
                listOf(Direction.RIGHT, Direction.LEFT)
            }
            dirs.firstNotNullOfOrNull { dir -> scrollContainerFor(container, dir, probe) }
        }

    private fun scrollContainerFor(container: UiObject2, direction: Direction, probe: () -> UiObject2?): UiObject2? {
        var found: UiObject2? = null
        var canScroll = true
        var attempts = 0
        while (found == null && canScroll && attempts < MAX_ACTION_SCROLLS) {
            canScroll = container.scroll(direction, SCROLL_PERCENT)
            scope.device.waitForIdle()
            found = probe()
            attempts++
        }
        return found
    }

    fun waitForPage(pageNumber: Int, pageCount: Int, itemCount: Int) {
        val counter = "Page $pageNumber of $pageCount"
        assertNotNull("Expected '$counter'", scope.onElementOrNull(UI_TIMEOUT_MS) { textAsString() == counter })
        val desc = pageDescription(pageNumber, pageCount, itemCount)
        assertNotNull(
            "Expected '$desc'",
            scope.onElementOrNull(UI_TIMEOUT_MS) { contentDescription?.toString() == desc },
        )
    }

    private fun pageBounds(): Rect = scope.onElement(timeoutMs = UI_TIMEOUT_MS) {
        contentDescription?.toString()?.let { it.startsWith("Page ") && it.contains(" item") } == true
    }.visibleBounds

    private fun findStylusOnlyToggle(): UiObject2 {
        val found = findStylusOnlyToggleOrNull() ?: scope.device.findObjects(By.scrollable(true))
            .firstNotNullOfOrNull { container ->
                // On compact layouts the toolbar scrolls horizontally or vertically; probe scrollables.
                container.scroll(Direction.RIGHT, SCROLL_PERCENT)
                findStylusOnlyToggleOrNull() ?: run {
                    container.scroll(Direction.DOWN, SCROLL_PERCENT)
                    findStylusOnlyToggleOrNull()
                }
            }
        return found ?: scope.onElement(timeoutMs = UI_TIMEOUT_MS) {
            isCheckable && hasDesc(BoardLabels.TOOL_STYLUS_ONLY)
        }
    }

    private fun findStylusOnlyToggleOrNull(): UiObject2? = scope.onElementOrNull(timeoutMs = FAST_PROBE_MS) {
        isCheckable && hasDesc(BoardLabels.TOOL_STYLUS_ONLY)
    }

    @Suppress("LongParameterList")
    private fun dispatchPointerEvent(
        downTime: Long,
        eventTime: Long,
        action: Int,
        toolType: Int,
        source: Int,
        x: Float,
        y: Float,
    ) {
        val props = arrayOf(
            MotionEvent.PointerProperties().apply {
                id = 0
                this.toolType = toolType
            },
        )
        val coords = arrayOf(
            MotionEvent.PointerCoords().apply {
                this.x = x
                this.y = y
                pressure = 1f
                size = 1f
            },
        )
        val buttonState = if (toolType == MotionEvent.TOOL_TYPE_MOUSE && action != MotionEvent.ACTION_UP) {
            MotionEvent.BUTTON_PRIMARY
        } else {
            0
        }
        val event = MotionEvent.obtain(
            downTime,
            eventTime,
            action,
            1,
            props,
            coords,
            0,
            buttonState,
            1f,
            1f,
            0,
            0,
            source,
            0,
        )
        try {
            assertTrue(
                "Injected pointer event rejected for toolType=$toolType action=$action",
                scope.uiAutomation.injectInputEvent(event, true),
            )
        } finally {
            event.recycle()
        }
    }

    private fun restoreSystemSetting(key: String, value: String) {
        if (value == "null" || value.isEmpty()) {
            runShellCommand(scope, "settings delete system $key")
        } else {
            runShellCommand(scope, "settings put system $key $value")
        }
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
        const val ROTATION_SETTLE_MS = 500L
        const val ITEM_UNCHANGED_SETTLE_MS = 1_000L
        const val POINTER_STEP_MS = 16L
        const val FAST_PROBE_MS = 400L
        const val SCROLL_PROBE_MS = 400L
        const val STROKE_START_X = 0.25f
        const val STROKE_END_X = 0.75f
        const val ERASE_START_X = 0.10f
        const val ERASE_END_X = 0.90f
        const val STROKE_STEPS = 12
        const val ERASE_STEPS = 20
        const val SCROLL_PERCENT = 0.8f
        const val MAX_ACTION_SCROLLS = 6
        const val COLOR_PREFIX = "Colour: "

        fun pageDescription(pageNumber: Int, pageCount: Int, itemCount: Int): String =
            "Page $pageNumber of $pageCount, $itemCount ${if (itemCount == 1) "item" else "items"}"

        fun pointerSourceFor(toolType: Int): Int = when (toolType) {
            MotionEvent.TOOL_TYPE_STYLUS, MotionEvent.TOOL_TYPE_ERASER -> InputDevice.SOURCE_STYLUS
            MotionEvent.TOOL_TYPE_MOUSE -> InputDevice.SOURCE_MOUSE
            else -> InputDevice.SOURCE_TOUCHSCREEN
        }

        fun AccessibilityNodeInfo.hasDesc(label: String, prefix: Boolean = false): Boolean =
            listOf(this).plus(children()).any { node ->
                node.contentDescription?.toString()?.let { if (prefix) it.startsWith(label) else it == label } == true
            }
    }
}
