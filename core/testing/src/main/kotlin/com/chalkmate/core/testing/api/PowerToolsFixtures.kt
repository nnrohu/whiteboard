package com.chalkmate.core.testing.api

import com.chalkmate.core.model.AssetId
import com.chalkmate.core.model.Author
import com.chalkmate.core.model.BoardId
import com.chalkmate.core.model.Bounds
import com.chalkmate.core.model.Brush
import com.chalkmate.core.model.BrushFamily
import com.chalkmate.core.model.CanvasOp
import com.chalkmate.core.model.ColorToken
import com.chalkmate.core.model.Element
import com.chalkmate.core.model.PageBackground
import com.chalkmate.core.model.PageId
import com.chalkmate.core.model.PageSpec
import com.chalkmate.core.model.ShapeKind
import com.chalkmate.core.model.ShapeStyle
import com.chalkmate.core.model.StrokePoint
import com.chalkmate.core.model.SystemReason
import com.chalkmate.core.model.TextFont
import com.chalkmate.core.model.TextStyle
import kotlin.time.Duration.Companion.seconds
import kotlin.time.Instant

/**
 * Deterministic Sprint 8 fixture logs exercising `reorder_elements` (`1.6`, ADR 0014) undo/redo,
 * grouped duplicate page (`1.1`, reusing `AssetId`), grouped clear page (`1.1`), and corrupt ZIP
 * test bytes (`S8-06`).
 */
object PowerToolsFixtures {
    val BOARD_ID: BoardId = BoardId("b_powerFix01")
    val PAGE_1: PageId = PageId("p_powerFix01")
    val PAGE_2_COPY: PageId = PageId("p_powerFix02")
    val IMAGE_ASSET_ID: AssetId = AssetId("a_powerFix01")
    private val BASE_TIME: Instant = Instant.parse("2026-12-24T09:00:00Z")
    private const val STROKE_WIDTH = 4.5
    private const val TEXT_SIZE = 32.0
    private const val SHAPE_STROKE_WIDTH = 4.0
    private val CORRUPT_ZIP_BYTES = byteArrayOf(0x50, 0x4B, 0x00, 0x00, 0x13, 0x37, 0x7F)
    private const val STROKE_X = 120.0
    private const val STROKE_Y = 120.0
    private const val STROKE_W = 220.0
    private const val STROKE_H = 40.0
    private const val STROKE_POINT_Y = 140.0
    private const val STROKE_END_X = 340.0
    private const val STROKE_PRESSURE_START = 0.5
    private const val STROKE_PRESSURE_END = 0.6
    private const val STROKE_TIME_END_MS = 24L

    /** Deterministic non-ZIP bytes useful for testing backup import rejection. */
    fun corruptZipBytes(): ByteArray = CORRUPT_ZIP_BYTES.copyOf()

    /** Full replayable op log with mixed elements, z-order reorder + undo/redo, duplicate, and clear page. */
    fun fullPowerToolsOps(): List<CanvasOp> {
        val ids = FakeIdGenerator()
        val clock = FakeClock(BASE_TIME)
        val system = Author.System(SystemReason.TEMPLATE)
        val teacher = Author.Teacher(ids.nextUserId())
        val stroke = sampleStroke(ids.nextElementId())
        val rect = Element.Shape(
            id = ids.nextElementId(),
            bounds = Bounds(100.0, 100.0, 260.0, 180.0),
            shape = ShapeKind.RECTANGLE,
            style = ShapeStyle(stroke = ColorToken("ink.blue"), strokeWidth = SHAPE_STROKE_WIDTH),
        )
        val image = Element.Image(
            id = ids.nextElementId(),
            bounds = Bounds(160.0, 120.0, 240.0, 180.0),
            assetId = IMAGE_ASSET_ID,
            alt = "Layered diagram",
        )
        val label = Element.Text(
            id = ids.nextElementId(),
            bounds = Bounds(180.0, 140.0, 220.0, 60.0),
            text = "Top label",
            style = TextStyle(TextFont.PRINT, ColorToken("ink.default"), size = TEXT_SIZE),
        )
        val base = listOf(
            CanvasOp.CreatePage(
                ids.nextOpId(),
                BOARD_ID,
                PAGE_1,
                system,
                PageSpec(0, PageBackground.PLAIN, "Layering"),
                clock.advance(),
            ),
            addOp(ids, teacher, PAGE_1, stroke, clock.advance()),
            addOp(ids, teacher, PAGE_1, rect, clock.advance()),
            addOp(ids, teacher, PAGE_1, image, clock.advance()),
            addOp(ids, teacher, PAGE_1, label, clock.advance()),
        )
        val reorder = reorderUndoRedoOps(
            ids = ids,
            teacher = teacher,
            initial = listOf(stroke.id, rect.id, image.id, label.id),
            reordered = listOf(rect.id, image.id, label.id, stroke.id),
            clock = clock,
        )
        val dupGroup = duplicatePageOps(ids, teacher, listOf(rect, image), clock)
        val clonedIds = dupGroup.filterIsInstance<CanvasOp.AddElement>().map { it.element.id }
        val clearGroup = clearCopyPageOps(ids, teacher, clonedIds, clock)
        return base + reorder + dupGroup + clearGroup
    }

