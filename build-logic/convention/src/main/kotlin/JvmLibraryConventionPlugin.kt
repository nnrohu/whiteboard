import com.chalkmate.buildlogic.configureKotlinJvm
import com.chalkmate.buildlogic.configureModuleGraphCheck
import com.chalkmate.buildlogic.configureStaticAnalysis
import org.gradle.api.Plugin
import org.gradle.api.Project
import org.gradle.kotlin.dsl.apply

/**
 * `chalkmate.jvm.library`: pure Kotlin modules with no Android dependency (core:model, core:domain,
 * core:testing) and the check modules (contracts, architecture-tests).
 */
abstract class JvmLibraryConventionPlugin : Plugin<Project> {
    override fun apply(target: Project) {
        with(target) {
            apply(plugin = "org.jetbrains.kotlin.jvm")
            apply(plugin = "chalkmate.android.lint")
            configureStaticAnalysis()
            configureModuleGraphCheck()

            configureKotlinJvm()
        }
    }
}
