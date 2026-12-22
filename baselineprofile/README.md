# baselineprofile

**Owner:** A7 QA · **Layer:** Test (`com.android.test`, `androidx.baselineprofile`)

## Purpose
Generates checked-in Baseline Profiles and Startup Profiles (`S3-03`, `S3-15`, `F4`) targeting `:app`'s `nonMinifiedRelease` variant (`com.advik.whiteboard`) without needing `BenchmarkSeedProvider`.

## Generator
- `BaselineProfileGenerator`:
  - `generateStartupProfile` (`includeInStartupProfile = true`): cold start to the board or home screen.
  - `generateCriticalUserJourneys` (`includeInStartupProfile = false`): cold start, draw and erase a stroke, add and switch pages, navigate to Home via `All boards`, cold start directly to Home, and reopen a board from Home.

Outputs are merged into `app/src/main/generated/baselineProfiles/` (`baseline-prof.txt`, `startup-prof.txt`) because `:app` sets `mergeIntoMain = true`.

## Allowed dependencies
Macrobenchmark, AndroidX Test, UI Automator, and JUnit4 libraries (`targetProjectPath = ":app"`). See [docs/architecture.md](../docs/architecture.md#modules).

## How to run
On a connected Android 13 (API 33)+ device (no root required) or managed device:

```bash
./gradlew :app:generateBaselineProfile
```

Keep the screen awake and unlocked during collection.
