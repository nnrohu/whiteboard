package com.chalkmate.core.data.di

import com.chalkmate.core.data.api.BoardBackupArchive
import com.chalkmate.core.data.repository.FileLocalImageAssetStore
import com.chalkmate.core.data.repository.ZipBoardBackupService
import com.chalkmate.core.domain.api.DispatcherProvider
import com.chalkmate.core.domain.api.IdGenerator
import com.chalkmate.core.domain.api.OpLogReader
import com.chalkmate.core.domain.api.OpLogWriter
import com.chalkmate.core.domain.api.SessionSettingsRepository
import com.chalkmate.core.model.AssetId
import com.chalkmate.core.model.BoardId
import com.chalkmate.core.model.ElementId
import com.chalkmate.core.model.GroupId
import com.chalkmate.core.model.OpId
import com.chalkmate.core.model.PageId
import com.chalkmate.core.model.RunId
import com.chalkmate.core.model.Ulid
import com.chalkmate.core.model.UserId
import dagger.Module
import dagger.Provides
import dagger.hilt.InstallIn
import dagger.hilt.components.SingletonComponent
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.Dispatchers
import java.util.Optional
import javax.inject.Singleton

@Module
@InstallIn(SingletonComponent::class)
internal object BackupModule {
    @Provides
    @Singleton
    fun provideBoardBackupArchive(
        opLogReader: OpLogReader,
        opLogWriter: OpLogWriter,
        assetStore: FileLocalImageAssetStore,
        optionalDispatchers: Optional<DispatcherProvider>,
        optionalSessionSettingsRepository: Optional<SessionSettingsRepository>,
    ): BoardBackupArchive = ZipBoardBackupService(
        opLogReader = opLogReader,
        opLogWriter = opLogWriter,
        assetStore = assetStore,
        idGenerator = BackupUlidIdGenerator,
        dispatchers = optionalDispatchers.orElse(BackupDefaultDispatchers),
        sessionSettingsRepository = optionalSessionSettingsRepository.orElse(null),
    )
}

private object BackupUlidIdGenerator : IdGenerator {
    override fun nextOpId(): OpId = OpId(Ulid.generate())
    override fun nextGroupId(): GroupId = GroupId(Ulid.generate())
    override fun nextBoardId(): BoardId = BoardId("b_${Ulid.generate()}")
    override fun nextPageId(): PageId = PageId("p_${Ulid.generate()}")
    override fun nextElementId(): ElementId = ElementId("e_${Ulid.generate()}")
    override fun nextAssetId(): AssetId = AssetId("a_${Ulid.generate()}")
    override fun nextUserId(): UserId = UserId("u_${Ulid.generate()}")
    override fun nextRunId(): RunId = RunId("run_${Ulid.generate()}")
}

private object BackupDefaultDispatchers : DispatcherProvider {
    override val main: CoroutineDispatcher = Dispatchers.Main.immediate
    override val io: CoroutineDispatcher = Dispatchers.IO
    override val default: CoroutineDispatcher = Dispatchers.Default
}
