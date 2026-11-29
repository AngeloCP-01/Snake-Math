# DD-016 Debug-only animated renderer inspection

**Decided by:** Dev · **Date:** 2026-11-28 · **Status:** accepted
**Satisfies:** [P-008 D1](../requirements/P-008-custom-snake-rendering.md#d1-how-should-dev-inspect-native-rendering-before-playable-integration), M3 rendering review approach

## Question

Should M3 include a debug-only animated inspection viewer so native snake motion can be reviewed before M4 playable integration?

## Options considered

| Option | For | Against |
|---|---|---|
| Renderer with previews and instrumented scenes only | Smaller inspection-host scope | Continuous motion is less convenient to inspect manually |
| Also include a debug-only animated viewer | Makes turns, growth, wrapping and head/tail joins repeatable on Android before gameplay integration | Adds a small developer inspection surface and fixtures |

## Decision

Include the debug-only animated inspection viewer alongside the reusable M3 renderer. Keep playable controls, production pause/results and persistence in their later milestones.

Dev selected this approach with “yes agree” after Codex recommended it on 2026-11-28. This decision originally recorded that selection only. On 2026-11-29 Dev agreed to the complete written P-008, including its controls, boundary and acceptance; [DD-017](DD-017-native-renderer-presentation-contract.md) records the presentation contract. Dev subsequently separately approved [T-008](../requirements/T-008-custom-snake-rendering.md) and `sol-high` inline execution (“yes” to the explicit task/execution question) on 2026-11-29. Implementation belongs in a new Session B and has not started.

## Why

Codex recommended the viewer because it allows native turns, growth, wrapping and joins to be inspected before M4 integration. Dev agreed to that recommendation; no additional rationale is inferred.

## Consequences

P-008 and approved T-008 include a bounded debug inspection host using the same renderer as future gameplay. The agreed proposal defines deterministic scenes, animation controls, native verification and release exclusion. Shipping Home/navigation and the non-playable game destinations remain unchanged within M3. Both approval gates are satisfied; implementation remains a new Session B.
