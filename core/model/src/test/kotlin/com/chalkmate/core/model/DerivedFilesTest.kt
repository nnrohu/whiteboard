package com.chalkmate.core.model

import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertFalse
import org.junit.jupiter.api.Assertions.assertNotEquals
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test

class DerivedFilesTest {
    @Test
    fun `folder name is stable, hashed and never the raw id`() {
        val id = BoardId("b_derivedBoard01")
        val name = id.derivedFilesFolderName()

        assertEquals(name, BoardId(id.value).derivedFilesFolderName())
        assertTrue(name.matches(Regex("b_[0-9a-f]{32}")))
        assertFalse(name.contains(id.value))
    }

    @Test
    fun `different boards get different folders and never the shared folder`() {
        val a = BoardId("b_derivedBoard01").derivedFilesFolderName()
        val b = BoardId("b_derivedBoard02").derivedFilesFolderName()

        assertNotEquals(a, b)
        assertNotEquals(UNSCOPED_DERIVED_FILES_FOLDER, a)
    }
}
