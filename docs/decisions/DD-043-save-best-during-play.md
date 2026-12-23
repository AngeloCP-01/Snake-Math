# DD-043 Save the best score during play

**Decided by:** Claude under Dev's advance approval, not yet read by Dev · **Date:** 2026-12-23 · **Status:** accepted
**Satisfies:** [P-026](../requirements/P-026-saved-best-scores.md) and [T-026](../requirements/T-026-saved-best-scores.md)

## Question

When is a best score saved?

## Options considered

| Option | For | Against |
|---|---|---|
| A. At each score increase that beats the stored best | Covers game over, completion, leaving, restart, crash and force-stop with one rule | A few small background writes during a record round |
| B. Only at game over or completion | Fewest writes | Loses the score when a player leaves or the app is killed |
| C. At game over, completion, pause and leaving | Few writes, covers most cases | Several places to maintain. A crash in play still loses the score. |

## Decision

A. After a tick that raises the score, the game owner calls `submit`. The call only updates memory. A background writer saves the highest value so far. If several scores arrive during one write, only the latest is written next. Scores that do not beat the stored best cause no write.

## Why

[Architecture section 2](../architecture.md) already recommended saving on each increase. It needs one call in one place. Score increases are at least one 240 ms move apart, and usually much more.

## Consequences

- Points from an abandoned round count.
- A kill within the short time a write takes can lose that last increase.
- If writes ever cause stutter on a slow phone, switch to C. Only the call site changes.
