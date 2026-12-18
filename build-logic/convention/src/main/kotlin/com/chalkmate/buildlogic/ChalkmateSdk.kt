package com.chalkmate.buildlogic

import org.gradle.api.JavaVersion

/**
 * SDK levels for every module, in one place.
 *
 * - compileSdk / targetSdk: latest stable API. Google Play requires targetSdk 36+ since
 *   August 31, 2026: https://developer.android.com/google/play/requirements/target-sdk
 * - minSdk: 24 is the floor for Compose UI 1.13, our next Compose upgrade (Jetpack Ink needs 23).
 *   This is an open product decision; see docs/architecture.md#open-decisions.
 * - compileSdk 37 is 37.0: AGP 9.2.1 (pinned, see libs.versions.toml) supports up to API 37.0.
 */
object ChalkmateSdk {
    const val COMPILE = 37
    const val TARGET = 37
    const val MIN = 24

    /** Java language level for app and library code. Matches the Android Studio template. */
    val JAVA = JavaVersion.VERSION_17
}
