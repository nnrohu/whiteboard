package com.chalkmate.buildlogic

import dev.detekt.gradle.extensions.DetektExtension
import org.gradle.api.Project
import org.gradle.kotlin.dsl.apply
import org.gradle.kotlin.dsl.assign
import org.gradle.kotlin.dsl.configure
import org.jlleitschuh.gradle.ktlint.KtlintExtension

/**
 * ktlint (formatting) and detekt (code smells) for every module. Both run in `./gradlew check`.
 *
 * - ktlint rules come from the root .editorconfig. Fix with `./gradlew ktlintFormat`.
 * - detekt uses its default rules plus config/detekt/detekt.yml. No baseline: fix findings, or
 *   suppress one with @Suppress("RuleName") and a comment saying why.
 */
internal fun Project.configureStaticAnalysis() {
    apply(plugin = "org.jlleitschuh.gradle.ktlint")
    extensions.configure<KtlintExtension> {
        version = libs.findVersion("ktlint").get().requiredVersion
    }

    apply(plugin = "dev.detekt")
    extensions.configure<DetektExtension> {
        buildUponDefaultConfig = true
        parallel = true
        @Suppress("UnstableApiUsage")
        config.setFrom(isolated.rootProject.projectDirectory.file("config/detekt/detekt.yml"))
        @Suppress("UnstableApiUsage")
        basePath = isolated.rootProject.projectDirectory
    }
}
