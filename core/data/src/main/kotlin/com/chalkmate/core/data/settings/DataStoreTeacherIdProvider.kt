package com.chalkmate.core.data.settings

import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import com.chalkmate.core.domain.api.DispatcherProvider
import com.chalkmate.core.domain.api.IdGenerator
import com.chalkmate.core.domain.api.TeacherIdProvider
import com.chalkmate.core.model.Ulid
import com.chalkmate.core.model.UserId
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.withContext

/**
 * Persists one locally generated teacher [UserId] (`u_<ulid>`) in Preferences DataStore without
 * reading hardware identifiers or requiring an account (spec T1).
 */
internal class DataStoreTeacherIdProvider(
    private val dataStore: DataStore<Preferences>,
    private val idGenerator: IdGenerator,
    private val dispatchers: DispatcherProvider,
) : TeacherIdProvider {
    override suspend fun getOrCreateTeacherId(): UserId = withContext(dispatchers.io) {
        val current = dataStore.data.first()[KEY_TEACHER_ID]
        if (current != null && isValidLocalTeacherId(current)) {
            return@withContext UserId(current)
        }
        val committed = dataStore.edit { prefs ->
            val existing = prefs[KEY_TEACHER_ID]
            if (existing == null || !isValidLocalTeacherId(existing)) {
                val generated = idGenerator.nextUserId()
                require(isValidLocalTeacherId(generated.value)) {
                    "Generated teacher id must use u_<ulid> format, got ${generated.value}"
                }
                prefs[KEY_TEACHER_ID] = generated.value
            }
        }
        UserId(requireNotNull(committed[KEY_TEACHER_ID]))
    }

    companion object {
        private val KEY_TEACHER_ID = stringPreferencesKey("teacher_user_id")

        internal fun isValidLocalTeacherId(raw: String): Boolean =
            UserId.isValid(raw) && Ulid.isValid(raw.removePrefix(UserId.PREFIX))
    }
}
