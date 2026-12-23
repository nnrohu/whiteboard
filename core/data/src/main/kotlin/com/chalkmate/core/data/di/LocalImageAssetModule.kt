package com.chalkmate.core.data.di

import android.content.Context
import com.chalkmate.core.data.repository.FileLocalImageAssetStore
import com.chalkmate.core.domain.api.DispatcherProvider
import com.chalkmate.core.domain.api.LocalImageAssetStore
import dagger.Binds
import dagger.Module
import dagger.Provides
import dagger.hilt.InstallIn
import dagger.hilt.android.qualifiers.ApplicationContext
import dagger.hilt.components.SingletonComponent
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.Dispatchers
import java.io.File
import java.util.Optional
import javax.inject.Singleton

@Module
@InstallIn(SingletonComponent::class)
internal abstract class LocalImageAssetModule {
    @Binds
    @Singleton
    abstract fun bindLocalImageAssetStore(impl: FileLocalImageAssetStore): LocalImageAssetStore

    companion object {
        private const val ASSETS_DIR = "assets"

        @Provides
        @Singleton
        fun provideFileLocalImageAssetStore(
            @ApplicationContext context: Context,
            optionalDispatchers: Optional<DispatcherProvider>,
        ): FileLocalImageAssetStore = FileLocalImageAssetStore(
            assetsDir = File(context.filesDir, ASSETS_DIR),
            dispatchers = optionalDispatchers.orElse(AssetStoreDefaultDispatchers),
        )
    }
}

private object AssetStoreDefaultDispatchers : DispatcherProvider {
    override val main: CoroutineDispatcher = Dispatchers.Main.immediate
    override val io: CoroutineDispatcher = Dispatchers.IO
    override val default: CoroutineDispatcher = Dispatchers.Default
}
