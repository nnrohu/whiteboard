# S1-06: model: scene graph and CanvasOp types with JSON matching the schema

## Goal
All modules share one Kotlin model of boards, pages, elements and ops that serialises exactly as canvas-ops 1.0.

## Assigned role
A2 Canvas and ink

## Spec and design
- Spec: [docs/specs/board-core.md](../../specs/board-core.md); covers None (enabling task)
- Design: [docs/design/](../../design/README.md), reference only; the spec and its Amendments win

## Depends on
[S1-03](S1-03-dependency-proposals.md)

## Paths
- `core/model/`

## In scope / out of scope
- In: Board, Page, Element (stroke first; other kinds as types only), Stroke, Bounds, Brush, Author, ids, CanvasOp with the five op types
- In: kotlinx.serialization so JSON round-trips with the schema (field names, `type` discriminator, page units)
- In: ULID generation as decided in S1-03 (only if that decision puts it in core:model)
- Out: Applying ops (S1-09)
- Out: Undo/redo (S1-10)

## Contracts touched
None. canvas-ops stays 1.0.

## Acceptance criteria
- [ ] Every valid fixture in contracts/fixtures/canvas-ops/valid decodes and re-encodes to equivalent JSON (unit test)
- [ ] core:model stays pure Kotlin (ARCH-002 passes)

## Definition of done
CI green, reviewed by A0, A7, docs updated by A10. Under ~400 changed lines; split the PR if larger.
