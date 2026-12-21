# app

**Owner:** A0 Architect · **Layer:** Wiring

## Purpose
Application class (Hilt graph root), single activity, app-level DI bindings (`DispatcherProvider`, `IdGenerator`), board-to-Ink slot wiring (`ADR 0007`), and the benchmark-only pre-launch fixture seeding hook (`S1-19`).

## Public API
None: nothing depends on `app`.

| Type | What it does |
| --- | --- |
| `ChalkmateApplication` | Hilt `@HiltAndroidApp` root attaching the app component graph |
| `AppModule` | Provides `@Singleton DispatcherProvider` and `@Singleton IdGenerator` (`UlidGenerator` + `SecureRandom`), overriding module-local `@BindsOptionalOf` fallbacks |
| `MainActivity` | Launches directly into `ChalkmateTheme` -> `BoardRoute` with edge-to-edge enabled, injects `IdGenerator`, and delegates `fullyDrawnReporter` below API 26 to `AttachedDrawExecutor` |
| `AttachedDrawExecutor` / `WindowDecorDrawHost` | Defers pre-attach `ViewTreeObserver.OnDrawListener` registration until `decorView.isAttachedToWindow` on API < 26 so `FullyDrawnReporter` fires reliably (`#54`) |
| `BoardInkPageSlot` | Maps `BoardPageSlotState` (`DrawingTool`, theme palette, `stylusOnly`, `onFingerIgnored`, `onDryPageDrawn`) into `core:ink`'s `InkDrawingSurface` (`ADR 0007`, `S2-13`) |
| `BenchmarkSeedProvider` / `BenchmarkBoardSeeder` | `benchmark`-build-only exported `ContentProvider` (`com.advik.whiteboard.benchmark.seed`) that idempotently seeds `benchmark-1000-strokes.json` into the Room op log and points `SessionSettingsRepository` at its board/page before cold launch (`S1-21`); guarded from leaking into other variants by `checkDebugNoBenchmarkSeedProvider` and `checkReleaseNoBenchmarkSeedProvider` (`R3`, `S2-13`) |

## Allowed dependencies
Everything. See [docs/architecture.md](../docs/architecture.md#modules); anything else fails the build.

## How to test
- Unit tests (`AppModuleTest`, `AttachedDrawExecutorTest`, `BoardInkSurfaceMappingTest`): `./gradlew :app:testDebugUnitTest`
- Clean-install smoke & configuration tests (`MainActivitySmokeTest`, `MainActivityUiConfigurationTest` for `S1-19`/`S1-20` `S3`, isolated per test by `AndroidX Test Orchestrator` with `clearPackageData = true`): `./gradlew :app:connectedDebugAndroidTest`
- Release manifest offline check: `./gradlew :app:checkReleaseNoInternetPermission`
- Seed 1,000-stroke fixture in `benchmark` APK before launch (`S1-21`):
  `./gradlew :app:installBenchmark && adb shell content call --uri content://com.advik.whiteboard.benchmark.seed --method seed`
- Fakes for `core:domain` interfaces live in `core:testing`.
