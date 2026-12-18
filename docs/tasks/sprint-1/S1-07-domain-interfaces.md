# S1-07: domain: interfaces for the board, op log, teacher id and session settings

## Goal
Data, ink and UI work can start in parallel against agreed interfaces.

## Assigned role
A0 Architect

## Spec and design
- Spec: [docs/specs/board-core.md](../../specs/board-core.md); covers [B2](../../specs/board-core.md#before-builders-start)
- Design: [docs/design/](../../design/README.md), reference only; the spec and its Amendments win

## Depends on
[S1-06](S1-06-model-types.md)

## Paths
- `core/domain/`

## In scope / out of scope
- In: Small interfaces (plan: interface segregation): reading a board, appending to its op log, the teacher id, the session settings (last page, tool, last colour of each tool)
- In: The id generator interface (or clock and random source) as decided in S1-03
- In: Dispatchers injected, no Android types (ARCH-002)
- Out: Implementations (S1-12, S1-13)
- Out: Use cases (S1-16)

## Contracts touched
None. canvas-ops stays 1.0.

## Acceptance criteria
- [ ] Interfaces in com.chalkmate.core.domain.api with KDoc
- [ ] `./gradlew check` passes

## Definition of done
CI green, reviewed by A2, A6, A7 review; A0 merges, docs updated by A10. Under ~400 changed lines; split the PR if larger.
