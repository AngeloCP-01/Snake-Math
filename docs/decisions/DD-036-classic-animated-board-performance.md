# DD-036 Measure Classic with two animated board loads

**Decided by:** Dev · **Date:** 2026-12-19 · **Status:** accepted

**Satisfies:** [P-022](../requirements/P-022-classic-frame-pacing.md) and [T-022](../requirements/T-022-classic-frame-pacing.md), separately agreed and approved by Dev on 2026-12-19.

## Question

How do we test Dev's 100× improvement goal while leaving room for animation beyond the snake and apple?

## Options considered

| Option | For | Against |
|---|---|---|
| Measure excess display time against today's default | Weighs stalls by duration and measures the busier scenes directly. | Requires complete presentation windows and repeatable baselines. |
| Compare maximum object counts or one operation's CPU cost | Can isolate capacity or one source of work. | Today's board has no extra objects. Faster drawing alone cannot prove responsive play. |
| Bound the mesh work for each translated copy | Tests recurring work in the current drawing architecture. | May leave buffer waits unchanged. |
| Retain geometry across moves or replace the rendering surface | Could reduce first-frame work or offer greater control. | Adds invalidation or lifecycle risks and would complicate attribution in the same comparison. |

## Decision

Dev agreed to both recommended options A in P-022. Use an isolated, profileable, non-debuggable release-like build. Compare today's reference renderer (A), existing mesh (B), mesh skipping only provably invisible artwork (C), C with 12 grass tufts including four swaying and two jumping crickets (D), and C with 24 tufts including eight swaying and four jumping crickets (E). These are visual stand-ins.

For each matched repeat and profile, sum the portion of each presentation gap beyond two refreshes plus 0.1 ms within the measured window. Divide by active minutes. The observed 100× target requires `100 × max(C, D, E) ≤ A` with at least one second of excess in each A run. Require the [absolute motion, steering and timing criteria](../requirements/P-022-classic-frame-pacing.md#7-how-we-will-know-it-works) on C, D and E as well.

## Why

Dev wants responsive play as the board gets busier. [T-020](../verification/T-020/findings.md) reduced shading work while absolute targets remained unmet. [T-021](../verification/T-021/findings.md) found mixed delays. Comparing B to C separates the new optimization from previous work. Comparing C to D and E measures the cost of animation.

## Consequences

After separate task approval, allow one qualification recording of at most 15 seconds per emulator and twenty timed attempts overall, ten per emulator, each capped at 240 seconds including cleanup. Use one ledger, count failures and allow no replacements. Preserve the previous attempt limits. A complete negative result can finish the experiment. Missing evidence stays partial. [ISS-013](../issues/ISS-013-renderer-dense-frame-cost.md) remains open. [DD-034](DD-034-classic-canvas-mesh.md) still governs the default. Physical testing stays paused. Production art, bonus scoring and renderer promotion require separate decisions.
