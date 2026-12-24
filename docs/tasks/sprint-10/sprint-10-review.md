# Sprint 10 Review: Offline Classroom v0.2 (PDF import, copy/paste, Present timer)

Date: `2026-12-24` · Spec: [offline-classroom-v2.md](../../specs/offline-classroom-v2.md) · Task plan: [README.md](README.md)

## Delivered PRs

All planning and implementation PRs are merged on `main` (`13d8b83`):

- **Planning:** `#218` (`9c82024`) spec and task plan (`S10-01`–`S10-09`).
- **Wave 1 (ports & tokens):**
  - `S10-01` `#220` (`541ba6a`): `ChalkmateIcons.ImportPdf`, `Copy`, `Paste`, and `Timer`.
  - `S10-02` `#221` (`5d1e35c`): `ImportedPdfResult`, `ImportPdfSummary`, `PdfPageImporter`, `ImportPdfPagesUseCase` (per-page `groupId` per ADR 0008 `G8`, atomic `appendAll`, asset rollback), `ElementClipboard`, `InMemoryElementClipboard`, and `PasteElementsUseCase`.
- **Wave 2 (testing):**
  - `S10-03` `#222` (`a42e1b1`): `FakePdfPageImporter` and `FakeElementClipboard`.
- **Wave 3 (features):**
  - `S10-04` `#223` (`e6f1fb5`): `Import PDF` inside Pages sheet header, `Copy` in `LassoSelectionBar`, contextual `Paste` in `BoardPageBar`, polite announcements, unit/a11y/Roborazzi tests.
  - `S10-05` `#225` (`f76254c`): ephemeral `Stopwatch` / `5m` / `10m` / `15m` / `30m` lesson timer HUD in `feature:present` (zero `OpLogWriter`, zero wake-lock/audio/vibration permissions), unit/a11y/Roborazzi tests.
- **Wave 4 (wiring, release & QA):**
  - `S10-06` `#226` (`6dd6b84`): `AppPdfPageImporter` (built-in `PdfRenderer`, strict `content://` + non-blank authority check, white-background `<= 1600 × 900` PNGs capped at 20 pages, `use`/`finally` cleanup), `OpenDocument("application/pdf")` wiring, and `@Singleton` Hilt bindings (**flagged for post-merge A9 review**).
  - `S10-07` `#228` (`13d8b83`): `ClassroomV2E2eTest` and `BoardE2eHarness` scroll-probe hardening.
  - `S10-08` (this PR): `Pixel_Tablet` / `Api24_Tablet` matrix verification and Sprint 10 review.
- **Related `v0.1.0` signed release work (merged same day):** `#219` (`3219807`, tag `v0.1.0`), `#224` (`51e5d09`), `#227` (`6ca0dfd`) — signed `v0.1.0` APK + AAB + `SHA256SUMS-v0.1.0.txt` published as **`Latest`** via Actions run `51565511492`.

## Dependency, contract & security note

- **Zero new dependencies**, **zero `canvas-ops` contract bump** (stays `1.6`), and **zero Room migrations**.
- **Zero `INTERNET`, `READ_EXTERNAL_STORAGE`, or `READ_MEDIA_IMAGES` permissions** (verified by `:app:checkReleaseNoInternetPermission` and `AppManifestSecurityTest` on `SM-M526B`, `Pixel_Tablet`, and `Api24_Tablet`).
- `app/src/main/res/xml/file_paths.xml` remains strictly scoped to `<cache-path name="exports" path="exports/" />`.

## `S10-07`: Device verification (`SM-M526B`, Android 13 / API 33)

