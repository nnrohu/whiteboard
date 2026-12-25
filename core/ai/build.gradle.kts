plugins {
    alias(libs.plugins.chalkmate.android.library)
    alias(libs.plugins.chalkmate.hilt)
    alias(libs.plugins.chalkmate.kotlin.serialization)
}

android {
    namespace = "com.chalkmate.core.ai"
}

dependencies {
    implementation(projects.core.domain)
    implementation(projects.core.network)
    implementation(libs.kotlinx.coroutines.core)
    implementation(libs.kotlinx.serialization.json)

    testImplementation(projects.core.testing)
    testImplementation(libs.kotlin.test)
    testImplementation(libs.kotlinx.coroutines.test)
}
