# Sprint 25: Function Graph Plotter & Scientific Calculator (`v0.17.0`)

Tasks for [docs/specs/sprint-25-graph-plotter-and-calculator.md](../../specs/sprint-25-graph-plotter-and-calculator.md).
Status: **Approved by the product owner (Option B — zero new dependencies), 2026-12-29.**

## Order

Each task is scoped to stay **single-concern and under ~400 non-generated lines** to pass `PR Hygiene` cleanly.

| Wave | Task | Scope / Module | Role | Depends on |
| --- | --- | --- | --- | --- |
| 1 | `S25-01`: Sprint 25 spec and `docs/tasks/sprint-25/README.md` | `docs` | A0 / A10 | Approved |
| 2 | `S25-02`: Pure-Kotlin `MathExpressionEvaluator` (bounded AST, `DEG`/`RAD`, free-param extraction) + unit tests | `domain` | A0 | S25-01 |
| 3 | `S25-03`: Pure-Kotlin `GraphPlotterState`, `GraphPlotterMath` (discontinuity split, 3 curves) & `CommitGraphPlotUseCase` + unit tests | `domain` | A0 | S25-02 |
| 4 | `S25-04`: Pure-Kotlin `CalculatorState` / `CalculatorEngine` (`Ans`, `DEG`/`RAD`, 5-entry tape) + unit tests | `domain` | A0 | S25-02 |
| 5 | `S25-05`: `GraphPlotterDialog` (`Canvas` preview, `a`/`b`/`c` sliders, presets, domain, `Insert graph`, `Solve with SymPy` pre-fill) + a11y + Roborazzi | `board` | A2 / A5 | S25-03 |
| 6 | `S25-06`: `FloatingCalculatorCard` (draggable tablet card / docked phone dialog, `Insert result`) + a11y + Roborazzi | `board` | A2 / A5 | S25-04 |
| 7 | `S25-07`: Wire `Graph` & `Calculator` entry points into `BoardScreen` / `BoardViewModel` / `BoardHiltModule` + ViewModel tests | `board` | A2 / A5 | S25-05, S25-06 |
| 8 | `S25-08`: `OfflineV16GraphPlotterAndCalculatorE2eTest`, **full** `:e2e` sweep + 3-target matrix (`SM-M526B`, `Pixel_Tablet`, `Api24_Tablet`), release APK/DEX audit, glossary & README sync, `sprint-25-review.md` | `e2e` | A0 / A7 / A9 / A10 | S25-07 |
| 9 | `S25-09`: `S25-09-results.md` (`PENDING MANUAL` for human/TalkBack checks), bump `0.17.0` (`versionCode = 16`), signed GitHub Release `v0.17.0` | `release` | A7 / A8 | S25-08 |

## Rules

- **PR hygiene:** Every PR uses a single-scope Conventional Commit title, keeps all template headings intact (`What changed`, `Architecture impact`, `References`, `Skills updated`, `Dependency proposal`, `How I tested`, `Screenshots`, `Checklist`), cites public HTTPS official doc URLs under `References` (never `kb://`), and stays under ~400 non-generated lines.
- **Contracts & security:** `canvas-ops` stays `1.6`; `agent-tools` stays `1.1`; zero Room schema migrations; zero new Android dependencies; exact 6 allow-listed release permissions (`ADR 0015` + `ADR 0016`); `android:allowBackup="false"`; `testpdfprovider = 0`; zero API keys/SymPy in APK.
- **Host hygiene:** Leave `sarkariai-*` services untouched and never commit/revert user's unstaged `backend/agent-gateway/.env.example`.
