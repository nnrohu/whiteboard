package com.chalkmate.core.domain.api

import com.chalkmate.core.model.AssetId
import com.chalkmate.core.model.Author
import com.chalkmate.core.model.Board
import com.chalkmate.core.model.BoardId
import com.chalkmate.core.model.Bounds
import com.chalkmate.core.model.CanvasOp
import com.chalkmate.core.model.Element
import com.chalkmate.core.model.ElementTransform
import com.chalkmate.core.model.Page
import com.chalkmate.core.model.PageBackground
import com.chalkmate.core.model.PageDelta
import com.chalkmate.core.model.PageId
import com.chalkmate.core.model.PageSpec
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlin.time.Clock

/** Maximum number of PDF pages imported in one action (`PI1`). */
const val MAX_IMPORT_PDF_PAGES: Int = 20

/** Default page-unit translation applied when pasting onto the source page (`CP1`). */
const val DEFAULT_PASTE_OFFSET: Double = 24.0

/**
 * Pure-Kotlin result of rendering local PDF pages into normalized `<= 1600 x 900` PNG payloads
 * (`PI1`). [truncated] is `true` when [totalSourcePages] exceeded the requested page cap.
 */
data class ImportedPdfResult(val pagePngs: List<ByteArray>, val totalSourcePages: Int, val truncated: Boolean = false) {
    init {
        require(pagePngs.isNotEmpty()) { "pagePngs must not be empty" }
        require(pagePngs.size <= MAX_IMPORT_PDF_PAGES) {
            "pagePngs size ${pagePngs.size} exceeds MAX_IMPORT_PDF_PAGES=$MAX_IMPORT_PDF_PAGES"
        }
        require(totalSourcePages >= pagePngs.size) {
            "totalSourcePages ($totalSourcePages) must be >= pagePngs.size (${pagePngs.size})"
        }
    }

    override fun equals(other: Any?): Boolean = other is ImportedPdfResult &&
        totalSourcePages == other.totalSourcePages &&
        truncated == other.truncated &&
        pagePngs.size == other.pagePngs.size &&
        pagePngs.indices.all { idx -> pagePngs[idx].contentEquals(other.pagePngs[idx]) }

    override fun hashCode(): Int {
        var result = pagePngs.fold(1) { acc, bytes -> 31 * acc + bytes.contentHashCode() }
        result = 31 * result + totalSourcePages
        result = 31 * result + truncated.hashCode()
        return result
    }
}

/** Summary returned after committing imported PDF pages into a board's op log (`PI1`). */
data class ImportPdfSummary(
    val firstImportedPageId: PageId,
    val importedPageCount: Int,
    val totalSourcePages: Int,
    val truncated: Boolean,
)

/** Summary returned after streaming rendered PDF pages into [LocalImageAssetStore] (`PI2`). */
data class PdfPageStreamSummary(val importedPageCount: Int, val totalSourcePages: Int, val truncated: Boolean = false) {
    init {
        require(importedPageCount in 1..MAX_IMPORT_PDF_PAGES) {
            "importedPageCount ($importedPageCount) must be in 1..$MAX_IMPORT_PDF_PAGES"
        }
        require(totalSourcePages >= importedPageCount) {
            "totalSourcePages ($totalSourcePages) must be >= importedPageCount ($importedPageCount)"
        }
    }
}

/** Renders pages from a local document URI (`content://`) into PNG byte arrays (`PI1`). */
fun interface PdfPageImporter {
    /** Renders up to [maxPages] pages from [uri] into aspect-preserving PNGs (`<= 1600 x 900`). */
    suspend fun renderPdfPages(uri: String, maxPages: Int): Result<ImportedPdfResult>
}

/**
 * Streams rendered PDF pages one at a time so callers persist and release each PNG before the next
 * page is rendered (`PI2`, PR `#226` A9 note).
 */
