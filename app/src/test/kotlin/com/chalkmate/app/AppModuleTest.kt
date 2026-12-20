package com.chalkmate.app

import com.chalkmate.app.di.AppModule
import com.chalkmate.core.model.BoardId
import com.chalkmate.core.model.ElementId
import com.chalkmate.core.model.PageId
import com.chalkmate.core.model.RunId
import com.chalkmate.core.model.Ulid
import com.chalkmate.core.model.UserId
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.setMain
import org.junit.jupiter.api.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotEquals
import kotlin.test.assertTrue

class AppModuleTest {
    @OptIn(ExperimentalCoroutinesApi::class)
    @Test
    fun `provideDispatcherProvider binds standard Dispatchers`() {
        val dispatchers = AppModule.provideDispatcherProvider()

        assertEquals(Dispatchers.IO, dispatchers.io)
        assertEquals(Dispatchers.Default, dispatchers.default)

        val testMain = UnconfinedTestDispatcher()
        Dispatchers.setMain(testMain)
        try {
            assertEquals(Dispatchers.Main.immediate, dispatchers.main)
        } finally {
            Dispatchers.resetMain()
        }
    }

    @Test
    fun `provideIdGenerator produces schema-valid unique ULID identifiers`() {
        val ids = AppModule.provideIdGenerator()

        val op1 = ids.nextOpId()
        val op2 = ids.nextOpId()
        assertNotEquals(op1, op2)
        assertTrue(Ulid.isValid(op1.value))
        assertTrue(Ulid.isValid(op2.value))

        val boardId = ids.nextBoardId()
        assertTrue(BoardId.isValid(boardId.value))
        assertTrue(Ulid.isValid(boardId.value.removePrefix(BoardId.PREFIX)))

        val pageId = ids.nextPageId()
        assertTrue(PageId.isValid(pageId.value))
        assertTrue(Ulid.isValid(pageId.value.removePrefix(PageId.PREFIX)))

        val elementId = ids.nextElementId()
        assertTrue(ElementId.isValid(elementId.value))
        assertTrue(Ulid.isValid(elementId.value.removePrefix(ElementId.PREFIX)))

        val userId = ids.nextUserId()
        assertTrue(UserId.isValid(userId.value))
        assertTrue(Ulid.isValid(userId.value.removePrefix(UserId.PREFIX)))

        val runId = ids.nextRunId()
        assertTrue(RunId.isValid(runId.value))
        assertTrue(Ulid.isValid(runId.value.removePrefix(RunId.PREFIX)))
    }
}
