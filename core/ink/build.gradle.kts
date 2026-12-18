plugins {
    alias(libs.plugins.chalkmate.android.library)
}

android {
    namespace = "com.chalkmate.core.ink"
}

dependencies {
    implementation(projects.core.model)
}
