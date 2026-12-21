# Sprint 2: board essentials v2

Tasks for the approved spec [docs/specs/board-essentials-v2.md](../../specs/board-essentials-v2.md) and
[ADR 0008](../../adr/0008-op-groups-and-canvas-ops-1-1.md), in the same format as [sprint 1](../sprint-1/README.md). Each file becomes one
GitHub issue. A task starts only when everything it depends on is merged. Roles: A0, A2, A6 and A7,
as in sprint 1.

## Order

| Wave | Task | Role | Depends on |
| --- | --- | --- | --- |
| 1. Contract first (before builders start) | [S2-01](S2-01-op-groups-canvas-ops-11.md): contracts: op groups and canvas-ops 1.1 (ADR 0008) | A0 Architect | - |
| 2. Model and domain foundation | [S2-02](S2-02-canvasop-reads-writes-canvas-ops.md): model: CanvasOp reads and writes canvas-ops 1.1 | A2 Canvas and ink | S2-01 |
| 2. Model and domain foundation | [S2-03](S2-03-interfaces-stylus-only-page-delete.md): domain: interfaces for stylus only, page delete and grouped writes | A0 Architect | S2-02 |
| 2. Model and domain foundation | [S2-04](S2-04-fakes-fixture-logs-groups-page.md): testing: fakes and fixture logs for groups, page delete and stylus only | A7 QA | S2-03 |
| 2. Model and domain foundation | [S2-05](S2-05-profile-opening-1000-stroke-board.md): perf: profile opening a 1,000-stroke board | A6 Data and sync | - |
| 3. Core logic and storage | [S2-06](S2-06-group-level-undo-redo-rebuilt.md): model: group-level undo and redo rebuilt from the op log | A2 Canvas and ink | S2-02, S2-04 |
| 3. Core logic and storage | [S2-07](S2-07-stylus-only-pointer-filter-drawn.md): ink: stylus-only pointer filter and the drawn signal | A2 Canvas and ink | S2-03 |
| 3. Core logic and storage | [S2-08](S2-08-read-op-log-once-keep.md): data: read the op log once and keep state in memory | A6 Data and sync | S2-05, S2-06 |
| 3. Core logic and storage | [S2-09](S2-09-stylus-only-setting-settings-read.md): data: stylus-only setting, settings read errors and undecodable rows | A6 Data and sync | S2-03 |
| 4. Use cases, surface and state | [S2-10](S2-10-use-cases-write-groups-delete.md): domain: use cases write groups and delete pages | A0 Architect | S2-03, S2-06 |
| 4. Use cases, surface and state | [S2-11](S2-11-viewmodel-delete-page-group-undo.md): board: ViewModel for delete page, group undo and stylus only | A2 Canvas and ink | S2-09, S2-10 |
| 4. Use cases, surface and state | [S2-18](S2-18-ink-off-thread-stroke-build-and-dry-cache.md): ink: off-thread stroke build and dry-layer cache | A2 Canvas and ink | S2-05, S2-07 |
| 5. Screen, wiring and verification | [S2-12](S2-12-screen-controls-announcements-tokens.md): board: screen controls, announcements and tokens | A2 Canvas and ink | S2-07, S2-11 |
| 5. Screen, wiring and verification | [S2-13](S2-13-wire-stylus-only-fully-drawn.md): app: wire stylus only, fully drawn and the benchmark build | A0 Architect | S2-07, S2-12 |
| 5. Screen, wiring and verification | [S2-14](S2-14-validate-grouped-ops-app-writes.md): contracts: validate grouped ops the app writes | A0 Architect | S2-10 |
| 5. Screen, wiring and verification | [S2-15](S2-15-end-to-end-group-undo.md): tests: end-to-end group undo, page delete and stylus only | A7 QA | S2-13 |
| 5. Screen, wiring and verification | [S2-16](S2-16-board-open-under-1-second.md): benchmarks: board open under 1 second | A7 QA | S2-08, S2-13, S2-18 |
| 5. Screen, wiring and verification | [S2-17](S2-17-stylus-palm-check-talkback-new.md): manual: stylus palm check and TalkBack for the new controls | A7 QA | S2-15 |

## Spec coverage

Every acceptance criterion, screen item, decided open question and "Before builders start" item of
the spec, and the tasks that deliver it. The ids are labels for this table; the spec links go to the
section.

