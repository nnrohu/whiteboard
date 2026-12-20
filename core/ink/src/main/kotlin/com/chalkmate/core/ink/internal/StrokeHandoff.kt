package com.chalkmate.core.ink.internal

import androidx.compose.runtime.MutableState
import androidx.compose.runtime.mutableStateOf
import com.chalkmate.core.model.Element
import com.chalkmate.core.model.ElementId
import com.chalkmate.core.model.PageId

/** A finished stroke the surface draws itself until the caller's `strokes` include it. */
internal data class PendingStroke(val pageId: PageId, val stroke: Element.Stroke, val sinceMs: Long)

/** An erased stroke hidden on [pageId] until the caller's `strokes` on that page omit it. */
internal data class PendingErase(val pageId: PageId, val sinceMs: Long)

/**
 * Local state that bridges the gap between a gesture and the caller's next `strokes`:
 * finished strokes stay drawn, and erased strokes stay hidden, until `strokes` reflects the change
 * or [timeoutMs] passes (for a write that was rejected, or a change the caller never showed).
 */
internal class StrokeHandoff(private val timeoutMs: Long) {
    val pending: MutableState<List<PendingStroke>> = mutableStateOf(emptyList())

    /** Strokes the current eraser gesture touched: hidden, but not reported yet. */
    val erasingInGesture: MutableState<Set<ElementId>> = mutableStateOf(emptySet())

    /** Strokes reported as erased, hidden until they leave `strokes`, keyed by id. */
    val erasedAwaitingCommit: MutableState<Map<ElementId, PendingErase>> = mutableStateOf(emptyMap())

    /** Committed strokes plus pending ones on [pageId], minus every hidden stroke. */
    fun visibleStrokes(committed: List<Element.Stroke>, pageId: PageId): List<Element.Stroke> {
        val pendingHere = pending.value.filter { it.pageId == pageId }
        val withPending = if (pendingHere.isEmpty()) {
            committed
        } else {
            val committedIds = committed.mapTo(HashSet(committed.size)) { it.id }
            committed + pendingHere.map { it.stroke }.filterNot { it.id in committedIds }
        }
        return withPending.withoutHidden()
    }

    /** Strokes the eraser may hit: committed only, so it never reports an id the caller doesn't have. */
    fun erasableStrokes(committed: List<Element.Stroke>): List<Element.Stroke> = committed.withoutHidden()

    fun addFinished(strokes: List<PendingStroke>) {
        pending.value = pending.value + strokes
    }

    fun eraseHits(ids: List<ElementId>) {
        erasingInGesture.value = erasingInGesture.value + ids
    }

    fun eraseFinished(ids: List<ElementId>, pageId: PageId, nowMs: Long) {
        erasingInGesture.value = emptySet()
        if (ids.isEmpty()) return
        val pendingErase = PendingErase(pageId = pageId, sinceMs = nowMs)
        erasedAwaitingCommit.value = erasedAwaitingCommit.value + ids.associateWith { pendingErase }
    }

    fun eraseCancelled() {
        erasingInGesture.value = emptySet()
    }

    /** Drops what [committed] now shows: committed pending strokes, and erased strokes now gone. */
    fun evictSettled(committed: List<Element.Stroke>, pageId: PageId) {
        val pendingNow = pending.value
        val erasedNow = erasedAwaitingCommit.value
        if (pendingNow.isEmpty() && erasedNow.isEmpty()) return
        val committedIds = committed.mapTo(HashSet(committed.size)) { it.id }
        if (pendingNow.any { it.pageId == pageId && it.stroke.id in committedIds }) {
            pending.value = pendingNow.filterNot { it.pageId == pageId && it.stroke.id in committedIds }
        }
        if (erasedNow.any { (id, entry) -> entry.pageId == pageId && id !in committedIds }) {
            erasedAwaitingCommit.value = erasedNow.filterNot { (id, entry) ->
                entry.pageId == pageId && id !in committedIds
            }
        }
    }

    /** Time of the oldest unconfirmed entry, or null when nothing waits. */
    fun oldestSinceMs(): Long? =
        (pending.value.map { it.sinceMs } + erasedAwaitingCommit.value.values.map { it.sinceMs }).minOrNull()

    /** Drops entries older than [timeoutMs] at [nowMs]. */
    fun expire(nowMs: Long) {
        val pendingNow = pending.value
        if (pendingNow.any { nowMs - it.sinceMs >= timeoutMs }) {
            pending.value = pendingNow.filter { nowMs - it.sinceMs < timeoutMs }
        }
        val erasedNow = erasedAwaitingCommit.value
        if (erasedNow.values.any { nowMs - it.sinceMs >= timeoutMs }) {
            erasedAwaitingCommit.value = erasedNow.filterValues { nowMs - it.sinceMs < timeoutMs }
        }
    }

    private fun List<Element.Stroke>.withoutHidden(): List<Element.Stroke> {
        val erasing = erasingInGesture.value
        val erased = erasedAwaitingCommit.value
        if (erasing.isEmpty() && erased.isEmpty()) return this
        return filterNot { it.id in erasing || it.id in erased }
    }
}
