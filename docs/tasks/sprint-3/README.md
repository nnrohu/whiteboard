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

## Carried over

- #63 (stylus tablet check) continues on its own; it doesn't block Sprint 3.
- #83 (A1 tokens and icons), #84 (A9 benchmark seed permission) and #91 (A9 page-image cache review) stay open; S3-11, S3-14 and S3-09 link them.
