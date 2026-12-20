plugins {
    alias(libs.plugins.chalkmate.jvm.library)
}

dependencies {
    testImplementation(libs.json.schema.validator)
    testImplementation(projects.core.testing)
}

tasks.withType<Test>().configureEach {
    // The tests read the schemas and fixtures from this folder, outside src/.
    inputs.files(fileTree(projectDir) { include("*.schema.json", "fixtures/**/*.json") })
        .withPropertyName("contracts")
        .withPathSensitivity(PathSensitivity.RELATIVE)
}
