package com.chalkmate.core.model

/**
 * Deterministic reducer that folds a board's append-only [CanvasOp] log into a [Board] scene graph
 * following ADR 0006 stacking-position and page-index rules.
 */
object BoardReducer {
    /** Replays every op in [ops] from an empty board and returns the resulting [Board]. */
    fun reduce(boardId: BoardId, ops: List<CanvasOp>): Board =
        Session(boardId).apply { ops.forEach(::apply) }.snapshot()

    /**
     * Incremental replay session preserving historical first-add element order across removals so
     * re-added elements keep their original stacking position.
     */
    class Session(val boardId: BoardId) {
        private val seenOpIds = hashSetOf<OpId>()
        private var title: String? = null
        private val pageOrder = mutableListOf<PageId>()
        private val activePageMeta = hashMapOf<PageId, Pair<PageBackground, String?>>()
        private val elementsByPage = hashMapOf<PageId, LinkedHashMap<ElementId, Element?>>()
        private val activeElementCounts = hashMapOf<PageId, Int>()

        /** Applies one [op] in log order atomically after validating board, op, page, and element invariants. */
        fun apply(op: CanvasOp) {
            require(op.boardId == boardId) {
                "Expected op for board ${boardId.value}, got ${op.boardId.value}"
            }
            require(op.opId !in seenOpIds) { "Duplicate opId in log: ${op.opId.value}" }

            when (op) {
                is CanvasOp.CreatePage -> applyCreatePage(op)

                is CanvasOp.RemovePage -> applyRemovePage(op)

                is CanvasOp.AddElement -> applyAddElement(op)

                is CanvasOp.RemoveElement -> applyRemoveElement(op)

                is CanvasOp.UpdateElement -> applyUpdateElement(requireActivePageSlots(op.pageId), op)

                is CanvasOp.SetPageBackground -> {
                    val current = requireNotNull(activePageMeta[op.pageId]) {
                        "Page ${op.pageId.value} does not exist on board ${boardId.value}"
                    }
                    activePageMeta[op.pageId] = op.background to current.second
                }

                is CanvasOp.SetPageTitle -> {
                    val current = requireNotNull(activePageMeta[op.pageId]) {
                        "Page ${op.pageId.value} does not exist on board ${boardId.value}"
                    }
                    activePageMeta[op.pageId] = current.first to op.title
                }

                is CanvasOp.SetBoardTitle -> title = op.title

                is CanvasOp.ReorderPages -> {
                    require(op.pageIds.size == pageOrder.size && op.pageIds.toSet() == activePageMeta.keys) {
                        "reorder_pages pageIds must be an exact permutation of live pages " +
                            "${pageOrder.map(PageId::value)}, got ${op.pageIds.map(PageId::value)}"
                    }
                    pageOrder.clear()
                    pageOrder.addAll(op.pageIds)
                }

                is CanvasOp.ReorderElements -> applyReorderElements(requireActivePageSlots(op.pageId), op)
            }
            seenOpIds.add(op.opId)
        }

        /** Returns the active [PageSpec] (including current 0-based index) for [pageId], or `null` if absent. */
        fun pageSpecOf(pageId: PageId): PageSpec? {
            val meta = activePageMeta[pageId] ?: return null
            val index = pageOrder.indexOf(pageId)
            return PageSpec(index = index, background = meta.first, title = meta.second)
        }

        /** Returns the currently active [Element] matching [elementId] on [pageId], or `null` if absent. */
        fun elementOf(pageId: PageId, elementId: ElementId): Element? {
            if (pageId !in activePageMeta) return null
            return elementsByPage[pageId]?.get(elementId)
        }

        /** Read-only view of op IDs already applied to this session. */
        internal val appliedOpIds: Set<OpId> get() = seenOpIds

        /** Number of currently active pages on this board. */
        internal val pageCount: Int get() = pageOrder.size

        /** Active live page ids in current display order. */
        internal val currentPageOrder: List<PageId> get() = pageOrder.toList()

