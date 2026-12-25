package com.chalkmate.core.model

import kotlin.time.Instant

/**
 * Reconstructs two-stack undo/redo group history from an append-only [CanvasOp] log and validates
 * incoming ops and groups (`groupId`, `revertsOpId`, exact inverse payloads, teacher author parity,
 * ID reuse, and empty-page `remove_page`) according to ADR 0008.
 */
object UndoRedoHistory {
    /** Replays [ops] from an empty board and returns the reconstructed [Snapshot]. */
    fun rebuild(boardId: BoardId, ops: List<CanvasOp>): Snapshot =
        Session(boardId).apply { ops.forEach(::apply) }.snapshot()

    /** Validates appending [op] after [existing] on [boardId], throwing [IllegalArgumentException] if invalid. */
    fun validateAppend(boardId: BoardId, existing: List<CanvasOp>, op: CanvasOp) {
        validateAppendAll(boardId, existing, listOf(op))
    }

    /**
     * Validates appending [incoming] atomically after [existing] on [boardId] on exact ADR 0008
     * group boundaries, throwing [IllegalArgumentException] on the first violated rule.
     */
    fun validateAppendAll(boardId: BoardId, existing: List<CanvasOp>, incoming: List<CanvasOp>) {
        if (incoming.isEmpty()) return
        Session(boardId).apply {
            existing.forEach(::apply)
            flushPendingGroup()
            incoming.forEach(::apply)
            flushPendingGroup()
        }
    }

    /** Reconstructed undo/redo group stacks alongside the reduced [board] state and derived AI element IDs. */
    data class Snapshot(
        val board: Board,
        val undoGroups: List<PendingGroup>,
        val redoGroups: List<PendingGroup>,
        val aiAuthoredElementIds: Set<ElementId> = emptySet(),
    ) {
        val canUndo: Boolean get() = undoGroups.isNotEmpty()
        val canRedo: Boolean get() = redoGroups.isNotEmpty()
        val nextUndoGroup: PendingGroup? get() = undoGroups.lastOrNull()
        val nextRedoGroup: PendingGroup? get() = redoGroups.lastOrNull()

        /** Compatibility view flattening [undoGroups] in log order; `S2-10` migrates callers to [undoGroups]. */
        val undoStack: List<PendingOp> get() = undoGroups.flatMap { it.ops }

        /** Compatibility view flattening [redoGroups] in log order; `S2-10` migrates callers to [redoGroups]. */
        val redoStack: List<PendingOp> get() = redoGroups.flatMap { it.ops }

        /** Compatibility view returning the top undo group's last op; `S2-10` migrates callers to [nextUndoGroup]. */
        val nextUndo: PendingOp? get() = nextUndoGroup?.topOp

        /** Compatibility view returning the top redo group's last op; `S2-10` migrates callers to [nextRedoGroup]. */
        val nextRedo: PendingOp? get() = nextRedoGroup?.topOp
    }

    /** One ADR 0008 stack entry holding the ops of a gesture or undo/redo step in log order. */
    class PendingGroup internal constructor(val ops: List<PendingOp>) {
        init {
            require(ops.isNotEmpty()) { "PendingGroup must contain at least one op" }
        }

        val groupId: GroupId? get() = ops.first().revertedOp.groupId
        val size: Int get() = ops.size
        val boardId: BoardId get() = ops.first().revertedOp.boardId
        val pageId: PageId
            get() = requireNotNull(ops.first().revertedOp.pageId) {
                "PendingGroup op ${ops.first().revertedOp.opId.value} is missing pageId"
            }
        val author: Author get() = ops.first().revertedOp.author
        val topOp: PendingOp get() = ops.last()

        /**
         * Builds the schema-valid inverse ops in reverse log order (`ADR 0008`).
         * Single-op groups emit `groupId = null` (`1.0`); multi-op groups require a non-null [groupId] (`1.1`).
         */
        fun toCanvasOps(groupId: GroupId?, nextOpId: () -> OpId, createdAt: Instant): List<CanvasOp> =
            toCanvasOps(groupId = groupId, revertAuthor = author, nextOpId = nextOpId, createdAt = createdAt)

