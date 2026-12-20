import com.android.build.api.dsl.ApplicationExtension
import com.chalkmate.buildlogic.ChalkmateSdk
import com.chalkmate.buildlogic.configureKotlinAndroid
import com.chalkmate.buildlogic.configureModuleGraphCheck
import com.chalkmate.buildlogic.configureReleaseNoInternetPermissionCheck
import com.chalkmate.buildlogic.configureStaticAnalysis
import org.gradle.api.Plugin
import org.gradle.api.Project
import org.gradle.kotlin.dsl.apply
import org.gradle.kotlin.dsl.configure

/** `chalkmate.android.application`: the `app` module. */
abstract class AndroidApplicationConventionPlugin : Plugin<Project> {
    override fun apply(target: Project) {
        with(target) {
            apply(plugin = "com.android.application")
            apply(plugin = "chalkmate.android.lint")

            configureStaticAnalysis()
            configureModuleGraphCheck()
            configureReleaseNoInternetPermissionCheck()

            extensions.configure<ApplicationExtension> {
                configureKotlinAndroid(this)
                defaultConfig.targetSdk = ChalkmateSdk.TARGET
                testOptions.animationsDisabled = true
            }
        }
    }
}
