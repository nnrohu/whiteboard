# S11-08: tests: `ClassroomV3E2eTest`, `SM-M526B` + `StartupBenchmark`, `Pixel_Tablet` / `Api24_Tablet`, and review

## Goal
Add `ClassroomV3E2eTest.kt`, run `:core:ink`, `:core:data`, `:app`, `:e2e`, and `StartupBenchmark` on `SM-M526B` plus `Pixel_Tablet` / `Api24_Tablet` matrix, shut down all emulators, and write `docs/tasks/sprint-11/sprint-11-review.md`.

## Assigned role
A7 QA

## Paths
- `e2e/src/main/`, `docs/tasks/sprint-11/sprint-11-review.md`

## Acceptance criteria
- [ ] All device/emulator suites green (`Api24_Tablet` with 2 known `am kill` skips)
- [ ] All cached `StartupBenchmark` medians `< 1,000 ms`
- [ ] Zero emulators left running
