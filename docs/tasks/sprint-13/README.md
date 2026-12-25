# Sprint 13: Offline Classroom v0.5 (`v0.5.0`)

Tasks for the proposed spec [docs/specs/offline-classroom-v5.md](../specs/offline-classroom-v5.md).
Status: **Approved by the product owner, 2026-12-25.**
Roles: A0, A1, A2, A3, A5, A6, A7, A8, A9.

## Order

| Wave | Task | Role | Depends on |
| --- | --- | --- | --- |
| 1. Icons, ports & renderer | [S13-01](S13-01-designsystem-equation-icon.md): `core:designsystem`: `ChalkmateIcons.Equation` icon & token test | A1 Design system | Spec approval |
| 1. Icons, ports & renderer | [S13-02](S13-02-domain-equations-mdd-stream.md): `core:model` + `core:domain`: `EquationFormatter`, `AddEquationUseCase`, `UpdateEquationUseCase`, `HandwritingModelState.Checking`, `Exception` catch, `PdfPageStreamImporter` | A0 Architect | Spec approval |
| 1. Icons, ports & renderer | [S13-03](S13-03-ink-equation-renderer.md): `core:ink`: `NonStrokeElementRenderer` rendering for `Element.Equation` via `core:model`'s `EquationFormatter` (Board/Present/PDF/PNG) | A2 Canvas & ink | S13-02 |
| 2. Data & SDK hardening | [S13-04](S13-04-recognition-cache-and-androidtest.md): `core:recognition`: `Checking` state, in-memory `isModelDownloaded` cache, `MlKitRecognitionInstrumentedTest` | A3 / A7 | S13-02 |
| 2. Data & SDK hardening | [S13-05](S13-05-data-backup-tags-v2.md): `core:data`: strict `kotlinx.serialization` `BackupManifest` (`v1`/`v2`), export/import normalized Home tags | A6 / A9 | Spec approval |
| 2. Data & SDK hardening | [S13-06](S13-06-app-pdf-streaming-and-uri-guard.md): `app`: `PdfPageStreamImporter` 1-page streaming + reject self `FileProvider` authority (PR `#226` A9 notes) | A9 / A6 | S13-02 |
| 3. Features | [S13-07](S13-07-settings-board-mdd-checking-ui.md): `feature:settings` + `feature:board`: `"Checking…"` / `"Checking language model…"` UX & tests | A5 / A1 | S13-02, S13-04 |
| 3. Features | [S13-08](S13-08-board-equation-tool-and-dialog.md): `feature:board`: Equation toolbar action, accessible LaTeX editor + live preview + quick chips, edit via lasso | A5 / A1 | S13-01, S13-02, S13-03 |
| 4. QA & review | [S13-09](S13-09-e2e-matrix-and-review.md): `OfflineV5E2eTest`, `SM-M526B` + `StartupBenchmark`, `core:recognition` androidTest, `Pixel_Tablet` / `Api24_Tablet`, `sprint-13-review.md` | A7 / A9 | S13-04, S13-05, S13-06, S13-07, S13-08 |
| 5. Checklist & release | [S13-10](S13-10-manual-checklist-and-release-v0-5-0.md): `S13-10-results.md` (`PENDING MANUAL`) + bump to `v0.5.0` (`versionCode = 4`) signed release | A7 / A8 | S13-09 |

## Spec coverage

| Item | Spec | Tasks |
| --- | --- | --- |
| EQ1 | [Offline equation blocks & renderer](../specs/offline-classroom-v5.md#equation-blocks-eq1-coreink--featureboard) | S13-01, S13-02, S13-03, S13-08, S13-09, S13-10 |
| TB1 | [Home tags in `.chalkmate` ZIP backups](../specs/offline-classroom-v5.md#home-tags-in-chalkmate-backups-tb1-coredata) | S13-05, S13-09, S13-10 |
| HR3 | [Cold ML Kit check UX & error hardening](../specs/offline-classroom-v5.md#cold-ml-kit-mdd-check--error-hardening-hr3-coredomain-corerecognition-featuresettings-featureboard) | S13-02, S13-04, S13-07, S13-09, S13-10 |
| PI2 | [`AppPdfPageImporter` A9 hardening](../specs/offline-classroom-v5.md#apppdfpageimporter-a9-hardening-pi2-coredomain-app) | S13-02, S13-06, S13-09 |

## Rules

- **Zero `canvas-ops` contract bump** (stays `1.6`); **zero Room schema migrations**; **zero new dependencies**.
- Release manifest allows **only** the 6 approved permissions from `ADR 0015` + `ADR 0016`.
- Every PR verified with CI green before squash-merge; `Pixel_Tablet` and `Api24_Tablet` shut down cleanly after `S13-09`.
- `S12-09` manual checklist and `#63` hardware checks remain separate and open.
