import com.android.build.api.dsl.TestExtension
import com.chalkmate.buildlogic.ChalkmateSdk
import com.chalkmate.buildlogic.configureKotlinAndroid
import com.chalkmate.buildlogic.configureModuleGraphCheck
import com.chalkmate.buildlogic.configureStaticAnalysis
import org.gradle.api.Plugin
import org.gradle.api.Project
import org.gradle.kotlin.dsl.apply
import org.gradle.kotlin.dsl.configure

/**
 * `chalkmate.android.test`: standalone `com.android.test` modules (`:baselineprofile`, `:benchmarks`,
 * `:e2e`) that instrument `:app` from a separate process.
 */
abstract class AndroidTestConventionPlugin : Plugin<Project> {
    override fun apply(target: Project) {
        with(target) {
            apply(plugin = "com.android.test")
            apply(plugin = "chalkmate.android.lint")

            configureStaticAnalysis()
            configureModuleGraphCheck()

            extensions.configure<TestExtension> {
                configureKotlinAndroid(this, withUnitTests = false)
                defaultConfig.targetSdk = ChalkmateSdk.TARGET
                defaultConfig.testInstrumentationRunner = "androidx.test.runner.AndroidJUnitRunner"
                testOptions.animationsDisabled = true
            }
        }
    }
}
