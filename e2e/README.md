# e2e

**Owner:** A7 QA · **Layer:** Test (`com.android.test`)

## Purpose
Self-instrumenting UI Automator tests (`S1-20`) targeting `:app` from a separate process so tests can force-stop and relaunch the app without terminating the test runner.

## Allowed dependencies
`core:testing` and AndroidX Test / UI Automator libraries (`targetProjectPath = ":app"` supplies only the target APK). See [docs/architecture.md](../docs/architecture.md#modules).

## How to run
- Build APK: `./gradlew :e2e:assemble`
- Run on a connected device or emulator: `./gradlew :e2e:connectedCheck`
