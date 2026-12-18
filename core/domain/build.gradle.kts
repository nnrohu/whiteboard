plugins {
    alias(libs.plugins.chalkmate.jvm.library)
}

dependencies {
    api(projects.core.model)

    testImplementation(projects.core.testing)
}
