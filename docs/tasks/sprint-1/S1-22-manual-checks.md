# S1-22: manual: stylus and TalkBack checks on reference devices

## Goal
The checks no automated test covers are done on real devices.

## Assigned role
A7 QA

## Spec and design
- Spec: [docs/specs/board-core.md](../../specs/board-core.md); covers [D1](../../specs/board-core.md#drawing), [C2](../../specs/board-core.md#colours), [C3](../../specs/board-core.md#colours), [X6](../../specs/board-core.md#accessibility)
- Design: [docs/design/](../../design/README.md), reference only; the spec and its Amendments win

## Depends on
[S1-19](S1-19-app-wiring.md)

## Paths
- (no code)

## In scope / out of scope
- In: Stylus device: wet ink follows the pen and the dry stroke replaces it with no flicker or jump
- In: TalkBack walkthrough of the board screen in each layout: focus goes page bar, toolbar, page area; the page area does not trap focus
- In: Each highlighter colour is clearly visible on the page in both themes, on the reference devices and on a projector if available
- In: Switching light and dark re-colours existing ink on the real surface
- Out: Choosing the devices (product owner, open question 2)

## Contracts touched
None. canvas-ops stays 1.0.

## Acceptance criteria
- [ ] Recordings and notes attached to the sprint review

## Definition of done
CI green, reviewed by Product owner, docs updated by A10. Under ~400 changed lines; split the PR if larger.
