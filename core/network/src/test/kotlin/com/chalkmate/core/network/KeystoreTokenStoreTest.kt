package com.chalkmate.core.network

import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.emptyPreferences
import com.chalkmate.core.network.internal.KeystoreTokenStore
import com.chalkmate.core.network.internal.TokenCipher
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.test.runTest
import org.junit.jupiter.api.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertTrue

class KeystoreTokenStoreTest {
    @Test
    fun `encrypts token at rest, clears cleanly, and persists stable dev id`() = runTest {
        val dataStore = InMemoryPreferencesDataStore()
        val cipher = PrefixCipher()
        val store = KeystoreTokenStore(dataStore, cipher)

        val id1 = store.getOrCreateDeviceId()
        val id2 = store.getOrCreateDeviceId()
        assertEquals(id1, id2)
        assertTrue(Regex("^dev_[A-Za-z0-9_-]{8,64}$").matches(id1))

        store.saveToken("secret_jwt_value")
        assertFalse(dataStore.state.value.asMap().values.any { it == "secret_jwt_value" })
        assertEquals("secret_jwt_value", store.getToken())

        store.clearToken()
        assertNull(store.getToken())
    }

    @Test
    fun `corrupted ciphertext returns null cleanly`() = runTest {
        val dataStore = InMemoryPreferencesDataStore()
        val store = KeystoreTokenStore(dataStore, AlwaysFailDecryptCipher())
        store.saveToken("jwt")
        assertNull(store.getToken())
    }

    private class PrefixCipher : TokenCipher {
        override fun encrypt(plaintext: String): String = "enc:${plaintext.reversed()}"
        override fun decryptOrNull(encoded: String): String? =
            encoded.takeIf { it.startsWith("enc:") }?.removePrefix("enc:")?.reversed()
    }

    private class AlwaysFailDecryptCipher : TokenCipher {
        override fun encrypt(plaintext: String): String = "corrupt"
        override fun decryptOrNull(encoded: String): String? = null
    }

    private class InMemoryPreferencesDataStore : DataStore<Preferences> {
        val state = MutableStateFlow(emptyPreferences())
        override val data: Flow<Preferences> = state
        override suspend fun updateData(transform: suspend (t: Preferences) -> Preferences): Preferences {
            val updated = transform(state.value)
            state.value = updated
            return updated
        }
    }
}
