# DD-022 Targeted renderer investigation and delivery

**Decided by:** Dev · **Date:** 2026-11-30 · **Status:** accepted
**Satisfies:** [P-011](../requirements/P-011-targeted-renderer-performance.md), agreed on 2026-11-30; [T-011](../requirements/T-011-targeted-renderer-performance.md), separately approved by Dev on 2026-11-30 for `sol-high` inline execution in a new Session B.

## Question

What follows T-010's render-boundary finding, and where should this work stop?

## Options considered

| Option | For | Against |
|---|---|---|
| Targeted attribution plus at most one supported renderer correction | Can turn a concrete finding into a verified improvement in one bounded work unit | May finish without an optimization if attribution remains inconclusive |
| Attribution only | A specific candidate gets another review before implementation | Adds another work-unit cycle for even a small supported correction |
| Require physical/profileable corroboration first | More representative hardware evidence | Conflicts with Dev's direction to focus now and retest both phones later |

## Decision

Dev answered “yes” to the explicit revised P-011 agreement question on 2026-11-30. Use the existing **API34 phone emulator/debug workflow** as the sole primary measurement host/build. Investigate concrete geometry/path/submission/allocation work, allowing **at most two leading hypotheses and one supported focused renderer correction**. An evidenced finding or explicit inconclusive report may complete the bounded investigation; no unverified optimization ships.

Allow **120 active minutes total**, including source audit, collector/probe preparation, the independent three-cell change/test development, measurement and analysis. Permit **at most four named cases, three attempts each**: short frames, long frames, targeted long CPU capture and targeted long allocation capture. The allocation case may remain unused if unnecessary/unavailable. Failed prechecks and interrupted attempts count; no hidden retries or extra before/after cases. A persistent repair to existing measurement infrastructure consumes the same one-correction allowance. Diagnostic-only collection tools/probes stay debug/test-only and do not authorize extra runtime repairs.

Reserve matched baseline/post-change attempts and sufficient time before a correction. A case exhausting its allowance stops that case. Stop investigation globally at the effort cap, matrix completion/exhaustion or loss of a previously usable required host. Initial required-host unavailability leaves the investigation blocked/partial. Build/regression execution and Dev/setup waits have separate finite limits in T-011; final record writing is not permission for further investigation.

[DD-021](DD-021-three-cell-classic-start.md)'s requested behavior is independent of the optional correction and still needs verification. Report the two outcomes separately; an unverified required three-cell change makes the combined task partial.

Deliver the updated debug APK with source/build/hash identity and a short retest handoff. Dev reported occasional length-related lag on a **Vivo Y04, Android 15, 4GB RAM** and plans to retest afterward on that phone and a **Lenovo Y70**. Device details are user-reported; Lenovo Android/RAM, profiling access and controlled results are unknown. Physical retesting is deferred and does not block scoped delivery; no phone-performance improvement is claimed before evidence exists.

## Why

The accepted engineering recommendation narrows T-010's finding while bounding further cost. Dev specifically directed documenting current phone feedback, focusing on P-011 now and retesting the resulting APK later. No app-versus-device cause or additional user rationale is inferred.

## Consequences

T-011 pins case IDs, provenance, freshness/validity checks, capture/command deadlines, performance comparison criteria, functional/visual checks and APK handoff; Dev separately approved it on 2026-11-30. Implementation remains a new Session B. T-010's matrix/evidence remains closed and unchanged; its unused attempts do not transfer. Preserve DD-017 visuals and DD-019 lifecycle/timing except DD-021's accepted start change. ISS-013 remains open until missing performance evidence is met; focus ANRs, transport stalls, API23/tablet/physical/release and inherited acceptance gaps do not close by association. Broader changes, extra hosts/cases/time or new dependencies require review.
