# S1-15: ink: drawing surface with wet and dry ink

## Goal
Teachers can draw with a stylus or a finger on the page with low-latency ink.

## Assigned role
A2 Canvas and ink

## Spec and design
- Spec: [docs/specs/board-core.md](../../specs/board-core.md); covers [D2](../../specs/board-core.md#drawing), [D3](../../specs/board-core.md#drawing), [D6](../../specs/board-core.md#drawing), [D8](../../specs/board-core.md#drawing), [D9](../../specs/board-core.md#drawing), [E1](../../specs/board-core.md#erasing), [F3](../../specs/board-core.md#performance)
- Design: [docs/design/](../../design/README.md), reference only; the spec and its Amendments win

## Depends on
[S1-02](S1-02-adr-board-ink-route.md), [S1-14](S1-14-ink-stroke-mapping.md)

## Paths
- `core/ink/`

## In scope / out of scope
- In: Wet ink with the Ink API chosen in ADR 0007, dry rendering of model strokes, hand-over in the same frame (Ink docs)
- In: Highlighters rendered with the compositing rule in ADR 0007
- In: Strokes start only on the page; parts outside are clipped
- In: ACTION_CANCEL and FLAG_CANCELED handling as in the spec
- In: Eraser mode reporting touched stroke ids
- In: Exposed as the S1-02 route decides
- Out: Toolbar and page UI (S1-18)

## Contracts touched
None. canvas-ops stays 1.0.

## Acceptance criteria
- [ ] Instrumented tests with injected MotionEvents: two pointers, where the second touches down mid-stroke and gives no wet ink and no extra finished stroke; a stroke starting off the page gives nothing and one leaving the page is clipped; in eraser mode, dragging across strokes reports exactly the touched ids; ACTION_CANCEL; FLAG_CANCELED with each pointer order (API 33+)
- [ ] Instrumented test: a finger stroke produces one finished stroke callback
- [ ] The instrumented drawing tests (except the API 33+ ones) pass on an API 24 emulator, results in the PR; if they fail, stop and raise open question 8
- [ ] If a stylus device is available, a manual check is recorded in the PR; otherwise S1-22 covers it

## Definition of done
CI green, reviewed by A0, A7, docs updated by A10. Under ~400 changed lines; split the PR if larger.
