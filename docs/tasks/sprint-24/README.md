# Sprint 24: Geometry Box Finish, Offline STEM Library & Hygiene (`v0.16.0`)

Tasks for [docs/specs/sprint-24-stem-library-and-geometry.md](../../specs/sprint-24-stem-library-and-geometry.md).
Status: **Approved by the product owner, 2026-12-29.**

## Order

Each task is scoped to stay **single-concern and under ~400 non-generated lines** to pass `PR Hygiene` cleanly.

| Wave | Task | Scope / Module | Role | Depends on |
| --- | --- | --- | --- | --- |
| 1 | `S24-01`: Sprint 24 spec and `docs/tasks/sprint-24/README.md` | `docs` | A0 / A10 | Approved |
| 2 | `S24-02`: `deploy-lightsail.sh` bounded `15 s` `/healthz` retry loop | `gateway` | A8 / A4 | Approved |
| 3 | `S24-03`: Remove `@Suppress("LongParameterList")` via parameter specs (split `core:domain` & `core:ink` if > 400 lines) | `domain` / `ink` | A0 / A2 | Approved |
| 4 | `S24-04`: Pure-Kotlin `SetSquareState` (`45°` / `30°–60°`), math & `commitSetSquareTriangle` + unit tests | `domain` | A0 | Approved |
| 5 | `S24-05`: Interactive `Set Square` overlay in `InkGeometryOverlay` + math/UI tests | `ink` | A2 | S24-04 |
| 6 | `S24-06`: Wire `Set Square` into floating **Geometry Box** tray + light/dark Roborazzi & a11y | `board` | A2 / A5 | S24-05 |
| 7 | `S24-07`: Pure-Kotlin `FlipSelectionUseCase` + `Flip H` / `Flip V` in selection bar & compact `"Arrange"` menu + tests/Roborazzi/a11y (split `domain` & `board` PRs if > 400 lines) | `domain`, `board` | A0 / A2 / A5 | Approved |
| 8 | `S24-08`: Curated offline **Formula Reference Library** (100–150 Maths/Physics/Chemistry cards) in `core:domain` + unit tests | `domain` | A0 | Approved |
| 9 | `S24-09`: Searchable **Formulas** sheet in `feature:board` (`Insert formula` + `Solve with SymPy` pre-fill, zero auto-send) + light/dark Roborazzi & a11y | `board` | A2 / A5 | S24-08 |
| 10 | `S24-10`: Expand `ClassroomDiagramKind` / `InsertClassroomDiagramUseCase` (3 → 15+ offline diagrams) + unit tests | `domain` | A0 | Approved |
| 11 | `S24-11`: Categorized **Diagrams** picker in `feature:board` + light/dark Roborazzi & a11y | `board` | A2 / A5 | S24-10 |
| 12 | `S24-12`: `OfflineV15StemLibraryAndSetSquareE2eTest`, 3-target matrices (`SM-M526B`, `Pixel_Tablet`, `Api24_Tablet`), release APK/manifest/secret audit, glossary & module README sync, `sprint-24-review.md` | `e2e` / `docs` | A0 / A7 / A9 / A10 | S24-02–S24-11 |
| 13 | `S24-13`: `S24-13-results.md` (with real USB `SM-M526B` manual/TalkBack observations; untested items `PENDING MANUAL`), bump `0.16.0` (`versionCode = 15`), signed GitHub Release `v0.16.0` | `release` | A7 / A8 | S24-12 |

## Rules

- **PR hygiene:** Every PR uses a single-scope Conventional Commit title, keeps all template headings intact (`What changed`, `Architecture impact`, `References`, `Skills updated`, `Dependency proposal`, `How I tested`, `Screenshots`, `Checklist`), cites public HTTPS official doc URLs under `References` (never `kb://`), and stays under ~400 non-generated lines.
- **Contracts & security:** `canvas-ops` stays `1.6`; `agent-tools` stays `1.1`; zero Room schema migrations; zero new Android dependencies; exact 6 allow-listed release permissions (`ADR 0015` + `ADR 0016`); `android:allowBackup="false"`; `testpdfprovider = 0`; zero API keys/SymPy in APK.
- **Host hygiene:** Leave `sarkariai-*` services untouched and never commit/revert user's unstaged `backend/agent-gateway/.env.example`.
