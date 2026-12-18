# Chalkmate development plan: architecture, agents and roadmap

Dec 18, 2026 · @Rohit Kumar Suman

Chalkmate is built as a multi-module Kotlin app using Clean Architecture and SOLID, plus a small agent backend. The work is split across 11 AI agent roles, each owning specific modules, with you as product owner and final approver. The repository is made “agent-ready” in week 0, so any coding agent can read the rules before touching code.

## 1. Engineering principles

Every agent and human follows the same published standards, so code reads the same whoever wrote it.

| Area | Standard we follow | What it means here |
| --- | --- | --- |
| App architecture | [Android Guide to app architecture](https://developer.android.com/topic/architecture) (UI, domain, data layers; unidirectional data flow) | Compose screens observe `StateFlow` from ViewModels; ViewModels call use cases; use cases call repository interfaces |
| Reference codebase | [Now in Android](https://github.com/android/nowinandroid) (Google’s multi-module sample) | Copy its module layout, Gradle convention plugins and testing setup instead of inventing our own |
| Layering | Clean Architecture dependency rule | Inner layers (model, domain) never import Android, UI or network code |
| Language | [Kotlin coding conventions](https://kotlinlang.org/docs/coding-conventions.html), enforced by ktlint + detekt | No style debates in review; CI fails on violations |
| UI | Material 3 + our design system (light and dark tokens from the design canvas) | No hard-coded colours or sizes in feature code |
| Accessibility | [WCAG 2.2 AA](https://www.w3.org/TR/WCAG22/) | 4.5:1 text contrast, 48dp touch targets, content descriptions, TalkBack checks |
| Security | [OWASP MASVS](https://mas.owasp.org/MASVS/) | No API keys in the app; tokens in encrypted storage; TLS only; AI calls go through our backend |
| Privacy | India’s Digital Personal Data Protection Act, 2023, plus Google Play data-safety rules | Minimal data, no student accounts in the MVP, clear consent for anything about minors |
| Decisions | [Architecture Decision Records](https://adr.github.io/) | Every significant choice is a numbered ADR in `docs/adr/` |
| Git | Trunk-based development, small PRs, [Conventional Commits](https://www.conventionalcommits.org/) | `feat(board): add lasso select` style messages; changelog generated |
| Versioning | Semantic versioning for app and the canvas-ops contract | A breaking contract change bumps the major version |

### SOLID, applied to Chalkmate

| Principle | Rule in this codebase | Example |
| --- | --- | --- |
| Single responsibility | One class, one reason to change. Use cases do one action | `GenerateLessonUseCase` plans a lesson; it does not save it or render it |
| Open/closed | Add behaviour by adding classes, not editing the engine | A new board tool or agent tool implements `CanvasTool` and is registered in `ToolRegistry`; the canvas engine is untouched |
| Liskov substitution | Every implementation honours its interface’s full contract, including errors and streaming | `ClaudeProvider`, `GeminiProvider` and `OnDeviceNanoProvider` all satisfy `AiProvider`, so tests swap them freely |
| Interface segregation | Small, focused interfaces | `StrokeRecognizer`, `MathSolver`, `BoardReader` and `BoardWriter` instead of one large `BoardService` |
| Dependency inversion | Domain defines interfaces; data and platform layers implement them; Hilt wires them | `core:domain` has no dependency on Room, Retrofit or ML Kit |

## 2. Architecture

One rule holds the design together: **teachers and the AI change the board the same way, through versioned canvas operations.** That single path gives undo/redo, sync, offline saving and “added by AI” marking for free.

*Diagram: Every dependency points inward to the domain (layers · UI and data both depend on the domain, never the reverse)*

The app talks to AI models only through our backend, so keys never ship in the APK and we can switch model providers without an app update.

### Modules

| Module | Layer | Owns | May depend on |
| --- | --- | --- | --- |
| `core:model` | Domain (pure Kotlin) | Scene graph: `Board`, `Page`, `Element`, `Stroke`, `CanvasOp`, `Author` | Nothing |
| `core:domain` | Domain (pure Kotlin) | Use cases + repository and service interfaces (`BoardRepository`, `AiProvider`, `StrokeRecognizer`, `MathSolver`) | `core:model` |
| `core:data` | Data | Room database, op log, repositories, sync worker | `core:domain`, `core:model`, `core:network` |
| `core:network` | Data | Retrofit/Ktor client, auth, streaming (SSE/WebSocket) to our backend | `core:model` |
| `core:ink` | Platform | Jetpack Ink API wrapper: live strokes, rendering, hit-testing | `core:model` |
| `core:recognition` | Platform | ML Kit Digital Ink + typesetting; implements `StrokeRecognizer` | `core:domain` |
| `core:ai` | Data | Agent client: sends board snapshot, receives tool calls, maps them to `CanvasOp`s; implements `AiProvider` | `core:domain`, `core:network` |
| `core:designsystem` | UI | Compose theme (light/dark tokens), typography, components from the design canvas | Nothing app-specific |
| `core:ui` | UI | Shared composables (page thumbnails, AI badge, mic button) | `core:designsystem`, `core:model` |
| `core:testing` | Test | Fakes for every interface, test rules, fixture boards | `core:domain` |
| `feature:home`, `feature:board`, `feature:autopilot`, `feature:present`, `feature:share`, `feature:settings` | UI | One screen family each: ViewModel + Compose UI + navigation entry | `core:domain`, `core:ui`, `core:designsystem` (never each other) |
| `app` | Wiring | Hilt graph, navigation host, flavours (free/paid) | Everything |
| `backend/agent-gateway` | Server | Auth, quotas, LLM orchestration, tool registry, safety filters | Own modules only |
| `backend/tools` | Server | Maths solver (SymPy), curriculum lookup, PDF export | Own modules only |
| `contracts/` | Shared | JSON Schemas for `CanvasOp` and agent tool calls; generated Kotlin and server types | Nothing |

Dependency rules, enforced by architecture tests in CI:

- Feature modules never import other feature modules; they talk through navigation routes.
- `core:model` and `core:domain` have zero Android or third-party SDK imports.
- Only `core:data` touches Room; only `core:network` touches HTTP; only `core:ink` touches the Ink API.
- No module reads another module’s `internal` classes; public API lives in an `api` package.

### The canvas operations contract

Every change to a board is a `CanvasOp`. A teacher’s pen stroke, a tap on “Simplify” and an AI tool call all end up as the same records in an append-only op log.

```json
{
  "schemaVersion": "1.0",
  "opId": "01J9Z...",
  "boardId": "b_42",
  "pageId": "p_3",
  "author": { "kind": "ai", "runId": "run_17" },
  "type": "add_element",
  "element": {
    "id": "e_88",
    "kind": "text",
    "bounds": { "x": 600, "y": 140, "w": 190, "h": 80 },
    "text": "Leaves have tiny pores called stomata",
    "style": { "font": "hand", "color": "ink.primary" }
  },
  "createdAt": "2026-12-18T09:00:00Z"
}
```

The agent never gets raw database access. It reads a board snapshot (image + JSON) and can only answer with tool calls such as `add_element`, `update_element`, `create_page`, `insert_equation` or `create_quiz`. The app validates each call against the schema before applying it, so a confused model cannot corrupt a board.

## 3. Agent team

Eleven agent roles, each with a fixed job, its own modules and a written definition of done. You stay the product owner: you approve specs, contract changes and every merge to `main`.

| # | Agent | Owns (write access) | Main outputs | Done when |
| --- | --- | --- | --- | --- |
| A0 | **Architect** | `docs/adr/`, `contracts/`, `build-logic/`, architecture tests | ADRs, module boundaries, contract versions, design reviews on every PR | No PR merges that breaks a dependency rule; every contract change has an ADR |
| A1 | **Design system** | `core:designsystem`, `core:ui` | Light/dark tokens and components matching the design canvas | Screenshot tests pass in both themes; contrast checks pass |
| A2 | **Canvas and ink** | `core:model`, `core:ink`, `feature:board` canvas layer | Scene graph, op log apply/undo/redo, stroke rendering, selection, zoom | Pen latency and frame-time benchmarks meet budget on the reference tablet |
| A3 | **Recognition** | `core:recognition` | Handwriting to text (English + Hindi first), shape and maths typesetting | Accuracy tests on a fixed set of sample strokes pass the agreed threshold |
| A4 | **AI runtime** | `core:ai`, `backend/agent-gateway`, `backend/tools` | Tool-call protocol, streaming, prompts, safety filters, maths verification, quotas | Agent eval suite passes; every tool call is schema-valid; cost per lesson within budget |
| A5 | **Feature builder** (one instance per feature) | One `feature:*` module at a time | Home, Autopilot, Present, Share, Settings screens + ViewModels | Matches the design canvas; unit + UI tests; TalkBack walkthrough recorded |
| A6 | **Data and sync** | `core:data`, `core:network` | Room schema + migrations, offline op log, sync, backup | Kill-the-app and airplane-mode tests lose no strokes |
| A7 | **QA** | `core:testing`, `**/src/test`, `**/src/androidTest`, `benchmarks/` | Fakes, test plans, screenshot and accessibility tests, performance benchmarks | Coverage gate met on domain and data; no flaky tests on `main` |
| A8 | **DevOps and release** | `.github/`, Gradle wrapper, signing config, Play listing | CI pipelines, static analysis, release builds, crash reporting | Every PR gets a green or red signal in under 15 minutes |
| A9 | **Security and privacy reviewer** | Read-only reviewer; writes only `docs/security/` | Threat model, MASVS checklist, data-safety form, dependency audit | No open high-severity findings before a release |
| A10 | **Docs keeper** | `AGENTS.md`, module `README.md` files, `docs/` (except ADRs) | Keeps instructions true after each merged PR | Every module README matches its current public API |

Rules that keep the agents from colliding:

- **One owner per file.** `CODEOWNERS` maps every path to one agent role. An agent that needs a change elsewhere opens an issue for that owner instead of editing it.
- **Contracts first.** A change that crosses modules starts as a contract or interface PR reviewed by A0, then each owner implements their side.
- **Small PRs.** Aim for under 400 changed lines; one concern per PR.
- **Reviewers are different agents.** A builder never reviews its own PR: A0 checks architecture, A7 checks tests, A9 checks anything touching auth, data or AI prompts.

## 4. Agent-ready repository

An agent starts every task by reading the same few files, in the same order. If those files are right, any coding agent (Claude Code, Codex, Cursor, Copilot or the next one) can work safely on day one.

```
chalkmate/
├── AGENTS.md                 # read first: rules for every agent
├── CLAUDE.md                 # one line: "Follow AGENTS.md"
├── CODEOWNERS                # path -> agent role
├── docs/
│   ├── architecture.md       # layers, modules, dependency rules
│   ├── glossary.md           # Board, Page, Element, CanvasOp, Run, Tool
│   ├── adr/0001-clean-architecture.md
│   ├── adr/0002-canvas-ops-as-single-write-path.md
│   ├── adr/0003-ai-only-via-backend.md
│   ├── specs/                # one spec per feature, written before code
│   └── security/threat-model.md
├── contracts/canvas-ops.schema.json
├── build-logic/              # Gradle convention plugins (Now in Android style)
├── core/<module>/README.md   # owner, purpose, public API, allowed deps, how to test
├── feature/<module>/README.md
├── backend/
└── .github/
    ├── ISSUE_TEMPLATE/agent-task.md
    ├── PULL_REQUEST_TEMPLATE.md
    └── workflows/ci.yml
```

### AGENTS.md (starting version)

```markdown
# Chalkmate: instructions for coding agents

## Before you change anything
1. Read docs/architecture.md, docs/glossary.md and the README of every module you will touch.
2. Read the task issue and its spec in docs/specs/. No spec = ask, don't guess.
3. Check CODEOWNERS. Edit only paths your role owns. Need something elsewhere? Open an issue for its owner.
4. Run scripts/setup-agent-tools.sh once per environment (Android CLI, Android skills).
5. Check every installed skill for a newer version at its official source.
   - Newer version and you're allowed to install: update it, then mention the update in the PR.
   - Newer version but you can't install: ask the user to update it before you continue.
   - Never follow a skill you know is outdated.

## Docs first: never code from memory
- Android, Jetpack, Compose, Gradle: `android docs search` / `android docs fetch`, or developer.android.com pages with `.md` appended.
- Android procedures (AGP upgrade, migrations): load the matching (up-to-date) Android skill, then confirm against the docs.
- Third-party libraries: use web search or the browser to open the library's OFFICIAL docs site or GitHub repo (README, CHANGELOG, releases, migration guide) for the version in gradle/libs.versions.toml.
- Don't use MCP servers for documentation. Blogs, mirrors and Q&A sites are hints only, never the source.
- List the pages you used under "References" in the PR.
- Same error twice: stop, re-read the official docs and changelog for that version. Third time: check the issue tracker. Still stuck: ask in the issue.
- A tool you need is missing and can't be installed: say so in the PR. Don't guess.

## Libraries first: don't rebuild what exists
- Before writing generic code, look for a library: Android/Jetpack first, then Kotlin ecosystem standards, then others.
- A new library needs: Apache-2.0/MIT/BSD licence, a release in the last 6 months, wide adoption, our min SDK, no open high-severity advisories.
- Add a "Dependency proposal" to the PR. A0 and A9 approve. Add versions only in gradle/libs.versions.toml.

## Architecture rules (CI enforces these)
- Clean Architecture: feature -> domain <- data. core:model and core:domain are pure Kotlin.
- Features never import other features.
- Every board change is a CanvasOp (contracts/canvas-ops.schema.json). Never write to Room directly from UI or AI code.
- New behaviour = new class implementing an existing interface (open/closed). Don't add flags to old classes.
- Depend on interfaces from core:domain; Hilt provides implementations.
- No hard-coded colours, sizes or strings in features: use core:designsystem tokens and string resources.
- Deprecation warnings fail the build.

## Code style
- Kotlin conventions; run ./gradlew ktlintFormat detekt before committing.
- Compose: stateless composables + ViewModel exposing StateFlow<UiState>.
- Coroutines: inject dispatchers; no GlobalScope.

## Tests (required in the same PR)
- Use cases and repositories: unit tests with fakes from core:testing.
- New screens: screenshot tests (light + dark) and one accessibility check.
- Bug fix: a test that fails before the fix.

## Commands
- Build: ./gradlew assembleDebug
- Unit tests: ./gradlew test
- All checks (what CI runs): ./gradlew check

## Pull requests
- Conventional Commit title, e.g. feat(board): lasso select.
- Under ~400 changed lines, one concern.
- Fill every PR template section: "Architecture impact", "References", "Skills updated" (if any), "Dependency proposal" (if any) and "How I tested".
- Never commit secrets, API keys or real student data.

## When unsure
Stop and write your question in the issue. A wrong guess costs more than a question.
```

### Agent task template (.github/ISSUE\_TEMPLATE/agent-task.md)

```markdown
## Goal
One sentence: what the user can do after this is merged.

## Assigned role
A5 Feature builder (feature:autopilot)

## Spec and design
- Spec: docs/specs/autopilot.md#review-screen
- Design: <link to the artboard on the design canvas>

## In scope / out of scope
- In: ...
- Out: ...

## Contracts touched
None | canvas-ops v1.x (needs A0 approval)

## Acceptance criteria
- [ ] ...
- [ ] Screenshot tests in light and dark
- [ ] TalkBack reads every control

## Definition of done
CI green, reviewed by A0 + A7, docs updated by A10.
```

### Rules the machine enforces, not just the docs

| Check | Tool | Catches |
| --- | --- | --- |
| Layer and module boundaries | [Konsist](https://docs.konsist.lemonappdev.com/) architecture tests + Gradle module graph check | A feature importing another feature; Android imports in domain |
| Style and smells | ktlint, detekt, Android Lint | Formatting, long methods, unsafe API use |
| Contract validity | JSON Schema tests on fixtures and recorded AI tool calls | Ops or tool calls that don’t match the schema |
| UI regressions | Screenshot tests (Roborazzi or Paparazzi), light + dark | Visual drift from the design |
| Accessibility | Compose accessibility test framework | Missing labels, small touch targets, low contrast |
| Performance | Macrobenchmark + baseline profiles | Slow start-up, janky drawing |
| Secrets and dependencies | Secret scanning, dependency vulnerability scan | Leaked keys, vulnerable libraries |

### Rule: official docs first, existing libraries first

Agents write outdated code when they rely on memory, and they get stuck in error loops when they guess at an API. Two rules prevent both, and every agent follows them before writing code.

**Rule 1 — Read the current official docs before using any API, library or build setting.**

| Need | Where the agent looks first | How |
| --- | --- | --- |
| Android platform, Jetpack, Compose, Gradle, Play | Google’s official Android docs, through tools | [Android CLI](https://developer.android.com/tools/agents/android-cli) `android docs search` and `android docs fetch`; any developer.android.com page with `.md` added to the URL returns Markdown |
| Step-by-step Android procedures (e.g. upgrading the Android Gradle Plugin, XML to Compose) | [Android skills](https://developer.android.com/tools/agents/android-skills) | Load the matching skill and follow it, but still check the docs: skills can lag behind |
| Third-party libraries (Ktor, Coil, LiveKit, ML Kit samples, etc.) | The library’s **official** docs site or GitHub repo, found by web search or the browser | Read the docs, README, CHANGELOG and releases for the version in `gradle/libs.versions.toml`; blogs and Q&A sites are hints only |
| Anything not covered above | The library’s own README, CHANGELOG and migration guide at the pinned version | Read the release notes between our version and the latest before upgrading |

What this means in practice:

- **Version-matched, not memory.** Use the version pinned in the version catalog. Never write an API from memory if it isn’t confirmed in the docs for that version.
- **Tools are installed, not optional.** `scripts/setup-agent-tools.sh` installs the Android CLI and Android skills for every agent environment; agents read other docs through web search or the browser, not MCP servers. If a tool can’t be installed, the agent says so in the PR instead of silently guessing.
- **Skills stay current.** At the start of each task, the agent checks every installed skill (Android skills and any others) against its official source. If a newer version exists, it updates the skill itself when it has permission to install, and notes this in the PR. If it can’t install, it asks you to update first. It never follows a skill it knows is outdated.
- **No MCP for documentation.** MCP servers can be unreliable or stale, so agents don’t use them to read docs. They search the web or use the browser and read the vendor’s own docs site or GitHub repo directly.
- **Cite what you read.** Every PR has a “References” section linking the doc pages used.
- **Error-loop breaker.** After 2 failed attempts at the same error, the agent stops and re-reads the official docs and changelog for that exact version. After a 3rd failure, it searches the library’s issue tracker. Still stuck: it writes the question in the issue and waits.
- **Deprecations are errors.** Kotlin and Lint deprecation warnings fail the build, so outdated APIs never reach `main`.
- **Dependencies stay current.** A8 runs Renovate (or Dependabot) weekly; each upgrade PR must pass the full test suite and read the release notes.

**Rule 2 — Look for a well-maintained library before writing it yourself.**

Before writing generic code (networking, image loading, date handling, parsing, retries, PDF, permissions, animations), the agent searches for an existing library and records what it found in the PR.

Preference order:

1. **Android platform and Jetpack** (Google-maintained): Jetpack Ink, ML Kit, Room, Hilt, WorkManager, DataStore, Navigation, PdfRenderer
2. **Kotlin ecosystem standards**: kotlinx.coroutines, kotlinx.serialization, Ktor or Retrofit + OkHttp, Coil
3. **Other libraries that pass every check below**
4. **Our own code**, only when nothing above fits; the PR explains why

| Check | Pass when |
| --- | --- |
| Licence | Apache-2.0, MIT or BSD. No GPL/AGPL in the app |
| Maintenance | A release in the last 6 months; issues and PRs get answers |
| Adoption | Widely used (well-known apps, strong download counts, recommended in official docs) |
| Compatibility | Supports our minimum SDK, Kotlin version and Compose |
| Security | No open high-severity advisories in the dependency scan |
| Size and scope | Small APK impact; we use most of what it offers |

New dependencies go through a short “Dependency proposal” in the PR (what it is, alternatives checked, results of the table above). A0 approves the architecture fit; A9 approves licence and security. Approved libraries are added only through `gradle/libs.versions.toml`.

## 5. Workflow: from spec to merged PR

No code is written without an approved spec, and nothing reaches `main` without a green CI run and your approval.

1. **Spec.** You (or A0 with you) write `docs/specs/<feature>.md`: user goal, screens (linked to the design canvas), acceptance criteria, out of scope. You approve it.
2. **Plan.** A0 splits the spec into agent tasks using the task template, marks contract changes and sets the order.
3. **Contract first.** If the task needs a new interface, `CanvasOp` field or agent tool, A0 merges that change (with an ADR) before builders start.
4. **Build.** The assigned agent reads `AGENTS.md`, the module READMEs and the spec, checks the current official docs and existing libraries for what it needs (rules in section 4), then works on a branch named `<role>/<issue>-<short-name>`, e.g. `a5/42-autopilot-review`.
5. **Self-check.** The agent runs `./gradlew check` locally and fills the PR template: what changed, architecture impact, references (doc pages used), any dependency proposal, how it was tested, screenshots in light and dark.
6. **Review.** A0 reviews architecture, A7 reviews tests, A9 reviews anything touching auth, data, AI prompts or permissions. Review comments go back to the builder.
7. **Merge.** You approve and squash-merge. A10 updates READMEs or `AGENTS.md` if the public API or rules changed.
8. **Release.** A8 cuts an internal build for the test teachers every sprint; production releases go through staged rollout on Google Play.

**Definition of ready** (a task can start): spec approved, design linked, contracts merged, acceptance criteria testable.

**Definition of done** (a PR can merge): CI green, required reviews done, tests added, docs updated, no new warnings, works offline where the feature should.

## 6. Roadmap

Sixteen weeks of two-week sprints take the app from an empty repository to a beta with real teachers. A phase starts only when the previous phase’s exit gate is met.

*Diagram: Sixteen weeks from an empty repo to a teacher beta (roadmap · 7 phases over 16 weeks, with agents and exit gates)*

A7 (QA), A10 (Docs) and A0 (Architect review) work in every phase, not only where they are named. The timings assume agents do most of the coding and you spend about an hour a day on specs and reviews; adjust after sprint 1 using real velocity.

## 7. Day-1 checklist

Do these before any feature work starts. Most take an agent a few hours; the first four need your decision.

- [ ] Confirm the stack: Kotlin + Jetpack Compose, minimum SDK, Hilt, Room, Ktor or Retrofit, backend language (Kotlin/Ktor or Python/FastAPI)
- [ ] Choose the first AI provider and set a monthly cost cap
- [ ] Pick the reference test devices: one low-cost Android tablet, one budget phone, one stylus tablet
- [ ] Create the GitHub organisation, private repo, branch protection on `main` (PR + green CI + your approval)
- [ ] A0: write ADR 0001–0003, `docs/architecture.md`, `docs/glossary.md`, `contracts/canvas-ops.schema.json` v1.0
- [ ] A8: scaffold modules from the Now in Android layout, `build-logic/` convention plugins, CI workflow, ktlint + detekt + Lint, Renovate for weekly dependency updates, and scripts/setup-agent-tools.sh (Android CLI, Android skills, skill version check)
- [ ] A10: write `AGENTS.md`, `CLAUDE.md`, `CODEOWNERS`, module README template, issue and PR templates
- [ ] A7: create `core:testing` with fakes for every domain interface and the first Konsist architecture tests
- [ ] A1: turn the design canvas into light and dark tokens in `core:designsystem`
- [ ] A9: first threat model and the data you will and won’t collect
- [ ] You: write the first spec (`docs/specs/board-core.md`) and approve sprint 1 tasks

## 8. Risks of building with many agents

| Risk | What it looks like | Mitigation |
| --- | --- | --- |
| Architecture drift | Shortcuts like a feature reading Room directly | Konsist tests fail the build; A0 reviews every PR |
| Agents editing the same files | Merge conflicts, overwritten work | `CODEOWNERS` with one owner per path; contracts merged first; small PRs |
| Invented APIs or libraries | Code that calls methods that don’t exist | Compile + tests in CI; pinned dependency versions in the version catalog |
| Lost context between sessions | An agent repeats a rejected approach | ADRs record decisions and rejected options; `AGENTS.md` and specs are read at the start of every task |
| Tests that only prove themselves | High coverage, real bugs still ship | A7 writes acceptance tests from the spec, separate from the builder |
| AI cost creep | Prompts grow, every action calls the model | Per-lesson cost tracked in A4’s eval suite; quotas in the gateway; cache generated lessons |
| Wrong teaching content | A diagram or answer that is factually wrong | Maths verified by a solver; teacher approval before anything reaches students; content flags in the review screen |
| Child-data exposure | Student names or work stored without need | No student accounts in the MVP; A9 sign-off on any new data field |
| You become the bottleneck | Dozens of PRs waiting for approval | Batch reviews twice a day; auto-merge low-risk PRs (docs, tests) once A0 and A7 approve |

## Sources

- [AGENTS.md format](https://github.com/coder/agents.md): an open, schema-free Markdown file at the repo root that coding agents read before working. About 20 tools support it, including Codex, Cursor, Copilot and Jules ([Atlan overview](https://docs.atlan.com/agents/concepts/agents-md)); tool-specific files like `CLAUDE.md` can simply point to it.
- [InfoQ: AGENTS.md emerges as an open standard](https://infoq.com/news/2025/08/agents-md/)
- [Konsist](https://github.com/LemonAppDev/konsist): architecture and convention checks for Kotlin written as JUnit/Kotest tests ([clean architecture snippets](https://docs.konsist.lemonappdev.com/inspiration/snippets/clean-architecture-snippets))
- [Android Guide to app architecture](https://developer.android.com/topic/architecture)
- [Now in Android reference app](https://github.com/android/nowinandroid)
- [Kotlin coding conventions](https://kotlinlang.org/docs/coding-conventions.html)
- [OWASP MASVS](https://mas.owasp.org/MASVS/) · [WCAG 2.2](https://www.w3.org/TR/WCAG22/)
- [Architecture Decision Records](https://adr.github.io/) · [Conventional Commits](https://www.conventionalcommits.org/)
- [Build Android apps with AI agents](https://developer.android.com/ai-tools/overview): Android CLI, Android skills, and Google’s advice to fetch current docs rather than rely on skills or training data
- Related: the earlier R&D report and the Chalkmate design canvas (light and dark themes) made in this project
