# Sprint 6: present mode and canvas editing

Tasks for the draft spec [docs/specs/present-and-canvas-editing.md](../../specs/present-and-canvas-editing.md)
(awaiting product owner approval before any code starts), in the same format as
[sprint 5](../sprint-5/README.md). A task starts only when everything it depends on is merged.
Roles: A0, A1, A2, A5, A7 and A9.

## Order

| Wave | Task | Role | Depends on |
| --- | --- | --- | --- |
| 1. Contract first | [S6-01](S6-01-set-page-title-op-adr-0012.md): contracts: `set_page_title` op (`canvas-ops` 1.4) and ADR 0012 | A0 Architect | Spec approval (Q2) |
| 1. Contract first | [S6-02](S6-02-domain-present-lasso-png-contracts.md): domain: page title, lasso move/duplicate/delete and PNG exporter contracts | A0 Architect | S6-01 |
| 1. Contract first | [S6-03](S6-03-designsystem-present-lasso-tokens.md): designsystem: laser, lasso, Present HUD tokens and shared icons | A1 Design system | Spec approval (Q3) |
| 1. Contract first | [S6-04](S6-04-testing-fakes-fixtures-lasso-png.md): testing: fakes and fixtures for lasso, page titles and PNG export | A7 QA | S6-01, S6-02 |
| 2. Core logic and ink | [S6-05](S6-05-model-page-title-and-lasso-ops.md): model: `SetPageTitle` (`1.4`), polygon hit-test and stroke translation | A2 Canvas and ink | S6-01, S6-04 |
| 2. Core logic and ink | [S6-06](S6-06-ink-readonly-present-laser-lasso-png.md): ink: read-only Present surface, laser trail, lasso overlay and `InkPngExporter` | A2 Canvas and ink | S6-03, S6-05 |
| 3. Screens and wiring | [S6-07](S6-07-board-lasso-select-and-page-title.md): board: lasso tool, selection bar, page-title dialog and Present button | A2 Canvas and ink | S6-02, S6-03, S6-05, S6-06 |
| 3. Screens and wiring | [S6-08](S6-08-present-screen.md): present: offline full-screen Present screen with HUD and laser toggle | A5 Feature builder | S6-02, S6-03, S6-04 |
| 3. Screens and wiring | [S6-09](S6-09-share-png-export-option.md): share: single-page PNG export mode and page picker | A5 Feature builder | S6-02, S6-03, S6-04 |
| 3. Screens and wiring | [S6-10](S6-10-app-wire-present-and-png-exporter.md): app: wire Present route, `InkPresentSurface` and `AppBoardImageExporter` | A0 Architect (A9 review) | S6-06, S6-07, S6-08, S6-09 |
| 4. Verification and carry-overs | [S6-11](S6-11-e2e-and-benchmarks-sm-m526b.md): tests: Sprint 6 E2E and startup benchmark check on `SM-M526B` | A7 QA | S6-10 |
| 4. Verification and carry-overs | [S6-12](S6-12-emulator-matrix-carryover.md): tests: PO-authorized emulator matrix (`S4-17` / `S5-12` carry-over) | A7 QA | S6-10 (PO already authorized emulators) |
| 4. Verification and carry-overs | [S6-13](S6-13-manual-talkback-walkthroughs.md): manual: `S4-18` / `S5-13` carry-over and Sprint 6 TalkBack walkthroughs | A7 QA (manual) | S6-10 |

## Spec coverage

