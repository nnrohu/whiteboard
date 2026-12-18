plugins {
    alias(libs.plugins.chalkmate.jvm.library)
}

dependencies {
    api(projects.core.domain)
    api(libs.kotlinx.coroutines.test)
}
