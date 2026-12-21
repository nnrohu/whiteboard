# core:testing

**Owner:** A7 QA · **Layer:** Test

## Purpose
Fakes for every `core:domain` interface, test rules and fixture boards. Used only from test source sets.

## Public API
Types other modules may use live in `com.chalkmate.core.testing.api`. Everything else is `internal`.

| Type | What it does |
| --- | --- |
| `FakeBoardReader` | Snapshot-backed `BoardReader` fake for UI/rendering tests without an op log |
| `FakeBoardRepository` | In-memory append-only fake implementing `BoardReader`, `OpLogReader`, and `OpLogWriter`, with `failNextAppendAfter`, `fullReadCount`, `observeEmissionCount`, `writeCount`, and `resetReadCounts` (`S2-04`) |
| `FakeTeacherIdProvider` | Lazy deterministic `TeacherIdProvider` fake without disk persistence |
| `FakeSessionSettingsRepository` | Reactive atomic `SessionSettingsRepository` fake with failure injection and reset |
| `FakeClock`, `FakeIdGenerator` | Controllable `kotlin.time.Clock` and deterministic ULID-backed `IdGenerator` |
| `FakeDispatcherProvider` | Single-scheduler `TestDispatcher`-backed `DispatcherProvider` for unit tests |
| `FixtureBoards` | Deterministic fixture op lists (`empty`, `onePageOfStrokes`, `severalPages`, `thousandStrokeBoard`), `fixtures/benchmark-1000-strokes.json` export, and Sprint 2 aliases `allGroupNamed()` / `allRejectedGroupLogs()` |
| `GroupFixtureLogs`, `RejectedFixtureLog` | Valid and rejected ADR 0008 group and page-delete fixture logs (`S2-04`) |

## Allowed dependencies
`core:domain`. See [docs/architecture.md](../../docs/architecture.md#modules); anything else fails the build.

## How to test
- Unit tests: `./gradlew :core:testing:test`
- Fakes for `core:domain` interfaces live in `core:testing`.