        /**
         * Builds the schema-valid inverse ops in reverse log order using [revertAuthor] (`ADR 0008`, `ADR 0018`).
         * Teacher reverts of `Author.Ai` groups pass `Author.Teacher(...)`.
         */
        fun toCanvasOps(
            groupId: GroupId?,
            revertAuthor: Author,
            nextOpId: () -> OpId,
            createdAt: Instant,
        ): List<CanvasOp> {
            val effectiveGroupId = if (ops.size > 1) {
                requireNotNull(groupId) { "Multi-op PendingGroup (size=${ops.size}) requires a non-null groupId" }
            } else {
                null
            }
            return ops.asReversed().map { pending ->
                pending.toCanvasOp(
                    opId = nextOpId(),
                    createdAt = createdAt,
                    groupId = effectiveGroupId,
                    revertAuthor = revertAuthor,
                )
            }
        }

        override fun equals(other: Any?): Boolean = other is PendingGroup && ops == other.ops

        override fun hashCode(): Int = ops.hashCode()

        override fun toString(): String = "PendingGroup(groupId=${groupId?.value}, ops=${ops.size})"
    }

    /** One op entry paired with the exact inverse template needed to revert [revertedOp]. */
    class PendingOp internal constructor(val revertedOp: CanvasOp, internal val inverse: InverseSpec) {
        /** Builds the schema-valid ungrouped inverse [CanvasOp] with `revertsOpId = revertedOp.opId`. */
        fun toCanvasOp(opId: OpId, createdAt: Instant): CanvasOp =
            inverse.toCanvasOp(opId, revertedOp.boardId, revertedOp.author, revertedOp.opId, createdAt)

        /** Builds the schema-valid ungrouped inverse [CanvasOp] attributed to [revertAuthor] (`ADR 0018`). */
        fun toCanvasOp(opId: OpId, createdAt: Instant, revertAuthor: Author): CanvasOp =
            inverse.toCanvasOp(opId, revertedOp.boardId, revertAuthor, revertedOp.opId, createdAt)

        internal fun toCanvasOp(
            opId: OpId,
            createdAt: Instant,
            groupId: GroupId?,
            revertAuthor: Author = revertedOp.author,
        ): CanvasOp = inverse.toCanvasOp(opId, revertedOp.boardId, revertAuthor, revertedOp.opId, createdAt, groupId)

        internal fun matchesInverse(candidate: CanvasOp): Boolean = inverse.matches(candidate)

        override fun equals(other: Any?): Boolean =
            other is PendingOp && revertedOp == other.revertedOp && inverse == other.inverse

        override fun hashCode(): Int = 31 * revertedOp.hashCode() + inverse.hashCode()

        override fun toString(): String = "PendingOp(revertedOp=${revertedOp.opId.value}, inverse=$inverse)"
    }

    /** Incremental ADR 0008 group-stack-and-scene replay session for one board. */
    class Session(val boardId: BoardId) {
        private val boardSession = BoardReducer.Session(boardId)
        private val seenPageIds = hashSetOf<PageId>()
        private val seenElementIds = hashSetOf<ElementId>()
        private val seenGroupIds = hashSetOf<GroupId>()
        private val aiRunByElement = hashMapOf<ElementId, RunId>()
        private val undoGroups = mutableListOf<PendingGroup>()
        private val redoGroups = mutableListOf<PendingGroup>()
        private var pendingGroup: MutableList<CanvasOp>? = null

        /**
         * Buffers or commits [op] under ADR 0008 rules. Adjacent ops with the same non-null
         * `groupId` are held until the `groupId` changes or [flushPendingGroup] / [snapshot] runs.
         */
        fun apply(op: CanvasOp) {
            require(op.boardId == boardId) { "Expected op for board ${boardId.value}, got ${op.boardId.value}" }
            when (op) {
                is CanvasOp.SetBoardTitle -> {
                    flushPendingGroup()
                    boardSession.apply(op)
                }

                is CanvasOp.ReorderPages -> {
                    flushPendingGroup()
                    commitReorderPages(op)
                }

                else -> applyPageOp(op)
            }
        }

