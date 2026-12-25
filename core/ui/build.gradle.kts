plugins {
    alias(libs.plugins.chalkmate.android.library.compose)
    alias(libs.plugins.chalkmate.android.screenshot)
}

android {
    namespace = "com.chalkmate.core.ui"
}

dependencies {
    api(projects.core.designsystem)
    implementation(projects.core.model)
}
