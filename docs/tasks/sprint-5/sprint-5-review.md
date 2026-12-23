# Sprint 5 Review: Offline Classroom Essentials

Date: `2026-12-23` · Spec: [classroom-essentials.md](../../specs/classroom-essentials.md) · ADR: [0011-set-page-background-and-canvas-ops-1-3.md](../../adr/0011-set-page-background-and-canvas-ops-1-3.md)

## Delivered PRs

All Waves 1–3 PRs are merged on `main` (`fd66a0a`):

- **Planning:** `#149` (`3fb3a5f`) draft spec and task plan (`S5-01`–`S5-13`).
- **Wave 1 (contracts, domain, designsystem, testing):**
  - `S5-01` `#150` (`95b1b2e`): `set_page_background` op (`canvas-ops` `1.3`) and ADR 0011.
  - `S5-02` `#154` (`072d52a`): `ThemeMode`, `BoardPdfExporter`, and page background/settings use cases.
  - `S5-03` `#151` (`d92d822`): background pattern tokens, 24 shared icons, and sheet dimensions.
  - `S5-04` `#156` (`82acc40`): `FakeBoardPdfExporter` and `PageBackgroundFixtures`.
- **Wave 2 (model, ink, data):**
  - `S5-05` `#152` (`ebb44c9`), `#153` (`e4530ed`), `#155` (`d5f3456`): `SetPageBackground`, pattern drawing + cache invalidation, and offline A4 landscape `InkPdfExporter`.
  - `S5-06` `#157` (`311107f`): persist `themeMode` and `defaultPageBackground` in `SessionSettings` DataStore.
- **Wave 3 (screens & app wiring):**
  - `S5-07` `#161` (`92b2c49`): board background picker, metadata-only page-jump sheet, utility buttons, and `BoardIcons.kt` cleanup.
  - `S5-08` `#158` (`31f94ee`), `#160` (`809ada9`): offline Settings screen, Home Settings/Share entries, and `HomeIcons.kt` cleanup.
  - `S5-09` `#159` (`fa73bf2`): offline Notes PDF export screen (`feature:share`).
  - `S5-10` `#162` (`fd66a0a`): wire Settings, Share PDF, `ThemeMode`, `AppBoardPdfExporter`, and scoped `FileProvider` in `app`.
- **Wave 4 (this PR, `S5-11`):** `ClassroomEssentialsE2eTest` + helpers, `S5-13-results.md` manual TalkBack checklist template, and this review.

## `S5-11`: E2E suite (`SM-M526B`, Android 13 / API 33)

Command: `ANDROID_SERIAL=RFCR91BNLAF ./gradlew :e2e:connectedDebugAndroidTest`

Result: **18/18 PASS, 0 failures** (`4m 28s`).

| Suite | Tests | Result |
| --- | ---: | --- |
| `AppLaunchE2eTest` | 1 | PASS (`2.608 s`) |
| `BoardPersistenceE2eTest` | 2 | PASS (`12.326 s`, `18.514 s`) |
| `BoardSprint2E2eTest` | 4 | PASS (`8.913–11.902 s`) |
| `BoardsNavigationE2eTest` | 3 | PASS (`6.046–48.650 s`) |
| `ClassroomEssentialsE2eTest` *(new)* | 4 | PASS (`6.073–14.136 s`) |
| `ProcessDeathE2eTest` | 1 | PASS (`35.373 s`) |
| `ZoomE2eTest` | 3 | PASS (`6.408–14.456 s`) |

