# app

**Owner:** A0 Architect · **Layer:** Wiring

## Purpose
Application class (Hilt graph root), single activity, Navigation 3 routing (`ChalkmateNavHost`, `S3-12`), app-level DI bindings (`DispatcherProvider`, `IdGenerator`, `BoardTitleFormatter`, `ResolveStartDestinationUseCase`), board-to-Ink slot wiring (`ADR 0007`), checked-in Baseline/Startup Profiles (`S3-15`), and benchmark-only pre-launch fixture seeding hooks (`S1-21`, `S3-14`).

## Public API
None: nothing depends on `app`.

| Type | What it does |
| --- | --- |
| `ChalkmateApplication` | Hilt `@HiltAndroidApp` root attaching the app component graph |
| `AppModule` | Provides `@Singleton DispatcherProvider`, `@Singleton IdGenerator` (`UlidGenerator` + `SecureRandom`), `LocaleBoardTitleFormatter` (`BoardTitleFormatter`), `ResolveStartDestinationUseCase`, `AppInkImageProvider`, `AppBoardThumbnailProvider` (`BoardThumbnailProvider`), `AppPageThumbnailProvider` (`PageThumbnailProvider`), `AppBoardPdfExporter` (`BoardPdfExporter` + `BoardPdfOptionsExporter`), `AppBoardImageExporter` (`BoardImageExporter`), `AppBoardBackupExporter` (`BoardBackupExporter`), `AppBoardBackupImporter` (`BoardBackupImporter`), `AppPdfPageImporter` (`PdfPageImporter` + `PdfPageStreamImporter`), `@Singleton InMemoryElementClipboard` (`ElementClipboard`), and `GatewayLoopbackPolicy` bound strictly to `ApplicationInfo.FLAG_DEBUGGABLE` (`S18-07`) |
| `ChalkmateNavHost`, `ChalkmateRoute`, `AppStartViewModel` | Navigation 3 host wiring `feature:home`, `feature:board`, `feature:autopilot`, `feature:present`, `feature:share`, and `feature:settings` (`N1`–`N5`, `S6-10`, `S7-09`, `S8-10`, `S10-06`, `S16-06`, `S17-07`, `S18-07`), passing the `PackageManager` version/code label (`buildConfig = false`) into `SettingsRoute`, launching `ActivityResultContracts.PickVisualMedia` (`ImageOnly`) and `ActivityResultContracts.OpenDocument` (`.chalkmate` backups and `application/pdf` imports) with zero storage permissions, normalizing picked images off the main thread, forwarding `AppInkImageProvider` to Board and Present surfaces, passing `initialPageId` into `Present` and `Share`, routing `Autopilot(boardId, pageId)` for draft review (and `Open Settings` -> `Settings`), hoisting `LazyListState`/`LazyGridState` (`N3`), placing an uncomposed `Home` entry beneath `Board` on cold start (`F1`), reporting `ReportDrawnWhen { homeState.isLoaded }`, and persisting first-start `lastBoardId`/`lastPageId` before publishing `StartDestination.Board` (PR #114) |
| `LocalImageNormalizer` | Rejects non-`content://` URIs, applies `androidx.exifinterface.media.ExifInterface` orientation, scales down to `<= 1600 × 900` via sampled decode + fresh `ARGB_8888` bitmap, and re-encodes to PNG so EXIF/GPS metadata never survives (`EL3`, `S1`, `S7-09`) |
| `AppInkImageProvider` | In-memory LRU-cached `InkImageProvider` backed by `LocalImageAssetStore` (`preloadForElements` on `Dispatchers.IO`, zero disk I/O during draw frames, cleared on `onTrimMemory`) plus `withExportImageProvider` for transient background PDF/PNG export bitmaps (`S7-09`) |
| `AppBoardThumbnailProvider` / `AppPageThumbnailProvider` | Read-only LRU-cached `BoardThumbnailProvider` and `PageThumbnailProvider` reading `core:ink`'s `findLatestDryPageThumbnail` / `findLatestDryPageThumbnailForPage`, downscaling cached dry-page PNGs to `<= 320 x 180` (`LocalImageNormalizer` math), invalidating on file path/mtime/size changes, and cleared on `onTrimMemory` (`HT1`, `S9-06`, `PG1`, `S15-04`) |
| `AppPreviewCacheManager` | Implements `PreviewCacheManager` strictly over `cacheDir/dry_pages/` and in-memory thumbnail LRUs (never touches Room, settings, `exports/`, or `filesDir/`) (`ST4`, `S16-04`) |
| `AppBoardPdfExporter` / `AppBoardImageExporter` / `AppBoardBackupExporter` / `AppBoardBackupImporter` / `AppPdfPageImporter` | Offline PDF, single-page PNG, `.chalkmate` backup, and `PdfRenderer` PDF page import adapters (`cacheDir/exports/` with SHA-256 filenames, stale pruning, local image asset rendering via `withExportImageProvider`, least-privilege `FileProvider` `ACTION_SEND` intents, transient SAF `content://` stream imports, and white-background `<= 1600 x 900` PDF page rasterization capped at 20 pages) (`PDF1`–`PDF3`, `PNG1`, `BK1`, `BK2`, `PI1`, `S1`, `S6-10`, `S7-09`, `S8-10`, `S10-06`) |
| `MainActivity` | Launches `ChalkmateTheme` -> `ChalkmateNavHost` with edge-to-edge enabled, injects `IdGenerator`, `AppInkImageProvider`, `AppBoardThumbnailProvider`, and `DispatcherProvider`, clears image and thumbnail bitmap caches on `onTrimMemory`, and delegates `fullyDrawnReporter` below API 26 to `AttachedDrawExecutor` |
| `AttachedDrawExecutor` / `WindowDecorDrawHost` | Defers pre-attach `ViewTreeObserver.OnDrawListener` registration until `decorView.isAttachedToWindow` on API < 26 so `FullyDrawnReporter` fires reliably (`#54`) |
| `BoardInkPageSlot` / `PresentInkSurface` | Maps `BoardPageSlotState` (including elements, shapes, text-tap callbacks, lasso selection, resize-handle style tokens, placeholder colours, pen/highlighter width presets, and `AppInkImageProvider`) into `core:ink`'s `InkDrawingSurface` and `PresentPageSlotState` (including laser tokens, widths, placeholder colours, and `AppInkImageProvider`) into `InkPresentSurface` (`ADR 0007`, `S2-13`, `S3-10`, `S3-12`, `S6-10`, `S7-09`, `S8-10`) |
| `BenchmarkSeedProvider` / `BenchmarkBoardSeeder` / `BenchmarkManyBoardsSeeder` | `benchmark`-build-only exported `ContentProvider` (`com.advik.whiteboard.benchmark.seed`) supporting `seed` (1,000-stroke board, `S1-21`) and `seed_boards` (50 boards × 20 strokes with `startOnHome = true`, `S3-14`); guarded from leaking into `debug`, `release`, `nonMinifiedRelease`, and `benchmarkRelease` manifests by `CheckNoBenchmarkSeedProviderTask` (`R3`, `S3-03`) |
| `src/main/generated/baselineProfiles/` | Checked-in `baseline-prof.txt` and `startup-prof.txt` generated on `SM-M526B` (Android 13) by `:baselineprofile` (`S3-15`, PR #110) |
| `src/debug/` (`TestPdfFileProvider`, `network_security_config.xml`) | Debug-only non-exported `FileProvider` subclass (`${applicationId}.testpdfprovider`, `@xml/file_paths`) plus loopback-only cleartext network config (`localhost`, `127.0.0.1`, `10.0.2.2`) for local gateway testing without leaking into `release` or `benchmark` (`PI2`, `S13-09`, `S18-07`) |

## Allowed dependencies
Everything. See [docs/architecture.md](../docs/architecture.md#modules); anything else fails the build.

## How to test
- Unit tests (`AppModuleTest`, `AppStartViewModelTest`, `AttachedDrawExecutorTest`, `BoardInkSurfaceMappingTest`, `LocalImageNormalizerTest`, `AppBoardPdfExporterTest`): `./gradlew :app:testDebugUnitTest`
- Clean-install smoke, security, PNG export, image normalization, configuration & process-death tests (`MainActivitySmokeTest`, `AppManifestSecurityTest`, `AppBoardImageExporterTest`, `LocalImageNormalizerInstrumentedTest`, `MainActivityUiConfigurationTest`, `MainActivityProcessDeathTest`, isolated per test by `AndroidX Test Orchestrator` with `clearPackageData = true`): `./gradlew :app:connectedDebugAndroidTest`
- Release manifest permission allow-list check (`ADR 0015`): `./gradlew :app:checkReleaseAllowedPermissions`
- Regenerate Baseline and Startup Profiles on a connected Android 13+ device or emulator: `./gradlew :app:generateBaselineProfile`
- Seed fixtures in `benchmark` APK before launch:
  - 1,000-stroke board (`S1-21`): `./gradlew :app:installBenchmark && adb shell content call --uri content://com.advik.whiteboard.benchmark.seed --method seed`
  - 50 boards × 20 strokes (`S3-14`): `./gradlew :app:installBenchmark && adb shell content call --uri content://com.advik.whiteboard.benchmark.seed --method seed_boards`
- Fakes for `core:domain` interfaces live in `core:testing`.
