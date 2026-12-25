package com.chalkmate.core.testing.api

import kotlinx.coroutines.test.runTest
import org.junit.jupiter.api.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith

class FakePreviewCacheManagerTest {
    @Test
    fun `reports size clears bytes injects failure and resets cleanly`() = runTest {
        val fake = FakePreviewCacheManager(initialBytes = 2048L)
        assertEquals(2048L, fake.getCacheSizeBytes())
        assertEquals(1, fake.getCacheSizeCallCount)

        assertEquals(2048L, fake.clearCache())
        assertEquals(1, fake.clearCacheCallCount)
        assertEquals(0L, fake.getCacheSizeBytes())

        fake.setCacheSizeBytes(-5L)
        assertEquals(0L, fake.getCacheSizeBytes())

        fake.failNextWith(IllegalStateException("disk busy"))
        assertFailsWith<IllegalStateException> { fake.clearCache() }

        fake.reset(initialBytes = 512L)
        assertEquals(0, fake.getCacheSizeCallCount)
        assertEquals(0, fake.clearCacheCallCount)
        assertEquals(512L, fake.getCacheSizeBytes())
    }
}
