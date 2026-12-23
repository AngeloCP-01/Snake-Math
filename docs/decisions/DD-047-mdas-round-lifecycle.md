# DD-047 MDAS uses the Classic pause, Back and results rules

**Decided by:** Claude under Dev's advance approval, not yet read by Dev · **Date:** 2026-12-23 · **Status:** accepted
**Satisfies:** [P-027](../requirements/P-027-mdas-gameplay.md) and [T-027](../requirements/T-027-mdas-gameplay.md)

## Question

The MDAS placeholder sends Back to Difficulty ([DD-013](DD-013-mdas-difficulty-back-path.md)). What should Back do in a real round, and when do results appear after the last wrong answer?

## Options considered

| Option | For | Against |
|---|---|---|
| A. Same rules as Classic ([DD-019](DD-019-classic-session-lifecycle-and-back.md)) | One behavior to learn. A stray Back never ends a round. | Changing level takes Home, PLAY, MDAS, then the level. |
| B. Back returns to Difficulty | Keeps the placeholder path. | One stray swipe from the screen edge ends the round. |

For results:

| Option | For | Against |
|---|---|---|
| A. Show them when the last move lands, with the missed question on the card | No extra timer. The player still learns the answer. | The last board is seen only behind the card. |
| B. Wait about a second first | The player sees the lost heart. | Needs a timer that also survives pause, background and restart. |

## Decision

A for both.

- Back from READY or RUNNING pauses. Back while paused does nothing. Back from results goes Home. HOME leaves the round and goes Home.
- Going to the background pauses. Only RESUME continues.
- RESTART and TRY AGAIN start a new round at the same level.
- The fifth wrong answer moves the head onto the apple and ends the round. Classic's fatal collision does not move the snake. Both use the owner's existing commit step, with no special case.
- The MDAS results card shows the missed question, its answer and the number the player picked.

## Why

The player is often a child holding a phone near its edges. Losing a round to a stray swipe is worse than a longer path to change level.

## Consequences

- Supersedes the MDAS Back clause of DD-013 and the remaining placeholder part of [DD-009](DD-009-m17-navigation-foundation.md). Back from Difficulty to Modes and the fresh Easy default ([DD-010](DD-010-mdas-entry-difficulty.md)) stay.
- The "not available yet" screen is deleted.
- A "Change level" button on results is an easy later addition.
