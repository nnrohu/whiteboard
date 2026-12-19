package com.chalkmate.core.testing.api

import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.TestDispatcher
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.withContext
import org.junit.jupiter.api.Test
import kotlin.test.assertEquals
import kotlin.test.assertSame
import kotlin.time.Duration.Companion.milliseconds

class FakeDispatcherProviderTest {
    @Test
    fun `shares scheduler with runTest across main, io, and default dispatchers`() = runTest {
        val dispatchers = FakeDispatcherProvider(testScheduler)
        assertSame(dispatchers.main, dispatchers.io)
        assertSame(dispatchers.main, dispatchers.default)

        val steps = mutableListOf<String>()
        val job = launch(dispatchers.io) {
            delay(500.milliseconds)
            withContext(dispatchers.default) { steps += "work" }
            withContext(dispatchers.main) { steps += "ui" }
        }
        assertEquals(emptyList(), steps)
        job.join()
        assertEquals(listOf("work", "ui"), steps)
    }

    @Test
    fun `default constructor creates one shared TestDispatcher scheduler`() = runTest {
        val dispatcher = StandardTestDispatcher(testScheduler)
        val defaultProvider = FakeDispatcherProvider()
        val explicitProvider = FakeDispatcherProvider(dispatcher)

        assertSame(dispatcher, explicitProvider.main)
        assertSame(dispatcher, explicitProvider.io)
        assertSame(dispatcher, explicitProvider.default)
        assertSame(
            (defaultProvider.main as TestDispatcher).scheduler,
            (defaultProvider.io as TestDispatcher).scheduler,
        )
    }
}
