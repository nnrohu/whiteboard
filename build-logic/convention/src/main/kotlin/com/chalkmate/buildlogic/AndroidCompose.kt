package com.chalkmate.buildlogic

import com.android.build.api.dsl.CommonExtension
import org.gradle.api.Project
import org.gradle.kotlin.dsl.dependencies

/**
 * Turns on Compose for an Android module and adds the BOM plus tooling.
 *
 * Compose UI tests pull in Espresso transitively (3.5.x), which calls the removed
 * `InputManager.getInstance()` and fails every device test on API 34+. Pinning Espresso 3.7.0 for
 * androidTest here fixes it for every Compose module (the screenshot plugin does the same for
 * Robolectric tests).
 */
internal fun Project.configureAndroidCompose(commonExtension: CommonExtension) {
    commonExtension.apply {
        buildFeatures.apply {
            compose = true
        }
    }
    dependencies {
        val bom = libs.findLibrary("androidx.compose.bom").get()
        "implementation"(platform(bom))
        "androidTestImplementation"(platform(bom))
        "androidTestImplementation"(libs.findLibrary("androidx.test.espresso.core").get())
        "implementation"(libs.findLibrary("androidx.compose.ui.tooling.preview").get())
        "debugImplementation"(libs.findLibrary("androidx.compose.ui.tooling").get())
    }
}
