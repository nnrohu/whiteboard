package com.chalkmate.core.model

import kotlin.time.Instant

internal sealed interface InverseSpec {
    data class AddElement(val pageId: PageId, val element: Element) : InverseSpec
    data class RemoveElement(val pageId: PageId, val elementId: ElementId) : InverseSpec
    data class CreatePage(val pageId: PageId, val page: PageSpec) : InverseSpec
    data class RemovePage(val pageId: PageId) : InverseSpec
    data class UpdateElement(val pageId: PageId, val elementId: ElementId, val changes: ElementChanges) : InverseSpec
    data class SetPageBackground(val pageId: PageId, val background: PageBackground) : InverseSpec
    data class SetPageTitle(val pageId: PageId, val title: String?) : InverseSpec
    data class ReorderPages(val pageIds: List<PageId>) : InverseSpec

    fun toCanvasOp(
        opId: OpId,
        boardId: BoardId,
        author: Author,
        revertsOpId: OpId,
        createdAt: Instant,
        groupId: GroupId? = null,
        schemaVersion: String = CanvasOp.schemaVersionFor(groupId),
    ): CanvasOp = when (this) {
        is AddElement ->
            CanvasOp.AddElement(opId, boardId, pageId, author, element, createdAt, revertsOpId, groupId, schemaVersion)

        is RemoveElement -> CanvasOp.RemoveElement(
            opId,
            boardId,
            pageId,
            author,
            elementId,
            createdAt,
            revertsOpId,
            groupId,
            schemaVersion,
        )

        is CreatePage ->
            CanvasOp.CreatePage(opId, boardId, pageId, author, page, createdAt, revertsOpId, groupId, schemaVersion)

        is RemovePage ->
            CanvasOp.RemovePage(opId, boardId, pageId, author, createdAt, revertsOpId, groupId, schemaVersion)

        is UpdateElement -> CanvasOp.UpdateElement(
            opId,
            boardId,
            pageId,
            author,
            elementId,
            changes,
            createdAt,
            revertsOpId,
            groupId,
            schemaVersion,
        )

        is SetPageBackground -> CanvasOp.SetPageBackground(
            opId = opId,
            boardId = boardId,
            pageId = pageId,
            author = author,
            background = background,
            createdAt = createdAt,
            revertsOpId = revertsOpId,
            schemaVersion = CanvasOp.SCHEMA_VERSION_1_3,
        )

        is SetPageTitle -> CanvasOp.SetPageTitle(
            opId = opId,
            boardId = boardId,
            pageId = pageId,
            author = author,
            title = title,
            createdAt = createdAt,
            revertsOpId = revertsOpId,
            schemaVersion = CanvasOp.SCHEMA_VERSION_1_4,
        )

        is ReorderPages -> CanvasOp.ReorderPages(
            opId = opId,
            boardId = boardId,
            author = author,
            pageIds = pageIds,
            createdAt = createdAt,
            revertsOpId = revertsOpId,
            schemaVersion = CanvasOp.SCHEMA_VERSION_1_5,
        )
    }

    fun matches(op: CanvasOp): Boolean {
        val revertedId = op.revertsOpId ?: return false
        return op == toCanvasOp(
            opId = op.opId,
            boardId = op.boardId,
            author = op.author,
            revertsOpId = revertedId,
            createdAt = op.createdAt,
            groupId = op.groupId,
            schemaVersion = op.schemaVersion,
        )
    }
}

internal fun computeInverseSpec(session: BoardReducer.Session, op: CanvasOp): InverseSpec = when (op) {
    is CanvasOp.AddElement -> InverseSpec.RemoveElement(op.pageId, op.element.id)

    is CanvasOp.RemoveElement -> {
        val existing = requireNotNull(session.elementOf(op.pageId, op.elementId)) {
            "Element ${op.elementId.value} does not exist on page ${op.pageId.value}"
        }
        InverseSpec.AddElement(op.pageId, existing)
    }

    is CanvasOp.CreatePage -> InverseSpec.RemovePage(op.pageId)

    is CanvasOp.RemovePage -> {
        val spec = requireNotNull(session.pageSpecOf(op.pageId)) {
            "Page ${op.pageId.value} does not exist on board ${session.boardId.value}"
        }
        InverseSpec.CreatePage(op.pageId, spec)
    }

    is CanvasOp.UpdateElement -> {
        val existing = requireNotNull(session.elementOf(op.pageId, op.elementId)) {
            "Element ${op.elementId.value} does not exist on page ${op.pageId.value}"
        }
        InverseSpec.UpdateElement(op.pageId, op.elementId, invertElementChanges(existing, op.changes))
    }

    is CanvasOp.SetPageBackground -> {
        val spec = requireNotNull(session.pageSpecOf(op.pageId)) {
            "Page ${op.pageId.value} does not exist on board ${session.boardId.value}"
        }
        InverseSpec.SetPageBackground(op.pageId, spec.background)
    }

    is CanvasOp.SetPageTitle -> {
        val spec = requireNotNull(session.pageSpecOf(op.pageId)) {
            "Page ${op.pageId.value} does not exist on board ${session.boardId.value}"
        }
        InverseSpec.SetPageTitle(op.pageId, spec.title)
    }

    is CanvasOp.ReorderPages -> InverseSpec.ReorderPages(session.currentPageOrder)

    is CanvasOp.SetBoardTitle -> error("Board-level op ${op.opId.value} has no inverse (ADR 0009)")
}

internal fun invertElementChanges(before: Element, changes: ElementChanges): ElementChanges {
    val priorBounds = changes.bounds?.let { before.bounds }
    val priorRotation = changes.rotation?.let {
        requireNotNull(before.rotation) {
            "Cannot invert update_element that sets previously unset rotation in canvas-ops 1.0"
        }
    }
    return when (before) {
        is Element.Stroke -> ElementChanges(
            bounds = priorBounds,
            rotation = priorRotation,
            brush = changes.brush?.let { before.brush },
            points = changes.points?.let { before.points },
        )

        is Element.Image -> ElementChanges(
            bounds = priorBounds,
            rotation = priorRotation,
            alt = changes.alt?.let { before.alt },
        )

        is Element.Text, is Element.Shape, is Element.Equation ->
            invertStyledChanges(before, changes, priorBounds, priorRotation)
    }
}

private fun invertStyledChanges(
    before: Element,
    changes: ElementChanges,
    priorBounds: Bounds?,
    priorRotation: Double?,
): ElementChanges = when (before) {
    is Element.Text -> ElementChanges(
        bounds = priorBounds,
        rotation = priorRotation,
        text = changes.text?.let { before.text },
        style = changes.style?.let { before.style },
    )

    is Element.Shape -> ElementChanges(
        bounds = priorBounds,
        rotation = priorRotation,
        shape = changes.shape?.let { before.shape },
        style = changes.style?.let { before.style },
    )

    is Element.Equation -> ElementChanges(
        bounds = priorBounds,
        rotation = priorRotation,
        latex = changes.latex?.let { before.latex },
        style = changes.style?.let { before.style },
    )

    is Element.Stroke, is Element.Image -> error("Unexpected element kind for styled inverse: $before")
}
