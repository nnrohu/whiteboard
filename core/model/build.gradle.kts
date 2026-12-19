plugins {
    alias(libs.plugins.chalkmate.jvm.library)
    alias(libs.plugins.chalkmate.kotlin.serialization)
}

dependencies {
    testImplementation(projects.core.testing)
}

tasks.withType<Test>().configureEach {
    // Contract fixture round-trip tests read JSON fixtures from contracts/ outside src/.
    inputs.files(fileTree(layout.projectDirectory.dir("../../contracts/fixtures/canvas-ops")) { include("**/*.json") })
        .withPropertyName("contractFixtures")
        .withPathSensitivity(PathSensitivity.RELATIVE)
}
