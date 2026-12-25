# feature:autopilot

**Owner:** A5 Feature builder · **Layer:** UI

## Purpose
Autopilot: the AI plans and draws a whole lesson, which the teacher reviews before presenting.

## Public API
Types other modules may use live in `com.chalkmate.feature.autopilot.api`. Everything else is `internal`.

| Type | What it does |
| --- | --- |
| `AutopilotRoute`, `AutopilotScreen` | Stateless Compose prompt -> streaming status -> draft preview -> explicit `Accept & apply` / `Discard` UI (`S17-06`, ADR 0017) |
| `AutopilotViewModel` | Hilt ViewModel coordinating `GenerateLessonPlanUseCase` and `AcceptAiDraftUseCase` with zero unreviewed board writes |
| `AutopilotUiState`, `AutopilotPhase`, `AutopilotDraftItem`, `AutopilotDraftKind` | Immutable state and human-readable preview models |

## Allowed dependencies
`core:domain`, `core:ui`, `core:designsystem`. Never another feature. See [docs/architecture.md](../../docs/architecture.md#modules); anything else fails the build.

## How to test
- Unit tests: `./gradlew :feature:autopilot:testDebugUnitTest`
- Fakes for `core:domain` interfaces live in `core:testing`.
