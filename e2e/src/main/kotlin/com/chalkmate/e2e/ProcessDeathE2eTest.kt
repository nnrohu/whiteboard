package com.chalkmate.e2e

import android.os.ParcelFileDescriptor
import android.os.SystemClock
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.filters.LargeTest
import androidx.test.uiautomator.By
import androidx.test.uiautomator.Direction
import androidx.test.uiautomator.UiAutomatorTestScope
import androidx.test.uiautomator.Until
import androidx.test.uiautomator.uiAutomator
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Assume.assumeTrue
import org.junit.Test
import org.junit.runner.RunWith

/**
 * Real process death (`N4`): Android kills the app in the background and restores it from saved
 * state, unlike a configuration-change recreate or a force-stop.
 *
 * The check that only saved state can pass: after the restore, system back from the board shows
 * Home at the scroll position it had before the kill (`N3`). A fresh start would also reopen the
 * board (`N1`), but with Home at the top of the list.
 */
@LargeTest
@RunWith(AndroidJUnit4::class)
class ProcessDeathE2eTest {
    @Test
    fun processDeathOnBoardRestoresBackStackAndHomeScrollPosition() = uiAutomator {
        val driver = BoardE2eDriver(this)
        driver.launchCleanBoard()
        driver.goToAllBoards(this)
        renameBoardAt(this, index = 0, newTitle = ANCHOR_TITLE)
        // Wait for the dialog to close so the title matched below is the list item, not the text field.
        assertTrue(device.wait(Until.gone(By.clazz("android.widget.EditText")), WAIT_TIMEOUT_MS))
        assertNotNull(device.wait(Until.findObject(By.text(ANCHOR_TITLE)), WAIT_TIMEOUT_MS))

        // Newer boards go on top, so the anchor sinks below the first screen once Home is at the top.
        // Home keeps the anchor in view while boards are added above it (`N3`), so scroll up each time.
        var created = 0
        do {
            tapNewBoard(this)
            driver.goToAllBoards(this)
            created++
            scrollHomeToTop()
        } while (device.hasObject(By.text(ANCHOR_TITLE)) && created < MAX_EXTRA_BOARDS)
        assertNull("Anchor must start off screen to prove scroll restore", device.findObject(By.text(ANCHOR_TITLE)))

        scrollHomeUntilVisible(ANCHOR_TITLE)
        device.findObject(By.text(ANCHOR_TITLE)).click()
        assertNotNull(device.wait(Until.findObject(By.desc(HomeLabels.ALL_BOARDS)), WAIT_TIMEOUT_MS))

        killInBackgroundAndRestore()

        assertNotNull(
            "Restored app should show the board that was open",
            device.wait(Until.findObject(By.desc(HomeLabels.ALL_BOARDS)), WAIT_TIMEOUT_MS),
        )
        device.pressBack()
        waitForHomeScreen(this)
        assertNotNull(
            "Back after process death should show Home at its saved scroll position",
            device.wait(Until.findObject(By.text(ANCHOR_TITLE)), WAIT_TIMEOUT_MS),
        )
    }

    private fun UiAutomatorTestScope.scrollHomeToTop() {
        val list = device.findObject(By.scrollable(true)) ?: return
        var scrolls = 0
        while (list.scroll(Direction.UP, 1.0f) && scrolls < MAX_SCROLLS) scrolls++
        device.waitForIdle()
    }

    private fun UiAutomatorTestScope.scrollHomeUntilVisible(title: String) {
        repeat(MAX_SCROLLS) {
            if (device.hasObject(By.text(title))) return
            val list = device.findObject(By.scrollable(true))
            assertNotNull("Expected a scrollable Home list", list)
            list.scroll(Direction.DOWN, SCROLL_PERCENT)
            device.waitForIdle()
        }
        assertTrue("Expected '$title' after scrolling Home", device.hasObject(By.text(title)))
    }

    /** Sends the app to the background, kills its process like low memory would, then relaunches the task. */
    private fun UiAutomatorTestScope.killInBackgroundAndRestore() {
        val pidBefore = shell("pidof $PACKAGE").trim()
        assertNotEquals("App should be running before the kill", "", pidBefore)

        device.pressHome()
        device.waitForIdle()
        SystemClock.sleep(STATE_SAVE_SETTLE_MS)
        shell("am kill $PACKAGE")
        val deadline = SystemClock.uptimeMillis() + WAIT_TIMEOUT_MS
        while (shell("pidof $PACKAGE").isNotBlank() && SystemClock.uptimeMillis() < deadline) {
            SystemClock.sleep(POLL_MS)
        }
        if (shell("pidof $PACKAGE").isNotBlank()) {
            // Android 7.0 (API 24) keeps the am-instrumented target process unkillable by am kill.
            assumeTrue(
                "API ${android.os.Build.VERSION.SDK_INT} kept target process alive across am kill",
                android.os.Build.VERSION.SDK_INT >= android.os.Build.VERSION_CODES.O,
            )
        }
        assertEquals("am kill should end the background process", "", shell("pidof $PACKAGE").trim())

        val component = "$PACKAGE/${BoardLabels.MAIN_ACTIVITY}"
        shell("am start -W -a android.intent.action.MAIN -c android.intent.category.LAUNCHER -n $component")
        assertTrue("App not visible after restore", waitForAppToBeVisible(PACKAGE, WAIT_TIMEOUT_MS))
        assertNotEquals("Restore should run in a new process", pidBefore, shell("pidof $PACKAGE").trim())
    }

    private fun UiAutomatorTestScope.shell(command: String): String =
        ParcelFileDescriptor.AutoCloseInputStream(uiAutomation.executeShellCommand(command))
            .bufferedReader().use { it.readText() }

    private companion object {
        const val PACKAGE = BoardLabels.TARGET_PACKAGE
        const val ANCHOR_TITLE = "Process Death Anchor"
        const val MAX_EXTRA_BOARDS = 40
        const val MAX_SCROLLS = 20
        const val SCROLL_PERCENT = 0.8f
        const val STATE_SAVE_SETTLE_MS = 1_000L
        const val POLL_MS = 100L
        const val WAIT_TIMEOUT_MS = 10_000L
    }
}
