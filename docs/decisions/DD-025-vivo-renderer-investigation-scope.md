# DD-025 Bound the Vivo Classic renderer investigation

**Decided by:** Dev, by agreeing to the written P-014 · **Date:** 2026-12-05 · **Status:** accepted
**Satisfies:** [P-014](../requirements/P-014-vivo-renderer-upload-investigation.md) and the scope of [T-014](../requirements/T-014-vivo-renderer-upload-investigation.md)

## Question

What should the next Vivo investigation measure, and how should it use the remaining device time if the upload stall cannot be matched across variants?

## Options considered

| Option | For | Against |
| --- | --- | --- |
| Report inconclusive stall attribution and protect a separate static-board comparison | Delivers routine recording evidence even with a quiet or unmatched freeze baseline. | Leaves less time for rare-stall sampling. |
| Spend the remaining session on baseline exposure | Gives the intermittent stall more opportunities to recur. | Defers the static-board comparison to a later session. |

## Decision

Start with longer reference play on the Vivo Y04, with an exact 11-cell replay and ordinary play around score 80 when a player is available. Investigate the shading ribbons and silhouette clip through debug comparisons that change one draw operation at a time. Compare the head bitmap draw only if the upload signature persists through the body probes. Compare the retained static board separately with the full renderer.

Use up to 120 active device minutes, including setup and retries, and protect 25 minutes for the static-board comparison. If the baseline yields no matchable recurrence, record stall attribution as inconclusive and proceed to the static-board comparison. Preserve the approved appearance, 240 ms cadence, swipe behavior, pending T-011 through T-013 work and all three original Vivo traces. Keep any production promotion subject to later review.

## Why

Dev agreed to the proposal, its budget and its fallback on 2026-12-05. The proposal recommends this option because the short T-013 windows leave the ordinary-play stall unresolved, while static command recording can be evaluated independently on routine frames. The proposals for sequencing and evidence are recorded in P-014. [T-013 findings](../verification/T-013/findings.md), [renderer research](../research/android-classic-rendering-performance.md)

## Consequences

The task records exposure, trace qualification and independent conclusions for upload stalls and routine recording cost. A sparse baseline is a documented outcome and leaves ISS-013 open. Dev separately approved T-014 on 2026-12-05 for inline `sol-high` execution in a new Session B, where implementation and captures will take place.
