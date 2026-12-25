# Sprint 13 Review: Offline Classroom v0.5 (`v0.5.0`)

Date: `2026-12-25` · Spec: [offline-classroom-v5.md](../../specs/offline-classroom-v5.md) · Task plan: [README.md](README.md)

## Delivered PRs

All Sprint 13 implementation PRs are merged on `main` (`b944d02`):

- **Planning:** `#253` (`b493a54`) approved `offline-classroom-v5` spec and task plan (`S13-01`–`S13-10`).
- **Wave 1 (icons, ports & renderer):**
  - `S13-01` `#254` (`b7c64b7`): added `ChalkmateIcons.Equation` and token test in `core:designsystem`.
  - `S13-02` `#255` (`a4b2ab9`): added `EquationFormatter`, `AddEquationUseCase`, `UpdateEquationUseCase`, `Element.isEditableElement()` for `Element.Equation`, `HandwritingModelState.Checking`, `RecognizeStrokesToTextUseCase` `Exception` catch (rethrowing `CancellationException`), `PdfPageStreamSummary`, `PdfPageStreamImporter`, and streaming `ImportPdfPagesUseCase` (plus `FakePdfPageStreamImporter` in `core:testing` and exhaustive `Checking` branch in `feature:settings`).
  - `S13-03` `#256` (`4b469d7`): rendered `Element.Equation` in `core:ink`'s `NonStrokeElementRenderer` (shared `drawStaticTextBlock`, serif typeface, theme ink tokens) and interleaved `ZOrderRun` across Board/Present/PDF/PNG.
- **Wave 2 (data & SDK hardening):**
  - `S13-04` `#257` (`c3d7027`): switched `MlKitHandwritingModelManager.observeModelStates()` to `channelFlow` so `Checking` emits immediately without blocking on cold MDD init, added `ConcurrentHashMap` cache invalidated on download/delete, and added `MlKitRecognitionInstrumentedTest`.
  - `S13-05` `#258` (`d91ef3f`): replaced regex manifest validation with strict `kotlinx.serialization` `BackupManifest` (`v1` untagged / `v2` tagged with validated Home tags, `ignoreUnknownKeys = false`) and added `ZipBoardBackupInstrumentedTest`.
  - `S13-06` `#259` (`916cc12`): closed both PR `#226` low-severity A9 hardening notes by implementing `PdfPageStreamImporter` (1-page streaming) and case-insensitive rejection of `${context.packageName}.fileprovider` in `AppPdfPageImporter`.
- **Wave 3 (features):**
  - `S13-07` `#260` (`f536a52`): added delayed `300 ms` polite `"Checking language model…"` pill in `feature:board` and `Checking…` light/dark a11y + Roborazzi tests in `feature:board` and `feature:settings`.
  - `S13-08` `#261` (`b944d02`): added `Equation` toolbar action (`>= 48 × 48 dp`), `BoardEquationController`, `BoardEquationDialog` (live serif preview, `1..5000` LaTeX input + counter, quick-insert chips, size/colour pickers), and lasso `"Edit"` wiring for `Element.Equation`.
- **Wave 4 (QA, matrix & review):**
  - `S13-09` (this PR): added `OfflineV5E2eTest` (`EQ1`, `TB1`), fixed test-only `TestPdfFileProvider` placement (`app/src/debug/`) and `BoardE2eHarness.kt` `Stylus only` scroll/stale-node guards surfaced by adding the `Equation` toolbar button, and ran `SM-M526B`, `StartupBenchmark`, `Pixel_Tablet` (API 36), and `Api24_Tablet` (API 24).

## Dependency, contract & security audit

- **Dependencies:** **zero** new external dependencies (`core:data` enabled the existing `chalkmate.kotlin.serialization` convention plugin).
- **Contracts & schema:** **zero** `canvas-ops` contract bump (stays `1.6`; `Element.Equation` already existed); **zero** Room schema migrations.
- **Release permissions (`app/build/reports/manifest/release-allowed-permissions.txt`, `status: OK`):**
  exact 6 allow-listed permissions under [ADR 0015](../../adr/0015-mlkit-digital-ink-and-network-allowlist.md) & [ADR 0016](../../adr/0016-mlkit-workmanager-transitive-permissions.md):
  - `android.permission.INTERNET`
  - `android.permission.ACCESS_NETWORK_STATE`
  - `android.permission.WAKE_LOCK`
  - `android.permission.RECEIVE_BOOT_COMPLETED`
  - `android.permission.FOREGROUND_SERVICE`
  - `com.advik.whiteboard.DYNAMIC_RECEIVER_NOT_EXPORTED_PERMISSION`
  - `disallowed: none`.
- **PR `#226` A9 hardening findings:** both low-severity items (`selfAuthority` rejection and 1-page streaming PDF import) are **closed** by `#259` and verified on device/emulator via `AppPdfPageImporterInstrumentedTest` **4/4**.
- **Debug-only test provider isolation:** `TestPdfFileProvider` (`exported="false"`, `@xml/file_paths`) lives in `app/src/debug/` (matching `app/src/benchmark/`); confirmed `testpdfprovider` count in `app/build/intermediates/merged_manifest/release/processReleaseMainManifest/AndroidManifest.xml` is **`0`**.

## Test & harness fixes surfaced during `S13-09`

