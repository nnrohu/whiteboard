# Sprint 8 Review: Offline Classroom Power Tools

Date: `2026-12-24` · Spec: [offline-classroom-power-tools.md](../../specs/offline-classroom-power-tools.md) · ADR: [0014-reorder-elements-and-canvas-ops-1-6.md](../../adr/0014-reorder-elements-and-canvas-ops-1-6.md)

## Delivered PRs

All planning and implementation PRs are merged on `main` (`b6ef577`):

- **Planning:** `#195` (`e1b95ea`) spec and task plan (`S8-01`–`S8-12`).
- **Wave 1 (contracts, designsystem):**
  - `S8-01` `#196` (`9e09f82`): `reorder_elements` op (`canvas-ops` `1.6`) and ADR 0014.
  - `S8-02` `#197` (`310bc01`): power-tools icons and stroke width preset tokens.
- **Wave 2 (model, domain, data, testing, ink):**
  - `S8-03` `#198` (`9cf7d45`): `CanvasOp.ReorderElements` (`1.6`) and `StrokeWidthPresets`.
  - `S8-04` `#199` (`af66ccb`): duplicate/clear/reorder use cases, width settings, and backup ports.
  - `S8-05` `#200` (`cddf386`): DataStore width preset persistence and hardened JDK `ZipBoardBackupService`.
  - `S8-06` `#201` (`6d4cd81`): `FakeBoardBackupExporter`, `FakeBoardBackupImporter`, and `PowerToolsFixtures`.
  - `S8-07` `#202` (`6c92db8`): configurable Pen/Highlighter wet-brush widths and interleaved z-order rendering across Board, Present, PDF, and PNG.
- **Wave 3 (UI & app wiring):**
  - `S8-08` `#203` (`556b8de`): Duplicate/Clear page actions (with confirm dialog), Thickness presets in palette popup + inline menu, and Bring to front / Send to back lasso bar controls.
  - `S8-09` `#204` (`b53fcc6`): Home case-insensitive search/sort/empty-search + `Import backup` trigger; Share `Board backup` (`.chalkmate`) third format option.
  - `S8-10` `#205` (`b6ef577`): `AppBoardBackupExporter` (`FileProvider` `cacheDir/exports/board_<hash>.chalkmate`), `AppBoardBackupImporter` (SAF `OpenDocument`, strict `content://` + authority check, zero storage/network permissions), and width preset forwarding into `InkDrawingSurface`.
- **Wave 4 (`S8-11`, this PR):** `PowerToolsE2eTest`, `PowerToolsInkTest` translucent-fill assertion fix, `ProcessDeathE2eTest` rename-dialog close assertion fix, `StartupBenchmark` verification, and `Pixel_Tablet` / `Api24_Tablet` matrix.

## Dependency & security note

- **Zero new dependencies** in Sprint 8 (reused JDK `java.util.zip`, existing `androidx.activity` `OpenDocument`, and existing `FileProvider`).
- **Zero `INTERNET`, `READ_EXTERNAL_STORAGE`, or `READ_MEDIA_IMAGES` permissions** (verified by `:app:checkReleaseNoInternetPermission` and `AppManifestSecurityTest` on `SM-M526B`, `Pixel_Tablet`, and `Api24_Tablet`).
- `app/src/main/res/xml/file_paths.xml` remains strictly scoped to `<cache-path name="exports" path="exports/" />`.

## `S8-11`: Device verification (`SM-M526B`, Android 13 / API 33)

- `:core:ink:connectedDebugAndroidTest`: **45/45 PASS** (43/45 during concurrent run; `InkPinchPanGestureTest` and `InkPresentSurfaceTest` passed standalone after window-focus contention cleared; new `PowerToolsInkTest` **2/2 PASS** after matching translucent `SHAPE_FILL_ALPHA = 56` fill check with opaque border assertion + interior shift).
- `:core:data:connectedDebugAndroidTest`: **13/13 PASS**.
- `:app:connectedDebugAndroidTest` (in `#205`): **11/11 PASS** (incl. `AppManifestSecurityTest`).
- `:e2e:connectedDebugAndroidTest`: **30/30 PASS** (29/30 initial run incl. `PowerToolsE2eTest` **4/4 PASS**; `ProcessDeathE2eTest` **1/1 PASS** after waiting on `Until.gone(By.text("Rename board"))` instead of `EditText`, which now matches the Home search field).

### `StartupBenchmark` (`SM-M526B`, Android 13 / API 33)

Device state: unlocked, `100%` battery, `34.6 °C` start / `36.0 °C` end. Profile runs use `CompilationMode.Partial(BaselineProfileMode.Require)` with 10 iterations each.

| Benchmark | Sprint 7 TTFD | Sprint 8 TTID | Sprint 8 TTFD (min–max) | Delta vs Sprint 7 | Target | Status |
| --- | ---: | ---: | ---: | ---: | --- | --- |
| `coldStartupEmptyBoardProfile` | `502.02 ms` | `284.19 ms` | **`553.29 ms`** (`530.86–573.96`) | `+51.27 ms` | `< 1,000 ms` | **PASS** |
| `coldStartupHomeFiftyBoardsProfile` | `352.09 ms` | `237.45 ms` | **`364.17 ms`** (`348.40–372.44`) | `+12.08 ms` | `< 1,000 ms` | **PASS** |
| `coldStartupSeededBoardProfile` (cached PNG) | `511.60 ms` | `290.45 ms` | **`583.49 ms`** (`549.17–1,149.32`) | `+71.89 ms` | `< 1,000 ms` | **PASS** |
| `coldStartupSeededBoardNoPageCacheProfile` | `1,093.12 ms` | `284.38 ms` | **`1,123.53 ms`** (`1,108.09–1,192.73`) | `+30.41 ms` | `~1.1 s` accepted (`F1`) | **PASS** |
| `coldStartupSeededBoardTimeToInteractive` | `1,091.66 ms` | `281.99 ms` | **`1,160.64 ms`** (`1,094.31–1,332.29`) | `+68.98 ms` | `~1.1 s` | **PASS** |

Uncompiled (`CompilationMode.None`) reference medians: `coldStartupEmptyBoardNone` `479.14 ms`, `coldStartupHomeFiftyBoardsNone` `358.79 ms`, `coldStartupSeededBoardNone` `608.46 ms`, `coldStartupSeededBoardNoPageCacheNone` `1,215.93 ms`.

## `S8-11`: Emulator regression matrix

Ran sequentially one emulator at a time with `trap ... emu kill EXIT` (zero emulators left running).

| Emulator | API | `:core:ink` | `:core:data` | `:app` | `:e2e` | Notes |
| --- | ---: | ---: | ---: | ---: | ---: | --- |
| `Pixel_Tablet` | 36 | **45/45** | **13/13** | **11/11** | **30/30** | Initial run 29/30; `PowerToolsE2eTest` re-run **4/4 PASS** after switching filter check to `Until.gone(By.text("Zebra Geometry"))` |
| `Api24_Tablet` | 24 | **44/44** | **13/13** | **11/11** | **28/30** (2 known `am kill` skips) | 100% green on first run |

## Remaining items

- **`S8-12` (`S4-18`–`S7-12` carry-overs + Sprint 8 flows):** manual TalkBack walkthroughs tracked in `docs/tasks/sprint-8/S8-12-results.md` — **PENDING MANUAL**.
- **`#63`:** physical active-stylus tablet check (`D1`), optional projector check (`C2`), and reference device selection — waiting on hardware and PO decision.
