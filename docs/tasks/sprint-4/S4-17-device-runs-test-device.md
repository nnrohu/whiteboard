# S4-17: tests: device runs on every test device

## Goal
Every device test is known to pass on the devices the tasks name.

## Assigned role
A7 QA

## Spec and design
- Spec: [docs/specs/zoom-and-fast-first-open.md](../../specs/zoom-and-fast-first-open.md); covers [C2](../../specs/zoom-and-fast-first-open.md#sprint-3-carry-overs)
- Rules: [ADR 0010](../../adr/0010-viewport-is-view-state.md)
- Design: [docs/design/](../../design/README.md), reference only; the spec wins

## Depends on
[S4-16](S4-16-zoom-device-flaky-rotation-test.md)

## Paths
- `docs/tasks/sprint-4/` (results, A10 approves)

## In scope / out of scope
- In: Run the e2e and app device tests on Pixel_Tablet (API 36), Api24_Tablet (API 24), a phone emulator and the SM-M526B
- In: Run the ink device tests on API 24 and API 36
- Out: Fixing failures (open a task for the owner)

## Contracts touched
None

## Acceptance criteria
- [ ] Results recorded per device with pass, fail and skip counts; any failure has an issue

## Definition of done
CI green, reviewed by A0 (A7 is the author), docs updated by A10. Under ~400 changed lines; split the PR if larger.
