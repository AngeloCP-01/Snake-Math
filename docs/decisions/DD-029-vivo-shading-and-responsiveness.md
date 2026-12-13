# DD-029 Keep moving shading on copies that would skip both groups

**Decided by:** Dev · **Date:** 2026-12-12 · **Status:** accepted

**Satisfies:** [P-017](../requirements/P-017-vivo-shading-and-responsiveness.md) for [ISS-023](../issues/ISS-023-vivo-visible-shading-pixel-parity.md) and [ISS-013](../issues/ISS-013-renderer-dense-frame-cost.md)

## Question

Which correction should we test for exact appearance and smooth Classic play on the Vivo Y04?

## Options considered

| Option | For | Against |
|---|---|---|
| A. Keep the combined moving ends when both shading groups would be skipped | Reproduces the successful T-016 intervention at the target. Projects about 17% fewer paths than reference on the selected 61 samples. | Other poses could still differ. Timing is unknown. |
| B. Always keep moving ends | Simpler rule for the ends. | Projects only about 4% fewer paths and loses the saving in the earlier four-copy DOWN control. |

## Decision

Dev agreed to P-017 Option A on 2026-12-12, including the acceptance criteria and up to 45 active Vivo minutes. Reserve 12 minutes within that allowance for real play and at least three for restoration. Only the debug candidate changes. Map a computed mask of 0 to 2 before any fixture override and preserve 1, 2 and 3. No device or pose exceptions.

Qualify on Studio-visible API 34 before Vivo work. Require exact pixels and reduced submissions on both devices before timing. Use one qualified pair for reference → candidate → candidate → reference and real play in both modes of rendering. Keep [DD-017](DD-017-native-renderer-presentation-contract.md), [DD-026](DD-026-two-axis-dense-vivo-replay.md) and the [DD-027](DD-027-vivo-visible-shading.md) performance criteria. This is a new experiment following [DD-028](DD-028-vivo-shading-parity.md).

## Why

Dev wants smooth motion and responsive swipes on a lower-end phone. [T-016](../verification/T-016/findings.md) recovered the reference four times by restoring the moving group on one copy. Option A tests that result with a general rule while retaining more opportunities to skip work. The estimates count submitted paths. No speedup has been measured.

## Consequences

Stop before timing if visual qualification or path savings fail. Judge pacing, long gaps, upload evidence and real turns separately. Incomplete evidence or a player-visible freeze precludes a smooth-play conclusion. Restore and verify both installed packages within the cap. Preserve all attempts. Ordinary launches and release stay on reference. Dev separately approved [T-017](../requirements/T-017-vivo-shading-and-responsiveness.md) on 2026-12-13 for inline `sol-high` implementation in a new Session B.
