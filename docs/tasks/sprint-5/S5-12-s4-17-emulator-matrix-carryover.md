# S5-12: tests: `S4-17` carry-over emulator matrix

## Goal
Close the Sprint 4 carry-over device matrix across `Pixel_Tablet` (API 36), `Api24_Tablet` (API 24) and `Pixel_10` (phone emulator).

## Assigned role
A7 QA

## Spec and design
- Spec: [docs/specs/classroom-essentials.md](../../specs/classroom-essentials.md); covers [C1](../../specs/classroom-essentials.md#sprint-4-carry-overs-and-icon-cleanup)
- Carry-over log: [docs/tasks/sprint-4/S4-17-results.md](../sprint-4/S4-17-results.md)

## Depends on
Explicit product owner authorization to boot emulators (standing instruction uses physical `SM-M526B` only)

## Paths
- `docs/tasks/sprint-4/S4-17-results.md` (or linked Sprint 5 addendum)

## In scope / out of scope
- In: run `:app:connectedDebugAndroidTest`, `:e2e:connectedDebugAndroidTest` and `:core:ink:connectedDebugAndroidTest` on `Pixel_Tablet` (API 36), `Api24_Tablet` (API 24) and `Pixel_10` (disable Pixel Watch companion and stylus handwriting per `benchmarks/README.md` / `e2e/README.md`)
- In: open bug issues for any API-level or tablet-layout failure discovered
- Out: booting emulators without PO sign-off; modifying app code (fixes go in separate PRs)

## Contracts touched
None

## Acceptance criteria
- [ ] Every open row in `S4-17-results.md` is updated with real pass/fail counts and API version
- [ ] Zero emulators left running after the run

## Definition of done
Results merged and reviewed by A0 and A10.
