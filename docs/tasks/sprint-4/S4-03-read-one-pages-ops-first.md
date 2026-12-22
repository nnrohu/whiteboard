# S4-03: domain: read one page's ops first, and an application scope

## Goal
The board can draw the shown page before the whole log is decoded, and background work has an owner.

## Assigned role
A0 Architect

## Spec and design
- Spec: [docs/specs/zoom-and-fast-first-open.md](../../specs/zoom-and-fast-first-open.md); covers [F3](../../specs/zoom-and-fast-first-open.md#fast-first-open), [C4](../../specs/zoom-and-fast-first-open.md#sprint-3-carry-overs)
- Rules: [ADR 0010](../../adr/0010-viewport-is-view-state.md)
- Design: [docs/design/](../../design/README.md), reference only; the spec wins

## Depends on
None

## Paths
- `core/domain/`

## In scope / out of scope
- In: A page-first reader: the ops needed to draw one page (its page-level ops, in log order) without decoding other pages' ops
- In: KDoc: the result draws the page exactly as the whole log would (deleted page = nothing; reverts on that page included)
- In: An `@ApplicationScope` qualifier for an app-lifetime `CoroutineScope` (javax.inject only), for start-up work such as the orphan cleanup
- Out: Implementations (S4-06, S4-13)
- Out: Fakes (S4-05)

## Contracts touched
None

## Acceptance criteria
- [ ] KDoc names the spec item each member serves
- [ ] `./gradlew :core:domain:test :architecture-tests:test` pass

## Definition of done
CI green, reviewed by A7 and the product owner (A0 is the author), docs updated by A10. Under ~400 changed lines; split the PR if larger.
