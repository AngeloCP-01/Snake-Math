# DD-031 Compare matched Classic wraps before testing a fix

**Decided by:** Dev · **Date:** 2026-12-13 · **Status:** accepted

**Satisfies:** [P-018](../requirements/P-018-classic-wrap-responsiveness.md) and [T-018](../requirements/T-018-classic-wrap-responsiveness.md), separately approved by Dev on 2026-12-13

## Question

How should we distinguish a slowdown while the body spans a border from the general cost of drawing a long snake, and when should we test a change?

## Options considered

| Option | For | Against |
|---|---|---|
| Four matched placements, then one conditional fix | Controls length, directions and turns. Can test a measured cause in the same work unit. | Needs a second visit if the evidence supports a fix. |
| Four placements and diagnosis only | Shorter investigation | Delays testing a supported fix. |
| Start with ordinary games | Closest to player experience | Different routes and lengths make comparisons weaker. |

## Decision

Dev selected the first option and agreed to P-018 as written on 2026-12-13. Use the Samsung SM-A366U first. Run the same 32-cell, 96-move course inside the board, across each axis separately and across both. Compare the full crossing through tail exit. Only a repeatable slowdown tied to specific avoidable rendering work under [P-018 §7](../requirements/P-018-classic-wrap-responsiveness.md#7-how-we-will-know-it-works) permits one opt-in debug fix. Keep the [presentation contract](DD-017-native-renderer-presentation-contract.md).

Use new active limits of 20 minutes for diagnosis and 40 minutes for the conditional comparison. Reserve at least three minutes per visit for restoration and 12 minutes in visit two for real play. No time carries between visits or from [DD-030](DD-030-samsung-device-test.md). Temporary 60 Hz and 30-minute timeout settings are allowed if needed. Verify restoration of both starting packages and any changed settings on every exit. Keep serials private and raw traces local.

## Why

Dev reported pronounced pauses on wraps at score 310. In the separate [Samsung captures](../verification/T-017/samsung-findings.md), 29 of 33 long gaps coincided with a body crossing, yet clear long-snake play covered less than two seconds. That evidence supports a matched test. It leaves the cause open.

## Consequences

Qualify each new build on Studio-visible API 34 first. Preserve past attempts, apply the new boundary rule prospectively and keep the reference renderer as default. A supported negative result can complete the diagnosis. Missing evidence stays partial. [ISS-013](../issues/ISS-013-renderer-dense-frame-cost.md) and [ISS-023](../issues/ISS-023-vivo-visible-shading-pixel-parity.md) remain open. Vivo confirmation and production enablement require separate review. Dev approved inline TDD and one independent read-only review in a new Session B.
