# 0019: `agent-tools` 1.1 `tempPageId` multi-page draft linking and per-item review selection

- Status: Accepted
- Date: 2026-12-26
- Deciders: product owner, A0, A4, A5, A9

## Context

In `contracts/agent-tools.schema.json` `1.0` ([ADR 0017](0017-autopilot-v1-gemini-gateway-and-agent-tools.md)), `create_page` cannot assign a draft identifier, so subsequent tool calls (`set_page_background`, `set_page_title`, `add_text`, `add_shape`, `add_equation`) can only target already-persisted `p_...` page IDs on the board snapshot. As a result, Autopilot cannot draft a multi-page lesson in one run and populate each newly created page cleanly before the teacher taps **`Accept & apply`**.

Separately, teachers reviewing an Autopilot draft currently have an all-or-nothing choice (`Accept & apply` vs `Discard`). Teachers need to inspect proposed changes grouped by target page and uncheck individual items they do not want on the board.

## Decision

1. **`contracts/agent-tools.schema.json` `1.1` (additive, backward-compatible minor bump):**
   - `schemaVersion` accepts `"1.0"` or `"1.1"`. Writers emit the lowest version needed (`"1.0"` when no `tempPageId` or `tmp_...` reference is used; `"1.1"` otherwise).
   - Add `$defs/tempPageId`: `^tmp_[A-Za-z0-9]{1,36}$` (distinct prefix so draft IDs can never collide with persisted `p_...` `PageId`s).
   - Add `$defs/pageRef`: `^(p_[A-Za-z0-9]{1,40}|tmp_[A-Za-z0-9]{1,36})$`.
   - Under `schemaVersion: "1.0"`, `create_page.args` continues to forbid `tempPageId` and the other five tools continue to require `^p_[A-Za-z0-9]{1,40}$`.
   - Under `schemaVersion: "1.1"`, `create_page.args` accepts optional `tempPageId`, and `set_page_background`, `set_page_title`, `add_text`, `add_shape`, and `add_equation` accept `pageRef` in `args.pageId`.
2. **Cross-call page-reference integrity (enforced on both server and client):**
   - `tempPageId` values must be unique across all `create_page` calls within one run.
   - Any tool call referencing `tmp_...` must appear **after** the `create_page` call defining that `tempPageId` (no forward or dangling references).
   - Any tool call referencing `p_...` must match an existing page on the board snapshot (`backend/agent-gateway`) / live board (`core:domain`).
   - `backend/agent-gateway` enforces these invariants before streaming `tool_call` events / finishing the run; `core:domain` enforces them again inside `AcceptAiDraftUseCase` before writing a single `CanvasOp`.
3. **Domain representation (preserving strict `PageId` in `core:model`):**
   - `core:model`'s `PageId` stays strictly `^p_[A-Za-z0-9]{1,40}$` (never relaxed for draft references).
   - `core:domain` adds `TempPageId` (`^tmp_[A-Za-z0-9]{1,36}$`) and `sealed interface AiPageTarget` (`Existing(val pageId: PageId)` | `Temp(val tempPageId: TempPageId)`), plus optional `tempPageId: TempPageId? = null` on `AiToolCall.CreatePage`.
   - `AcceptAiDraftUseCase` resolves each `create_page.tempPageId` to a freshly generated `PageId` sequentially and commits all ops inside one atomic `OpLogWriter.appendAll(ops)` call while preserving `ADR 0008` G8 (one page per `groupId`) and `ADR 0018` grouped AI Undo/Redo.
4. **Per-item review selection (`selectedToolCallIds`):**
   - `AcceptAiDraftUseCase.invoke(draft, selectedToolCallIds: Set<String>? = null)` filters `draft.toolCalls` (preserving original order) before validation and op generation. `null` keeps the previous apply-all behavior.
   - Unchecking a `create_page` call in `feature:autopilot` automatically unchecks (and disables) every dependent tool call referencing its `tempPageId`. Passing a dangling reference directly to `AcceptAiDraftUseCase` fails closed before writing anything.
5. **Gateway timeout guard:**
   - `backend/agent-gateway` adds a configurable `GEMINI_REQUEST_TIMEOUT_SECONDS` guard around Gemini API calls so stalled upstream models emit a structured SSE `error` (`timeout`) promptly instead of hanging indefinitely.
6. **Unchanged invariants:**
   - `contracts/canvas-ops.schema.json` remains `1.6`.
   - Zero Room schema migrations.
   - Exact 6 allow-listed release permissions (`ADR 0015` + `ADR 0016`), `android:allowBackup="false"`, zero API keys or GenAI SDKs inside the Android APK.

## Consequences

- Multi-page Autopilot drafts can safely create and populate multiple pages (`"New Page 2"`, `"New Page 3"`, etc.) in one reviewed batch while existing `1.0` callers, fixtures, and persisted op logs remain 100% unaffected.
- Invalid states (both `pageId` and `tempPageId` set, or neither set) are impossible in Kotlin via `AiPageTarget`.
- Teachers can exclude unwanted proposed pages or individual elements before committing to the op log.

## Options considered

| Option | Why not chosen |
| --- | --- |
| Relax `core:model`'s `PageId` regex to allow `tmp_` | Leaks transient AI draft IDs into persisted scene-graph types and Room op log boundaries. |
| Let the gateway invent real `p_` IDs | Server does not own client ID generation or collision guarantees; `tmp_` keeps ID minting strictly inside `AcceptAiDraftUseCase`. |
| Bump `agent-tools` to `2.0` | Unnecessary breaking change: `1.0` payloads remain strictly valid and `tempPageId` is purely additive. |

## References

- [ADR 0002: Canvas operations are the single write path](0002-canvas-ops-as-single-write-path.md)
- [ADR 0008: Op groups, group-level undo and canvas-ops 1.1](0008-op-groups-and-canvas-ops-1-1.md)
- [ADR 0017: Autopilot v1 — Google Gemini gateway, beta JWT auth, and `agent-tools` 1.0](0017-autopilot-v1-gemini-gateway-and-agent-tools.md)
- [ADR 0018: Teacher undo/redo for `Author.Ai` op groups and derived AI attribution](0018-ai-group-undo-redo-and-attribution.md)
- [JSON Schema 2020-12](https://json-schema.org/specification)
