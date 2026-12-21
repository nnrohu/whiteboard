package com.chalkmate.architecture

import org.junit.jupiter.api.Test
import java.io.File
import kotlin.test.assertTrue
import kotlin.test.fail

/**
 * ARCH-006: module build files apply only `chalkmate.*` convention plugins, including one that
 * registers `checkModuleDependencies` (rule 5). Without this, a module could apply
 * `com.android.library` directly and skip the module graph check, ktlint and detekt.
 */
class ModuleBuildFileTest {
    private val root: File = generateSequence(File("").absoluteFile) { it.parentFile }
        .firstOrNull { File(it, "settings.gradle.kts").isFile }
        ?: fail("No settings.gradle.kts above ${File("").absolutePath}")

    private val modules: List<String> = INCLUDE.findAll(File(root, "settings.gradle.kts").readText())
        .map { it.groupValues[1] }
        .toList()

    @Test
    fun `settings includes the modules`() {
        assertTrue(
            ":app" in modules &&
                ":baselineprofile" in modules &&
                ":benchmarks" in modules &&
                ":e2e" in modules &&
                modules.size > 1,
            "Missing required modules in settings.gradle.kts: $modules",
        )
    }

    @Test
    fun `modules apply only convention plugins`() {
        val problems = modules.mapNotNull { module ->
            val file = File(root, module.removePrefix(":").replace(':', '/') + "/build.gradle.kts")
            if (!file.isFile) return@mapNotNull "$module: no build.gradle.kts"
            val text = file.readText()
            val block = PLUGINS_BLOCK.find(text)?.groupValues?.get(1)
                ?: return@mapNotNull "$module: no plugins {} block"
            val entries = block.lines().map { it.trim() }.filter { it.isNotEmpty() && !it.startsWith("//") }
            val conventions = entries.mapNotNull { CONVENTION_ALIAS.matchEntire(it)?.groupValues?.get(1) }
            when {
                conventions.size != entries.size ->
                    "$module: applies ${entries - conventions.map { "alias(libs.plugins.chalkmate.$it)" }.toSet()}"

                conventions.none { it in BASE_CONVENTIONS } ->
                    "$module: applies none of ${BASE_CONVENTIONS.map { "chalkmate.$it" }}"

                APPLY_CALL.containsMatchIn(text) -> "$module: applies a plugin outside the plugins {} block"

                else -> null
            }
        }
        if (problems.isNotEmpty()) {
            fail(
                """
                |ARCH-006: module build files apply only chalkmate.* convention plugins.
                |Reason: the conventions add the module graph check, ktlint, detekt and lint (docs/architecture.md, rule 5).
                |How to fix: use alias(libs.plugins.chalkmate.<convention>) and add what you need to the convention
                |in build-logic (owner: A0), or ask A0 for a new convention.
                |Problems:
                |${problems.joinToString("\n|") { "- $it" }}
                """.trimMargin(),
            )
        }
    }

    private companion object {
        val INCLUDE = Regex("""^\s*include\("(:[^"]+)"\)""", RegexOption.MULTILINE)
        val PLUGINS_BLOCK = Regex("""^plugins \{\n(.*?)^}""", setOf(RegexOption.MULTILINE, RegexOption.DOT_MATCHES_ALL))
        val CONVENTION_ALIAS = Regex("""alias\(libs\.plugins\.chalkmate\.([a-z.]+)\)""")
        val APPLY_CALL = Regex("""\bapply\s*\(\s*plugin\b""")

        /** Conventions that register checkModuleDependencies, directly or through another convention. */
        val BASE_CONVENTIONS = setOf(
            "android.application",
            "android.library",
            "android.library.compose",
            "android.feature",
            "android.test",
            "jvm.library",
        )
    }
}