        private fun commitReorderPages(op: CanvasOp.ReorderPages) {
            if (op.author is Author.System) {
                require(op.revertsOpId == null) { "Non-teacher op ${op.opId.value} cannot carry revertsOpId" }
                boardSession.apply(op)
                return
            }
            if (op.author is Author.Ai) {
                require(op.revertsOpId == null) { "Non-teacher op ${op.opId.value} cannot carry revertsOpId" }
            }
            if (op.revertsOpId == null) {
                val inverse = InverseSpec.ReorderPages(boardSession.currentPageOrder)
                boardSession.apply(op)
                undoGroups.add(PendingGroup(listOf(PendingOp(op, inverse))))
                redoGroups.clear()
                return
            }
            val group = listOf(op)
            val (isUndo, targetGroup) = resolveRevertTarget(group, undoGroups.lastOrNull(), redoGroups.lastOrNull())
            requireValidRevertAuthor(op.author, targetGroup.author, "op ${op.opId.value}")
            require(targetGroup.ops.single().matchesInverse(op)) {
                "Op ${op.opId.value} is not the exact inverse of ${op.revertsOpId.value} (ADR 0013)"
            }
            val inverse = InverseSpec.ReorderPages(boardSession.currentPageOrder)
            boardSession.apply(op)
            val nextGroup = PendingGroup(listOf(PendingOp(op, inverse)))
            if (isUndo) {
                undoGroups.removeAt(undoGroups.lastIndex)
                redoGroups.add(nextGroup)
            } else {
                redoGroups.removeAt(redoGroups.lastIndex)
                undoGroups.add(nextGroup)
            }
        }

        private fun applyPageOp(op: CanvasOp) {
            val groupId = op.groupId
            if (groupId == null) {
                flushPendingGroup()
                commitGroup(listOf(op))
                return
            }

            val open = pendingGroup
            if (open != null && open.first().groupId == groupId) {
                requireSameGroupHeader(open.first(), op)
                open.add(op)
                return
            }

            flushPendingGroup()
            require(groupId !in seenGroupIds) {
                "Reused groupId ${groupId.value}: a groupId may appear in only one adjacent run (ADR 0008, G3)"
            }
            if (op.author !is Author.Teacher) {
                require(op.revertsOpId == null) { "Non-teacher op ${op.opId.value} cannot carry revertsOpId" }
            }
            pendingGroup = mutableListOf(op)
        }

        /** Validates and commits the currently buffered group, if any. */
        fun flushPendingGroup() {
            val open = pendingGroup ?: return
            pendingGroup = null
            commitGroup(open)
        }

        /** Flushes any pending group and returns an immutable [Snapshot] of the board, stacks, and AI element IDs. */
        fun snapshot(): Snapshot {
            flushPendingGroup()
            val board = boardSession.snapshot()
            return Snapshot(
                board = board,
                undoGroups = undoGroups.toList(),
                redoGroups = redoGroups.toList(),
                aiAuthoredElementIds = aiAuthoredIdsFor(board),
            )
        }

        private fun aiAuthoredIdsFor(board: Board): Set<ElementId> = if (aiRunByElement.isEmpty()) {
            emptySet()
        } else {
            buildSet {
                board.pages.forEach { page ->
                    page.elements.forEach { element ->
                        if (element.id in aiRunByElement) add(element.id)
                    }
                }
            }
        }

        private fun commitGroup(group: List<CanvasOp>) {
            val first = group.first()
            first.groupId?.let { gid ->
                require(gid !in seenGroupIds) {
                    "Reused groupId ${gid.value}: a groupId may appear in only one adjacent run (ADR 0008, G3)"
                }
            }
            if (first.author is Author.System) {
                require(group.all { it.revertsOpId == null }) {
                    "Non-teacher op ${first.opId.value} cannot carry revertsOpId"
                }
                stageGroup(group, requireFreshIds = true, computeInverses = false)
                applyCommittedOps(group)
                return
            }
            if (first.author is Author.Ai) {
                require(group.all { it.revertsOpId == null }) {
                    "Non-teacher op ${first.opId.value} cannot carry revertsOpId"
                }
            }
            if (first.revertsOpId == null) {
                val inverses = stageGroup(group, requireFreshIds = true, computeInverses = true)
                applyCommittedOps(group)
                undoGroups.add(PendingGroup(group.zip(inverses, ::PendingOp)))
                redoGroups.clear()
                return
            }
            commitRevertGroup(group)
        }

