# core:recognition

**Owner:** A3 Recognition · **Layer:** Platform

## Purpose
Handwriting to text (English and Hindi first), shape and maths typesetting with ML Kit Digital Ink. Implements `StrokeRecognizer`.

## Public API
Types other modules may use live in `com.chalkmate.core.recognition.api`. Everything else is `internal`.

No public types are exported directly; Hilt (`SingletonComponent`) binds:
- `MlKitHandwritingModelManager` to `HandwritingModelManager` (zero auto-download; explicit `downloadModel` / `deleteModel` / `isModelDownloaded` for `en-US` and `hi` packs, emits `HandwritingModelState.Checking` during initial lookup, caches verified `isModelDownloaded` results in memory until download/delete invalidation, `ADR 0015`, `HR1`, `HR3`).
- `MlKitStrokeRecognizer` to `StrokeRecognizer` (on-device ML Kit Digital Ink `19.0.0`, monotonically timed strokes, writing-area context, cache evicted on model deletion, `HR2`).

`core/recognition/src/main/AndroidManifest.xml` declares `INTERNET` and `ACCESS_NETWORK_STATE` solely for explicit on-demand language-pack downloads (`ADR 0015`).

## Allowed dependencies
`core:domain`, `com.google.mlkit:digital-ink-recognition:19.0.0` (ADR 0015 waiver). See [docs/architecture.md](../../docs/architecture.md#modules); anything else fails the build.

## How to test
- Unit tests: `./gradlew :core:recognition:testDebugUnitTest`
- Instrumented tests (device/emulator): `./gradlew :core:recognition:connectedDebugAndroidTest`
- Fakes for `core:domain` interfaces live in `core:testing`.
