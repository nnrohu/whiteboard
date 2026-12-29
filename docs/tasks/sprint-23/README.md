# Sprint 23: Interactive Geometry Toolbox, Math Solver v2 & Reliability (`v0.15.0`)

Tasks for [docs/specs/sprint-23-geometry-toolbox.md](../../specs/sprint-23-geometry-toolbox.md).
Status: **Approved by the product owner, 2026-12-29 (`G+B+C`).**

## Order

| Wave | Task | Role | Depends on |
| --- | --- | --- | --- |
| 1 | `S23-01`: Sprint 23 spec and `docs/tasks/sprint-23/README.md` | A0 / A9 | Approved |
| 2 | `S23-02`: Pure-Kotlin `GeometryToolbox` models, math, and `CommitGeometry*` use cases (`core:domain`) + unit tests | A1 / A5 | S23-01 |
| 3 | `S23-03`: Interactive **Ruler / Protractor (180°) / Perigon (360°) / Compass** overlay & gestures (`core:ink`) + `androidTest` | A3 / A5 | S23-02 |
| 4 | `S23-04`: Floating **Geometry Box** tray, `Shapes` menu entry, `BoardViewModel` wiring (`feature:board`) + light/dark Roborazzi & a11y | A5 / A1 | S23-03 |
| 5 | `S23-05`: SymPy `factor` & `expand` (`backend/tools/` + `backend/agent-gateway/`) + live Lightsail deploy + `core:domain`/`core:network` enum wiring | A4 / A9 | S23-01 |
| 6 | `S23-06`: Equation solver `Factor`/`Expand` chips, **`Use as input`**, and **`Ask Autopilot to explain`** handoff (`feature:board`, `feature:autopilot`, `app`) + Roborazzi & a11y | A5 / A1 | S23-05 |
| 7 | `S23-07`: Reliability hardening — `InkPresentSurfaceTest` bounded polling + `MainActivityUiConfigurationTest` OEM theme-switch wait | A7 / A3 | S23-01 |
| 8 | `S23-08`: `OfflineV14GeometryToolboxE2eTest`, multi-target matrices (`Pixel_Tablet`, `Api24_Tablet`, + physical device if attached), release APK audit, `sprint-23-review.md` | A0 / A7 / A9 | S23-04, S23-06, S23-07 |
| 9 | `S23-09`: `S23-09-results.md` (`PENDING MANUAL`), bump `0.15.0` (`versionCode = 14`), signed GitHub Release `v0.15.0` | A7 / A8 | S23-08 |

## Rules

- `canvas-ops` stays `1.6`; `agent-tools` stays `1.1`; zero Room schema migrations; zero new Android dependencies.
- Exact 6 allow-listed release permissions (`ADR 0015` + `ADR 0016`), `android:allowBackup="false"`, `testpdfprovider = 0`, zero API keys/SymPy in APK.
- Leave `sarkariai-*` services untouched and never commit/revert user's unstaged `backend/agent-gateway/.env.example`.
