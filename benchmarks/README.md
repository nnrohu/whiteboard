# benchmarks

**Owner:** A7 QA · **Layer:** Test (`com.android.test`)

## Purpose
Jetpack Macrobenchmark tests (`S1-21`, `F1`, stretch `F2`) targeting `:app`'s `benchmark` build type (`com.advik.whiteboard`) from a separate process (`self-instrumenting = true`).

## Suites and harness
All types are `internal` (no public API):
- `DrawingBenchmark`: `drawPenStrokes` and `drawHighlighterStrokes` (`FrameTimingMetric`, `CompilationMode.DEFAULT`, 5 iterations, 4 strokes per iteration).
- `ZoomPanBenchmark` (`FrameTimingMetric`, `CompilationMode.Partial(BaselineProfileMode.Require)`, 5 iterations; `S4-15`, `P1`): pinches in, pans, and partially pinches out on the 1,000-stroke board.
- `StartupBenchmark` (`StartupTimingMetric`, `StartupMode.COLD`, 10 iterations via `STARTUP_BENCHMARK_ITERATIONS`; `S2-16`, `S3-15`, `F1`–`F4`, `F8`):
  - Runs 4 startup cases in both `CompilationMode.Partial(BaselineProfileMode.Require)` (fails if the checked-in Baseline Profile is missing from the APK) and `CompilationMode.None()`:
    - `coldStartupEmptyBoardProfile` / `coldStartupEmptyBoardNone`: empty one-page board.
    - `coldStartupSeededBoardProfile` / `coldStartupSeededBoardNone`: 1,000-stroke board, seeded once (iter 0 creates the dry-page PNG; iters 1–9 reopen from cache).
    - `coldStartupSeededBoardNoPageCacheProfile` / `coldStartupSeededBoardNoPageCacheNone`: same 1,000-stroke board with app data cleared before every iteration.
    - `coldStartupHomeFiftyBoardsProfile` / `coldStartupHomeFiftyBoardsNone`: 50 boards × 20 strokes (`seed_boards`, `S3-14`) opening directly to Home.
  - `coldStartupSeededBoardTimeToInteractive`: reports `TTI_MEDIAN_MS` (time from cold launch until the seeded board accepts a stroke, `F8`).
  - Each measure block waits for the platform's `Fully drawn` log line (`awaitFullyDrawn`, one blocking `logcat -e ... -m 1` under `timeout`) and only then checks the active screen (`Page 1 of 1, <n> items` or Home `Boards`). Without that wait the trace ends before `reportFullyDrawn()` and no `timeToFullDisplayMs` is recorded (#85).
  - `prepareScreenForStartup` wakes the screen, dismisses a non-secure keyguard and clears the log before each launch.
- `BoardBenchmarkHarness` / `HomeBenchmarkHarness`: clears app state (`resetToCleanBoard(skipProfileInstall)` — skips `WRITE_SKIP_FILE` when running profile-required benchmarks), swipes page strokes, and calls `:app`'s `BenchmarkSeedProvider` (`seed` for 1,000 strokes / 1,001 ops, `seed_boards` for 50 boards × 20 strokes / 1,100 ops).

## Allowed dependencies
`core:testing` and test runner / Macrobenchmark / UI Automator / JUnit4 libraries (`targetProjectPath = ":app"` supplies only the target APK; the `debug` variant is disabled). See [docs/architecture.md](../docs/architecture.md#modules).

## How to run
- Build APK: `./gradlew :benchmarks:assemble`
- Run on a physical device (required for valid performance numbers): `./gradlew :benchmarks:connectedCheck` (or `:benchmarks:connectedBenchmarkAndroidTest`)
- Local emulator smoke check only (`API 29+` with `tracefs`, not for performance numbers):
  `./gradlew :benchmarks:connectedBenchmarkAndroidTest -Pandroid.testInstrumentationRunnerArguments.androidx.benchmark.suppressErrors=EMULATOR`
  *(API 24 emulator images without `tracefs` fail with `DEVICE-TRACING-MISCONFIGURED`.)*
- Keep the screen awake and unlocked (no PIN) during a physical-device run. On the Pixel_10 emulator, the preinstalled Pixel Watch companion crashes and its dialog covers the app; disable it first with `adb shell pm disable-user --user 0 com.google.android.apps.wear.companion`. A page-check failure says which package was in front, so a covered screen shows up as `foreground package: android`.
