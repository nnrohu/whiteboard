package com.chalkmate.feature.board.internal

import com.chalkmate.core.domain.api.AddShapeUseCase
import com.chalkmate.core.domain.api.AddTextUseCase
import com.chalkmate.core.domain.api.CorruptOpLogException
import com.chalkmate.core.domain.api.InsertImageUseCase
import com.chalkmate.core.domain.api.ReorderPagesUseCase
import com.chalkmate.core.domain.api.ResizeElementsUseCase
import com.chalkmate.core.domain.api.UpdateImageAltUseCase
import com.chalkmate.core.domain.api.UpdateTextUseCase
import com.chalkmate.core.model.BoardId
import com.chalkmate.core.model.Bounds
import com.chalkmate.core.model.ColorToken
import com.chalkmate.core.model.Element
import com.chalkmate.core.model.ElementId
import com.chalkmate.core.model.ElementTransform
import com.chalkmate.core.model.Page
import com.chalkmate.core.model.PageId
import com.chalkmate.core.model.ShapeKind
import com.chalkmate.core.model.TextFont
import com.chalkmate.core.model.TextStyle
import com.chalkmate.core.model.UndoRedoHistory

private const val DEFAULT_TEXT_BOX_WIDTH = 420.0
private const val DEFAULT_TEXT_BOX_HEIGHT = 120.0
private const val MAX_INSERT_IMAGE_WIDTH = 800.0
private const val MAX_INSERT_IMAGE_HEIGHT = 450.0
private const val HALF_DIVISOR = 2.0

/**
 * Ephemeral state and command runners for Sprint 7 shapes, text, local images, resize commits,
 * and page reordering (`S7-08`).
 */
@Suppress("TooManyFunctions")
internal class BoardElementsController {
    var activeShapeKind: ShapeKind? = null
        private set

    var shapeFilled: Boolean = false
        private set

    var isTextToolActive: Boolean = false
        private set

    var pendingTextInsertBounds: Bounds? = null
        private set

    var editingTextElementId: ElementId? = null
        private set

    var editingImageAltElementId: ElementId? = null
        private set

    var pendingImageBounds: Bounds? = null
        private set

    private var pendingImagePngBytes: ByteArray? = null

    val hasPendingImageInsert: Boolean
        get() = pendingImagePngBytes != null && pendingImageBounds != null

    fun selectShape(kind: ShapeKind) {
        activeShapeKind = kind
        isTextToolActive = false
        clearTransientDialogs()
    }

    fun toggleShapeFilled() {
        shapeFilled = !shapeFilled
    }

    fun activateTextTool() {
        isTextToolActive = true
        activeShapeKind = null
        clearTransientDialogs()
    }

    fun exitTools() {
        activeShapeKind = null
        isTextToolActive = false
        clearTransientDialogs()
    }

    fun openTextEditorOrCreator(
        snapshot: UndoRedoHistory.Snapshot?,
        pageId: PageId?,
        x: Double,
        y: Double,
        tappedId: ElementId?,
    ) {
        val tappedText = tappedId?.let { id ->
            snapshot?.board?.pages?.firstOrNull { it.id == pageId }
                ?.elements?.firstOrNull { it.id == id } as? Element.Text
        }
        if (tappedText != null) {
            editingTextElementId = tappedText.id
            pendingTextInsertBounds = null
        } else {
            editingTextElementId = null
            pendingTextInsertBounds = computeTextInsertBounds(x, y)
        }
        editingImageAltElementId = null
        clearPendingImage()
    }

    fun openSelectedElementEditor(
        snapshot: UndoRedoHistory.Snapshot?,
        pageId: PageId?,
        selectedIds: List<ElementId>,
    ): Boolean {
        val singleId = selectedIds.singleOrNull() ?: return false
        val target = snapshot?.board?.pages?.firstOrNull { it.id == pageId }
            ?.elements?.firstOrNull { it.id == singleId }
        return when (target) {
            is Element.Text -> {
                editingTextElementId = target.id
                pendingTextInsertBounds = null
                editingImageAltElementId = null
                clearPendingImage()
                true
            }

            is Element.Image -> {
                editingImageAltElementId = target.id
                editingTextElementId = null
                pendingTextInsertBounds = null
                clearPendingImage()
                true
            }

            else -> false
        }
    }

    fun stagePickedImage(pngBytes: ByteArray, pixelWidth: Int, pixelHeight: Int) {
        pendingImagePngBytes = pngBytes
        pendingImageBounds = computeInsertedImageBounds(pixelWidth, pixelHeight)
        editingImageAltElementId = null
        editingTextElementId = null
        pendingTextInsertBounds = null
    }

    fun dismissTextDialog() {
        pendingTextInsertBounds = null
        editingTextElementId = null
    }

    fun dismissImageAltDialog() {
        editingImageAltElementId = null
        clearPendingImage()
    }

    fun clearTransientDialogs() {
        pendingTextInsertBounds = null
        editingTextElementId = null
        editingImageAltElementId = null
        clearPendingImage()
    }

    fun pruneMissingEditingTargets(snapshot: UndoRedoHistory.Snapshot, pageId: PageId?) {
        val ids = snapshot.board.pages.firstOrNull { it.id == pageId }?.elements?.map { it.id }?.toSet().orEmpty()
        if (editingTextElementId != null && editingTextElementId !in ids) {
            editingTextElementId = null
        }
        if (editingImageAltElementId != null && editingImageAltElementId !in ids) {
            editingImageAltElementId = null
        }
    }

