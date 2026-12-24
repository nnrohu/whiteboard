package com.chalkmate.feature.home.internal

import com.chalkmate.core.domain.api.BoardBackupImporter
import com.chalkmate.core.domain.api.BoardDeleter
import com.chalkmate.core.domain.api.BoardReader
import com.chalkmate.core.domain.api.BoardSummaryReader
import com.chalkmate.core.domain.api.BoardThumbnailProvider
import com.chalkmate.core.domain.api.BoardTitleFormatter
import com.chalkmate.core.domain.api.CopyBoardTagsUseCase
import com.chalkmate.core.domain.api.CreateBoardFromTemplateUseCase
import com.chalkmate.core.domain.api.CreateBoardUseCase
import com.chalkmate.core.domain.api.DeleteBoardUseCase
import com.chalkmate.core.domain.api.DispatcherProvider
import com.chalkmate.core.domain.api.DuplicateBoardUseCase
import com.chalkmate.core.domain.api.IdGenerator
import com.chalkmate.core.domain.api.ImportBoardBackupUseCase
import com.chalkmate.core.domain.api.ObserveBoardSummariesUseCase
import com.chalkmate.core.domain.api.OpLogWriter
import com.chalkmate.core.domain.api.RenameBoardUseCase
import com.chalkmate.core.domain.api.SessionSettingsRepository
import com.chalkmate.core.domain.api.SetBoardTagsUseCase
import com.chalkmate.core.domain.api.TeacherIdProvider
import com.chalkmate.core.model.BoardId
import com.chalkmate.core.model.ElementId
import com.chalkmate.core.model.GroupId
import com.chalkmate.core.model.OpId
import com.chalkmate.core.model.PageId
import com.chalkmate.core.model.RunId
import com.chalkmate.core.model.UlidGenerator
import com.chalkmate.core.model.UserId
import dagger.BindsOptionalOf
import dagger.Module
import dagger.Provides
import dagger.hilt.InstallIn
import dagger.hilt.android.components.ViewModelComponent
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.Dispatchers
import java.security.SecureRandom
import java.util.Optional
import kotlin.random.asKotlinRandom
import kotlin.time.Clock

@Suppress("LongParameterList") // Bundles domain use cases and helpers for Hilt ViewModel wiring.
internal class HomeViewModelDependencies(
    val observeBoardSummaries: ObserveBoardSummariesUseCase,
    val createBoard: CreateBoardUseCase,
    val renameBoard: RenameBoardUseCase,
    val deleteBoard: DeleteBoardUseCase,
    val boardTitleFormatter: BoardTitleFormatter,
    val clock: Clock,
    val dispatchers: DispatcherProvider,
    val sessionSettingsRepository: SessionSettingsRepository? = null,
    val importBoardBackup: ImportBoardBackupUseCase? = null,
    val createBoardFromTemplate: CreateBoardFromTemplateUseCase? = null,
    val duplicateBoard: DuplicateBoardUseCase? = null,
    val thumbnailProvider: BoardThumbnailProvider? = null,
    val setBoardTags: SetBoardTagsUseCase? = null,
    val copyBoardTags: CopyBoardTagsUseCase? = null,
)

@Module
@InstallIn(ViewModelComponent::class)
internal abstract class HomeHiltModule {
    @BindsOptionalOf
    abstract fun bindOptionalDispatcherProvider(): DispatcherProvider

    @BindsOptionalOf
    abstract fun bindOptionalIdGenerator(): IdGenerator

    @BindsOptionalOf
    abstract fun bindOptionalBoardTitleFormatter(): BoardTitleFormatter

    @BindsOptionalOf
    abstract fun bindOptionalClock(): Clock

    @BindsOptionalOf
    abstract fun bindOptionalSessionSettingsRepository(): SessionSettingsRepository

    @BindsOptionalOf
    abstract fun bindOptionalBoardBackupImporter(): BoardBackupImporter

    @BindsOptionalOf
    abstract fun bindOptionalBoardReader(): BoardReader

    @BindsOptionalOf
    abstract fun bindOptionalBoardThumbnailProvider(): BoardThumbnailProvider

    companion object {
        @Suppress("LongParameterList") // Hilt factory assembling home use cases from bound interfaces.
        @Provides
        fun provideHomeViewModelDependencies(
            boardSummaryReader: BoardSummaryReader,
            boardDeleter: BoardDeleter,
            opLogWriter: OpLogWriter,
            teacherIdProvider: TeacherIdProvider,
            optionalDispatchers: Optional<DispatcherProvider>,
            optionalIdGenerator: Optional<IdGenerator>,
            optionalTitleFormatter: Optional<BoardTitleFormatter>,
            optionalClock: Optional<Clock>,
            optionalSessionSettingsRepository: Optional<SessionSettingsRepository>,
            optionalBackupImporter: Optional<BoardBackupImporter>,
            optionalBoardReader: Optional<BoardReader>,
            optionalThumbnailProvider: Optional<BoardThumbnailProvider>,
        ): HomeViewModelDependencies {
            val dispatchers = optionalDispatchers.orElse(DefaultHomeDispatchers)
            val ids = optionalIdGenerator.orElseGet { DefaultHomeIdGenerator }
            val titleFormatter = optionalTitleFormatter.orElseGet { DefaultBoardTitleFormatter() }
            val clock = optionalClock.orElse(Clock.System)
            val settingsRepo = optionalSessionSettingsRepository.orElse(null)
            return HomeViewModelDependencies(
                observeBoardSummaries = ObserveBoardSummariesUseCase(boardSummaryReader),
                createBoard = CreateBoardUseCase(opLogWriter, titleFormatter, ids, clock),
                renameBoard = RenameBoardUseCase(boardSummaryReader, opLogWriter, teacherIdProvider, ids, clock),
                deleteBoard = DeleteBoardUseCase(boardDeleter),
                boardTitleFormatter = titleFormatter,
                clock = clock,
                dispatchers = dispatchers,
                sessionSettingsRepository = settingsRepo,
                importBoardBackup = optionalBackupImporter.orElse(null)?.let(::ImportBoardBackupUseCase),
                createBoardFromTemplate = CreateBoardFromTemplateUseCase(opLogWriter, ids, clock),
                duplicateBoard = optionalBoardReader.orElse(null)?.let { reader ->
                    DuplicateBoardUseCase(reader, opLogWriter, ids, clock)
                },
                thumbnailProvider = optionalThumbnailProvider.orElse(null),
                setBoardTags = settingsRepo?.let(::SetBoardTagsUseCase),
                copyBoardTags = settingsRepo?.let(::CopyBoardTagsUseCase),
            )
        }
    }
}

private object DefaultHomeDispatchers : DispatcherProvider {
    override val main: CoroutineDispatcher = Dispatchers.Main.immediate
    override val io: CoroutineDispatcher = Dispatchers.IO
    override val default: CoroutineDispatcher = Dispatchers.Default
}

private object DefaultHomeIdGenerator : IdGenerator {
    private val ulid: UlidGenerator by lazy {
        UlidGenerator(Clock.System, SecureRandom().asKotlinRandom())
    }

    override fun nextOpId(): OpId = ulid.nextOpId()

    override fun nextGroupId(): GroupId = ulid.nextGroupId()

    override fun nextBoardId(): BoardId = ulid.nextBoardId()

    override fun nextPageId(): PageId = ulid.nextPageId()

    override fun nextElementId(): ElementId = ulid.nextElementId()

    override fun nextUserId(): UserId = ulid.nextUserId()

    override fun nextRunId(): RunId = ulid.nextRunId()
}
