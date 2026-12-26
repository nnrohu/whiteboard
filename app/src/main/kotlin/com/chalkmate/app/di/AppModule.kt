package com.chalkmate.app.di

import android.content.Context
import android.content.pm.ApplicationInfo
import com.chalkmate.app.AppBoardThumbnailProvider
import com.chalkmate.app.AppInkImageProvider
import com.chalkmate.app.AppPageThumbnailProvider
import com.chalkmate.app.AppPreviewCacheManager
import com.chalkmate.app.pdf.AppBoardBackupExporter
import com.chalkmate.app.pdf.AppBoardBackupImporter
import com.chalkmate.app.pdf.AppBoardImageExporter
import com.chalkmate.app.pdf.AppBoardPdfExporter
import com.chalkmate.app.pdf.AppPdfPageImporter
import com.chalkmate.core.data.api.BoardBackupArchive
import com.chalkmate.core.domain.api.ApplicationScope
import com.chalkmate.core.domain.api.BoardBackupExporter
import com.chalkmate.core.domain.api.BoardBackupImporter
import com.chalkmate.core.domain.api.BoardImageExporter
import com.chalkmate.core.domain.api.BoardPdfExporter
import com.chalkmate.core.domain.api.BoardPdfOptionsExporter
import com.chalkmate.core.domain.api.BoardReader
import com.chalkmate.core.domain.api.BoardSummaryReader
import com.chalkmate.core.domain.api.BoardThumbnailProvider
import com.chalkmate.core.domain.api.BoardTitleFormatter
import com.chalkmate.core.domain.api.CreateBoardUseCase
import com.chalkmate.core.domain.api.DispatcherProvider
import com.chalkmate.core.domain.api.ElementClipboard
import com.chalkmate.core.domain.api.GatewayHealthChecker
import com.chalkmate.core.domain.api.GatewayHealthResult
import com.chalkmate.core.domain.api.IdGenerator
import com.chalkmate.core.domain.api.InMemoryElementClipboard
import com.chalkmate.core.domain.api.LocalImageAssetStore
import com.chalkmate.core.domain.api.MathOperation
import com.chalkmate.core.domain.api.MathSolveRequest
import com.chalkmate.core.domain.api.MathSolveResult
import com.chalkmate.core.domain.api.MathSolver
import com.chalkmate.core.domain.api.OpLogWriter
import com.chalkmate.core.domain.api.PageThumbnailProvider
import com.chalkmate.core.domain.api.PdfPageImporter
import com.chalkmate.core.domain.api.PdfPageStreamImporter
import com.chalkmate.core.domain.api.PreviewCacheManager
import com.chalkmate.core.domain.api.ResolveStartDestinationUseCase
import com.chalkmate.core.domain.api.SessionSettingsRepository
import com.chalkmate.core.model.BoardId
import com.chalkmate.core.model.CanvasOp
import com.chalkmate.core.model.ElementId
import com.chalkmate.core.model.OpId
import com.chalkmate.core.model.PageId
import com.chalkmate.core.model.RunId
import com.chalkmate.core.model.UlidGenerator
import com.chalkmate.core.model.UserId
import com.chalkmate.core.network.api.GatewayDefaultEndpoint
import com.chalkmate.core.network.api.GatewayHealthClient
import com.chalkmate.core.network.api.GatewayHealthStatus
import com.chalkmate.core.network.api.GatewayLoopbackPolicy
import com.chalkmate.core.network.api.GatewayMathClient
import com.chalkmate.core.network.api.GatewayMathRequest
import com.chalkmate.core.network.api.GatewayMathStatus
import dagger.Module
import dagger.Provides
import dagger.hilt.InstallIn
import dagger.hilt.android.qualifiers.ApplicationContext
import dagger.hilt.components.SingletonComponent
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import java.security.SecureRandom
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.util.Locale
import javax.inject.Singleton
import kotlin.random.asKotlinRandom
import kotlin.time.Clock
import kotlin.time.Instant
import java.time.Instant as JavaInstant

/**
 * App-level singleton bindings (`S1-19`, `S3-12`) shared across `core:data` and `feature:*`
 * modules, overriding module-local `@BindsOptionalOf` fallbacks.
 */
@Suppress("TooManyFunctions") // Root Hilt singleton graph wiring core and app ports.
@Module
@InstallIn(SingletonComponent::class)
internal object AppModule {
    @Provides
    @Singleton
    fun provideDispatcherProvider(): DispatcherProvider = DefaultDispatcherProvider()

    @Provides
    @Singleton
    @ApplicationScope
    fun provideApplicationScope(dispatcherProvider: DispatcherProvider): CoroutineScope =
        CoroutineScope(SupervisorJob() + dispatcherProvider.default)

    @Provides
    @Singleton
    fun provideIdGenerator(): IdGenerator = SecureUlidIdGenerator()

