import com.android.build.api.dsl.LibraryExtension
import com.chalkmate.buildlogic.ChalkmateSdk
import com.chalkmate.buildlogic.configureKotlinAndroid
import com.chalkmate.buildlogic.configureModuleGraphCheck
import com.chalkmate.buildlogic.configureStaticAnalysis
import org.gradle.api.Plugin
import org.gradle.api.Project
import org.gradle.kotlin.dsl.apply
import org.gradle.kotlin.dsl.configure

/** `chalkmate.android.library`: any Android library module (core:data, core:ink, ...). */
abstract class AndroidLibraryConventionPlugin : Plugin<Project> {
    override fun apply(target: Project) {
        with(target) {
            apply(plugin = "com.android.library")
            apply(plugin = "chalkmate.android.lint")

            configureStaticAnalysis()
            configureModuleGraphCheck()

            extensions.configure<LibraryExtension> {
                configureKotlinAndroid(this)
                testOptions.targetSdk = ChalkmateSdk.TARGET
                lint.targetSdk = ChalkmateSdk.TARGET
                defaultConfig.testInstrumentationRunner = "androidx.test.runner.AndroidJUnitRunner"
                testOptions.animationsDisabled = true
            }
        }
    }
}
