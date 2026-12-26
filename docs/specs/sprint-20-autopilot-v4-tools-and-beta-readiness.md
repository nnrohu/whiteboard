# Sprint 20 — Autopilot v4, `backend/tools/` SymPy Solver & Play Beta Readiness (`v0.12.0`)

- Status: **Approved by the product owner, 2026-12-26 (`a+b+c`)**
- Owner: product owner (drafted by A0 / A4 / A5 / A7 / A8 / A9 / A10)
- Sprint: 20 (targeting signed **`v0.12.0`**, `versionCode = 11`)
- Governing ADRs: [ADR 0002](../adr/0002-canvas-ops-as-single-write-path.md), [ADR 0003](../adr/0003-ai-only-via-backend.md), [ADR 0005](../adr/0005-python-fastapi-backend.md), [ADR 0017](../adr/0017-autopilot-v1-gemini-gateway-and-agent-tools.md), [ADR 0018](../adr/0018-ai-group-undo-redo-and-attribution.md), [ADR 0019](../adr/0019-agent-tools-1-1-temp-page-id-and-draft-selection.md), [ADR 0020](../adr/0020-sympy-math-solver-and-backend-tools.md)
- `canvas-ops` contract: **no change** (`1.6`).
- `agent-tools` contract: **no change** (`1.1`).
- Room schema: **no migrations**.
- Android permissions: **no change** (exact 6 allow-listed permissions from ADR 0015 & ADR 0016).
- New Python dependency (backend only): `sympy >= 1.14.0` (BSD-3-Clause, PyPI `sympy`).

## User goal

Combine three complementary improvements before wider teacher beta testing:

1. **Autopilot v4 teacher UX polish (A):** Replace raw `p_...` page IDs on non-active existing pages with human-readable labels (`"Page 2: <title>"`), add one-tap starter prompt chips (pre-fill only, no auto-send), add **`Regenerate`** / **Retry** preserving the teacher's prompt, and return the teacher directly to the first newly created page when **`Accept & apply`** creates pages.
2. **Deterministic SymPy maths solver in `backend/tools/` (B):** Deliver the planned `backend/tools/` package using AST-whitelisted SymPy (`>= 1.14.0`), wire `POST /v1/tools/math/solve` and verified worked math examples into `backend/agent-gateway/`, and add the pure-Kotlin `MathSolver` port + `FakeMathSolver` in `core:domain` / `core:testing`.
3. **Play Store beta & `v1.0` readiness (C):** Audit launcher icon status honestly (exporting a `DRAFT` branded `512 × 512` PNG preview without silently replacing the app launcher icon), finalize Play listing/asset docs and an Internal Testing submission guide, sync `threat-model.md` (`T12`) & `teacher-beta-checklist.md` to `v0.12.0`, refresh `baseline-prof.txt` / `startup-prof.txt` on `SM-M526B` once connected, and ship signed `v0.12.0`.

## Acceptance criteria

- [ ] `backend/tools/` passes `ruff`, `mypy` strict, and `pytest` covering `evaluate`, `simplify`, `solve`, `differentiate`, `integrate`, LaTeX output, and rejection of unsafe inputs (`__import__`, huge exponents, >200 chars, >64 AST nodes).
- [ ] `backend/agent-gateway/` exposes JWT-protected, rate-limited `POST /v1/tools/math/solve` with zero raw expression logging, uses SymPy in `MockLlmProvider` worked-math drafts, and passes `ruff`, `mypy` strict, `pytest`, and `CI/Backend`.
- [ ] `core:domain` exposes pure-Kotlin `MathSolver` (`MathOperation`, `MathSolveRequest`, `MathSolveResult`) and `core:testing` provides `FakeMathSolver` with unit tests.
- [ ] `feature:autopilot` shows human-readable labels for non-active existing pages (`Page N` / `Page N: <title>`), accessible `>= 48 dp` starter prompt chips (pre-fill only), `Regenerate` / `Retry`, and jumps to the first newly created page after `Accept & apply`; unit, a11y, and light/dark Roborazzi checks pass.
- [ ] Play Store docs (`play-store-assets.md`, `play-store-listing.md`, `play-internal-testing-guide.md`, `teacher-beta-checklist.md`, `threat-model.md`) accurately reflect `v0.12.0`, `T12` (SymPy AST guardrails), and remaining human-owned steps (launcher branding approval, `1024 × 500` graphic, hosted privacy URL, Data safety form, `S12-09`–`S20-09`, `#63`).
- [ ] `OfflineV12AutopilotPolishE2eTest` passes on `Pixel_Tablet`, `Api24_Tablet`, and `SM-M526B`; `baseline-prof.txt` / `startup-prof.txt` refresh + `StartupBenchmark` + release APK/manifest/secret audit pass; signed `v0.12.0` (`versionCode = 11`) is published on GitHub Releases.

## Out of scope / requires human input

- Silently replacing the Android app's launcher icon (left untouched pending user approval; current `ic_launcher_*.xml` is the default Android Studio green robot template).
- Creating the `1024 × 500` marketing feature graphic, hosting the public HTTPS privacy policy URL, filling Play Console Data safety / IARC forms, or uploading to Play Console.
- Live Cloud Run deployment / Secret Manager / teacher OIDC accounts.
- `S12-09`–`S19-08` manual walkthroughs and `#63` active-stylus / projector hardware checks.
