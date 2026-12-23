# S8-11: tests: `PowerToolsE2eTest`, `StartupBenchmark`, and API 24/36 matrix

## Goal
Verify duplicate/clear page, thickness presets, bring-to-front/send-to-back, and Home search/sort end-to-end on `SM-M526B`, confirm `StartupBenchmark` stays under target, and verify `Pixel_Tablet` + `Api24_Tablet`.

## Assigned role
A7 QA

## Paths
- `e2e/src/main/`, `docs/tasks/sprint-8/sprint-8-review.md`

## Acceptance criteria
- [ ] `:e2e` green on `SM-M526B`, `Pixel_Tablet`, and `Api24_Tablet` (2 known `am kill` skips on API 24)
- [ ] Cached `StartupBenchmark` medians `< 1,000 ms`
- [ ] Zero emulators left running after completion
