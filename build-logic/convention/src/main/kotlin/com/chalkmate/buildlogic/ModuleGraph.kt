package com.chalkmate.buildlogic

import org.gradle.api.DefaultTask
import org.gradle.api.GradleException
import org.gradle.api.Project
import org.gradle.api.artifacts.ProjectDependency
import org.gradle.api.file.RegularFileProperty
import org.gradle.api.provider.MapProperty
import org.gradle.api.provider.Property
import org.gradle.api.provider.SetProperty
import org.gradle.api.tasks.Input
import org.gradle.api.tasks.OutputFile
import org.gradle.api.tasks.TaskAction
import org.gradle.kotlin.dsl.assign
import org.gradle.kotlin.dsl.register
import org.gradle.work.DisableCachingByDefault

/**
 * Rule 5 in docs/architecture.md: the Gradle module graph must match the "May depend on" column.
 * Keep this table and the docs table in sync; changing either needs A0 review.
 */
private val allowedDependencies: Map<String, Set<String>> = mapOf(
    ":core:model" to emptySet(),
    ":core:domain" to setOf(":core:model"),
    ":core:data" to setOf(":core:domain", ":core:model", ":core:network"),
    ":core:network" to setOf(":core:model"),
    ":core:ink" to setOf(":core:model"),
    ":core:recognition" to setOf(":core:domain"),
    ":core:ai" to setOf(":core:domain", ":core:network"),
    ":core:designsystem" to emptySet(),
    ":core:ui" to setOf(":core:designsystem", ":core:model"),
    ":core:testing" to setOf(":core:domain"),
    ":architecture-tests" to emptySet(),
    ":baselineprofile" to setOf(":core:testing"),
    ":contracts" to emptySet(),
    ":benchmarks" to setOf(":core:testing"),
    ":e2e" to setOf(":core:testing"),
)

private val featureDependencies = setOf(":core:domain", ":core:ui", ":core:designsystem")

/** `com.android.test` modules that target `:app` via `targetProjectPath` (`*TestedApks`). */
private val testAppTargetModules = setOf(":baselineprofile", ":benchmarks", ":e2e")

/** Test source sets may also use the shared fakes. */
private const val TESTING_MODULE = ":core:testing"

/** `app` wires everything together, so it may depend on any module. */
private const val APP_MODULE = ":app"

private fun allowedFor(path: String): Set<String>? = when {
    path.startsWith(":feature:") -> featureDependencies
    else -> allowedDependencies[path]
}

/** Registers `checkModuleDependencies` and runs it as part of `check`. */
internal fun Project.configureModuleGraphCheck() {
    if (path == APP_MODULE) return
    val modulePath = path
    val checkTask = tasks.register<CheckModuleDependenciesTask>("checkModuleDependencies") {
        group = "verification"
        description = "Fails if this module depends on a module that docs/architecture.md does not allow."
        this.modulePath = modulePath
        allowed = allowedFor(modulePath).orEmpty()
        known = allowedFor(modulePath) != null
        // Evaluated lazily, after the module's dependencies {} block has run.
        declared = provider {
            configurations.associate { configuration ->
                configuration.name to configuration.dependencies
                    .withType(ProjectDependency::class.java)
                    .map { it.path }
                    .filter { it != modulePath }
                    .toSet()
            }.filterValues { it.isNotEmpty() }
        }
        report = layout.buildDirectory.file("reports/module-graph/check.txt")
    }
    tasks.named("check") { dependsOn(checkTask) }
}

@DisableCachingByDefault(because = "Compares a few strings; loading a cached result would take longer.")
abstract class CheckModuleDependenciesTask : DefaultTask() {
    @get:Input abstract val modulePath: Property<String>

    @get:Input abstract val known: Property<Boolean>

    @get:Input abstract val allowed: SetProperty<String>

    @get:Input abstract val declared: MapProperty<String, Set<String>>

    @get:OutputFile abstract val report: RegularFileProperty

    @TaskAction
    fun check() {
        val module = modulePath.get()
        if (!known.get()) {
            throw GradleException(
                "$module is not in the module table. Add it to docs/architecture.md#modules and " +
                    "build-logic/.../ModuleGraph.kt (needs A0 review).",
            )
        }
        val violations = declared.get().flatMap { (configuration, paths) ->
            val isTest = configuration.contains("test", ignoreCase = true)
            val allowsTestedApp = module in testAppTargetModules &&
                (configuration == "testedApks" || configuration.endsWith("TestedApks"))
            val allowedHere = buildSet {
                addAll(allowed.get())
                if (isTest) add(TESTING_MODULE)
                if (allowsTestedApp) add(APP_MODULE)
            }
            (paths - allowedHere).map { "$configuration -> $it" }
        }
        val summary = if (violations.isEmpty()) "OK" else violations.joinToString("\n")
        report.get().asFile.writeText("$module\n$summary\n")
        if (violations.isNotEmpty()) {
            throw GradleException(
                "$module depends on modules it may not use (docs/architecture.md#modules):\n" +
                    violations.joinToString("\n") { "  $it" } +
                    "\nAllowed: ${allowed.get().ifEmpty { setOf("nothing") }.joinToString()}",
            )
        }
    }
}
