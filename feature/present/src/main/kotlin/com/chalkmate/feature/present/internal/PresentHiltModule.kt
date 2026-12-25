package com.chalkmate.feature.present.internal

import com.chalkmate.core.domain.api.BoardReader
import com.chalkmate.core.domain.api.DispatcherProvider
import com.chalkmate.core.domain.api.PageRevisionReader
import com.chalkmate.core.domain.api.PageThumbnailProvider
import dagger.BindsOptionalOf
import dagger.Module
import dagger.Provides
import dagger.hilt.InstallIn
import dagger.hilt.android.components.ViewModelComponent
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.Dispatchers
import java.util.Optional

/** Bundles read-only domain dependencies for [com.chalkmate.feature.present.api.PresentViewModel]. */
internal class PresentViewModelDependencies(
    val boardReader: BoardReader,
    val dispatchers: DispatcherProvider,
    val pageRevisionReader: PageRevisionReader?,
    val pageThumbnailProvider: PageThumbnailProvider? = null,
)

@Module
@InstallIn(ViewModelComponent::class)
internal abstract class PresentHiltModule {
    @BindsOptionalOf
    abstract fun bindOptionalDispatcherProvider(): DispatcherProvider

    @BindsOptionalOf
    abstract fun bindOptionalPageRevisionReader(): PageRevisionReader

    @BindsOptionalOf
    abstract fun bindOptionalPageThumbnailProvider(): PageThumbnailProvider

    companion object {
        @Provides
        fun providePresentViewModelDependencies(
            boardReader: BoardReader,
            optionalDispatchers: Optional<DispatcherProvider>,
            optionalPageRevisionReader: Optional<PageRevisionReader>,
            optionalPageThumbnailProvider: Optional<PageThumbnailProvider>,
        ): PresentViewModelDependencies = PresentViewModelDependencies(
            boardReader = boardReader,
            dispatchers = optionalDispatchers.orElse(DefaultPresentDispatchers),
            pageRevisionReader = optionalPageRevisionReader.orElse(null),
            pageThumbnailProvider = optionalPageThumbnailProvider.orElse(null),
        )
    }
}

private object DefaultPresentDispatchers : DispatcherProvider {
    override val main: CoroutineDispatcher = Dispatchers.Main.immediate
    override val io: CoroutineDispatcher = Dispatchers.IO
    override val default: CoroutineDispatcher = Dispatchers.Default
}
