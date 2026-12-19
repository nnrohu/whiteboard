# core:testing

**Owner:** A7 QA · **Layer:** Test

## Purpose
Fakes for every `core:domain` interface, test rules and fixture boards. Used only from test source sets.

## Public API
Types other modules may use live in `com.chalkmate.core.testing.api`. Everything else is `internal`.

| Type | What it does |
| --- | --- |
| `FakeBoardRepository` | In-memory append-only fake implementing `BoardReader`, `OpLogReader`, and `OpLogWriter` |
| `FakeTeacherIdProvider` | Lazy deterministic `TeacherIdProvider` fake without disk persistence |
| `FakeSessionSettingsRepository` | Reactive atomic `SessionSettingsRepository` fake with failure injection and reset |
| `FakeClock`, `FakeIdGenerator` | Controllable `kotlin.time.Clock` and deterministic ULID-backed `IdGenerator` |
| `FakeDispatcherProvider` | Single-scheduler `TestDispatcher`-backed `DispatcherProvider` for unit tests |

## Allowed dependencies
`core:domain`. See [docs/architecture.md](../../docs/architecture.md#modules); anything else fails the build.

## How to test
- Unit tests: `./gradlew :core:testing:test`
- Fakes for `core:domain` interfaces live in `core:testing`.