New Sprint 5 E2E tests:
- `pageBackgroundPersistsUndoRedoAndForceStop` (`8.675 s`): switches to `Ruled`, verifies Undo (`Plain`), Redo (`Ruled`), and persistence after `am force-stop`.
- `pageJumpSheetSwitchesDirectlyToSelectedPage` (`6.073 s`): adds pages 2 and 3, opens `"Pages"` from `"Page 3 of 3"`, and jumps directly to `Page 1`.
- `settingsPersistThemeAndDefaultBackgroundAcrossForceStop` (`11.351 s`): sets `Dark` theme and `Grid` default background, force-stops and relaunches, verifies both selections persist, and verifies a newly added page inherits `Grid`.
- `sharePdfOpensSystemShareSheet` (`14.136 s`): draws a stroke, opens `Share PDF`, verifies paper summary (`A4 landscape · light paper`) and `1 page`, taps `Export & share PDF`, and confirms the Android share chooser opens. (`application/pdf` MIME type and `FileProvider` flags are verified in `app` `AppBoardPdfExporterTest` in `#162`; `dots` is covered in `core:ink`, `feature:board`, and `feature:settings` tests.)

## `S5-11`: `StartupBenchmark` (`SM-M526B`, Android 13 / API 33)

Command:

```sh
ANDROID_SERIAL=RFCR91BNLAF ./gradlew :benchmarks:connectedBenchmarkAndroidTest \
  -Pandroid.testInstrumentationRunnerArguments.class=com.chalkmate.benchmarks.StartupBenchmark#coldStartupEmptyBoardProfile,com.chalkmate.benchmarks.StartupBenchmark#coldStartupHomeFiftyBoardsProfile,com.chalkmate.benchmarks.StartupBenchmark#coldStartupSeededBoardProfile,com.chalkmate.benchmarks.StartupBenchmark#coldStartupSeededBoardNoPageCacheProfile
```

Device state: unlocked, `100%` battery, `33.2 °C` start / `33.8 °C` end. All runs use `CompilationMode.Partial(BaselineProfileMode.Require)` with 10 iterations each.

| Benchmark | Sprint 4 TTFD median | Sprint 5 TTID median | Sprint 5 TTFD median (min–max) | Delta vs Sprint 4 | Target | Status |
| --- | ---: | ---: | ---: | ---: | --- | --- |
| `coldStartupEmptyBoardProfile` | `520.07 ms` | `247.18 ms` | **`477.39 ms`** (`458.64–512.49`) | `-42.68 ms` | `< 1,000 ms` | **PASS** |
| `coldStartupHomeFiftyBoardsProfile` | `378.65 ms` | `237.80 ms` | **`349.88 ms`** (`336.12–368.99`) | `-28.77 ms` | `< 1,000 ms` | **PASS** |
| `coldStartupSeededBoardProfile` (cached PNG) | `534.86 ms` | `246.17 ms` | **`517.66 ms`** (`502.50–1,086.41`) | `-17.20 ms` | `< 1,000 ms` | **PASS** |
| `coldStartupSeededBoardNoPageCacheProfile` | `1,118.28 ms` | `247.12 ms` | **`1,080.35 ms`** (`1,052.23–1,153.82`) | `-37.93 ms` | `~1.1 s` accepted (`F1`) | **PASS** |

Note: the single `1,086.41 ms` max on `coldStartupSeededBoardProfile` is iteration 0 before the dry-page PNG cache exists on disk (consistent with Sprint 4's `1,637 ms` iteration-0 outlier). Cooler ambient/battery temperature (`33.2–33.8 °C` vs `35.5–37.9 °C` in Sprint 4) explains the slight improvement across all four cases; `ThemeMode`, `defaultPageBackground`, `Share`, and `Settings` wiring introduced no cold-start regression.

## Remaining human / PO-gated items

- **`S5-12` (`S4-17` carry-over):** emulator matrix (`Pixel_Tablet` API 36, `Api24_Tablet` API 24, `Pixel_10` phone emulator) — waiting on PO authorization to boot emulators.
- **`S5-13` (`S4-18` carry-over + Sprint 5 flows):** manual TalkBack walkthroughs using [S5-13-results.md](S5-13-results.md) and [S4-18-results.md](../sprint-4/S4-18-results.md) — **PENDING MANUAL**.
- **`#63`:** physical active-stylus tablet check (`D1`), optional projector check (`C2`), and reference device selection — waiting on hardware and PO decision.
