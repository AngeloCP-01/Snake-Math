# DD-024 Shared fixture shape for the Vivo comparison

**Decided by:** Dev · **Date:** 2026-12-05 · **Status:** accepted

**Satisfies:** [P-013](../requirements/P-013-vivo-single-copy-controls.md) and [T-013](../requirements/T-013-vivo-single-copy-comparison.md)

## Question

How should the follow-up obtain single-copy interior targets while keeping the turn and wrap cases comparable?

## Options considered

| Option | For | Against |
| --- | --- | --- |
| Capture all four with the same rear shape | Matches starting geometry, device conditions and collection session across the matrix. | Requires two fresh edge captures. |
| Capture revised interior cases and reuse the T-012 edge traces | Uses two fewer captures. | Leaves the interior and edge cases with different tail geometry and collection sessions. |

## Decision

Dev approved the shared shape and a fresh capture of all four cases on 2026-12-05. All cases start with nine vertical cells at x=6 and two rear cells at x=5 and x=4 on the ninth cell’s row. Edge starts are four rows above the interior starts. The 11-cell length, 12×16 board, 240 ms cadence, apple location, two lead-ins, target destinations and edge crossing control carry forward from DD-023.

## Why

In T-012, the retained tail visit and padded art bounds requested two translations in both interior cases. The proposed rear shape moves that visit one row inward. Applying the same shape to all four cases keeps tail geometry from varying with the wrap condition. [ISS-020](../issues/ISS-020-vivo-interior-fixture-copy-count.md)

## Consequences

The companion fixture changes, while the production owner, engine and renderer supply the same drawing path. Actual traced copy counts determine eligibility. The new evidence preserves the earlier T-012 matrix and conclusions. [DD-023](DD-023-vivo-wrap-comparison.md) remains the record of the original comparison. Dev separately approved T-013 on 2026-12-05.
