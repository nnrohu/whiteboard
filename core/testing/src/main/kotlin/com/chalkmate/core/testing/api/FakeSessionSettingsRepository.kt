package com.chalkmate.core.testing.api

import com.chalkmate.core.domain.api.SessionSettings
import com.chalkmate.core.domain.api.SessionSettingsRepository
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow

/**
 * In-memory fake implementing [SessionSettingsRepository] with atomic state updates and
 * optional failure injection for DataStore error-handling tests.
 */
class FakeSessionSettingsRepository(initialSettings: SessionSettings = SessionSettings()) : SessionSettingsRepository {
    private val lock = Any()
    private val state = MutableStateFlow(initialSettings)
    private var pendingUpdateFailure: Throwable? = null

    /** Number of successful [updateSettings] writes applied since construction or last [reset]. */
    var updateCount: Int = 0
        private set

    override fun observeSettings(): Flow<SessionSettings> = state.asStateFlow()

    override suspend fun getSettings(): SessionSettings = state.value

    override suspend fun updateSettings(transform: (SessionSettings) -> SessionSettings) {
        synchronized(lock) {
            pendingUpdateFailure?.let { failure ->
                pendingUpdateFailure = null
                throw failure
            }
            state.value = transform(state.value)
            updateCount += 1
        }
    }

    /** Causes the next [updateSettings] call to throw [error] without changing persisted state. */
    fun failNextUpdateWith(error: Throwable) {
        synchronized(lock) {
            pendingUpdateFailure = error
        }
    }

    /** Resets persisted settings, write count, and any queued failure. */
    fun reset(settings: SessionSettings = SessionSettings()) {
        synchronized(lock) {
            pendingUpdateFailure = null
            updateCount = 0
            state.value = settings
        }
    }
}