        private fun commitRevertGroup(group: List<CanvasOp>) {
            val first = group.first()
            val (isUndo, targetGroup) = resolveRevertTarget(group, undoGroups.lastOrNull(), redoGroups.lastOrNull())
            requireValidRevertAuthor(first.author, targetGroup.author, groupLabel(first))
            val expectedReversed = targetGroup.ops.asReversed()
            group.forEachIndexed { index, op ->
                require(expectedReversed[index].matchesInverse(op)) {
                    "Op ${op.opId.value} is not the exact inverse of ${op.revertsOpId?.value} (ADR 0008)"
                }
            }

            val inverses = stageGroup(group, requireFreshIds = false, computeInverses = true)
            applyCommittedOps(group)
            val nextGroup = PendingGroup(group.zip(inverses, ::PendingOp))
            if (isUndo) {
                undoGroups.removeAt(undoGroups.lastIndex)
                redoGroups.add(nextGroup)
            } else {
                redoGroups.removeAt(redoGroups.lastIndex)
                undoGroups.add(nextGroup)
            }
        }

        private fun stageGroup(
            group: List<CanvasOp>,
            requireFreshIds: Boolean,
            computeInverses: Boolean,
        ): List<InverseSpec> = GroupStager(
            boardSession = boardSession,
            seenPageIds = seenPageIds,
            seenElementIds = seenElementIds,
            pageId = requireNotNull(group.first().pageId) {
                "Board-level op ${group.first().opId.value} cannot enter page group staging"
            },
            requireFreshIds = requireFreshIds,
            computeInverses = computeInverses,
        ).stage(group)

        private fun applyCommittedOps(group: List<CanvasOp>) {
            group.forEach { op ->
                boardSession.apply(op)
                when (op) {
                    is CanvasOp.CreatePage -> seenPageIds.add(op.pageId)
                    is CanvasOp.AddElement -> seenElementIds.add(op.element.id)
                    else -> Unit
                }
                recordAiAttribution(op)
            }
            group.first().groupId?.let(seenGroupIds::add)
        }

        private fun recordAiAttribution(op: CanvasOp) {
            val ai = op.author as? Author.Ai ?: return
            when (op) {
                is CanvasOp.AddElement -> aiRunByElement[op.element.id] = ai.runId
                is CanvasOp.UpdateElement -> aiRunByElement[op.elementId] = ai.runId
                else -> Unit
            }
        }
    }
}

private fun requireValidRevertAuthor(revertAuthor: Author, targetAuthor: Author, label: String) {
    when (targetAuthor) {
        is Author.Teacher -> require(revertAuthor == targetAuthor) {
            "Undo/redo $label must have the same teacher author as target (ADR 0008)"
        }

        is Author.Ai -> require(revertAuthor is Author.Teacher) {
            "Undo/redo of AI $label must be performed by a teacher (ADR 0018)"
        }

        is Author.System -> throw IllegalArgumentException("System $label cannot be reverted (ADR 0008)")
    }
}

private fun requireSameGroupHeader(first: CanvasOp, op: CanvasOp) {
    val gid = first.groupId?.value
    require(op.boardId == first.boardId) {
        "Group $gid spans multiple boards (${first.boardId.value}, ${op.boardId.value}) (ADR 0008)"
    }
    val firstPageId = requireNotNull(first.pageId) {
        "Board-level op ${first.opId.value} cannot start a group (ADR 0009)"
    }
    val opPageId = requireNotNull(op.pageId) {
        "Board-level op ${op.opId.value} cannot join group $gid (ADR 0009)"
    }
    require(opPageId == firstPageId) {
        "Group $gid spans multiple pages (${firstPageId.value}, ${opPageId.value}) (ADR 0008, G8)"
    }
    require(op.author == first.author) {
        "Group $gid mixes authors (${first.author}, ${op.author}) (ADR 0008)"
    }
    require((op.revertsOpId != null) == (first.revertsOpId != null)) {
        "Group $gid mixes ops with and without revertsOpId (mixed group, ADR 0008, G6)"
    }
}

private fun groupLabel(op: CanvasOp): String = op.groupId?.let { "group ${it.value}" } ?: "op ${op.opId.value}"

private sealed interface RevertMatch {
    data object EXACT : RevertMatch
    data object UNRELATED : RevertMatch
    data class MISMATCH(val message: String) : RevertMatch

    fun reasonOrNull(): String? = (this as? MISMATCH)?.message
}

