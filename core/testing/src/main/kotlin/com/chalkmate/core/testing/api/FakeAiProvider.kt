package com.chalkmate.core.testing.api

import com.chalkmate.core.domain.api.AiProvider
import com.chalkmate.core.domain.api.AiRunRequest
import com.chalkmate.core.domain.api.AiStreamEvent
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flow

/**
 * Deterministic in-memory [AiProvider] fake recording every [AiRunRequest] and emitting scripted
 * [AiStreamEvent]s with optional per-event delay (`S17-02`, ADR 0017).
 */
class FakeAiProvider(
    override var isConfigured: Boolean = true,
    private var scriptedEvents: List<AiStreamEvent> = emptyList(),
    private var delayMs: Long = 0L,
) : AiProvider {
    private val lock = Any()
    private val recorded = mutableListOf<AiRunRequest>()

    val requests: List<AiRunRequest>
        get() = synchronized(lock) { recorded.toList() }

    override fun streamRun(request: AiRunRequest): Flow<AiStreamEvent> = flow {
        val (events, eventDelay) = synchronized(lock) {
            recorded.add(request)
            scriptedEvents.toList() to delayMs
        }
        events.forEach { event ->
            if (eventDelay > 0L) delay(eventDelay)
            emit(event)
        }
    }

    fun setEvents(events: List<AiStreamEvent>, perEventDelayMs: Long = 0L) = synchronized(lock) {
        scriptedEvents = events.toList()
        delayMs = perEventDelayMs
    }

    fun reset(configured: Boolean = true) = synchronized(lock) {
        isConfigured = configured
        scriptedEvents = emptyList()
        delayMs = 0L
        recorded.clear()
    }
}
