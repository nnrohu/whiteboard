package com.chalkmate.core.testing.api

import com.chalkmate.core.model.AssetId
import com.chalkmate.core.model.Author
import com.chalkmate.core.model.BoardId
import com.chalkmate.core.model.Bounds
import com.chalkmate.core.model.CanvasOp
import com.chalkmate.core.model.ColorToken
import com.chalkmate.core.model.Element
import com.chalkmate.core.model.ElementTransform
import com.chalkmate.core.model.PageBackground
import com.chalkmate.core.model.PageId
import com.chalkmate.core.model.PageSpec
import com.chalkmate.core.model.ShapeKind
import com.chalkmate.core.model.ShapeStyle
import com.chalkmate.core.model.SystemReason
import com.chalkmate.core.model.TextFont
import com.chalkmate.core.model.TextStyle
import kotlin.time.Duration.Companion.seconds
import kotlin.time.Instant

/**
 * Deterministic Sprint 7 fixture logs covering all 5 shapes, UTF-8/Devanagari text, local image
 * with required `alt`, grouped mixed resize (`1.1`), and `reorder_pages` (`1.5`) undo/redo (`S7-06`).
 */
object TeachingElementsFixtures {
    val BOARD_ID: BoardId = BoardId("b_teachFix01")
    val PAGE_1: PageId = PageId("p_teachFix01")
    val PAGE_2: PageId = PageId("p_teachFix02")
    val IMAGE_ASSET_ID: AssetId = AssetId("a_teachFix01")
    const val HINDI_TEXT: String = "प्रकाश संश्लेषण: पौधे सूर्य के प्रकाश से भोजन बनाते हैं"
    const val IMAGE_ALT: String = "Chloroplast diagram showing light reaction"
    private val BASE_TIME: Instant = Instant.parse("2026-12-23T14:00:00Z")
    private const val SHAPE_WIDTH = 140.0
    private const val SHAPE_HEIGHT = 100.0
    private const val SHAPE_STEP_X = 180.0
    private const val SHAPE_START_X = 80.0
    private const val SHAPE_Y = 100.0
    private const val STROKE_WIDTH = 4.0
    private const val TEXT_SIZE = 36.0
    private const val RESIZE_SCALE = 1.25

    /** Full replayable op log with shapes, Hindi text, image, grouped resize, and page reorder + undo/redo. */
    fun fullTeachingElementsOps(): List<CanvasOp> {
        val ids = FakeIdGenerator()
        val clock = FakeClock(BASE_TIME)
        val system = Author.System(SystemReason.TEMPLATE)
        val teacher = Author.Teacher(ids.nextUserId())

        val ops = mutableListOf<CanvasOp>(
            CanvasOp.CreatePage(
                ids.nextOpId(),
                BOARD_ID,
                PAGE_1,
                system,
                PageSpec(0, PageBackground.PLAIN, "Shapes & Text"),
                clock.advance(),
            ),
            CanvasOp.CreatePage(
                ids.nextOpId(),
                BOARD_ID,
                PAGE_2,
                system,
                PageSpec(1, PageBackground.GRID, "Exercises"),
                clock.advance(),
            ),
        )
        val shapeElements = createAllFiveShapes(ids)
        shapeElements.forEach { shape ->
            ops += addOp(ids, teacher, shape, clock.advance())
        }
        val textElement = Element.Text(
            id = ids.nextElementId(),
            bounds = Bounds(80.0, 280.0, 640.0, 120.0),
            text = HINDI_TEXT,
            style = TextStyle(TextFont.PRINT, ColorToken("ink.default"), size = TEXT_SIZE),
        )
        val imageElement = Element.Image(
            id = ids.nextElementId(),
            bounds = Bounds(800.0, 280.0, 320.0, 200.0),
            assetId = IMAGE_ASSET_ID,
            alt = IMAGE_ALT,
        )
        ops += addOp(ids, teacher, textElement, clock.advance())
        ops += addOp(ids, teacher, imageElement, clock.advance())
        ops += mixedResizeGroup(ids, teacher, listOf(shapeElements.first(), textElement, imageElement), clock)
        ops += reorderUndoRedoOps(ids, teacher, clock)
        return ops
    }

    /** Valid replayable Sprint 7 fixture scenarios keyed by name. */
    fun allNamed(): Map<String, List<CanvasOp>> {
        val all = fullTeachingElementsOps()
        val withoutReorder = all.takeWhile { it !is CanvasOp.ReorderPages }
        val undoReorder = all.dropLast(1)
        return mapOf(
            "elementsAndMixedResize" to withoutReorder,
            "reorderPagesUndo" to undoReorder,
            "fullTeachingElements" to all,
        )
    }

    private fun createAllFiveShapes(ids: FakeIdGenerator): List<Element.Shape> =
        ShapeKind.entries.mapIndexed { index, kind ->
            Element.Shape(
                id = ids.nextElementId(),
                bounds = Bounds(
                    x = SHAPE_START_X + index * SHAPE_STEP_X,
                    y = SHAPE_Y,
                    w = SHAPE_WIDTH,
                    h = SHAPE_HEIGHT,
                ),
                shape = kind,
                style = ShapeStyle(
                    stroke = ColorToken("ink.blue"),
                    fill = if (kind == ShapeKind.RECTANGLE) ColorToken("ink.blue") else null,
                    strokeWidth = STROKE_WIDTH,
                ),
            )
        }

    private fun mixedResizeGroup(
        ids: FakeIdGenerator,
        teacher: Author,
        elements: List<Element>,
        clock: FakeClock,
    ): List<CanvasOp> {
        val from = requireNotNull(ElementTransform.combinedBounds(elements))
        val to = from.copy(w = from.w * RESIZE_SCALE, h = from.h * RESIZE_SCALE)
        val groupId = ids.nextGroupId()
        val timestamp = clock.advance()
        return elements.map { element ->
            CanvasOp.UpdateElement(
                opId = ids.nextOpId(),
                boardId = BOARD_ID,
                pageId = PAGE_1,
                author = teacher,
                elementId = element.id,
                changes = ElementTransform.resizeChanges(element, from, to),
                createdAt = timestamp,
                groupId = groupId,
            )
        }
    }

    private fun reorderUndoRedoOps(ids: FakeIdGenerator, teacher: Author, clock: FakeClock): List<CanvasOp> {
        val reorder = CanvasOp.ReorderPages(
            opId = ids.nextOpId(),
            boardId = BOARD_ID,
            author = teacher,
            pageIds = listOf(PAGE_2, PAGE_1),
            createdAt = clock.advance(),
        )
        val undo = CanvasOp.ReorderPages(
            opId = ids.nextOpId(),
            boardId = BOARD_ID,
            author = teacher,
            pageIds = listOf(PAGE_1, PAGE_2),
            createdAt = clock.advance(),
            revertsOpId = reorder.opId,
        )
        val redo = CanvasOp.ReorderPages(
            opId = ids.nextOpId(),
            boardId = BOARD_ID,
            author = teacher,
            pageIds = listOf(PAGE_2, PAGE_1),
            createdAt = clock.advance(),
            revertsOpId = undo.opId,
        )
        return listOf(reorder, undo, redo)
    }

    private fun addOp(ids: FakeIdGenerator, author: Author, element: Element, createdAt: Instant) = CanvasOp.AddElement(
        opId = ids.nextOpId(),
        boardId = BOARD_ID,
        pageId = PAGE_1,
        author = author,
        element = element,
        createdAt = createdAt,
    )

    private fun FakeClock.advance(): Instant = now().also { advanceBy(1.seconds) }
}
