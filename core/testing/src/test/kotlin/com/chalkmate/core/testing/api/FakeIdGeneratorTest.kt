package com.chalkmate.core.testing.api

import com.chalkmate.core.model.Ulid
import org.junit.jupiter.api.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotEquals
import kotlin.test.assertTrue
import kotlin.time.Duration.Companion.milliseconds
import kotlin.time.Instant

class FakeIdGeneratorTest {
    @Test
    fun `emits deterministic schema-valid ids and responds to clock progression`() {
        val clock = FakeClock()
        assertEquals(FakeClock.DEFAULT_INSTANT, clock.now())
        assertEquals(FakeClock.DEFAULT_INSTANT, clock.now())

        val genA = FakeIdGenerator(clock)
        val genB = FakeIdGenerator(FakeClock())
        assertEquals(genA.nextOpId(), genB.nextOpId())
        assertEquals(genA.nextGroupId(), genB.nextGroupId())
        assertEquals(genA.nextBoardId(), genB.nextBoardId())
        assertEquals(genA.nextPageId(), genB.nextPageId())
        assertEquals(genA.nextElementId(), genB.nextElementId())
        assertEquals(genA.nextUserId(), genB.nextUserId())
        assertEquals(genA.nextRunId(), genB.nextRunId())

        clock.advanceBy(5.milliseconds)
        val opEarlier = genA.nextOpId()
        assertTrue(Ulid.isValid(opEarlier.value))
        assertTrue(Ulid.isValid(genA.nextGroupId().value))

        clock.setNow(Instant.parse("2026-12-19T10:00:00Z"))
        val opLater = genA.nextOpId()
        assertNotEquals(opEarlier, opLater)
        assertTrue(opEarlier.value < opLater.value)
    }
}
