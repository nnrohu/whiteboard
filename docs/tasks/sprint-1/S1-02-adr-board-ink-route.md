# S1-02: architecture: decide how the board screen hosts the Ink drawing surface

## Goal
A2 can build the drawing surface in core:ink and show it in feature:board without breaking a dependency rule.

## Assigned role
A0 Architect

## Spec and design
- Spec: [docs/specs/board-core.md](../../specs/board-core.md); covers [B1](../../specs/board-core.md#before-builders-start)
- Design: [docs/design/](../../design/README.md), reference only; the spec and its Amendments win

## Depends on
None

## Paths
- `docs/adr/0007-*.md`
- `docs/architecture.md, docs/adr/README.md (A10 approves)`
- `build-logic/.../ModuleGraph.kt and architecture-tests/ (only if a rule changes)`

## In scope / out of scope
- In: Compare the two options in the spec: app passes the core:ink surface into the board screen (slot), or allow feature:board -> core:ink
- In: Read the Compose and Ink docs on hosting InProgressStrokes inside another composable before deciding
- In: A2 spike (throwaway, not merged): confirm that only one pointer can draw and that a FLAG_CANCELED pointer's wet ink can be rolled back, and whether that needs the View API (InProgressStrokesView in an AndroidView) instead of the InProgressStrokes composable. If neither allows it, stop and take the spec's single-pointer rule back to the product owner
- In: Record the highlighter compositing rule for each theme so S1-05 and S1-15 use the same formula. Compose BlendMode.Multiply works only on API 29+ and falls back to plain alpha below it, so do not use it. Proposal from the spec: opaque highlight.* tokens per theme, composited with Modulate in light and Screen in dark. The spike confirms on an API 24 emulator that both render as their formulas say, with no holes or flicker, and decides how wet highlighter ink looks before pen-up
- In: Write ADR 0007 with the choice and the rejected option
- In: If a rule changes: update architecture.md, ModuleGraph.kt and ARCH tests in the same PR
- Out: Building the surface itself (S1-15)

## Contracts touched
None. canvas-ops stays 1.0.

## Acceptance criteria
- [ ] ADR 0007 Accepted; it records the route, the spike result and the highlighter compositing rule for light and dark, with the exact formula S1-05 tests
- [ ] `./gradlew check` passes (module graph and Konsist rules agree with the ADR)

## Definition of done
CI green, reviewed by A0 (author), A2 reviews feasibility, product owner merges, docs updated by A10. Under ~400 changed lines; split the PR if larger.
