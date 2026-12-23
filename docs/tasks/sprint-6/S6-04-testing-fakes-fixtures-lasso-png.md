# S6-04: testing: fakes and fixtures for lasso, page titles and PNG export

## Goal
Provide reusable fakes and fixture op logs in `core:testing` so `core:domain`, `core:model`, `feature:board`, `feature:present` and `feature:share` can test without mocks.

## Assigned role
A7 QA

## Spec and design
- Spec: [docs/specs/present-and-canvas-editing.md](../../specs/present-and-canvas-editing.md); covers [LS3](../../specs/present-and-canvas-editing.md#lasso-selection--editing-ls1ls4), [PT1](../../specs/present-and-canvas-editing.md#editable-page-titles-pt1pt2), [PNG1](../../specs/present-and-canvas-editing.md#single-page-png-share-png1png2)

## Depends on
[S6-01](S6-01-set-page-title-op-adr-0012.md), [S6-02](S6-02-domain-present-lasso-png-contracts.md)

## Paths
- `core/testing/src/main/`, `core/testing/src/test/`, `core/testing/README.md`

## In scope / out of scope
- In: `FakeBoardImageExporter`, `PageTitleFixtures` (set/rename/clear/undo/redo ops) and `LassoFixtures` (multi-stroke polygon selection, translated `update_element` group, duplicate `add_element` group, delete `remove_element` group)
- In: unit tests verifying fixture ops and fake error/delay behavior
- Out: modifying production code outside `core:testing`

## Contracts touched
Uses `set_page_title` (`1.4`), `update_element` (`1.0`/`1.1`), `add_element` (`1.1`) and `remove_element` (`1.1`).

## Acceptance criteria
- [ ] `FakeBoardImageExporter` supports success, failure and controlled suspension for testing exporting states
- [ ] Fixture logs validate cleanly against `contracts/canvas-ops.schema.json` once `S6-05` wires `"1.4"`
- [ ] `./gradlew :core:testing:check` passes

## Definition of done
CI green, reviewed by A0, docs updated by A10. Under ~400 changed lines.
