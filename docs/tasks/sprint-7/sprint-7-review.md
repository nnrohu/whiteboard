# Sprint 7 Review: Teaching Elements and Page Ordering

Date: `2026-12-24` · Spec: [teaching-elements-and-page-order.md](../../specs/teaching-elements-and-page-order.md) · ADR: [0013-reorder-pages-and-canvas-ops-1-5.md](../../adr/0013-reorder-pages-and-canvas-ops-1-5.md)

## Delivered PRs

All planning and Waves 1–3 implementation PRs are merged on `main` (`2b1fe3f`):

- **Planning:** `#183` (`425aaf6`) spec and task plan (`S7-01`–`S7-12`).
- **Wave 1 (contracts, designsystem):**
  - `S7-01` `#184` (`6a46b16`): `reorder_pages` op (`canvas-ops` `1.5`) and ADR 0013.
  - `S7-02` `#185` (`202eda9`): element, reorder icons, and resize-handle tokens.
- **Wave 2 (model, domain, data, testing, ink):**
  - `S7-03` `#186` (`13f0eff`): `CanvasOp.ReorderPages` (`1.5`), mixed `LassoHitTest.selectElements`, and `ElementTransform` resize math.
  - `S7-04` `#187` (`85b6e54`): shape/text/image/resize/reorder use cases and `LocalImageAssetStore`.
  - `S7-05` `#188` (`2b73716`): app-private `FileLocalImageAssetStore` (`filesDir/assets/<assetId>.png`, atomic writes, strict `AssetId` validation) and undo-safe board-delete cleanup.
  - `S7-06` `#189` (`f49bd1d`): `FakeLocalImageAssetStore` and `TeachingElementsFixtures`.
  - `S7-07` Part 1 `#190` (`e6df586`): shape, text (incl. Devanagari/UTF-8), and image renderers across Board, Present, PDF, and PNG.
  - `S7-07` Part 2 `#191` (`f926206`): shape drag preview, mixed lasso, and 4-corner resize handles.
- **Wave 3 (UI & app wiring):**
  - `S7-08` `#192` (`9c7bac5`): Shapes picker with `Filled` toggle, Text create/edit dialog, Image insert trigger + required `alt` dialog, Selection bar `Edit` action + `"%d item(s) selected"`, `"Pages"` sheet `Move up`/`Move down` buttons, and board-level `reorder_pages` undo/redo fix in `planHistoryPageTransition`.
  - `S7-09` `#193` (`2b1fe3f`): `PickVisualMedia` (`ImageOnly`, zero storage/network permissions), `LocalImageNormalizer` (`androidx.exifinterface:exifinterface:1.4.2`, `<= 1600 × 900` metadata-free PNG), draw-safe LRU `AppInkImageProvider`, `withExportImageProvider` for PDF/PNG, and extended `AppManifestSecurityTest`.
- **Wave 4 (`S7-10`, `S7-11`, `S7-12`, this PR):** `TeachingElementsE2eTest`, `PresentAndEditingE2eTest` (`"1 item selected"`), scroll fixes in `BoardE2eHarness.kt` and `MainActivityProcessDeathTest.kt`, `S7-12-results.md` template, and this review.

## Dependency note

- Added **`androidx.exifinterface:exifinterface:1.4.2`** (Apache-2.0, minSdk 21, `1.5.0-beta03` released `2026-12-16`) in `#193` with explicit user approval after Android Lint flagged `android.media.ExifInterface` as a security error (`ExifInterface`).

## `S7-10`: Device verification (`SM-M526B`, Android 13 / API 33)

