# DD-015 Classic apple spawning without relocation

**Decided by:** Dev · **Date:** 2026-11-28 · **Status:** accepted
**Satisfies:** [P-007 D2](../requirements/P-007-classic-game-engine.md#d2-should-classic-relocate-the-snake-to-make-an-apple-reachable), M2.4 apple spawning; supersedes the Classic reachable-only spawn and fairness-pose fallback in the previous handoff/architecture guidance. No earlier numbered decision approved that fallback.

## Question

Should Classic change the snake's position when its body separates the head from free cells that could hold the next apple?

## Options considered

| Option | For | Against |
|---|---|---|
| Require a reachable free cell and relocate while preserving earned length | Makes a reachable apple available under the current static board layout | Unexpected movement can startle the player; requires recovery-pose logic |
| Require a reachable free cell and restore the original six-cell pose | Matches the historical browser fallback | Unexpected movement and loss of earned length |
| Spawn on any unoccupied cell and keep the snake in place | Preserves continuous play and leaves navigation to the player | A chosen apple need not have a currently clear path from the head |

## Decision

Use any unoccupied board cell as a candidate for Classic's next apple. Select randomly from the candidates; do not filter them by reachability from the head. The apple stays at its selected cell until collected or the round ends.

Spawning leaves the snake's position, ordered body, length, heading and queued turns unchanged. In a collection transition, the normal one-cell growth and +10 score still apply before spawning the replacement apple. There is no automatic relocation, shortening, heading reset or rescue when the head is trapped. The player must navigate carefully; ordinary self-collision rules still decide a loss.

If the snake covers the whole board, complete the round successfully before spawning. A lack of a currently clear path is neither completion nor a separate loss condition.

This decision applies to Classic. MDAS retains its existing body-traversable placement policy.

## Why

Dev explicitly rejected relocation: “relocating the snake position might startle the user.” Dev also specified that the player must navigate to the apple regardless of where it spawns. Reachable-only selection and both relocation options are therefore rejected. No additional user rationale is inferred.

## Consequences

Enumerate free cells and select with controlled randomness; no reachability search or recovery-pose algorithm is required for Classic spawning. Test a free cell separated from the head by the body, spawn preserving the committed pose/heading/queue, exactly one free cell, full-board completion and ordinary collision after becoming trapped.

The PRD, native handoff, architecture, design guidance and shared agent rule are reconciled with this decision. The unchanged browser study remains historical evidence. Dev subsequently advanced P-007 to task drafting on 2026-11-28 (“draft the task”), then separately approved [T-007](../requirements/T-007-classic-game-engine.md) by requesting its implementation in a new Session B. T-007 is complete; its [worklog](../worklog/T-007-2026-11-28.md) and [verification](../verification/T-007/README.md) record the result. Accepting this decision alone did not supply that separate task approval.
