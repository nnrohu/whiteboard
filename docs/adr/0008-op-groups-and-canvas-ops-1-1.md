# 0008: Op groups, group-level undo and canvas-ops 1.1

- Status: Accepted
- Date: 2026-12-21
- Deciders: product owner, A0, A2, A6, A10
- Supersedes: [0006](0006-op-log-replay-and-undo-redo-rules.md). This ADR restates every rule of 0006
  and adds groups; a reader of the op log follows this ADR alone.

## Context

[ADR 0006](0006-op-log-replay-and-undo-redo-rules.md) makes undo and redo work one op at a time.
One teacher gesture can write several ops:
- an eraser drag writes one `remove_element` per stroke it erased (`EraseStrokesUseCase`);
- a stroke too long for one element is split by `StrokeSplitter` into several `add_element` ops
  (`AddStrokeUseCase`);
- deleting a page, new in sprint 2, removes every element on the page and then the page.

The app already appends each of these batches atomically with `OpLogWriter.appendAll`, but the log
does not record where a batch starts and ends, so replay can't tell a three-stroke erase from three
separate erases. Teachers expect one undo per gesture
([board-essentials-v2 spec](../specs/board-essentials-v2.md#gesture-level-undo), board-core open
question 9).

Every reader of the op log (the `core:model` reducer, the `core:data` validator, and later backend
sync, Present and export) must find the same groups and the same undo and redo stacks from the
log alone.

## Decision

### 1. `canvas-ops` 1.1

- The schema adds one optional field, `groupId` (a ULID), and accepts `schemaVersion` "1.0" and
  "1.1". This is a minor version: it only adds an optional field
  ([contracts/README.md](../../contracts/README.md)).
- An op with a `groupId` must say "1.1". A "1.1" op without a `groupId` is valid.
- A writer uses the lowest version that describes the op: "1.1" only when the op has a `groupId`,
  otherwise "1.0". Logs written before 1.1 stay valid unchanged.
- Readers that know only 1.0 fail on grouped ops (the schema is strict), so every reader learns
  1.1 before any writer sends it. In the app, `core:model` reads 1.1 in the same release that first
  writes it.

### 2. Groups

- A **group** is the ops of one gesture or one undo or redo step. An op without a `groupId` is a
  group of one.
- The ops of a group:
  - share one `groupId`, new for each group;
  - are appended in one atomic write and sit next to each other in the log;
  - have the same `boardId`, `pageId` and `author`;
  - either all have a `revertsOpId` (an undo or redo group) or none do (a new group).
- A `groupId` is used by exactly one run of adjacent ops. An op whose `groupId` already appears
  earlier in the log, outside the group being appended, is rejected.
- A writer omits `groupId` when the gesture writes one op.
- Sprint 2 groups:
  - the parts of one split stroke;
  - the `remove_element` ops of one eraser drag;
  - a page delete;
  - every undo and redo of a group of more than one op.

### 3. Undo and redo stacks of groups

- The undo and redo stacks hold groups of teacher ops.
- A new teacher group (no `revertsOpId`) goes on the undo stack and clears the redo stack.
- Non-teacher ops (such as the `system` op with reason `template` that creates a board's first
  page) never go on the stacks and can't be undone. How undo works around AI changes or with
  several teachers is left to the specs that introduce them.
- **Undo** takes the top group G (ops g1..gn) from the undo stack and appends the inverse of gn,
  then gn-1, down to g1. Each inverse has `revertsOpId` set to the op it reverts, and all of them
  share one new `groupId` (or none, if n is 1). The new group goes on the redo stack.
- **Redo** takes the top group from the redo stack (an undo group) and does the same, putting the
  new group on the undo stack. Because both reverse the order, a redo group has the same order as
  the original group.
- Every undo or redo op is a new `CanvasOp` with a new `opId` and `createdAt`; ops are never
  re-appended or deleted.
- Inverses (unchanged from 0006):
  - `add_element` ↔ `remove_element` (same `element.id`; the inverse of a `remove_element` carries
    the full element as it was just before the removal);
  - `create_page` ↔ `remove_page` (same `pageId`; the inverse of a `remove_page` carries the page's
    `index`, `background` and optional `title` from just before it was removed);
  - `update_element` → an `update_element` on the same element whose `changes` hold exactly the
    changed fields' earlier values. A field with no earlier value can't be inverted in 1.1, so the
    spec that first writes `update_element` must avoid that case or add a way to clear a field. No
    sprint so far writes `update_element`.

### 4. Validation and replay

- Replaying the log from the start rebuilds the stacks with the rules above. A group whose ops all
  have a `revertsOpId` is:
  - an **undo** if it reverts exactly the ops of the top group of the undo stack, in reverse order;
  - a **redo** if it does the same for the top group of the redo stack.
- Any other group with a `revertsOpId` is rejected when written. That includes:
  - one that reverts only part of a group, or a group that isn't on top;
  - one that mixes ops with and without `revertsOpId`;
  - one in the wrong order;
  - one that reverts an unknown or `system` op.
- Each op in an undo or redo group must be the exact inverse of the op it reverts: the inverse type,
  the same `pageId` and element or page id, and the payload the inverse rule gives.
- Only an undo or redo may reuse an element id or page id that appeared earlier in the log. Any other
  op that reuses one is rejected.
- A `remove_page` is rejected unless the page has no elements at that point in the log. A page
  delete therefore removes the page's elements first, in the same group, from the top of the
  stacking order down, and its undo brings back the page and then its elements from the bottom up.
- A group is all or nothing: if any op of a group is invalid, none of the group is written.

### 5. Stacking order and page order (unchanged from 0006)

- The elements on a page are drawn in the order of each element's **first** `add_element` in the
  log, earliest at the bottom. An element added back by undo or redo returns to its old place among
  the elements still on the page, not on top. No 1.1 op changes this order.
- `create_page` inserts the page at `page.index` and moves every page at that index or later up by
  one. `remove_page` removes the page and moves every later page down by one.

## Consequences

- One undo reverts one gesture: a whole eraser drag, a whole split stroke or a whole page delete.
  Sprint 1 boards, with no groups, undo one op at a time exactly as before.
- Replay still needs nothing but the log: no undo tables, and process death loses nothing.
- `core:model` must change: `CanvasOp` accepts "1.0" and "1.1", carries `groupId` and rejects a
  `groupId` on "1.0". `UndoRedoHistory` and `validateAppendAll` work on groups. `CanvasOpJson`
  round-trips both versions.
- The use cases set one `groupId` on multi-op batches. Undo and redo stay disabled while a group is
  being written.
- `:contracts:test` has fixtures for 1.1 (grouped erase, grouped undo, 1.1 without a group) and for
  the schema-level rejections (`groupId` on 1.0, a `groupId` that isn't a ULID, an unknown minor
  version). The rules that span several ops (partial revert, mixed group, wrong order, reused
  `groupId`, `remove_page` on a non-empty page) aren't expressible in JSON Schema. They are tested
  in `core:model` and `core:data` with fixture logs in `core:testing`, and the backend gets the same
  fixture logs when it starts reading the op log.
- The glossary rows for undo and redo and for op groups follow this ADR.

## Options considered

| Option | Why not chosen |
| --- | --- |
| Infer groups from ops with the same `createdAt` or from adjacent ops by the same author | Batch boundaries aren't in the log, equal timestamps are a coincidence, and sync or the backend can't tell two gestures apart. |
| A new `batch` op type that wraps several ops | `revertsOpId` would point inside another op, every reader would need nested replay, and old ops and grouped ops would follow different shapes. |
| Write "1.1" on every new op | Readers that know only 1.0 would fail on every new op instead of only grouped ones, for no gain. |
| Undo the ops of a group one at a time (keep 0006) | Three undos for one eraser drag, the sprint 1 complaint. |
| Allow a teacher `remove_page` on a non-empty page and restore its elements from the page op | The page op would have to carry every element, and replay would need a second way to bring elements back. |
| Let a group span pages | Nothing in sprint 2 needs it, and undo would have to choose which page to show. A later ADR can loosen this rule. |

## References

- [Board essentials v2 spec](../specs/board-essentials-v2.md)
- [ADR 0002: Canvas operations are the single write path](0002-canvas-ops-as-single-write-path.md)
- [ADR 0006: Op log rules for redo and re-adding elements or pages](0006-op-log-replay-and-undo-redo-rules.md)
- [contracts/README.md](../../contracts/README.md): minor and major version rule
- [JSON Schema 2020-12: `if`, `then`](https://json-schema.org/draft/2020-12/json-schema-core#name-if)
