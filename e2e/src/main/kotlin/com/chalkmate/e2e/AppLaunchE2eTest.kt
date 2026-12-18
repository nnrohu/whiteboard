package com.chalkmate.e2e

import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.filters.LargeTest
import androidx.test.uiautomator.uiAutomator
import org.junit.Test
import org.junit.runner.RunWith

/**
 * Placeholder self-instrumenting UI Automator test (`S1-04`) verifying `:app` launches from an
 * external test process until `S1-20` adds kill-the-app and persistence suites.
 */
@LargeTest
@RunWith(AndroidJUnit4::class)
class AppLaunchE2eTest {
    @Test
    fun launchesApp() = uiAutomator {
        startApp(TARGET_PACKAGE)
        waitForAppToBeVisible(TARGET_PACKAGE)
    }

    private companion object {
        const val TARGET_PACKAGE = "com.advik.whiteboard"
    }
}
