# S3-07: data: summaries, board delete and per-board page

## Goal
The home list is always right and a deleted board is really gone.

## Assigned role
A6 Data and sync

## Spec and design
- Spec: [docs/specs/boards-and-fast-open.md](../../specs/boards-and-fast-open.md); covers [F9](../../specs/boards-and-fast-open.md#opening-fast), [BH1](../../specs/boards-and-fast-open.md#boards-on-the-home-screen), [BH5](../../specs/boards-and-fast-open.md#boards-on-the-home-screen), [BH7](../../specs/boards-and-fast-open.md#boards-on-the-home-screen), [SV2](../../specs/boards-and-fast-open.md#saving-and-offline), [BH3](../../specs/boards-and-fast-open.md#boards-on-the-home-screen)
- Contract rules: [ADR 0009](../../adr/0009-board-level-ops-and-board-delete.md)
- Design: [docs/design/](../../design/README.md), reference only; the spec wins

## Depends on
[S3-05](S3-05-fakes-fixtures-many-boards.md), [S3-06](S3-06-room-migration-page-ids-summaries.md)

## Paths
- `core/data/`

## In scope / out of scope
- In: Update the board's summary inside the same transaction as every `appendAll`
- In: Rebuild all summaries from the op logs when the table is empty or invalid
- In: Implement the page revision reader from `page_id` and `seq`
- In: `BoardDeleter`: one transaction for rows and summary, drop `RoomBoardRepository`'s cache for the board, then delete saved page images and session entries; on start, remove derived data for boards with no rows
- In: Persist the last page per board and the home-or-board flag in session settings
- Out: Use cases (S3-08)
- Out: UI

## Contracts touched
None

## Acceptance criteria
- [ ] Deleting the summaries and reopening gives the same list on every fixture
- [ ] A store failure part-way through a delete leaves the whole board (SV2)
- [ ] After a delete no file under `cacheDir/dry_pages/` belongs to the board
- [ ] A9 reviews the delete path

## Definition of done
CI green, reviewed by A0 and A7, docs updated by A10. Under ~400 changed lines; split the PR if larger.
