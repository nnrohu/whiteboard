plugins {
    alias(libs.plugins.chalkmate.jvm.library)
}

dependencies {
    api(projects.core.model)
    api(libs.javax.inject)
    api(libs.kotlinx.coroutines.core)

    testImplementation(projects.core.testing)
}
