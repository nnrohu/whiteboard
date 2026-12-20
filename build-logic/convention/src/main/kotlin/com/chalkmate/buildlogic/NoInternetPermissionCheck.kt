package com.chalkmate.buildlogic

import com.android.build.api.artifact.SingleArtifact
import com.android.build.api.variant.ApplicationAndroidComponentsExtension
import org.gradle.api.DefaultTask
import org.gradle.api.GradleException
import org.gradle.api.Project
import org.gradle.api.file.RegularFileProperty
import org.gradle.api.tasks.InputFile
import org.gradle.api.tasks.OutputFile
import org.gradle.api.tasks.PathSensitive
import org.gradle.api.tasks.PathSensitivity
import org.gradle.api.tasks.TaskAction
import org.gradle.kotlin.dsl.assign
import org.gradle.kotlin.dsl.configure
import org.gradle.kotlin.dsl.register
import org.gradle.work.DisableCachingByDefault
import org.w3c.dom.Element
import java.io.File
import javax.xml.XMLConstants
import javax.xml.parsers.DocumentBuilderFactory

private const val INTERNET_PERMISSION = "android.permission.INTERNET"
private const val ANDROID_NAMESPACE = "http://schemas.android.com/apk/res/android"
private val PERMISSION_ELEMENTS = setOf("uses-permission", "uses-permission-sdk-23")

/**
 * Registers `checkReleaseNoInternetPermission` against the release variant's merged manifest and
 * wires it into `check` (`S1-19`, `docs/specs/board-core.md` S4).
 */
internal fun Project.configureReleaseNoInternetPermissionCheck() {
    extensions.configure<ApplicationAndroidComponentsExtension> {
        onVariants(selector().withBuildType("release")) { variant ->
            val taskName = "check${variant.name.replaceFirstChar(Char::uppercase)}NoInternetPermission"
            val checkTask = tasks.register<CheckNoInternetPermissionTask>(taskName) {
                group = "verification"
                description = "Fails if the ${variant.name} merged manifest declares $INTERNET_PERMISSION."
                mergedManifest = variant.artifacts.get(SingleArtifact.MERGED_MANIFEST)
                report = layout.buildDirectory.file("reports/manifest/${variant.name}-no-internet.txt")
            }
            tasks.named("check") { dependsOn(checkTask) }
        }
    }
}

@DisableCachingByDefault(because = "Parses a single merged manifest XML file.")
abstract class CheckNoInternetPermissionTask : DefaultTask() {
    @get:InputFile
    @get:PathSensitive(PathSensitivity.NONE)
    abstract val mergedManifest: RegularFileProperty

    @get:OutputFile
    abstract val report: RegularFileProperty

    @TaskAction
    fun check() {
        val manifestFile = mergedManifest.get().asFile
        val permissions = readUsesPermissions(manifestFile)
        val hasInternet = INTERNET_PERMISSION in permissions
        val reportText = buildString {
            appendLine("manifest: ${manifestFile.name}")
            appendLine("uses-permission: ${permissions.ifEmpty { listOf("none") }.joinToString()}")
            appendLine("status: ${if (hasInternet) "FAIL" else "OK"}")
        }
        report.get().asFile.apply {
            parentFile?.mkdirs()
            writeText(reportText)
        }
        if (hasInternet) {
            throw GradleException(
                "Release merged manifest ${manifestFile.absolutePath} declares $INTERNET_PERMISSION, " +
                    "which violates the Sprint 1 offline requirement (docs/specs/board-core.md S4).",
            )
        }
    }
}

private fun readUsesPermissions(manifestFile: File): List<String> {
    val factory = DocumentBuilderFactory.newInstance().apply {
        isNamespaceAware = true
        isExpandEntityReferences = false
        setFeature(XMLConstants.FEATURE_SECURE_PROCESSING, true)
        setFeature("http://apache.org/xml/features/disallow-doctype-decl", true)
    }
    val root = factory.newDocumentBuilder().parse(manifestFile).documentElement
    val children = root?.childNodes
    val result = mutableListOf<String>()
    if (children != null) {
        for (i in 0 until children.length) {
            val node = children.item(i)
            val tag = (node.localName ?: (node as? Element)?.tagName)
            if (node is Element && tag in PERMISSION_ELEMENTS) {
                val permissionName = node.getAttributeNS(ANDROID_NAMESPACE, "name")
                    .ifEmpty { node.getAttribute("android:name") }
                if (permissionName.isNotEmpty()) {
                    result += permissionName
                }
            }
        }
    }
    return result
}
