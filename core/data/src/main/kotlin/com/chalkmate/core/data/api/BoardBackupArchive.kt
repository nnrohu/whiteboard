package com.chalkmate.core.data.api

import com.chalkmate.core.domain.api.ImportedBoardResult
import com.chalkmate.core.model.BoardId
import java.io.File
import java.io.InputStream

/**
 * Hardened `.chalkmate` ZIP backup contract exposed by `core:data` so `app` can wrap it with
 * least-privilege `FileProvider` and Storage Access Framework (`OpenDocument`) handles (`BK1`, `BK2`,
 * `S1`).
 */
interface BoardBackupArchive {
    /**
     * Exports [boardId]'s validated op log and referenced PNG assets into [outputFile] atomically,
     * returning the written file size in bytes.
     */
    suspend fun exportToFile(boardId: BoardId, outputFile: File): Result<Long>

    /**
     * Safely validates and imports a `.chalkmate` ZIP stream into a new board with freshly
     * remapped identifiers so existing boards are never overwritten.
     */
    suspend fun importFromStream(inputStream: InputStream): Result<ImportedBoardResult>
}
