# Sprint 11 Review: Offline Classroom v0.3 (Ink-to-Shape snap, Present tools, Home tags)

Date: `2026-12-24` · Spec: [offline-classroom-v3.md](../../specs/offline-classroom-v3.md) · Task plan: [README.md](README.md)

## Delivered PRs

All planning and implementation PRs are merged on `main` (`567e5da`):

- **Planning:** `#232` (`937e584`) spec and task plan (`S11-01`–`S11-09`).
- **Wave 1 (ports & tokens):**
  - `S11-01` `#233` (`606de4e`): `ChalkmateIcons.ShapeSnap`, `PresentTools`, `Spotlight`, `Curtain`, `QuickMarkup`, and `Tag`.
  - `S11-02` `#234` (`6679330`): `RecognizedShape`, `InkShapeRecognizer`, `DefaultInkShapeRecognizer`, `SnapSelectionToShapeUseCase` (atomic ADR 0008 group), `SessionSettings.boardTags`, `SetBoardTagsUseCase`, `CopyBoardTagsUseCase`, and `FilterBoardsByTag` (pure Kotlin).
- **Wave 2 (data, testing & ink):**
  - `S11-03` `#235` (`150e4d8`): `board_tags_v1` persistence in `DataStoreSessionSettingsRepository`, `RoomBoardDeleter` pruning, `FakeInkShapeRecognizer`, `ClassroomV3Fixtures`, and `SettingsDataStoreInstrumentedTest.boardTagsRoundTripAndPruneOnWithoutBoard`.
  - `S11-04` `#236` (`34ff0b6`): even-odd `Path` Spotlight cutout (`180` page-unit radius, zero `saveLayer`), draggable top-down Screen Curtain, and ephemeral Quick Markup ink in `InkPresentSurface`.
- **Wave 3 (features):**
  - `S11-05` `#237` (`994c392`): `"Snap to shape"` action inside `LassoSelectionBar` with polite `"Snapped to <shape>"` / `"Couldn't recognize a shape"` announcements, unit/a11y/Roborazzi tests.
  - `S11-06` `#238` (`cb13dcd`): `"Focus tools"` button + `FlowRow` panel in `feature:present` (`Spotlight`, `Curtain`, `Quick markup`, `Clear markup`, `Hide`), compact 2-row HUD below `390 dp`, and `PresentInkSurface` wiring (zero `OpLogWriter`).
  - `S11-07` `#239` (`567e5da`): `HomeTagFilterStrip` (`All` + sorted distinct tags), `HomeBoardTagChips` (max `2` + `+n` overflow), `"Manage tags"` overflow + TalkBack custom action, `ManageTagsDialog`, tag copy on duplicate, unit/a11y/Roborazzi tests.
- **Wave 4 (QA & docs):**
  - `S11-08` (this PR): `ClassroomV3E2eTest`, `InkPresentSurfaceTest` ID regex fix (`p_focus1`, `p_markup1`, `p_markup2`), `BoardE2eHarness` `pressHome()` fix before `launchMainActivity()`, `SM-M526B` + `StartupBenchmark`, `Pixel_Tablet` / `Api24_Tablet` matrix, and this review.

## Dependency, contract & security note

- **Zero new dependencies**, **zero `canvas-ops` contract bump** (stays `1.6`), and **zero Room migrations**.
- **Release merged manifest permissions (`app/build/intermediates/merged_manifest/release/processReleaseMainManifest/AndroidManifest.xml`):** only `com.advik.whiteboard.DYNAMIC_RECEIVER_NOT_EXPORTED_PERMISSION`. Zero `INTERNET`, `READ_EXTERNAL_STORAGE`, or `READ_MEDIA_IMAGES` permissions (`:app:checkReleaseNoInternetPermission` PASS and `AppManifestSecurityTest` PASS on `SM-M526B`, `Pixel_Tablet`, and `Api24_Tablet`).
- `app/src/main/res/xml/file_paths.xml` remains strictly scoped to `<cache-path name="exports" path="exports/" />`.

## `S11-08`: Device verification (`SM-M526B`, Android 13 / API 33)

- `:core:ink:connectedDebugAndroidTest`: **47/47 PASS** (including `spotlightAndCurtainRenderAndDragCleanly` and `quickMarkupDrawsAndClearsByTokenAndPageChange`).
- `:core:data:connectedDebugAndroidTest`: **14/14 PASS** (including `boardTagsRoundTripAndPruneOnWithoutBoard`).
- `:app:connectedDebugAndroidTest`: **16/16 PASS** (including `AppManifestSecurityTest` and `AppPdfPageImporterInstrumentedTest`).
- `:e2e:connectedDebugAndroidTest`: **39/39 PASS** across the initial full run (**36/36** prior tests + `lassoSnapToShapeSnapsLineSupportsUndoAndPersists`) and targeted `ClassroomV3E2eTest` re-run (**3/3 PASS** after `dragAcrossSlide`, `clickV3Text`, and `waitForExactBoardCount` fixes). Adding `pressHome()` + `waitForIdle()` in `BoardE2eHarness.launchCleanBoard()` eliminated the recurring post-sharesheet `"App not visible"` flake.

