package com.chalkmate.core.data.di

import com.chalkmate.core.testing.api.FakeDispatcherProvider
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.isActive
import kotlinx.coroutines.test.TestCoroutineScheduler
import org.junit.jupiter.api.Test
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class SettingsModuleScopeTest {
    @Test
    fun `dataStoreScope inherits cancellation from injected applicationScope`() {
        val dispatchers = FakeDispatcherProvider(TestCoroutineScheduler())
        val parentScope = CoroutineScope(SupervisorJob() + dispatchers.default)
        val childScope = dataStoreScope(parentScope, dispatchers)
        assertTrue(childScope.isActive)

        parentScope.coroutineContext[Job]?.cancel(CancellationException("shutdown"))
        assertFalse(childScope.isActive)
    }

    @Test
    fun `dataStoreScope creates standalone SupervisorJob scope when applicationScope is absent`() {
        val dispatchers = FakeDispatcherProvider(TestCoroutineScheduler())
        val fallback = dataStoreScope(applicationScope = null, dispatchers = dispatchers)
        assertTrue(fallback.isActive)
        fallback.coroutineContext[Job]?.cancel(CancellationException("cleanup"))
        assertFalse(fallback.isActive)
    }
}
