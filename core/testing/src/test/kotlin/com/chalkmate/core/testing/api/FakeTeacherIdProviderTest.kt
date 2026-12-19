package com.chalkmate.core.testing.api

import com.chalkmate.core.model.UserId
import kotlinx.coroutines.test.runTest
import org.junit.jupiter.api.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull
import kotlin.test.assertTrue

class FakeTeacherIdProviderTest {
    @Test
    fun `lazily creates and reuses one deterministic teacher id`() = runTest {
        val provider = FakeTeacherIdProvider()
        assertNull(provider.currentTeacherId)
        assertEquals(0, provider.generationCount)

        val first = provider.getOrCreateTeacherId()
        val second = provider.getOrCreateTeacherId()
        assertEquals(first, second)
        assertEquals(1, provider.generationCount)
        assertTrue(first.value.startsWith("u_"))
        assertEquals(first, FakeTeacherIdProvider().getOrCreateTeacherId())
    }

    @Test
    fun `respects initial id and explicit setTeacherId overrides`() = runTest {
        val initial = UserId("u_initial42")
        val provider = FakeTeacherIdProvider(initialTeacherId = initial)
        assertEquals(initial, provider.getOrCreateTeacherId())
        assertEquals(0, provider.generationCount)

        provider.setTeacherId(null)
        val regenerated = provider.getOrCreateTeacherId()
        assertEquals(1, provider.generationCount)
        assertEquals(regenerated, provider.currentTeacherId)
    }
}
