# Contributing to Chalkmate

Thank you for your interest in contributing to Chalkmate! Whether you are a human contributor or working with a coding agent, this guide explains how to set up the repository, follow project conventions, and submit a pull request.

By participating in this project, you agree to abide by our [Code of Conduct](CODE_OF_CONDUCT.md).

## Before you start

1. Read [AGENTS.md](AGENTS.md) — it holds the engineering rules followed by both humans and coding agents.
2. Read [docs/architecture.md](docs/architecture.md) and [docs/glossary.md](docs/glossary.md) to understand module boundaries and domain terms.
3. Read the README inside every module you plan to edit, plus the matching specification in [docs/specs/](docs/specs/).
   - If you are fixing a bug or proposing a small improvement, open an issue first using the [issue templates](.github/ISSUE_TEMPLATE/) so we can align on scope before you invest time.
4. Check [CODEOWNERS](CODEOWNERS) to see module ownership boundaries.

## Local development setup

### Prerequisites

- **JDK 17+** (CI runs on **Temurin JDK 21**).
- **Android Studio 2026.2** (toolchain is intentionally pinned to AGP `9.5.3` / Kotlin `2.5.0` / Compose BOM `2026.12.00`; see [docs/architecture.md#open-decisions](docs/architecture.md#open-decisions)).
- **Android SDK API 37** (`compileSdk` 37, `targetSdk` 37, `minSdk` 24).
- An Android device or emulator for instrumentation tests (physical hardware is preferred for ink and benchmark runs).

### Fork and clone

```bash
git clone https://github.com/<your-username>/whiteboard.git
cd whiteboard
git remote add upstream https://github.com/nnrohu/whiteboard.git
```

## Making changes

### Branches and commits

- Create a focused branch off `main`:
  - Issue-backed PRs (contributors): `<role>/<issue>-<short-name>`, e.g. `a5/42-lasso-select` (matching [AGENTS.md](AGENTS.md)).
  - Maintainer sprint PRs linked to an approved sprint plan: `<role>/s<sprint>-<task>-<short-name>`, e.g. `a5/s23-04-geometry-box-ui`.
- Use single-scope [Conventional Commits](https://www.conventionalcommits.org/) for commit messages and PR titles, with one primary module name as scope (no comma-separated scopes or types):
  - `feat(board): add lasso selection`
  - `fix(data): handle empty board summary rebuild`
  - `test(app): scroll toolbar rail before colour assertion`
  - `docs(readme): document local setup`
- Keep pull requests small (ideally under ~400 changed non-generated lines) and focused on one concern.
- Breaking changes to schemas in `contracts/` require bumping the major version and adding an ADR in [docs/adr/](docs/adr/).

### Architecture and style rules

CI enforces these automatically:

- **Clean Architecture:** `feature -> domain <- data`. `core:model` and `core:domain` are pure Kotlin (no Android/Play/third-party SDK imports).
- **Isolated features:** Feature modules never import other feature modules; navigation is wired in `app`.
- **Single technology per module:** Only `core:data` touches Room, only `core:network` touches HTTP, only `core:ink` touches Jetpack Ink, only `core:recognition` touches ML Kit Digital Ink, and only `core:ai` touches on-device AI APIs.
- **Single write path:** Every board mutation is a `CanvasOp` (`contracts/canvas-ops.schema.json`).
- **UI & state:** Stateless Compose screens backed by a ViewModel exposing `StateFlow<UiState>`. No hardcoded colours, sizes, or strings in feature modules — use `core:designsystem` tokens and string resources.
- **Strict warnings:** Deprecation and compiler warnings fail the build.
- **Version catalog:** Declare all dependency versions only in `gradle/libs.versions.toml`.

## Running checks and tests

Run formatting and the full CI suite before opening a PR:

```bash
# Auto-format Kotlin code
./gradlew ktlintFormat

# Full local check (ktlintCheck, detekt, Android Lint, unit tests, Konsist, contracts, module graph)
./gradlew check --continue

# Build the debug APK
./gradlew assembleDebug
```

Targeted checks when iterating:

```bash
./gradlew :architecture-tests:test      # Konsist architecture rules
./gradlew :contracts:test               # JSON Schema and fixture validation
./gradlew checkModuleDependencies       # Gradle module graph check
./gradlew ktlintCheck detekt lint       # Formatting and static analysis
```

### UI, screenshot, and device tests

- **New screens** should include Roborazzi screenshot tests in both light and dark themes plus at least one Compose accessibility check.
  - Record and verify in **two separate Gradle invocations**:
    ```bash
    ./gradlew :feature:home:recordRoborazziDebug && ./gradlew :feature:home:verifyRoborazziDebug
    ```
- **Bug fixes** should include a test that fails before the fix and passes after.
- **Connected device tests** (optional unless touching UI/ink/data/benchmarks/e2e):
  ```bash
  ./gradlew :app:connectedDebugAndroidTest
  ./gradlew :e2e:connectedDebugAndroidTest
  ```

## Proposing new dependencies

Check the Android/Jetpack and Kotlin ecosystems first before introducing a third-party library. Any new dependency requires:

- An **Apache-2.0**, **MIT**, or **BSD** license (no GPL/AGPL in the app)
- A release within the last 6 months and healthy adoption
- Compatibility with `minSdk 24`, our pinned Kotlin, and Compose versions
- No open high-severity security advisories

Fill out the **Dependency proposal** table in the pull request template. Note that `renovate.json` manages automated dependency updates.

## Pull request checklist

- Keep every heading in [`.github/PULL_REQUEST_TEMPLATE.md`](.github/PULL_REQUEST_TEMPLATE.md) (`What changed`, `Architecture impact`, `References`, `Skills updated`, `Dependency proposal`, `How I tested`, `Screenshots`, `Checklist`) — write `None` rather than deleting sections.
- Link an issue (`Closes #…`) or, for maintainer sprint PRs, record `Sprint task: S<n>-<id>`.
- Reference public official documentation URLs or changelogs under **References** (never private `kb://` URIs); internal ADRs/specs may be listed alongside them.
- Record `Skills updated` (write `None (checked)` after verifying, or list updates).
- Never commit secrets, API keys, signing keystores, or real student data.
- Make sure GitHub Actions CI (`Check`, `Backend`, and `PR Hygiene`) passes. Once multiple contributors collaborate on `main`, enable required approvals (≥ 1) and code-owner reviews in GitHub branch protection.

## License

Chalkmate is licensed under the [Apache License 2.0](LICENSE). Under Section 5 of the Apache License 2.0, any contribution intentionally submitted for inclusion in this repository is licensed under the same terms, without any additional terms or conditions.
