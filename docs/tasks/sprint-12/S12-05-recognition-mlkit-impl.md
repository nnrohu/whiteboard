# S12-05: recognition: ML Kit Digital Ink `19.0.0` implementation

## Goal
Add `com.google.mlkit:digital-ink-recognition:19.0.0` in `gradle/libs.versions.toml` and `core/recognition/build.gradle.kts`, declare `INTERNET` + `ACCESS_NETWORK_STATE` in `core/recognition/src/main/AndroidManifest.xml`, implement `MlKitStrokeRecognizer` and `MlKitHandwritingModelManager` (zero auto-download; explicit download/delete; `CancellationException`-safe task awaiting; point/timestamp mapping), and bind via Hilt.

## Assigned role
A3 Recognition / A9 Security reviewer

## Paths
- `gradle/libs.versions.toml`, `core/recognition/`

## Acceptance criteria
- [ ] Only `core:recognition` imports `com.google.mlkit.vision.digitalink.*` (`ARCH-003`)
- [ ] R8/shrink release check passes with no missing rules
- [ ] `:core:recognition:check :architecture-tests:test` pass
