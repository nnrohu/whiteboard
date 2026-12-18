plugins {
    alias(libs.plugins.chalkmate.android.library)
    alias(libs.plugins.chalkmate.hilt)
}

android {
    namespace = "com.chalkmate.core.ai"
}

dependencies {
    implementation(projects.core.domain)
    implementation(projects.core.network)

    testImplementation(projects.core.testing)
}
