package com.chalkmate.buildlogic

import com.android.build.api.artifact.SingleArtifact
import com.android.build.api.variant.ApplicationAndroidComponentsExtension
import org.gradle.api.DefaultTask
import org.gradle.api.GradleException
import org.gradle.api.Project
import org.gradle.api.file.RegularFileProperty
import org.gradle.api.provider.Property
import org.gradle.api.tasks.Input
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

private const val ANDROID_NAMESPACE = "http://schemas.android.com/apk/res/android"
private val PERMISSION_ELEMENTS = setOf("uses-permission", "uses-permission-sdk-23")
private val BASE_ALLOWED_PERMISSIONS = setOf(
    "android.permission.INTERNET",
    "android.permission.ACCESS_NETWORK_STATE",
    "android.permission.WAKE_LOCK",
    "android.permission.RECEIVE_BOOT_COMPLETED",
    "android.permission.FOREGROUND_SERVICE",
)
private const val DYNAMIC_RECEIVER_SUFFIX = ".DYNAMIC_RECEIVER_NOT_EXPORTED_PERMISSION"

/**
 * Registers `checkReleaseAllowedPermissions` against the release variant's merged manifest and
 * wires it into `check` (`ADR 0015`, `S12-01`). Only ML Kit model-download network permissions and
 * AndroidX's internal non-exported receiver permission are permitted; storage, camera, microphone,
 * and location permissions remain banned.
 */
internal fun Project.configureReleaseAllowedPermissionsCheck() {
    extensions.configure<ApplicationAndroidComponentsExtension> {
        onVariants(selector().withBuildType("release")) { variant ->
            val taskName = "check${variant.name.replaceFirstChar(Char::uppercase)}AllowedPermissions"
            val checkTask = tasks.register<CheckAllowedPermissionsTask>(taskName) {
                group = "verification"
                description = "Fails if the ${variant.name} merged manifest declares unapproved permissions."
                mergedManifest = variant.artifacts.get(SingleArtifact.MERGED_MANIFEST)
                applicationId = variant.applicationId
                report = layout.buildDirectory.file("reports/manifest/${variant.name}-allowed-permissions.txt")
            }
            tasks.named("check") { dependsOn(checkTask) }
        }
    }
}

@DisableCachingByDefault(because = "Parses a single merged manifest XML file.")
abstract class CheckAllowedPermissionsTask : DefaultTask() {
    @get:InputFile
    @get:PathSensitive(PathSensitivity.NONE)
    abstract val mergedManifest: RegularFileProperty

    @get:Input
    abstract val applicationId: Property<String>

    @get:OutputFile
    abstract val report: RegularFileProperty

    @TaskAction
    fun check() {
        val manifestFile = mergedManifest.get().asFile
        val permissions = readUsesPermissions(manifestFile)
        val allowed = BASE_ALLOWED_PERMISSIONS + "${applicationId.get()}$DYNAMIC_RECEIVER_SUFFIX"
        val disallowed = permissions.filterNot { it in allowed }
        val reportText = buildString {
            appendLine("manifest: ${manifestFile.name}")
            appendLine("allowed: ${allowed.sorted().joinToString()}")
            appendLine("uses-permission: ${permissions.ifEmpty { listOf("none") }.joinToString()}")
            appendLine("disallowed: ${disallowed.ifEmpty { listOf("none") }.joinToString()}")
            appendLine("status: ${if (disallowed.isEmpty()) "OK" else "FAIL"}")
        }
        report.get().asFile.apply {
            parentFile?.mkdirs()
            writeText(reportText)
        }
        if (disallowed.isNotEmpty()) {
            throw GradleException(
                "Release merged manifest ${manifestFile.absolutePath} declares unapproved permission(s): " +
                    "${disallowed.joinToString()} (ADR 0015).",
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
