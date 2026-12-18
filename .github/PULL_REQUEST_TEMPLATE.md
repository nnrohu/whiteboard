<!--
Title: Conventional Commit, e.g. feat(board): lasso select
Keep it under ~400 changed lines and one concern. Never commit secrets, API keys or real student data.
Write "None" in a section rather than deleting it.
-->

## What changed
Closes #

## Architecture impact
<!-- Modules touched, new dependencies between modules, contract changes (with ADR link), new public API. -->

## References
<!-- Official doc pages, changelogs and release notes you used (docs first, never from memory). -->
-

## Skills updated
<!-- Skills you updated to a newer version during this task, or "None". -->

## Dependency proposal
<!-- Only for a new library. Otherwise "None". -->
| Check | Result |
| --- | --- |
| Library and version | |
| Alternatives checked (Jetpack / Kotlin standard first) | |
| Licence (Apache-2.0, MIT or BSD) | |
| Last release (within 6 months) | |
| Adoption | |
| Min SDK / Kotlin / Compose compatible | |
| Open high-severity advisories | |
| APK size impact | |

## How I tested
<!-- Commands run (at least ./gradlew check), tests added, devices used. -->

## Screenshots
<!-- UI changes only: light and dark. -->

## Checklist
- [ ] `./gradlew check` passes locally
- [ ] Tests added (fakes from core:testing; a failing test first for bug fixes)
- [ ] Only paths my role owns in CODEOWNERS (or an issue opened for the owner)
- [ ] Docs updated (module README, AGENTS.md, glossary) if public API or rules changed
- [ ] No new warnings