    @Provides
    @Singleton
    fun provideBoardTitleFormatter(): BoardTitleFormatter = LocaleBoardTitleFormatter()

    @Provides
    @Singleton
    fun provideCreateBoardUseCase(
        opLogWriter: OpLogWriter,
        boardTitleFormatter: BoardTitleFormatter,
        idGenerator: IdGenerator,
    ): CreateBoardUseCase = CreateBoardUseCase(
        opLogWriter = opLogWriter,
        boardTitleFormatter = boardTitleFormatter,
        idGenerator = idGenerator,
    )

    @Provides
    @Singleton
    fun provideResolveStartDestinationUseCase(
        boardSummaryReader: BoardSummaryReader,
        sessionSettingsRepository: SessionSettingsRepository,
        createBoardUseCase: CreateBoardUseCase,
    ): ResolveStartDestinationUseCase = ResolveStartDestinationUseCase(
        boardSummaryReader = boardSummaryReader,
        sessionSettingsRepository = sessionSettingsRepository,
        createBoard = createBoardUseCase,
    )

    @Provides
    @Singleton
    fun provideAppInkImageProvider(
        localImageAssetStore: LocalImageAssetStore,
        dispatcherProvider: DispatcherProvider,
    ): AppInkImageProvider = AppInkImageProvider(
        assetStore = localImageAssetStore,
        dispatchers = dispatcherProvider,
    )

    @Provides
    @Singleton
    fun provideAppBoardThumbnailProvider(
        @ApplicationContext context: Context,
        dispatcherProvider: DispatcherProvider,
    ): AppBoardThumbnailProvider = AppBoardThumbnailProvider(
        cacheDir = context.cacheDir,
        dispatchers = dispatcherProvider,
    )

    @Provides
    @Singleton
    fun provideBoardThumbnailProvider(provider: AppBoardThumbnailProvider): BoardThumbnailProvider = provider

    @Provides
    @Singleton
    fun provideAppPageThumbnailProvider(
        @ApplicationContext context: Context,
        dispatcherProvider: DispatcherProvider,
    ): AppPageThumbnailProvider = AppPageThumbnailProvider(
        cacheDir = context.cacheDir,
        dispatchers = dispatcherProvider,
    )

    @Provides
    @Singleton
    fun providePageThumbnailProvider(provider: AppPageThumbnailProvider): PageThumbnailProvider = provider

    @Provides
    @Singleton
    fun providePreviewCacheManager(
        @ApplicationContext context: Context,
        dispatcherProvider: DispatcherProvider,
        boardThumbnailProvider: AppBoardThumbnailProvider,
        pageThumbnailProvider: AppPageThumbnailProvider,
    ): PreviewCacheManager = AppPreviewCacheManager(
        cacheDir = context.cacheDir,
        dispatchers = dispatcherProvider,
        onClearMemoryCaches = {
            boardThumbnailProvider.clear()
            pageThumbnailProvider.clear()
        },
    )

    @Provides
    @Singleton
    fun provideAppBoardPdfExporter(
        @ApplicationContext context: Context,
        dispatcherProvider: DispatcherProvider,
        localImageAssetStore: LocalImageAssetStore,
    ): AppBoardPdfExporter = AppBoardPdfExporter(
        context = context,
        dispatchers = dispatcherProvider,
        assetStore = localImageAssetStore,
    )

    @Provides
    @Singleton
    fun provideBoardPdfExporter(exporter: AppBoardPdfExporter): BoardPdfExporter = exporter

    @Provides
    @Singleton
    fun provideBoardPdfOptionsExporter(exporter: AppBoardPdfExporter): BoardPdfOptionsExporter = exporter

    @Provides
    @Singleton
    fun provideBoardImageExporter(
        @ApplicationContext context: Context,
        boardReader: BoardReader,
        dispatcherProvider: DispatcherProvider,
        localImageAssetStore: LocalImageAssetStore,
    ): BoardImageExporter = AppBoardImageExporter(
        context = context,
        boardReader = boardReader,
        dispatchers = dispatcherProvider,
        assetStore = localImageAssetStore,
    )

    @Provides
    @Singleton
    fun provideBoardBackupExporter(
        @ApplicationContext context: Context,
        backupArchive: BoardBackupArchive,
        dispatcherProvider: DispatcherProvider,
    ): BoardBackupExporter = AppBoardBackupExporter(
        context = context,
        backupArchive = backupArchive,
        dispatchers = dispatcherProvider,
    )

    @Provides
    @Singleton
    fun provideBoardBackupImporter(
        @ApplicationContext context: Context,
        backupArchive: BoardBackupArchive,
        dispatcherProvider: DispatcherProvider,
    ): BoardBackupImporter = AppBoardBackupImporter(
        context = context,
        backupArchive = backupArchive,
        dispatchers = dispatcherProvider,
    )

