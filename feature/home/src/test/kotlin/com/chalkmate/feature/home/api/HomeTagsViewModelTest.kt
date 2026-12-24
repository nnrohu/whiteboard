package com.chalkmate.feature.home.api

import com.chalkmate.core.domain.api.BoardSortOrder
import com.chalkmate.core.domain.api.CopyBoardTagsUseCase
import com.chalkmate.core.domain.api.CreateBoardUseCase
import com.chalkmate.core.domain.api.DeleteBoardUseCase
import com.chalkmate.core.domain.api.DuplicateBoardUseCase
import com.chalkmate.core.domain.api.ObserveBoardSummariesUseCase
import com.chalkmate.core.domain.api.RenameBoardUseCase
import com.chalkmate.core.domain.api.SetBoardTagsUseCase
import com.chalkmate.core.domain.api.tagsFor
import com.chalkmate.core.domain.api.withBoardTags
import com.chalkmate.core.testing.api.FakeBoardRepository
import com.chalkmate.core.testing.api.FakeBoardTitleFormatter
import com.chalkmate.core.testing.api.FakeClock
import com.chalkmate.core.testing.api.FakeDispatcherProvider
import com.chalkmate.core.testing.api.FakeIdGenerator
import com.chalkmate.core.testing.api.FakeSessionSettingsRepository
import com.chalkmate.core.testing.api.FakeTeacherIdProvider
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import org.junit.After
import org.junit.Before
import org.junit.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue

@OptIn(ExperimentalCoroutinesApi::class)
class HomeTagsViewModelTest {
    private val testDispatcher = StandardTestDispatcher()

    @Before
    fun setUp() {
        Dispatchers.setMain(testDispatcher)
    }

    @After
    fun tearDown() {
        Dispatchers.resetMain()
    }

    @Test
    fun `manage tags dialog enforces limits, persists tags, filters with search and sort, and copies on duplicate`() =
        runTest(testDispatcher) {
            val repo = FakeBoardRepository()
            val settings = FakeSessionSettingsRepository()
            val ids = FakeIdGenerator()
            val clock = FakeClock()
            val teacher = FakeTeacherIdProvider()
            val createBoard = CreateBoardUseCase(repo, FakeBoardTitleFormatter(), ids, clock)
            val b1 = createBoard()
            val b2 = createBoard()
            RenameBoardUseCase(repo, repo, teacher, ids, clock)(b1.id, "Algebra Intro")
            RenameBoardUseCase(repo, repo, teacher, ids, clock)(b2.id, "Geometry Notes")
            settings.updateSettings { it.withBoardTags(b2.id, linkedSetOf("Math", "Grade 8")) }

            val vm = HomeViewModel(
                observeBoardSummaries = ObserveBoardSummariesUseCase(repo),
                createBoard = createBoard,
                renameBoard = RenameBoardUseCase(repo, repo, teacher, ids, clock),
                deleteBoard = DeleteBoardUseCase(repo),
                boardTitleFormatter = FakeBoardTitleFormatter(),
                clock = clock,
                dispatchers = FakeDispatcherProvider(testScheduler),
                sessionSettingsRepository = settings,
                duplicateBoard = DuplicateBoardUseCase(repo, repo, ids, clock),
                setBoardTags = SetBoardTagsUseCase(settings),
                copyBoardTags = CopyBoardTagsUseCase(settings),
            )
            advanceUntilIdle()

            // Manage tags dialog adds, validates length/blank/max, dedupes, and saves.
            vm.onOpenManageTags(b1.id)
            vm.onAddDraftTagInDialog()
            assertEquals(ManageTagsErrorKind.BLANK_OR_INVALID, vm.uiState.value.manageTagsDialog?.errorKind)
            vm.onManageTagsDraftChanged("x".repeat(25))
            assertEquals(ManageTagsErrorKind.TOO_LONG, vm.uiState.value.manageTagsDialog?.errorKind)

            listOf("Math", "math", "Revision", "Term 1", "Unit 2", "Quiz").forEach { tag ->
                vm.onManageTagsDraftChanged(tag)
                vm.onAddDraftTagInDialog()
            }
            vm.onManageTagsDraftChanged("Extra")
            vm.onAddDraftTagInDialog()
            assertEquals(ManageTagsErrorKind.MAX_TAGS_REACHED, vm.uiState.value.manageTagsDialog?.errorKind)
            vm.onSaveManageTags()
            advanceUntilIdle()
            assertNull(vm.uiState.value.manageTagsDialog)
            assertEquals(
                listOf("Math", "Revision", "Term 1", "Unit 2", "Quiz"),
                settings.getSettings().tagsFor(b1.id).toList(),
            )

            // Tag filter composes with search and sort.
            vm.onTagFilterSelected("MATH")
            vm.onSortOrderSelected(BoardSortOrder.TITLE_ASC)
            assertEquals(listOf(b1.id, b2.id), vm.uiState.value.visibleItems.map { it.id })
            vm.onSearchQueryChanged("Geom")
            assertEquals(listOf(b2.id), vm.uiState.value.visibleItems.map { it.id })
            vm.onClearSearch()
            assertNull(vm.uiState.value.activeTagFilter)

            // Duplicate copies tags onto the new board.
            vm.onDuplicateBoard(b2.id)
            advanceUntilIdle()
            val copyItem = assertNotNull(vm.uiState.value.items.firstOrNull { it.title == "Geometry Notes copy" })
            assertEquals(settings.getSettings().tagsFor(b2.id), settings.getSettings().tagsFor(copyItem.id))
            assertTrue(vm.uiState.value.availableTags.contains("Math"))
        }
}