- `:core:ink:connectedDebugAndroidTest`: **43/43 PASS** (resolves the PR `#191` lockscreen caveat).
- `:core:data:connectedDebugAndroidTest`: **13/13 PASS**.
- `:app:connectedDebugAndroidTest` (in `#193` + `performScrollTo()` fix): **11/11 PASS** (incl. `AppManifestSecurityTest`, `LocalImageNormalizerInstrumentedTest`, `MainActivityUiConfigurationTest`, `MainActivityProcessDeathTest`, `MainActivitySmokeTest`, `AppBoardImageExporterTest`).
- `:e2e:connectedDebugAndroidTest`:
  - Full suite: **25/26 PASS** (all 4 new `TeachingElementsE2eTest` tests passed; `BoardPersistenceE2eTest` hit `assertColorSelected('Pink')` after force-stop because the toolbar reset to scroll offset `0`).
  - Targeted re-run after adding `scrollAnyContainerFor` to `BoardE2eHarness.assertColorSelected`: `BoardPersistenceE2eTest` **2/2 PASS** (**26/26** verified).

### `StartupBenchmark` (`SM-M526B`, Android 13 / API 33)

Device state: unlocked, `100%` battery, `34.1 °C` start / `37.2 °C` end. Profile runs use `CompilationMode.Partial(BaselineProfileMode.Require)` with 10 iterations each.

| Benchmark | Sprint 6 TTFD | Sprint 7 TTID | Sprint 7 TTFD (min–max) | Delta vs Sprint 6 | Target | Status |
| --- | ---: | ---: | ---: | ---: | --- | --- |
| `coldStartupEmptyBoardProfile` | `494.31 ms` | `250.34 ms` | **`502.02 ms`** (`482.83–524.84`) | `+7.71 ms` | `< 1,000 ms` | **PASS** |
| `coldStartupHomeFiftyBoardsProfile` | `367.02 ms` | `238.92 ms` | **`352.09 ms`** (`344.39–367.10`) | `-14.93 ms` | `< 1,000 ms` | **PASS** |
| `coldStartupSeededBoardProfile` (cached PNG) | `519.91 ms` | `242.33 ms` | **`511.60 ms`** (`497.90–1,087.85`) | `-8.31 ms` | `< 1,000 ms` | **PASS** |
| `coldStartupSeededBoardNoPageCacheProfile` | `1,087.38 ms` | `248.93 ms` | **`1,093.12 ms`** (`1,077.96–1,104.21`) | `+5.74 ms` | `~1.1 s` accepted (`F1`) | **PASS** |
| `coldStartupSeededBoardTimeToInteractive` | — | `245.92 ms` | **`1,091.66 ms`** (`1,071.83–1,184.98`) | — | `~1.1 s` | **PASS** |

Uncompiled (`CompilationMode.None`) reference medians: `coldStartupEmptyBoardNone` `545.91 ms`, `coldStartupHomeFiftyBoardsNone` `419.99 ms`, `coldStartupSeededBoardNone` `560.90 ms`, `coldStartupSeededBoardNoPageCacheNone` `1,153.18 ms`.

## `S7-11`: Emulator regression matrix

Ran sequentially one emulator at a time with `trap ... emu kill EXIT` (zero emulators left running; `adb devices -l` shows only `RFCR91BNLAF`).

| Emulator | API | `:core:ink` | `:core:data` | `:app` | `:e2e` | Notes |
| --- | ---: | ---: | ---: | ---: | ---: | --- |
| `Pixel_Tablet` | 36 | **43/43** | **13/13** | **11/11** | **26/26** | 100% green after `performScrollTo()` in `MainActivityProcessDeathTest.zoomAndPanSurviveActivityRecreation` |
| `Api24_Tablet` | 24 | **42/42** | **13/13** | **11/11** | **24/26** (2 known `am kill` skips) | Full suite passed 23/26 + 2 skips; `TeachingElementsE2eTest` re-run **4/4 PASS** after adding keyboard-dismiss/scroll fallback in `clickSaveButton()` |

## Remaining items

- **`S7-12` (`S4-18` / `S5-13` / `S6-13` carry-overs + Sprint 7 flows):** manual TalkBack walkthroughs using [S7-12-results.md](S7-12-results.md) — **PENDING MANUAL**.
- **`#63`:** physical active-stylus tablet check (`D1`), optional projector check (`C2`), and reference device selection — waiting on hardware and PO decision.
