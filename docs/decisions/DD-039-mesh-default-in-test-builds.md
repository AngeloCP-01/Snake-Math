# DD-039 Use the Classic mesh by default in debug and pacing builds

**Decided by:** Claude under Dev's advance approval, pending Dev's review · **Date:** 2026-12-23 · **Status:** accepted
**Satisfies:** [P-024](../requirements/P-024-long-snake-rendering.md) and [T-024](../requirements/T-024-long-snake-rendering.md)

## Question

Ordinary Classic becomes very slow with a long snake. Where should the faster mesh renderer replace the current one?

## Options considered

| Option | For | Against |
|---|---|---|
| Debug and pacing builds, once the comparison passes | Dev can play the fix without launch arguments. Release stays on the approved renderer. | Release players do not benefit yet. |
| Every build | Ships the improvement at once. | Skips the visual approval and lower-end phone evidence required by [DD-034](DD-034-classic-canvas-mesh.md). |
| Keep it opt-in | No visual risk. | Ordinary play keeps lagging, and opt-in launches turn off crickets and grass. |

## Decision

After the T-024 comparison meets its targets, ordinary Classic uses the mesh in the debug and pacing builds on API 29 and newer with a hardware canvas. Everything else falls back to the current renderer. Release behavior does not change.

If the targets are missed after the one permitted correction, the default changes only when the mesh is clearly faster at every measured length. In that case report the task as partial.

## Why

Dev asked for the lag to be fixed. The test builds are the ones Dev installs and plays. DD-034 already sets the conditions for release, and Dev has not waived them.

## Consequences

This supersedes only the part of DD-034 that keeps the current renderer as the default in debug play. Its release conditions remain. Promoting the mesh to release later means moving the mesh sources into the main source set and needs Dev's visual approval plus phone evidence.

## Outcome (2026-12-23)

The fallback branch applies. After the one permitted correction, frame rate and pause targets passed at 32, 64 and 96 cells on both courses, but every run missed the 95% move target. The mesh was clearly faster at every length, so the default changed and T-024 is recorded as partial. The 96-cell comparison was repeated on the final code. For 32 and 64 cells the current renderer's figures come from the earlier [baseline](../verification/T-024/receipts/baseline.csv). [Results](../verification/T-024/README.md#ordinary-play-after-task-3)
