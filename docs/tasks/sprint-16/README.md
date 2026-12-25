# Sprint 16: Offline Classroom v0.8 (`v0.8.0`)

Tasks for the approved spec [docs/specs/offline-classroom-v8.md](../../specs/offline-classroom-v8.md).
Status: **Approved by the product owner, 2026-12-25.**
Roles: A0, A1, A5, A6, A7, A8, A9, A10.

## Order

| Wave | Task | Role | Depends on |
| --- | --- | --- | --- |
| 1. Shared UI, port & docs | [S16-01](S16-01-core-ui-cached-thumbnail-preview.md): `core:ui`: shared `CachedThumbnailPreview` | A1 Design system | Spec approval |
| 1. Shared UI, port & docs | [S16-02](S16-02-domain-preview-cache-manager.md): `core:domain` + `core:testing`: `PreviewCacheManager` port + fake | A0 Architect | Spec approval |
| 1. Shared UI, port & docs | [S16-03](S16-03-docs-security-beta-play-assets.md): `threat-model.md`, `teacher-beta-checklist.md`, `play-store-assets.md` | A9 / A10 | Spec approval |
| 2. App cache & backup | [S16-04](S16-04-app-cache-manager-and-backup-hardening.md): `app/`: `AppPreviewCacheManager`, `allowBackup="false"`, XML exclude rules | A6 / A9 | S16-02 |
| 3. Feature UX | [S16-05](S16-05-home-board-present-thumbnails-and-keys.md): `feature:home`, `feature:board`, `feature:present`: shared thumbnails (`PG2`) + clicker keys (`PR4`) | A5 / A1 | S16-01 |
| 3. Feature UX | [S16-06](S16-06-settings-cache-control-and-version.md): `feature:settings` + `app/`: storage cache clear + version row (`ST4`) | A5 | S16-02, S16-04 |
| 4. QA & review | [S16-07](S16-07-e2e-matrix-and-review.md): `OfflineV8E2eTest`, `SM-M526B` + `StartupBenchmark`, API 24/36 matrix, `sprint-16-review.md` | A7 / A9 | S16-03, S16-05, S16-06 |
| 5. Checklist & release | [S16-08](S16-08-manual-checklist-and-release-v0-8-0.md): `S16-08-results.md` (`PENDING MANUAL`) + bump to `v0.8.0` (`versionCode = 7`) signed release | A7 / A8 | S16-07 |

## Spec coverage

| Item | Spec | Tasks |
| --- | --- | --- |
| PG2 | [Shared `core:ui` thumbnail preview & Present `"Pages"` thumbnails](../../specs/offline-classroom-v8.md#shared-coreui-thumbnail-preview--present-pages-thumbnails-pg2) | S16-01, S16-05, S16-07, S16-08 |
| PR4 | [Present keyboard & slide-clicker navigation](../../specs/offline-classroom-v8.md#present-keyboard--slide-clicker-navigation-pr4) | S16-05, S16-07, S16-08 |
| ST4 | [Settings version label & dry-page preview cache control](../../specs/offline-classroom-v8.md#settings-version-label--dry-page-preview-cache-control-st4) | S16-02, S16-04, S16-06, S16-07, S16-08 |
| DOC2 | [Cloud-backup hardening, security/beta doc sync & Play Store asset kit](../../specs/offline-classroom-v8.md#cloud-backup-hardening-securitybeta-doc-sync--play-store-asset-kit-doc2) | S16-03, S16-04, S16-07 |

## Rules

- **Zero `canvas-ops` contract bump** (stays `1.6`); **zero Room schema migrations**; **zero new dependencies**.
- Release manifest allows **only** the 6 approved permissions from `ADR 0015` + `ADR 0016`.
- Every PR verified with CI green before squash-merge; `Pixel_Tablet` and `Api24_Tablet` shut down cleanly after `S16-07`.
- `S12-09`–`S15-08` manual checklists and `#63` hardware checks remain separate and open.
