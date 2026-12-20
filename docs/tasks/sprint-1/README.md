# Sprint 1: board core

Tasks for the approved spec [docs/specs/board-core.md](../../specs/board-core.md), in the format of
[the agent task template](../../../.github/ISSUE_TEMPLATE/agent-task.md), with two extra sections:
"Depends on" and "Paths". Each file becomes one GitHub issue when the repository has the GitHub CLI
set up. A task starts only when everything it depends on is merged.

## Order

| Wave | Task | Role | Depends on |
| --- | --- | --- | --- |
| 1. Contract first (before builders start) | [S1-01](S1-01-adr-op-log-rules.md): contracts: record the op log rules for redo and re-adding | A0 Architect | - |
| 1. Contract first (before builders start) | [S1-02](S1-02-adr-board-ink-route.md): architecture: decide how the board screen hosts the Ink drawing surface | A0 Architect | - |
| 1. Contract first (before builders start) | [S1-03](S1-03-dependency-proposals.md): build: approve and add the sprint-1 libraries | A0 Architect | - |
| 1. Contract first (before builders start) | [S1-04](S1-04-test-modules.md): build: add the benchmarks and end-to-end test modules | A0 Architect | S1-03 |
| 1. Contract first (before builders start) | [S1-05](S1-05-colour-tokens.md): designsystem: placeholder colour tokens for the board | A1 Design system | S1-02 |
| 2. Domain foundation | [S1-06](S1-06-model-types.md): model: scene graph and CanvasOp types with JSON matching the schema | A2 Canvas and ink | S1-03 |
| 2. Domain foundation | [S1-07](S1-07-domain-interfaces.md): domain: interfaces for the board, op log, teacher id and session settings | A0 Architect | S1-06 |
| 2. Domain foundation | [S1-08](S1-08-testing-fakes.md): testing: fakes for the domain interfaces and fixture boards | A7 QA | S1-07 |
| 3. Core logic and storage | [S1-09](S1-09-board-reducer.md): model: apply ops to build the board, deterministically | A2 Canvas and ink | S1-01, S1-06, S1-08 |
| 3. Core logic and storage | [S1-10](S1-10-undo-redo-history.md): model: undo and redo history rebuilt from the op log | A2 Canvas and ink | S1-09 |
| 3. Core logic and storage | [S1-12](S1-12-room-op-log.md): data: append-only op log in Room | A6 Data and sync | S1-03, S1-07, S1-10 |
| 3. Core logic and storage | [S1-13](S1-13-teacher-id-and-session-settings.md): data: local teacher id and session settings | A6 Data and sync | S1-03, S1-07 |
| 3. Core logic and storage | [S1-14](S1-14-ink-stroke-mapping.md): ink: map Ink strokes to model strokes, split long strokes, hit-test the eraser | A2 Canvas and ink | S1-03, S1-06 |
| 4. Use cases, surface and state | [S1-15](S1-15-ink-drawing-surface.md): ink: drawing surface with wet and dry ink | A2 Canvas and ink | S1-02, S1-14 |
| 4. Use cases, surface and state | [S1-16](S1-16-board-use-cases.md): domain: use cases for drawing, erasing, pages, undo and redo | A0 Architect | S1-07, S1-08, S1-10 |
| 4. Use cases, surface and state | [S1-17](S1-17-board-viewmodel.md): board: ViewModel and UI state | A2 Canvas and ink | S1-08, S1-16 |
| 5. Screen and wiring | [S1-11](S1-11-contract-tests-for-app-ops.md): contracts: validate every op type the app writes against the schema | A0 Architect | S1-06, S1-08, S1-14, S1-16 |
| 5. Screen and wiring | [S1-18](S1-18-board-screen-ui.md): board: board screen UI with toolbar, palette and page bar | A2 Canvas and ink | S1-05, S1-15, S1-17 |
| 5. Screen and wiring | [S1-19](S1-19-app-wiring.md): app: open straight into the board | A0 Architect | S1-04, S1-08, S1-12, S1-13, S1-18 |
| 6. Verification | [S1-20](S1-20-end-to-end-tests.md): tests: kill-the-app and configuration tests | A7 QA | S1-04, S1-19 |
| 6. Verification | [S1-21](S1-21-macrobenchmarks.md): benchmarks: drawing frame timing and board open time | A7 QA | S1-04, S1-08, S1-19 |
| 6. Verification | [S1-22](S1-22-manual-checks.md): manual: stylus and TalkBack checks on reference devices | A7 QA | S1-19 |