private fun resolveRevertTarget(
    group: List<CanvasOp>,
    undoTop: UndoRedoHistory.PendingGroup?,
    redoTop: UndoRedoHistory.PendingGroup?,
): Pair<Boolean, UndoRedoHistory.PendingGroup> {
    val label = groupLabel(group.first())
    val requestedIds = group.map { requireNotNull(it.revertsOpId) }
    val undoMatch = undoTop?.let { classifyMatch(label, "undo", it, requestedIds) }
    val redoMatch = redoTop?.let { classifyMatch(label, "redo", it, requestedIds) }

    return when {
        undoMatch == RevertMatch.EXACT -> true to requireNotNull(undoTop)

        redoMatch == RevertMatch.EXACT -> false to requireNotNull(redoTop)

        else -> throw IllegalArgumentException(
            undoMatch?.reasonOrNull()
                ?: redoMatch?.reasonOrNull()
                ?: "revertsOpId ${requestedIds.first().value} in $label does not match top of undo or redo " +
                "stack (non-top, unknown, or system op; ADR 0008, G5)",
        )
    }
}

private fun classifyMatch(
    label: String,
    stackName: String,
    top: UndoRedoHistory.PendingGroup,
    requestedIds: List<OpId>,
): RevertMatch {
    val expectedReversed = top.ops.asReversed().map { it.revertedOp.opId }
    val expectedSet = expectedReversed.toSet()
    return when {
        requestedIds == expectedReversed -> RevertMatch.EXACT

        requestedIds.none { it in expectedSet } -> RevertMatch.UNRELATED

        requestedIds.size < expectedReversed.size && requestedIds.all { it in expectedSet } -> RevertMatch.MISMATCH(
            "Partial revert in $label: reverts ${requestedIds.size} of ${expectedReversed.size} ops " +
                "in top $stackName group (ADR 0008, G5, G6)",
        )

        requestedIds.size == expectedReversed.size && requestedIds.toSet() == expectedSet -> RevertMatch.MISMATCH(
            "Wrong revert order in $label: must revert top $stackName group in reverse order (ADR 0008, G5, G6)",
        )

        else -> RevertMatch.MISMATCH(
            "Revert mismatch in $label: does not revert exactly the top $stackName group (ADR 0008, G5, G6)",
        )
    }
}