    @Suppress("LongParameterList")
    suspend fun createShape(
        useCase: AddShapeUseCase,
        boardId: BoardId,
        pageId: PageId,
        kind: ShapeKind,
        bounds: Bounds,
        strokeColor: ColorToken,
        fillColor: ColorToken?,
        snapshot: UndoRedoHistory.Snapshot?,
        awaitNext: suspend () -> Unit,
    ) {
        if (snapshot?.board?.pages?.none { it.id == pageId } == true) return
        useCase(boardId, pageId, kind, bounds, strokeColor, fillColor)
        awaitNext()
    }

    @Suppress("LongParameterList")
    suspend fun saveText(
        addText: AddTextUseCase?,
        updateText: UpdateTextUseCase?,
        boardId: BoardId,
        pageId: PageId,
        rawText: String,
        font: TextFont,
        color: ColorToken,
        size: Double,
        snapshot: UndoRedoHistory.Snapshot?,
        awaitNext: suspend () -> Unit,
    ) {
        val editingId = editingTextElementId
        val insertBounds = pendingTextInsertBounds
        if (snapshot?.board?.pages?.none { it.id == pageId } == true) return
        if (editingId != null && updateText != null) {
            val updated = updateText(boardId, pageId, editingId, rawText, TextStyle(font, color, size))
            dismissTextDialog()
            if (updated != null) awaitNext()
        } else if (insertBounds != null && addText != null) {
            addText(boardId, pageId, insertBounds, rawText, font, color, size)
            dismissTextDialog()
            awaitNext()
        }
    }

    @Suppress("LongParameterList")
    suspend fun confirmImageAlt(
        insertImage: InsertImageUseCase?,
        updateImageAlt: UpdateImageAltUseCase?,
        boardId: BoardId,
        pageId: PageId,
        rawAlt: String,
        snapshot: UndoRedoHistory.Snapshot?,
        onCorrupt: () -> Unit,
        awaitNext: suspend () -> Unit,
    ) {
        val editingId = editingImageAltElementId
        val bytes = pendingImagePngBytes
        val bounds = pendingImageBounds
        if (snapshot?.board?.pages?.none { it.id == pageId } == true) return
        if (editingId != null && updateImageAlt != null) {
            val updated = updateImageAlt(boardId, pageId, editingId, rawAlt)
            dismissImageAltDialog()
            if (updated != null) awaitNext()
        } else if (bytes != null && bounds != null && insertImage != null) {
            val result = insertImage(boardId, pageId, bounds, bytes, rawAlt)
            dismissImageAltDialog()
            if (result.exceptionOrNull() is CorruptOpLogException) {
                onCorrupt()
            } else if (result.isSuccess) {
                awaitNext()
            }
        }
    }

    @Suppress("LongParameterList")
    suspend fun resizeSelection(
        useCase: ResizeElementsUseCase,
        boardId: BoardId,
        pageId: PageId,
        elementIds: List<ElementId>,
        fromBounds: Bounds,
        toBounds: Bounds,
        snapshot: UndoRedoHistory.Snapshot?,
        awaitNext: suspend () -> Unit,
    ) {
        if (snapshot?.board?.pages?.none { it.id == pageId } == true) return
        val appended = useCase(boardId, pageId, elementIds, fromBounds, toBounds)
        if (appended.isNotEmpty()) awaitNext()
    }

    @Suppress("LongParameterList")
    suspend fun reorderPage(
        useCase: ReorderPagesUseCase,
        boardId: BoardId,
        pageId: PageId,
        delta: Int,
        snapshot: UndoRedoHistory.Snapshot?,
        awaitNext: suspend () -> Unit,
    ) {
        val pages = snapshot?.board?.pages ?: return
        val fromIndex = pages.indexOfFirst { it.id == pageId }
        val toIndex = fromIndex + delta
        if (fromIndex < 0 || toIndex !in pages.indices || fromIndex == toIndex) return
        val reorderedIds = pages.map(Page::id).toMutableList()
        val moved = reorderedIds.removeAt(fromIndex)
        reorderedIds.add(toIndex, moved)
        val appended = useCase(boardId, reorderedIds)
        if (appended != null) awaitNext()
    }

    private fun clearPendingImage() {
        pendingImagePngBytes = null
        pendingImageBounds = null
    }
}

internal fun computeTextInsertBounds(x: Double, y: Double): Bounds {
    val left = x.coerceIn(0.0, Page.WIDTH - DEFAULT_TEXT_BOX_WIDTH)
    val top = y.coerceIn(0.0, Page.HEIGHT - DEFAULT_TEXT_BOX_HEIGHT)
    return Bounds(x = left, y = top, w = DEFAULT_TEXT_BOX_WIDTH, h = DEFAULT_TEXT_BOX_HEIGHT)
}

internal fun computeInsertedImageBounds(pixelWidth: Int, pixelHeight: Int): Bounds {
    val safeW = pixelWidth.coerceAtLeast(1).toDouble()
    val safeH = pixelHeight.coerceAtLeast(1).toDouble()
    val scale = minOf(MAX_INSERT_IMAGE_WIDTH / safeW, MAX_INSERT_IMAGE_HEIGHT / safeH)
    val width = (safeW * scale).coerceIn(ElementTransform.MIN_DIMENSION, Page.WIDTH)
    val height = (safeH * scale).coerceIn(ElementTransform.MIN_DIMENSION, Page.HEIGHT)
    val left = (Page.WIDTH - width) / HALF_DIVISOR
    val top = (Page.HEIGHT - height) / HALF_DIVISOR
    return Bounds(x = left, y = top, w = width, h = height)
}
