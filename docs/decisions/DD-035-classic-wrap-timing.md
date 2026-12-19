# DD-035 Trace Classic move deadlines through displayed motion

**Decided by:** Dev · **Date:** 2026-12-19 · **Status:** accepted

**Satisfies:** [P-021](../requirements/P-021-classic-wrap-timing.md) and [T-021](../requirements/T-021-classic-wrap-timing.md), separately approved by Dev on 2026-12-19

## Question

Which evidence should guide the next investigation of the timing shortfall after the Classic mesh experiment?

## Options considered

| Option | For | Against |
|---|---|---|
| Mesh only, two-axis wrap | Four copies on both profiles and the largest observed phone mesh tick p95. | One prior tablet repeat had incomplete coverage. |
| Mesh only, horizontal wrap | Same four attempts with simpler crossings. | Smaller observed phone delays and a similar tablet coverage risk. |
| Repeat with both renderers | Could identify a delay common to both. | Doubles the scheduled runs. |

## Decision

Dev selected mesh only, twice per emulator, then agreed to P-021 as written. Use four fresh attempts total on the Studio-visible Pixel 6 Pro API 34 and Pixel Tablet API 36. Reuse the two-axis 32-cell replay with one warm-up and two measured laps. Retain failures. Follow each deadline through publication, the handoff of the first frame showing progress on the new plan, and its presentation.

Apply the [per-repeat evidence rule](../requirements/P-021-classic-wrap-timing.md#7-how-we-will-know-it-works). A stage must exceed half the total wait on a strict majority of at least ten slow transitions in each repeat, allowing for uncertainty. Recommend a common stage only when both profiles agree.

## Why

Both profiles missed timing targets despite fewer shading submissions. Matching stages within each transition gives Dev a way to decide where to investigate next. The [T-020 findings](../verification/T-020/findings.md#proposed-follow-up) motivated this approach.

## Consequences

Complete coverage can support a mixed or quiet result. Missing evidence keeps the diagnosis partial. Record combined time when submission cannot be isolated. Preserve the 240 ms cadence and [DD-034](DD-034-classic-canvas-mesh.md) renderer policy. Physical-phone testing remains paused. A targeted fix requires separate review. [ISS-013](../issues/ISS-013-renderer-dense-frame-cost.md) stays open.
