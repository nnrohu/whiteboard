# S9-08: tests: `HomePolishE2eTest` and `StartupBenchmark` (50-board thumbnails)

## Goal
Verify template deck creation, board duplication (incl. force-stop persistence), and Home thumbnail rendering end-to-end on `SM-M526B`; confirm `StartupBenchmark` (especially `coldStartupHomeFiftyBoardsProfile`) stays `< 1,000 ms`.

## Assigned role
A7 QA

## Paths
- `e2e/src/main/`

## Acceptance criteria
- [ ] `:core:ink`, `:core:data`, `:app`, and `:e2e` suites green on `SM-M526B`
- [ ] All cached `StartupBenchmark` medians `< 1,000 ms`
