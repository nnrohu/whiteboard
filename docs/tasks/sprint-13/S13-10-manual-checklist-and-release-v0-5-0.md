# S13-10: manual checklist (`PENDING MANUAL`) & signed `v0.5.0` release

## Goal
Commit `docs/tasks/sprint-13/S13-10-results.md` (`PENDING MANUAL`, carrying over `S4-18`–`S12-09` plus Equation rendering/editing, `.chalkmate` tag backup round-trip, and cold ML Kit `"Checking…"` walkthroughs), bump `app/build.gradle.kts` to `versionName = "0.5.0"` and `versionCode = 4`, tag `v0.5.0`, verify `.github/workflows/release.yml`, and publish signed release notes.

## Assigned role
A7 QA (manual) / A8 DevOps & release

## Paths
- `docs/tasks/sprint-13/S13-10-results.md`, `app/build.gradle.kts`

## Acceptance criteria
- [ ] `S13-10-results.md` committed with status `PENDING MANUAL` (zero fabricated results)
- [ ] PRs merged with CI green; signed `v0.5.0` GitHub Release live as `Latest` with `chalkmate-v0.5.0.apk`, `chalkmate-v0.5.0.aab`, and `SHA256SUMS-v0.5.0.txt`
