# core:domain

**Owner:** A0 Architect · **Layer:** Domain (pure Kotlin)

## Purpose
Use cases (one action each) and the focused domain interfaces other layers implement (`BoardReader`, `OpLogReader`, `OpLogWriter`, `TeacherIdProvider`, `SessionSettingsRepository`, `IdGenerator`, `DispatcherProvider`). Exposes `core:model` and `kotlinx.coroutines` as `api` dependencies.

## Public API
Types other modules may use live in `com.chalkmate.core.domain.api`. Everything else is `internal`.

| Type | What it does |
| --- | --- |
| `BoardReader` | Read-only reactive and suspend queries for known board IDs and reconstructed `Board` state |
| `OpLogReader` | Read-only reactive and suspend access to a board's append-only `CanvasOp` log |
| `OpLogWriter`, `InvalidCanvasOpException` | Single validated atomic write path for appending `CanvasOp` records (`ADR 0002`, `ADR 0006`) |
| `TeacherIdProvider` | Supplies the persistent local teacher `UserId` (`u_<ulid>`) for teacher-authored ops |
| `SessionSettingsRepository`, `SessionSettings`, `DrawingTool` | Reactive persistence and transition rules for active board/page, tool, and per-tool colour tokens |
| `IdGenerator` | Generates schema-valid typed IDs (`OpId`, `BoardId`, `PageId`, `ElementId`, `UserId`, `RunId`) |
| `DispatcherProvider` | Injectable `main`, `io`, and `default` `CoroutineDispatcher` contract (`ARCH-002` pure Kotlin) |
| `OpenOrCreateBoardUseCase` | Opens an existing board or creates one with a `system/template` plain first page |
| `AddStrokeUseCase` | Atomically appends one `add_element` stroke op per finished part with teacher author |
| `EraseStrokesUseCase` | Atomically appends one `remove_element` op per erased stroke ID with teacher author |
| `AddPageUseCase` | Inserts a new plain page directly after a given page with teacher author |
| `UndoUseCase`, `RedoUseCase` | Appends ADR 0006 inverse ops for undo/redo while protecting the `system/template` first page |
| `ObserveBoardHistoryUseCase` | Observes a board's reduced scene graph and two-stack undo/redo state off the main thread |

## Allowed dependencies
`core:model`. Imports limited to the Kotlin stdlib, `kotlinx.coroutines`, `kotlinx.serialization` and `javax.inject`. See [docs/architecture.md](../../docs/architecture.md#modules); anything else fails the build (`ARCH-002`, `ARCH-004`, `ARCH-005`, `checkModuleDependencies`).

## How to test
- Unit tests: `./gradlew :core:domain:test`
- Fakes for `core:domain` interfaces live in `core:testing`.
