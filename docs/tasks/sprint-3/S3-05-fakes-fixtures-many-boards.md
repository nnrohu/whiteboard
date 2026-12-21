# S3-05: testing: fakes and fixtures for many boards

## Goal
Every Sprint 3 builder tests against fakes that follow ADR 0009.

## Assigned role
A7 QA

## Spec and design
- Spec: [docs/specs/boards-and-fast-open.md](../../specs/boards-and-fast-open.md); covers [B2](../../specs/boards-and-fast-open.md#before-builders-start), [SV2](../../specs/boards-and-fast-open.md#saving-and-offline)
- Contract rules: [ADR 0009](../../adr/0009-board-level-ops-and-board-delete.md)
- Design: [docs/design/](../../design/README.md), reference only; the spec wins

## Depends on
[S3-04](S3-04-interfaces-boards-summaries-page-revisions.md)

## Paths
- `core/testing/`

## In scope / out of scope
- In: Fakes for the summary reader, board deleter, page revision reader and title formatter
- In: The fake op log store can fail part-way through a delete, for SV2
- In: Fixture boards: a titled board, a renamed board, a sprint 2 board with no title, and a 50-board set (20 strokes each) for the home benchmark
- Out: Production code

## Contracts touched
None

## Acceptance criteria
- [ ] Fakes have their own unit tests
- [ ] Every fixture is named for what it tests

## Definition of done
CI green, reviewed by A0 (A7 is the author), docs updated by A10. Under ~400 changed lines; split the PR if larger.
