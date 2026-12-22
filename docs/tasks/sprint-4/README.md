# Sprint 4: zoom and fast first open

Tasks for the approved spec [docs/specs/zoom-and-fast-first-open.md](../../specs/zoom-and-fast-first-open.md) and
[ADR 0010](../../adr/0010-viewport-is-view-state.md), in the same format as [sprint 3](../sprint-3/README.md). Each file becomes one
GitHub issue. A task starts only when everything it depends on is merged. Roles: A0, A2, A5, A6 and
A7.

## Order

| Wave | Task | Role | Depends on |
| --- | --- | --- | --- |
| 1. Contract first (before builders start) | [S4-01](S4-01-viewport-is-view-state-adr.md): docs: the viewport is view state (ADR 0010) | A0 Architect | - |
| 1. Contract first (before builders start) | [S4-02](S4-02-viewport-type-its-maths.md): model: Viewport type and its maths | A2 Canvas and ink | S4-01 |
| 1. Contract first (before builders start) | [S4-03](S4-03-read-one-pages-ops-first.md): domain: read one page's ops first, and an application scope | A0 Architect | - |
| 1. Contract first (before builders start) | [S4-04](S4-04-window-size-class-library.md): build: window size class library | A0 Architect | - |
| 1. Contract first (before builders start) | [S4-05](S4-05-fakes-fixtures-page-first-open.md): testing: fakes and fixtures for page-first open and zoom | A7 QA | S4-02, S4-03 |
| 2. Core logic, storage and ink | [S4-06](S4-06-page-first-read-owned-cleanup.md): data: page-first read and an owned cleanup scope | A6 Data and sync | S4-03, S4-05 |
| 2. Core logic, storage and ink | [S4-07](S4-07-measure-summary-update-cost.md): data: measure the summary update cost | A6 Data and sync | S4-05 |
| 2. Core logic, storage and ink | [S4-08](S4-08-draw-erase-through-viewport.md): ink: draw and erase through the viewport | A2 Canvas and ink | S4-02 |
| 2. Core logic, storage and ink | [S4-09](S4-09-pinch-pan-gesture-rules.md): ink: pinch, pan and the gesture rules | A2 Canvas and ink | S4-02 |
| 2. Core logic, storage and ink | [S4-10](S4-10-encode-saved-page-image-after.md): ink: encode the saved page image after fully drawn | A2 Canvas and ink | - |
| 3. Screens and wiring | [S4-11](S4-11-zoom-state-buttons-keyboard-accessibility.md): board: zoom state, buttons, keyboard and accessibility | A2 Canvas and ink | S4-02, S4-08 |
| 3. Screens and wiring | [S4-12](S4-12-open-shown-page-first.md): board: open on the shown page first | A2 Canvas and ink | S4-06, S4-10 |
| 3. Screens and wiring | [S4-13](S4-13-wire-viewport-application-scope.md): app: wire the viewport and the application scope | A0 Architect | S4-03, S4-08, S4-11 |
| 3. Screens and wiring | [S4-14](S4-14-list-or-grid-by-window.md): home: list or grid by window size class | A5 Feature builder (feature:home) | S4-04 |
| 4. Performance and verification | [S4-15](S4-15-first-open-zoom-frames-profile.md): benchmarks: first open, zoom frames and the profile | A7 QA | S4-09, S4-12, S4-13 |
| 4. Performance and verification | [S4-16](S4-16-zoom-device-flaky-rotation-test.md): tests: zoom on a device and the flaky rotation test | A7 QA | S4-13 |
| 4. Performance and verification | [S4-17](S4-17-device-runs-test-device.md): tests: device runs on every test device | A7 QA | S4-16 |
| 4. Performance and verification | [S4-18](S4-18-talkback-walkthroughs-boards-zoom.md): manual: TalkBack walkthroughs of boards and zoom | A7 QA | S4-11, S4-16 |

## Spec coverage

Every acceptance criterion, screen item and "Before builders start" item of the spec, and the tasks
that deliver it. The ids are labels for this table; the links go to the spec section.

