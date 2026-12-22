# Sprint 5: offline classroom essentials

Tasks for the draft spec [docs/specs/classroom-essentials.md](../../specs/classroom-essentials.md)
(awaiting product owner approval before any code starts), in the same format as
[sprint 4](../sprint-4/README.md). Each file becomes one GitHub issue once the spec and open
questions are approved. A task starts only when everything it depends on is merged. Roles: A0, A1,
A2, A5, A6, A7 and A9.

## Order

| Wave | Task | Role | Depends on |
| --- | --- | --- | --- |
| 1. Contract first | [S5-01](S5-01-page-background-op-adr-0011.md): contracts: `set_page_background` op (`canvas-ops` 1.3) and ADR 0011 | A0 Architect | Spec approval (Q1, Q2) |
| 1. Contract first | [S5-02](S5-02-domain-settings-pdf-background-contracts.md): domain: `ThemeMode`, default background, `BoardPdfExporter` and use cases | A0 Architect | S5-01 |
| 1. Contract first | [S5-03](S5-03-designsystem-patterns-icons-tokens.md): designsystem: background pattern tokens, shared icons and sheet dimensions | A1 Design system | Spec approval (Q8) |
| 1. Contract first | [S5-04](S5-04-testing-fakes-fixtures-backgrounds-pdf.md): testing: fakes and fixtures for backgrounds, settings and PDF export | A7 QA | S5-01, S5-02 |
| 2. Core logic, storage and ink | [S5-05](S5-05-model-ink-backgrounds-and-pdf-exporter.md): model, ink: `SetPageBackground`, pattern drawing, cache key and `InkPdfExporter` | A2 Canvas and ink | S5-01, S5-03, S5-04 |
| 2. Core logic, storage and ink | [S5-06](S5-06-data-settings-persistence.md): data: persist `themeMode` and `defaultPageBackground` in `SessionSettings` | A6 Data and sync | S5-02, S5-04 |
| 3. Screens and wiring | [S5-07](S5-07-board-background-picker-and-page-jump.md): board: background picker, direct page-jump sheet and icon cleanup | A2 Canvas and ink | S5-02, S5-03, S5-05, S5-06 |
| 3. Screens and wiring | [S5-08](S5-08-settings-screen-and-home-icons.md): settings, home: Settings screen, Home entries and `HomeIcons` cleanup | A5 Feature builder | S5-02, S5-03, S5-04, S5-06 |
| 3. Screens and wiring | [S5-09](S5-09-share-offline-pdf-screen.md): share: offline Notes PDF export screen | A5 Feature builder | S5-02, S5-03, S5-04 |
| 3. Screens and wiring | [S5-10](S5-10-app-wire-routes-theme-and-fileprovider.md): app: wire Settings, Share, `ThemeMode`, `BoardPdfExporter` and `FileProvider` | A0 Architect (A9 review) | S5-05, S5-06, S5-07, S5-08, S5-09 |
| 4. Verification and carry-overs | [S5-11](S5-11-e2e-and-benchmark-checks.md): tests: Sprint 5 E2E on `SM-M526B` and cold-start benchmark check | A7 QA | S5-10 |
| 4. Verification and carry-overs | [S5-12](S5-12-s4-17-emulator-matrix-carryover.md): tests: `S4-17` carry-over emulator matrix | A7 QA | PO authorizes emulators |
| 4. Verification and carry-overs | [S5-13](S5-13-manual-talkback-walkthroughs.md): manual: `S4-18` carry-over (`C1`, `X6`) and Sprint 5 TalkBack walkthroughs | A7 QA (manual) | S5-10 |

## Spec coverage

Every acceptance criterion, screen item and "Before builders start" item in
[classroom-essentials.md](../../specs/classroom-essentials.md), and the tasks that deliver it.

