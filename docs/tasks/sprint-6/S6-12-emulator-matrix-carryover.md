# S6-12: tests: PO-authorized emulator matrix (`S4-17` / `S5-12` carry-over)

## Goal
Close the deferred Sprint 4/5 emulator matrix across `Pixel_Tablet` (API 36), `Api24_Tablet` (API 24) and `Pixel_10` (phone emulator) now that the product owner authorized booting emulators in Sprint 6.

## Assigned role
A7 QA

## Spec and design
- Spec: [docs/specs/present-and-canvas-editing.md](../../specs/present-and-canvas-editing.md); covers [V2](../../specs/present-and-canvas-editing.md#verification--carry-overs-v1v3)
- Carry-over log: [docs/tasks/sprint-4/S4-17-results.md](../sprint-4/S4-17-results.md)

## Depends on
[S6-10](S6-10-app-wire-present-and-png-exporter.md) (PO authorized booting `Pixel_Tablet`, `Api24_Tablet` and `Pixel_10` for Sprint 6)

## Paths
- `docs/tasks/sprint-4/S4-17-results.md`
- `docs/tasks/sprint-6/sprint-6-review.md`

## In scope / out of scope
- In: boot one emulator at a time, run `:app:connectedDebugAndroidTest`, `:e2e:connectedDebugAndroidTest` and `:core:ink:connectedDebugAndroidTest` on `Pixel_Tablet` (API 36), `Api24_Tablet` (API 24) and `Pixel_10` (phone emulator)
- In: disable known crash/overlay interference (e.g. Pixel Watch companion / stylus handwriting per `e2e/README.md` / `benchmarks/README.md`) if encountered and note exact steps
- In: shut down every emulator cleanly after completing its run; file separate bug issues/PRs for any real API-level or tablet-layout failure
- Out: modifying app code inside this docs/verification PR

## Contracts touched
None

## Acceptance criteria
- [ ] Every open row in `docs/tasks/sprint-4/S4-17-results.md` is updated with real pass/fail counts, API version and Sprint 6 commit SHA
- [ ] Zero emulators left running after completion

## Definition of done
Results merged and reviewed by A0 and A10.