## Spec coverage

Every acceptance criterion and "Before builders start" item of the spec, and the tasks that deliver it.

| Item | Spec | Tasks |
| --- | --- | --- |
| D1 | [Stylus wet ink, dry stroke with no flicker (manual)](../../specs/board-core.md#drawing) | [S1-22](S1-22-manual-checks.md) |
| D2 | [A finger also draws](../../specs/board-core.md#drawing) | [S1-15](S1-15-ink-drawing-surface.md) |
| D3 | [Only one pointer draws at a time](../../specs/board-core.md#drawing) | [S1-15](S1-15-ink-drawing-surface.md) |
| D4 | [One add_element per finished stroke, page units, teacher author](../../specs/board-core.md#drawing) | [S1-14](S1-14-ink-stroke-mapping.md), [S1-16](S1-16-board-use-cases.md), [S1-17](S1-17-board-viewmodel.md) |
| D5 | [Pen and highlighter brush families, fixed sizes, pressure](../../specs/board-core.md#drawing) | [S1-14](S1-14-ink-stroke-mapping.md) |
| D6 | [Strokes start only on the page; outside parts hidden](../../specs/board-core.md#drawing) | [S1-15](S1-15-ink-drawing-surface.md) |
| D7 | [Strokes over 10,000 points split into parts](../../specs/board-core.md#drawing) | [S1-14](S1-14-ink-stroke-mapping.md) |
| D8 | [ACTION_CANCEL leaves no stroke and no op](../../specs/board-core.md#drawing) | [S1-15](S1-15-ink-drawing-surface.md) |
| D9 | [FLAG_CANCELED pointer handling on API 33+](../../specs/board-core.md#drawing) | [S1-15](S1-15-ink-drawing-surface.md) |
| T1 | [Local teacher id, stable across restarts](../../specs/board-core.md#teacher-id) | [S1-13](S1-13-teacher-id-and-session-settings.md), [S1-16](S1-16-board-use-cases.md) |
| L1 | [Page area fits the space left by the bars; page and surround tokens; visible page edge](../../specs/board-core.md#board-screen-featureboard) | [S1-18](S1-18-board-screen-ui.md) |
| L2 | [Toolbar order and placement: start-edge column when wide, bottom bar otherwise](../../specs/board-core.md#board-screen-featureboard) | [S1-18](S1-18-board-screen-ui.md) |
| L3 | [Palette follows the tool; eraser shows the last inking palette; inline or popup per layout](../../specs/board-core.md#board-screen-featureboard) | [S1-18](S1-18-board-screen-ui.md) |
| L4 | [Page bar placement per window size; insets; no clipped text](../../specs/board-core.md#board-screen-featureboard) | [S1-18](S1-18-board-screen-ui.md) |
| C1 | [Five pen colour tokens, never aliases, 3:1 on the page](../../specs/board-core.md#colours) | [S1-05](S1-05-colour-tokens.md) |
| C2 | [Highlighters composited per theme (ADR 0007) keep pen ink at 3:1; visible (manual)](../../specs/board-core.md#colours) | [S1-05](S1-05-colour-tokens.md), [S1-22](S1-22-manual-checks.md) |
| C4 | [Each tool remembers its own last colour](../../specs/board-core.md#colours) | [S1-17](S1-17-board-viewmodel.md) |
| C5 | [Unknown colour token draws in a fallback; replay never crashes](../../specs/board-core.md#colours) | [S1-05](S1-05-colour-tokens.md) |
| C3 | [Theme switch re-colours strokes through tokens](../../specs/board-core.md#colours) | [S1-18](S1-18-board-screen-ui.md), [S1-22](S1-22-manual-checks.md) |
| E1 | [Eraser removes whole strokes, one op each, current page only](../../specs/board-core.md#erasing) | [S1-14](S1-14-ink-stroke-mapping.md), [S1-15](S1-15-ink-drawing-surface.md), [S1-16](S1-16-board-use-cases.md), [S1-17](S1-17-board-viewmodel.md) |
| U1 | [One undo reverts one op](../../specs/board-core.md#undo-and-redo) | [S1-10](S1-10-undo-redo-history.md) |
| U2 | [Undo and redo ops keep the teacher author](../../specs/board-core.md#undo-and-redo) | [S1-16](S1-16-board-use-cases.md) |
| U3 | [Two-stack undo/redo rules](../../specs/board-core.md#undo-and-redo) | [S1-10](S1-10-undo-redo-history.md) |
| U4 | [Inverse of each op type](../../specs/board-core.md#undo-and-redo) | [S1-10](S1-10-undo-redo-history.md) |
| U5 | [History rebuilt from the op log; bad revertsOpId rejected; restart test](../../specs/board-core.md#undo-and-redo) | [S1-10](S1-10-undo-redo-history.md), [S1-12](S1-12-room-op-log.md), [S1-20](S1-20-end-to-end-tests.md) |
| U6 | [Restored stacking order and page index](../../specs/board-core.md#undo-and-redo) | [S1-09](S1-09-board-reducer.md) |
| U7 | [Undo/redo on another page shows that page first](../../specs/board-core.md#undo-and-redo) | [S1-17](S1-17-board-viewmodel.md) |
| U8 | [remove_page only as the inverse of add page](../../specs/board-core.md#undo-and-redo) | [S1-16](S1-16-board-use-cases.md) |
| U9 | [System first page cannot be undone](../../specs/board-core.md#undo-and-redo) | [S1-10](S1-10-undo-redo-history.md) |
| U10 | [Undo and redo disabled when empty](../../specs/board-core.md#undo-and-redo) | [S1-17](S1-17-board-viewmodel.md) |
| P1 | [New board starts with one plain page](../../specs/board-core.md#pages) | [S1-16](S1-16-board-use-cases.md) |
| P2 | [Add page after the current one, shows it; button beside 'Page n of m', described](../../specs/board-core.md#pages) | [S1-16](S1-16-board-use-cases.md), [S1-17](S1-17-board-viewmodel.md) |
| P3 | [Previous/next, 'Page n of m', disabled at the ends, at every window size](../../specs/board-core.md#pages) | [S1-17](S1-17-board-viewmodel.md) |
| P4 | [Switching pages is not an op](../../specs/board-core.md#pages) | [S1-17](S1-17-board-viewmodel.md) |
| S1 | [Op appended on hand-over; survives a kill once committed](../../specs/board-core.md#saving-and-offline) | [S1-12](S1-12-room-op-log.md), [S1-17](S1-17-board-viewmodel.md), [S1-20](S1-20-end-to-end-tests.md) |
| S2 | [Reopen on the same board, page, tool and each tool's colour](../../specs/board-core.md#saving-and-offline) | [S1-13](S1-13-teacher-id-and-session-settings.md), [S1-17](S1-17-board-viewmodel.md), [S1-20](S1-20-end-to-end-tests.md) |
| S3 | [Rotation, resize and theme switch keep state](../../specs/board-core.md#saving-and-offline) | [S1-17](S1-17-board-viewmodel.md), [S1-20](S1-20-end-to-end-tests.md) |
| S4 | [No network code, no INTERNET permission](../../specs/board-core.md#saving-and-offline) | [S1-19](S1-19-app-wiring.md) |
| S5 | [Deterministic replay of the op log](../../specs/board-core.md#saving-and-offline) | [S1-09](S1-09-board-reducer.md) |
| S6 | [Every op type the app writes validates in :contracts:test](../../specs/board-core.md#saving-and-offline) | [S1-11](S1-11-contract-tests-for-app-ops.md) |
| X1 | [Content descriptions, 48 dp targets, selected/disabled state, groups, colour names](../../specs/board-core.md#accessibility) | [S1-18](S1-18-board-screen-ui.md) |
| X2 | [Filled tool tile and gapped swatch ring, 3:1 against the toolbar surface](../../specs/board-core.md#accessibility) | [S1-18](S1-18-board-screen-ui.md) |
| X7 | [Every swatch has an edge with 3:1 against the toolbar surface](../../specs/board-core.md#accessibility) | [S1-05](S1-05-colour-tokens.md), [S1-18](S1-18-board-screen-ui.md) |
| X3 | [Page area announces 'Page n of m, k items'](../../specs/board-core.md#accessibility) | [S1-17](S1-17-board-viewmodel.md), [S1-18](S1-18-board-screen-ui.md) |
| X4 | [Text 4.5:1, icons 3:1, disabled exempt](../../specs/board-core.md#accessibility) | [S1-18](S1-18-board-screen-ui.md) |
| X5 | [Screenshot tests light/dark: tablet, compact portrait, compact-height landscape; a Compose accessibility check](../../specs/board-core.md#accessibility) | [S1-18](S1-18-board-screen-ui.md) |
| X6 | [TalkBack walkthrough: page bar, toolbar, page area (manual)](../../specs/board-core.md#accessibility) | [S1-22](S1-22-manual-checks.md) |
| F1 | [Benchmarks module with a drawing frame-timing Macrobenchmark](../../specs/board-core.md#performance) | [S1-04](S1-04-test-modules.md), [S1-21](S1-21-macrobenchmarks.md) |
| F2 | [(stretch) Board-open Macrobenchmark](../../specs/board-core.md#performance) | [S1-21](S1-21-macrobenchmarks.md) |
| F3 | [Drawing tests pass at our minimum SDK](../../specs/board-core.md#performance) | [S1-15](S1-15-ink-drawing-surface.md) |
| B1 | [Board screen to Ink route](../../specs/board-core.md#before-builders-start) | [S1-02](S1-02-adr-board-ink-route.md) |
| B2 | [Domain interfaces and fakes](../../specs/board-core.md#before-builders-start) | [S1-07](S1-07-domain-interfaces.md), [S1-08](S1-08-testing-fakes.md) |
| B3 | [Placeholder colour tokens](../../specs/board-core.md#before-builders-start) | [S1-05](S1-05-colour-tokens.md) |
| B4 | [Op log rules ADR](../../specs/board-core.md#before-builders-start) | [S1-01](S1-01-adr-op-log-rules.md) |
| B5 | [Dependency proposals](../../specs/board-core.md#before-builders-start) | [S1-03](S1-03-dependency-proposals.md) |
| B6 | [Benchmarks module](../../specs/board-core.md#before-builders-start) | [S1-04](S1-04-test-modules.md) |

## Rules for every task

- Tests go in the module's `src/test` or `src/androidTest`, which A7 owns. The builder writes them on the same branch, and A7's code-owner approval is required (AGENTS.md, "Tests").
- Instrumented tests do not run in CI in sprint 1. Run them locally (a current API and API 24) and put the results in the PR.
- A task may land as several PRs to stay under ~400 changed lines.

## Not covered by these roles

- **A1** owns final design tokens (`S1-05`). Placeholder tokens merged in PR `#29` so `S1-18` could ship; A1 replaces placeholder values later and refreshes screenshot baselines ([Open question 1](../../specs/board-core.md#open-questions)).
- **A8** owns CI. Running instrumented tests and the API 24 emulator in CI is not in sprint 1; `S1-15` and `S1-20` run them locally and record the results. Open an A8 issue to add an emulator job.
- **A9** approves S1-03 and reviews S1-12 and S1-13.
- **A10** updates docs after each merge (module READMEs, glossary).

## Status (Sprint 1 closeout)

- **Merged (`S1-01`–`S1-21` + follow-ups):** Issues `#4`–`#24` closed via PRs `#26`–`#57`, plus follow-up fixes `#54` (PR `#58`, API < 26 `FullyDrawnReporter` pre-attach `OnDrawListener`) and `#55` (PR `#59`, AndroidX Test Orchestrator isolation for `:app:connectedDebugAndroidTest`).
- **Open (`S1-22`, Issue `#25`):**
  - `[C2]` Highlighters and `[C3]` Light/Dark re-colouring verified on `Pixel_Tablet` (API 36 emulator), `SM-M526B` (Android 13 / API 33 physical phone), and `Api24_Tablet` (API 24 emulator).
  - `[X6]` TalkBack walkthrough recorded across all four responsive layouts (`tablet-landscape`, `tablet-portrait`, `compact-portrait`, `compact-height`) on `Pixel_Tablet` (API 36): focus follows `page bar -> toolbar -> page area` and `Page area` does not trap focus forward or backward; one extra silent stop occurs at the `Redo <-> Page area` boundary (logged as a Sprint 2 polish follow-up for A2).
  - `[D1]` Real stylus wet-to-dry handoff check on a physical stylus tablet (plus optional classroom projector `[C2]` check and reference device selection in [Open question 2](../../specs/board-core.md#open-questions)) stays open for hardware/product-owner sign-off.
- **Open follow-ups:** Resolve or close conflicting PR `#1` (`a8/w0-4-studio-2026-2-toolchain`); file the deferred A8 DevOps issue for CI Android emulator runs; optional A2 follow-up for the `Redo <-> Page area` TalkBack boundary stop.