| Item | Spec | Tasks |
| --- | --- | --- |
| PR1 | [Read-only offline Present mode, no new libs or `INTERNET` permission](../../specs/present-and-canvas-editing.md#present-mode-pr1pr4) | [S6-08](S6-08-present-screen.md), [S6-10](S6-10-app-wire-present-and-png-exporter.md) |
| PR2 | [Full-screen keep-screen-on, tap HUD toggle, keys, page list jump](../../specs/present-and-canvas-editing.md#present-mode-pr1pr4) | [S6-08](S6-08-present-screen.md), [S6-10](S6-10-app-wire-present-and-png-exporter.md), [S6-11](S6-11-e2e-and-benchmarks-sm-m526b.md) |
| PR3 | [Ephemeral fading laser pointer (view state only, Q3)](../../specs/present-and-canvas-editing.md#present-mode-pr1pr4) | [S6-03](S6-03-designsystem-present-lasso-tokens.md), [S6-06](S6-06-ink-readonly-present-laser-lasso-png.md), [S6-08](S6-08-present-screen.md) |
| PR4 | [Theme & background fidelity matching `feature:board`](../../specs/present-and-canvas-editing.md#present-mode-pr1pr4) | [S6-06](S6-06-ink-readonly-present-laser-lasso-png.md), [S6-10](S6-10-app-wire-present-and-png-exporter.md) |
| LS1 | [Pure-Kotlin polygon/segment hit-test and selection box (Q1)](../../specs/present-and-canvas-editing.md#lasso-selection--editing-ls1ls4) | [S6-03](S6-03-designsystem-present-lasso-tokens.md), [S6-05](S6-05-model-page-title-and-lasso-ops.md), [S6-06](S6-06-ink-readonly-present-laser-lasso-png.md) |
| LS2 | [60 fps drag preview + grouped `update_element` move clamped to page (Q7)](../../specs/present-and-canvas-editing.md#lasso-selection--editing-ls1ls4) | [S6-02](S6-02-domain-present-lasso-png-contracts.md), [S6-05](S6-05-model-page-title-and-lasso-ops.md), [S6-06](S6-06-ink-readonly-present-laser-lasso-png.md), [S6-07](S6-07-board-lasso-select-and-page-title.md) |
| LS3 | [Duplicate (`add_element` group) and Delete (`remove_element` group)](../../specs/present-and-canvas-editing.md#lasso-selection--editing-ls1ls4) | [S6-02](S6-02-domain-present-lasso-png-contracts.md), [S6-04](S6-04-testing-fakes-fixtures-lasso-png.md), [S6-07](S6-07-board-lasso-select-and-page-title.md) |
| LS4 | [Single-step undo/redo, stack order preservation, cache invalidation](../../specs/present-and-canvas-editing.md#lasso-selection--editing-ls1ls4) | [S6-05](S6-05-model-page-title-and-lasso-ops.md), [S6-07](S6-07-board-lasso-select-and-page-title.md), [S6-11](S6-11-e2e-and-benchmarks-sm-m526b.md) |
| PT1 | [`set_page_title` op (`canvas-ops` 1.4, ADR 0012, Q2)](../../specs/present-and-canvas-editing.md#editable-page-titles-pt1pt2) | [S6-01](S6-01-set-page-title-op-adr-0012.md), [S6-02](S6-02-domain-present-lasso-png-contracts.md), [S6-04](S6-04-testing-fakes-fixtures-lasso-png.md), [S6-05](S6-05-model-page-title-and-lasso-ops.md) |
| PT2 | [Edit/clear page title in `"Pages"` sheet, undo/redo, no Room migration](../../specs/present-and-canvas-editing.md#editable-page-titles-pt1pt2) | [S6-07](S6-07-board-lasso-select-and-page-title.md), [S6-11](S6-11-e2e-and-benchmarks-sm-m526b.md) |
| PNG1 | [`BoardImageExporter`, `InkPngExporter`, `FileProvider` `image/png`](../../specs/present-and-canvas-editing.md#single-page-png-share-png1png2) | [S6-02](S6-02-domain-present-lasso-png-contracts.md), [S6-04](S6-04-testing-fakes-fixtures-lasso-png.md), [S6-06](S6-06-ink-readonly-present-laser-lasso-png.md), [S6-10](S6-10-app-wire-present-and-png-exporter.md) |
| PNG2 | [`feature:share` PDF/PNG toggle, page picker, error/retry states (Q6)](../../specs/present-and-canvas-editing.md#single-page-png-share-png1png2) | [S6-09](S6-09-share-png-export-option.md), [S6-10](S6-10-app-wire-present-and-png-exporter.md), [S6-11](S6-11-e2e-and-benchmarks-sm-m526b.md) |
| X1 | [48 dp targets, contrast, TalkBack semantics, light+dark screenshots and a11y checks](../../specs/present-and-canvas-editing.md#accessibility-x1) | [S6-07](S6-07-board-lasso-select-and-page-title.md), [S6-08](S6-08-present-screen.md), [S6-09](S6-09-share-png-export-option.md) |
| V1 | [`SM-M526B` E2E and `StartupBenchmark` check](../../specs/present-and-canvas-editing.md#verification--carry-overs-v1v3) | [S6-11](S6-11-e2e-and-benchmarks-sm-m526b.md) |
| V2 | [PO-authorized emulator matrix (`S4-17` / `S5-12` carry-over)](../../specs/present-and-canvas-editing.md#verification--carry-overs-v1v3) | [S6-12](S6-12-emulator-matrix-carryover.md) |
| V3 | [Manual TalkBack walkthroughs (`S4-18` / `S5-13` + Sprint 6)](../../specs/present-and-canvas-editing.md#verification--carry-overs-v1v3) | [S6-13](S6-13-manual-talkback-walkthroughs.md) |

## Rules for every task

- Do not start coding until [present-and-canvas-editing.md](../../specs/present-and-canvas-editing.md) and its open questions are approved by the product owner.
- Tests go in the module's `src/test` or `src/androidTest`, owned by A7; the builder writes them on the same branch and A7 reviews.
- Keep PRs under ~400 changed lines; split multi-module or larger tasks into small PRs (e.g. `S6-06` may split into Present+laser vs lasso overlay vs `InkPngExporter`).
- **Emulators:** the product owner authorized booting `Pixel_Tablet` (API 36), `Api24_Tablet` (API 24) and `Pixel_10` specifically for `S6-12`; shut every emulator down immediately after `S6-12` completes. Use physical `SM-M526B` (`RFCR91BNLAF`) for `S6-11` and benchmarks.
- `feature:*` modules never import `core:ink`, `core:data` or other `feature:*` modules; `core:model` and `core:domain` stay pure Kotlin.
- Run `./gradlew check` (and relevant connected tests / benchmarks) before requesting review.

## Not covered by these roles

- **A9** reviews `S6-10`'s `image/png` `FileProvider` export path, MIME handling and cache pruning.
- **A10** updates module READMEs (`feature:present`, `feature:share`, `feature:board`, `core:ink`, `core:designsystem`) and `docs/glossary.md` after each merge.
- **`#63`** (physical active-stylus tablet check, optional projector check and reference device models) stays separate and open.
