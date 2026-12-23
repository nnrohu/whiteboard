package com.chalkmate.core.data.di

import android.content.Context
import android.os.Trace
import androidx.room.Room
import androidx.room.withTransaction
import com.chalkmate.core.data.repository.DryPageCacheCleaner
import com.chalkmate.core.data.repository.FileLocalImageAssetStore
import com.chalkmate.core.data.repository.OpLogTransactionRunner
import com.chalkmate.core.data.repository.OrphanDerivedDataCleaner
import com.chalkmate.core.data.repository.PreloadedPageOpsStore
import com.chalkmate.core.data.repository.RoomBoardDeleter
import com.chalkmate.core.data.repository.RoomBoardRepository
import com.chalkmate.core.data.repository.RoomBoardSummaryReader
import com.chalkmate.core.data.repository.RoomPageOpReader
import com.chalkmate.core.data.repository.fileDryPageCacheCleaner
import com.chalkmate.core.data.room.BoardDeleteDao
import com.chalkmate.core.data.room.BoardSummaryDao
import com.chalkmate.core.data.room.CanvasOpDao
import com.chalkmate.core.data.room.ChalkmateDatabase
import com.chalkmate.core.domain.api.ApplicationScope
import com.chalkmate.core.domain.api.BoardDeleter
import com.chalkmate.core.domain.api.BoardReader
import com.chalkmate.core.domain.api.BoardSummaryReader
import com.chalkmate.core.domain.api.DispatcherProvider
import com.chalkmate.core.domain.api.OpLogReader
import com.chalkmate.core.domain.api.OpLogWriter
import com.chalkmate.core.domain.api.PageOpReader
import com.chalkmate.core.domain.api.PageRevisionReader
import com.chalkmate.core.domain.api.SessionSettingsRepository
import dagger.Binds
import dagger.BindsOptionalOf
import dagger.Module
import dagger.Provides
import dagger.hilt.InstallIn
import dagger.hilt.android.qualifiers.ApplicationContext
import dagger.hilt.components.SingletonComponent
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import java.io.File
import java.util.Optional
import javax.inject.Singleton

@Module
@InstallIn(SingletonComponent::class)
internal abstract class OpLogDatabaseModule {
    @Binds
    @Singleton
    abstract fun bindBoardReader(impl: RoomBoardRepository): BoardReader

    @Binds
    @Singleton
    abstract fun bindOpLogReader(impl: RoomBoardRepository): OpLogReader

    @Binds
    @Singleton
    abstract fun bindOpLogWriter(impl: RoomBoardRepository): OpLogWriter

    @Binds
    @Singleton
    abstract fun bindBoardSummaryReader(impl: RoomBoardSummaryReader): BoardSummaryReader

    @Binds
    @Singleton
    abstract fun bindPageRevisionReader(impl: RoomBoardSummaryReader): PageRevisionReader

    @Binds
    @Singleton
    abstract fun bindPageOpReader(impl: RoomPageOpReader): PageOpReader

    @Binds
    @Singleton
    abstract fun bindBoardDeleter(impl: RoomBoardDeleter): BoardDeleter

    @BindsOptionalOf
    abstract fun bindOptionalDispatcherProvider(): DispatcherProvider

    @BindsOptionalOf
    @ApplicationScope
    abstract fun bindOptionalApplicationScope(): CoroutineScope

