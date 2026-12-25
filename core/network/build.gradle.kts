plugins {
    alias(libs.plugins.chalkmate.android.library)
    alias(libs.plugins.chalkmate.hilt)
    alias(libs.plugins.chalkmate.kotlin.serialization)
}

android {
    namespace = "com.chalkmate.core.network"
}

dependencies {
    implementation(projects.core.model)
    implementation(libs.androidx.datastore.preferences)
    implementation(libs.kotlinx.coroutines.core)
    implementation(libs.ktor.client.core)
    implementation(libs.ktor.client.okhttp)
    implementation(libs.ktor.client.content.negotiation)
    implementation(libs.ktor.serialization.kotlinx.json)

    testImplementation(libs.kotlin.test)
    testImplementation(libs.kotlinx.coroutines.test)
    testImplementation(libs.ktor.client.mock)
}