fun interface PdfPageStreamImporter {
    /**
     * Renders up to [maxPages] pages from [uri], calling [onPage] sequentially for each 0-based
     * page index, aborting immediately if [onPage] fails.
     */
    suspend fun renderPdfPagesStream(
        uri: String,
        maxPages: Int,
        onPage: suspend (pageIndex: Int, pngBytes: ByteArray) -> Result<Unit>,
    ): Result<PdfPageStreamSummary>
}

private class BufferedPdfPageStreamAdapter(private val delegate: PdfPageImporter) : PdfPageStreamImporter {
    override suspend fun renderPdfPagesStream(
        uri: String,
        maxPages: Int,
        onPage: suspend (pageIndex: Int, pngBytes: ByteArray) -> Result<Unit>,
    ): Result<PdfPageStreamSummary> {
        val renderedResult = delegate.renderPdfPages(uri, maxPages)
        val rendered = renderedResult.getOrNull()
        var failure = renderedResult.exceptionOrNull()
        if (rendered != null) {
            for ((index, pngBytes) in rendered.pagePngs.withIndex()) {
                val pageError = onPage(index, pngBytes).exceptionOrNull()
                if (pageError != null) {
                    failure = pageError
                    break
                }
            }
        }
        return if (failure != null || rendered == null) {
            Result.failure(requireNotNull(failure))
        } else {
            Result.success(
                PdfPageStreamSummary(
                    importedPageCount = rendered.pagePngs.size,
                    totalSourcePages = rendered.totalSourcePages,
                    truncated = rendered.truncated,
                ),
            )
        }
    }
}

/**
 * Imports up to [MAX_IMPORT_PDF_PAGES] PDF pages as `1600 x 900` light-paper image pages in one
 * atomic undoable batch (`PI1`, `PI2`, zero contract bump). Streams pages one at a time and deletes
 * every newly stored [AssetId] if streaming, storage, or op-log commit fails.
 */
class ImportPdfPagesUseCase(
    private val boardReader: BoardReader,
    private val opLogWriter: OpLogWriter,
    private val assetStore: LocalImageAssetStore,
    private val pdfPageStreamImporter: PdfPageStreamImporter,
    private val teacherIdProvider: TeacherIdProvider,
    private val idGenerator: IdGenerator,
    private val clock: Clock = Clock.System,
) {
    /** Compatibility constructor adapting a buffered [PdfPageImporter] to streaming execution. */
    constructor(
        boardReader: BoardReader,
        opLogWriter: OpLogWriter,
        assetStore: LocalImageAssetStore,
        pdfPageImporter: PdfPageImporter,
        teacherIdProvider: TeacherIdProvider,
        idGenerator: IdGenerator,
        clock: Clock = Clock.System,
    ) : this(
        boardReader = boardReader,
        opLogWriter = opLogWriter,
        assetStore = assetStore,
        pdfPageStreamImporter = BufferedPdfPageStreamAdapter(pdfPageImporter),
        teacherIdProvider = teacherIdProvider,
        idGenerator = idGenerator,
        clock = clock,
    )

    /**
     * Streams [uri], stores each page PNG in [assetStore] as it arrives, and appends `create_page`
     * + `add_element` (`image`) ops directly after [afterPageId] (or at the end when `null`).
     */
    @Suppress("TooGenericExceptionCaught")
    suspend operator fun invoke(boardId: BoardId, afterPageId: PageId?, uri: String): Result<ImportPdfSummary> {
        val boardResult = validatePdfImportTarget(boardReader, boardId, afterPageId, uri)
        return if (boardResult.isFailure) {
            Result.failure(requireNotNull(boardResult.exceptionOrNull()))
        } else {
            val board = boardResult.getOrThrow()
            streamAndAppendPdfPages(boardId, resolveInsertIndex(board, afterPageId), uri)
        }
    }

    @Suppress("TooGenericExceptionCaught")
    private suspend fun streamAndAppendPdfPages(
        boardId: BoardId,
        insertIndex: Int,
        uri: String,
    ): Result<ImportPdfSummary> {
        val storedAssets = mutableListOf<AssetId>()
        val ops = mutableListOf<CanvasOp>()
        val author = Author.Teacher(teacherIdProvider.getOrCreateTeacherId())
        val createdAt = clock.now()
        var firstPageId: PageId? = null
        return try {
            val summary = pdfPageStreamImporter.renderPdfPagesStream(uri, MAX_IMPORT_PDF_PAGES) { offset, pngBytes ->
                val assetId = idGenerator.nextAssetId()
                assetStore.putPng(assetId, pngBytes).also { result ->
                    if (result.isSuccess) {
                        storedAssets += assetId
                        val pageId = idGenerator.nextPageId()
                        // ADR 0008 (G8): each group belongs strictly to one pageId, committed atomically via appendAll.
                        val pageGroupId = idGenerator.nextGroupId()
                        if (firstPageId == null) firstPageId = pageId
                        ops += createPdfPageOp(
                            idGenerator.nextOpId(),
                            boardId,
                            pageId,
                            author,
                            insertIndex + offset,
                            pageGroupId,
                            createdAt,
                        )
                        ops += createPdfImageOp(
                            idGenerator.nextOpId(),
                            boardId,
                            pageId,
                            author,
                            Element.Image(
                                id = idGenerator.nextElementId(),
                                bounds = Bounds(0.0, 0.0, Page.WIDTH, Page.HEIGHT),
                                assetId = assetId,
                                alt = "Imported PDF page ${offset + 1}",
                            ),
                            pageGroupId,
                            createdAt,
                        )
                    }
                }
            }.getOrThrow()
            require(ops.isNotEmpty() && firstPageId != null) { "PDF importer produced zero pages" }
            opLogWriter.appendAll(ops)
            Result.success(
                ImportPdfSummary(
                    firstImportedPageId = requireNotNull(firstPageId),
                    importedPageCount = summary.importedPageCount,
                    totalSourcePages = summary.totalSourcePages,
                    truncated = summary.truncated,
                ),
            )
        } catch (e: CancellationException) {
            storedAssets.forEach { assetStore.deleteAsset(it) }
            throw e
        } catch (e: Exception) {
            storedAssets.forEach { assetStore.deleteAsset(it) }
            Result.failure(e)
        }
    }
}

