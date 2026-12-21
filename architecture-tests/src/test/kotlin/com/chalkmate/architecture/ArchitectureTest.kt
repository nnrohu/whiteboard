package com.chalkmate.architecture

import com.lemonappdev.konsist.api.Konsist
import com.lemonappdev.konsist.api.declaration.KoFileDeclaration
import com.lemonappdev.konsist.api.verify.KoRule
import com.lemonappdev.konsist.api.verify.assertNotEmpty
import com.lemonappdev.konsist.api.verify.assertTrue
import org.junit.jupiter.api.Test

/**
 * The dependency rules from docs/architecture.md#dependency-rules, checked on every module's
 * production code. Failure messages explain the rule so an agent can fix the code.
 */
class ArchitectureTest {
    private val production = Konsist.scopeFromProduction().files
        .filter {
            it.moduleName.startsWith("core/") ||
                it.moduleName.startsWith("feature/") ||
                it.moduleName in APP_AND_TEST_APK_MODULES
        }

    @Test
    fun `konsist finds the app sources`() {
        Konsist.scopeFromModule(":app").files.assertNotEmpty(
            additionalMessage = "Konsist found no files in :app, so the other rules would pass vacuously.",
        )
    }

    @Test
    fun `features never import other features`() {
        production.filter { it.moduleName.startsWith("feature/") }.assertTrue(
            rule = KoRule(
                id = "ARCH-001",
                title = "Features never import other features.",
                reason = "Features are built in parallel by different agents and must stay independent.",
                description = "A feature talks to another feature only through navigation wired in :app.",
                howToFix = "Take a lambda for outgoing navigation, or move shared code to core:domain or core:ui.",
                goodExample = "fun HomeScreen(onOpenBoard: (BoardId) -> Unit)",
                badExample = "import com.chalkmate.feature.board.api.BoardScreen // inside feature:home",
            ),
        ) { file ->
            val own = file.moduleName.removePrefix("feature/")
            file.importNames().none { it.startsWith("com.chalkmate.feature.") && moduleOf(it) != "feature/$own" }
        }
    }

    @Test
    fun `model and domain are pure Kotlin`() {
        production.filter { it.moduleName == "core/model" || it.moduleName == "core/domain" }.assertTrue(
            rule = KoRule(
                id = "ARCH-002",
                title = "core:model and core:domain are pure Kotlin.",
                reason = "The domain must not depend on Android, UI, storage or network code (ADR 0001).",
                description = "Allowed imports: $PURE_KOTLIN_ALLOWED, and core:model / core:domain themselves.",
                howToFix = "Define an interface in core:domain and implement it in a data or platform module.",
                goodExample = "interface BoardRepository { fun board(id: BoardId): Flow<Board> }",
                badExample = "import androidx.room.Dao // inside core:domain",
            ),
        ) { file ->
            file.importNames().all { name ->
                PURE_KOTLIN_ALLOWED.any { name.startsWith(it) } ||
                    name.startsWith("com.chalkmate.core.model.") ||
                    (file.moduleName == "core/domain" && name.startsWith("com.chalkmate.core.domain."))
            }
        }
    }

    @Test
    fun `each technology is used by one module only`() {
        production.assertTrue(
            rule = KoRule(
                id = "ARCH-003",
                title = "Only the owning module imports Room, HTTP clients, Jetpack Ink or an ML Kit API.",
                reason = "Swapping or upgrading a technology must touch one module, owned by one role.",
                description = TECHNOLOGY_OWNERS.entries.joinToString("; ") { (prefix, module) -> "$prefix -> $module" },
                howToFix = "Call an interface from core:domain; the owning module implements it.",
                goodExample = "class BoardViewModel(private val boards: BoardRepository)",
                badExample = "import androidx.room.Query // inside feature:board",
            ),
        ) { file ->
            file.importNames().all { name ->
                TECHNOLOGY_OWNERS.entries.none { (prefix, owner) ->
                    name.startsWith(prefix) && file.moduleName != owner
                }
            }
        }
    }

    @Test
    fun `other modules are used only through their api package`() {
        production.assertTrue(
            rule = KoRule(
                id = "ARCH-004",
                title = "Import another module's code only from its api package.",
                reason = "The api package is the module's public contract; everything else may change freely.",
                description = "Applies to com.chalkmate.<core|feature>.<module>.*; " +
                    "core:model and core:designsystem are exempt.",
                howToFix = "Use a type from the module's api package, or ask its owner to move the type there.",
                goodExample = "import com.chalkmate.core.domain.api.BoardRepository",
                badExample = "import com.chalkmate.core.data.room.BoardDao",
            ),
        ) { file ->
            file.importNames().all { name ->
                val target = moduleOf(name) ?: return@all true
                target == file.moduleName ||
                    target in API_EXEMPT ||
                    name.startsWith("com.chalkmate." + target.replace('/', '.') + ".api.")
            }
        }
    }

    @Test
    fun `module code lives in its module package`() {
        production.assertTrue(
            rule = KoRule(
                id = "ARCH-005",
                title = "Each module's code lives in com.chalkmate.<module path>.",
                reason = "The other rules find a module from its package name.",
                description = "core:data -> com.chalkmate.core.data, feature:home -> com.chalkmate.feature.home, " +
                    "app -> com.chalkmate.app.",
                howToFix = "Move the file into the module's package.",
                goodExample = "package com.chalkmate.core.data.api",
                badExample = "package com.chalkmate.data // inside core:data",
            ),
        ) { file ->
            val expected = "com.chalkmate." + file.moduleName.replace('/', '.')
            val pkg = file.packagee?.name.orEmpty()
            pkg == expected || pkg.startsWith("$expected.")
        }
    }

    private fun KoFileDeclaration.importNames() = imports.map { it.name }

    /** "com.chalkmate.core.data.api.Foo" -> "core/data"; null for anything outside our modules. */
    private fun moduleOf(importName: String): String? {
        val parts = importName.split('.')
        if (parts.size < 4 || parts[0] != "com" || parts[1] != "chalkmate") return null
        return when (parts[2]) {
            "app" -> "app"
            "core", "feature" -> "${parts[2]}/${parts[3]}"
            else -> null
        }
    }

    private companion object {
        val PURE_KOTLIN_ALLOWED = listOf("kotlin.", "kotlinx.coroutines.", "kotlinx.serialization.", "javax.inject.")

        val TECHNOLOGY_OWNERS = mapOf(
            "androidx.room." to "core/data",
            "io.ktor." to "core/network",
            "okhttp3." to "core/network",
            "retrofit2." to "core/network",
            "androidx.ink." to "core/ink",
            "com.google.mlkit.vision.digitalink." to "core/recognition",
            "com.google.mlkit.genai." to "core/ai",
        )

        val API_EXEMPT = setOf("core/model", "core/designsystem")
        val APP_AND_TEST_APK_MODULES = setOf("app", "baselineprofile", "benchmarks", "e2e")
    }
}
