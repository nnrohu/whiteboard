# S15-07: E2E, `SM-M526B` + `StartupBenchmark`, API 24/36 matrix & review

## Goal
Add `OfflineV7E2eTest.kt` (`LS7` compact `"Arrange"` menu, `PG1` `"Pages"` sheet thumbnails), run all 5 suites sequentially on `SM-M526B` + `StartupBenchmark`, `Pixel_Tablet` (API 36), and `Api24_Tablet` (API 24), and write `docs/tasks/sprint-15/sprint-15-review.md`.

## Assigned role
A7 QA / A9 Security reviewer

## Paths
- `e2e/`, `docs/tasks/sprint-15/sprint-15-review.md`

## Acceptance criteria
- [ ] All device/emulator suites green (`Api24_Tablet` with 2 known `am kill` skips); zero emulators left running
- [ ] Cached `StartupBenchmark` medians `< 1,000 ms` and `Invalid component registrar: 0`
- [ ] Exact 6 allow-listed release permissions verified (`disallowed: none`, `status: OK`)
