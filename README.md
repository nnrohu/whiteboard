# Chalkmate

[![CI](https://github.com/nnrohu/whiteboard/actions/workflows/ci.yml/badge.svg)](https://github.com/nnrohu/whiteboard/actions/workflows/ci.yml)
[![License: Apache-2.0](https://img.shields.io/badge/License-Apache_2.0-blue.svg)](LICENSE)
![minSdk 24](https://img.shields.io/badge/minSdk-24-3DDC84.svg)
![targetSdk 37](https://img.shields.io/badge/targetSdk-37-3DDC84.svg)
![Kotlin 2.4.21](https://img.shields.io/badge/Kotlin-2.4.21-7F52FF.svg)

An offline-first Android whiteboard for teachers, built with Kotlin, Jetpack Compose, Jetpack Ink, and Clean Architecture — designed to host an AI teaching assistant that plans lessons and draws on the board through a single auditable operation log.

> **Status:** Early development (`0.1.0`, pre-1.0). The core offline whiteboard and multi-board management are implemented; AI, recognition, presentation, and sharing modules are scaffolded.

## Features

| Area | Status | Details |
| --- | --- | --- |
| Offline drawing & ink | Implemented | Jetpack Ink pen, highlighter, eraser, stylus-only mode, colour palette (light & dark themes), undo/redo, page management |
| Multi-board home screen | Implemented | Create, rename, and delete boards; Navigation 3 routing; persistent scroll position and last opened page per board |
| Single write path | Implemented | Append-only `CanvasOp` op log persisted in Room (`canvas-ops` v1.2 JSON Schema contract) |
| Fast open & dry-page caching | Implemented | Revision-keyed on-disk dry-page PNG cache, saved-image-first rendering, Baseline Profile & Macrobenchmarks |
| Adaptive layout & accessibility | Implemented | Phone portrait, compact-height landscape, and tablet layouts; TalkBack labels, Compose accessibility checks, Roborazzi screenshot tests |
| Handwriting recognition (`core:recognition`) | Planned | ML Kit Digital Ink integration |
| AI lesson assistant (`core:ai`, `backend/`) | Planned | Backend gateway + validated tool calls mapped to `CanvasOp`s (no API keys or `INTERNET` permission in the app today) |
| Present, share & settings features | Planned | Scaffolded feature modules ready for implementation |

## Prerequisites

- **JDK 17+** to run Gradle (CI uses **Temurin JDK 21**).
- **Android Studio 2025.3** (the repository pins AGP `9.2.1`, Kotlin `2.4.21`, and Compose BOM `2026.09.00` for compatibility; see [docs/architecture.md](docs/architecture.md#open-decisions)).
- **Android SDK API 37** (`compileSdk` / `targetSdk` 37, `minSdk` 24).

## Quick start

```bash
git clone https://github.com/nnrohu/whiteboard.git
cd whiteboard

# Build the debug APK
./gradlew assembleDebug

# Run everything CI enforces (ktlint, detekt, Android Lint, unit tests, Konsist, contracts, module graph)
./gradlew check
```

To auto-format Kotlin files before committing:

```bash
./gradlew ktlintFormat
```

See [CONTRIBUTING.md](CONTRIBUTING.md) for screenshot tests, connected device tests, benchmarks, and PR conventions.

## Architecture & project layout

Every board change — from a teacher's pen stroke today to an AI tool call in the future — flows through a versioned `CanvasOp` record in [`contracts/canvas-ops.schema.json`](contracts/canvas-ops.schema.json).

| Path | Description |
| --- | --- |
| `app/` | Hilt wiring, Navigation 3 host, `Application` class, generated Baseline/Startup Profiles |
| `core/` | Shared layers: `model`, `domain` (pure Kotlin), `data`, `network`, `ink`, `recognition`, `ai`, `designsystem`, `ui`, `testing` |
| `feature/` | Independent screen families: `home`, `board`, `autopilot`, `present`, `share`, `settings` |
| `build-logic/` | Gradle convention plugins (`chalkmate.*`) |
| `gradle/libs.versions.toml` | Single source of truth for dependency versions |
| `contracts/` | JSON Schemas shared between the Android app and future backend, with fixture tests |
| `architecture-tests/` | Konsist rules enforcing layer boundaries and pure-Kotlin modules |
| `baselineprofile/` | Macrobenchmark Baseline Profile & Startup Profile generator |
| `benchmarks/` | Cold-start and interaction Macrobenchmarks |
| `e2e/` | Self-instrumenting UI Automator end-to-end tests |
| `docs/` | Architecture guide, glossary, ADRs, specs, and sprint plans |

## Documentation

- Contributor guide: [CONTRIBUTING.md](CONTRIBUTING.md)
- Agent & engineering rules: [AGENTS.md](AGENTS.md)
- Architecture & dependency rules: [docs/architecture.md](docs/architecture.md)
- Domain glossary: [docs/glossary.md](docs/glossary.md)
- Architecture Decision Records: [docs/adr/](docs/adr/)
- Feature specifications: [docs/specs/](docs/specs/)
- Roadmap & plan: [docs/plan.md](docs/plan.md)
- Changelog: [CHANGELOG.md](CHANGELOG.md)

## Contributing

Contributions from both humans and coding agents are welcome. Please read [CONTRIBUTING.md](CONTRIBUTING.md), [AGENTS.md](AGENTS.md), and our [Code of Conduct](CODE_OF_CONDUCT.md) before opening a pull request.

## Security

Please report security vulnerabilities privately via [GitHub Security Advisories](https://github.com/nnrohu/whiteboard/security/advisories/new). Do not open public issues for security bugs. See [SECURITY.md](SECURITY.md) for details.

## License

Chalkmate is licensed under the [Apache License 2.0](LICENSE).