- `:core:ink:connectedDebugAndroidTest`: **45/45 PASS**.
- `:core:data:connectedDebugAndroidTest`: **13/13 PASS**.
- `:app:connectedDebugAndroidTest`: **16/16 PASS** (incl. `AppPdfPageImporterInstrumentedTest` **3/3**, `AppManifestSecurityTest` **1/1**, `MainActivityUiConfigurationTest` **1/1**).
- `:e2e:connectedDebugAndroidTest`: **36/36 PASS** (initial run **33/36**; `PresentAndEditingE2eTest.lassoSelectDuplicateDeleteUndoRedoAndForceStop` and `BoardPersistenceE2eTest.committedStrokesPageSelectedToolAndRememberedColoursSurviveForceStop` passed on re-run, and `ClassroomV2E2eTest.copyAndPasteAcrossPagesSupportsUndoRedoAndForceStop` passed after hardening `BoardE2eHarness.kt` scroll probes).

### `StartupBenchmark` (`SM-M526B`, Android 13 / API 33)

Device state: unlocked on launcher, `70%` / `34.0 °C` start, `67%` / `35.0 °C` end. Profile runs use `CompilationMode.Partial(BaselineProfileMode.Require)` with 10 iterations each (**9/9 PASS**).

| Benchmark | Sprint 9 TTFD | Sprint 10 TTID | Sprint 10 TTFD (min–max) | Delta vs Sprint 9 | Target | Status |
| --- | ---: | ---: | ---: | ---: | --- | --- |
| `coldStartupEmptyBoardProfile` | `503.96 ms` | `241.87 ms` | **`490.68 ms`** (`459.30–530.84`) | `-13.28 ms` | `< 1,000 ms` | **PASS** |
| `coldStartupHomeFiftyBoardsProfile` | `386.09 ms` | `244.01 ms` | **`359.95 ms`** (`332.57–367.41`) | `-26.14 ms` | `< 1,000 ms` | **PASS** |
| `coldStartupSeededBoardProfile` (cached PNG) | `530.16 ms` | `244.92 ms` | **`506.63 ms`** (`473.67–1,100.00`) | `-23.53 ms` | `< 1,000 ms` | **PASS** |
| `coldStartupSeededBoardNoPageCacheProfile` | `1,143.77 ms` | `244.00 ms` | **`1,085.60 ms`** (`1,060.24–1,137.27`) | `-58.17 ms` | `~1.1 s` accepted (`F1`) | **PASS** |
| `coldStartupSeededBoardTimeToInteractive` | `1,114.26 ms` | `242.18 ms` | **`1,083.90 ms`** (`1,048.24–1,127.27`) | `-30.36 ms` | `~1.1 s` | **PASS** |

Uncompiled (`CompilationMode.None`) reference medians: `coldStartupEmptyBoardNone` `538.27 ms`, `coldStartupHomeFiftyBoardsNone` `437.86 ms`, `coldStartupSeededBoardNone` `484.45 ms`, `coldStartupSeededBoardNoPageCacheNone` `1,055.87 ms`.

## `S10-08`: Emulator regression matrix

Ran sequentially one emulator at a time on `emulator-5554` with `trap ... emu kill EXIT` (zero emulators left running).

| Emulator | API | `:core:ink` | `:core:data` | `:app` | `:e2e` | Notes |
| --- | ---: | ---: | ---: | ---: | ---: | --- |
| `Pixel_Tablet` | 36 | **45/45** | **13/13** | **16/16** | **36/36** | 100% green on first run (incl. `ClassroomV2E2eTest` **3/3**) |
| `Api24_Tablet` | 24 | **44/44** | **13/13** | **16/16** | **34/36** (2 known `am kill` skips) | 100% green on first run (`ProcessDeathE2eTest` and `ZoomE2eTest` skip as expected on API 24) |

## Remaining items

- **`S10-09` (`S4-18`–`S9-10` carry-overs + Sprint 10 flows):** manual TalkBack walkthroughs tracked in `docs/tasks/sprint-10/S10-09-results.md` — **PENDING MANUAL**.
- **Post-merge A9 review:** `#226` (`AppPdfPageImporter` SAF URI validation & `PdfRenderer` parsing).
- **`#63`:** physical active-stylus tablet check (`D1`), optional projector check (`C2`), and reference device selection — waiting on hardware and PO decision.
