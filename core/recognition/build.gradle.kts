plugins {
    alias(libs.plugins.chalkmate.android.library)
    alias(libs.plugins.chalkmate.hilt)
}

android {
    namespace = "com.chalkmate.core.recognition"
}

dependencies {
    implementation(projects.core.domain)
    implementation(libs.mlkit.digital.ink.recognition)

    testImplementation(projects.core.testing)
}
