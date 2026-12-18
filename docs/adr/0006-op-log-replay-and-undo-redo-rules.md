# 0006: Op log rules for redo and re-adding elements or pages

- Status: Accepted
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
     not pushed onto the undo stack and cannot be undone.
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

2. **Log validation and stack reconstruction:**
   - Replaying the op log from the start reconstructs the undo and redo stacks using the same
     rules: an op whose `revertsOpId` matches the current top of the undo stack is an undo; an op
     whose `revertsOpId` matches the current top of the redo stack is a redo.
   - Any op whose `revertsOpId` does not match the top of the undo stack or the top of the redo
     stack (for example, an unknown `opId`, a non-top op, or a `system` op) is invalid and must be
     rejected when written to the op log.

3. **Restoring stacking order and page index on re-add:**
   - Elements on a page have a deterministic stacking (z-order) sequence. When `add_element` is
     applied for an `element.id` that was previously added on that board and later removed, the
     element is placed back at the stacking position of its **first** `add_element` in the op log
     (relative to surviving elements), not appended on top.
   - Pages in a board are ordered by index. When `create_page` is applied for a `pageId` that
     previously existed in the op log (for example, redoing a page creation after undoing it), the
     page is restored at its `page.index` (matching its position before removal).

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
- Updating `docs/plan.md`, `contracts/README.md`, and existing fixtures from `ink.primary` to
  `ink.default` is out of scope here and can be done separately if desired.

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
