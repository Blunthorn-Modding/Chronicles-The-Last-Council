# Repository split verification — 5 December 2026

This verifies the repository/build split, not a new gameplay release.

- Java tests: 263 passed, 0 existing skips, no failures or errors.
- Independent Git directory and expected GitHub origin verified.
- Required README, contributor instructions, license, ignore rules and checksum-pinned Gradle wrapper present.
- Staged diff whitespace checks passed. The wrapper has executable mode for Unix checkouts.
- All 209 original module source files preserved; only Fabric version/dependency/contact metadata was adapted.
- Production artifact SHA-256: `816defff027537d017c1781ce75b523296ae16b39d8808f1c4e3c6d4237546d6`.
- `powershell -NoProfile -ExecutionPolicy Bypass -File ./dev.ps1 -Task build -Offline` passed, including client compilation where present.
- Production Fabric loader tests passed: exact Core `0.3.4-split.1` starts; missing Core and fixture-only `0.3.4-split.2` are rejected.
- Core classes and its mod jar are not bundled in the companion.
- Both relocated bot test files passed with `node --test` (6 tests); acoustic path adapters passed `python -m py_compile`.

No installed worlds, player data or released artifacts were upgraded. Server
startup/loader checks do not establish client rendering, audio or gameplay
acceptance. The historical native harnesses, full acoustic suite and explicit
large ecology benchmarks were not rerun. First-time dependency downloads on
a clean machine were not tested; the migration used the existing cache.

Workspace evidence is in `../reports/split-verification.json`,
`../reports/split-runtime.json` and the matching build/runtime logs. These are
local evidence, not required source dependencies. Original history is retained
in the verified archive bundle described in MIGRATION.md.
