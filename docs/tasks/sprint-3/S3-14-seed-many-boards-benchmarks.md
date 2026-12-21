# S3-14: app: seed many boards for benchmarks

## Goal
Benchmarks can start the app with 50 boards.

## Assigned role
A0 Architect

## Spec and design
- Spec: [docs/specs/boards-and-fast-open.md](../../specs/boards-and-fast-open.md); covers [F1](../../specs/boards-and-fast-open.md#opening-fast)
- Contract rules: [ADR 0009](../../adr/0009-board-level-ops-and-board-delete.md)
- Design: [docs/design/](../../design/README.md), reference only; the spec wins

## Depends on
[S3-08](S3-08-use-cases-create-rename-delete.md)

## Paths
- `app/src/benchmark/`

## In scope / out of scope
- In: A `seed_boards` method on `BenchmarkSeedProvider`: 50 titled boards of 20 strokes each, idempotent
- In: Keep the provider out of debug and release (the S2-13 manifest check still passes)
- Out: Benchmark code (S3-15)

## Contracts touched
None

## Acceptance criteria
- [ ] Seeding twice gives the same 50 boards
- [ ] #84 (A9 permission decision) is linked in the PR

## Definition of done
CI green, reviewed by A7 and the product owner (A0 is the author), docs updated by A10. Under ~400 changed lines; split the PR if larger.
