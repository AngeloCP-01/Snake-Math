# DD-042 Give MDAS its own state and engine

**Decided by:** Claude under Dev's advance approval, pending Dev's review · **Date:** 2026-12-23 · **Status:** accepted
**Satisfies:** [P-025](../requirements/P-025-mdas-engine.md) and [T-025](../requirements/T-025-mdas-engine.md)

## Question

The [architecture](../architecture.md#6-domain-state-and-transition-contract) sketches one shared `GameState` for both modes. The code has a Classic-only `ClassicState` and `ClassicEngine`. Where should MDAS go?

## Options considered

| Option | For | Against |
|---|---|---|
| Separate `MdasState` and `MdasEngine`, sharing the movement parts | Classic stays as tested. MDAS has no crickets, collision or full-board ending to work around. | M6 must teach the shared `GameViewModel` about two state types. |
| Merge both modes into one state now | Matches the sketch. | Rewrites finished Classic code, its view model and many tests before MDAS works. |
| Add MDAS fields to `ClassicState` | Few new files. | Classic could show lives or a question by mistake. |

## Decision

Use the first option. Share `BoardSize`, `Direction`, `GridPoint`, `PlannedMove` and the two-turn queue rule. `MdasConfig` wraps `ClassicConfig` for the same board and three-cell start.

- MDAS statuses are `READY`, `RUNNING` and `GAME_OVER`. There is no "completed" status. The snake can overlap itself, so a full board is not an ending.
- The last wrong answer still moves the head onto the apple. That apple disappears, the other two stay and the question stays for the results screen.
- `lastAnswer` keeps the previous question and the number chosen, so the UI can show the right answer after the next question appears.
- Answer values are distinct, so the value identifies an apple. No separate option ID is needed.

## Why

It is the smallest change that keeps Classic safe. The renderer already takes `PlannedMove` and an ordered history, so both modes can feed it.

## Consequences

This replaces the single `GameState` sketch for the engine layer. M6 decides how the view model holds either state. Three points for that task:

- `GameBoard` uses the faster mesh only when `classicRunning` is set. MDAS would otherwise use the slower renderer, which ran at about 8 fps with 96 cells in [T-024](../worklog/T-024-2026-12-23.md).
- The final MDAS move is committed. The final Classic collision is not. Results timing must allow for both.
- The route history already has a test with repeated cells. Nobody has checked a self-crossing snake on screen.
