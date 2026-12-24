package com.chalkmate.app.pdf

import com.chalkmate.core.domain.api.BACKUP_FILE_EXTENSION
import com.chalkmate.core.model.BoardId
import org.junit.jupiter.api.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNotEquals
import kotlin.test.assertTrue

class AppBoardBackupAdaptersTest {
    @Test
    fun `safeBackupExportFileName hashes boardId without exposing raw id or path characters`() {
        val nameA = safeBackupExportFileName(BoardId("b_secretBoard01"))
        val nameB = safeBackupExportFileName(BoardId("b_secretBoard02"))

        assertTrue(nameA.startsWith("board_") && nameA.endsWith(BACKUP_FILE_EXTENSION))
        assertFalse("secretBoard" in nameA)
        assertFalse("/" in nameA || ".." in nameA)
        assertEquals(nameA, safeBackupExportFileName(BoardId("b_secretBoard01")))
        assertNotEquals(nameA, nameB)
    }

    @Test
    fun `isAllowedBackupImportUri accepts only content URIs with non-blank authority`() {
        assertTrue(isAllowedBackupImportUri("content", "com.android.providers.downloads.documents"))
        assertFalse(isAllowedBackupImportUri("file", "localhost"))
        assertFalse(isAllowedBackupImportUri("android.resource", "com.advik.whiteboard"))
        assertFalse(isAllowedBackupImportUri("content", ""))
        assertFalse(isAllowedBackupImportUri("content", "   "))
        assertFalse(isAllowedBackupImportUri("content", null))
        assertFalse(isAllowedBackupImportUri(null, "com.android.providers.downloads.documents"))
    }
}
