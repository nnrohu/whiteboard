# S4-09: ink: pinch, pan and the gesture rules

## Goal
Fingers zoom and pan without leaving marks, and the stylus keeps drawing as before.

## Assigned role
A2 Canvas and ink

## Spec and design
- Spec: [docs/specs/zoom-and-fast-first-open.md](../../specs/zoom-and-fast-first-open.md); covers [Z2](../../specs/zoom-and-fast-first-open.md#zoom-and-pan), [Z3](../../specs/zoom-and-fast-first-open.md#zoom-and-pan), [Z6](../../specs/zoom-and-fast-first-open.md#zoom-and-pan)
- Rules: [ADR 0010](../../adr/0010-viewport-is-view-state.md)
- Design: [docs/design/](../../design/README.md), reference only; the spec wins

## Depends on
[S4-02](S4-02-viewport-type-its-maths.md)

## Paths
- `core/ink/` (`StrokePointerGuard` and the surface's input)

## In scope / out of scope
- In: Two fingers zoom around their centre and pan; the surface applies changes locally during the gesture and reports them (ADR 0010, decision 3)
- In: A second finger during a finger stroke cancels it through the `ACTION_CANCEL` path: no op, nothing on undo
- In: While a stylus is down, fingers are consumed and ignored; with stylus-only on, one finger pans
- In: Mouse: `Ctrl` + wheel zooms around the pointer, wheel and `Shift` + wheel pan
- In: ADR 0007's palm and `FLAG_CANCELED` rules unchanged
- Out: Keyboard shortcuts and buttons (S4-11)

## Contracts touched
None

## Acceptance criteria
- [ ] Unit tests for each rule above, plus every existing guard test unchanged
- [ ] Device test: a two-finger pinch on a page leaves the op log unchanged

## Definition of done
CI green, reviewed by A0 and A7, docs updated by A10. Under ~400 changed lines; split the PR if larger.