| Item | Spec | Tasks |
| --- | --- | --- |
| BG1 | [Plain, ruled, grid and dots render identically on fit, zoomed, cached and PDF pages (Q8)](../../specs/classroom-essentials.md#page-backgrounds) | [S5-03](S5-03-designsystem-patterns-icons-tokens.md), [S5-05](S5-05-model-ink-backgrounds-and-pdf-exporter.md), [S5-10](S5-10-app-wire-routes-theme-and-fileprovider.md) |
| BG2 | [Light and dark pattern tokens with highlighter compositing unchanged](../../specs/classroom-essentials.md#page-backgrounds) | [S5-03](S5-03-designsystem-patterns-icons-tokens.md), [S5-05](S5-05-model-ink-backgrounds-and-pdf-exporter.md) |
| BG3 | [`set_page_background` op (`canvas-ops` 1.3, ADR 0011), undo/redo, replay (Q1, Q2)](../../specs/classroom-essentials.md#page-backgrounds) | [S5-01](S5-01-page-background-op-adr-0011.md), [S5-02](S5-02-domain-settings-pdf-background-contracts.md), [S5-04](S5-04-testing-fakes-fixtures-backgrounds-pdf.md), [S5-05](S5-05-model-ink-backgrounds-and-pdf-exporter.md), [S5-07](S5-07-board-background-picker-and-page-jump.md) |
| BG4 | [`PageBackground` folded into dry-page and zoomed image cache keys](../../specs/classroom-essentials.md#page-backgrounds) | [S5-05](S5-05-model-ink-backgrounds-and-pdf-exporter.md) |
| BG5 | [New pages and boards default to `defaultPageBackground` (Q3)](../../specs/classroom-essentials.md#page-backgrounds) | [S5-02](S5-02-domain-settings-pdf-background-contracts.md), [S5-06](S5-06-data-settings-persistence.md), [S5-07](S5-07-board-background-picker-and-page-jump.md), [S5-08](S5-08-settings-screen-and-home-icons.md) |
| PJ1 | [Direct page jump sheet opened from `"Page n of m"`, no off-screen thumbnails (Q4)](../../specs/classroom-essentials.md#direct-page-jump) | [S5-07](S5-07-board-background-picker-and-page-jump.md), [S5-11](S5-11-e2e-and-benchmark-checks.md) |
| PDF1 | [Offline `PdfDocument` export in `core:ink`, zero new libs, no `INTERNET` permission](../../specs/classroom-essentials.md#offline-notes-pdf-export) | [S5-05](S5-05-model-ink-backgrounds-and-pdf-exporter.md), [S5-10](S5-10-app-wire-routes-theme-and-fileprovider.md) |
| PDF2 | [Pure-Kotlin `BoardPdfExporter`, `FileProvider` and `ACTION_SEND` in `app` (Q5, Q9)](../../specs/classroom-essentials.md#offline-notes-pdf-export) | [S5-02](S5-02-domain-settings-pdf-background-contracts.md), [S5-04](S5-04-testing-fakes-fixtures-backgrounds-pdf.md), [S5-09](S5-09-share-offline-pdf-screen.md), [S5-10](S5-10-app-wire-routes-theme-and-fileprovider.md) |
| PDF3 | [Light-paper fidelity, background dispatchers, bounded `cacheDir/exports/` cleanup, corrupt-board error](../../specs/classroom-essentials.md#offline-notes-pdf-export) | [S5-05](S5-05-model-ink-backgrounds-and-pdf-exporter.md), [S5-09](S5-09-share-offline-pdf-screen.md), [S5-10](S5-10-app-wire-routes-theme-and-fileprovider.md), [S5-11](S5-11-e2e-and-benchmark-checks.md) |
| ST1 | [Persist `themeMode`, `defaultPageBackground` and `stylusOnly` in `SessionSettings` (Q6)](../../specs/classroom-essentials.md#settings) | [S5-02](S5-02-domain-settings-pdf-background-contracts.md), [S5-04](S5-04-testing-fakes-fixtures-backgrounds-pdf.md), [S5-06](S5-06-data-settings-persistence.md), [S5-08](S5-08-settings-screen-and-home-icons.md) |
| ST2 | [Immediate `ChalkmateTheme` update without losing stack or viewport; no TTFD regression](../../specs/classroom-essentials.md#settings) | [S5-10](S5-10-app-wire-routes-theme-and-fileprovider.md), [S5-11](S5-11-e2e-and-benchmark-checks.md) |
| ST3 | [Settings & Share entry points on Home and Board (Q7)](../../specs/classroom-essentials.md#screens) | [S5-07](S5-07-board-background-picker-and-page-jump.md), [S5-08](S5-08-settings-screen-and-home-icons.md), [S5-10](S5-10-app-wire-routes-theme-and-fileprovider.md) |
| X1 | [48 dp targets, contrast, TalkBack roles, light+dark screenshots and a11y checks](../../specs/classroom-essentials.md#accessibility) | [S5-07](S5-07-board-background-picker-and-page-jump.md), [S5-08](S5-08-settings-screen-and-home-icons.md), [S5-09](S5-09-share-offline-pdf-screen.md) |
| C1 | [`S4-17` emulator matrix carry-over](../../specs/classroom-essentials.md#sprint-4-carry-overs-and-icon-cleanup) | [S5-12](S5-12-s4-17-emulator-matrix-carryover.md) |
| C2 | [`S4-18` TalkBack walkthroughs (`C1`, `X6`) + Sprint 5 flows](../../specs/classroom-essentials.md#sprint-4-carry-overs-and-icon-cleanup) | [S5-13](S5-13-manual-talkback-walkthroughs.md) |
| C3 | [`HomeIcons.kt` hard-coded size/colour and remaining `BoardIcons.kt` cleanup](../../specs/classroom-essentials.md#sprint-4-carry-overs-and-icon-cleanup) | [S5-03](S5-03-designsystem-patterns-icons-tokens.md), [S5-07](S5-07-board-background-picker-and-page-jump.md), [S5-08](S5-08-settings-screen-and-home-icons.md) |

## Rules for every task

- Do not start coding until [classroom-essentials.md](../../specs/classroom-essentials.md) and its open questions are approved by the product owner.
- Tests go in the module's `src/test` or `src/androidTest`, owned by A7; the builder writes them on the same branch and A7 reviews.
- Keep PRs under ~400 changed lines; split multi-module or larger tasks into small PRs.
- Use the connected physical `SM-M526B` (`RFCR91BNLAF`) for device runs. Do **not** boot emulators without explicit PO authorization.
- `feature:*` modules never import `core:ink`, `core:data` or other `feature:*` modules; `core:model` and `core:domain` stay pure Kotlin.
- Run `./gradlew check` (and relevant connected tests / benchmarks) before requesting review.

## Not covered by these roles

- **A9** reviews `S5-10`'s `FileProvider` configuration, exported PDF path sanitization and cache pruning policy.
- **A10** updates module READMEs (`feature:share`, `feature:settings`, `core:ink`, `core:designsystem`) and `docs/glossary.md` after each merge.
- **`#63`** (physical active-stylus tablet check, optional projector check and reference device models) stays separate and waits on hardware and PO decision.
