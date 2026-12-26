import com.android.build.api.artifact.SingleArtifact
import org.gradle.api.DefaultTask
import org.gradle.api.GradleException
import org.gradle.api.file.RegularFileProperty
import org.gradle.api.tasks.InputFile
import org.gradle.api.tasks.OutputFile
import org.gradle.api.tasks.PathSensitive
import org.gradle.api.tasks.PathSensitivity
import org.gradle.api.tasks.TaskAction
import org.gradle.work.DisableCachingByDefault
import org.w3c.dom.Element
import javax.xml.XMLConstants
import javax.xml.parsers.DocumentBuilderFactory

plugins {
    alias(libs.plugins.chalkmate.android.application)
    alias(libs.plugins.chalkmate.android.application.compose)
    alias(libs.plugins.chalkmate.baselineprofile)
    alias(libs.plugins.chalkmate.hilt)
    alias(libs.plugins.chalkmate.kotlin.serialization)
}

android {
    namespace = "com.chalkmate.app"

    defaultConfig {
        // Final Play Store applicationId (confirmed 2026-12-24).
        applicationId = "com.advik.whiteboard"
        versionCode = 11
        versionName = "0.12.0"
        testInstrumentationRunner = "androidx.test.runner.AndroidJUnitRunner"
        testInstrumentationRunnerArguments["clearPackageData"] = "true"
    }

    testOptions {
        execution = "ANDROIDX_TEST_ORCHESTRATOR"
    }

    val uploadStoreFilePath = providers.gradleProperty("UPLOAD_STORE_FILE")
        .orElse(providers.environmentVariable("UPLOAD_STORE_FILE"))
        .orNull
        ?.trim()
        ?.takeIf(String::isNotEmpty)
        ?.let { path ->
            if (path.startsWith("~/")) File(System.getProperty("user.home"), path.removePrefix("~/")) else File(path)
        }
        ?.takeIf(File::isFile)
    val uploadKeyAlias = providers.gradleProperty("UPLOAD_KEY_ALIAS")
        .orElse(providers.environmentVariable("UPLOAD_KEY_ALIAS"))
        .getOrElse("nidhi")
    val uploadStorePassword = providers.gradleProperty("UPLOAD_STORE_PASSWORD")
        .orElse(providers.environmentVariable("UPLOAD_STORE_PASSWORD"))
        .getOrElse("")
    val uploadKeyPassword = providers.gradleProperty("UPLOAD_KEY_PASSWORD")
        .orElse(providers.environmentVariable("UPLOAD_KEY_PASSWORD"))
        .getOrElse("")

    signingConfigs {
        if (uploadStoreFilePath != null) {
            create("release") {
                storeFile = uploadStoreFilePath
                storePassword = uploadStorePassword
                keyAlias = uploadKeyAlias
                keyPassword = uploadKeyPassword
            }
        }
    }

    buildTypes {
        release {
            isMinifyEnabled = true
            isShrinkResources = true
            signingConfig = signingConfigs.findByName("release")
            proguardFiles(getDefaultProguardFile("proguard-android-optimize.txt"), "proguard-rules.pro")
        }
        create("benchmark") {
            initWith(getByName("release"))
            signingConfig = signingConfigs.getByName("debug")
            matchingFallbacks += listOf("release")
            isDebuggable = false
            isProfileable = true
        }
    }

    buildFeatures {
        buildConfig = false
    }
}

baselineProfile {
    // Output to src/main/generated/baselineProfiles/ (S3-15) so both release and benchmark package it.
    mergeIntoMain = true
}

