# S1-14: ink: map Ink strokes to model strokes, split long strokes, hit-test the eraser

## Goal
A stroke drawn with Jetpack Ink becomes schema-valid model strokes, and the eraser knows which strokes it touches.

## Assigned role
A2 Canvas and ink

## Spec and design
- Spec: [docs/specs/board-core.md](../../specs/board-core.md); covers [D4](../../specs/board-core.md#drawing), [D5](../../specs/board-core.md#drawing), [D7](../../specs/board-core.md#drawing), [E1](../../specs/board-core.md#erasing)
- Design: [docs/design/](../../design/README.md), reference only; the spec and its Amendments win

## Depends on
[S1-03](S1-03-dependency-proposals.md), [S1-06](S1-06-model-types.md)

## Paths
- `core/ink/`
- `core/model/ (splitting, and the hit test if done in pure Kotlin)`

## In scope / out of scope
- In: Convert Ink strokes to model strokes in page units with pressure and times; brush families pen and highlighter with the sizes from open question 7
- In: Split strokes over 10,000 points into parts sharing their boundary point, times rebased to 0. Done on core:model points so it is a JVM unit test
- In: Eraser hit test returning the ids of whole strokes touched on the current page, with the tolerance from open question 7: Ink geometry APIs (instrumented tests, because Ink's native code does not run in JVM unit tests) or pure Kotlin on model polylines (JVM tests). A2 records the choice in the PR
- In: Ink-to-model conversion tests are instrumented (core/ink/src/androidTest), run locally and recorded in the PR
- Out: The composable surface (S1-15)
- Out: Writing ops (S1-16)

## Contracts touched
None. canvas-ops stays 1.0.

## Acceptance criteria
- [ ] Unit test: a 25,000-point stroke becomes 3 parts of at most 10,000 points with shared boundaries; every part has the same brush and starts at time 0
- [ ] Test: pen maps to brush family pen with size 4 and highlighter to family highlighter with size 24 page units; the pen uses a pressure-sensitive Ink brush family and converted points keep the input pressure
- [ ] Converted strokes serialise with the core:model JSON; S1-11 validates them against the schema
- [ ] Test: the hit test finds touched strokes and ignores other pages

## Definition of done
CI green, reviewed by A0, A7, docs updated by A10. Under ~400 changed lines; split the PR if larger.