### Fixes surfaced during device/emulator verification

1. `core/ink/src/androidTest/kotlin/com/chalkmate/core/ink/api/InkPresentSurfaceTest.kt`: replaced invalid `p_focus_1` / `p_markup_1` / `p_markup_2` with `p_focus1` / `p_markup1` / `p_markup2` to match `PageId` regex `^p_[A-Za-z0-9]{1,40}$`.
2. `e2e/src/main/kotlin/com/chalkmate/e2e/BoardE2eHarness.kt`: added `scope.device.pressHome()` + `scope.device.waitForIdle()` in `launchCleanBoard()` before `launchMainActivity()` to dismiss lingering sharesheet windows cleanly.
3. `e2e/src/main/kotlin/com/chalkmate/e2e/ClassroomV3E2eTest.kt`: switched `dragAcrossScreen` to `dragAcrossSlide` relative to `"Slide "` bounds (avoiding tapping `surround` above the centered `16:9` portrait slide), retried `clickV3Text` once on `StaleObjectException`, and polled `waitForExactBoardCount` after clicking the tag filter chip.

### `StartupBenchmark` (`SM-M526B`, Android 13 / API 33)

Device state: unlocked on launcher, `55%` / `34.0 °C` start, `52%` / `35.3 °C` end. Profile runs use `CompilationMode.Partial(BaselineProfileMode.Require)` with 10 iterations each (**9/9 PASS**).

| Benchmark | Sprint 10 TTFD | Sprint 11 TTID | Sprint 11 TTFD (min–max) | Delta vs Sprint 10 | Target | Status |
| --- | ---: | ---: | ---: | ---: | --- | --- |
| `coldStartupEmptyBoardProfile` | `490.68 ms` | `241.1 ms` | **`481.9 ms`** (`464.6–525.4`) | `-8.8 ms` | `< 1,000 ms` | **PASS** |
| `coldStartupHomeFiftyBoardsProfile` | `359.95 ms` | `241.3 ms` | **`360.8 ms`** (`348.8–382.8`) | `+0.9 ms` | `< 1,000 ms` | **PASS** |
| `coldStartupSeededBoardProfile` (cached PNG) | `506.63 ms` | `233.3 ms` | **`468.7 ms`** (`459.3–991.1`) | `-37.9 ms` | `< 1,000 ms` | **PASS** |
| `coldStartupSeededBoardNoPageCacheProfile` | `1,085.60 ms` | `240.9 ms` | **`1,075.0 ms`** (`1,058.4–1,177.0`) | `-10.6 ms` | `~1.1 s` accepted (`F1`) | **PASS** |
| `coldStartupSeededBoardTimeToInteractive` | `1,083.90 ms` | `242.5 ms` | **`1,103.7 ms`** (`1,050.6–1,227.1`) | `+19.8 ms` | `~1.1 s` | **PASS** |

Uncompiled (`CompilationMode.None`) reference medians: `coldStartupEmptyBoardNone` `473.3 ms`, `coldStartupHomeFiftyBoardsNone` `366.9 ms`, `coldStartupSeededBoardNone` `551.9 ms`, `coldStartupSeededBoardNoPageCacheNone` `1,147.5 ms`.

## `S11-08`: Emulator regression matrix

Ran sequentially one emulator at a time on `emulator-5554` with automatic `adb -s emulator-5554 emu kill` cleanup (zero emulators left running; `adb devices -l` shows only `SM-M526B`).

| Emulator | API | `:core:ink` | `:core:data` | `:app` | `:e2e` | Notes |
| --- | ---: | ---: | ---: | ---: | ---: | --- |
| `Pixel_Tablet` | 36 | **47/47** | **14/14** | **16/16** | **39/39** | 100% green (`ClassroomV3E2eTest` **3/3**) |
| `Api24_Tablet` | 24 | **46/46** | **14/14** | **16/16** | **37/39** (2 known `am kill` skips) | 100% green on first run (`ProcessDeathE2eTest` and `ZoomE2eTest` skip as expected on API 24) |

## Remaining items

- **`S11-09` (`S4-18`–`S10-09` carry-overs + Sprint 11 flows):** manual TalkBack walkthroughs tracked in `docs/tasks/sprint-11/S11-09-results.md` — **PENDING MANUAL**.
- **Post-merge A9 review:** `#226` (`AppPdfPageImporter` SAF URI validation & `PdfRenderer` parsing).
- **`#63`:** physical active-stylus tablet check (`D1`), optional projector check (`C2`), and reference device selection — waiting on hardware and PO decision.
