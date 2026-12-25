# S13-04: recognition: `Checking` state, download-status cache, and `androidTest`

## Goal
Emit `HandwritingModelState.Checking` during initial ML Kit MDD status lookup, cache verified `isModelDownloaded` results in memory (invalidated on `downloadModel` / `deleteModel`), and add `core/recognition/src/androidTest/kotlin/com/chalkmate/core/recognition/MlKitRecognitionInstrumentedTest.kt` verifying Android runtime init without auto-download.

## Assigned role
A3 Recognition / A7 QA

## Paths
- `core/recognition/`

## Acceptance criteria
- [ ] Repeat `isModelDownloaded` calls return cached state until download or delete mutates it
- [ ] Zero automatic model downloads on init or state observation
- [ ] `./gradlew :core:recognition:check :core:recognition:compileDebugAndroidTestKotlin :architecture-tests:test` pass
