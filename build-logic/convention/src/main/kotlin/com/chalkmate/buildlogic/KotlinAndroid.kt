package com.chalkmate.buildlogic

import com.android.build.api.dsl.CommonExtension
import org.gradle.api.Project
import org.gradle.api.plugins.JavaPluginExtension
import org.gradle.api.tasks.testing.Test
import org.gradle.kotlin.dsl.assign
import org.gradle.kotlin.dsl.configure
import org.gradle.kotlin.dsl.dependencies
import org.gradle.kotlin.dsl.withType
import org.jetbrains.kotlin.gradle.dsl.JvmTarget
import org.jetbrains.kotlin.gradle.dsl.KotlinAndroidProjectExtension
import org.jetbrains.kotlin.gradle.dsl.KotlinBaseExtension
import org.jetbrains.kotlin.gradle.dsl.KotlinJvmProjectExtension

/**
 * Shared Android + Kotlin setup. AGP 9 compiles Kotlin itself (built-in Kotlin), so we configure
 * the `kotlin {}` extension it registers instead of applying org.jetbrains.kotlin.android.
 * https://developer.android.com/build/migrate-to-built-in-kotlin
 */
internal fun Project.configureKotlinAndroid(commonExtension: CommonExtension, withUnitTests: Boolean = true) {
    commonExtension.apply {
        compileSdk {
            version = release(ChalkmateSdk.COMPILE) {
                minorApiLevel = ChalkmateSdk.COMPILE_MINOR
            }
        }
        defaultConfig.apply {
            minSdk = ChalkmateSdk.MIN
        }
        compileOptions.apply {
            sourceCompatibility = ChalkmateSdk.JAVA
            targetCompatibility = ChalkmateSdk.JAVA
            // java.time and other Java 8+ APIs below API 26
            // https://developer.android.com/studio/write/java8-support#library-desugaring
            isCoreLibraryDesugaringEnabled = true
        }
    }

    configureKotlin<KotlinAndroidProjectExtension>()
    if (withUnitTests) configureUnitTests()

    dependencies {
        "coreLibraryDesugaring"(libs.findLibrary("android.desugarJdkLibs").get())
    }
}

/** Setup for pure Kotlin (JVM) modules such as core:model and core:domain. */
internal fun Project.configureKotlinJvm() {
    extensions.configure<JavaPluginExtension> {
        sourceCompatibility = ChalkmateSdk.JAVA
        targetCompatibility = ChalkmateSdk.JAVA
    }
    configureKotlin<KotlinJvmProjectExtension>()
    configureUnitTests()
}

private inline fun <reified T : KotlinBaseExtension> Project.configureKotlin() = configure<T> {
    // Warnings, including deprecations, fail the build (AGENTS.md). To experiment locally,
    // set warningsAsErrors=false in ~/.gradle/gradle.properties; CI always uses the default.
    val warningsAsErrors = providers.gradleProperty("warningsAsErrors")
        .map(String::toBoolean)
        .orElse(true)
    when (this) {
        is KotlinAndroidProjectExtension -> compilerOptions
        is KotlinJvmProjectExtension -> compilerOptions
        else -> error("Unsupported project extension $this ${T::class}")
    }.apply {
        jvmTarget = JvmTarget.fromTarget(ChalkmateSdk.JAVA.toString())
        allWarningsAsErrors = warningsAsErrors
    }
}

/** Local unit tests run on the JUnit Platform with JUnit 5 and JUnit 4 (vintage) engines. */
private fun Project.configureUnitTests() {
    dependencies {
        "testImplementation"(libs.findLibrary("kotlin.test").get())
        "testImplementation"(platform(libs.findLibrary("junit.bom").get()))
        "testImplementation"(libs.findLibrary("junit.jupiter").get())
        "testRuntimeOnly"(libs.findLibrary("junit.platform.launcher").get())
        "testRuntimeOnly"(libs.findLibrary("junit.vintage.engine").get())
    }
    tasks.withType<Test>().configureEach {
        useJUnitPlatform()
    }
}
