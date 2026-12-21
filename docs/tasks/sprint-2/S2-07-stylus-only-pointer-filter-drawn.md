# S2-07: ink: stylus-only pointer filter and the drawn signal

## Goal
With stylus only on, a palm or finger never draws; and the board knows when the page is really drawn.

## Assigned role
A2 Canvas and ink

## Spec and design
- Spec: [docs/specs/board-essentials-v2.md](../../specs/board-essentials-v2.md); covers [SO2](../../specs/board-essentials-v2.md#stylus-only), [SO3](../../specs/board-essentials-v2.md#stylus-only), [SO5](../../specs/board-essentials-v2.md#stylus-only), [O4](../../specs/board-essentials-v2.md#opening-a-board-in-under-1-second)
- Contract rules: [ADR 0008](../../adr/0008-op-groups-and-canvas-ops-1-1.md)
- Design: [docs/design/](../../design/README.md), reference only; the spec wins

## Depends on
[S2-03](S2-03-interfaces-stylus-only-page-delete.md)

## Paths
- `core/ink/`

## In scope / out of scope
- In: A `stylusOnly` parameter on the drawing surface: only `TOOL_TYPE_STYLUS`, `TOOL_TYPE_ERASER` and `TOOL_TYPE_MOUSE` pointers start wet ink or erase; finger and unknown pointers are ignored on the page
- In: A callback when a finger touch is ignored, so the board can show the hint (SO4)
- In: A callback when every dry stroke of the current page has been drawn, for fully drawn (O4)
- In: With `stylusOnly` false, behaviour is unchanged (one pointer draws)
- Out: Automatic eraser tool from the eraser end, stylus buttons, hover
- Out: Where the setting is shown (S2-12)

## Contracts touched
None

## Acceptance criteria
- [ ] Device tests with injected `MotionEvent`s (tool type set by `PointerProperties`): finger ignored and reported, stylus and eraser end draw, mouse draws; all draw when off
- [ ] Device test: the drawn callback fires after the dry strokes are on screen, not when data arrives
- [ ] Existing ink device tests pass on API 37 and API 24 emulators

## Definition of done
CI green, reviewed by A0 and A7, docs updated by A10. Under ~400 changed lines; split the PR if larger.
