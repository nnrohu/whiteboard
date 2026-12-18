plugins {
    alias(libs.plugins.chalkmate.android.library)
    alias(libs.plugins.chalkmate.hilt)
}

android {
    namespace = "com.chalkmate.core.network"
}

dependencies {
    implementation(projects.core.model)
}
