package com.chalkmate.core.network.internal

import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import com.chalkmate.core.network.api.GatewayTokenStore
import kotlinx.coroutines.flow.first
import java.security.SecureRandom

private val KEY_ENCRYPTED_JWT = stringPreferencesKey("gateway_jwt_ciphertext")
private val KEY_DEVICE_ID = stringPreferencesKey("gateway_device_id")
private val DEVICE_ID_REGEX = Regex("^dev_[A-Za-z0-9_-]{8,64}$")
private const val DEVICE_RANDOM_BYTES = 12
private const val HEX_ALPHABET = "0123456789abcdef"

/**
 * Stores the anonymous `dev_*` identifier and AES-GCM-encrypted beta JWT in app-private
 * DataStore Preferences (zero deprecated `EncryptedSharedPreferences`, ADR 0017).
 */
internal class KeystoreTokenStore(
    private val dataStore: DataStore<Preferences>,
    private val cipher: TokenCipher,
    private val secureRandom: SecureRandom = SecureRandom(),
) : GatewayTokenStore {
    override suspend fun getToken(): String? {
        val encoded = dataStore.data.first()[KEY_ENCRYPTED_JWT] ?: return null
        return cipher.decryptOrNull(encoded)
    }

    override suspend fun saveToken(token: String) {
        val encrypted = cipher.encrypt(token)
        dataStore.edit { prefs -> prefs[KEY_ENCRYPTED_JWT] = encrypted }
    }

    override suspend fun clearToken() {
        dataStore.edit { prefs -> prefs.remove(KEY_ENCRYPTED_JWT) }
    }

    override suspend fun getOrCreateDeviceId(): String {
        val existing = dataStore.data.first()[KEY_DEVICE_ID]
        if (existing != null && DEVICE_ID_REGEX.matches(existing)) return existing
        val generated = generateDeviceId()
        dataStore.edit { prefs -> prefs[KEY_DEVICE_ID] = generated }
        return generated
    }

    private fun generateDeviceId(): String {
        val bytes = ByteArray(DEVICE_RANDOM_BYTES)
        secureRandom.nextBytes(bytes)
        val hex = buildString(bytes.size * 2) {
            bytes.forEach { b ->
                val v = b.toInt() and 0xFF
                append(HEX_ALPHABET[v ushr 4])
                append(HEX_ALPHABET[v and 0x0F])
            }
        }
        return "dev_$hex"
    }
}
