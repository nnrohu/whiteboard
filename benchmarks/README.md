# benchmarks

**Owner:** A7 QA · **Layer:** Test (`com.android.test`)

## Purpose
Jetpack Macrobenchmark tests (`S1-21`) targeting `:app`'s `benchmark` build type from a separate process (`self-instrumenting = true`).

## Allowed dependencies
`core:testing` and test runner / benchmark / UI Automator libraries (`targetProjectPath = ":app"` supplies only the target APK). See [docs/architecture.md](../docs/architecture.md#modules).

## How to run
- Build APK: `./gradlew :benchmarks:assemble`
- Run on a physical device: `./gradlew :benchmarks:connectedCheck`
- Local emulator smoke check only (not for performance numbers):
  `./gradlew :benchmarks:connectedCheck -Pandroid.testInstrumentationRunnerArguments.androidx.benchmark.suppressErrors=EMULATOR`
