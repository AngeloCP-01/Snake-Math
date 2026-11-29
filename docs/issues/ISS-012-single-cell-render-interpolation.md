# ISS-012 Single-cell synthetic render interpolation

**Found by:** Codex fresh T-008 reviewer · **Date:** 2026-11-29 · **Status:** open — minor deferred

## Symptom

A synthetic one-cell `RenderHistory` can be reset, but an ordinary move has no next tail visit. The rendered tail target stays at the old head, stretching the body during travel and collapsing it at commit.

## Cause

`buildSnakeGeometry` falls back from an absent next tail visit to the current tail point. A one-cell ordinary move needs planned head travel as its tail target instead.

## How to recognise it again

Render a history with one cell, a safe non-growing plan and phase 0→1, then commit. The tail does not travel with the head. This is a static review finding; no dedicated one-cell animation reproduction was added during T-008.

## Fix or workaround

Use the approved renderer fixtures, which start at two cells, and engine-produced Classic configurations, which require at least two. Before introducing one-cell animated inputs, add a continuity regression and use planned travel for the missing tail segment. The reviewer graded this Minor, and the execution workflow defers it rather than expanding implementation.

## Related

- [T-008](../requirements/T-008-custom-snake-rendering.md), [worklog](../worklog/T-008-2026-11-29.md)
- `core/ui/drawing/SnakeGeometry.kt`; no engine/gameplay change is proposed.