| Item | Spec | Tasks |
| --- | --- | --- |
| L1 | [Delete page button in the page bar, described by page number, disabled with one page](../../specs/board-essentials-v2.md#board-screen-featureboard) | [S2-12](S2-12-screen-controls-announcements-tokens.md) |
| L2 | [Stylus only toggle in the toolbar, on-state shown by more than colour, announced as a switch](../../specs/board-essentials-v2.md#board-screen-featureboard) | [S2-12](S2-12-screen-controls-announcements-tokens.md) |
| L3 | [Toggle placement: after the tools on the rail; after the tools and before the colour button on compact bars, which scroll if needed (Q3)](../../specs/board-essentials-v2.md#open-questions) | [S2-12](S2-12-screen-controls-announcements-tokens.md), [S2-15](S2-15-end-to-end-group-undo.md) |
| G1 | [One gesture is one undo step: a stroke (all split parts), an eraser drag, a page delete](../../specs/board-essentials-v2.md#gesture-level-undo) | [S2-06](S2-06-group-level-undo-redo-rebuilt.md), [S2-10](S2-10-use-cases-write-groups-delete.md) |
| G2 | [A group's ops share a new groupId and are written in one appendAll, next to each other](../../specs/board-essentials-v2.md#gesture-level-undo) | [S2-02](S2-02-canvasop-reads-writes-canvas-ops.md), [S2-10](S2-10-use-cases-write-groups-delete.md) |
| G3 | [A groupId is never reused later in the log](../../specs/board-essentials-v2.md#gesture-level-undo) | [S2-01](S2-01-op-groups-canvas-ops-11.md), [S2-06](S2-06-group-level-undo-redo-rebuilt.md) |
| G4 | [Sprint 1 boards (no groupId) undo one op at a time as before](../../specs/board-essentials-v2.md#gesture-level-undo) | [S2-02](S2-02-canvasop-reads-writes-canvas-ops.md), [S2-06](S2-06-group-level-undo-redo-rebuilt.md) |
| G5 | [Undo and redo stacks hold groups; inverses appended in reverse order with one new groupId](../../specs/board-essentials-v2.md#gesture-level-undo) | [S2-06](S2-06-group-level-undo-redo-rebuilt.md), [S2-10](S2-10-use-cases-write-groups-delete.md) |
| G6 | [Replay accepts only exact reverts of the top group; partial, mixed or misordered groups rejected](../../specs/board-essentials-v2.md#gesture-level-undo) | [S2-01](S2-01-op-groups-canvas-ops-11.md), [S2-04](S2-04-fakes-fixture-logs-groups-page.md), [S2-06](S2-06-group-level-undo-redo-rebuilt.md) |
| G7 | [Test: erase three strokes in one drag, undo, redo, kill, reopen, undo](../../specs/board-essentials-v2.md#gesture-level-undo) | [S2-15](S2-15-end-to-end-group-undo.md) |
| G8 | [A group never spans pages](../../specs/board-essentials-v2.md#gesture-level-undo) | [S2-01](S2-01-op-groups-canvas-ops-11.md), [S2-06](S2-06-group-level-undo-redo-rebuilt.md) |
| G9 | [Undo and redo disabled while a group is being written](../../specs/board-essentials-v2.md#gesture-level-undo) | [S2-10](S2-10-use-cases-write-groups-delete.md), [S2-11](S2-11-viewmodel-delete-page-group-undo.md) |
| G10 | [Grouped ops validated against the 1.1 schema, with a fixture board mixing 1.0 and 1.1](../../specs/board-essentials-v2.md#gesture-level-undo) | [S2-14](S2-14-validate-grouped-ops-app-writes.md) |
| DP1 | [Delete page writes one group (remove_element top-down, then remove_page), no dialog](../../specs/board-essentials-v2.md#deleting-pages) | [S2-10](S2-10-use-cases-write-groups-delete.md) |
| DP2 | [Undo restores the page, its index, background, title and elements in stacking order, and shows it](../../specs/board-essentials-v2.md#deleting-pages) | [S2-06](S2-06-group-level-undo-redo-rebuilt.md), [S2-11](S2-11-viewmodel-delete-page-group-undo.md), [S2-15](S2-15-end-to-end-group-undo.md) |
| DP3 | [A teacher remove_page is accepted only on an empty page](../../specs/board-essentials-v2.md#deleting-pages) | [S2-01](S2-01-op-groups-canvas-ops-11.md), [S2-06](S2-06-group-level-undo-redo-rebuilt.md), [S2-10](S2-10-use-cases-write-groups-delete.md) |
| DP4 | [The last remaining page can't be deleted (button disabled, op rejected)](../../specs/board-essentials-v2.md#deleting-pages) | [S2-10](S2-10-use-cases-write-groups-delete.md), [S2-11](S2-11-viewmodel-delete-page-group-undo.md) |
| DP5 | [After a delete, show the previous page (or the new first page); Page n of m updates](../../specs/board-essentials-v2.md#deleting-pages) | [S2-11](S2-11-viewmodel-delete-page-group-undo.md), [S2-15](S2-15-end-to-end-group-undo.md) |
| DP6 | [TalkBack announces 'Page n deleted. Undo to bring it back.'](../../specs/board-essentials-v2.md#deleting-pages) | [S2-12](S2-12-screen-controls-announcements-tokens.md) |
| DP7 | [Redo deletes the page again and shows the page a delete would show](../../specs/board-essentials-v2.md#deleting-pages) | [S2-11](S2-11-viewmodel-delete-page-group-undo.md) |
| DP8 | [The system first page can be deleted when other pages exist, and undone](../../specs/board-essentials-v2.md#deleting-pages) | [S2-06](S2-06-group-level-undo-redo-rebuilt.md), [S2-10](S2-10-use-cases-write-groups-delete.md) |
| O1 | [Profile the open path on the reference device before choosing a fix](../../specs/board-essentials-v2.md#opening-a-board-in-under-1-second) | [S2-05](S2-05-profile-opening-1000-stroke-board.md) |
| O2 | [Op log read once per open; writes and observeOps no longer re-read or re-decode the log](../../specs/board-essentials-v2.md#opening-a-board-in-under-1-second) | [S2-04](S2-04-fakes-fixture-logs-groups-page.md), [S2-08](S2-08-read-op-log-once-keep.md), [S2-10](S2-10-use-cases-write-groups-delete.md) |
| O3 | [Any cache can be rebuilt from the op log; deleting it gives the same board and history](../../specs/board-essentials-v2.md#opening-a-board-in-under-1-second) | [S2-08](S2-08-read-op-log-once-keep.md) |
| O4 | [Fully drawn reported only after Ink has drawn the current page's strokes](../../specs/board-essentials-v2.md#opening-a-board-in-under-1-second) | [S2-07](S2-07-stylus-only-pointer-filter-drawn.md), [S2-12](S2-12-screen-controls-announcements-tokens.md), [S2-13](S2-13-wire-stylus-only-fully-drawn.md) |
| O5 | [Open-board Macrobenchmark on the 1,000-stroke fixture reports time to full display](../../specs/board-essentials-v2.md#opening-a-board-in-under-1-second) | [S2-16](S2-16-board-open-under-1-second.md), [S2-18](S2-18-ink-off-thread-stroke-build-and-dry-cache.md) |
| O6 | [Target: under 1 s, median of 10 cold starts, on the SM-M526B; a miss is reported with the profile](../../specs/board-essentials-v2.md#opening-a-board-in-under-1-second) | [S2-16](S2-16-board-open-under-1-second.md), [S2-18](S2-18-ink-off-thread-stroke-build-and-dry-cache.md) |
| SO1 | [Setting off by default, saved with the session settings, survives restart, rotation, theme change](../../specs/board-essentials-v2.md#stylus-only) | [S2-03](S2-03-interfaces-stylus-only-page-delete.md), [S2-09](S2-09-stylus-only-setting-settings-read.md), [S2-11](S2-11-viewmodel-delete-page-group-undo.md), [S2-15](S2-15-end-to-end-group-undo.md) |
| SO2 | [When on, only stylus (including the eraser end) or mouse draws or erases; fingers do nothing on the page](../../specs/board-essentials-v2.md#stylus-only) | [S2-07](S2-07-stylus-only-pointer-filter-drawn.md) |
| SO3 | [When off, behaviour is exactly as in sprint 1](../../specs/board-essentials-v2.md#stylus-only) | [S2-07](S2-07-stylus-only-pointer-filter-drawn.md) |
| SO4 | [First finger touch on the page while on shows 'Stylus only is on', once per board open](../../specs/board-essentials-v2.md#stylus-only) | [S2-11](S2-11-viewmodel-delete-page-group-undo.md), [S2-12](S2-12-screen-controls-announcements-tokens.md) |
| SO5 | [The pointer filter lives in core:ink; the board screen only passes the setting in](../../specs/board-essentials-v2.md#stylus-only) | [S2-07](S2-07-stylus-only-pointer-filter-drawn.md), [S2-12](S2-12-screen-controls-announcements-tokens.md), [S2-13](S2-13-wire-stylus-only-fully-drawn.md) |
| SO6 | [Device test: injected finger writes no op, stylus writes one; both draw when off](../../specs/board-essentials-v2.md#stylus-only) | [S2-15](S2-15-end-to-end-group-undo.md) |
| SO7 | [Manual check on a physical stylus tablet (#63); does not block closing the sprint](../../specs/board-essentials-v2.md#stylus-only) | [S2-17](S2-17-stylus-palm-check-talkback-new.md) |
| R1 | [A DataStore IOException gives default session settings, not a crash](../../specs/board-essentials-v2.md#carried-over-from-sprint-1-review) | [S2-09](S2-09-stylus-only-setting-settings-read.md) |
| R2 | [The board screen's remaining hard-coded sizes move to designsystem tokens](../../specs/board-essentials-v2.md#carried-over-from-sprint-1-review) | [S2-12](S2-12-screen-controls-announcements-tokens.md) |
| R3 | [The benchmark seed provider never reaches debug or release manifests; A9 decides on a permission](../../specs/board-essentials-v2.md#carried-over-from-sprint-1-review) | [S2-13](S2-13-wire-stylus-only-fully-drawn.md) |
| SV1 | [A group commits as a whole; test with a store that fails after the first op](../../specs/board-essentials-v2.md#saving-and-offline) | [S2-04](S2-04-fakes-fixture-logs-groups-page.md), [S2-06](S2-06-group-level-undo-redo-rebuilt.md), [S2-08](S2-08-read-op-log-once-keep.md), [S2-15](S2-15-end-to-end-group-undo.md) |
| SV2 | [No network code; sprint 1 checks still pass](../../specs/board-essentials-v2.md#saving-and-offline) | [S2-13](S2-13-wire-stylus-only-fully-drawn.md) |
| X1 | [New controls: description, 48 dp target, state announced, 3:1 in both themes](../../specs/board-essentials-v2.md#accessibility) | [S2-12](S2-12-screen-controls-announcements-tokens.md) |
| X2 | [Screenshot tests updated (light, dark, three layouts) and the Compose accessibility check passes](../../specs/board-essentials-v2.md#accessibility) | [S2-12](S2-12-screen-controls-announcements-tokens.md) |
| X3 | [The stylus-only message and page-deleted announcement are read without stealing focus](../../specs/board-essentials-v2.md#accessibility) | [S2-12](S2-12-screen-controls-announcements-tokens.md), [S2-17](S2-17-stylus-palm-check-talkback-new.md) |
| Q5 | [An undecodable op row shows an error instead of crashing, and nothing is written to that board](../../specs/board-essentials-v2.md#open-questions) | [S2-09](S2-09-stylus-only-setting-settings-read.md), [S2-11](S2-11-viewmodel-delete-page-group-undo.md) |
| B1 | [ADR 0008 and canvas-ops 1.1](../../specs/board-essentials-v2.md#before-builders-start) | [S2-01](S2-01-op-groups-canvas-ops-11.md) |
| B2 | [Domain and model changes: groups in history, CanvasOp 1.1, stylusOnly, fakes](../../specs/board-essentials-v2.md#before-builders-start) | [S2-02](S2-02-canvasop-reads-writes-canvas-ops.md), [S2-03](S2-03-interfaces-stylus-only-page-delete.md), [S2-04](S2-04-fakes-fixture-logs-groups-page.md) |
| B3 | [Profile before designing any cache; a Room table ships with a migration](../../specs/board-essentials-v2.md#before-builders-start) | [S2-05](S2-05-profile-opening-1000-stroke-board.md), [S2-08](S2-08-read-op-log-once-keep.md) |
| B4 | [Icons and strings for the new controls](../../specs/board-essentials-v2.md#before-builders-start) | [S2-12](S2-12-screen-controls-announcements-tokens.md) |

## Rules for every task

- Tests go in the module's `src/test` or `src/androidTest`, which A7 owns. The builder writes them on the same branch, and A7's code-owner approval is required (AGENTS.md, "Tests").
- Instrumented tests still don't run in CI. Run them locally on Pixel_Tablet (API 36), Api24_Tablet (API 24) and a phone emulator, and put the results in the PR.
- A writer uses the lowest canvas-ops version that describes an op: 1.1 only with a `groupId` (ADR 0008).
- A task may land as several PRs to stay under ~400 changed lines.

## Not covered by these roles

- **A1** owns design tokens. S2-12 uses the existing selection and toolbar tokens; if a control needs a new token or icon, S2-12 opens an A1 issue.
- **A9** reviews S2-08 and S2-09 (storage) and decides on a permission for the benchmark seed provider (S2-13).
- **A8** owns CI. An emulator job for instrumented tests is still an open A8 issue from sprint 1.
- **A10** updates docs after each merge (module READMEs, glossary).

## Sprint 2 closeout status

- **Merged on `main` (`1ee5d1a`):** `S2-01` to `S2-18` (PRs `#65`–`#82`), the docs and TalkBack record (`#86`), and two follow-up performance PRs: parallel op log decoding (`#87`, `S2-08`) and parallel stroke building plus the on-disk page cache (`#88`, `S2-18`). `S2-05` was a profile report with no code; its numbers are in [S2-18](S2-18-ink-off-thread-stroke-build-and-dry-cache.md#why-added-s2-05-profile).
- **`S2-17`:** TalkBack and accessibility tree check recorded on `SM-M526B` (Android 13 / API 33). The physical active-stylus palm check (`#63`) waits for a borrowed stylus tablet and does not block closing Sprint 2 (open question 1). See [S2-17 results](S2-17-stylus-palm-check-talkback-new.md#results).
- **`S2-16` open-board time, 1,000 strokes, `SM-M526B`** (time to fully drawn, `< 1,000 ms` target, `O6`):

  | Build | Empty board | First open (no page image on disk) | Reopen (page image on disk) | Source |
  | --- | ---: | ---: | ---: | --- |
  | Before Sprint 2 (`S2-05`) | 553.3 ms median, n=5 | 3,015.3 ms median, n=5 | n/a | Macrobenchmark traces, PR #57 |
  | `S2-08` + `S2-18` | n/a | 2,236.5 ms median, n=10 | n/a | `Fully drawn` log lines, PR #81 |
  | `#87` + `#88` (untraced logcat) | n/a | 821 ms, n=1 | 685 ms median, n=9 (649–781 ms) | `Fully drawn` log lines, [PR #88 comment](https://github.com/nnrohu/whiteboard/pull/88) |
  | **`#87` + `#88` + `#89` (native Macrobenchmark)** | **609.1 ms median, n=10** (582.2–694.6 ms; TTID 425.8 ms) | **1,511.2 ms median, n=10** (1,446.4–1,708.5 ms; TTID 417.0 ms) | **1,036.3 ms median, n=9** (991.8–1,076.9 ms; TTID 426.8 ms) | `StartupTimingMetric` `timeToFullDisplayMs`, `compilationMode=run-from-apk` |

  **Result (`O6`):** Against the native Macrobenchmark `timeToFullDisplayMs` metric, the `< 1,000 ms` target is **missed** by **36.3 ms** on reopen (`1,036.3 ms`, `CoV 0.027`, `n=9` — `iter000` dropped after `traced_flushes_failed: 4` in Perfetto) and by **511.2 ms** on first open (`1,511.2 ms`, `CoV 0.051`, `n=10`), even though untraced `am start -W` / `Fully drawn` log lines read `685 ms` / `821 ms`. In the warm-cache reopen trace (`iter005`), `DefaultDispatch` still burns `1,119.6 ms` total CPU (`259–965 ms` wall) reading and decoding all 1,001 JSON ops, replaying history, and fingerprinting 150k points before loading the cached PNG. A follow-up sprint targeting `< 1,000 ms` natively should add a rebuildable Room snapshot cache (`O3`) and/or a Baseline Profile.
- **Follow-up issues:**
  - `#83` (`A1`): shared tokens and icons.
  - `#84` (`A9`): `BenchmarkSeedProvider` permission.
  - `#91` (`A9`): review the on-disk page cache from `#88` (board pictures at rest in `cacheDir/dry_pages/`).

## Carried over from sprint 1

- Issue #63 (stylus D1 check, optional projector check) is S2-17. It waits for a borrowed stylus tablet and doesn't block closing the sprint.
- The optional A2 polish for the extra TalkBack stop between Redo and the page area can ride along with S2-12 if it stays small.
