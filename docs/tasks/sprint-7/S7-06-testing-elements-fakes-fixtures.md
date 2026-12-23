# S7-06: testing: `FakeLocalImageAssetStore` and teaching-element fixtures

## Goal
Provide reusable fakes and fixture op logs in `core:testing` for shapes, text, images, resize groups and `reorder_pages` (`1.5`).

## Assigned role
A7 QA

## Paths
- `core/testing/src/main/`, `core/testing/src/test/`, `core/testing/README.md`

## Acceptance criteria
- [ ] `FakeLocalImageAssetStore` supports put/get/delete/failure simulation without disk I/O
- [ ] `TeachingElementsFixtures` covers all 5 shapes, UTF-8/Devanagari text, image with required `alt`, mixed resize group and `reorder_pages` undo/redo
- [ ] `:core:testing:check :contracts:test :architecture-tests:test` pass
