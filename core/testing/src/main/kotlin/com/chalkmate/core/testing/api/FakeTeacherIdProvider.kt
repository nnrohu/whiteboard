package com.chalkmate.core.testing.api

import com.chalkmate.core.domain.api.IdGenerator
import com.chalkmate.core.domain.api.TeacherIdProvider
import com.chalkmate.core.model.UserId

/**
 * In-memory fake implementing [TeacherIdProvider] without disk storage.
 *
 * Lazily generates one deterministic teacher [UserId] via [idGenerator] on first access (unless
 * [initialTeacherId] was supplied) and returns the same identifier on every subsequent call.
 */
class FakeTeacherIdProvider(
    initialTeacherId: UserId? = null,
    private val idGenerator: IdGenerator = FakeIdGenerator(),
) : TeacherIdProvider {
    private val lock = Any()
    private var teacherId: UserId? = initialTeacherId

    /** Number of times this fake generated a fresh teacher [UserId]. */
    var generationCount: Int = 0
        private set

    /** Current cached teacher [UserId], or `null` if none has been created yet. */
    val currentTeacherId: UserId?
        get() = synchronized(lock) { teacherId }

    override suspend fun getOrCreateTeacherId(): UserId = synchronized(lock) {
        teacherId ?: idGenerator.nextUserId().also { generated ->
            teacherId = generated
            generationCount += 1
        }
    }

    /** Overrides or clears the cached teacher identifier for test setup. */
    fun setTeacherId(userId: UserId?) {
        synchronized(lock) {
            teacherId = userId
        }
    }
}