1. **`app/src/debug/AndroidManifest.xml` & `app/src/debug/kotlin/com/chalkmate/app/TestPdfFileProvider.kt`:** moved `TestPdfFileProvider` out of `app/src/androidTest/` (where `@xml/file_paths` was missing in the test APK and `com.advik.whiteboard.test` package ownership caused `SecurityException` on `grantUriPermission` / `ENOENT` on `testContext.cacheDir` from target UID) into `app/src/debug/` with `exported="false"`. Release and benchmark manifests remain completely untouched.
2. **`e2e/src/main/kotlin/com/chalkmate/e2e/BoardE2eHarness.kt`:** adding the `Equation` button pushed `Stylus only` further right on compact phones (`SM-M526B`), causing `findStylusOnlyToggle()` to throw `StaleObjectException` and `assertStylusOnly()` after `forceStopAndRelaunch()` to miss the off-screen toggle. Switched `findStylusOnlyToggle()` to reuse `scrollAnyContainerFor`, guarded `scrollAnyContainerFor`/`scrollContainerFor` against `StaleObjectException`, and scrolled the toggle into view in `assertStylusOnly()`.
3. **`e2e/src/main/kotlin/com/chalkmate/e2e/OfflineV5E2eTest.kt`:** added `clickSaveButton()` (matching `TeachingElementsE2eTest.kt`) so the dialog `"Save"` button is reached cleanly when the API 24 soft keyboard covers the bottom button row.

## Device & emulator regression matrix

Ran suites sequentially per device/emulator (zero emulators left running; `adb devices -l` shows only USB `SM-M526B`).

| Target | API | `:core:ink` | `:core:data` | `:core:recognition` | `:app` | `:e2e` | Notes |
| --- | ---: | ---: | ---: | ---: | ---: | ---: | --- |
| `SM-M526B` (USB `RFCR91BNLAF`) | 33 | **47/47** | **16/16** | **1/1** | **16/16** | **43/43** | Initial `:e2e` run **40/43** (`OfflineV5E2eTest` **2/2**); after `BoardE2eHarness.kt` fixes, `ZoomE2eTest` **3/3** and `BoardSprint2E2eTest` **4/4** passed. `ZipBoardBackupInstrumentedTest` **1/1**, `MlKitRecognitionInstrumentedTest` **1/1**, `AppPdfPageImporterInstrumentedTest` **4/4**. |
| `Pixel_Tablet` (AVD) | 36 | **47/47** | **16/16** | **1/1** | **16/16** | **43/43** | 100% green on first run. |
| `Api24_Tablet` (AVD) | 24 | **46/46** | **16/16** | **1/1** | **16/16** | **41/43** (2 known `am kill` skips) | `ClassroomEssentialsE2eTest#sharePdfOpensSystemShareSheet` passed on clean retest (transient flake). `OfflineV5E2eTest` **2/2** passed after adding `clickSaveButton()`. `ProcessDeathE2eTest` and `ZoomE2eTest` skip as expected on API 24. |

Note: `SM-M526B` auto-locked (`isKeyguardShowing=true`) after completing its green matrix and `StartupBenchmark`; the later `OfflineV5E2eTest.kt` `clickSaveButton()` fallback (only entered when `"Save"` is initially null) was verified on `Api24_Tablet` (`2/2 PASS`).

## `StartupBenchmark` (`SM-M526B`, Android 13 / API 33, USB `RFCR91BNLAF`)

Battery/temp: `100%` / `36.6 °C` start, `100%` / `37.1 °C` end. Profile runs use `CompilationMode.Partial(BaselineProfileMode.Require)` with 10 iterations each (**9/9 PASS**, `Invalid component registrar`: **`0`**).

| Benchmark | Sprint 12 TTFD | Sprint 13 TTID (min–max) | Sprint 13 TTFD (min–max) | Delta vs Sprint 12 | Target | Status |
| --- | ---: | ---: | ---: | ---: | --- | --- |
| `coldStartupEmptyBoardProfile` | `516.2 ms` | `254.1 ms` (`245.4–259.1`) | **`490.5 ms`** (`468.9–525.5`) | `-25.7 ms` | `< 1,000 ms` | **PASS** |
| `coldStartupHomeFiftyBoardsProfile` | `391.6 ms` | `250.6 ms` (`238.7–272.2`) | **`374.4 ms`** (`361.0–397.1`) | `-17.2 ms` | `< 1,000 ms` | **PASS** |
| `coldStartupSeededBoardProfile` (cached PNG) | `539.4 ms` | `249.7 ms` (`234.0–266.1`) | **`493.7 ms`** (`477.5–1,204.3`) | `-45.7 ms` | `< 1,000 ms` | **PASS** |
| `coldStartupSeededBoardNoPageCacheProfile` | `1,098.7 ms` | `254.4 ms` (`242.6–278.8`) | **`1,086.4 ms`** (`1,056.4–1,140.5`) | `-12.3 ms` | `~1.1 s` accepted (`F1`) | **PASS** |
| `coldStartupSeededBoardTimeToInteractive` | `1,103.0 ms` | `260.1 ms` (`247.8–320.8`) | **`1,106.9 ms`** (`1,069.9–1,240.1`) | `+3.9 ms` | `~1.1 s` | **PASS** |

Uncompiled (`CompilationMode.None`) reference medians: `coldStartupEmptyBoardNone` `538.9 ms`, `coldStartupHomeFiftyBoardsNone` `448.1 ms`, `coldStartupSeededBoardNone` `557.2 ms`, `coldStartupSeededBoardNoPageCacheNone` `1,188.5 ms`.

## Remaining items

- **`S13-10`:** commit `docs/tasks/sprint-13/S13-10-results.md` (`PENDING MANUAL`, carrying over `S4-18`–`S12-09` plus `EQ1`, `TB1`, and `HR3` manual checks), bump `app/build.gradle.kts` to `versionCode = 4`, `versionName = "0.5.0"`, and publish signed GitHub Release `v0.5.0`.
- **`S12-09` manual checklist & `#63` hardware checks:** remain separate and open.
