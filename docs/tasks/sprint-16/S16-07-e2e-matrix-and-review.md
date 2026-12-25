# S16-07: `OfflineV8E2eTest`, 3-target matrix & `sprint-16-review.md`

## Goal
Add `OfflineV8E2eTest.kt` (`PG2`, `PR4`, `ST4`), run all 5 suites sequentially on `SM-M526B` + `StartupBenchmark`, `Pixel_Tablet` (API 36), and `Api24_Tablet` (API 24), verify permissions/`testpdfprovider`/backup rules, and write `sprint-16-review.md`.

## Assigned role
A7 QA / A9 Security reviewer

## Paths
- `e2e/`, `docs/tasks/sprint-16/sprint-16-review.md`

## Acceptance criteria
- [ ] All 3 targets green (`Api24_Tablet` with 2 known `am kill` skips); zero emulators left running
- [ ] Cached `StartupBenchmark` medians `< 1,000 ms` and `Invalid component registrar: 0`
- [ ] Exact 6 allow-listed permissions (`status: OK`), `allowBackup="false"`, and `testpdfprovider = 0`
