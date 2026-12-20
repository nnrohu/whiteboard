plugins {
    alias(libs.plugins.chalkmate.android.feature)
    alias(libs.plugins.chalkmate.android.screenshot)
}

android {
    namespace = "com.chalkmate.feature.board"
}

dependencies {
    implementation(libs.androidx.activity.compose)
}
