# S5-11: tests: Sprint 5 E2E on `SM-M526B` and cold-start benchmark check

## Goal
Verify page backgrounds, direct page jump, Settings persistence, theme switching and offline PDF export end-to-end on the physical `SM-M526B`, and confirm cold-start benchmarks do not regress.

## Assigned role
A7 QA

## Spec and design
- Spec: [docs/specs/classroom-essentials.md](../../specs/classroom-essentials.md); covers [PJ1](../../specs/classroom-essentials.md#direct-page-jump), [PDF3](../../specs/classroom-essentials.md#offline-notes-pdf-export), [ST2](../../specs/classroom-essentials.md#settings)
- Design: [docs/design/](../../design/README.md), reference only; the spec wins

## Depends on
[S5-10](S5-10-app-wire-routes-theme-and-fileprovider.md)

## Paths
- `e2e/src/main/`
- `docs/tasks/sprint-5/sprint-5-review.md`

## In scope / out of scope
- In: UI Automator E2E tests on `SM-M526B` covering: switch background (`ruled`/`grid`/`dots`) -> Undo/Redo -> force-stop -> relaunch keeps background; add multiple pages -> jump via `"Page n of m"` sheet; change Theme & default background in Settings -> persist across force-stop; trigger Share PDF and confirm Android share sheet opens with `application/pdf`
- In: run `StartupBenchmark` (`EmptyBoard`, `HomeFiftyBoards`, `SeededBoard`, `NoPageCacheProfile`) on `SM-M526B` and record medians vs Sprint 4 baseline (`520 ms`, `379 ms`, `535 ms`, `1,118 ms`)
- Out: booting emulators (handled by `S5-12` only with PO authorization)

## Contracts touched
None

## Acceptance criteria
- [ ] All `:e2e:connectedDebugAndroidTest` tests pass on `SM-M526B`
- [ ] Cached cold-start medians remain `< 1,000 ms` with no meaningful regression in `NoPageCacheProfile`
- [ ] Results recorded in `docs/tasks/sprint-5/sprint-5-review.md`

## Definition of done
CI green, reviewed by A0, docs updated by A10. Under ~400 changed lines.
