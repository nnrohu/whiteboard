package com.chalkmate.feature.share.api

import androidx.lifecycle.SavedStateHandle
import com.chalkmate.core.domain.api.ExportBoardPdfUseCase
import com.chalkmate.core.domain.api.ExportBoardPdfWithOptionsUseCase
import com.chalkmate.core.domain.api.ExportPageImageUseCase
import com.chalkmate.core.domain.api.PdfExportOptions
import com.chalkmate.core.domain.api.PdfExportScope
import com.chalkmate.core.testing.api.FakeBoardImageExporter
import com.chalkmate.core.testing.api.FakeBoardPdfExporter
import com.chalkmate.core.testing.api.FakeBoardPdfOptionsExporter
import com.chalkmate.core.testing.api.FakeBoardRepository
import com.chalkmate.core.testing.api.FakeBoardTitleFormatter
import com.chalkmate.core.testing.api.FakeDispatcherProvider
import com.chalkmate.core.testing.api.PageBackgroundFixtures
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.runTest
import org.junit.jupiter.api.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

@OptIn(ExperimentalCoroutinesApi::class)
class SharePdfOptionsViewModelTest {
    @Test
    fun `forwards selected scope and header footer toggles to options exporter`() = runTest {
        val dispatcher = StandardTestDispatcher(testScheduler)
        val dispatchers = FakeDispatcherProvider(dispatcher)
        val ops = PageBackgroundFixtures.multiBackgroundBoardOps()
        val boardId = ops.first().boardId
        val targetPageId = ops.firstNotNullOf { it.pageId }
        val repo = FakeBoardRepository().apply { appendAll(ops) }
        val optionsExporter = FakeBoardPdfOptionsExporter()
        val vm = ShareViewModel(
            savedStateHandle = SavedStateHandle(
                mapOf(
                    SHARE_BOARD_ID_ARG to boardId.value,
                    SHARE_PAGE_ID_ARG to targetPageId.value,
                ),
            ),
            boardSummaryReader = repo,
            boardReader = repo,
            exportBoardPdf = ExportBoardPdfUseCase(repo, FakeBoardPdfExporter()),
            exportPageImage = ExportPageImageUseCase(repo, FakeBoardImageExporter()),
            boardTitleFormatter = FakeBoardTitleFormatter(),
            dispatchers = dispatchers,
            exportBoardPdfWithOptions = ExportBoardPdfWithOptionsUseCase(repo, optionsExporter),
        )
        advanceUntilIdle()
        assertTrue(vm.uiState.value.canSelectCurrentPagePdf)
        assertEquals(PdfExportScope.ALL_PAGES, vm.uiState.value.pdfScope)
        assertEquals(4, vm.uiState.value.effectivePdfPageCount)

        vm.onPdfScopeSelected(PdfExportScope.CURRENT_PAGE)
        vm.onPdfIncludeTitleHeaderChanged(false)
        vm.onPdfIncludePageNumbersChanged(false)
        assertEquals(1, vm.uiState.value.effectivePdfPageCount)
        vm.onExportClicked()
        advanceUntilIdle()

        assertEquals(
            PdfExportOptions(
                scope = PdfExportScope.CURRENT_PAGE,
                includeTitleHeader = false,
                includePageNumbers = false,
                currentPageId = targetPageId,
            ),
            optionsExporter.calls.single().second,
        )
        assertFalse(vm.uiState.value.isExporting)
    }
}
