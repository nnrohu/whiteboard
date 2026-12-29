# Sprint 25 — Interactive Function Graph Plotter & Floating Scientific Calculator (`v0.17.0`)

- Status: **Approved by the product owner (Option B — zero new dependencies), 2026-12-29**
- Owner: product owner (drafted by A0 / A2 / A5 / A7 / A8 / A9 / A10)
- Sprint: 25 (targeting signed **`v0.17.0`**, `versionCode = 16`)
- Governing ADRs: [ADR 0002](../adr/0002-canvas-ops-as-single-write-path.md), [ADR 0003](../adr/0003-ai-only-via-backend.md), [ADR 0017](../adr/0017-autopilot-v1-gemini-gateway-and-agent-tools.md), [ADR 0020](../adr/0020-sympy-math-solver-and-backend-tools.md), [ADR 0021](../adr/0021-default-beta-gateway-and-health-check.md)
- `canvas-ops` contract: **no change** (`1.6`).
- `agent-tools` contract: **no change** (`1.1`).
- Room schema: **no migrations**.
- Android permissions: **no change** (exact 6 allow-listed permissions from ADR 0015 & ADR 0016).
- New Android dependencies: **none** (Option B approved over `com.notkamui.libs:keval:2.1.0` to maintain zero external dependencies and exact `DEG`/`RAD` + SymPy allow-list parity; `exp4j 0.5.1` excluded due to Java 21 requirement incompatible with `minSdk 24`).

## User goal

1. **Shared safe offline math expression evaluator (`core:domain`):**
   - Pure-Kotlin recursive-descent parser and AST evaluator (`MathExpressionEvaluator`) with strict resource bounds mirroring `backend/tools/math_solver.py`:
     - `MAX_LEN = 200`, `MAX_AST_NODES = 128`, `MAX_AST_DEPTH = 16`, `MAX_EXPONENT_ABS = 100.0`.
     - Zero reflection, zero `eval()`, zero network calls.
     - Variables: `x, a, b, c`. Constants: `pi, e`.
     - Operators: `+ - * / ^ %`, unary `+/-`, parentheses `( )`, implicit multiplication disabled or strict explicit grammar (clean unambiguous error messages).
     - Functions: `sin, cos, tan, asin, acos, atan, sqrt, abs, ln, log10, exp, floor, ceil` with explicit `AngleUnit` (`RAD` / `DEG`).
     - Non-finite outputs (`NaN`, `±Infinity`) returned safely as `Double.NaN` so plotters split discontinuities and calculators show a clear error.
2. **Interactive Function Graph Plotter with Parameter Sliders (`core:domain` + `feature:board`):**
   - Up to **3 overlaid functions** (`f(x)`, `g(x)`, `h(x)`) plotted against a shared Cartesian viewport.
   - Auto-detects referenced free parameters (`a, b, c`) and renders live sliders (`-5.0..5.0`) with `>= 48 dp` `-0.5` / `+0.5` step buttons for TalkBack users.
   - Preset chips (`a*sin(b*x + c)`, `a*x^2 + b*x + c`, `a*x + b`, `exp(a*x)`, `a/x`), domain chips (`[-5, 5]`, `[-10, 10]`, `[-2π, 2π]`), and `DEG`/`RAD` toggle.
   - Discontinuity / asymptote splitting (`|Δy|` threshold relative to y-range) so `tan(x)` and `1/x` never draw spurious vertical spikes.
   - Live Compose `Canvas` preview inside `GraphPlotterDialog` (keeps `core:ink` strictly scoped to `androidx.ink`).
   - **`Insert graph`** stamps Cartesian axes, ticks, numeric labels, smooth polyline `Element.Stroke` curves, and optional equation legend in **one atomic undoable `GroupId`** clamped inside `1600×900` (`canvas-ops` `1.6`).
   - **`Solve with SymPy`** pre-fills `EquationElementDialog` with the active series expression (zero auto-send).
3. **Floating Offline Scientific Calculator (`core:domain` + `feature:board`):**
   - Reuses `MathExpressionEvaluator` — zero duplicated parser code.
   - Pure-Kotlin ephemeral `CalculatorEngine` & `CalculatorState` (never stored in Room): expression string, live result preview, `DEG`/`RAD` toggle, `Ans` memory, and 5-entry session history tape.
   - Keys: `0–9`, `.`, `+ - * / ^`, `±`, `( )`, `π`, `e`, `√`, `x²`, `sin`, `cos`, `tan`, `ln`, `log`, `|x|`, `1/x`, `Ans`, `⌫`, `AC`, `=` — all `>= 48 dp` with clear TalkBack descriptions and live-region result/error announcements.
   - Adaptive presentation: draggable floating card on tablets (`>= 600 dp`), docked dialog on compact phones (`< 600 dp`).
   - **`Insert result`** commits `"expr = result"` as `Element.Equation` via `addEquation` (`canvas-ops` `1.6`, 1 undo step).
4. **Uncluttered Board Integration:**
   - Reachable via `Shapes` / `Equation` entry points on tablets and compact `"Insert"` menu on phones (`< 600 dp`), keeping top-level phone chrome uncluttered.

## Acceptance criteria

- [ ] `MathExpressionEvaluator` passes deterministic unit tests covering operator precedence, right-associative `^`, unary minus, `DEG`/`RAD`, all functions/constants/variables, free-parameter extraction, division-by-zero/`NaN`, and length/node/depth/exponent limit rejections.
- [ ] `GraphPlotterMath` and `CommitGraphPlotUseCase` pass unit tests covering discontinuity splitting (`1/x`, `tan(x)`), up to 3 curves, bounds clamping inside `1600×900`, and single-`GroupId` undo.
- [ ] `CalculatorEngine` passes unit tests covering `=`, live preview, `Ans` substitution, `DEG`/`RAD`, 5-entry capped tape, `AC`/`⌫`, syntax errors, and `Insert result` formatting.
- [ ] `GraphPlotterDialog` and `FloatingCalculatorCard` pass Compose/a11y tests (`>= 48 dp`, light + dark) and Roborazzi screenshot verification (visually inspected).
- [ ] `BoardViewModel` wires `Graph` and `Calculator` cleanly (ephemeral UI state, zero Room writes until explicit `Insert graph` / `Insert result`).
- [ ] All PRs pass `CI/Check`, `CI/Backend`, and `PR Hygiene` (single-scope title, all template headings, public HTTPS URLs under `References`, `< 400` non-generated lines when practical).
- [ ] `OfflineV16GraphPlotterAndCalculatorE2eTest` + **full** `:e2e` sweep + 3-target matrix (`SM-M526B`, `Pixel_Tablet`, `Api24_Tablet`), release APK/DEX audit, glossary/README sync, `sprint-25-review.md`, `S25-09-results.md` (`PENDING MANUAL`), and signed `v0.17.0` (`versionCode = 16`) GitHub Release all pass.

## Out of scope

- Offline SVG classroom sticker pack, Present-mode Quiz Cards, and Hindi UI localization (**Sprint 26**).
- 3D, polar, or implicit plotting; on-device symbolic algebra (SymPy remains server-only in `backend/tools/`).
- Changing `canvas-ops` (`1.6`), `agent-tools` (`1.1`), Room schema, permissions, or adding Android dependencies.
- Play Store listing/marketing kit (paused) and touching `backend/agent-gateway/.env.example` or Lightsail `sarkariai-*` services.
