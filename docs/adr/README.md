# Architecture Decision Records

Each significant decision gets one numbered file here, following
[adr.github.io](https://adr.github.io/). ADRs stop agents from re-proposing rejected options, so
always list what was considered and why it lost.

| # | Title | Status |
| --- | --- | --- |
| [0001](0001-clean-architecture.md) | Clean Architecture with a multi-module layout | Accepted |
| [0002](0002-canvas-ops-as-single-write-path.md) | Canvas operations are the single write path | Accepted |
| [0003](0003-ai-only-via-backend.md) | The app reaches cloud AI models only through our backend | Accepted |
| [0004](0004-ktor-http-client.md) | The app talks to our backend with the Ktor client on the OkHttp engine | Accepted |
| [0005](0005-python-fastapi-backend.md) | The backend is written in Python with FastAPI | Accepted |
| [0006](0006-op-log-replay-and-undo-redo-rules.md) | Op log rules for redo and re-adding elements or pages | Superseded by 0008 |
| [0007](0007-board-ink-route-and-highlighter-compositing.md) | Board drawing surface route and highlighter compositing | Accepted |
| [0008](0008-op-groups-and-canvas-ops-1-1.md) | Op groups, group-level undo and canvas-ops 1.1 | Accepted |
| [0009](0009-board-level-ops-and-board-delete.md) | Board-level ops, canvas-ops 1.2 and deleting a board | Accepted |
| [0010](0010-viewport-is-view-state.md) | The viewport (zoom and pan) is view state | Accepted |
| [0011](0011-set-page-background-and-canvas-ops-1-3.md) | `set_page_background` and `canvas-ops` 1.3 | Accepted |
| [0012](0012-set-page-title-and-canvas-ops-1-4.md) | `set_page_title` and `canvas-ops` 1.4 | Accepted |
| [0013](0013-reorder-pages-and-canvas-ops-1-5.md) | `reorder_pages` and `canvas-ops` 1.5 | Accepted |
| [0014](0014-reorder-elements-and-canvas-ops-1-6.md) | `reorder_elements` and `canvas-ops` 1.6 | Accepted |
| [0015](0015-mlkit-digital-ink-and-network-allowlist.md) | ML Kit Digital Ink and release network permission allow-list | Accepted |
| [0016](0016-mlkit-workmanager-transitive-permissions.md) | Allow ML Kit WorkManager transitive permissions in release allow-list | Accepted |
| [0017](0017-autopilot-v1-gemini-gateway-and-agent-tools.md) | Autopilot v1 — Google Gemini gateway, beta JWT auth, and `agent-tools` 1.0 | Accepted |
| [0018](0018-ai-group-undo-redo-and-attribution.md) | Teacher undo/redo for `Author.Ai` op groups and derived AI attribution | Accepted |
| [0019](0019-agent-tools-1-1-temp-page-id-and-draft-selection.md) | `agent-tools` 1.1 `tempPageId` multi-page draft linking and per-item review selection | Accepted |
| [0020](0020-sympy-math-solver-and-backend-tools.md) | Deterministic SymPy maths solver in `backend/tools/` and `MathSolver` domain port | Accepted |
| [0021](0021-default-beta-gateway-and-health-check.md) | Pre-configured Lightsail beta gateway default, explicit clear sentinel, and `/healthz` check | Accepted |

## Process

1. Copy [template.md](template.md) to `NNNN-short-title.md` with the next free number.
2. Open a PR with status "Proposed". A0 reviews; the product owner merges.
3. Merging to `main` accepts the ADR: set its status to "Accepted" in the same PR before merge.
4. Never edit the decision of an accepted ADR. Write a new ADR that supersedes it and set the old
   one's status to "Superseded by NNNN".

Every change to a contract in `contracts/` needs an ADR.
