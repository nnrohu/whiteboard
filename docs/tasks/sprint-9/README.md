# Sprint 9: offline beta readiness and Home polish

Tasks for the approved spec [docs/specs/beta-readiness-and-home-polish.md](../../specs/beta-readiness-and-home-polish.md)
(approved by the product owner on 2026-12-24). A task starts only when everything it depends on is
merged. Roles: A0, A1, A2, A5, A7, A8 and A9.

## Order

| Wave | Task | Role | Depends on |
| --- | --- | --- | --- |
| 1. Ports & tokens | [S9-01](S9-01-designsystem-template-icon-tokens.md): designsystem: template icon and thumbnail dimension tokens | A1 Design system | Spec approval |
| 1. Ports & tokens | [S9-02](S9-02-domain-templates-duplicate-thumbnails.md): domain: `BoardTemplate`, `CreateBoardFromTemplateUseCase`, `DuplicateBoardUseCase`, `BoardThumbnailProvider` | A0 Architect | Spec approval |
| 2. Core & fakes | [S9-03](S9-03-testing-template-duplicate-thumbnail-fakes.md): testing: `FakeBoardThumbnailProvider` and template/duplicate fixtures | A7 QA | S9-02 |
| 2. Core & fakes | [S9-04](S9-04-ink-read-only-thumbnail-lookup.md): ink: read-only `DryPageDiskCache` latest thumbnail lookup | A2 Canvas and ink | S9-02 |
| 3. UI & wiring | [S9-05](S9-05-home-thumbnails-templates-duplicate.md): home: board thumbnails, Templates sheet, and Duplicate board action | A5 / A1 | S9-01, S9-02, S9-03 |
| 3. UI & wiring | [S9-06](S9-06-app-thumbnail-provider-and-hilt.md): app: LRU `AppBoardThumbnailProvider` (`<= 320 x 180`) and Hilt binding | A0 Architect (A9 review) | S9-04, S9-05 |
| 4. Release & QA | [S9-07](S9-07-release-r8-audit-and-beta-checklist.md): release: R8 minified build verification and teacher-beta checklist | A8 / A9 | S9-06 |
| 4. Release & QA | [S9-08](S9-08-e2e-beta-polish-and-startup-benchmark.md): tests: `HomePolishE2eTest` and `StartupBenchmark` (50-board thumbnails) | A7 QA | S9-06 |
| 4. Release & QA | [S9-09](S9-09-api-24-36-matrix-and-review.md): tests: `Pixel_Tablet` / `Api24_Tablet` matrix and Sprint 9 review | A7 QA | S9-07, S9-08 |
| 4. Release & QA | [S9-10](S9-10-manual-talkback-checklist.md): manual: TalkBack checklist carry-overs + Sprint 9 flows | A7 QA (manual) | S9-06 |

## Spec coverage

| Item | Spec | Tasks |
| --- | --- | --- |
| HT1 | [Home cached 16:9 board thumbnails](../../specs/beta-readiness-and-home-polish.md#home-thumbnails-ht1) | S9-01, S9-02, S9-03, S9-04, S9-05, S9-06, S9-08 |
| TP1 | [Starter board templates](../../specs/beta-readiness-and-home-polish.md#starter-board-templates-tp1) | S9-01, S9-02, S9-03, S9-05, S9-08 |
| BD1 | [Duplicate board](../../specs/beta-readiness-and-home-polish.md#duplicate-board-bd1) | S9-02, S9-03, S9-05, S9-08 |
| RB1 | [Minified R8 release smoke & beta checklist](../../specs/beta-readiness-and-home-polish.md#release-readiness-security--verification-rb1-s1-x1-v1) | S9-07 |
| S1 | [Zero `INTERNET`/storage perms](../../specs/beta-readiness-and-home-polish.md#release-readiness-security--verification-rb1-s1-x1-v1) | S9-06, S9-07 |
| X1 | [48 dp targets, TalkBack, light/dark screenshots + a11y](../../specs/beta-readiness-and-home-polish.md#release-readiness-security--verification-rb1-s1-x1-v1) | S9-01, S9-05, S9-10 |
| V1 | [E2E, benchmarks, API 24/36 regression, manual checklist](../../specs/beta-readiness-and-home-polish.md#release-readiness-security--verification-rb1-s1-x1-v1) | S9-08, S9-09, S9-10 |

## Rules

- Zero new dependencies; zero `INTERNET` or broad storage permissions; zero contract/Room bumps.
- Every PR verified with CI green before squash-merge.
- `Api24_Tablet` and `Pixel_Tablet` shut down cleanly after `S9-09`.
- `#63` remains separate and open.
