package com.chalkmate.core.model

import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonNull
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.booleanOrNull
import kotlinx.serialization.json.doubleOrNull
import org.junit.jupiter.api.Assumptions.assumeTrue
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
    private companion object {
        /** canvas-ops versions core:model reads. Add a version in the PR that teaches the model to read it. */
        val MODEL_SCHEMA_VERSIONS: Set<String> = setOf("1.0", "1.1", "1.2", "1.3", "1.4", "1.5", "1.6")
    }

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
        fixtureFiles("valid").map { file ->
            DynamicTest.dynamicTest(file.name) {
                val originalText = file.readText()
                val version = CanvasOpJson.format.parseToJsonElement(originalText)
                    .let { (it as JsonObject)["schemaVersion"] as? JsonPrimitive }?.content
                // Contract first: a schema version lands in contracts/ before core:model reads it. Such
                // fixtures show as skipped, not passed, until the model task adds the version here.
                assumeTrue(version in MODEL_SCHEMA_VERSIONS) {
                    "canvas-ops $version is not read by core:model yet; ${file.name} skipped"
                }
                val op = CanvasOpJson.decodeOp(originalText)
                val reencodedText = CanvasOpJson.encodeOp(op)
                assertEquals(op, CanvasOpJson.decodeOp(reencodedText), "Round-trip mismatch for ${file.name}")

                val expectedJson = CanvasOpJson.format.parseToJsonElement(originalText)
                val actualJson = CanvasOpJson.format.parseToJsonElement(reencodedText)
                assertJsonEquivalent(expectedJson, actualJson, path = file.name)
            }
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

    @Test
    fun `schemaVersion helper and groupId validation follow canvas-ops 1_1 rules`() {
        val opId = OpId("01J9ZQ4X7M2K8B3N5P6R7S8T9W")
        val groupId = GroupId("01J9ZQ4X7M2K8B3N5P6R7S8T9X")
        val boardId = BoardId("b_1")
        val pageId = PageId("p_1")
        val author = Author.Teacher(UserId("u_7"))
        val createdAt = Instant.parse("2026-12-21T09:00:00Z")

        assertEquals(CanvasOp.SCHEMA_VERSION_1_0, CanvasOp.schemaVersionFor(null))
        assertEquals(CanvasOp.SCHEMA_VERSION_1_1, CanvasOp.schemaVersionFor(groupId))

        val ungrouped = CanvasOp.RemovePage(opId, boardId, pageId, author, createdAt)
        assertEquals("1.0", ungrouped.schemaVersion)
        val ungroupedJson = CanvasOpJson.encodeOp(ungrouped)
        assertFalse(""""groupId"""" in ungroupedJson)
        assertEquals(ungrouped, CanvasOpJson.decodeOp(ungroupedJson))

        val grouped = CanvasOp.RemovePage(opId, boardId, pageId, author, createdAt, groupId = groupId)
        assertEquals("1.1", grouped.schemaVersion)
        val groupedJson = CanvasOpJson.encodeOp(grouped)
        assertTrue(""""groupId":"${groupId.value}"""" in groupedJson)
        assertEquals(grouped, CanvasOpJson.decodeOp(groupedJson))

        val ungroupedV11 = CanvasOp.RemovePage(
            opId,
            boardId,
            pageId,
            author,
            createdAt,
            schemaVersion = CanvasOp.SCHEMA_VERSION_1_1,
        )
        val ungroupedV11Json = CanvasOpJson.encodeOp(ungroupedV11)
        assertTrue(""""schemaVersion":"1.1"""" in ungroupedV11Json)
        assertFalse(""""groupId"""" in ungroupedV11Json)
        assertEquals(ungroupedV11, CanvasOpJson.decodeOp(ungroupedV11Json))

        assertFailsWith<IllegalArgumentException> {
            CanvasOp.RemovePage(
                opId,
                boardId,
                pageId,
                author,
                createdAt,
                groupId = groupId,
                schemaVersion = CanvasOp.SCHEMA_VERSION_1_0,
            )
        }
        assertFailsWith<IllegalArgumentException> {
            CanvasOp.RemovePage(opId, boardId, pageId, author, createdAt, schemaVersion = "1.2")
        }
        assertFailsWith<IllegalArgumentException> {
            CanvasOp.RemovePage(opId, boardId, pageId, author, createdAt, schemaVersion = "2.0")
        }
        val badDecode12 = CanvasOpJson.decodeOpOrThrowMessage(ungroupedJson.replace("\"1.0\"", "\"1.2\""))
        assertTrue("1.2" in badDecode12 && "1.0" in badDecode12 && "1.1" in badDecode12)
        val badDecode20 = CanvasOpJson.decodeOpOrThrowMessage(ungroupedJson.replace("\"1.0\"", "\"2.0\""))
        assertTrue("2.0" in badDecode20)
    }

    private fun CanvasOpJson.decodeOpOrThrowMessage(json: String): String =
        assertFailsWith<IllegalArgumentException> { decodeOp(json) }.message.orEmpty()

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
