// Plugins are declared here with `apply false` so every module uses the same versions.
// Declaring kotlin-jvm and compose here also pins the Kotlin Gradle plugin version that
// AGP's built-in Kotlin uses: https://developer.android.com/build/migrate-to-built-in-kotlin#kgp-version
plugins {
    alias(libs.plugins.android.application) apply false
    alias(libs.plugins.android.library) apply false
    alias(libs.plugins.android.lint) apply false
    alias(libs.plugins.compose) apply false
    alias(libs.plugins.detekt) apply false
    alias(libs.plugins.hilt) apply false
    alias(libs.plugins.kotlin.jvm) apply false
    alias(libs.plugins.ksp) apply false

    // Applied here too, so ktlint also checks the root *.gradle.kts files.
    alias(libs.plugins.ktlint)
}

ktlint {
    version = libs.versions.ktlint
}
