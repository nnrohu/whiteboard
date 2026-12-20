package com.chalkmate.e2e

import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.filters.LargeTest
import org.junit.Test
import org.junit.runner.RunWith

/**
 * Self-instrumenting UI Automator launch test verifying `:app` boots into a clean one-page board.
 */
@LargeTest
@RunWith(AndroidJUnit4::class)
class AppLaunchE2eTest {
    @Test
    fun launchesApp() = runCleanBoardSession {
        waitForPage(pageNumber = 1, pageCount = 1, itemCount = 0)
        assertToolSelected(BoardLabels.TOOL_PEN)
        assertActionEnabled(BoardLabels.ACTION_UNDO, expectedEnabled = false)
        assertActionEnabled(BoardLabels.ACTION_REDO, expectedEnabled = false)
    }
}
