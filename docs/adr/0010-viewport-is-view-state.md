# 0010: The viewport (zoom and pan) is view state

- Status: Accepted
- Date: 2026-12-22
- Deciders: product owner, A0, A2 (A7 for the tests)

## Context

Sprint 4 adds pinch zoom, pan, zoom buttons and move buttons to the board
([zoom-and-fast-first-open spec](../specs/zoom-and-fast-first-open.md)). Four existing rules decide
where zoom can live:

- [ADR 0002](0002-canvas-ops-as-single-write-path.md): every board change is a `CanvasOp`. Zoom
  doesn't change the board, but nothing yet says whether it is a board change.
- [ADR 0007](0007-board-ink-route-and-highlighter-compositing.md), decision 1: `feature:board` never
  depends on `core:ink`. `app` passes the ink surface into a slot of the board screen, and that slot
  carries only `core:model` types, Compose colours and callbacks.
- ADR 0007, decision 2: the ink surface's pointer guard accepts one active pointer per stroke and
  consumes every other pointer until lift. Pinch needs a second pointer.
- The ink surface maps pointer to page with one transform built from the canvas size
  (`pointerEventToWorldTransform` on `InProgressStrokes`), and the dry page is drawn with a plain scale
  of the same size. The saved page image (Sprint 3, `F5`) is keyed by that size.

## Decision

### 1. The viewport is view state, never board data

- A **viewport** is a zoom level and the page position at the top-left of what's on screen, in page
  units. At zoom 1 the page fits the window, as today.
- Changing the viewport writes no op, never goes on the undo or redo stacks, and is never stored in
  Room, the op log, the board summary or the session settings.
- The board screen keeps it in its saved state (`SavedStateHandle`), so it survives rotation, resize,
  theme change and process death. Opening a board, from home or at app start, starts at zoom 1.
- A later Present or Share spec decides whether a viewport is ever sent to another screen. If it is,
  it travels as its own message, not as a `CanvasOp`.

### 2. One pure-Kotlin `Viewport` type in `core:model`

- `Viewport` holds `zoom` and the top-left page position, and owns the maths:
  - zoom limits 1 to 4 and the button steps 1, 1.5, 2, 3 and 4;
  - zoom around a point (pinch centre, mouse pointer or screen centre);
  - pan, and the move buttons' half-screen steps;
  - clamping so no space past a page edge is shown;
  - page to screen and screen to page for a given window size.
- It lives in `core:model` because both `feature:board` (which owns the state and the buttons) and
  `core:ink` (which draws and reads pointers) need it, and ADR 0007's slot may only carry
  `core:model` types. It has no Android or Compose imports and is fully unit-tested.

### 3. Who does what

- **`feature:board`** owns the viewport: holds it in the ViewModel and saved state, applies button,
  keyboard and mouse changes, shows the zoom and move buttons, and adds the page's accessibility scroll
  actions. It passes the viewport into the ink slot and takes changes back through a callback.
- **`core:ink`** reads gestures and draws:
  - pinch and two-finger pan (and one-finger pan in stylus-only mode) produce viewport changes through
    the slot's callback. During a gesture the surface may apply each change locally first, so zoom
    follows the fingers in the same frame; outside a gesture the board screen's viewport is the truth;
  - wet ink uses the viewport in `pointerEventToWorldTransform`, so strokes are saved in page units
    under the pen at every zoom;
  - erasing converts its on-screen tolerance (about 12 dp) to page units with the current zoom;
  - dry ink at zoom 1 uses the whole-page bitmap and saved page image as today. Above zoom 1, during a
    gesture it scales the bitmap already drawn; after the gesture it draws the visible part of the page
    at screen resolution into a separate bitmap that is never saved to disk.
- **`app`** wires the two through the existing slot. The module graph doesn't change.

### 4. Gestures and the one-pointer rule (amends ADR 0007, decision 2)

- One pointer still draws at a time. The guard now also recognises a gesture:
  - two fingers down at once is a zoom and pan gesture;
  - if a second finger lands while one finger is drawing, that finger stroke is cancelled through the
    same path as `ACTION_CANCEL` (no op, nothing on the undo stack) and the gesture starts;
  - while a stylus is down, fingers are still consumed and ignored (palm), as today;
  - with stylus-only on, one finger pans instead of being ignored.
- Everything else in ADR 0007, decision 2, stays: the `FLAG_CANCELED` palm rules, the lockout until all
  pointers lift, and starting strokes only inside the page.

### 5. Overlays on the page

The move buttons can sit over the page while zoomed in. They are in-window overlays, so the ink slot
forwards a `maskPath` to `InProgressStrokes` covering them, as ADR 0007, decision 1, already
foresees, and pointer-down on a button never starts a stroke.

## Consequences

- No contract change: `canvas-ops` stays 1.2 and `contracts/` is untouched. Saved boards, sync, export
  and the AI never see a zoom level.
- The saved page image stays whole-page at zoom 1, and boards always open at zoom 1, so the Sprint 3
  fast-open path is unchanged and the disk cache doesn't grow with zoom.
- `core:model` gains `Viewport`. `core:ink`'s surface and ADR 0007's slot gain a viewport parameter and
  a viewport-change callback. `feature:board` gains the buttons and saved state.
- `StrokePointerGuard` gets gesture states. Its unit tests add: second finger during a finger stroke
  (stroke cancelled, gesture starts), finger while stylus is down (ignored), one-finger pan with
  stylus-only on, and the existing palm cases unchanged.
- Tests that a stroke drawn at zoom 1, 2 and 4 is saved at the same page position, and that erasing hits
  the same strokes, run on the transform maths (unit) and on a device (wet to dry hand-over).
- ADR 0007's status line notes this amendment. The glossary gets "Viewport".

## Options considered

| Option | Why not chosen |
| --- | --- |
| A `set_viewport` op in `canvas-ops` | Zoom isn't a change to the board. It would grow the log on every pinch, sit on or around the undo stack, and sync one teacher's zoom to every device. |
| Save the zoom per board in the session settings | The spec opens every board at zoom 1 (open question 4), which keeps the saved page image usable. Remembering zoom needs its own decision later. |
| Scale the whole ink surface with `graphicsLayer` | Wet ink is drawn by Ink's front-buffered layer, and its pointer-to-page mapping would no longer match the picture. One explicit transform used for input and drawing keeps them in step. |
| Keep the viewport only inside `core:ink` | The buttons, keyboard, saved state and accessibility actions live in `feature:board`, which can't see `core:ink` (ADR 0007). |
| A `Viewport` type in `core:ui` or `feature:board` | `core:ink` can't depend on either. `core:model` is the shared, pure-Kotlin home. |

## References

- [Zoom and fast first open spec](../specs/zoom-and-fast-first-open.md)
- [ADR 0002: Canvas operations are the single write path](0002-canvas-ops-as-single-write-path.md)
- [ADR 0007: Board drawing surface route and highlighter compositing](0007-board-ink-route-and-highlighter-compositing.md)
- [Draw a stroke with the Ink API](https://developer.android.com/develop/ui/compose/touch-input/stylus-input/ink-api-draw-stroke) (`InProgressStrokes`, `pointerEventToWorldTransform`)
- [Multitouch gestures](https://developer.android.com/develop/ui/compose/touch-input/pointer-input/multi-touch)
- [Save UI state](https://developer.android.com/topic/libraries/architecture/saving-states)
