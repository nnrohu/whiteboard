# S14-08: E2E, `SM-M526B` + `StartupBenchmark`, API 24/36 matrix & review

## Goal
Add `OfflineV6E2eTest.kt` (`TB2`, `RT1`, `PDF4`), run `:core:ink`, `:core:data`, `:core:recognition`, `:app`, `:e2e`, and `StartupBenchmark` on `SM-M526B` plus `Pixel_Tablet` (API 36) and `Api24_Tablet` (API 24) sequentially with clean shutdown, and write `docs/tasks/sprint-14/sprint-14-review.md`.

## Assigned role
A7 QA / A9 Security reviewer

## Paths
- `e2e/`, `docs/tasks/sprint-14/sprint-14-review.md`

## Acceptance criteria
- [ ] All device/emulator suites green (`Api24_Tablet` with 2 known `am kill` skips); zero emulators left running
- [ ] Cached `StartupBenchmark` medians `< 1,000 ms` and `Invalid component registrar`: `0`
- [ ] Exact 6 allow-listed release permissions verified (`disallowed: none`, `status: OK`)