/** Snapshot of copied board elements held ephemerally in memory (`CP1`). */
data class ElementClipboardSnapshot(val sourceBoardId: BoardId, val sourcePageId: PageId, val elements: List<Element>)

/** In-memory clipboard port shared across boards and pages inside the current app session (`CP1`). */
interface ElementClipboard {
    /** Observable snapshot (`null` when empty). */
    val snapshotFlow: StateFlow<ElementClipboardSnapshot?>

    /** Replaces the clipboard contents with [elements] copied from [sourceBoardId]/[sourcePageId]. */
    fun copy(sourceBoardId: BoardId, sourcePageId: PageId, elements: List<Element>)

    /** Returns the current snapshot, or `null` when empty. */
    fun get(): ElementClipboardSnapshot?

    /** Clears all copied elements from memory. */
    fun clear()
}

/** Thread-safe in-memory [ElementClipboard] backed by a [MutableStateFlow] (`CP1`). */
class InMemoryElementClipboard : ElementClipboard {
    private val state = MutableStateFlow<ElementClipboardSnapshot?>(null)

    override val snapshotFlow: StateFlow<ElementClipboardSnapshot?> = state.asStateFlow()

    override fun copy(sourceBoardId: BoardId, sourcePageId: PageId, elements: List<Element>) {
        state.value = if (elements.isEmpty()) {
            null
        } else {
            ElementClipboardSnapshot(sourceBoardId, sourcePageId, elements.toList())
        }
    }

    override fun get(): ElementClipboardSnapshot? = state.value

    override fun clear() {
        state.value = null
    }
}

/**
 * Pastes elements from [ElementClipboard] onto a target board/page in one atomic undoable batch
 * (`CP1`). Uses `(+24, +24)` clamped inside `1600 x 900` on the source page, and `(0, 0)` clamped
 * onto any other page. Shares existing `AssetId`s safely via `RoomBoardDeleter`.
 */
