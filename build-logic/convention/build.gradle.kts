import org.jetbrains.kotlin.gradle.dsl.JvmTarget

plugins {
    `kotlin-dsl`
    alias(libs.plugins.detekt)
    alias(libs.plugins.ktlint)
}

group = "com.chalkmate.buildlogic"

// Build-logic targets JDK 17, the minimum JDK the Android Gradle plugin needs.
// This is the JDK that runs the build, not what runs on devices.
java {
    sourceCompatibility = JavaVersion.VERSION_17
    targetCompatibility = JavaVersion.VERSION_17
}

kotlin {
    compilerOptions {
        jvmTarget = JvmTarget.JVM_17
        // Deprecated AGP/Gradle APIs fail the build here too.
        allWarningsAsErrors = true
    }
}

dependencies {
    compileOnly(libs.android.gradlePlugin)
    compileOnly(libs.compose.gradlePlugin)
    compileOnly(libs.detekt.gradlePlugin)
    compileOnly(libs.kotlin.gradlePlugin)
    compileOnly(libs.kotlin.serialization.gradlePlugin)
    compileOnly(libs.ksp.gradlePlugin)
    compileOnly(libs.ktlint.gradlePlugin)
    compileOnly(libs.roborazzi.gradlePlugin)
    compileOnly(libs.room.gradlePlugin)
}

// Same static analysis as the app modules (StaticAnalysis.kt). The root `check` runs it.
ktlint {
    version = libs.versions.ktlint
}

detekt {
    buildUponDefaultConfig = true
    config.setFrom(rootProject.layout.projectDirectory.file("../config/detekt/detekt.yml"))
    basePath = rootProject.layout.projectDirectory.dir("..")
}

tasks {
    validatePlugins {
        enableStricterValidation = true
        failOnWarning = true
    }
}

gradlePlugin {
    plugins {
        register("androidApplication") {
            id = libs.plugins.chalkmate.android.application.asProvider().get().pluginId
            implementationClass = "AndroidApplicationConventionPlugin"
        }
        register("androidApplicationCompose") {
            id = libs.plugins.chalkmate.android.application.compose.get().pluginId
            implementationClass = "AndroidApplicationComposeConventionPlugin"
        }
        register("androidLibrary") {
            id = libs.plugins.chalkmate.android.library.asProvider().get().pluginId
            implementationClass = "AndroidLibraryConventionPlugin"
        }
        register("androidLibraryCompose") {
            id = libs.plugins.chalkmate.android.library.compose.get().pluginId
            implementationClass = "AndroidLibraryComposeConventionPlugin"
        }
        register("androidFeature") {
            id = libs.plugins.chalkmate.android.feature.get().pluginId
            implementationClass = "AndroidFeatureConventionPlugin"
        }
        register("androidLint") {
            id = libs.plugins.chalkmate.android.lint.get().pluginId
            implementationClass = "AndroidLintConventionPlugin"
        }
        register("androidRoom") {
            id = libs.plugins.chalkmate.android.room.get().pluginId
            implementationClass = "AndroidRoomConventionPlugin"
        }
        register("androidScreenshot") {
            id = libs.plugins.chalkmate.android.screenshot.get().pluginId
            implementationClass = "AndroidScreenshotConventionPlugin"
        }
        register("androidTest") {
            id = libs.plugins.chalkmate.android.test.get().pluginId
            implementationClass = "AndroidTestConventionPlugin"
        }
        register("baselineprofile") {
            id = libs.plugins.chalkmate.baselineprofile.get().pluginId
            implementationClass = "BaselineProfileConventionPlugin"
        }
        register("hilt") {
            id = libs.plugins.chalkmate.hilt.get().pluginId
            implementationClass = "HiltConventionPlugin"
        }
        register("jvmLibrary") {
            id = libs.plugins.chalkmate.jvm.library.get().pluginId
            implementationClass = "JvmLibraryConventionPlugin"
        }
        register("kotlinSerialization") {
            id = libs.plugins.chalkmate.kotlin.serialization.get().pluginId
            implementationClass = "KotlinSerializationConventionPlugin"
        }
    }
}
