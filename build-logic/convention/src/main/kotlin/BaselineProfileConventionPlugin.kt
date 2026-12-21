import org.gradle.api.Plugin
import org.gradle.api.Project
import org.gradle.kotlin.dsl.apply

/**
 * `chalkmate.baselineprofile`: applies `androidx.baselineprofile`, which acts as consumer on
 * `com.android.application` (`:app`) and as producer on `com.android.test` (`:baselineprofile`).
 */
abstract class BaselineProfileConventionPlugin : Plugin<Project> {
    override fun apply(target: Project) {
        with(target) {
            apply(plugin = "androidx.baselineprofile")
        }
    }
}