dependencies {
    // app is the wiring module: it may depend on everything (docs/architecture.md#modules).
    implementation(projects.feature.home)
    implementation(projects.feature.board)
    implementation(projects.feature.autopilot)
    implementation(projects.feature.present)
    implementation(projects.feature.share)
    implementation(projects.feature.settings)

    implementation(projects.core.ai)
    implementation(projects.core.data)
    implementation(projects.core.designsystem)
    implementation(projects.core.domain)
    implementation(projects.core.ink)
    implementation(projects.core.model)
    implementation(projects.core.network)
    implementation(projects.core.recognition)

    implementation(libs.androidx.activity.compose)
    implementation(libs.androidx.core.ktx)
    implementation(libs.androidx.exifinterface)
    implementation(libs.androidx.hilt.lifecycle.viewModelCompose)
    implementation(libs.androidx.lifecycle.viewmodel.navigation3)
    implementation(libs.androidx.navigation3.runtime)
    implementation(libs.androidx.navigation3.ui)
    implementation(libs.androidx.profileinstaller)

    baselineProfile(projects.baselineprofile)

    testImplementation(projects.core.testing)
    testImplementation(libs.kotlinx.coroutines.test)

    androidTestImplementation(libs.androidx.compose.ui.test.junit4)
    androidTestImplementation(libs.androidx.test.core)
    androidTestImplementation(libs.androidx.test.ext.junit)
    androidTestImplementation(libs.androidx.test.runner)
    androidTestImplementation(libs.kotlin.test)

    androidTestUtil(libs.androidx.test.orchestrator)
}

@DisableCachingByDefault(because = "Parses a single merged manifest XML file.")
abstract class CheckNoBenchmarkSeedProviderTask : DefaultTask() {
    @get:InputFile
    @get:PathSensitive(PathSensitivity.NONE)
    abstract val mergedManifest: RegularFileProperty

    @get:OutputFile
    abstract val report: RegularFileProperty

    @TaskAction
    fun verify() {
        val manifestFile = mergedManifest.get().asFile
        val factory = DocumentBuilderFactory.newInstance().apply {
            isNamespaceAware = true
            isExpandEntityReferences = false
            setFeature(XMLConstants.FEATURE_SECURE_PROCESSING, true)
            setFeature("http://apache.org/xml/features/disallow-doctype-decl", true)
        }
        val providers = factory.newDocumentBuilder().parse(manifestFile).getElementsByTagName("provider")
        val offenders = mutableListOf<String>()
        for (i in 0 until providers.length) {
            val node = providers.item(i) as? Element ?: continue
            val name = node.getAttributeNS(ANDROID_NS, "name").ifEmpty { node.getAttribute("android:name") }
            val authorities = node.getAttributeNS(ANDROID_NS, "authorities")
                .ifEmpty { node.getAttribute("android:authorities") }
            if (name == BENCHMARK_SEED_PROVIDER_NAME ||
                name.endsWith(".BenchmarkSeedProvider") ||
                authorities.contains(BENCHMARK_SEED_AUTHORITY_SUFFIX)
            ) {
                offenders += "$name (authorities=$authorities)"
            }
        }
        report.get().asFile.apply {
            parentFile?.mkdirs()
            writeText(
                buildString {
                    appendLine("manifest: ${manifestFile.name}")
                    appendLine("offenders: ${offenders.ifEmpty { listOf("none") }.joinToString()}")
                    appendLine("status: ${if (offenders.isEmpty()) "OK" else "FAIL"}")
                },
            )
        }
        if (offenders.isNotEmpty()) {
            throw GradleException(
                "Merged manifest ${manifestFile.absolutePath} must not declare BenchmarkSeedProvider " +
                    "(R3): ${offenders.joinToString()}",
            )
        }
    }

    private companion object {
        const val BENCHMARK_SEED_PROVIDER_NAME = "com.chalkmate.app.benchmark.BenchmarkSeedProvider"
        const val BENCHMARK_SEED_AUTHORITY_SUFFIX = ".benchmark.seed"
        const val ANDROID_NS = "http://schemas.android.com/apk/res/android"
    }
}

androidComponents {
    listOf("debug", "release", "nonMinifiedRelease", "benchmarkRelease").forEach { buildType ->
        onVariants(selector().withBuildType(buildType)) { variant ->
            val task = tasks.register<CheckNoBenchmarkSeedProviderTask>(
                "check${variant.name.replaceFirstChar(Char::uppercase)}NoBenchmarkSeedProvider",
            ) {
                group = "verification"
                description = "Fails if BenchmarkSeedProvider leaks into the ${variant.name} merged manifest (R3)."
                mergedManifest.set(variant.artifacts.get(SingleArtifact.MERGED_MANIFEST))
                report.set(layout.buildDirectory.file("reports/manifest/${variant.name}-no-benchmark-seed.txt"))
            }
            tasks.named("check") { dependsOn(task) }
        }
    }
}
