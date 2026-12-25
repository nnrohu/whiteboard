package com.chalkmate.core.data.settings

import androidx.datastore.preferences.core.PreferenceDataStoreFactory
import com.chalkmate.core.domain.api.GatewayUrlResult
import com.chalkmate.core.network.api.GatewayLoopbackPolicy
import com.chalkmate.core.network.api.GatewayTokenStore
import com.chalkmate.core.testing.api.FakeDispatcherProvider
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.runTest
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.io.TempDir
import java.io.File
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertTrue

@OptIn(ExperimentalCoroutinesApi::class)
class DataStoreGatewayEndpointRepositoryTest {
    @TempDir
    lateinit var tempDir: File

    @Test
    fun `defaults to unconfigured, enforces HTTPS, clears token on change and clear`() = runTest {
        val dispatcher = StandardTestDispatcher(testScheduler)
        val dataStore = PreferenceDataStoreFactory.create(
            scope = backgroundScope,
            produceFile = { File(tempDir, "gateway.preferences_pb") },
        )
        val tokenStore = RecordingTokenStore(token = "jwt_old")
        val repo = DataStoreGatewayEndpointRepository(
            dataStore = dataStore,
            tokenStore = tokenStore,
            loopbackPolicy = GatewayLoopbackPolicy(allowDebugLoopback = false),
            scope = backgroundScope,
            dispatchers = FakeDispatcherProvider(dispatcher),
        )

        assertNull(repo.getBaseUrl())
        assertFalse(repo.current().isConfigured)

        val rejected = repo.setBaseUrl("http://10.0.2.2:8080")
        assertTrue(rejected is GatewayUrlResult.Rejected)
        assertNull(repo.getBaseUrl())
        assertEquals(0, tokenStore.clearCount)

        val saved = repo.setBaseUrl("https://gateway.chalkmate.example/")
        assertEquals(GatewayUrlResult.Saved("https://gateway.chalkmate.example"), saved)
        assertEquals("https://gateway.chalkmate.example", repo.observeBaseUrl().first())
        assertTrue(repo.current().isConfigured)
        assertEquals(1, tokenStore.clearCount)
        assertNull(tokenStore.token)

        val cleared = repo.setBaseUrl("   ")
        assertEquals(GatewayUrlResult.Saved(null), cleared)
        assertNull(repo.getBaseUrl())
        assertFalse(repo.awaitCurrent().isConfigured)
        assertEquals(2, tokenStore.clearCount)
    }

    @Test
    fun `allows debug loopback HTTP only when policy enables it`() = runTest {
        val dispatcher = StandardTestDispatcher(testScheduler)
        val dataStore = PreferenceDataStoreFactory.create(
            scope = backgroundScope,
            produceFile = { File(tempDir, "gateway_debug.preferences_pb") },
        )
        val repo = DataStoreGatewayEndpointRepository(
            dataStore = dataStore,
            tokenStore = RecordingTokenStore(),
            loopbackPolicy = GatewayLoopbackPolicy(allowDebugLoopback = true),
            scope = backgroundScope,
            dispatchers = FakeDispatcherProvider(dispatcher),
        )

        val saved = repo.setBaseUrl("http://10.0.2.2:8080/")
        assertEquals(GatewayUrlResult.Saved("http://10.0.2.2:8080"), saved)
        assertTrue(repo.awaitCurrent().isConfigured)
        assertTrue(repo.setBaseUrl("http://evil.example.com") is GatewayUrlResult.Rejected)
    }

    private class RecordingTokenStore(var token: String? = null) : GatewayTokenStore {
        var clearCount: Int = 0
        override suspend fun getToken(): String? = token
        override suspend fun saveToken(token: String) {
            this.token = token
        }

        override suspend fun clearToken() {
            clearCount += 1
            token = null
        }

        override suspend fun getOrCreateDeviceId(): String = "dev_test01"
    }
}