    /** Named replayable Sprint 8 scenarios all valid against `canvas-ops` `1.6`. */
    fun allNamed(): Map<String, List<CanvasOp>> {
        val full = fullPowerToolsOps()
        val withReorder = full.takeWhile { it.pageId != PAGE_2_COPY }
        val withDuplicate = full.dropLast(2)
        return mapOf(
            "zOrderUndoRedo" to withReorder,
            "duplicatePageReusingAsset" to withDuplicate,
            "fullPowerTools" to full,
        )
    }

    private fun reorderUndoRedoOps(
        ids: FakeIdGenerator,
        teacher: Author,
        initial: List<com.chalkmate.core.model.ElementId>,
        reordered: List<com.chalkmate.core.model.ElementId>,
        clock: FakeClock,
    ): List<CanvasOp> {
        val forward = CanvasOp.ReorderElements(ids.nextOpId(), BOARD_ID, PAGE_1, teacher, reordered, clock.advance())
        val undo = CanvasOp.ReorderElements(
            ids.nextOpId(),
            BOARD_ID,
            PAGE_1,
            teacher,
            initial,
            clock.advance(),
            revertsOpId = forward.opId,
        )
        val redo = CanvasOp.ReorderElements(
            ids.nextOpId(),
            BOARD_ID,
            PAGE_1,
            teacher,
            reordered,
            clock.advance(),
            revertsOpId = undo.opId,
        )
        return listOf(forward, undo, redo)
    }

    private fun duplicatePageOps(
        ids: FakeIdGenerator,
        teacher: Author,
        elements: List<Element>,
        clock: FakeClock,
    ): List<CanvasOp> {
        val groupId = ids.nextGroupId()
        val ts = clock.advance()
        val createCopy = CanvasOp.CreatePage(
            opId = ids.nextOpId(),
            boardId = BOARD_ID,
            pageId = PAGE_2_COPY,
            author = teacher,
            page = PageSpec(index = 1, background = PageBackground.PLAIN, title = "Layering copy"),
            createdAt = ts,
            groupId = groupId,
        )
        val cloned = elements.map { element ->
            val newId = ids.nextElementId()
            when (element) {
                is Element.Stroke -> element.copy(id = newId)
                is Element.Text -> element.copy(id = newId)
                is Element.Shape -> element.copy(id = newId)
                is Element.Equation -> element.copy(id = newId)
                is Element.Image -> element.copy(id = newId)
            }
        }
        return listOf(createCopy) + cloned.map { addOp(ids, teacher, PAGE_2_COPY, it, ts, groupId) }
    }

    private fun clearCopyPageOps(
        ids: FakeIdGenerator,
        teacher: Author,
        elementIds: List<com.chalkmate.core.model.ElementId>,
        clock: FakeClock,
    ): List<CanvasOp> {
        val groupId = ids.nextGroupId()
        val ts = clock.advance()
        return elementIds.asReversed().map { elementId ->
            CanvasOp.RemoveElement(ids.nextOpId(), BOARD_ID, PAGE_2_COPY, teacher, elementId, ts, groupId = groupId)
        }
    }

    private fun sampleStroke(id: com.chalkmate.core.model.ElementId): Element.Stroke = Element.Stroke(
        id = id,
        bounds = Bounds(STROKE_X, STROKE_Y, STROKE_W, STROKE_H),
        brush = Brush(BrushFamily.PEN, size = STROKE_WIDTH, color = ColorToken("ink.red")),
        points = listOf(
            StrokePoint(STROKE_X, STROKE_POINT_Y, p = STROKE_PRESSURE_START, t = 0L),
            StrokePoint(STROKE_END_X, STROKE_POINT_Y, p = STROKE_PRESSURE_END, t = STROKE_TIME_END_MS),
        ),
    )

    private fun addOp(
        ids: FakeIdGenerator,
        author: Author,
        pageId: PageId,
        element: Element,
        createdAt: Instant,
        groupId: com.chalkmate.core.model.GroupId? = null,
    ) = CanvasOp.AddElement(
        opId = ids.nextOpId(),
        boardId = BOARD_ID,
        pageId = pageId,
        author = author,
        element = element,
        createdAt = createdAt,
        groupId = groupId,
    )

    private fun FakeClock.advance(): Instant = now().also { advanceBy(1.seconds) }
}