| Item | Spec | Tasks |
| --- | --- | --- |
| S1 | [Zoom control: Zoom out, Fit page (shows the level) and Zoom in, outside the page (Q5)](../../specs/zoom-and-fast-first-open.md#board-screen-featureboard) | [S4-11](S4-11-zoom-state-buttons-keyboard-accessibility.md) |
| S2 | [Move page buttons at the page area's edges while zoomed in (Q3)](../../specs/zoom-and-fast-first-open.md#board-screen-featureboard) | [S4-08](S4-08-draw-erase-through-viewport.md), [S4-11](S4-11-zoom-state-buttons-keyboard-accessibility.md) |
| S3 | [At 100% the page fits; zoomed in it fills the page area with no space past an edge](../../specs/zoom-and-fast-first-open.md#board-screen-featureboard) | [S4-02](S4-02-viewport-type-its-maths.md), [S4-11](S4-11-zoom-state-buttons-keyboard-accessibility.md) |
| Z1 | [Range 100% to 400%, never below 100% (Q1)](../../specs/zoom-and-fast-first-open.md#zoom-and-pan) | [S4-02](S4-02-viewport-type-its-maths.md), [S4-11](S4-11-zoom-state-buttons-keyboard-accessibility.md) |
| Z2 | [Pinch zooms around the fingers and moves the page, within one frame](../../specs/zoom-and-fast-first-open.md#zoom-and-pan) | [S4-09](S4-09-pinch-pan-gesture-rules.md) |
| Z3 | [Fingers, stylus and gestures: two fingers zoom; a finger stroke turned pinch is dropped; stylus down = fingers ignored; stylus-only = one finger pans (Q2)](../../specs/zoom-and-fast-first-open.md#zoom-and-pan) | [S4-09](S4-09-pinch-pan-gesture-rules.md), [S4-16](S4-16-zoom-device-flaky-rotation-test.md) |
| Z4 | [Buttons step 100/150/200/300/400% around the screen centre; disabled when they can't act](../../specs/zoom-and-fast-first-open.md#zoom-and-pan) | [S4-02](S4-02-viewport-type-its-maths.md), [S4-11](S4-11-zoom-state-buttons-keyboard-accessibility.md) |
| Z5 | [Move buttons move half the visible area, disabled at the edge](../../specs/zoom-and-fast-first-open.md#zoom-and-pan) | [S4-02](S4-02-viewport-type-its-maths.md), [S4-11](S4-11-zoom-state-buttons-keyboard-accessibility.md) |
| Z6 | [Ctrl + = / - / 0, Ctrl + wheel zoom at the pointer, wheel and Shift + wheel pan (Q9)](../../specs/zoom-and-fast-first-open.md#zoom-and-pan) | [S4-09](S4-09-pinch-pan-gesture-rules.md), [S4-11](S4-11-zoom-state-buttons-keyboard-accessibility.md) |
| Z7 | [Strokes saved under the pen at any zoom; eraser stays about 12 dp on screen (Q8)](../../specs/zoom-and-fast-first-open.md#zoom-and-pan) | [S4-02](S4-02-viewport-type-its-maths.md), [S4-05](S4-05-fakes-fixtures-page-first-open.md), [S4-08](S4-08-draw-erase-through-viewport.md), [S4-16](S4-16-zoom-device-flaky-rotation-test.md) |
| Z8 | [Soft during a pinch, sharp within 300 ms after the fingers lift (Q6)](../../specs/zoom-and-fast-first-open.md#zoom-and-pan) | [S4-08](S4-08-draw-erase-through-viewport.md) |
| Z9 | [Zoom survives rotation and process death, page switch keeps zoom at top-left, boards open at 100%, never saved (Q4)](../../specs/zoom-and-fast-first-open.md#zoom-and-pan) | [S4-11](S4-11-zoom-state-buttons-keyboard-accessibility.md), [S4-13](S4-13-wire-viewport-application-scope.md), [S4-16](S4-16-zoom-device-flaky-rotation-test.md) |
| Z10 | [Boards open at 100%, so the saved page image is still used; images only at 100%](../../specs/zoom-and-fast-first-open.md#zoom-and-pan) | [S4-08](S4-08-draw-erase-through-viewport.md), [S4-12](S4-12-open-shown-page-first.md) |
| F1 | [Uncached first open of the 1,000-stroke board under 1,000 ms](../../specs/zoom-and-fast-first-open.md#fast-first-open) | [S4-12](S4-12-open-shown-page-first.md), [S4-15](S4-15-first-open-zoom-frames-profile.md) |
| F2 | [The other three Sprint 3 cases stay under 1,000 ms](../../specs/zoom-and-fast-first-open.md#fast-first-open) | [S4-15](S4-15-first-open-zoom-frames-profile.md) |
| F3 | [Shown page decoded and drawn first, fully drawn then; PNG encode after fully drawn (Q7)](../../specs/zoom-and-fast-first-open.md#fast-first-open) | [S4-03](S4-03-read-one-pages-ops-first.md), [S4-05](S4-05-fakes-fixtures-page-first-open.md), [S4-06](S4-06-page-first-read-owned-cleanup.md), [S4-10](S4-10-encode-saved-page-image-after.md), [S4-12](S4-12-open-shown-page-first.md) |
| F4 | [Input still waits for the whole log; time to interactive reported](../../specs/zoom-and-fast-first-open.md#fast-first-open) | [S4-12](S4-12-open-shown-page-first.md), [S4-15](S4-15-first-open-zoom-frames-profile.md) |
| F5 | [A miss is reported with a fresh trace](../../specs/zoom-and-fast-first-open.md#fast-first-open) | [S4-15](S4-15-first-open-zoom-frames-profile.md) |
| P1 | [Zoom and pan Macrobenchmark: frameOverrunMs P90 <= 0 on the reference phone](../../specs/zoom-and-fast-first-open.md#performance) | [S4-15](S4-15-first-open-zoom-frames-profile.md) |
| P2 | [Wet ink under the pen tip while zoomed in](../../specs/zoom-and-fast-first-open.md#performance) | [S4-08](S4-08-draw-erase-through-viewport.md) |
| P3 | [Baseline Profile covers pinch, pan and the zoom buttons](../../specs/zoom-and-fast-first-open.md#performance) | [S4-15](S4-15-first-open-zoom-frames-profile.md) |
| SV1 | [No network; a kill loses at most the zoom level, never a stroke](../../specs/zoom-and-fast-first-open.md#saving-and-offline) | [S4-11](S4-11-zoom-state-buttons-keyboard-accessibility.md) |
| X1 | [Single-pointer alternatives for pinch and drag (WCAG 2.5.1, 2.5.7)](../../specs/zoom-and-fast-first-open.md#accessibility) | [S4-11](S4-11-zoom-state-buttons-keyboard-accessibility.md) |
| X2 | [Content descriptions, 48 dp, Fit page state description, zoom level announced](../../specs/zoom-and-fast-first-open.md#accessibility) | [S4-11](S4-11-zoom-state-buttons-keyboard-accessibility.md) |
| X3 | [TalkBack scroll actions move the zoomed page](../../specs/zoom-and-fast-first-open.md#accessibility) | [S4-11](S4-11-zoom-state-buttons-keyboard-accessibility.md) |
| X4 | [Text 4.5:1 and icons 3:1 in both themes](../../specs/zoom-and-fast-first-open.md#accessibility) | [S4-11](S4-11-zoom-state-buttons-keyboard-accessibility.md) |
| X5 | [Board screenshot tests at 100% and zoomed (themes, three layouts) and a Compose accessibility check](../../specs/zoom-and-fast-first-open.md#accessibility) | [S4-11](S4-11-zoom-state-buttons-keyboard-accessibility.md) |
| X6 | [TalkBack walkthrough of zoom in, move, zoom out and fit page (manual)](../../specs/zoom-and-fast-first-open.md#accessibility) | [S4-18](S4-18-talkback-walkthroughs-boards-zoom.md) |
| C1 | [Sprint 3 TalkBack walkthrough of home, open, All boards, rename and delete](../../specs/zoom-and-fast-first-open.md#sprint-3-carry-overs) | [S4-18](S4-18-talkback-walkthroughs-boards-zoom.md) |
| C2 | [Device runs on Pixel_Tablet, Api24_Tablet, a phone emulator and the SM-M526B; ink device tests on API 24 and 36](../../specs/zoom-and-fast-first-open.md#sprint-3-carry-overs) | [S4-17](S4-17-device-runs-test-device.md) |
| C3 | [No flaky tests: the rotation test passes 10 runs in the full suite; its Home scroll check always runs](../../specs/zoom-and-fast-first-open.md#sprint-3-carry-overs) | [S4-16](S4-16-zoom-device-flaky-rotation-test.md) |
| C4 | [Start-up cleanup runs in an injected application scope](../../specs/zoom-and-fast-first-open.md#sprint-3-carry-overs) | [S4-03](S4-03-read-one-pages-ops-first.md), [S4-06](S4-06-page-first-read-owned-cleanup.md), [S4-13](S4-13-wire-viewport-application-scope.md) |
| C5 | [Home list or grid by window size classes](../../specs/zoom-and-fast-first-open.md#sprint-3-carry-overs) | [S4-04](S4-04-window-size-class-library.md), [S4-14](S4-14-list-or-grid-by-window.md) |
| C6 | [Summary update cost measured; incremental if the median is over 2 ms (Q10)](../../specs/zoom-and-fast-first-open.md#sprint-3-carry-overs) | [S4-07](S4-07-measure-summary-update-cost.md) |
| B1 | [ADR 0010: the viewport is view state](../../specs/zoom-and-fast-first-open.md#before-builders-start) | [S4-01](S4-01-viewport-is-view-state-adr.md) |
| B2 | [Ink surface takes the viewport; viewport maths in pure Kotlin with unit tests](../../specs/zoom-and-fast-first-open.md#before-builders-start) | [S4-02](S4-02-viewport-type-its-maths.md), [S4-05](S4-05-fakes-fixtures-page-first-open.md), [S4-08](S4-08-draw-erase-through-viewport.md), [S4-13](S4-13-wire-viewport-application-scope.md) |
| B3 | [No new libraries unless a dependency proposal is approved](../../specs/zoom-and-fast-first-open.md#before-builders-start) | [S4-04](S4-04-window-size-class-library.md), [S4-08](S4-08-draw-erase-through-viewport.md) |
| B4 | [Icons and strings for zoom and move (A1, #83)](../../specs/zoom-and-fast-first-open.md#before-builders-start) | [S4-11](S4-11-zoom-state-buttons-keyboard-accessibility.md) |

## Rules for every task

- Tests go in the module's `src/test` or `src/androidTest`, which A7 owns. The builder writes them on the same branch, and A7's code-owner approval is required (AGENTS.md, "Tests").
- Instrumented tests still don't run in CI. Run them locally on Pixel_Tablet (API 36), Api24_Tablet (API 24) and a phone emulator, and put the results in the PR. On the Pixel_10 emulator, disable the crashing Pixel Watch companion first (see `benchmarks/README.md`).
- Zoom and pan are view state: never an op, never on the undo stack, never in Room or the session settings (ADR 0010).
- `feature:board` still never depends on `core:ink`; the viewport crosses ADR 0007's slot as the `core:model` `Viewport`.
- A task may land as several PRs to stay under ~400 changed lines.
- Emulators: disable the crashing Pixel Watch companion (see `benchmarks/README.md`) and stylus handwriting (see `e2e/README.md`) before device runs.

## Not covered by these roles

- **A1** owns tokens and icons (#83). S4-11 uses what exists and opens an A1 issue for the zoom and move icons if missing.
- **A9** approves S4-04's dependency proposal and decides #84 and #91 (#91 now covers the per-board `dry_pages/` folders).
- **A8** owns CI. The emulator job for instrumented tests is still open.
- **A10** updates docs after each merge (module READMEs, glossary).

## Carried over

- The Sprint 3 carry-over table is covered by S4-07, S4-12, S4-14, S4-15, S4-16, S4-17 and S4-18 (see Spec coverage, items C1 to C6 and F1).
- `HomeIcons.kt`'s hard-coded size and colour wait on #83 (A1).
- #63 (stylus tablet check) continues on its own.
