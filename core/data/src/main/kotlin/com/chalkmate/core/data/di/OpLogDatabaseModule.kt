package com.chalkmate.core.data.di

import android.content.Context
import androidx.room.Room
import androidx.room.withTransaction
import com.chalkmate.core.data.repository.OpLogTransactionRunner
import com.chalkmate.core.data.repository.RoomBoardRepository
import com.chalkmate.core.data.room.CanvasOpDao
import com.chalkmate.core.data.room.ChalkmateDatabase
import com.chalkmate.core.domain.api.BoardReader
import com.chalkmate.core.domain.api.DispatcherProvider
import com.chalkmate.core.domain.api.OpLogReader
import com.chalkmate.core.domain.api.OpLogWriter
import dagger.Binds
import dagger.BindsOptionalOf
import dagger.Module
import dagger.Provides
import dagger.hilt.InstallIn
import dagger.hilt.android.qualifiers.ApplicationContext
import dagger.hilt.components.SingletonComponent
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.Dispatchers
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

    @BindsOptionalOf
    abstract fun bindOptionalDispatcherProvider(): DispatcherProvider

    companion object {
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
        fun provideTransactionRunner(database: ChalkmateDatabase): OpLogTransactionRunner =
            OpLogTransactionRunner { block -> database.withTransaction(block) }

        @Provides
        @Singleton
        fun provideRoomBoardRepository(
            dao: CanvasOpDao,
            transactions: OpLogTransactionRunner,
            optionalDispatchers: Optional<DispatcherProvider>,
        ): RoomBoardRepository = RoomBoardRepository(
            dao = dao,
            transactions = transactions,
            dispatchers = optionalDispatchers.orElse(DefaultDataDispatchers),
        )
    }
}

private object DefaultDataDispatchers : DispatcherProvider {
    override val main: CoroutineDispatcher = Dispatchers.Main.immediate
    override val io: CoroutineDispatcher = Dispatchers.IO
    override val default: CoroutineDispatcher = Dispatchers.Default
}
