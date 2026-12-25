# 0018: Teacher undo/redo for `Author.Ai` op groups and derived AI attribution

- Status: Accepted
- Date: 2026-12-26
- Deciders: product owner, A0, A5, A9

## Context

In Sprint 17 ([ADR 0017](0017-autopilot-v1-gemini-gateway-and-agent-tools.md)), Autopilot v1 began appending accepted AI draft changes as `Author.Ai(runId)` `CanvasOp`s with `groupId = null`. In `UndoRedoHistory` (`core/model`), every non-`Author.Teacher` op is excluded from `undoGroups`, so once a teacher taps **`Accept & apply`** on an Autopilot draft, they cannot undo the AI run with the Undo button.

`docs/glossary.md` and `docs/architecture.md` also specify `"added by AI"` marking driven by `Author`, while `Element` itself does not carry an `author` column or field (`contracts/canvas-ops.schema.json` remains `1.6` with zero Room schema migration).

## Decision

1. **Grouped accepted AI element runs:** `AcceptAiDraftUseCase` assigns a fresh `groupId` (`canvas-ops` `1.1`) to each contiguous run of two or more `AddElement` ops targeting the same page, preserving ADR 0008 G8 (one page per group) and `1.3`/`1.4` schemas (`SetPageBackground`, `SetPageTitle`, and single ops emit `groupId = null`). A single `groupId` may appear in only one adjacent run.
2. **AI groups are undoable by the teacher:** `UndoRedoHistory` pushes forward `Author.Ai` groups (and single ungrouped `Author.Ai` page ops / `ReorderPages` ops) onto `undoGroups` with computed `InverseSpec`s and clears `redoGroups`, just like teacher-authored forward actions. `Author.System` ops remain non-undoable and never enter `undoGroups`.
3. **Only teachers initiate Undo/Redo:**
   - Non-teacher ops (`Author.Ai` and `Author.System`) **cannot** carry `revertsOpId`.
   - When validating a revert op/group against `targetGroup`:
     - If `targetGroup.author is Author.Teacher`, the revert author must equal `targetGroup.author` (unchanged from ADR 0008).
     - If `targetGroup.author is Author.Ai`, any `Author.Teacher` may perform the undo; the resulting undo op is itself `Author.Teacher`, so subsequent redo follows the standard teacher author match rule.
4. **Derived AI attribution (zero schema/Room change):** `UndoRedoHistory.Session` records `elementId -> runId` whenever an `Author.Ai` `AddElement` or `UpdateElement` op is applied (including during incremental replay). `UndoRedoHistory.Snapshot` exposes `aiAuthoredElementIds: Set<ElementId>` containing only those recorded IDs that currently exist on the board. Redoing an undone AI run preserves the `"AI"` attribution even though the redo `AddElement` op carries `Author.Teacher`.
5. **Backward compatibility:** Existing persisted `Author.Ai` ops with `groupId = null` continue to replay cleanly. If an older test or fixture expects single `Author.Ai` ops to remain non-undoable, update it only where it asserted the pre-ADR-0018 rule; `Author.System` non-undoability stays strictly enforced.

## Consequences

- Tapping **Undo** immediately after accepting an Autopilot draft reverts the entire AI lesson draft in one step; **Redo** restores the entire draft in one step with `"AI"` attribution intact.
- `contracts/canvas-ops.schema.json` remains `1.6` and `contracts/agent-tools.schema.json` remains `1.0`.
- Zero Room database migrations are required; both undo history and `"AI"` attribution come deterministically from the append-only op log.
- `core:ui` / `feature:board` can render subtle `"AI"` badges and TalkBack descriptions for elements in `snapshot.aiAuthoredElementIds` without touching persistence.

## Options considered

| Option | Why not chosen |
| --- | --- |
| Keep `Author.Ai` non-undoable (ADR 0017 behavior) | Teachers need a fast, safe single-tap Undo in live classrooms if an accepted AI draft covers or clutters a page. |
| Store `author` directly on `Element` in `canvas-ops` | Requires a `canvas-ops` contract bump and model/serializer churn when `CanvasOp.author` already lives in the op log. |
| Revert AI ops using `Author.Ai` as the undo author | Violates provenance: the teacher decided to press Undo, not the AI. Recording `Author.Teacher` keeps the audit log truthful. |

## References

- [ADR 0002: Canvas operations are the single write path](0002-canvas-ops-as-single-write-path.md)
- [ADR 0008: Op groups, group-level undo and canvas-ops 1.1](0008-op-groups-and-canvas-ops-1-1.md)
- [ADR 0017: Autopilot v1 — Google Gemini gateway, beta JWT auth, and `agent-tools` 1.0](0017-autopilot-v1-gemini-gateway-and-agent-tools.md)
