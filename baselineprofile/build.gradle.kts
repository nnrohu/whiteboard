plugins {
    alias(libs.plugins.chalkmate.android.test)
    alias(libs.plugins.chalkmate.baselineprofile)
}

android {
    namespace = "com.chalkmate.baselineprofile"
    targetProjectPath = ":app"
    experimentalProperties["android.experimental.self-instrumenting"] = true
}

dependencies {
    implementation(libs.androidx.benchmark.macro.junit4)
    implementation(libs.androidx.test.ext.junit)
    implementation(libs.androidx.test.runner)
    implementation(libs.androidx.test.uiautomator)
    implementation(libs.junit4)
}
