# Sprint 14 Review: Offline Classroom v0.6 (`v0.6.0`)

Date: `2026-12-25` · Spec: [offline-classroom-v6.md](../../specs/offline-classroom-v6.md) · Task plan: [README.md](README.md)

## Delivered PRs

All Sprint 14 implementation and docs PRs are merged on `main` (`edc2f95`):

- **Planning:** `#264` (`2d55a20`) approved `offline-classroom-v6` spec and task plan (`S14-01`–`S14-09`).
- **Wave 1 (icons, domain & security docs):**
  - `S14-01` `#265` (`61de259`): added `ChalkmateIcons.Insert`, `RotateLeft`, `RotateRight`, and `RotateReset` in `core/designsystem`'s `ChalkmateClassroomIcons.kt`.
  - `S14-02` `#266` (`81af733`): added pure-Kotlin `ElementRotation` helpers + `LassoHitTest` inverse-rotation support, `PdfExportScope`, `PdfExportOptions`, `BoardPdfOptionsExporter`, `ExportBoardPdfWithOptionsUseCase`, `RotateSelectionUseCase` (atomic `remove_element` + `add_element` group for first rotation from `null`, single `update_element` thereafter, zero contract bump), and `FakeBoardPdfOptionsExporter` in `core:testing`.
  - `S14-03` `#267` (`f5b1675`): authored `docs/security/threat-model.md` covering shipped `v0.5.0`/`v0.6.0` MASVS and DPDP posture (`T1`–`T9`).
- **Wave 2 (renderer & app wiring):**
  - `S14-04` `#268` (`5dfabf6`): rendered `Element.rotation` identically across dry strokes, non-stroke elements, highlighter `saveLayer`, dry-page cache fingerprint, and `InkPdfExporter` (`PdfPageLayoutOptions` with safe-margin title header and `Page X of Y` footer).
  - `S14-05` `#269` (`ff608da`): bound `AppBoardPdfExporter` as both `BoardPdfExporter` and `BoardPdfOptionsExporter` in `app/AppModule` with pure `PdfExportOptionsSupport` helpers.
- **Wave 3 (features):**
  - `S14-06` `#270` (`adf7965`): added Notes PDF scope chips (`All pages` / `Current page`) and `Board title header` / `Page numbers` switches (`>= 48 dp` targets) in `feature:share`.
  - `S14-07` `#271` (`edc2f95`): added `compactInsertMenu` (`maxWidth < 600.dp`) `"Insert"` dropdown menu (`TB2`) and `LassoSelectionBar` `-15°`/`+15°`/`90°`/`Reset` rotation controls with polite angle announcements (`RT1`) in `feature:board`.
- **Wave 4 (QA, matrix & review):**
  - `S14-08` (this PR): added `OfflineV6E2eTest` (`TB2`, `RT1`, `PDF4`) and adaptive `BoardInsertMenuE2eHelpers`, fixed `ElementRotationMatrixInstrumentedTest` A4 printable-area assertion and `ClassroomEssentialsE2eHelpers` Compose `horizontalScroll` swipe fallback on `SM-M526B`, and ran the full physical + emulator matrix plus `StartupBenchmark`.

## Dependency, contract & security audit

- **Dependencies:** **zero** new external dependencies.
- **Contracts & schema:** **zero** `canvas-ops` contract bump (stays `1.6`); **zero** Room schema migrations.
- **Release permissions (`app/build/reports/manifest/release-allowed-permissions.txt`, `status: OK`):**
  exact 6 allow-listed permissions under [ADR 0015](../../adr/0015-mlkit-digital-ink-and-network-allowlist.md) & [ADR 0016](../../adr/0016-mlkit-workmanager-transitive-permissions.md):
  - `android.permission.INTERNET`
  - `android.permission.ACCESS_NETWORK_STATE`
  - `android.permission.WAKE_LOCK`
  - `android.permission.RECEIVE_BOOT_COMPLETED`
  - `android.permission.FOREGROUND_SERVICE`
  - `com.advik.whiteboard.DYNAMIC_RECEIVER_NOT_EXPORTED_PERMISSION`
  - `disallowed: none`.
- **Debug-only test provider isolation:** `testpdfprovider` count in `app/build/intermediates/merged_manifest/release/processReleaseMainManifest/AndroidManifest.xml` is **`0`**.
- **Security baseline:** `docs/security/threat-model.md` (`SEC1`) merged on `main` (`f5b1675`).

## Test & harness fixes surfaced during `S14-08`

1. **`core/ink/.../ElementRotationMatrixInstrumentedTest.kt`:** A4 landscape (`842 × 595 pt`, `24 pt` margin) already leaves ~`50 pt` vertical padding above and below a width-constrained `16:9` board (`drawHeight = 446.6 pt`), so reserving header/footer margins shifts the page slightly rather than reducing `height()`. Updated the assertion to verify the true non-clipping invariants (`top >= MARGIN_PT + 20 pt`, `bottom <= A4_HEIGHT - MARGIN_PT - 18 pt`, exact `16:9` aspect ratio).
2. **`e2e/.../BoardInsertMenuE2eHelpers.kt` & existing E2E suites:** added adaptive `clickInsertAction` and `selectTextToolAdaptive` helpers so `OfflineV5E2eTest`, `TeachingElementsE2eTest`, and `PowerToolsE2eTest` seamlessly use the compact `"Insert"` menu on phones (`< 600 dp`) and flat inline icons on tablets.
3. **`e2e/.../ClassroomEssentialsE2eHelpers.kt`:** on `SM-M526B`, `UiObject2.scroll(Direction.RIGHT, 0.8f)` returned `false` on attempt `#0` across Compose `horizontalScroll` bars (stopping before scrolling single-item `LassoSelectionBar` past the new 4 rotation buttons to reach `Delete selection`). Added a bounded `device.swipe` fallback when `container.scroll` returns `false` and guarded `visibleBounds` against `StaleObjectException`. Verified `2/2 PASS` on `PresentAndEditingE2eTest#lassoSelectDuplicateDeleteUndoRedoAndForceStop` and `TeachingElementsE2eTest#textCreateEditPersistAndLassoMoveDuplicateDelete`.

