# S1-17: board: ViewModel and UI state

## Goal
The board screen has one source of truth for pages, tools, colours and undo/redo state that survives configuration changes and restarts.

## Assigned role
A2 Canvas and ink

## Spec and design
- Spec: [docs/specs/board-core.md](../../specs/board-core.md); covers [D4](../../specs/board-core.md#drawing), [E1](../../specs/board-core.md#erasing), [P2](../../specs/board-core.md#pages), [S1](../../specs/board-core.md#saving-and-offline), [U7](../../specs/board-core.md#undo-and-redo), [U10](../../specs/board-core.md#undo-and-redo), [P3](../../specs/board-core.md#pages), [P4](../../specs/board-core.md#pages), [S2](../../specs/board-core.md#saving-and-offline), [S3](../../specs/board-core.md#saving-and-offline), [X3](../../specs/board-core.md#accessibility), [C4](../../specs/board-core.md#colours)
- Design: [docs/design/](../../design/README.md), reference only; the spec and its Amendments win

## Depends on
[S1-08](S1-08-testing-fakes.md), [S1-16](S1-16-board-use-cases.md)

## Paths
- `feature/board/`

## In scope / out of scope
- In: StateFlow<UiState>: pages, current page and its elements (for dry rendering and the item count), 'Page n of m', tool, colour, can undo, can redo
- In: Events: stroke finished -> add-stroke use case straight away, on the page the ink surface reports for that stroke (it can differ from the current page if the page changed mid-stroke); eraser hit ids -> erase use case; add page -> add-page use case, then show the new page
- In: Undo/redo on another page shows that page first; undoing add page shows the page before; redoing it shows the new page
- In: Previous/next with disabled ends; switching pages writes no op
- In: Each tool keeps its own last colour; the palette state is the selected tool's colours, or with the eraser the last inking tool's colours, where picking a swatch selects that tool and colour
- In: Restores and saves session settings (S1-13 via its interface)
- Out: Composables (S1-18)

## Contracts touched
None. canvas-ops stays 1.0.

## Acceptance criteria
- [ ] Unit tests with fakes for every rule above
- [ ] Unit test: a finished stroke appends add_element ops on the page the surface reports; an eraser hit appends one remove_element per id; add page shows the new page
- [ ] Unit test: pen blue, highlighter pink, pen shows blue again; with the eraser selected, tapping a pen swatch selects the pen with that colour
- [ ] State survives ViewModel recreation with the same SavedStateHandle and settings (configuration change)

## Definition of done
CI green, reviewed by A0, A7, docs updated by A10. Under ~400 changed lines; split the PR if larger.
