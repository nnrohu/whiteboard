package com.chalkmate.core.model

import kotlinx.serialization.json.Json
import org.junit.jupiter.api.Test
import kotlin.random.Random
import kotlin.test.assertEquals
import kotlin.test.assertFails
import kotlin.test.assertFailsWith
import kotlin.test.assertFalse
import kotlin.test.assertTrue
import kotlin.time.Clock
import kotlin.time.Instant

class ModelIdsAndUlidTest {
    private val json = Json { ignoreUnknownKeys = false }

    @Test
    fun `ulid generation is deterministic, Crockford Base32 valid, and time-sortable`() {
        val fixedMillis = 1_766_048_400_000L
        val clock = FixedClock(Instant.fromEpochMilliseconds(fixedMillis))

        val first = Ulid.generate(clock, Random(SEED))
        val second = Ulid.generate(clock, Random(SEED))
        assertEquals(first, second)
        assertEquals(Ulid.LENGTH, first.length)
        assertTrue(Ulid.isValid(first))
        assertTrue(first.first() in '0'..'7')

        val later = Ulid.generate(fixedMillis + 1L, Random(SEED))
        assertTrue(first < later)

        assertTrue(Ulid.generate(0L, Random(SEED)).startsWith("0000000000"))
        assertTrue(Ulid.generate(Ulid.MAX_TIMESTAMP_MILLIS, Random(SEED)).startsWith("7ZZZZZZZZZ"))

        assertFailsWith<IllegalArgumentException> { Ulid.generate(-1L) }
        assertFailsWith<IllegalArgumentException> { Ulid.generate(Ulid.MAX_TIMESTAMP_MILLIS + 1L) }
        assertFalse(Ulid.isValid("80000000000000000000000000"))
        assertFalse(Ulid.isValid("01J9ZQ4X7M2K8B3N5P6R7S8T9I"))
    }

    @Test
    fun `ulid generator creates schema-valid typed ids`() {
        val generator = UlidGenerator(FixedClock(Instant.fromEpochMilliseconds(1_766_048_400_000L)), Random(SEED))
        assertTrue(Ulid.isValid(generator.nextOpId().value))
        assertTrue(Ulid.isValid(generator.nextGroupId().value))
        assertTrue(generator.nextBoardId().value.startsWith("b_"))
        assertTrue(generator.nextPageId().value.startsWith("p_"))
        assertTrue(generator.nextElementId().value.startsWith("e_"))
        assertTrue(generator.nextUserId().value.startsWith("u_"))
        assertTrue(generator.nextRunId().value.startsWith("run_"))
    }

    @Test
    fun `typed ids and color tokens enforce schema patterns and unbox in JSON`() {
        val boardId = BoardId("b_42")
        assertEquals(""""b_42"""", json.encodeToString(boardId))
        assertEquals(boardId, json.decodeFromString(""""b_42""""))

        PageId("p_3")
        ElementId("e_89")
        UserId("u_7")
        RunId("run_17")
        AssetId("a_leaf01")
        ColorToken("ink.default")
        ColorToken("highlight.yellow")

        assertFailsWith<IllegalArgumentException> { OpId("01J9Z...") }
        assertFailsWith<IllegalArgumentException> { GroupId("g_erase_1") }
        assertFailsWith<IllegalArgumentException> { BoardId("p_1") }
        assertFailsWith<IllegalArgumentException> { PageId("p_") }
        assertFailsWith<IllegalArgumentException> { ElementId("e_${"a".repeat(41)}") }
        assertFailsWith<IllegalArgumentException> { UserId("u_bad-char") }
        assertFailsWith<IllegalArgumentException> { RunId("r_1") }
        assertFailsWith<IllegalArgumentException> { AssetId("a_1_2") }
        assertFailsWith<IllegalArgumentException> { ColorToken("#FF0000") }
        assertFailsWith<IllegalArgumentException> { ColorToken("ink") }
    }

    @Test
    fun `author subtypes serialize with kind discriminator matching schema`() {
        val teacher: Author = Author.Teacher(UserId("u_7"))
        val teacherJson = json.encodeToString(Author.serializer(), teacher)
        assertEquals("""{"kind":"teacher","userId":"u_7"}""", teacherJson)
        assertEquals(teacher, json.decodeFromString(Author.serializer(), """{"kind":"teacher","userId":"u_7"}"""))

        val ai: Author = Author.Ai(RunId("run_17"))
        assertEquals(ai, json.decodeFromString(Author.serializer(), """{"kind":"ai","runId":"run_17"}"""))

        val system: Author = Author.System(SystemReason.TEMPLATE)
        assertEquals(system, json.decodeFromString(Author.serializer(), """{"kind":"system","reason":"template"}"""))

        assertFails { json.decodeFromString(Author.serializer(), """{"kind":"ai"}""") }
        assertFails {
            json.decodeFromString(Author.serializer(), """{"kind":"ai","runId":"run_17","userId":"u_7"}""")
        }
    }

    private class FixedClock(private val instant: Instant) : Clock {
        override fun now(): Instant = instant
    }

    private companion object {
        const val SEED = 42
    }
}
