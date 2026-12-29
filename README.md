# Chalkmate

[![CI](https://github.com/nnrohu/whiteboard/actions/workflows/ci.yml/badge.svg)](https://github.com/nnrohu/whiteboard/actions/workflows/ci.yml)
[![License: Apache-2.0](https://img.shields.io/badge/License-Apache_2.0-blue.svg)](LICENSE)
![minSdk 24](https://img.shields.io/badge/minSdk-24-3DDC84.svg)
![targetSdk 37](https://img.shields.io/badge/targetSdk-37-3DDC84.svg)
![Kotlin 2.5.0](https://img.shields.io/badge/Kotlin-2.5.0-7F52FF.svg)

A local-first Android whiteboard for classroom teachers, built with Kotlin, Jetpack Compose, Jetpack Ink, and Clean Architecture — designed around a single auditable `CanvasOp` operation log that will also govern a future AI teaching assistant.

> **Status:** Signed beta releases live on [GitHub Releases](https://github.com/nnrohu/whiteboard/releases) (latest shipped: **`v0.16.0`**, `versionCode = 15`; `applicationId = com.advik.whiteboard`). Ships an offline **Geometry Box** (`Ruler`, `Protractor 180°`, `Perigon 360°`, `Compass`, **`Set Square` `45°`/`30°–60°`** with live readouts and single-step undo), **Lasso `Flip H`/`Flip V`**, a searchable offline **110-card Formula Reference Library** (`Insert formula` + non-auto-sending `Solve with SymPy` pre-fill), **15 categorized classroom diagram templates**, live SymPy **`Solve / Simplify / Factor / Expand`** with **`Use as input`** & **`Ask Autopilot to explain`** handoff (zero auto-send) on Chalkmate's HTTPS beta gateway (`https://3.6.120.164.sslip.io`, persistent **`Clear`** opt-out), `LINE`/`ARROW` angle snapping, and expandable `"Pages"` quick-search — with zero API keys or SymPy in the APK.

## Features

| Area | Status | Details |
| --- | --- | --- |
| Offline drawing & ink | Implemented | Jetpack Ink pen, highlighter, eraser, thickness presets, stylus-only mode, light/dark themes, undo/redo, compact `"Insert"` menu on phones (`< 600 dp`) |
| Teaching elements & editing | Implemented | Shapes (5 kinds + Filled + `LINE`/`ARROW` angle snapping), offline **Geometry Box** (`Ruler`, `Protractor 180°`, `Perigon 360°`, `Compass`, **`Set Square` `45°`/`30°–60°`** with live readouts), **15 offline Diagram templates** (3 quick favorites + categorized `"More diagrams…"` dialog), Text (Hand/Print + Devanagari), offline LaTeX Equations with live serif preview + **110-card Formula Library** + optional SymPy **`Solve / Simplify / Factor / Expand`**, **`Use as input`**, & **`Ask Autopilot to explain`** (zero auto-send), Photo Picker EXIF-stripped images with required `alt`, lasso move/resize/rotate (`-15°`/`+15°`/`90°`/`Reset`)/**flip (`Flip H`/`Flip V`)**/z-order/copy/paste/duplicate/delete (compact `"Arrange"` menu on phones `< 600 dp`), Ink-to-Shape snap |
| Pages, Present & Share | Implemented | Plain/ruled/grid/dots backgrounds, titles, add/delete/duplicate/clear/reorder/jump with shared cached `16:9` mini-thumbnails and expandable `"Pages"` quick-search (number/title/text/equation), PDF import (20-page streaming cap), Present mode (laser, spotlight, curtain, timer, `"Pages"` thumbnails, clicker keys), Notes PDF export (`All pages` / `Current page`, title header, page numbers), single-page PNG, `.chalkmate` `v1`/`v2` backup export/import |
| Multi-board Home & Settings | Implemented | 16:9 thumbnails, starter Templates, search, sort, board tags, duplicate/rename/delete, theme/default-paper/stylus/width settings, dry-page preview cache clear, app version label, About & privacy |
| On-device handwriting (`core:recognition`) | Implemented | Opt-in English & Hindi ML Kit Digital Ink `19.0.0` (pack downloaded only on explicit teacher tap; inference runs offline on-device) |
| Single write path & fast open | Implemented | Append-only `CanvasOp` op log in Room (`canvas-ops` `1.6`), dry-page PNG cache, saved-image-first open, Baseline Profile & Macrobenchmarks |
| Security & permissions | Verified | Exact 6 allow-listed release permissions ([ADR 0015](docs/adr/0015-mlkit-digital-ink-and-network-allowlist.md), [ADR 0016](docs/adr/0016-mlkit-workmanager-transitive-permissions.md)), `android:allowBackup="false"` with explicit XML exclude rules, zero storage/camera/mic/location permissions, zero accounts, zero board uploads; see [threat-model.md](docs/security/threat-model.md) |
| AI lesson assistant (`core:network`, `core:ai`, `feature:autopilot`, `backend/agent-gateway/`, `backend/tools/`) | Autopilot v4 + beta gateway | Strict `agent-tools` `1.1` contract (`1.0`-compatible), FastAPI gateway on Lightsail HTTPS (`3.6.120.164.sslip.io`, Caddy scanner blocks + daily SQLite WAL backups), `Settings -> Test connection`, persistent `Clear` offline opt-out, `backend/tools/` AST-whitelisted SymPy `1.14.0` (`POST /v1/tools/math/solve`, zero raw expression logging), `Quick starters`, human page labels, per-item checkboxes + `create_page` cascade, `Regenerate` / `Retry`, new-page jump, `"AI"` badge overlay, and grouped Undo/Redo |

## Prerequisites

- **JDK 17+** to run Gradle (CI uses **Temurin JDK 21**).
- **Android Studio 2026.2** (the repository pins AGP `9.5.3`, Kotlin `2.5.0`, and Compose BOM `2026.12.00`; see [docs/architecture.md](docs/architecture.md#open-decisions)).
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
| `docs/` | Architecture guide, glossary, ADRs, specs, security threat model, release checklists, and sprint plans |

## Documentation

- Contributor guide: [CONTRIBUTING.md](CONTRIBUTING.md)
- Agent & engineering rules: [AGENTS.md](AGENTS.md)
- Architecture & dependency rules: [docs/architecture.md](docs/architecture.md)
- Domain glossary: [docs/glossary.md](docs/glossary.md)
- Threat model & privacy baseline: [docs/security/threat-model.md](docs/security/threat-model.md)
- Play Store listing & Data safety draft: [docs/release/play-store-listing.md](docs/release/play-store-listing.md)
- Teacher beta release checklist: [docs/release/teacher-beta-checklist.md](docs/release/teacher-beta-checklist.md)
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
