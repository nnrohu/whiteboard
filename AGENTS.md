# Chalkmate: instructions for coding agents

Chalkmate is an Android whiteboard app for teachers, with an AI assistant that draws on the board.
It is a multi-module Kotlin + Jetpack Compose app (Clean Architecture) plus a small agent backend.
Every agent and human contributor follows this file. If it is wrong or out of date, say so in your PR.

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
- List the public official HTTPS doc pages you used under "References" in the PR (never private `kb://` URIs). Internal ADRs/specs may be listed alongside them.
- Same error twice: stop, re-read the official docs and changelog for that version. Third time: check the issue tracker. Still stuck: ask in the issue.
- A tool you need is missing and can't be installed: say so in the PR. Don't guess.

## Libraries first: don't rebuild what exists
- Before writing generic code, look for a library: Android/Jetpack first, then Kotlin ecosystem standards, then others.
- A new library needs: Apache-2.0/MIT/BSD licence, a release in the last 6 months, wide adoption, our min SDK, no open high-severity advisories.
- Add a "Dependency proposal" to the PR. A0 and A9 approve. Add versions only in gradle/libs.versions.toml.

## Architecture rules (CI enforces these)
- Clean Architecture: feature -> domain <- data. core:model and core:domain are pure Kotlin.
- Features never import other features. They navigate through routes wired in `app`.
- Only core:data touches Room; only core:network touches HTTP; only core:ink touches the Ink API.
- Every board change is a CanvasOp (contracts/canvas-ops.schema.json). Never write to Room directly from UI or AI code.
- New behaviour = new class implementing an existing interface (open/closed). Don't add flags to old classes.
- Depend on interfaces from core:domain; Hilt provides implementations.
- No hard-coded colours, sizes or strings in features: use core:designsystem tokens and string resources.
- Deprecation warnings fail the build.
- Packages follow `com.chalkmate.<core|feature>.<module>`; see docs/architecture.md for the full rule set.

## Project map
| Path | What lives there |
| --- | --- |
| `app/` | Hilt graph, navigation host, Application class |
| `core/<module>/` | Shared layers: model, domain, data, network, ink, recognition, ai, designsystem, ui, testing |
| `feature/<module>/` | One screen family each: home, board, autopilot, present, share, settings |
| `build-logic/` | Gradle convention plugins. Module build files only apply `chalkmate.*` plugins |
| `gradle/libs.versions.toml` | The only place versions are declared |
| `contracts/` | JSON Schemas shared by app and backend (CanvasOp, agent tool calls), with fixture tests |
| `architecture-tests/` | Konsist tests for the rules above |
| `config/detekt/`, `.editorconfig` | detekt and ktlint rules |
| `docs/` | Architecture, glossary, ADRs, specs, security |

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
- Format Kotlin: ./gradlew ktlintFormat
- Static analysis: ./gradlew ktlintCheck detekt lint
- Architecture tests: ./gradlew :architecture-tests:test
- Contract tests: ./gradlew :contracts:test
- Module dependency rules: ./gradlew checkModuleDependencies
- All checks (what CI runs): ./gradlew check

## Branches and commits
- Branch: `<role>/<issue>-<short-name>`, e.g. `a5/42-autopilot-review`. For maintainer sprint work tied to an approved plan without a GitHub issue, `<role>/s<sprint>-<task>-<short-name>` (e.g. `a5/s23-04-geometry-box-ui`) is acceptable.
- Commits and PR titles: single-scope Conventional Commits, e.g. `feat(board): lasso select`. Scope = one primary module name (no comma-separated scopes or types like `feat(board,domain):` or `docs,test(e2e):`).
- A breaking change to a contract in contracts/ bumps its major version and needs an ADR.

## Pull requests
- Single-scope Conventional Commit title, e.g. `feat(board): lasso select`.
- Under ~400 changed non-generated lines, one concern. (`PR Hygiene` warns above 400 lines; split cross-layer work when practical.)
- Keep every PR template heading intact: "What changed" (link `Closes #<issue>` or `Sprint task: S<n>-<id>`), "Architecture impact", "References" (public official URLs + internal ADRs/specs), "Skills updated" (`None (checked)` or list), "Dependency proposal" (if any), "How I tested", "Screenshots" (if UI changed), and "Checklist". Write `None` rather than deleting sections.
- Never commit secrets, API keys or real student data.
- Never review your own PR. A0 reviews architecture, A7 tests, A9 anything touching auth, data, AI prompts or permissions. Once multiple contributors join, enable required approvals and code-owner reviews on `main` branch protection.

## When unsure
Stop and write your question in the issue. A wrong guess costs more than a question.
