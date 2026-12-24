package com.chalkmate.core.testing.api

import com.chalkmate.core.domain.api.ElementClipboard
import com.chalkmate.core.domain.api.ElementClipboardSnapshot
import com.chalkmate.core.domain.api.InMemoryElementClipboard
import com.chalkmate.core.model.BoardId
import com.chalkmate.core.model.Element
import com.chalkmate.core.model.PageId
import kotlinx.coroutines.flow.StateFlow

/**
 * Deterministic [ElementClipboard] fake tracking copy/clear calls for unit tests (`S10-03`, `CP1`).
 */
class FakeElementClipboard : ElementClipboard {
    private val delegate = InMemoryElementClipboard()
    private val lock = Any()
    private val recordedCopies = mutableListOf<ElementClipboardSnapshot>()
    private var clears = 0

    override val snapshotFlow: StateFlow<ElementClipboardSnapshot?> = delegate.snapshotFlow

    val copyCalls: List<ElementClipboardSnapshot>
        get() = synchronized(lock) { recordedCopies.toList() }

    val clearCount: Int
        get() = synchronized(lock) { clears }

    override fun copy(sourceBoardId: BoardId, sourcePageId: PageId, elements: List<Element>) {
        synchronized(lock) {
            recordedCopies += ElementClipboardSnapshot(sourceBoardId, sourcePageId, elements.toList())
        }
        delegate.copy(sourceBoardId, sourcePageId, elements)
    }

    override fun get(): ElementClipboardSnapshot? = delegate.get()

    override fun clear() {
        synchronized(lock) { clears += 1 }
        delegate.clear()
    }

    fun reset() {
        synchronized(lock) {
            recordedCopies.clear()
            clears = 0
        }
        delegate.clear()
    }
}
