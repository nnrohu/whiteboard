# core:model

**Owner:** A2 Canvas and ink · **Layer:** Domain (pure Kotlin)

## Purpose
The scene graph: `Board`, `Page`, `Element`, `Stroke`, `CanvasOp`, `Author`. Plain Kotlin types mirroring `contracts/canvas-ops.schema.json`. No behaviour beyond validation and copying.

## Public API
The whole module is public API (exempt from the `api` package rule). Package: `com.chalkmate.core.model`.

Week 0: empty scaffold. The owner fills in this table as types are added.

| Type | What it does |
| --- | --- |
| | |

## Allowed dependencies
Nothing. See [docs/architecture.md](../../docs/architecture.md#modules); anything else fails the build.

## How to test
- Unit tests: `./gradlew :core:model:test`
- Fakes for `core:domain` interfaces live in `core:testing`.
