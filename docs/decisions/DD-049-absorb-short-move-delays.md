# DD-049 Absorb short move delays, never rush after a long one

**Decided by:** Claude under Dev's advance approval, not yet read by Dev · **Date:** 2026-12-23 · **Status:** accepted and in the game since 2026-12-24
**Satisfies:** [P-028](../requirements/P-028-move-timing.md) and [T-028](../requirements/T-028-move-timing.md)

## Question

A move is due 240 ms after the last one, but always lands a little late. When should the next one be due?

## Options considered

| Option | For | Against |
|---|---|---|
| A. 240 ms after the late move landed (today) | Simple. Never rushes. | Every delay is added. The snake runs slow. |
| B. Always 240 ms after the last move was due | Exact average pace | After a stall, several moves follow at once. AGENTS rule 7 forbids it. |
| C. Like B for a delay up to 60 ms, like A for a longer one | Right pace in normal play. No rush after a stall. | Phones that are always later than 60 ms still run slow. |
| D. Like C, but play the shorter move as a faster animation from its start | No step on screen | The snake changes speed from move to move. Grass and pause timing assume every move is 240 ms. |

## Decision

C. The limit is a quarter of the move time, 60 ms. A delay counts from the moment the move was due until it is committed, so it includes the game's own work.

This gives firm limits:

- Two moves are never less than 180 ms apart.
- Any number of moves in a row, `k`, takes at least `240 × k − 60` ms. There can never be two quick moves in a row.
- After a delay over 60 ms the next move takes a full 240 ms.

## Why

- **Turning.** The time to swipe before the next move averages 240 ms, as designed. It is never under 180 ms.
- **On screen.** The head's position follows real time. If the phone was busy, the next picture shows the head where it should be, at most a quarter cell along. If a picture was drawn while the move was late, the head waits at the cell and then steps on by the same small amount.
- **60 ms.** The T-024 runs lose about 6 to 38 ms per move on average, so 60 leaves room. A higher limit would make short turns harder and steps easier to see.

## Consequences

- Narrows the T-009 fix, which restarted the interval after every commit. Its tests still pass, because they use delays of 760 ms and more. [DD-019](DD-019-classic-session-lifecycle-and-back.md)'s rule stays: a late wake-up commits one move and never catches up.
- The active time used by crickets must restart from the same moment as the interval. Otherwise the clock drifts.
- `interval.startedAtMillis` is now when the move was due, not when it was committed. The T-021 and T-022 reports read it as the commit time. Do not reuse them to time newer builds.
- MDAS shares the loop and gets the same change.
- **Measured (2026-12-24):** T-028's first check failed, because the estimate was 92 to 97% and it asked for 96. Claude went on. The pace rose from 85 to 94%. About one move in six is still over 60 ms late, so the 95% target is missed ([evidence](../verification/T-028/README.md)).
- If phones often exceed 60 ms, make the work cheaper. Do not raise the limit.
