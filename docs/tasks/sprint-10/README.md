# Sprint 10: offline classroom v0.2 (PDF import, copy/paste, Present timer)

Tasks for the approved spec [docs/specs/offline-classroom-v2.md](../../specs/offline-classroom-v2.md)
(approved by the product owner on 2026-12-24). A task starts only when everything it depends on is
merged. Roles: A0, A1, A5, A7, A9.

## Order

| Wave | Task | Role | Depends on |
| --- | --- | --- | --- |
| 1. Ports & tokens | [S10-01](S10-01-designsystem-pdf-copy-timer-icons.md): designsystem: `ImportPdf`, `Copy`, `Paste`, and `Timer` icons | A1 Design system | Spec approval |
| 1. Ports & tokens | [S10-02](S10-02-domain-pdf-import-clipboard.md): domain: `PdfPageImporter`, `ImportPdfPagesUseCase`, `ElementClipboard`, `PasteElementsUseCase` | A0 Architect | Spec approval |
| 2. Testing | [S10-03](S10-03-testing-pdf-clipboard-fakes.md): testing: `FakePdfPageImporter`, `FakeElementClipboard`, and fixtures | A7 QA | S10-02 |
| 3. Features | [S10-04](S10-04-board-pdf-import-and-copy-paste.md): board: `Import PDF` in Pages sheet, `Copy` in lasso bar, `Paste` action | A5 / A1 | S10-01, S10-02, S10-03 |
| 3. Features | [S10-05](S10-05-present-lesson-timer.md): present: ephemeral `Stopwatch` / countdown HUD timer | A5 / A1 | S10-01 |
| 4. Wiring & tests | [S10-06](S10-06-app-pdf-renderer-and-hilt.md): app: `AppPdfPageImporter` (`PdfRenderer`, `OpenDocument`) and Hilt bindings | A0 Architect (A9 review) | S10-04, S10-05 |
| 4. Wiring & tests | [S10-07](S10-07-e2e-classroom-v2-and-benchmarks.md): tests: `ClassroomV2E2eTest` and `StartupBenchmark` verification on `SM-M526B` | A7 QA | S10-06 |
| 4. Wiring & tests | [S10-08](S10-08-api-24-36-matrix-and-review.md): tests: `Pixel_Tablet` / `Api24_Tablet` matrix and Sprint 10 review | A7 QA | S10-07 |
| 4. Wiring & tests | [S10-09](S10-09-manual-talkback-checklist.md): manual: TalkBack checklist carry-overs + Sprint 10 flows | A7 QA (manual) | S10-06 |

## Spec coverage

| Item | Spec | Tasks |
| --- | --- | --- |
| PI1 | [PDF import / annotate via `PdfRenderer`](../../specs/offline-classroom-v2.md#pdf-import-pi1) | S10-01, S10-02, S10-03, S10-04, S10-06, S10-07 |
| CP1 | [Copy / paste across pages](../../specs/offline-classroom-v2.md#copy--paste-across-pages-cp1) | S10-01, S10-02, S10-03, S10-04, S10-06, S10-07 |
| PT1 | [Present-mode lesson timer](../../specs/offline-classroom-v2.md#present-mode-lesson-timer-pt1) | S10-01, S10-05, S10-07 |
| S1 | [Zero `INTERNET`/storage perms](../../specs/offline-classroom-v2.md#accessibility-security--verification-s1-x1-v1) | S10-06 |
| X1 | [48 dp targets, TalkBack, light/dark screenshots + a11y](../../specs/offline-classroom-v2.md#accessibility-security--verification-s1-x1-v1) | S10-01, S10-04, S10-05, S10-09 |
| V1 | [E2E, benchmarks, API 24/36 regression, manual checklist](../../specs/offline-classroom-v2.md#accessibility-security--verification-s1-x1-v1) | S10-07, S10-08, S10-09 |

## Rules

- Zero new dependencies; zero `INTERNET` or broad storage permissions; zero contract/Room bumps.
- Every PR verified with CI green before squash-merge.
- `Api24_Tablet` and `Pixel_Tablet` shut down cleanly after `S10-08`.
- `#63` remains separate and open.
