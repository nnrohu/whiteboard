# Sprint 8: offline classroom power tools

Tasks for the approved spec [docs/specs/offline-classroom-power-tools.md](../../specs/offline-classroom-power-tools.md)
(approved by the product owner on 2026-12-24). A task starts only when everything it depends on is
merged. Roles: A0, A1, A2, A5, A6, A7 and A9.

## Order

| Wave | Task | Role | Depends on |
| --- | --- | --- | --- |
| 1. Contract first | [S8-01](S8-01-reorder-elements-op-adr-0014.md): contracts: `reorder_elements` op (`canvas-ops` 1.6) and ADR 0014 | A0 Architect | Spec approval |
| 1. Contract first | [S8-02](S8-02-designsystem-power-tools-icons-tokens.md): designsystem: power-tools icons and thickness tokens | A1 Design system | Spec approval |
| 2. Core layers | [S8-03](S8-03-model-reorder-elements-and-widths.md): model: `ReorderElements` (`1.6`), reducer/undo/redo, and width presets | A2 Canvas and ink | S8-01 |
| 2. Core layers | [S8-04](S8-04-domain-power-tools-and-backup-ports.md): domain: duplicate/clear page, reorder elements, width settings, backup ports | A0 Architect | S8-03 |
| 2. Core layers | [S8-05](S8-05-data-widths-and-zip-backup.md): data: DataStore width presets and hardened `ZipBoardBackupService` | A6 Data (A9 review) | S8-04 |
| 2. Core layers | [S8-06](S8-06-testing-power-tools-fakes-fixtures.md): testing: backup fakes and `PowerToolsFixtures` | A7 QA | S8-04 |
| 2. Core layers | [S8-07](S8-07-ink-thickness-presets-and-zorder.md): ink: wire width presets into brush creation and verify z-order redraw | A2 Canvas and ink | S8-02, S8-03 |
| 3. UI & wiring | [S8-08](S8-08-board-page-actions-widths-zorder.md): board: duplicate/clear page, thickness picker, bring-to-front / send-to-back | A2 Canvas and ink | S8-04, S8-06, S8-07 |
| 3. UI & wiring | [S8-09](S8-09-home-search-sort-and-share-backup.md): home & share: search/sort + import trigger, `.chalkmate` backup export option | A5 / A1 | S8-02, S8-04, S8-06 |
| 3. UI & wiring | [S8-10](S8-10-app-wire-backup-import-export.md): app: wire SAF `OpenDocument` import and `FileProvider` `.chalkmate` export | A0 Architect (A9 review) | S8-05, S8-07, S8-08, S8-09 |
| 4. Verification | [S8-11](S8-11-e2e-benchmarks-and-matrix.md): tests: `PowerToolsE2eTest`, `StartupBenchmark`, and API 24/36 matrix | A7 QA | S8-10 |
| 4. Verification | [S8-12](S8-12-manual-talkback-walkthroughs.md): manual: TalkBack checklist carry-overs + Sprint 8 flows | A7 QA (manual) | S8-10 |

## Spec coverage

| Item | Spec | Tasks |
| --- | --- | --- |
| PP1 | [Duplicate page](../../specs/offline-classroom-power-tools.md#page-actions--thickness-pp1pp3) | S8-02, S8-04, S8-06, S8-08, S8-11 |
| PP2 | [Clear page](../../specs/offline-classroom-power-tools.md#page-actions--thickness-pp1pp3) | S8-02, S8-04, S8-06, S8-08, S8-11 |
| PP3 | [Pen & Highlighter thickness presets](../../specs/offline-classroom-power-tools.md#page-actions--thickness-pp1pp3) | S8-02, S8-03, S8-04, S8-05, S8-07, S8-08, S8-11 |
| ZO1 | [`reorder_elements` (`canvas-ops` `1.6`, ADR 0014)](../../specs/offline-classroom-power-tools.md#element-z-order-zo1zo2) | S8-01, S8-03, S8-04, S8-06 |
| ZO2 | [Bring to front / Send to back UX](../../specs/offline-classroom-power-tools.md#element-z-order-zo1zo2) | S8-02, S8-07, S8-08, S8-11 |
| HS1 | [Home search & sort](../../specs/offline-classroom-power-tools.md#home-search--sort-hs1) | S8-02, S8-04, S8-09, S8-11 |
| BK1 | [`.chalkmate` export via `FileProvider`](../../specs/offline-classroom-power-tools.md#offline-chalkmate-backup--import-bk1bk2-s1) | S8-04, S8-05, S8-09, S8-10 |
| BK2 | [Hardened `.chalkmate` import + fresh ID remap](../../specs/offline-classroom-power-tools.md#offline-chalkmate-backup--import-bk1bk2-s1) | S8-04, S8-05, S8-06, S8-09, S8-10 |
| S1 | [Zero `INTERNET`/storage perms, zip-slip/zip-bomb guards](../../specs/offline-classroom-power-tools.md#accessibility-offline--verification-s1-x1-v1) | S8-05, S8-10 |
| X1 | [48 dp targets, TalkBack, light/dark screenshots + a11y](../../specs/offline-classroom-power-tools.md#accessibility-offline--verification-s1-x1-v1) | S8-02, S8-08, S8-09, S8-12 |
| V1 | [E2E, benchmarks, API 24/36 regression, manual checklist](../../specs/offline-classroom-power-tools.md#accessibility-offline--verification-s1-x1-v1) | S8-11, S8-12 |

## Rules

- Zero new dependencies; zero `INTERNET` or broad storage permissions.
- Every PR verified with CI green before squash-merge.
- `Api24_Tablet` and `Pixel_Tablet` shut down cleanly after `S8-11`.
- `#63` remains separate and open.
