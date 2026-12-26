# Sprint 22: Live SymPy Math Solver & Offline Classroom Tools (`v0.14.0`)

Tasks for [docs/specs/sprint-22-math-solver-and-classroom-tools.md](../../specs/sprint-22-math-solver-and-classroom-tools.md).
Status: **Approved by the product owner, 2026-12-26 (`a+c`).**

## Order

| Wave | Task | Role | Depends on |
| --- | --- | --- | --- |
| 1 | `S22-01`: Sprint 22 spec and `docs/tasks/sprint-22/README.md` | A0 / A9 | Approved |
| 2 | `S22-02`: `KtorMathSolver` (`core:network`) + Hilt binding (`app`) + `KtorMathSolverTest` | A4 / A9 | S22-01 |
| 3 | `S22-03`: Wire deterministic SymPy verification into `GeminiLlmProvider` (`backend/agent-gateway/`) + `pytest` + deploy live | A4 / A9 | S22-01 |
| 4 | `S22-04`: `Solve / Simplify` UI inside Equation dialog (`feature:board`) + undoable insert + light/dark Roborazzi & a11y | A5 / A1 | S22-02 |
| 5 | `S22-05`: Offline **Math & Science Diagram inserts** (`Coordinate axes`, `Number line`, `3×3 Table`) in `core:domain` + `feature:board` + Roborazzi & a11y | A5 / A1 | S22-01 |
| 6 | `S22-06`: Offline **Line/Arrow angle snapping (`0° / 15° / 45° / 90°`)** + **Page quick-search / filter** in `"Pages"` sheet (`feature:board`) + tests | A5 / A1 | S22-01 |
| 7 | `S22-07`: `OfflineV13MathSolverAndToolsE2eTest`, 3-target matrices (`Pixel_Tablet`, `SM-M526B`, `Api24_Tablet`), live `Solve` check, release APK audit, `sprint-22-review.md` | A0 / A7 / A9 | S22-03–S22-06 |
| 8 | `S22-08`: `S22-08-results.md` (`PENDING MANUAL`), bump `0.14.0` (`versionCode = 13`), signed GitHub Release `v0.14.0` | A7 / A8 | S22-07 |

## Rules

- `canvas-ops` stays `1.6`; `agent-tools` stays `1.1`; zero Room schema migrations; zero new dependencies.
- Exact 6 allow-listed release permissions (`ADR 0015` + `ADR 0016`), `android:allowBackup="false"`, `testpdfprovider = 0`, zero API keys/SymPy in APK.
- Leave `sarkariai-*` services untouched and never commit/revert user's unstaged `backend/agent-gateway/.env.example`.
