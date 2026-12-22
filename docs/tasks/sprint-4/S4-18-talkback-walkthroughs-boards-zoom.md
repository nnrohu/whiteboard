# S4-18: manual: TalkBack walkthroughs of boards and zoom

## Goal
A TalkBack user can manage boards and zoom without sight.

## Assigned role
A7 QA

## Spec and design
- Spec: [docs/specs/zoom-and-fast-first-open.md](../../specs/zoom-and-fast-first-open.md); covers [C1](../../specs/zoom-and-fast-first-open.md#sprint-3-carry-overs), [X6](../../specs/zoom-and-fast-first-open.md#accessibility)
- Rules: [ADR 0010](../../adr/0010-viewport-is-view-state.md)
- Design: [docs/design/](../../design/README.md), reference only; the spec wins

## Depends on
[S4-11](S4-11-zoom-state-buttons-keyboard-accessibility.md), [S4-16](S4-16-zoom-device-flaky-rotation-test.md)

## Paths
- `docs/tasks/sprint-4/` (results, A10 approves)

## In scope / out of scope
- In: Home, open a board, All boards, rename and delete with custom actions (Sprint 3, S3-17)
- In: Zoom in, move, zoom out and fit page with the buttons and scroll actions
- Out: Stylus checks (#63 continues on its own)

## Contracts touched
None

## Acceptance criteria
- [ ] Results recorded with device model and Android version

## Definition of done
CI green, reviewed by A0 (A7 is the author), docs updated by A10. Under ~400 changed lines; split the PR if larger.
