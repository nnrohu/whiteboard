# Sprint 3: boards and fast open

Tasks for the approved spec [docs/specs/boards-and-fast-open.md](../../specs/boards-and-fast-open.md) and
[ADR 0009](../../adr/0009-board-level-ops-and-board-delete.md), in the same format as [sprint 2](../sprint-2/README.md). Each file becomes one
GitHub issue. A task starts only when everything it depends on is merged. Roles: A0, A2, A5, A6 and
A7.

## Order

| Wave | Task | Role | Depends on |
| --- | --- | --- | --- |
| 1. Contract first (before builders start) | [S3-01](S3-01-board-level-ops-board-delete.md): contracts: board-level ops and board delete (ADR 0009) | A0 Architect | - |
| 1. Contract first (before builders start) | [S3-02](S3-02-read-write-canvas-ops-12.md): model: read and write canvas-ops 1.2 board titles | A2 Canvas and ink | S3-01 |
| 1. Contract first (before builders start) | [S3-03](S3-03-navigation-3-baseline-profile-plugin.md): build: Navigation 3 and the Baseline Profile plugin | A0 Architect | - |
| 1. Contract first (before builders start) | [S3-04](S3-04-interfaces-boards-summaries-page-revisions.md): domain: interfaces for boards, summaries and page revisions | A0 Architect | S3-02 |
| 1. Contract first (before builders start) | [S3-05](S3-05-fakes-fixtures-many-boards.md): testing: fakes and fixtures for many boards | A7 QA | S3-04 |
| 2. Core logic and storage | [S3-06](S3-06-room-migration-page-ids-summaries.md): data: Room migration for page ids, summaries and board delete | A6 Data and sync | S3-02, S3-04 |
| 2. Core logic and storage | [S3-07](S3-07-summaries-board-delete-per-board.md): data: summaries, board delete and per-board page | A6 Data and sync | S3-05, S3-06 |
| 2. Core logic and storage | [S3-08](S3-08-use-cases-create-rename-delete.md): domain: use cases to create, rename, delete and list boards | A0 Architect | S3-02, S3-05 |
| 2. Core logic and storage | [S3-09](S3-09-show-saved-page-image-before.md): ink: show the saved page image before the log is decoded | A2 Canvas and ink | S3-04 |
| 3. Screens and wiring | [S3-10](S3-10-saved-image-first-all-boards.md): board: saved image first, All boards and per-board page | A2 Canvas and ink | S3-07, S3-08, S3-09 |
| 3. Screens and wiring | [S3-11](S3-11-boards-list-new-board-rename.md): home: boards list, new board, rename and delete | A5 Feature builder (feature:home) | S3-05, S3-08 |
| 3. Screens and wiring | [S3-12](S3-12-routes-between-home-board.md): app: routes between home and board | A0 Architect | S3-03, S3-10, S3-11 |
| 3. Screens and wiring | [S3-13](S3-13-validate-board-level-ops-app.md): contracts: validate board-level ops the app writes | A0 Architect | S3-08 |
| 4. Performance and verification | [S3-14](S3-14-seed-many-boards-benchmarks.md): app: seed many boards for benchmarks | A0 Architect | S3-08 |
| 4. Performance and verification | [S3-15](S3-15-baseline-profile-1-second-targets.md): benchmarks: Baseline Profile and the 1 second targets | A7 QA | S3-03, S3-10, S3-12, S3-14 |
| 4. Performance and verification | [S3-16](S3-16-device-tests-boards-navigation.md): tests: device tests for boards and navigation | A7 QA | S3-12 |
| 4. Performance and verification | [S3-17](S3-17-talkback-walkthrough-boards.md): manual: TalkBack walkthrough of boards | A7 QA | S3-16 |

## Spec coverage

Every acceptance criterion, screen item and "Before builders start" item of the spec, and the tasks
that deliver it. The ids are labels for this table; the links go to the spec section.

