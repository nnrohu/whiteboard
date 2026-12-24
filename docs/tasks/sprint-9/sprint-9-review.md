# Sprint 9 Review: Offline Beta Readiness and Home Polish

Date: `2026-12-24` · Spec: [beta-readiness-and-home-polish.md](../../specs/beta-readiness-and-home-polish.md) · Beta checklist: [teacher-beta-checklist.md](../../release/teacher-beta-checklist.md)

## Delivered PRs

All planning and implementation PRs are merged on `main` (`94ca9f8`):

- **Planning:** `#208` (`a8ea60d`) spec and task plan (`S9-01`–`S9-10`).
- **Wave 1 (ports & tokens):**
  - `S9-01` `#209` (`bea5392`): `ChalkmateIcons.Templates` and thumbnail dimension tokens (`96 × 54 dp`, `8 dp` radius).
  - `S9-02` `#210` (`3439c98`): `BoardTemplate`, `CreateBoardFromTemplateUseCase`, `DuplicateBoardUseCase`, and `BoardThumbnailProvider`.
- **Wave 2 (testing & ink):**
  - `S9-03` `#211` (`08cc765`): `FakeBoardThumbnailProvider` and `BetaPolishFixtures`.
  - `S9-04` `#212` (`3be9d84`): read-only `findLatestDryPageThumbnail` helper reusing `DryPageDiskCache` hashing.
- **Wave 3 (UI & app wiring):**
  - `S9-05` `#213` (`0844d2b`): Home 16:9 thumbnail previews (horizontal compact list, stacked grid cards `>= 600 dp`), `Templates` modal bottom sheet + compact/tablet/empty-state triggers, and `Duplicate` overflow + TalkBack custom action.
  - `S9-06` `#214` (`6a7978c`): LRU `AppBoardThumbnailProvider` (`<= 320 × 180`, mtime/size-aware invalidation, `onTrimMemory` clear) and Hilt binding.
- **Wave 4 (release & QA):**
  - `S9-07` `#215` (`94ca9f8`): R8 minified release verification (`7.8 MB` `app-release-unsigned.apk`, zero extra keep rules) and `docs/release/teacher-beta-checklist.md`.
  - `S9-08` / `S9-09` (this PR): `HomePolishE2eTest`, `StartupBenchmark` verification, `Pixel_Tablet` / `Api24_Tablet` matrix, and Sprint 9 review.

## Dependency, contract & security note

- **Zero new dependencies**, **zero `canvas-ops` contract bump** (stays `1.6`), and **zero Room migrations**.
- **Zero `INTERNET`, `READ_EXTERNAL_STORAGE`, or `READ_MEDIA_IMAGES` permissions** (verified by `:app:checkReleaseNoInternetPermission` `status: OK`, `:app:checkReleaseNoBenchmarkSeedProvider` `offenders: none`, and `AppManifestSecurityTest` on `SM-M526B`, `Pixel_Tablet`, and `Api24_Tablet`).
- `app/src/main/res/xml/file_paths.xml` remains strictly scoped to `<cache-path name="exports" path="exports/" />`.

## `S9-08`: Device verification (`SM-M526B`, Android 13 / API 33)

- `:core:ink:connectedDebugAndroidTest`: **45/45 PASS**.
- `:core:data:connectedDebugAndroidTest`: **13/13 PASS**.
- `:app:connectedDebugAndroidTest`: **13/13 PASS** (incl. `AppBoardThumbnailProviderInstrumentedTest` **2/2**, `AppManifestSecurityTest` **1/1**, `MainActivityUiConfigurationTest` **1/1**).
- `:e2e:connectedDebugAndroidTest`: **33/33 PASS** (initial run **31/33** incl. new `HomePolishE2eTest` **3/3 PASS**; `BoardSprint2E2eTest.eraseThreeStrokesInOneDragUndoRedoSurvivesForceStop` and `PresentAndEditingE2eTest.lassoSelectDuplicateDeleteUndoRedoAndForceStop` passed **2/2** on targeted re-run after initial `findActionButton` timeouts over wireless ADB).

### `StartupBenchmark` (`SM-M526B`, Android 13 / API 33)

Device state: unlocked, `92%` / `32.5 °C` start, `88%` / `34.9 °C` end. Profile runs use `CompilationMode.Partial(BaselineProfileMode.Require)` with 10 iterations each.

| Benchmark | Sprint 8 TTFD | Sprint 9 TTID | Sprint 9 TTFD (min–max) | Delta vs Sprint 8 | Target | Status |
| --- | ---: | ---: | ---: | ---: | --- | --- |
| `coldStartupEmptyBoardProfile` | `553.29 ms` | `274.57 ms` | **`503.96 ms`** (`479.14–521.56`) | `-49.33 ms` | `< 1,000 ms` | **PASS** |
| `coldStartupHomeFiftyBoardsProfile` | `364.17 ms` | `278.78 ms` | **`386.09 ms`** (`368.09–401.11`) | `+21.92 ms` | `< 1,000 ms` | **PASS** |
| `coldStartupSeededBoardProfile` (cached PNG) | `583.49 ms` | `266.82 ms` | **`530.16 ms`** (`503.16–1,108.81`) | `-53.33 ms` | `< 1,000 ms` | **PASS** |
| `coldStartupSeededBoardNoPageCacheProfile` | `1,123.53 ms` | `279.76 ms` | **`1,143.77 ms`** (`1,088.89–1,213.24`) | `+20.24 ms` | `~1.1 s` accepted (`F1`) | **PASS** |
| `coldStartupSeededBoardTimeToInteractive` | `1,160.64 ms` | `267.29 ms` | **`1,114.26 ms`** (`1,070.19–1,177.04`) | `-46.38 ms` | `~1.1 s` | **PASS** |

Uncompiled (`CompilationMode.None`) reference medians: `coldStartupEmptyBoardNone` `568.00 ms`, `coldStartupHomeFiftyBoardsNone` `463.42 ms`, `coldStartupSeededBoardNone` `585.42 ms`, `coldStartupSeededBoardNoPageCacheNone` `1,067.33 ms`.

## `S9-09`: Emulator regression matrix

Ran sequentially one emulator at a time with `trap ... emu kill EXIT` (zero emulators left running).

| Emulator | API | `:core:ink` | `:core:data` | `:app` | `:e2e` | Notes |
| --- | ---: | ---: | ---: | ---: | ---: | --- |
| `Pixel_Tablet` | 36 | **45/45** | **13/13** | **13/13** | **33/33** | 100% green on first run (incl. `HomePolishE2eTest` **3/3**) |
| `Api24_Tablet` | 24 | **44/44** | **13/13** | **13/13** | **31/33** (2 known `am kill` skips) | 100% green on first run (incl. `HomePolishE2eTest` **3/3**) |

## Remaining items

- **`S9-10` (`S4-18`–`S8-12` carry-overs + Sprint 9 flows):** manual TalkBack walkthroughs tracked in `docs/tasks/sprint-9/S9-10-results.md` — **PENDING MANUAL**.
- **`#63`:** physical active-stylus tablet check (`D1`), optional projector check (`C2`), and reference device selection — waiting on hardware and PO decision.
