# S1-05: designsystem: placeholder colour tokens for the board

## Goal
Strokes and the board screen can be coloured by token in light and dark themes, with contrast proven by tests.

## Assigned role
A1 Design system

## Spec and design
- Spec: [docs/specs/board-core.md](../../specs/board-core.md); covers [B3](../../specs/board-core.md#before-builders-start), [C1](../../specs/board-core.md#colours), [C2](../../specs/board-core.md#colours), [C5](../../specs/board-core.md#colours), [X7](../../specs/board-core.md#accessibility)
- Design: [docs/design/](../../design/README.md), reference only; the spec and its Amendments win

## Depends on
[S1-02](S1-02-adr-board-ink-route.md)

## Paths
- `core/designsystem/`

## In scope / out of scope
- In: Pen tokens `ink.default`, `ink.blue`, `ink.red`, `ink.green`, `ink.orange` (open question 7). Placeholder values may start from docs/design/design-tokens.json (reference only); `ink.red` has no design value: start at #B91C1C light and #F87171 dark
- In: Highlighter tokens `highlight.yellow`, `highlight.green`, `highlight.pink`, per theme, in the form ADR 0007 decides (opaque per theme if it adopts Modulate/Screen)
- In: Board tokens: page fill, surround and page edge; toolbar surface; selection indicator; swatch outline (a new token, not the design's 1.24:1 `border`)
- In: Ink tokens are their own tokens, never aliases of UI tokens such as `primary` or `danger`
- In: A lookup from token name to colour for the current theme, with the fallback for unknown tokens: `ink.default` for ink.*, `highlight.yellow` for highlight.*
- In: A Chalkmate theme (light/dark) the board screen can use
- Out: Fonts and the rest of the design tokens (later A1 work)
- Out: Anything outside core:designsystem

## Contracts touched
None. canvas-ops stays 1.0.

## Acceptance criteria
- [ ] Unit test: every pen colour has at least 3:1 contrast against the page fill in both themes (WCAG 2.2 1.4.11)
- [ ] Unit test: every pen colour under every highlighter colour, composited with the exact ADR 0007 formula for that theme, keeps at least 3:1 against the highlighter over the page, in both themes
- [ ] Unit test: page fill and surround differ, and the page edge has at least 3:1 against the surround, in both themes
- [ ] Unit test: the selection indicator has at least 3:1 against the toolbar surface in both themes (the swatch ring is separated from the swatch by a surface-coloured gap, S1-18)
- [ ] Unit test: every swatch's fill or the swatch outline has at least 3:1 against the toolbar surface in both themes
- [ ] Unit test: an unknown ink.* or highlight.* token resolves to its fallback and never throws
- [ ] Token names match the canvas-ops colorToken pattern

## Definition of done
CI green, reviewed by A0, A7, docs updated by A10. Under ~400 changed lines; split the PR if larger.