    @Provides
    @Singleton
    fun provideAppPdfPageImporter(
        @ApplicationContext context: Context,
        dispatcherProvider: DispatcherProvider,
    ): AppPdfPageImporter = AppPdfPageImporter(
        context = context,
        dispatchers = dispatcherProvider,
    )

    @Provides
    @Singleton
    fun providePdfPageImporter(importer: AppPdfPageImporter): PdfPageImporter = importer

    @Provides
    @Singleton
    fun providePdfPageStreamImporter(importer: AppPdfPageImporter): PdfPageStreamImporter = importer

    @Provides
    @Singleton
    fun provideElementClipboard(): ElementClipboard = InMemoryElementClipboard()

    @Provides
    @Singleton
    fun provideGatewayLoopbackPolicy(@ApplicationContext context: Context): GatewayLoopbackPolicy =
        GatewayLoopbackPolicy(
            allowDebugLoopback = (context.applicationInfo.flags and ApplicationInfo.FLAG_DEBUGGABLE) != 0,
        )

    @Provides
    @Singleton
    fun provideGatewayDefaultEndpoint(): GatewayDefaultEndpoint =
        GatewayDefaultEndpoint(baseUrl = DEFAULT_BETA_GATEWAY_URL)

    @Provides
    @Singleton
    fun provideGatewayHealthChecker(healthClient: GatewayHealthClient): GatewayHealthChecker =
        GatewayHealthChecker { rawUrl ->
            when (val status = healthClient.checkHealth(rawUrl)) {
                is GatewayHealthStatus.Ok -> GatewayHealthResult.Ok(status.provider, status.schemaVersion)
                is GatewayHealthStatus.Error -> GatewayHealthResult.Error(status.message)
            }
        }

    @Provides
    @Singleton
    fun provideMathSolver(mathClient: GatewayMathClient): MathSolver = object : MathSolver {
        override suspend fun solve(request: MathSolveRequest): Result<MathSolveResult> {
            val status = mathClient.solve(
                GatewayMathRequest(
                    expression = request.expression,
                    operation = request.operation.name.lowercase(Locale.ROOT),
                    variable = request.variable,
                ),
            )
            return when (status) {
                is GatewayMathStatus.Ok -> {
                    val op = runCatching {
                        MathOperation.valueOf(status.response.operation.uppercase(Locale.ROOT))
                    }.getOrDefault(request.operation)
                    Result.success(
                        MathSolveResult(
                            operation = op,
                            variable = status.response.variable,
                            result = status.response.result,
                            latex = status.response.latex,
                            steps = status.response.steps,
                        ),
                    )
                }

                is GatewayMathStatus.Error -> Result.failure(IllegalStateException(status.message))
            }
        }
    }
}

private const val DEFAULT_BETA_GATEWAY_URL = "https://3.6.120.164.sslip.io"

/**
 * Formats default creation-time board titles (e.g. `"21 Dec, 10:42"`) in the device's locale and
 * time zone (`BH2`, ADR 0009, `S3-12`).
 */
internal class LocaleBoardTitleFormatter(
    private val localeProvider: () -> Locale = Locale::getDefault,
    private val zoneIdProvider: () -> ZoneId = ZoneId::systemDefault,
) : BoardTitleFormatter {
    override fun formatDefaultTitle(createdAt: Instant): String {
        val zoned = JavaInstant.ofEpochMilli(createdAt.toEpochMilliseconds()).atZone(zoneIdProvider())
        val formatted = DateTimeFormatter.ofPattern(TITLE_PATTERN, localeProvider())
            .format(zoned)
            .trim { it.isWhitespace() }
        return if (formatted.codePointCount(0, formatted.length) <= CanvasOp.BOARD_TITLE_MAX_CODE_POINTS) {
            formatted
        } else {
            formatted.substring(0, formatted.offsetByCodePoints(0, CanvasOp.BOARD_TITLE_MAX_CODE_POINTS))
        }
    }

    private companion object {
        const val TITLE_PATTERN = "d MMM, HH:mm"
    }
}

@Suppress("InjectDispatcher") // AppModule is the root DI binding providing production dispatchers.
internal class DefaultDispatcherProvider : DispatcherProvider {
    override val main: CoroutineDispatcher get() = Dispatchers.Main.immediate
    override val io: CoroutineDispatcher get() = Dispatchers.IO
    override val default: CoroutineDispatcher get() = Dispatchers.Default
}

internal class SecureUlidIdGenerator(
    private val ulid: UlidGenerator = UlidGenerator(Clock.System, SecureRandom().asKotlinRandom()),
) : IdGenerator {
    override fun nextOpId(): OpId = ulid.nextOpId()

    override fun nextBoardId(): BoardId = ulid.nextBoardId()

    override fun nextPageId(): PageId = ulid.nextPageId()

    override fun nextElementId(): ElementId = ulid.nextElementId()

    override fun nextUserId(): UserId = ulid.nextUserId()

    override fun nextRunId(): RunId = ulid.nextRunId()
}
