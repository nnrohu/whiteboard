# Sprint 15: Offline Classroom v0.7 (`v0.7.0`)

Tasks for the approved spec [docs/specs/offline-classroom-v7.md](../../specs/offline-classroom-v7.md).
Status: **Approved by the product owner, 2026-12-25.**
Roles: A0, A1, A2, A5, A6, A7, A8, A9, A10.

## Order

| Wave | Task | Role | Depends on |
| --- | --- | --- | --- |
| 1. Icons, port & docs | [S15-01](S15-01-designsystem-arrange-and-rotate-icons.md): `core:designsystem`: circular `RotateLeft`/`RotateRight` + `Arrange` icon | A1 Design system | Spec approval |
| 1. Icons, port & docs | [S15-02](S15-02-domain-page-thumbnail-provider.md): `core:domain` + `core:testing`: `PageThumbnailProvider` port + fake | A0 Architect | Spec approval |
| 1. Icons, port & docs | [S15-03](S15-03-docs-changelog-readme-play-listing.md): `CHANGELOG.md`, `README.md`, `docs/release/play-store-listing.md` | A10 / A9 | Spec approval |
| 2. Cache & wiring | [S15-04](S15-04-ink-app-page-thumbnail-provider.md): `core:ink` + `app`: implement & bind `PageThumbnailProvider` | A2 / A6 | S15-02 |
| 3. Board UX | [S15-05](S15-05-board-arrange-menu-and-page-thumbnails.md): `feature:board`: compact `"Arrange"` menu + `"Pages"` sheet thumbnails | A5 / A1 | S15-01, S15-02, S15-04 |
| 4. Baseline profile | [S15-06](S15-06-regenerate-baseline-profile.md): regenerate `baseline-prof.txt` & `startup-prof.txt` | A7 / A2 | S15-05 |
| 5. QA & review | [S15-07](S15-07-e2e-matrix-and-review.md): `OfflineV7E2eTest`, `SM-M526B` + `StartupBenchmark`, API 24/36 matrix, `sprint-15-review.md` | A7 / A9 | S15-03, S15-06 |
| 6. Checklist & release | [S15-08](S15-08-manual-checklist-and-release-v0-7-0.md): `S15-08-results.md` (`PENDING MANUAL`) + bump to `v0.7.0` (`versionCode = 6`) signed release | A7 / A8 | S15-07 |

## Spec coverage

| Item | Spec | Tasks |
| --- | --- | --- |
| LS7 | [Compact `"Arrange"` menu & rotation icons](../../specs/offline-classroom-v7.md#compact-arrange-menu--rotation-icons-ls7-coredesignsystem--featureboard) | S15-01, S15-05, S15-07, S15-08 |
| PG1 | [Page thumbnail previews in `"Pages"` sheet](../../specs/offline-classroom-v7.md#page-thumbnail-previews-in-pages-sheet-pg1-coredomain--coreink--app--featureboard) | S15-02, S15-04, S15-05, S15-07, S15-08 |
| BP1 | [Baseline Profile refresh](../../specs/offline-classroom-v7.md#baseline-profile-refresh-bp1-baselineprofile--appsrcmaingeneratedbaselineprofiles) | S15-06, S15-07 |
| DOC1 | [Docs & Play Store readiness](../../specs/offline-classroom-v7.md#docs--play-store-readiness-doc1-changelogmd-readmemd-docsreleaseplay-store-listingmd) | S15-03, S15-07 |

## Rules

- **Zero `canvas-ops` contract bump** (stays `1.6`); **zero Room schema migrations**; **zero new dependencies**.
- Release manifest allows **only** the 6 approved permissions from `ADR 0015` + `ADR 0016`.
- Every PR verified with CI green before squash-merge; `Pixel_Tablet` and `Api24_Tablet` shut down cleanly after `S15-07`.
- `S12-09`, `S13-10`, `S14-09` manual checklists and `#63` hardware checks remain separate and open.
