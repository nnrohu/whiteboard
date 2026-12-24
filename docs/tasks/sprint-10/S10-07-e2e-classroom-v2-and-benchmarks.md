# S10-07: tests: `ClassroomV2E2eTest` and `StartupBenchmark` verification on `SM-M526B`

## Goal
Add `e2e/src/main/kotlin/com/chalkmate/e2e/ClassroomV2E2eTest.kt` verifying cross-page Copy/Paste (incl. undo & force-stop) and Present-mode lesson timer controls end-to-end on `SM-M526B`, plus `AppPdfPageImporter` instrumented verification and `StartupBenchmark`.

## Assigned role
A7 QA

## Paths
- `e2e/src/main/`

## Acceptance criteria
- [ ] `:core:ink`, `:core:data`, `:app`, and `:e2e` suites green on `SM-M526B`
- [ ] All cached `StartupBenchmark` medians `< 1,000 ms`
