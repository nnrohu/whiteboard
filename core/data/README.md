# core:data

**Owner:** A6 Data and sync · **Layer:** Data

## Purpose
Room database, the append-only op log, repository implementations and the sync worker. The only module that touches Room.

## Public API
Types other modules may use live in `com.chalkmate.core.data.api`. Everything else is `internal`.

No public types yet; Hilt (`SingletonComponent`) binds:
- `RoomBoardRepository` + `ChalkmateDatabase` (append-only `canvas_ops` table, exported schema still v1 under `schemas/`) to `BoardReader`, `OpLogReader`, and `OpLogWriter` from `core:domain` (`OpLogDatabaseModule`). Reads and decodes each board's op log once into a rebuildable in-memory cache keyed by `lastSeq` (`S2-08`), syncing deltas via `CanvasOpDao.getByBoardIdAfter` and `CanvasOpDao.observeMaxSeq`. Undecodable stored rows raise/emit `CorruptOpLogException` and block writes to that board (`Q5`).
- `DataStoreTeacherIdProvider` and `DataStoreSessionSettingsRepository` (Preferences DataStore) to `TeacherIdProvider` and `SessionSettingsRepository` from `core:domain` (`SettingsModule`). Persists `stylusOnly` via `KEY_STYLUS_ONLY` (`stylus_only`, default `false`) and recovers from DataStore read `IOException`s by emitting default settings (`R1`).

| Type | What it does |
| --- | --- |
| | |

## Allowed dependencies
`core:domain`, `core:model`, `core:network`. See [docs/architecture.md](../../docs/architecture.md#modules); anything else fails the build.

## How to test
- Unit tests: `./gradlew :core:data:testDebugUnitTest`
- Instrumented Room & DataStore tests (requires an emulator/device): `./gradlew :core:data:connectedDebugAndroidTest`
- Fakes for `core:domain` interfaces live in `core:testing`.