    companion object {
        private const val DRY_PAGES_CACHE_DIR = "dry_pages"

        @Provides
        @Singleton
        fun provideDatabase(@ApplicationContext context: Context): ChalkmateDatabase =
            Room.databaseBuilder(context, ChalkmateDatabase::class.java, ChalkmateDatabase.DATABASE_NAME)
                .addMigrations(ChalkmateDatabase.MIGRATION_1_2)
                .addCallback(ChalkmateDatabase.APPEND_ONLY_CALLBACK)
                .build()

        @Provides
        fun provideCanvasOpDao(database: ChalkmateDatabase): CanvasOpDao = database.canvasOpDao()

        @Provides
        fun provideBoardSummaryDao(database: ChalkmateDatabase): BoardSummaryDao = database.boardSummaryDao()

        @Provides
        fun provideBoardDeleteDao(database: ChalkmateDatabase): BoardDeleteDao = database.boardDeleteDao()

        @Provides
        fun provideTransactionRunner(database: ChalkmateDatabase): OpLogTransactionRunner =
            OpLogTransactionRunner { block -> database.withTransaction(block) }

        @Provides
        @Singleton
        fun provideDryPageCacheCleaner(@ApplicationContext context: Context): DryPageCacheCleaner =
            fileDryPageCacheCleaner(File(context.cacheDir, DRY_PAGES_CACHE_DIR))

        @Provides
        @Singleton
        fun provideOrphanDerivedDataCleaner(
            summaryDao: BoardSummaryDao,
            deleteDao: BoardDeleteDao,
            transactions: OpLogTransactionRunner,
            dryPageCacheCleaner: DryPageCacheCleaner,
            assetStore: FileLocalImageAssetStore,
            sessionSettingsRepository: SessionSettingsRepository,
            optionalDispatchers: Optional<DispatcherProvider>,
            @ApplicationScope optionalApplicationScope: Optional<CoroutineScope>,
        ): OrphanDerivedDataCleaner = OrphanDerivedDataCleaner(
            summaryDao = summaryDao,
            transactions = transactions,
            dryPageCacheCleaner = dryPageCacheCleaner,
            sessionSettingsRepository = sessionSettingsRepository,
            dispatchers = optionalDispatchers.orElse(DefaultDataDispatchers),
            applicationScope = optionalApplicationScope.orElse(null),
            deleteDao = deleteDao,
            assetStore = assetStore,
        )

        @Provides
        @Singleton
        fun provideRoomPageOpReader(
            dao: CanvasOpDao,
            preloadedStore: PreloadedPageOpsStore,
            optionalDispatchers: Optional<DispatcherProvider>,
        ): RoomPageOpReader = RoomPageOpReader(
            opDao = dao,
            dispatchers = optionalDispatchers.orElse(DefaultDataDispatchers),
            preloadedStore = preloadedStore,
        )

        @Provides
        @Singleton
        fun provideRoomBoardRepository(
            dao: CanvasOpDao,
            summaryDao: BoardSummaryDao,
            transactions: OpLogTransactionRunner,
            orphanCleaner: OrphanDerivedDataCleaner,
            preloadedStore: PreloadedPageOpsStore,
            optionalDispatchers: Optional<DispatcherProvider>,
        ): RoomBoardRepository {
            orphanCleaner.scheduleCleanupOnce()
            return RoomBoardRepository(
                dao = dao,
                summaryDao = summaryDao,
                transactions = transactions,
                dispatchers = optionalDispatchers.orElse(DefaultDataDispatchers),
                beginTrace = Trace::beginSection,
                endTrace = Trace::endSection,
                preloadedStore = preloadedStore,
            )
        }

        @Provides
        @Singleton
        fun provideRoomBoardSummaryReader(
            dao: CanvasOpDao,
            summaryDao: BoardSummaryDao,
            transactions: OpLogTransactionRunner,
            optionalDispatchers: Optional<DispatcherProvider>,
        ): RoomBoardSummaryReader = RoomBoardSummaryReader(
            opDao = dao,
            summaryDao = summaryDao,
            transactions = transactions,
            dispatchers = optionalDispatchers.orElse(DefaultDataDispatchers),
        )

        @Provides
        @Singleton
        fun provideRoomBoardDeleter(
            deleteDao: BoardDeleteDao,
            transactions: OpLogTransactionRunner,
            boardRepository: RoomBoardRepository,
            dryPageCacheCleaner: DryPageCacheCleaner,
            assetStore: FileLocalImageAssetStore,
            sessionSettingsRepository: SessionSettingsRepository,
            optionalDispatchers: Optional<DispatcherProvider>,
        ): RoomBoardDeleter = RoomBoardDeleter(
            deleteDao = deleteDao,
            transactions = transactions,
            boardRepository = boardRepository,
            dryPageCacheCleaner = dryPageCacheCleaner,
            sessionSettingsRepository = sessionSettingsRepository,
            dispatchers = optionalDispatchers.orElse(DefaultDataDispatchers),
            assetStore = assetStore,
        )
    }
}

private object DefaultDataDispatchers : DispatcherProvider {
    override val main: CoroutineDispatcher = Dispatchers.Main.immediate
    override val io: CoroutineDispatcher = Dispatchers.IO
    override val default: CoroutineDispatcher = Dispatchers.Default
}
