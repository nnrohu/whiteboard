package com.chalkmate.e2e

import android.os.ParcelFileDescriptor
import android.os.SystemClock
import androidx.test.uiautomator.By
import androidx.test.uiautomator.UiAutomatorTestScope
import androidx.test.uiautomator.UiObject2
import androidx.test.uiautomator.Until
import androidx.test.uiautomator.textAsString
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue

internal object HomeLabels {
    const val ALL_BOARDS = "All boards"
    const val BOARDS_TITLE = "Boards"
    const val NEW_BOARD = "New board"
    const val MORE_OPTIONS = "More options"
    const val RENAME = "Rename"
    const val DELETE = "Delete"
    const val CANCEL = "Cancel"
    const val SAVE = "Save"
    const val NO_BOARDS_YET = "No boards yet"
    const val EDITED_TODAY_PREFIX = "Edited today, "
    const val EDITED_SPOKEN_TOKEN = ", edited "
}

private const val HOME_UI_TIMEOUT_MS = 10_000L
private const val HOME_SHORT_TIMEOUT_MS = 1_500L
private const val HOME_STOP_TIMEOUT_MS = 5_000L
private const val HOME_FLUSH_MS = 500L
private const val HOME_POLL_MS = 100L

internal fun BoardE2eDriver.goToAllBoards(scope: UiAutomatorTestScope) {
    clickAction(HomeLabels.ALL_BOARDS)
    waitForHomeScreen(scope)
}

internal fun waitForHomeScreen(scope: UiAutomatorTestScope) {
    val title = scope.device.wait(Until.findObject(By.text(HomeLabels.BOARDS_TITLE)), HOME_UI_TIMEOUT_MS)
    assertNotNull("Expected Home '${HomeLabels.BOARDS_TITLE}' title", title)
}

internal fun tapNewBoard(scope: UiAutomatorTestScope) {
    val button = scope.device.wait(Until.findObject(By.text(HomeLabels.NEW_BOARD)), HOME_UI_TIMEOUT_MS)
    assertNotNull("Expected '${HomeLabels.NEW_BOARD}' button", button)
    button.click()
    assertNotNull(
        "Expected board screen after tapping '${HomeLabels.NEW_BOARD}'",
        scope.device.wait(Until.findObject(By.desc(HomeLabels.ALL_BOARDS)), HOME_UI_TIMEOUT_MS),
    )
}

internal fun waitForBoardItems(scope: UiAutomatorTestScope, minCount: Int): List<UiObject2> {
    var items: List<UiObject2> = emptyList()
    val deadline = SystemClock.uptimeMillis() + HOME_UI_TIMEOUT_MS
    while (SystemClock.uptimeMillis() < deadline) {
        items = scope.device.findObjects(By.descContains(HomeLabels.EDITED_SPOKEN_TOKEN))
        if (items.size >= minCount) return items
        SystemClock.sleep(HOME_POLL_MS)
    }
    assertTrue("Expected at least $minCount board items, found ${items.size}", items.size >= minCount)
    return items
}

internal fun renameBoardAt(scope: UiAutomatorTestScope, index: Int, newTitle: String) {
    val moreButtons = scope.device.wait(Until.findObjects(By.desc(HomeLabels.MORE_OPTIONS)), HOME_UI_TIMEOUT_MS)
    assertTrue("Expected 'More options' button at index $index (found ${moreButtons.size})", index < moreButtons.size)
    moreButtons[index].click()
    val renameItem = scope.device.wait(Until.findObject(By.text(HomeLabels.RENAME)), HOME_UI_TIMEOUT_MS)
    assertNotNull("Expected '${HomeLabels.RENAME}' menu item", renameItem)
    renameItem.click()

    val field = scope.device.wait(Until.findObject(By.clazz("android.widget.EditText")), HOME_UI_TIMEOUT_MS)
    assertNotNull("Expected rename title text field", field)
    field.clear()
    field.text = newTitle
    val saveButton = scope.device.wait(Until.findObject(By.text(HomeLabels.SAVE).enabled(true)), HOME_UI_TIMEOUT_MS)
    assertNotNull("Expected enabled '${HomeLabels.SAVE}' button", saveButton)
    saveButton.click()
}

