package com.chalkmate.feature.share.api

import androidx.lifecycle.SavedStateHandle
import com.chalkmate.core.domain.api.CorruptOpLogException
import com.chalkmate.core.domain.api.ExportBoardBackupUseCase
import com.chalkmate.core.domain.api.ExportBoardPdfUseCase
import com.chalkmate.core.domain.api.ExportPageImageUseCase
import com.chalkmate.core.testing.api.FakeBoardBackupExporter
import com.chalkmate.core.testing.api.FakeBoardImageExporter
import com.chalkmate.core.testing.api.FakeBoardPdfExporter
import com.chalkmate.core.testing.api.FakeBoardRepository
import com.chalkmate.core.testing.api.FakeBoardTitleFormatter
import com.chalkmate.core.testing.api.FakeDispatcherProvider
import com.chalkmate.core.testing.api.PageBackgroundFixtures
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.runTest
import org.junit.jupiter.api.Test
import java.io.IOException
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue

@OptIn(ExperimentalCoroutinesApi::class)
class ShareBackupViewModelTest {
    @Test
    fun `backup export emits one-shot descriptor, retries errors, blocks corrupt logs, and resets cancel`() = runTest {
        val ops = PageBackgroundFixtures.multiBackgroundBoardOps()
        val boardId = ops.first().boardId
        val repository = FakeBoardRepository(ops)
        val backupExporter = FakeBoardBackupExporter()
        val dispatchers = FakeDispatcherProvider(testScheduler)
        val vm = ShareViewModel(
            savedStateHandle = SavedStateHandle(mapOf(SHARE_BOARD_ID_ARG to boardId.value)),
            boardSummaryReader = repository,
            boardReader = repository,
            exportBoardPdf = ExportBoardPdfUseCase(repository, FakeBoardPdfExporter()),
            exportPageImage = ExportPageImageUseCase(repository, FakeBoardImageExporter()),
            boardTitleFormatter = FakeBoardTitleFormatter(),
            dispatchers = dispatchers,
            exportBoardBackup = ExportBoardBackupUseCase(repository, backupExporter),
        )
        advanceUntilIdle()

        vm.onFormatSelected(ShareFormat.BACKUP)
        assertEquals(ShareFormat.BACKUP, vm.uiState.value.format)
        assertTrue(vm.uiState.value.canExport)
        assertEquals(0, repository.fullReadCount)

        vm.onExportClicked()
        advanceUntilIdle()
        val exported = assertNotNull(vm.uiState.value.pendingShareBackup)
        assertNull(vm.uiState.value.pendingShare)
        assertNull(vm.uiState.value.pendingShareImage)
        assertEquals(listOf(boardId), backupExporter.calls)
        assertTrue(exported.displayName.endsWith(".chalkmate"))

        vm.onShareBackupHandled()
        assertNull(vm.uiState.value.pendingShareBackup)

        backupExporter.failNextWith(IOException("Disk full"))
        vm.onExportClicked()
        advanceUntilIdle()
        assertEquals(ShareErrorKind.EXPORT_FAILED, vm.uiState.value.errorKind)
        assertTrue(vm.uiState.value.canExport)

        vm.onRetryClicked()
        advanceUntilIdle()
        assertNull(vm.uiState.value.errorKind)
        assertNotNull(vm.uiState.value.pendingShareBackup)

        backupExporter.failNextWith(CancellationException("cancelled"))
        vm.onExportClicked()
        advanceUntilIdle()
        assertFalse(vm.uiState.value.isExporting)
        assertNull(vm.uiState.value.errorKind)

        backupExporter.failNextWith(CorruptOpLogException(boardId, "Bad op"))
        vm.onExportClicked()
        advanceUntilIdle()
        assertEquals(ShareErrorKind.CORRUPT_BOARD, vm.uiState.value.errorKind)
        assertFalse(vm.uiState.value.canExport)
    }
}