private class GroupStager(
    private val boardSession: BoardReducer.Session,
    private val seenPageIds: Set<PageId>,
    private val seenElementIds: Set<ElementId>,
    private val pageId: PageId,
    private val requireFreshIds: Boolean,
    private val computeInverses: Boolean,
) {
    private var pageSpec: PageSpec? = boardSession.pageSpecOf(pageId)
    private var pageElementCount: Int = boardSession.activeElementCount(pageId)
    private var boardPageCount: Int = boardSession.pageCount
    private val opIds = hashSetOf<OpId>()
    private val newPageIds = hashSetOf<PageId>()
    private val newElementIds = hashSetOf<ElementId>()
    private val elements = hashMapOf<ElementId, Element?>()

    fun stage(group: List<CanvasOp>): List<InverseSpec> {
        val inverses = if (computeInverses) ArrayList<InverseSpec>(group.size) else mutableListOf()
        for (op in group) {
            require(op.opId !in boardSession.appliedOpIds && opIds.add(op.opId)) {
                "Duplicate opId in log: ${op.opId.value}"
            }
            val inverse = when (op) {
                is CanvasOp.CreatePage -> stageCreatePage(op)

                is CanvasOp.RemovePage -> stageRemovePage(op)

                is CanvasOp.AddElement -> stageAddElement(op)

                is CanvasOp.RemoveElement -> stageRemoveElement(op)

                is CanvasOp.UpdateElement -> stageUpdateElement(op)

                is CanvasOp.SetPageBackground -> stageSetPageBackground(op)

                is CanvasOp.SetPageTitle -> stageSetPageTitle(op)

                is CanvasOp.ReorderElements -> stageReorderElements(op)

                is CanvasOp.SetBoardTitle,
                is CanvasOp.ReorderPages,
                -> error("Board-level op ${op.opId.value} cannot enter page group staging")
            }
            if (computeInverses) inverses.add(requireNotNull(inverse))
        }
        return inverses
    }

    private fun stageCreatePage(op: CanvasOp.CreatePage): InverseSpec? {
        if (requireFreshIds) {
            require(op.pageId !in seenPageIds && newPageIds.add(op.pageId)) {
                "Page id ${op.pageId.value} cannot be reused outside undo/redo"
            }
        }
        require(pageSpec == null) { "Page ${op.pageId.value} already exists on board ${boardSession.boardId.value}" }
        require(op.page.index in 0..boardPageCount) {
            "CreatePage index ${op.page.index} out of bounds 0..$boardPageCount"
        }
        pageSpec = op.page
        boardPageCount += 1
        pageElementCount = 0
        return if (computeInverses) InverseSpec.RemovePage(op.pageId) else null
    }

    private fun stageRemovePage(op: CanvasOp.RemovePage): InverseSpec? {
        val spec = requireNotNull(pageSpec) {
            "Page ${op.pageId.value} does not exist on board ${boardSession.boardId.value}"
        }
        require(pageElementCount == 0) {
            "remove_page on non-empty page ${op.pageId.value} ($pageElementCount element(s) remain; ADR 0008, DP3)"
        }
        pageSpec = null
        boardPageCount -= 1
        elements.clear()
        return if (computeInverses) InverseSpec.CreatePage(op.pageId, spec) else null
    }

    private fun stageAddElement(op: CanvasOp.AddElement): InverseSpec? {
        if (requireFreshIds) {
            require(op.element.id !in seenElementIds && newElementIds.add(op.element.id)) {
                "Element id ${op.element.id.value} cannot be reused outside undo/redo"
            }
        }
        require(pageSpec != null) { "Page ${op.pageId.value} does not exist on board ${boardSession.boardId.value}" }
        require(currentElement(op.element.id) == null) {
            "Element ${op.element.id.value} already exists on page ${op.pageId.value}"
        }
        elements[op.element.id] = op.element
        pageElementCount += 1
        return if (computeInverses) InverseSpec.RemoveElement(op.pageId, op.element.id) else null
    }

    private fun stageRemoveElement(op: CanvasOp.RemoveElement): InverseSpec? {
        val existing = requireActiveElement(op.pageId, op.elementId)
        elements[op.elementId] = null
        pageElementCount -= 1
        return if (computeInverses) InverseSpec.AddElement(op.pageId, existing) else null
    }

    private fun stageUpdateElement(op: CanvasOp.UpdateElement): InverseSpec? {
        val existing = requireActiveElement(op.pageId, op.elementId)
        val inverse = if (computeInverses) {
            InverseSpec.UpdateElement(op.pageId, op.elementId, invertElementChanges(existing, op.changes))
        } else {
            null
        }
        elements[op.elementId] = applyElementChanges(existing, op.changes)
        return inverse
    }

    private fun stageSetPageBackground(op: CanvasOp.SetPageBackground): InverseSpec? {
        val current = requireNotNull(pageSpec) {
            "Page ${op.pageId.value} does not exist on board ${boardSession.boardId.value}"
        }
        val inverse = if (computeInverses) InverseSpec.SetPageBackground(op.pageId, current.background) else null
        pageSpec = current.copy(background = op.background)
        return inverse
    }

    private fun stageSetPageTitle(op: CanvasOp.SetPageTitle): InverseSpec? {
        val current = requireNotNull(pageSpec) {
            "Page ${op.pageId.value} does not exist on board ${boardSession.boardId.value}"
        }
        val inverse = if (computeInverses) InverseSpec.SetPageTitle(op.pageId, current.title) else null
        pageSpec = current.copy(title = op.title)
        return inverse
    }

    private fun stageReorderElements(op: CanvasOp.ReorderElements): InverseSpec? {
        require(pageSpec != null) {
            "Page ${op.pageId.value} does not exist on board ${boardSession.boardId.value}"
        }
        val liveOrder = boardSession.currentElementOrder(op.pageId)
        require(op.elementIds.size == liveOrder.size && op.elementIds.toSet() == liveOrder.toSet()) {
            "reorder_elements elementIds must be an exact permutation of live elements " +
                "${liveOrder.map(ElementId::value)}, got ${op.elementIds.map(ElementId::value)}"
        }
        return if (computeInverses) InverseSpec.ReorderElements(op.pageId, liveOrder) else null
    }

    private fun requireActiveElement(targetPageId: PageId, elementId: ElementId): Element {
        require(pageSpec != null) { "Page ${targetPageId.value} does not exist on board ${boardSession.boardId.value}" }
        return requireNotNull(currentElement(elementId)) {
            "Element ${elementId.value} does not exist on page ${targetPageId.value}"
        }
    }

    private fun currentElement(elementId: ElementId): Element? =
        if (elementId in elements) elements[elementId] else boardSession.elementOf(pageId, elementId)
}