class PasteElementsUseCase(
    private val boardReader: BoardReader,
    private val opLogWriter: OpLogWriter,
    private val clipboard: ElementClipboard,
    private val teacherIdProvider: TeacherIdProvider,
    private val idGenerator: IdGenerator,
    private val clock: Clock = Clock.System,
) {
    /** Appends cloned `add_element` ops (`1.0` single or `1.1` grouped), or empty if nothing can paste. */
    suspend operator fun invoke(boardId: BoardId, pageId: PageId): List<CanvasOp.AddElement> {
        val clip = clipboard.get()?.takeIf { it.elements.isNotEmpty() }
        val board = if (clip != null) boardReader.getBoard(boardId) else null
        val pageExists = board?.pages?.any { it.id == pageId } == true
        return if (clip == null || !pageExists) {
            emptyList()
        } else {
            val delta = resolvePasteDelta(clip, boardId, pageId)
            val author = Author.Teacher(teacherIdProvider.getOrCreateTeacherId())
            val createdAt = clock.now()
            val groupId = if (clip.elements.size > 1) idGenerator.nextGroupId() else null
            val ops = clip.elements.map { element ->
                val cloned = ElementTransform.duplicateElement(
                    element = element,
                    newId = idGenerator.nextElementId(),
                    dx = delta.dx,
                    dy = delta.dy,
                )
                CanvasOp.AddElement(
                    opId = idGenerator.nextOpId(),
                    boardId = boardId,
                    pageId = pageId,
                    author = author,
                    element = cloned,
                    createdAt = createdAt,
                    groupId = groupId,
                )
            }
            opLogWriter.appendAll(ops)
            ops
        }
    }
}

private suspend fun validatePdfImportTarget(
    boardReader: BoardReader,
    boardId: BoardId,
    afterPageId: PageId?,
    uri: String,
): Result<Board> = runCatching {
    require(uri.isNotBlank()) { "PDF URI must not be blank" }
    val board = requireNotNull(boardReader.getBoard(boardId)) { "Board ${boardId.value} does not exist" }
    if (afterPageId != null) {
        require(board.pages.any { it.id == afterPageId }) {
            "Page ${afterPageId.value} does not exist on board ${boardId.value}"
        }
    }
    board
}

private fun resolveInsertIndex(board: Board, afterPageId: PageId?): Int = if (afterPageId == null) {
    board.pages.size
} else {
    board.pages.indexOfFirst { it.id == afterPageId } + 1
}

private fun resolvePasteDelta(clip: ElementClipboardSnapshot, targetBoardId: BoardId, targetPageId: PageId): PageDelta {
    val bounds = ElementTransform.combinedBounds(clip.elements) ?: return PageDelta(0.0, 0.0)
    return if (clip.sourceBoardId == targetBoardId && clip.sourcePageId == targetPageId) {
        ElementTransform.duplicateOffset(bounds, DEFAULT_PASTE_OFFSET)
    } else {
        ElementTransform.clampDelta(bounds, 0.0, 0.0)
    }
}

@Suppress("LongParameterList")
private fun createPdfPageOp(
    opId: com.chalkmate.core.model.OpId,
    boardId: BoardId,
    pageId: PageId,
    author: Author,
    index: Int,
    groupId: com.chalkmate.core.model.GroupId,
    createdAt: kotlin.time.Instant,
) = CanvasOp.CreatePage(
    opId = opId,
    boardId = boardId,
    pageId = pageId,
    author = author,
    page = PageSpec(index = index, background = PageBackground.PLAIN),
    createdAt = createdAt,
    groupId = groupId,
)

@Suppress("LongParameterList")
private fun createPdfImageOp(
    opId: com.chalkmate.core.model.OpId,
    boardId: BoardId,
    pageId: PageId,
    author: Author,
    element: Element.Image,
    groupId: com.chalkmate.core.model.GroupId,
    createdAt: kotlin.time.Instant,
) = CanvasOp.AddElement(
    opId = opId,
    boardId = boardId,
    pageId = pageId,
    author = author,
    element = element,
    createdAt = createdAt,
    groupId = groupId,
)
