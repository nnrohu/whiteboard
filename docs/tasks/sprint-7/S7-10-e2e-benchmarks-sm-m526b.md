# S7-10: tests: Sprint 7 E2E and `StartupBenchmark` on `SM-M526B`

## Goal
Verify shapes, text, mixed lasso move/resize/duplicate/delete and page reordering end-to-end on `SM-M526B`, and confirm cold-start benchmarks stay under target.

## Assigned role
A7 QA

## Paths
- `e2e/src/main/`
- `docs/tasks/sprint-7/sprint-7-review.md`

## Acceptance criteria
- [ ] All `:e2e:connectedDebugAndroidTest` tests pass on `SM-M526B`
- [ ] Cached `StartupBenchmark` medians stay `< 1,000 ms` with no meaningful regression in `NoPageCacheProfile`
- [ ] Results recorded in `docs/tasks/sprint-7/sprint-7-review.md`
