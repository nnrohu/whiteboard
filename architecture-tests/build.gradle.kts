plugins {
    alias(libs.plugins.chalkmate.jvm.library)
}

dependencies {
    testImplementation(libs.konsist)
}

tasks.withType<Test>().configureEach {
    // Konsist reads the sources of every module, not this module's inputs, so Gradle can't tell
    // when results are stale. Always run: https://docs.konsist.lemonappdev.com/advanced/isolate-konsist-tests
    outputs.upToDateWhen { false }
    outputs.cacheIf { false }
}
