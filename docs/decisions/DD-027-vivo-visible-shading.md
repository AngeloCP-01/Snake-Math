# DD-027 Evaluate off-board shading skips on Vivo

**Decided by:** Dev · **Date:** 2026-12-12 · **Status:** accepted

**Satisfies:** [P-015](../requirements/P-015-vivo-visible-shading.md) for [ISS-013](../issues/ISS-013-renderer-dense-frame-cost.md)

## Question

Which change should follow the silhouette clip diagnostic while keeping Classic’s approved shading through turns and both wrap axes?

## Options considered

| Option | For | Against |
|---|---|---|
| A. Skip wholly off-board shading groups | Preserves visible geometry and supports exact pixel comparison | The middle may cover most copies and the renderer may already discard some work |
| B. Simplify visible shading | Could reduce work on every copy | Needs additional checks for colors, seams and joins |
| C. End after diagnosis | Costs less device time | Defers a visually faithful candidate |

## Decision

Dev agreed to P-015 option A, the [measurement and acceptance criteria](../requirements/P-015-vivo-visible-shading.md#7-how-we-will-know-it-works) and a 60-minute active Vivo limit including setup and retries. Protect 12 minutes for ordinary play when a player is available. First compare the existing clip diagnostic with its own references. Evaluate one debug candidate on a separate matched build. Retain both clips, the full artwork and all logical rules. Skip the moving group only when both ends are outside.

## Why

The [T-014 comparison](../verification/T-014/findings.md#32-cell-shading-comparison-on-vivo) linked shading submissions to poor pacing and upload-associated freezes. Flat shading changed the artwork and left a separate swap stall. The proposal recommended A because the existing groups can be tested without redrawing visible portions. Dev accepted the recommendation without giving a separate rationale.

## Consequences

Require exact visual parity and a measured submission reduction before running the candidate on Vivo. Each candidate replay must reach p95 ≤ 50 ms and p99 ≤ 83.4 ms, with fewer gaps over 100 ms per minute than both controls and zero gaps over 500 ms. Judge upload recurrence, swap waits and real swipe response separately. Missing coverage limits conclusions. Keep [DD-017](DD-017-native-renderer-presentation-contract.md) and [DD-026](DD-026-two-axis-dense-vivo-replay.md) intact. Dev separately approved [T-015](../requirements/T-015-vivo-visible-shading.md) on 2026-12-12 for inline `sol-high` execution in a new Session B. Production changes remain outside this decision.
