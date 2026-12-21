# 0002: Canvas operations are the single write path

- Status: Accepted. [ADR 0009](0009-board-level-ops-and-board-delete.md) adds one exception to "ops are
  never deleted": deleting a whole board removes its op log.
- Date: 2026-12-18
- Deciders: product owner, A0, A2, A4, A6

## Context

Three different sources change a board: the teacher's pen and gestures, UI commands ("Simplify",
"New page") and the AI agent. Each needs undo/redo, offline saving, sync to the backend and, for AI
changes, visible "added by AI" marking with accept/reject. If each source wrote to storage in its
own way, every one of those features would be built three times, and a confused model could write
anything.

## Decision

1. Every change to a board is a `CanvasOp`, defined by the JSON Schema
   [`contracts/canvas-ops.schema.json`](../../contracts/canvas-ops.schema.json), version **1.0**.
2. Ops are appended to an append-only **op log** per board in `core:data`. The board's state is the
   result of applying the log in order. Nothing else writes board content to Room.
3. Every op carries `schemaVersion`, a ULID `opId`, `boardId`, `pageId`, an `author` (`teacher`,
   `ai` with its `runId`, or `system`), a `type` and `createdAt`.
4. Version 1.0 has five op types: `add_element`, `update_element`, `remove_element`, `create_page`
   and `remove_page`. Element kinds: `stroke`, `text`, `shape`, `equation`, `image`.
5. Undo appends the inverse op with `revertsOpId` pointing at the op it undoes. Ops are never deleted
   or edited in the log.
6. Agent tool calls (`add_element`, `update_element`, `create_page`, `insert_equation`,
   `create_quiz`, ...) are a separate contract owned by A4. `core:ai` validates each call and maps it
   to one or more `CanvasOp`s; for example `insert_equation` becomes an `add_element` of kind
   `equation`. Tool calls never reach the op log directly.
7. Element positions use **page units**: each page is a 1600 x 900 coordinate space (16:9),
   independent of screen size and zoom. Colours are design tokens (`ink.primary`), never raw values,
   so boards follow the light or dark theme.
8. The schema is strict (`unevaluatedProperties: false`). An op that does not validate is rejected,
   not repaired.
9. Contract versioning follows semantic versioning:
   - **Minor** (1.0 → 1.1): new optional fields, new op types or new element kinds. Readers on an
     older minor reject what they don't know, so the backend must never send ops newer than the
     contract version the app declares in its requests.
   - **Major** (1.x → 2.0): anything else. Needs a new ADR and a migration of stored op logs.

## Consequences

- Undo/redo, sync, offline saving and AI marking are each built once, on the op log.
- The agent can only do what the schema allows; validation happens before anything is applied.
- Contract tests (fixtures valid and invalid against the schema) run in CI.
- Strokes store their points inline, so op logs can get large. A2 may add a compact stroke encoding
  in a minor version once Jetpack Ink storage is evaluated.
- Quizzes are not in 1.0. `create_quiz` will need a new element kind in 1.1 before Autopilot ships
  quizzes.
- Fixed 16:9 pages mean no infinite canvas in the MVP. Changing that is a major version.

## Options considered

| Option | Why not chosen |
| --- | --- |
| Write the current board state directly to Room (CRUD) | Undo, sync and AI marking would each need separate change tracking; AI writes would be hard to audit. |
| Let the AI produce `CanvasOp`s directly | Couples the model's output format to our storage format; any storage change would need prompt changes and re-evaluation. Tool calls stay stable while ops evolve. |
| CRDT library (e.g. Automerge, Yjs) | Real-time multi-writer editing is not an MVP need; a single-writer op log is simpler to reason about and test. Revisit if live co-teaching is planned. |
| Infinite canvas with free coordinates | Harder to present full-screen, export to PDF and lay out AI content; the product is designed around pages. |

## References

- [JSON Schema 2020-12](https://json-schema.org/specification)
- [ULID specification](https://github.com/ulid/spec)
- [Semantic Versioning](https://semver.org/)
