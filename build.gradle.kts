// Plugins are declared here with `apply false` so every module uses the same versions.
// Declaring kotlin-jvm and compose here also pins the Kotlin Gradle plugin version that
// AGP's built-in Kotlin uses: https://developer.android.com/build/migrate-to-built-in-kotlin#kgp-version
plugins {
    // `base` gives the root project a `check` task, so ktlint checks the root *.gradle.kts files
    // in `./gradlew check` too, and the build-logic checks below can hang off it.
    base
    alias(libs.plugins.android.application) apply false
    alias(libs.plugins.android.library) apply false
    alias(libs.plugins.android.lint) apply false
    alias(libs.plugins.baselineprofile) apply false
    alias(libs.plugins.compose) apply false
    alias(libs.plugins.detekt) apply false
    alias(libs.plugins.hilt) apply false
    alias(libs.plugins.kotlin.jvm) apply false
    alias(libs.plugins.kotlin.serialization) apply false
    alias(libs.plugins.ksp) apply false
    alias(libs.plugins.roborazzi) apply false
    alias(libs.plugins.room) apply false

    alias(libs.plugins.ktlint)
}

ktlint {
    version = libs.versions.ktlint
}

// Task names on the command line don't reach into included builds, so wire build-logic's
// checks (ktlint, detekt, plugin validation) into the root `check`, `ktlintCheck` and `ktlintFormat`.
val buildLogic = gradle.includedBuild("build-logic")
tasks.check {
    dependsOn(buildLogic.task(":convention:check"))
}
listOf("ktlintCheck", "ktlintFormat").forEach { name ->
    tasks.named(name) {
        dependsOn(buildLogic.task(":convention:$name"))
    }
}
