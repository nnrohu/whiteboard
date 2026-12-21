# core:domain

**Owner:** A0 Architect · **Layer:** Domain (pure Kotlin)

## Purpose
Use cases (one action each) and the focused domain interfaces other layers implement (`BoardReader`, `OpLogReader`, `OpLogWriter`, `PageDeleter`, `TeacherIdProvider`, `SessionSettingsRepository`, `IdGenerator`, `DispatcherProvider`). Exposes `core:model` and `kotlinx.coroutines` as `api` dependencies.

## Public API
Types other modules may use live in `com.chalkmate.core.domain.api`. Everything else is `internal`.

| Type | What it does |
| --- | --- |
| `BoardReader` | Read-only reactive and suspend queries for known board IDs and reconstructed `Board` state (raises/emits `CorruptOpLogException` on undecodable rows) |
| `OpLogReader` | Read-only reactive and suspend access to a board's append-only `CanvasOp` log (raises/emits `CorruptOpLogException` on undecodable rows) |
| `OpLogWriter`, `InvalidCanvasOpException`, `CorruptOpLogException` | Single validated atomic write path for appending single or grouped `CanvasOp` records (`ADR 0002`, `ADR 0006`, `ADR 0008`), plus corrupt-log error (`Q5`) |
| `PageDeleter` | Fun interface for deleting a non-last page in a single grouped write (`DP1`–`DP4`, `DP8`) |
| `TeacherIdProvider` | Supplies the persistent local teacher `UserId` (`u_<ulid>`) for teacher-authored ops |
| `SessionSettingsRepository`, `SessionSettings`, `DrawingTool` | Reactive persistence and transition rules for active board/page, tool, per-tool colour tokens, and `stylusOnly` (`SO1`) |
| `IdGenerator` | Generates schema-valid typed IDs (`OpId`, `BoardId`, `PageId`, `ElementId`, `GroupId`, `UserId`, `RunId`) |
| `DispatcherProvider` | Injectable `main`, `io`, and `default` `CoroutineDispatcher` contract (`ARCH-002` pure Kotlin) |
| `OpenOrCreateBoardUseCase` | Opens an existing board or creates one with a `system/template` plain first page |
| `AddStrokeUseCase` | Atomically appends `add_element` stroke ops (`1.0` single part; shared `groupId` / `1.1` multi-part) with teacher author |
| `EraseStrokesUseCase` | Atomically appends `remove_element` ops (`1.0` single ID; shared `groupId` / `1.1` multiple distinct IDs) with teacher author |
| `AddPageUseCase` | Inserts a new plain page directly after a given page with teacher author |
| `DeletePageUseCase` | Implements `PageDeleter`; removes elements top-down then `remove_page` in one grouped write (`1.1` if non-empty, `1.0` if empty), allowing system first page deletion when other pages exist |
| `UndoUseCase`, `RedoUseCase` | Appends ADR 0006/0008 inverse op groups via `undoGroup`/`redoGroup` (`invoke` retained as compatibility helper) |
| `ObserveBoardHistoryUseCase` | Incrementally observes a board's reduced scene graph and two-stack group undo/redo state off the main thread |

## Allowed dependencies
`core:model`. Imports limited to the Kotlin stdlib, `kotlinx.coroutines`, `kotlinx.serialization` and `javax.inject`. See [docs/architecture.md](../../docs/architecture.md#modules); anything else fails the build (`ARCH-002`, `ARCH-004`, `ARCH-005`, `checkModuleDependencies`).

## How to test
- Unit tests: `./gradlew :core:domain:test`
- Fakes for `core:domain` interfaces live in `core:testing`.
