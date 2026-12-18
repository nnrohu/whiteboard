# S1-21: benchmarks: drawing frame timing and board open time

## Goal
The team has real numbers to agree the performance targets.

## Assigned role
A7 QA

## Spec and design
- Spec: [docs/specs/board-core.md](../../specs/board-core.md); covers [F1](../../specs/board-core.md#performance), [F2](../../specs/board-core.md#performance)
- Design: [docs/design/](../../design/README.md), reference only; the spec and its Amendments win

## Depends on
[S1-04](S1-04-test-modules.md), [S1-08](S1-08-testing-fakes.md), [S1-19](S1-19-app-wiring.md)

## Paths
- `benchmarks/`

## In scope / out of scope
- In: Macrobenchmark that draws strokes and reports frame timing
- In: (stretch) Cold start until all strokes of the current page are drawn (time to full display, reported by S1-18) with the 1,000-stroke fixture seeded by the S1-19 hook
- Out: Agreeing the targets (needs the reference devices, open question 2)

## Contracts touched
None. canvas-ops stays 1.0.

## Acceptance criteria
- [ ] Benchmarks run on any physical device until open question 2 is answered; results JSON in the PR

## Definition of done
CI green, reviewed by A0, A2, docs updated by A10. Under ~400 changed lines; split the PR if larger.
