# Sprint 14: Offline Classroom v0.6 (`v0.6.0`)

Tasks for the approved spec [docs/specs/offline-classroom-v6.md](../specs/offline-classroom-v6.md).
Status: **Approved by the product owner, 2026-12-25.**
Roles: A0, A1, A2, A5, A6, A7, A8, A9.

## Order

| Wave | Task | Role | Depends on |
| --- | --- | --- | --- |
| 1. Icons, math/ports & security doc | [S14-01](S14-01-designsystem-insert-rotate-icons.md): `core:designsystem`: `Insert`, `RotateLeft`, `RotateRight`, `RotateReset` icons & token test | A1 Design system | Spec approval |
| 1. Icons, math/ports & security doc | [S14-02](S14-02-domain-rotation-and-pdf-options.md): `core:model` + `core:domain` + `core:testing`: `ElementRotation`, rotated `LassoHitTest`, `RotateSelectionUseCase`, `PdfExportOptions`, `BoardPdfOptionsExporter`, `ExportBoardPdfWithOptionsUseCase`, fake | A0 Architect | Spec approval |
| 1. Icons, math/ports & security doc | [S14-03](S14-03-security-threat-model.md): `docs/security/threat-model.md`: shipped `v0.5.0`/`v0.6.0` MASVS & DPDP threat model | A9 Security | Spec approval |
| 2. Renderer & app wiring | [S14-04](S14-04-ink-rotation-and-pdf-options.md): `core:ink`: rotated element rendering (Board/Present/PDF/PNG) + `InkPdfExporter` options (scope, title header, page numbers) | A2 Canvas & ink | S14-02 |
| 2. Renderer & app wiring | [S14-05](S14-05-app-pdf-options-exporter.md): `app`: `AppBoardPdfExporter` implements `BoardPdfOptionsExporter` + Hilt bindings | A6 / A9 | S14-02, S14-04 |
| 3. Features | [S14-06](S14-06-share-pdf-export-options.md): `feature:share`: scope chips + title header / page number switches + unit/a11y/Roborazzi tests | A5 / A1 | S14-02, S14-05 |
| 3. Features | [S14-07](S14-07-board-insert-menu-and-rotate-ui.md): `feature:board`: compact `"Insert"` menu + `LassoSelectionBar` rotate controls + unit/a11y/Roborazzi tests | A5 / A1 | S14-01, S14-02, S14-04 |
| 4. QA & review | [S14-08](S14-08-e2e-matrix-and-review.md): `OfflineV6E2eTest`, `SM-M526B` + `StartupBenchmark`, `Pixel_Tablet` / `Api24_Tablet`, `sprint-14-review.md` | A7 / A9 | S14-03, S14-05, S14-06, S14-07 |
| 5. Checklist & release | [S14-09](S14-09-manual-checklist-and-release-v0-6-0.md): `S14-09-results.md` (`PENDING MANUAL`) + bump to `v0.6.0` (`versionCode = 5`) signed release | A7 / A8 | S14-08 |

## Spec coverage

| Item | Spec | Tasks |
| --- | --- | --- |
| TB2 | [Board toolbar `"Insert"` menu](../specs/offline-classroom-v6.md#board-toolbar-insert-menu-tb2-coredesignsystem--featureboard) | S14-01, S14-07, S14-08, S14-09 |
| RT1 | [Element rotation rendering & controls](../specs/offline-classroom-v6.md#element-rotation-rt1-coremodel--coredomain--coreink--featureboard) | S14-01, S14-02, S14-04, S14-07, S14-08, S14-09 |
| PDF4 | [Notes PDF export options](../specs/offline-classroom-v6.md#notes-pdf-export-options-pdf4-coredomain--coreink--featureshare--app) | S14-02, S14-04, S14-05, S14-06, S14-08, S14-09 |
| SEC1 | [Security threat model](../specs/offline-classroom-v6.md#security-threat-model-sec1-docssecuritythreat-modelmd) | S14-03, S14-08 |

## Rules

- **Zero `canvas-ops` contract bump** (stays `1.6`); **zero Room schema migrations**; **zero new dependencies**.
- Release manifest allows **only** the 6 approved permissions from `ADR 0015` + `ADR 0016`.
- Every PR verified with CI green before squash-merge; `Pixel_Tablet` and `Api24_Tablet` shut down cleanly after `S14-08`.
- `S12-09`, `S13-10` manual checklists and `#63` hardware checks remain separate and open.
