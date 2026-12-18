plugins {
    alias(libs.plugins.chalkmate.android.library.compose)
}

android {
    namespace = "com.chalkmate.core.designsystem"
}

dependencies {
    api(libs.androidx.compose.material3)
    api(libs.androidx.compose.ui)
}
