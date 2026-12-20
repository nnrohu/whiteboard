plugins {
    alias(libs.plugins.chalkmate.android.application)
    alias(libs.plugins.chalkmate.android.application.compose)
    alias(libs.plugins.chalkmate.hilt)
}

android {
    namespace = "com.chalkmate.app"

    defaultConfig {
        // Open decision (docs/architecture.md#open-decisions): fix before the first Play upload.
        applicationId = "com.advik.whiteboard"
        versionCode = 1
        versionName = "0.1.0"
        testInstrumentationRunner = "androidx.test.runner.AndroidJUnitRunner"
        testInstrumentationRunnerArguments["clearPackageData"] = "true"
    }

    testOptions {
        execution = "ANDROIDX_TEST_ORCHESTRATOR"
    }

    buildTypes {
        release {
            isMinifyEnabled = true
            isShrinkResources = true
            proguardFiles(getDefaultProguardFile("proguard-android-optimize.txt"), "proguard-rules.pro")
        }
        create("benchmark") {
            initWith(getByName("release"))
            signingConfig = signingConfigs.getByName("debug")
            matchingFallbacks += listOf("release")
            isDebuggable = false
            isProfileable = true
        }
    }

    buildFeatures {
        buildConfig = false
    }
}

dependencies {
    // app is the wiring module: it may depend on everything (docs/architecture.md#modules).
    implementation(projects.feature.home)
    implementation(projects.feature.board)
    implementation(projects.feature.autopilot)
    implementation(projects.feature.present)
    implementation(projects.feature.share)
    implementation(projects.feature.settings)

    implementation(projects.core.ai)
    implementation(projects.core.data)
    implementation(projects.core.designsystem)
    implementation(projects.core.domain)
    implementation(projects.core.ink)
    implementation(projects.core.model)
    implementation(projects.core.recognition)

    implementation(libs.androidx.activity.compose)
    implementation(libs.androidx.core.ktx)
    implementation(libs.androidx.profileinstaller)

    testImplementation(projects.core.testing)
    testImplementation(libs.kotlinx.coroutines.test)

    androidTestImplementation(libs.androidx.compose.ui.test.junit4)
    androidTestImplementation(libs.androidx.test.core)
    androidTestImplementation(libs.androidx.test.ext.junit)
    androidTestImplementation(libs.androidx.test.runner)
    androidTestImplementation(libs.kotlin.test)

    androidTestUtil(libs.androidx.test.orchestrator)
}