internal fun deleteBoardAt(scope: UiAutomatorTestScope, index: Int) {
    val moreButtons = scope.device.wait(Until.findObjects(By.desc(HomeLabels.MORE_OPTIONS)), HOME_UI_TIMEOUT_MS)
    assertTrue("Expected 'More options' button at index $index (found ${moreButtons.size})", index < moreButtons.size)
    moreButtons[index].click()
    val deleteMenuItem = scope.device.wait(Until.findObject(By.text(HomeLabels.DELETE)), HOME_UI_TIMEOUT_MS)
    assertNotNull("Expected '${HomeLabels.DELETE}' menu item", deleteMenuItem)
    deleteMenuItem.click()

    scope.device.wait(Until.hasObject(By.text(HomeLabels.CANCEL)), HOME_UI_TIMEOUT_MS)
    val confirmButton = try {
        scope.device.wait(Until.findObject(By.text(HomeLabels.DELETE)), HOME_UI_TIMEOUT_MS)
            ?.also { it.click() }
    } catch (_: androidx.test.uiautomator.StaleObjectException) {
        scope.device.wait(Until.findObject(By.text(HomeLabels.DELETE)), HOME_UI_TIMEOUT_MS)
            ?.also { it.click() }
    }
    assertNotNull("Expected confirm '${HomeLabels.DELETE}' button", confirmButton)
}

internal fun assertFirstBoardHas(scope: UiAutomatorTestScope, expectedPageCountText: String) {
    val firstItem = waitForBoardItems(scope, minCount = 1).first()
    val desc = firstItem.contentDescription.orEmpty()
    assertTrue("Expected first board '$desc' to contain '$expectedPageCountText'", expectedPageCountText in desc)
    val editedVisible = scope.device.wait(
        Until.hasObject(By.textStartsWith(HomeLabels.EDITED_TODAY_PREFIX)),
        HOME_UI_TIMEOUT_MS,
    )
    assertTrue("Expected '${HomeLabels.EDITED_TODAY_PREFIX}...' on Home screen", editedVisible)
}

internal fun assertBoardAbsent(scope: UiAutomatorTestScope, title: String) {
    scope.device.waitForIdle()
    assertNull(
        "Expected deleted board '$title' to be absent",
        scope.device.wait(Until.findObject(By.text(title)), HOME_SHORT_TIMEOUT_MS),
    )
}

internal fun forceStopAndRelaunchRaw(scope: UiAutomatorTestScope) {
    scope.device.waitForIdle()
    SystemClock.sleep(HOME_FLUSH_MS)
    runHomeShell(scope, "am force-stop ${BoardLabels.TARGET_PACKAGE}")
    val deadline = SystemClock.uptimeMillis() + HOME_STOP_TIMEOUT_MS
    while (SystemClock.uptimeMillis() < deadline) {
        if (runHomeShell(scope, "pidof ${BoardLabels.TARGET_PACKAGE}").trim().isEmpty()) break
        SystemClock.sleep(HOME_POLL_MS)
    }
    assertEquals("", runHomeShell(scope, "pidof ${BoardLabels.TARGET_PACKAGE}").trim())
    val component = "${BoardLabels.TARGET_PACKAGE}/${BoardLabels.MAIN_ACTIVITY}"
    runHomeShell(scope, "am start -W -a android.intent.action.MAIN -c android.intent.category.LAUNCHER -n $component")
    assertTrue(
        "App not visible after relaunch",
        scope.waitForAppToBeVisible(BoardLabels.TARGET_PACKAGE, HOME_UI_TIMEOUT_MS),
    )
}

internal fun UiAutomatorTestScope.assertTextPresent(text: String) {
    assertNotNull(
        "Expected text '$text'",
        onElementOrNull(timeoutMs = HOME_UI_TIMEOUT_MS) { textAsString() == text },
    )
}

private fun runHomeShell(scope: UiAutomatorTestScope, command: String): String =
    ParcelFileDescriptor.AutoCloseInputStream(scope.uiAutomation.executeShellCommand(command))
        .bufferedReader().use { it.readText() }