| Item | Spec | Tasks |
| --- | --- | --- |
| H1 | [Top bar with 'Boards' and a 'New board' button](../../specs/boards-and-fast-open.md#home-screen-featurehome-new) | [S3-11](S3-11-boards-list-new-board-rename.md) |
| H2 | [Each item shows title, page count and when it was last changed](../../specs/boards-and-fast-open.md#home-screen-featurehome-new) | [S3-11](S3-11-boards-list-new-board-rename.md) |
| H3 | [List on compact widths, grid of cards on medium and expanded widths (Q7)](../../specs/boards-and-fast-open.md#home-screen-featurehome-new) | [S3-11](S3-11-boards-list-new-board-rename.md) |
| H4 | [Tap opens; a 48 dp 'More options' button offers Rename and Delete](../../specs/boards-and-fast-open.md#home-screen-featurehome-new) | [S3-11](S3-11-boards-list-new-board-rename.md) |
| H5 | [Empty state with 'No boards yet' and 'New board'](../../specs/boards-and-fast-open.md#home-screen-featurehome-new) | [S3-11](S3-11-boards-list-new-board-rename.md) |
| UP1 | ['All boards' button: page bar start on compact, top of the rail on wider](../../specs/boards-and-fast-open.md#board-screen-featureboard) | [S3-10](S3-10-saved-image-first-all-boards.md) |
| BH1 | [List every board, most recently changed first](../../specs/boards-and-fast-open.md#boards-on-the-home-screen) | [S3-07](S3-07-summaries-board-delete-per-board.md), [S3-08](S3-08-use-cases-create-rename-delete.md), [S3-11](S3-11-boards-list-new-board-rename.md) |
| BH2 | [New board: one plain page plus a system set_board_title (date and time), one transaction, then open](../../specs/boards-and-fast-open.md#boards-on-the-home-screen) | [S3-02](S3-02-read-write-canvas-ops-12.md), [S3-08](S3-08-use-cases-create-rename-delete.md), [S3-11](S3-11-boards-list-new-board-rename.md), [S3-13](S3-13-validate-board-level-ops-app.md) |
| BH3 | [Open a board on the page last shown on it; never-opened boards open on page 1](../../specs/boards-and-fast-open.md#boards-on-the-home-screen) | [S3-04](S3-04-interfaces-boards-summaries-page-revisions.md), [S3-07](S3-07-summaries-board-delete-per-board.md), [S3-10](S3-10-saved-image-first-all-boards.md), [S3-12](S3-12-routes-between-home-board.md) |
| BH4 | [Rename dialog: trimmed 1-80 characters, Save disabled when empty, Cancel writes nothing](../../specs/boards-and-fast-open.md#boards-on-the-home-screen) | [S3-02](S3-02-read-write-canvas-ops-12.md), [S3-08](S3-08-use-cases-create-rename-delete.md), [S3-11](S3-11-boards-list-new-board-rename.md), [S3-13](S3-13-validate-board-level-ops-app.md) |
| BH5 | [Delete: confirmation with page-count plurals; removes op log, summary, images, session state](../../specs/boards-and-fast-open.md#boards-on-the-home-screen) | [S3-06](S3-06-room-migration-page-ids-summaries.md), [S3-07](S3-07-summaries-board-delete-per-board.md), [S3-08](S3-08-use-cases-create-rename-delete.md), [S3-11](S3-11-boards-list-new-board-rename.md) |
| BH6 | [Renaming is never on the board's undo stack](../../specs/boards-and-fast-open.md#boards-on-the-home-screen) | [S3-02](S3-02-read-write-canvas-ops-12.md) |
| BH7 | [The list stays correct after strokes, page adds and page deletes](../../specs/boards-and-fast-open.md#boards-on-the-home-screen) | [S3-07](S3-07-summaries-board-delete-per-board.md), [S3-16](S3-16-device-tests-boards-navigation.md) |
| N1 | [App start: last open board, else home; first start creates and opens a board (Q1)](../../specs/boards-and-fast-open.md#navigation) | [S3-08](S3-08-use-cases-create-rename-delete.md), [S3-12](S3-12-routes-between-home-board.md), [S3-16](S3-16-device-tests-boards-navigation.md) |
| N2 | ['All boards' and system back go home; back on home leaves the app](../../specs/boards-and-fast-open.md#navigation) | [S3-10](S3-10-saved-image-first-all-boards.md), [S3-12](S3-12-routes-between-home-board.md), [S3-16](S3-16-device-tests-boards-navigation.md) |
| N3 | [Home keeps its scroll position across opening a board and coming back](../../specs/boards-and-fast-open.md#navigation) | [S3-12](S3-12-routes-between-home-board.md), [S3-16](S3-16-device-tests-boards-navigation.md) |
| N4 | [Rotation, resize, theme change and process death keep the current screen and board state](../../specs/boards-and-fast-open.md#navigation) | [S3-12](S3-12-routes-between-home-board.md), [S3-16](S3-16-device-tests-boards-navigation.md) |
| N5 | [One navigation library via a dependency proposal; features never depend on each other (Q8)](../../specs/boards-and-fast-open.md#navigation) | [S3-03](S3-03-navigation-3-baseline-profile-plugin.md), [S3-12](S3-12-routes-between-home-board.md) |
| F1 | [Under 1,000 ms with the Baseline Profile: reopen, first open, cold start to a 50-board home](../../specs/boards-and-fast-open.md#opening-fast) | [S3-14](S3-14-seed-many-boards-benchmarks.md), [S3-15](S3-15-baseline-profile-1-second-targets.md) |
| F2 | [Also report each case with CompilationMode.None (not judged)](../../specs/boards-and-fast-open.md#opening-fast) | [S3-15](S3-15-baseline-profile-1-second-targets.md) |
| F3 | [A miss is reported with a fresh trace](../../specs/boards-and-fast-open.md#opening-fast) | [S3-15](S3-15-baseline-profile-1-second-targets.md) |
| F4 | [Baseline Profile covering the main journeys, generated and checked in; required in benchmarks](../../specs/boards-and-fast-open.md#opening-fast) | [S3-03](S3-03-navigation-3-baseline-profile-plugin.md), [S3-15](S3-15-baseline-profile-1-second-targets.md) |
| F5 | [Show the saved page image before the log is decoded; fully drawn when it is on screen](../../specs/boards-and-fast-open.md#opening-fast) | [S3-04](S3-04-interfaces-boards-summaries-page-revisions.md), [S3-09](S3-09-show-saved-page-image-before.md), [S3-10](S3-10-saved-image-first-all-boards.md) |
| F6 | [A saved image is used only if it equals what the strokes would draw now (pixel test)](../../specs/boards-and-fast-open.md#opening-fast) | [S3-09](S3-09-show-saved-page-image-before.md) |
| F7 | [Saved images stay a cache: deleting them only slows the next open](../../specs/boards-and-fast-open.md#opening-fast) | [S3-09](S3-09-show-saved-page-image-before.md) |
| F8 | [Page input, undo, redo and page changes wait for the log; time to interactive reported (Q6)](../../specs/boards-and-fast-open.md#opening-fast) | [S3-10](S3-10-saved-image-first-all-boards.md), [S3-15](S3-15-baseline-profile-1-second-targets.md) |
| F9 | [Home reads board summaries, kept in the append transaction and rebuildable from the logs](../../specs/boards-and-fast-open.md#opening-fast) | [S3-04](S3-04-interfaces-boards-summaries-page-revisions.md), [S3-06](S3-06-room-migration-page-ids-summaries.md), [S3-07](S3-07-summaries-board-delete-per-board.md) |
| SV1 | [Create, rename and delete work offline; no network code](../../specs/boards-and-fast-open.md#saving-and-offline) | [S3-12](S3-12-routes-between-home-board.md) |
| SV2 | [A crash during delete leaves the whole board or none of it](../../specs/boards-and-fast-open.md#saving-and-offline) | [S3-05](S3-05-fakes-fixtures-many-boards.md), [S3-07](S3-07-summaries-board-delete-per-board.md) |
| SV3 | [A rename survives a kill once Save has returned](../../specs/boards-and-fast-open.md#saving-and-offline) | [S3-16](S3-16-device-tests-boards-navigation.md) |
| X1 | [Each board item is one focus stop with Rename and Delete as custom actions](../../specs/boards-and-fast-open.md#accessibility) | [S3-11](S3-11-boards-list-new-board-rename.md) |
| X2 | [Content descriptions, 48 dp targets, dialog titles and focus handling](../../specs/boards-and-fast-open.md#accessibility) | [S3-10](S3-10-saved-image-first-all-boards.md), [S3-11](S3-11-boards-list-new-board-rename.md) |
| X3 | [Text 4.5:1 and icons 3:1 in both themes](../../specs/boards-and-fast-open.md#accessibility) | [S3-11](S3-11-boards-list-new-board-rename.md) |
| X4 | [Home screenshot tests (themes, layouts, empty, list, grid, dialogs) and a Compose accessibility check](../../specs/boards-and-fast-open.md#accessibility) | [S3-11](S3-11-boards-list-new-board-rename.md) |
| X5 | [TalkBack walkthrough home, open, All boards, rename, delete (manual)](../../specs/boards-and-fast-open.md#accessibility) | [S3-17](S3-17-talkback-walkthrough-boards.md) |
| B1 | [ADR 0009 and canvas-ops 1.2](../../specs/boards-and-fast-open.md#before-builders-start) | [S3-01](S3-01-board-level-ops-board-delete.md) |
| B2 | [Domain interfaces and fakes](../../specs/boards-and-fast-open.md#before-builders-start) | [S3-04](S3-04-interfaces-boards-summaries-page-revisions.md), [S3-05](S3-05-fakes-fixtures-many-boards.md) |
| B3 | [Room: page id column, summary table, delete trigger, one migration with a test](../../specs/boards-and-fast-open.md#before-builders-start) | [S3-06](S3-06-room-migration-page-ids-summaries.md) |
| B4 | [Dependency proposals: Navigation 3 and the Baseline Profile plugin](../../specs/boards-and-fast-open.md#before-builders-start) | [S3-03](S3-03-navigation-3-baseline-profile-plugin.md) |
| B5 | [Icons and strings for the new controls (A1, #83)](../../specs/boards-and-fast-open.md#before-builders-start) | [S3-11](S3-11-boards-list-new-board-rename.md) |

## Rules for every task

- Tests go in the module's `src/test` or `src/androidTest`, which A7 owns. The builder writes them on the same branch, and A7's code-owner approval is required (AGENTS.md, "Tests").
- Instrumented tests still don't run in CI. Run them locally on Pixel_Tablet (API 36), Api24_Tablet (API 24) and a phone emulator, and put the results in the PR. On the Pixel_10 emulator, disable the crashing Pixel Watch companion first (see `benchmarks/README.md`).
- A writer uses the lowest canvas-ops version that describes an op: 1.2 only for board-level ops (ADR 0009).
- Only `BoardDeleter` in `core:data` may delete op rows (ADR 0009). Every other write goes through `OpLogWriter.appendAll`.
- A task may land as several PRs to stay under ~400 changed lines.

## Not covered by these roles

- **A1** owns tokens and icons (#83). S3-11 uses what exists and opens an A1 issue for anything missing.
- **A9** approves S3-03's dependency proposals, reviews S3-06 and S3-07 (the delete trigger and delete path), and decides #84 and #91.
- **A8** owns CI. The emulator job for instrumented tests is still open.
- **A10** updates docs after each merge (module READMEs, glossary, `feature/home/README.md`).

## Sprint 3 closeout status

- **Merged on `main` (`f10b67c`):** `S3-01` to `S3-16` (PRs `#93`–`#111`), plus two device-found fixes (`#112` compact-height toolbar scroll in `MainActivityUiConfigurationTest`; `#114` first-start duplicate-board fix in `AppStartViewModel.init`) and open-source contributor setup (`#113`).
- **`S3-16`:** `:e2e:connectedDebugAndroidTest` passed **10/10** (0 skipped, 0 failed, `143.6 s`) on physical `SM-M526B` (Android 13 / API 33, USB `RFCR91BNLAF`) when combined with `#114`, including `BoardsNavigationE2eTest` (3/3). `:app:connectedDebugAndroidTest` passed **4/4** (`MainActivityProcessDeathTest` 2/2, `MainActivitySmokeTest` 1/1, `MainActivityUiConfigurationTest` 1/1) with `#112`.
- **`S3-17`:** Pending manual TalkBack walkthrough (home → open a board → `All boards` → rename → delete) on physical `SM-M526B`.
- **`S3-15` cold-start Macrobenchmarks, `SM-M526B` (Android 13 / API 33, USB `RFCR91BNLAF`, `n=10` each, `< 1,000 ms` target `F1`):**
  Profiles generated on `SM-M526B` without root (`baseline-prof.txt`: 26,268 lines / 3,069 `com/chalkmate/` rules; `startup-prof.txt`: 21,841 lines / 2,078 `com/chalkmate/` rules).

  | Case | Mode | TTID median (ms) | TTFD median (ms) | TTFD min–max (ms) | CoV | Target `< 1,000 ms` | Sprint 2 TTFD |
  | --- | --- | ---: | ---: | --- | ---: | --- | ---: |
  | Empty board | `Partial(Require)` | 242.5 | **465.4** | 452.9–476.2 | 0.018 | **MET** | 609.1 ms |
  | Empty board | `None` | 243.5 | 505.8 | 491.3–520.1 | 0.019 | ref | — |
  | Home (50 boards × 20 strokes) | `Partial(Require)` | 243.2 | **374.1** | 341.6–396.0 | 0.044 | **MET** | new |
  | Home (50 boards × 20 strokes) | `None` | 240.2 | 434.7 | 397.2–446.8 | 0.041 | ref | — |
  | Seeded 1,000-stroke reopen | `Partial(Require)` | 245.1 | **454.4** | 448.2–1,258.0* | 0.473 | **MET** | 1,036.3 ms |
  | Seeded 1,000-stroke reopen | `None` | 254.8 | 501.0 | 478.2–1,317.5* | 0.449 | ref | — |
  | Seeded 1,000-stroke no page cache | `Partial(Require)` | 249.5 | **1,197.3** | 1,145.8–1,314.0 | 0.044 | **MISS (+197.3 ms)** | 1,511.2 ms |
  | Seeded 1,000-stroke no page cache | `None` | 248.9 | 1,283.3 | 1,227.9–1,333.3 | 0.025 | ref | — |
  | Seeded 1,000-stroke TTI (stroke accepted) | `Partial(Require)` | 248.1 | 1,218.4 (TTFD) | 1,167.9–1,364.7 | 0.046 | **TTI: 1,946 ms** (1,850–2,093 ms) | new |

  *Iter 0 of `coldStartupSeededBoard*` writes the dry-page PNG for the first time (`1,258.0 ms` Profile / `1,317.5 ms` None); iters 1–9 run in `448.2–484.7 ms` (Profile) and `478.2–511.9 ms` (None).

  **Fresh Perfetto trace breakdown for the uncached miss (`coldStartupSeededBoardNoPageCacheProfile`, iter 002, `1,202.8 ms`, `F3`):**
  - Compiled profile active: `oat/arm64/base.odex status=up-to-date filter=speed-profile reason=cmdline`.
  - Startup to TTID: `bindApplication` `52.5 ms` + `activityStart` `21.8 ms` + `activityResume` `13.2 ms` + first frame `58.6 ms` (~`249.5 ms` TTID).
  - `arch_disk_io_1` blocked `46.75 ms` on monitor contention with `arch_disk_io_0` in `SQLiteConnection.nativeExecuteForString` (`+150.2 ms`).
  - `+330 ms → +649 ms` (~`319 ms`): parallel op-log decode on `DefaultDispatcher` (includes 6 JIT code-cache lock waits totalling ~`26.8 ms`).
  - `+667 ms → +1,069 ms` (~`402 ms`): Ink `Stroke` build + off-screen dry-page render (`6.1 ms` JIT compile at `+831 ms`).
  - `+1,069 ms → +1,136 ms` (`66.69 ms`): `Bitmap.compress` PNG encode on `DefaultDispatcher` + final frame (`DrawFrames 413864`, `12.8 ms`).

- **Follow-ups:**
  - Investigate uncached first-open `46.8 ms` SQLite contention, whether `Bitmap.compress` needs to precede `reportFullyDrawn`, and profiling a multi-stroke decode path so those methods are AOT-compiled.
  - `#63` (active stylus hardware check), `#83` (`A1` tokens/icons), `#84` (`A9` benchmark seed permission), and `#91` (`A9` `cacheDir/dry_pages/` review) remain open.

## Carried over

- #63 (stylus tablet check) continues on its own; it doesn't block Sprint 3.
- #83 (A1 tokens and icons), #84 (A9 benchmark seed permission) and #91 (A9 page-image cache review) stay open; S3-11, S3-14 and S3-09 link them.

## Sprint 3 review (A0, after closeout)

A review of `main` at `7af3530` against every task's acceptance criteria. `./gradlew check assembleDebug` passes. Two gaps are fixed in their own PRs:

- **Deleting one board cleared every board's saved page images** (`RoomBoardDeleter` called `clearAll()`), so every other board's next open took the slow uncached path, the case that misses `F1`. Fixed on `a6/s3-fix-per-board-page-images`: images are kept in one folder per board under `dry_pages/`, named by a hash of the board id, and a delete removes only that board's folder.
- **Process death wasn't tested** (`MainActivityProcessDeathTest` uses `scenario.recreate()`, a configuration change). Fixed on `a7/s3-fix-process-death-test`: `ProcessDeathE2eTest` kills the app in the background with `am kill` and checks the restored back stack and Home scroll position.

## Carried over to Sprint 4

Sprint 4 planning starts from this list. Each item becomes a task or an issue.

| Item | Spec | Owner | Notes |
| --- | --- | --- | --- |
| Uncached first open of the 1,000-stroke board misses 1 s: **1,197 ms** with the Baseline Profile (1,283 ms without) | `F1`, `F3` | A2, A6 | Trace above: SQLite contention (~47 ms), op-log decode (~319 ms), stroke build and render (~402 ms), PNG encode before fully drawn (~67 ms). Time to interactive is 1,946 ms (reported, not judged). |
| TalkBack walkthrough not done | `X5`, `S3-17` | A7 | Home, open a board, All boards, rename and delete with custom actions; record device and Android version. |
| Device runs not recorded on the task's devices | `S3-16`, `S3-09` | A7 | Results exist only for the SM-M526B. Run e2e and app tests on Pixel_Tablet (API 36), Api24_Tablet (API 24) and a phone emulator, and the ink device tests on API 24 and 36. |
| Flaky e2e test | `N4` | A7 | `BoardsNavigationE2eTest.startRulesRotationOnBothScreensAndHomeScrollPositionPersist` failed once in the full suite on the Pixel_10 emulator (API 37) waiting for `Page 1 of 1, 1 item` after rotating to landscape; it passed when run alone. Its `N3` check also only runs `if (targetBoard != null)`, so it can pass without checking. |
| Unowned coroutine scope | AGENTS.md (no `GlobalScope`) | A6 | `OrphanDerivedDataCleaner.scheduleCleanupOnce()` launches in `CoroutineScope(SupervisorJob() + io)` that nothing owns. Inject an application scope instead. |
| Home layout switch | `H3`, `S3-11` | A5 | `HomeScreen` picks list or grid with `BoxWithConstraints` and a fixed breakpoint, not window size classes. |
| Hard-coded icon size and colour | AGENTS.md (tokens only) | A5, A1 | `HomeIcons.kt` uses `24.dp` and `Color.Black` until #83 lands. |
| Summary cost on every stroke | `F9` | A6 | `RoomBoardRepository.computeSummaryEntity` walks the board's whole op list on each append, and `RoomBoardSummaryReader.observeSummaries` rescans `canvas_ops` on every emission. Not measured as slow yet; measure with the 1,000-stroke board before changing. |
| Open issues | | A1, A9, — | #63, #83, #84, #91 (#91 should now review the per-board folders). |

For local emulator runs: disable the crashing Pixel Watch companion (see `benchmarks/README.md`) and run `adb shell settings put secure stylus_handwriting_enabled 0` so the keyboard's stylus tutorial doesn't cover dialogs.
