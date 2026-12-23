package com.chalkmate.app.pdf

import com.chalkmate.core.model.BoardId
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.io.TempDir
import java.io.File
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNotEquals
import kotlin.test.assertTrue

class AppBoardPdfExporterTest {
    @TempDir
    lateinit var tempDir: File

    @Test
    fun `safeExportFileName hashes boardId without exposing raw id or path characters`() {
        val nameA = safeExportFileName(BoardId("b_secretBoard01"))
        val nameB = safeExportFileName(BoardId("b_secretBoard02"))
        assertTrue(nameA.startsWith("notes_") && nameA.endsWith(".pdf"))
        assertFalse("secretBoard" in nameA)
        assertFalse("/" in nameA || ".." in nameA)
        assertEquals(nameA, safeExportFileName(BoardId("b_secretBoard01")))
        assertNotEquals(nameA, nameB)
    }

    @Test
    fun `pruneExports deletes stale files and keeps requested export`() {
        val exports = File(tempDir, EXPORTS_DIR_NAME).apply { mkdirs() }
        val staleFile = File(exports, "notes_old.pdf").apply { writeText("old") }
        val staleDir = File(exports, "nested").apply { mkdirs() }
        val keptFile = File(exports, "notes_current.pdf").apply { writeText("new") }

        pruneExports(exports, keepFileName = keptFile.name)

        assertFalse(staleFile.exists())
        assertFalse(staleDir.exists())
        assertTrue(keptFile.exists())
    }

    @Test
    fun `isValidShareUri accepts only content scheme on app fileprovider authority`() {
        val pkg = "com.advik.whiteboard"
        assertTrue(isValidShareUri("content", "$pkg.fileprovider", pkg))
        assertFalse(isValidShareUri("file", "$pkg.fileprovider", pkg))
        assertFalse(isValidShareUri("content", "com.evil.provider", pkg))
        assertFalse(isValidShareUri(null, "$pkg.fileprovider", pkg))
    }
}
