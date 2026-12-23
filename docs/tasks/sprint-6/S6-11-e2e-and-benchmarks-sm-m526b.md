# S6-11: tests: Sprint 6 E2E and startup benchmark check on `SM-M526B`

## Goal
Verify Present mode, lasso move/duplicate/delete, editable page titles and single-page PNG share end-to-end on `SM-M526B`, and confirm cold-start and zoom/pan benchmarks do not regress.

## Assigned role
A7 QA

## Spec and design
- Spec: [docs/specs/present-and-canvas-editing.md](../../specs/present-and-canvas-editing.md); covers [PR2](../../specs/present-and-canvas-editing.md#present-mode-pr1pr4), [LS4](../../specs/present-and-canvas-editing.md#lasso-selection--editing-ls1ls4), [PT2](../../specs/present-and-canvas-editing.md#editable-page-titles-pt1pt2), [PNG2](../../specs/present-and-canvas-editing.md#single-page-png-share-png1png2), [V1](../../specs/present-and-canvas-editing.md#verification--carry-overs-v1v3)

## Depends on
[S6-10](S6-10-app-wire-present-and-png-exporter.md)

## Paths
- `e2e/src/main/`
- `docs/tasks/sprint-6/sprint-6-review.md`

## In scope / out of scope
- In: UI Automator E2E tests on `SM-M526B` covering: open Present mode -> Next/Prev/page list -> toggle Laser -> Exit; lasso-select stroke -> move/duplicate/delete -> Undo/Redo -> force-stop; edit & clear page title -> force-stop; switch Share to PNG -> export opens share sheet
- In: run `StartupBenchmark` (`EmptyBoard`, `HomeFiftyBoards`, `SeededBoard`, `NoPageCacheProfile`) and record medians vs Sprint 5 (`477 ms`, `350 ms`, `518 ms`, `1,080 ms`)
- Out: emulator matrix runs (handled by `S6-12`)

## Contracts touched
None

## Acceptance criteria
- [ ] All `:e2e:connectedDebugAndroidTest` tests pass on `SM-M526B`
- [ ] Cached cold-start medians remain `< 1,000 ms` with no meaningful regression in `NoPageCacheProfile`
- [ ] Results recorded in `docs/tasks/sprint-6/sprint-6-review.md`

## Definition of done
CI green, reviewed by A0, docs updated by A10. Under ~400 changed lines.
