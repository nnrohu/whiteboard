# Sprint 20: Autopilot v4, `backend/tools/` SymPy Solver & Play Beta Readiness (`v0.12.0`)

Tasks for the approved spec [docs/specs/sprint-20-autopilot-v4-tools-and-beta-readiness.md](../../specs/sprint-20-autopilot-v4-tools-and-beta-readiness.md) and [ADR 0020](../../adr/0020-sympy-math-solver-and-backend-tools.md).
Status: **Approved by the product owner, 2026-12-26 (`a+b+c`).**

## Order

| Wave | Task | Role | Depends on |
| --- | --- | --- | --- |
| 1 | `S20-01`: `ADR 0020`, Sprint 20 spec, `docs/tasks/sprint-20/README.md`, update `docs/adr/README.md` & `docs/architecture.md` | A0 / A9 | Approved |
| 2 | `S20-02`: `backend/tools/` (`chalkmate-tools`): AST-whitelisted SymPy (`>=1.14.0`, BSD-3-Clause) solver, `ruff`/`mypy`/`pytest`, update `CI/Backend` | A4 / A9 | S20-01 |
| 3 | `S20-03`: Wire `chalkmate-tools` into `backend/agent-gateway/` (`POST /v1/tools/math/solve`, JWT/rate-limit, `MockLlmProvider` verified worked math, Dockerfile/README) | A4 / A9 | S20-02 |
| 3 | `S20-04`: `core:domain` `MathSolver` port + `core:testing` `FakeMathSolver` + unit tests | A0 / A4 | S20-01 |
| 4 | `S20-05`: `feature:autopilot` + `app` nav wiring: human existing-page labels, starter prompt chips, `Regenerate`/`Retry`, jump to first newly created page, unit/a11y/Roborazzi | A5 / A1 | S20-01 |
| 5 | `S20-06`: Play Store readiness docs (`play-internal-testing-guide.md`, `play-store-assets.md`, `play-store-listing.md`, `teacher-beta-checklist.md`, `threat-model.md` `T12`, draft branded `512 × 512` icon preview noting current template launcher icon) | A8 / A9 / A10 | S20-03, S20-05 |
| 6 | `S20-07`: Add `OfflineV12AutopilotPolishE2eTest`, run `Pixel_Tablet` + `Api24_Tablet` matrices and release APK/manifest/secret audit | A7 / A9 | S20-05 |
| 7 | `S20-08`: Refresh `baseline-prof.txt` / `startup-prof.txt` + `SM-M526B` matrix + `StartupBenchmark` + `sprint-20-review.md` *(requires `SM-M526B` connected)* | A0 / A7 | S20-07 |
| 8 | `S20-09`: `S20-09-results.md` (`PENDING MANUAL`), bump `0.12.0` (`versionCode = 11`), signed GitHub Release `v0.12.0` | A7 / A8 | S20-08 |

## Rules

- `contracts/canvas-ops.schema.json` remains `1.6`; `contracts/agent-tools.schema.json` remains `1.1`; zero Room schema migrations.
- Exact 6 allow-listed release permissions (`ADR 0015` + `ADR 0016`), `android:allowBackup="false"`, `testpdfprovider = 0`, zero API keys or Python/SymPy code in the Android APK.
- Never silently replace the Android launcher icon or fabricate manual QA / Play Console / `#63` results.
