import com.android.build.api.dsl.ApplicationExtension
import com.android.build.api.dsl.LibraryExtension
import com.android.build.api.dsl.Lint
import com.android.build.api.dsl.TestExtension
import org.gradle.api.Plugin
import org.gradle.api.Project
import org.gradle.kotlin.dsl.apply
import org.gradle.kotlin.dsl.configure

/** `chalkmate.android.lint`: Android Lint for Android and pure Kotlin modules alike. */
abstract class AndroidLintConventionPlugin : Plugin<Project> {
    override fun apply(target: Project) {
        with(target) {
            when {
                pluginManager.hasPlugin("com.android.application") ->
                    configure<ApplicationExtension> { lint(Lint::configure) }

                pluginManager.hasPlugin("com.android.library") ->
                    configure<LibraryExtension> { lint(Lint::configure) }

                pluginManager.hasPlugin("com.android.test") ->
                    configure<TestExtension> { lint(Lint::configure) }

                else -> {
                    apply(plugin = "com.android.lint")
                    configure<Lint>(Lint::configure)
                }
            }
        }
    }
}

private fun Lint.configure() {
    checkDependencies = true
    abortOnError = true
    // Warnings fail the build, like Kotlin warnings (AGENTS.md: no new warnings).
    warningsAsErrors = true
    // Version freshness is Renovate's job, and AGP/Kotlin are pinned on purpose
    // (gradle/libs.versions.toml). These checks would fail every build until we upgrade.
    disable += setOf("GradleDependency", "NewerVersionAvailable", "AndroidGradlePluginVersion")
}