## Device & emulator regression matrix

Ran suites sequentially per device/emulator (zero emulators left running; `adb devices -l` shows only USB `SM-M526B`).

| Target | API | `:core:ink` | `:core:data` | `:core:recognition` | `:app` | `:e2e` | Notes |
| --- | ---: | ---: | ---: | ---: | ---: | ---: | --- |
| `SM-M526B` (USB `RFCR91BNLAF`) | 33 | **48/48** | **16/16** | **1/1** | **16/16** | **46/46** | Initial `:e2e` **44/46** (all `OfflineV6E2eTest` **3/3** and `OfflineV5E2eTest` **2/2** green); after `ClassroomEssentialsE2eHelpers` swipe fallback, both Lasso `Delete selection` retests passed **2/2**. |
| `Pixel_Tablet` (AVD) | 36 | **PASS** | **PASS** | **PASS** | **PASS** | **PASS** | All 5 suites succeeded on first run (XML directory subsequently overwritten by `Api24_Tablet`). |
| `Api24_Tablet` (AVD) | 24 | **48/48** | **16/16** | **1/1** | **16/16** | **44/46** (2 known `am kill` skips) | 100% green on first run; `ProcessDeathE2eTest` and `ZoomE2eTest` skip as expected on API 24. |

## `StartupBenchmark` (`SM-M526B`, Android 13 / API 33, USB `RFCR91BNLAF`)

Battery/temp: `100%` / `35.5 °C` start, `100%` / `36.8 °C` end. Quiet host (zero emulators running). Profile runs use `CompilationMode.Partial(BaselineProfileMode.Require)` with 10 iterations each (**9/9 PASS**, `Invalid component registrar`: **`0`**).

| Benchmark | Sprint 13 TTFD | Sprint 14 TTID (min–max) | Sprint 14 TTFD (min–max) | Delta vs Sprint 13 | Target | Status |
| --- | ---: | ---: | ---: | ---: | --- | --- |
| `coldStartupEmptyBoardProfile` | `490.5 ms` | `309.2 ms` (`298.4–326.1`) | **`571.6 ms`** (`554.6–594.8`) | `+81.1 ms` | `< 1,000 ms` | **PASS** |
| `coldStartupHomeFiftyBoardsProfile` | `374.4 ms` | `305.8 ms` (`295.4–332.8`) | **`434.1 ms`** (`428.8–471.6`) | `+59.7 ms` | `< 1,000 ms` | **PASS** |
| `coldStartupSeededBoardProfile` (cached PNG) | `493.7 ms` | `304.0 ms` (`283.2–327.0`) | **`572.4 ms`** (`557.6–1,178.9`) | `+78.7 ms` | `< 1,000 ms` | **PASS** |
| `coldStartupSeededBoardNoPageCacheProfile` | `1,086.4 ms` | `307.4 ms` (`288.5–328.0`) | **`1,159.2 ms`** (`1,131.1–1,205.7`) | `+72.8 ms` | `~1.1–1.2 s` accepted (`F1`) | **PASS** |
| `coldStartupSeededBoardTimeToInteractive` | `1,106.9 ms` | `314.4 ms` (`296.2–327.3`) | **`1,167.0 ms`** (`1,123.7–1,323.1`) | `+60.1 ms` | `~1.1–1.2 s` | **PASS** |

Note: all 5 benchmarks shifted uniformly by ~`+50–60 ms` starting at `TTID` (`~250–260 ms` → `~304–314 ms`) on the warm post-E2E device, while post-TTID render time (`TTFD - TTID`) stayed consistent (`HomeFiftyBoards` `124 ms` → `128 ms`, `SeededBoard` `244 ms` → `268 ms`).

Uncompiled (`CompilationMode.None`) reference medians: `coldStartupEmptyBoardNone` `557.1 ms`, `coldStartupHomeFiftyBoardsNone` `437.9 ms`, `coldStartupSeededBoardNone` `647.1 ms`, `coldStartupSeededBoardNoPageCacheNone` `1,266.5 ms`.

## Remaining items

- **`S14-09`:** commit `docs/tasks/sprint-14/S14-09-results.md` (`PENDING MANUAL`, carrying over `S4-18`–`S13-10` plus `TB2`, `RT1`, and `PDF4` walkthroughs), bump `app/build.gradle.kts` to `versionCode = 5`, `versionName = "0.6.0"`, and publish signed GitHub Release `v0.6.0`.
- **`S12-09`/`S13-10` manual checklists & `#63` hardware checks:** remain separate and open.
