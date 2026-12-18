package com.chalkmate.buildlogic

import org.gradle.api.JavaVersion

/**
 * SDK levels for every module, in one place.
 *
 * - compileSdk / targetSdk: latest stable API. Google Play requires targetSdk 36+ since
 *   August 31, 2026: https://developer.android.com/google/play/requirements/target-sdk
 * - minSdk: 24 is the floor for Compose UI 1.13, our next Compose upgrade (Jetpack Ink needs 23).
 *   This is an open product decision; see docs/architecture.md#open-decisions.
 * - compileSdk 37.1: required by Compose 1.13 (BOM 2026.11.01+), supported by AGP 9.3.1+ and
 *   Android Studio 2026.1.4+.
 */
object ChalkmateSdk {
    const val COMPILE = 37
    const val COMPILE_MINOR = 1
    const val TARGET = 37
    const val MIN = 24

    /** Java language level for app and library code. Matches the Android Studio template. */
    val JAVA = JavaVersion.VERSION_17
}
