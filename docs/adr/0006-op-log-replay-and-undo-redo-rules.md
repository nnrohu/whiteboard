# 0006: Op log rules for redo and re-adding elements or pages

- Status: Superseded by [0008](0008-op-groups-and-canvas-ops-1-1.md)
- Date: 2026-12-18
- Deciders: product owner, A0, A2, A6, A10

## Context

[ADR 0002](0002-canvas-ops-as-single-write-path.md) defines the append-only op log as the single
write path and states that undo appends the inverse op with `revertsOpId` pointing at the op it
undoes. The [glossary](../glossary.md) previously described redo as "re-appending the original"
op, and neither ADR 0002 nor `contracts/canvas-ops.schema.json` specified how readers restore
stacking order or page indices when an element or page is re-added after removal, or how the
undo/redo stacks are reconstructed from the op log alone.

Every reader of the op log (`core:model` reducer, `core:data` op log validator, backend sync, and
Present/Share exporters) must apply the same deterministic rules so that a board looks identical
before an undo and after a redo, including across process restarts.

## Decision

1. **Two-stack undo and redo on teacher ops:**
   - A new teacher op without `revertsOpId` is pushed onto the **undo stack** and clears the
     **redo stack**.
   - Non-teacher ops (such as `system` ops with reason `template` for a board's initial page) are
     not pushed onto the undo stack and cannot be undone. How undo works with several teachers, or
     around AI changes, is left to the specs that introduce them (the AI spec decides "Undo AI").
   - **Undo** pops the top op from the undo stack, appends its inverse with `revertsOpId` set to
     that op's `opId`, and pushes the new undo op onto the redo stack.
   - **Redo** pops the top op from the redo stack (which is itself an undo op), appends its
     inverse with `revertsOpId` set to that undo op's `opId`, and pushes the new redo op onto the
     undo stack.
   - Because every op carries a unique `opId`, redo creates a new `CanvasOp` (with a new `opId` and
     `createdAt`) rather than re-appending the original op verbatim.
   - Inverses:
     - `add_element` ↔ `remove_element` (same `element.id`, restoring the full element payload).
     - `create_page` ↔ `remove_page` (same `pageId`, restoring `index`, `background`, and optional
       `title`).
     - `update_element` → an `update_element` on the same element whose `changes` hold the values
       that exactly the changed fields had just before the original was applied. If a changed field
       had no value before, the op cannot be inverted in `canvas-ops` 1.0; the spec that first
       writes `update_element` must avoid that case or add a way to clear a field (a minor version
       with an ADR). Sprint 1 writes no `update_element`.

2. **Log validation and stack reconstruction:**
   - Replaying the op log from the start reconstructs the undo and redo stacks using the same
     rules: an op whose `revertsOpId` matches the current top of the undo stack is an undo; an op
     whose `revertsOpId` matches the current top of the redo stack is a redo.
   - Any op whose `revertsOpId` does not match the top of the undo stack or the top of the redo
     stack (for example, an unknown `opId`, a non-top op, or a `system` op) is invalid and must be
     rejected when written to the op log.
   - An op with a matching `revertsOpId` must also be the exact inverse of the op it reverts, as
     listed in Decision 1: the inverse type, the same `pageId` and element or page id, and the
     payload the inverse rule gives. Otherwise it is rejected when written.
   - Only an undo or redo may reuse an element id or page id that appeared earlier in the log. Any
     other op that reuses one is rejected when written.

3. **Stacking order and page order:**
   - The elements on a page are drawn in the order of each element's **first** `add_element` in
     the op log, earliest at the bottom. An element added back by undo or redo therefore returns to
     its original place among the elements still on the page, not on top. No op in `canvas-ops`
     1.0 changes this order.
   - `create_page` inserts the page at `page.index` and moves every page at that index or later up
     by one; `remove_page` removes the page and moves every later page down by one. The inverse of
     `remove_page` carries the page's index from just before it was removed, so the page returns
     to its earlier place.

4. **Schema descriptions and default ink token naming:**
   - `contracts/canvas-ops.schema.json` remains at `schemaVersion` **1.0** with no structural
     change. Its `revertsOpId` description is updated to document both undo and redo.
   - Following the [board-core spec amendments](../specs/board-core.md#amendments), the canonical
     example in `colorToken` and the glossary is `ink.default` rather than `ink.primary`.

## Consequences

- `core:model` (`S1-09`, `S1-10`) and `core:data` (`S1-12`) implement identical, deterministic replay
  and `revertsOpId` validation from the op log alone, surviving process death without storing
  separate undo/redo tables.
- Z-order and page order remain exact across erase → undo → redo sequences (for example, a stroke
  drawn under a highlighter stays under that highlighter when erased and undone).
- Existing fixtures in `contracts/fixtures/canvas-ops/` require no structural changes, and
  `schemaVersion` remains `1.0`.
- Updating `docs/plan.md`, `contracts/README.md`, ADR 0002 and existing fixtures from `ink.primary`
  to `ink.default` is out of scope here and can be done separately if desired. They stay valid: the
  token pattern accepts both names, and the app draws an unknown token in its fallback colour.

## Options considered

| Option | Why not chosen |
| --- | --- |
| Redo re-appends the original op without `revertsOpId` | Violates `opId` uniqueness, makes it impossible to distinguish a redo from a brand-new user action during replay, and loses the link to the undo op it reverses. |
| Re-added elements always append to the top of the z-order | Breaks visual equivalence after undo of an erase when overlapping strokes or highlighters exist on the page. |
| Store undo/redo stacks in separate Room tables instead of deriving from `revertsOpId` | Splits source of truth from the op log, complicating sync and risking divergence after crashes. |
| Bump `canvas-ops` schema to `1.1` | No field names, types, or validation rules changed in the JSON Schema; only semantic replay rules and human-readable descriptions were clarified. |

## References

- [ADR 0002: Canvas operations are the single write path](0002-canvas-ops-as-single-write-path.md)
- [Board core spec: Undo and redo](../specs/board-core.md#undo-and-redo)
- [Board core spec: Amendments](../specs/board-core.md#amendments)
- [Sprint 1 task S1-01](../tasks/sprint-1/S1-01-adr-op-log-rules.md)
