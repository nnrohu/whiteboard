# feature:autopilot

**Owner:** A5 Feature builder · **Layer:** UI

## Purpose
Autopilot: the AI plans and draws a whole lesson, which the teacher reviews before presenting.

## Public API
Types other modules may use live in `com.chalkmate.feature.autopilot.api`. Everything else is `internal`.

| Type | What it does |
| --- | --- |
| `AutopilotRoute`, `AutopilotScreen` | Stateless Compose prompt (with one-tap quick-starter chips, pre-fill only) -> streaming status -> page-grouped draft preview with human-readable existing-page labels and per-item checkboxes (`create_page` cascades to dependent `tempPageId` items) -> explicit `Accept & apply` / `Discard` / `Regenerate` (and `Retry` on error), plus `Open Settings` on the unconfigured banner (`S17-06`, `S18-05`, `S19-05`, `S20-05`, ADR 0017, ADR 0019) |
| `AutopilotViewModel` | Hilt ViewModel coordinating `GenerateLessonPlanUseCase`, `AcceptAiDraftUseCase` (with `selectedToolCallIds` and `appliedFirstCreatedPageId` return), optional `BoardReader` page-label lookup, and optional `GatewayEndpointRepository` live configuration observation with zero unreviewed board writes |
| `AutopilotUiState`, `AutopilotPhase`, `AutopilotDraftItem`, `AutopilotPreviewGroup`, `AutopilotDraftKind` | Immutable state and page-grouped preview models |

## Allowed dependencies
`core:domain`, `core:ui`, `core:designsystem`. Never another feature. See [docs/architecture.md](../../docs/architecture.md#modules); anything else fails the build.

## How to test
- Unit tests: `./gradlew :feature:autopilot:testDebugUnitTest`
- Fakes for `core:domain` interfaces live in `core:testing`.