        /** Active live element ids on [pageId] in back-to-front stacking order. */
        internal fun currentElementOrder(pageId: PageId): List<ElementId> =
            elementsByPage[pageId]?.entries?.filter { it.value != null }?.map { it.key }.orEmpty()

        /** Returns the number of currently active elements on [pageId], or `0` if absent. */
        internal fun activeElementCount(pageId: PageId): Int = activeElementCounts[pageId] ?: 0

        /** Returns an immutable [Board] snapshot reflecting every op applied so far. */
        fun snapshot(): Board = Board(
            id = boardId,
            pages = pageOrder.map { pageId ->
                val (background, pageTitle) = activePageMeta.getValue(pageId)
                val activeElements = elementsByPage.getValue(pageId).values.filterNotNull()
                Page(id = pageId, background = background, title = pageTitle, elements = activeElements)
            },
            title = title,
        )

        private fun applyCreatePage(op: CanvasOp.CreatePage) {
            require(op.pageId !in activePageMeta) {
                "Page ${op.pageId.value} already exists on board ${boardId.value}"
            }
            require(op.page.index in 0..pageOrder.size) {
                "CreatePage index ${op.page.index} out of bounds 0..${pageOrder.size}"
            }
            pageOrder.add(op.page.index, op.pageId)
            activePageMeta[op.pageId] = op.page.background to op.page.title
            if (op.pageId !in elementsByPage) {
                elementsByPage[op.pageId] = linkedMapOf()
            }
            activeElementCounts[op.pageId] = 0
        }

        private fun applyRemovePage(op: CanvasOp.RemovePage) {
            require(op.pageId in activePageMeta) {
                "Page ${op.pageId.value} does not exist on board ${boardId.value}"
            }
            pageOrder.remove(op.pageId)
            activePageMeta.remove(op.pageId)
            activeElementCounts.remove(op.pageId)
            elementsByPage[op.pageId]?.entries?.forEach { it.setValue(null) }
        }

        private fun applyAddElement(op: CanvasOp.AddElement) {
            val slots = requireActivePageSlots(op.pageId)
            require(slots[op.element.id] == null) {
                "Element ${op.element.id.value} already exists on page ${op.pageId.value}"
            }
            slots[op.element.id] = op.element
            activeElementCounts[op.pageId] = (activeElementCounts[op.pageId] ?: 0) + 1
        }

        private fun applyRemoveElement(op: CanvasOp.RemoveElement) {
            val slots = requireActivePageSlots(op.pageId)
            require(slots[op.elementId] != null) {
                "Element ${op.elementId.value} does not exist on page ${op.pageId.value}"
            }
            slots[op.elementId] = null
            activeElementCounts[op.pageId] = (activeElementCounts[op.pageId] ?: 1) - 1
        }

        private fun requireActivePageSlots(pageId: PageId): LinkedHashMap<ElementId, Element?> {
            require(pageId in activePageMeta) {
                "Page ${pageId.value} does not exist on board ${boardId.value}"
            }
            return elementsByPage.getValue(pageId)
        }
    }
}

private fun applyUpdateElement(slots: LinkedHashMap<ElementId, Element?>, op: CanvasOp.UpdateElement) {
    val current = requireNotNull(slots[op.elementId]) {
        "Element ${op.elementId.value} does not exist on page ${op.pageId.value}"
    }
    slots[op.elementId] = applyElementChanges(current, op.changes)
}

private fun applyReorderElements(slots: LinkedHashMap<ElementId, Element?>, op: CanvasOp.ReorderElements) {
    val liveIds = slots.entries.filter { it.value != null }.map { it.key }
    require(op.elementIds.size == liveIds.size && op.elementIds.toSet() == liveIds.toSet()) {
        "reorder_elements elementIds must be an exact permutation of live elements " +
            "${liveIds.map(ElementId::value)}, got ${op.elementIds.map(ElementId::value)}"
    }
    val reordered = LinkedHashMap<ElementId, Element?>(slots.size)
    op.elementIds.forEach { id -> reordered[id] = slots.getValue(id) }
    slots.forEach { (id, element) -> if (element == null) reordered[id] = null }
    slots.clear()
    slots.putAll(reordered)
}
