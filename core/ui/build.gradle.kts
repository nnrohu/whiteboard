plugins {
    alias(libs.plugins.chalkmate.android.library.compose)
}

android {
    namespace = "com.chalkmate.core.ui"
}

dependencies {
    api(projects.core.designsystem)
    implementation(projects.core.model)
}
