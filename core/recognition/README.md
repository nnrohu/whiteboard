# core:recognition

**Owner:** A3 Recognition · **Layer:** Platform

## Purpose
Handwriting to text (English and Hindi first), shape and maths typesetting with ML Kit Digital Ink. Implements `StrokeRecognizer`.

## Public API
Types other modules may use live in `com.chalkmate.core.recognition.api`. Everything else is `internal`.

Week 0: empty scaffold. A10 fills in this table when the owner's PR that adds a type merges.

| Type | What it does |
| --- | --- |
| | |

## Allowed dependencies
`core:domain`. See [docs/architecture.md](../../docs/architecture.md#modules); anything else fails the build.

## How to test
- Unit tests: `./gradlew :core:recognition:testDebugUnitTest`
- Fakes for `core:domain` interfaces live in `core:testing`.
