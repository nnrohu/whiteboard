package com.chalkmate.core.model

import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonNull
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.booleanOrNull
import kotlinx.serialization.json.doubleOrNull
import org.junit.jupiter.api.DynamicTest
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.TestFactory
import java.io.File
import kotlin.test.assertEquals
import kotlin.test.assertFails
import kotlin.test.assertFailsWith
import kotlin.test.assertFalse
import kotlin.test.assertIs
import kotlin.test.assertTrue
import kotlin.time.Instant

class CanvasOpFixturesTest {
    private val repoRoot: File = generateSequence(File("").absoluteFile) { it.parentFile }
        .firstOrNull { File(it, "settings.gradle.kts").isFile }
        ?: error("No settings.gradle.kts above ${File("").absolutePath}")

    private val fixturesDir = File(repoRoot, "contracts/fixtures/canvas-ops")

    private fun fixtureFiles(kind: String): List<File> =
        File(fixturesDir, kind).listFiles { file -> file.extension == "json" }.orEmpty().sortedBy { it.name }

    @Test
    fun `both valid and invalid fixture folders exist and are non-empty`() {
        assertTrue(fixtureFiles("valid").isNotEmpty(), "No valid fixtures in ${fixturesDir.absolutePath}")
        assertTrue(fixtureFiles("invalid").isNotEmpty(), "No invalid fixtures in ${fixturesDir.absolutePath}")
    }

    @TestFactory
    fun `every valid fixture decodes and re-encodes to equivalent JSON`(): List<DynamicTest> =
        fixtureFiles("valid").filterNot(::isDeferredToS202).map { file ->
            DynamicTest.dynamicTest(file.name) {
                val originalText = file.readText()
                val op = CanvasOpJson.decodeOp(originalText)
                val reencodedText = CanvasOpJson.encodeOp(op)
                assertEquals(op, CanvasOpJson.decodeOp(reencodedText), "Round-trip mismatch for ${file.name}")

                val expectedJson = CanvasOpJson.format.parseToJsonElement(originalText)
                val actualJson = CanvasOpJson.format.parseToJsonElement(reencodedText)
                assertJsonEquivalent(expectedJson, actualJson, path = file.name)
            }
        }

    // core:model supports canvas-ops 1.0 only until S2-02 adds 1.1 and groupId.
    // Remove this skip in S2-02 so every valid fixture round-trips through CanvasOpJson.
    private fun isDeferredToS202(file: File): Boolean {
        val json = CanvasOpJson.format.parseToJsonElement(file.readText()) as? JsonObject ?: return false
        val version = (json["schemaVersion"] as? JsonPrimitive)?.takeIf { it.isString }?.content
        return version == "1.1"
    }

    @TestFactory
    fun `every invalid fixture is rejected on decode`(): List<DynamicTest> = fixtureFiles("invalid").map { file ->
        DynamicTest.dynamicTest(file.name) {
            assertFails("Expected ${file.name} to fail decoding") { CanvasOpJson.decodeOp(file.readText()) }
        }
    }

    @Test
    fun `valid fixtures decode to expected subtypes, omit nulls, and helper codecs round-trip`() {
        val validDir = File(fixturesDir, "valid")
        val strokeOp = CanvasOpJson.decodeOp(File(validDir, "add-stroke-by-teacher.json").readText())
        assertIs<CanvasOp.AddElement>(strokeOp)
        val stroke = assertIs<Element.Stroke>(strokeOp.element)
        assertIs<Author.Teacher>(strokeOp.author)
        val strokeJson = CanvasOpJson.encodeOp(strokeOp)
        assertFalse(""""revertsOpId"""" in strokeJson)
        assertFalse(""""rotation"""" in strokeJson)

        val updateOp = CanvasOpJson.decodeOp(File(validDir, "update-element-text-style.json").readText())
        assertIs<TextStyle>(assertIs<CanvasOp.UpdateElement>(updateOp).changes.style)
        val shapeUpdateOp = CanvasOpJson.decodeOp(File(validDir, "update-element-shape-style.json").readText())
        assertIs<ShapeStyle>(assertIs<CanvasOp.UpdateElement>(shapeUpdateOp).changes.style)
        assertIs<CanvasOp.RemoveElement>(CanvasOpJson.decodeOp(File(validDir, "remove-element-undo.json").readText()))
        val createPageOp = CanvasOpJson.decodeOp(File(validDir, "create-page-by-system.json").readText())
        assertEquals(
            SystemReason.TEMPLATE,
            assertIs<Author.System>(assertIs<CanvasOp.CreatePage>(createPageOp).author).reason,
        )
        assertIs<CanvasOp.RemovePage>(CanvasOpJson.decodeOp(File(validDir, "remove-page.json").readText()))

        assertFailsWith<IllegalArgumentException> { ElementChanges() }
        assertFailsWith<IllegalArgumentException> {
            CanvasOp.RemovePage(
                OpId("01J9ZQ4X7M2K8B3N5P6R7S8T9W"),
                BoardId("b_1"),
                PageId("p_1"),
                strokeOp.author,
                Instant.parse("2026-12-18T09:00:00Z"),
                schemaVersion = "2.0",
            )
        }
        assertEquals(stroke, CanvasOpJson.decodeElement(CanvasOpJson.encodeElement(stroke)))
        val board = Board(BoardId("b_1"), listOf(Page(PageId("p_1"), elements = listOf(stroke))))
        assertEquals(board, CanvasOpJson.decodeBoard(CanvasOpJson.encodeBoard(board)))
        assertEquals(listOf(strokeOp), CanvasOpJson.decodeOps(CanvasOpJson.encodeOps(listOf(strokeOp))))
    }

    private fun assertJsonEquivalent(expected: JsonElement, actual: JsonElement, path: String) {
        when (expected) {
            is JsonObject -> {
                assertIs<JsonObject>(actual, "Expected JSON object at $path")
                assertEquals(expected.keys, actual.keys, "Object keys differ at $path")
                expected.keys.forEach { key ->
                    assertJsonEquivalent(expected.getValue(key), actual.getValue(key), "$path.$key")
                }
            }

            is JsonArray -> {
                assertIs<JsonArray>(actual, "Expected JSON array at $path")
                assertEquals(expected.size, actual.size, "Array size differs at $path")
                expected.forEachIndexed { i, element -> assertJsonEquivalent(element, actual[i], "$path[$i]") }
            }

            JsonNull -> assertEquals(JsonNull, actual, "Expected null at $path")

            is JsonPrimitive -> {
                assertIs<JsonPrimitive>(actual, "Expected primitive at $path")
                assertEquals(expected.isString, actual.isString, "String vs non-string differs at $path")
                if (expected.isString) {
                    assertEquals(expected.content, actual.content, "String value differs at $path")
                } else if (expected.booleanOrNull != null || actual.booleanOrNull != null) {
                    assertEquals(expected.booleanOrNull, actual.booleanOrNull, "Boolean differs at $path")
                } else {
                    val e = expected.doubleOrNull
                    val a = actual.doubleOrNull
                    assertTrue(e != null && a != null && e == a, "Number differs at $path: $expected vs $actual")
                }
            }
        }
    }
}
