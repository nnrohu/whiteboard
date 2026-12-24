# Sprint 11: offline classroom v0.3 (Ink-to-Shape snap, Present tools, Home tags)

Tasks for the approved spec [docs/specs/offline-classroom-v3.md](../../specs/offline-classroom-v3.md)
(approved by the product owner on 2026-12-24). A task starts only when everything it depends on is
merged. Roles: A0, A1, A2, A5, A6, A7.

## Order

| Wave | Task | Role | Depends on |
| --- | --- | --- | --- |
| 1. Ports & tokens | [S11-01](S11-01-designsystem-snap-tools-tag-icons.md): designsystem: `ShapeSnap`, `PresentTools`, `Spotlight`, `Curtain`, `QuickMarkup`, and `Tag` icons | A1 Design system | Spec approval |
| 1. Ports & tokens | [S11-02](S11-02-domain-shape-snap-and-tags.md): domain: `InkShapeRecognizer`, `SnapSelectionToShapeUseCase`, `boardTags`, `SetBoardTagsUseCase`, `FilterBoardsByTag` | A0 Architect | Spec approval |
| 2. Data & ink | [S11-03](S11-03-data-testing-board-tags.md): data/testing: persist `SessionSettings.boardTags` in `SettingsDataStore` and add fixtures/fakes | A6 / A7 | S11-02 |
| 2. Data & ink | [S11-04](S11-04-ink-present-spotlight-curtain-markup.md): ink: Spotlight, Screen Curtain, and ephemeral Quick Markup overlays in `InkPresentSurface` | A2 Canvas & ink | S11-01 |
| 3. Features | [S11-05](S11-05-board-snap-to-shape.md): board: `"Snap to shape"` action in `LassoSelectionBar` with polite announcements | A5 / A1 | S11-01, S11-02 |
| 3. Features | [S11-06](S11-06-present-tools-panel.md): present: `"Tools"` HUD panel (`Spotlight`, `Curtain`, `Quick markup`, `Clear markup`) | A5 / A1 | S11-01, S11-04 |
| 3. Features | [S11-07](S11-07-home-tags-filter-and-dialog.md): home: tag filter strip, `"Manage tags"` dialog, and card tag chips | A5 / A1 | S11-01, S11-02, S11-03 |
| 4. QA & docs | [S11-08](S11-08-e2e-matrix-and-review.md): tests: `ClassroomV3E2eTest`, `SM-M526B` + `StartupBenchmark`, `Pixel_Tablet` / `Api24_Tablet`, and review | A7 QA | S11-05, S11-06, S11-07 |
| 4. QA & docs | [S11-09](S11-09-manual-talkback-checklist.md): manual: TalkBack checklist carry-overs + Sprint 11 flows | A7 QA (manual) | S11-08 |

## Spec coverage

| Item | Spec | Tasks |
| --- | --- | --- |
| IS1 | [Lasso Ink-to-Shape snap](../../specs/offline-classroom-v3.md#ink-to-shape-snap-is1) | S11-01, S11-02, S11-05, S11-08 |
| PT2 | [Present spotlight, curtain & ephemeral markup](../../specs/offline-classroom-v3.md#present-spotlight-curtain--ephemeral-markup-pt2) | S11-01, S11-04, S11-06, S11-08 |
| HT2 | [Home tags / folders](../../specs/offline-classroom-v3.md#home-tags-ht2) | S11-01, S11-02, S11-03, S11-07, S11-08 |
| S1 | [Zero `INTERNET`/storage perms](../../specs/offline-classroom-v3.md#accessibility-security--verification-s1-x1-v1) | S11-08 |
| X1 | [48 dp targets, TalkBack, light/dark screenshots + a11y](../../specs/offline-classroom-v3.md#accessibility-security--verification-s1-x1-v1) | S11-01, S11-05, S11-06, S11-07, S11-09 |
| V1 | [E2E, benchmarks, API 24/36 regression, manual checklist](../../specs/offline-classroom-v3.md#accessibility-security--verification-s1-x1-v1) | S11-08, S11-09 |

## Rules

- Zero new dependencies; zero `INTERNET` or broad storage permissions; zero contract/Room bumps.
- Every PR verified with CI green before squash-merge.
- `Api24_Tablet` and `Pixel_Tablet` shut down cleanly after `S11-08`.
- `#63` remains separate and open.
