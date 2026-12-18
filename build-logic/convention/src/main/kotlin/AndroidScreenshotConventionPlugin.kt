import com.android.build.api.dsl.CommonExtension
import com.chalkmate.buildlogic.libs
import com.github.takahirom.roborazzi.ExperimentalRoborazziApi
import io.github.takahirom.roborazzi.RoborazziExtension
import org.gradle.api.Plugin
import org.gradle.api.Project
import org.gradle.kotlin.dsl.apply
import org.gradle.kotlin.dsl.assign
import org.gradle.kotlin.dsl.configure
import org.gradle.kotlin.dsl.dependencies

/**
 * `chalkmate.android.screenshot`: Roborazzi + Robolectric screenshot and Compose accessibility
 * tests on the JVM (runs on JUnit Platform via the vintage engine).
 */
abstract class AndroidScreenshotConventionPlugin : Plugin<Project> {
    @OptIn(ExperimentalRoborazziApi::class)
    override fun apply(target: Project) {
        with(target) {
            apply(plugin = "io.github.takahirom.roborazzi")

            extensions.configure<CommonExtension> {
                testOptions.unitTests.isIncludeAndroidResources = true
            }

            extensions.configure<RoborazziExtension> {
                outputDir.set(layout.projectDirectory.dir("src/test/screenshots"))
                // Separate output directories prevent Gradle 9 task input/output races across variants.
                separateOutputDirs = true
            }

            dependencies {
                val composeBom = platform(libs.findLibrary("androidx.compose.bom").get())
                "testImplementation"(composeBom)
                "debugImplementation"(composeBom)
                "testImplementation"(libs.findLibrary("roborazzi").get())
                "testImplementation"(libs.findLibrary("roborazzi.compose").get())
                "testImplementation"(libs.findLibrary("roborazzi.junit.rule").get())
                "testImplementation"(libs.findLibrary("robolectric").get())
                // Overrides the transitive Espresso 3.5.x that breaks Compose tests on newer SDKs.
                "testImplementation"(libs.findLibrary("androidx.test.espresso.core").get())
                "testImplementation"(libs.findLibrary("junit4").get())
                "testImplementation"(libs.findLibrary("androidx.compose.ui.test.junit4").get())
                "testImplementation"(libs.findLibrary("androidx.compose.ui.test.junit4.accessibility").get())
                "debugImplementation"(libs.findLibrary("androidx.compose.ui.test.manifest").get())
            }
        }
    }
}
