# Changelog

All notable changes to Chalkmate are documented in this file.

The format follows [Keep a Changelog](https://keepachangelog.com/en/1.1.0/), and this project intends to adhere to [Semantic Versioning](https://semver.org/spec/v2.0.0.html) once `1.0.0` is tagged.

## [Unreleased]

### Added
- Multi-module Clean Architecture Android scaffold (`app`, `core/*`, `feature/*`, `build-logic`, `contracts`, `architecture-tests`).
- Core offline whiteboard (`feature:board`, `core:ink`) powered by Jetpack Ink with pen, highlighter, eraser, stylus-only mode, light/dark themes, adaptive phone/compact-height/tablet layouts, undo/redo, and multi-page management.
- Versioned `CanvasOp` append-only op log (`contracts/canvas-ops.schema.json`), Room persistence, op groups (`canvas-ops` 1.1, ADR 0008), and board-level ops / guarded deletion (`canvas-ops` 1.2, ADR 0009).
- Dry-page PNG caching, parallel op-log decoding, and revision-keyed saved-image-first rendering for fast board opens.
- Multi-board Home screen (`feature:home`) with create, rename (80-code-point emoji-safe), and delete flows, accessibility support, and Roborazzi light/dark screenshot tests.
- Navigation 3 routing (`app`) between Home and Board with process-death/state restoration and offline-only (`no INTERNET permission`) verification.
- `:baselineprofile`, `:benchmarks`, and `:e2e` test modules covering cold-start Macrobenchmarks and UI Automator end-to-end journeys.
- Open-source contributor documentation and templates (`LICENSE`, `CONTRIBUTING.md`, `CODE_OF_CONDUCT.md`, `SECURITY.md`, YAML issue forms).
