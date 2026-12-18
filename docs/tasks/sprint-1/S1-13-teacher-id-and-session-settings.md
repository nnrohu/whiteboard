# S1-13: data: local teacher id and session settings

## Goal
Ops carry a stable local teacher id, and the app reopens on the same page, tool and colour.

## Assigned role
A6 Data and sync

## Spec and design
- Spec: [docs/specs/board-core.md](../../specs/board-core.md); covers [T1](../../specs/board-core.md#teacher-id), [S2](../../specs/board-core.md#saving-and-offline)
- Design: [docs/design/](../../design/README.md), reference only; the spec and its Amendments win

## Depends on
[S1-03](S1-03-dependency-proposals.md), [S1-07](S1-07-domain-interfaces.md)

## Paths
- `core/data/`

## In scope / out of scope
- In: Teacher id: `u_` plus a ULID, created on first use, stored on the device, never tied to an account
- In: Session settings: last page shown, selected tool, last colour of each tool (pen and highlighter)
- In: Storage as recorded in S1-03
- In: Hilt bindings for these stores in their own Hilt module in core:data (for example SettingsModule), separate from the S1-12 module
- Out: Accounts (open question 10)

## Contracts touched
None. canvas-ops stays 1.0.

## Acceptance criteria
- [ ] The teacher id matches the schema pattern and stays the same across a new repository instance over the same storage
- [ ] Session settings round-trip, including a different colour for pen and highlighter (instrumented if stored in Room or DataStore)
- [ ] A9 reviews the local id

## Definition of done
CI green, reviewed by A0, A7, A9, docs updated by A10. Under ~400 changed lines; split the PR if larger.
