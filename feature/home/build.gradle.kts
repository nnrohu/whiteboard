plugins {
    alias(libs.plugins.chalkmate.android.feature)
    alias(libs.plugins.chalkmate.android.screenshot)
}

android {
    namespace = "com.chalkmate.feature.home"
}

dependencies {
    implementation(libs.androidx.compose.material3.adaptive)
}
