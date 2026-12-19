# core:data

**Owner:** A6 Data and sync · **Layer:** Data

## Purpose
Room database, the append-only op log, repository implementations and the sync worker. The only module that touches Room.

## Public API
Types other modules may use live in `com.chalkmate.core.data.api`. Everything else is `internal`.

No public types yet; Hilt (`SingletonComponent`) binds:
- `RoomBoardRepository` + `ChalkmateDatabase` (append-only `canvas_ops` table, exported schema v1 under `schemas/`) to `BoardReader`, `OpLogReader`, and `OpLogWriter` from `core:domain` (`OpLogDatabaseModule`).
- `DataStoreTeacherIdProvider` and `DataStoreSessionSettingsRepository` (Preferences DataStore) to `TeacherIdProvider` and `SessionSettingsRepository` from `core:domain` (`SettingsModule`).

| Type | What it does |
| --- | --- |
| | |

## Allowed dependencies
`core:domain`, `core:model`, `core:network`. See [docs/architecture.md](../../docs/architecture.md#modules); anything else fails the build.

## How to test
- Unit tests: `./gradlew :core:data:testDebugUnitTest`
- Instrumented Room & DataStore tests (requires an emulator/device): `./gradlew :core:data:connectedDebugAndroidTest`
- Fakes for `core:domain` interfaces live in `core:testing`.
