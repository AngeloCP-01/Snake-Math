# DD-020 Bound Classic diagnosis and its completion outcome

**Decided by:** Dev · **Date:** 2026-11-30 · **Status:** accepted
**Satisfies:** [P-010](../requirements/P-010-classic-performance-and-anr-diagnosis.md); [T-010](../requirements/T-010-classic-performance-and-anr-diagnosis.md), separately approved by Dev on 2026-11-30 for `sol-high` inline execution in a new Session B.

## Question

What may the next Classic performance/ANR investigation change, which hosts are required, and when may it finish without identifying a fix?

## Options considered

| Option | For | Against |
|---|---|---|
| Diagnosis first; at most one evidenced correction; a bounded inconclusive result allowed | Separates frame cost, focus ANRs and device/ADB stalls before changing behavior | May finish with existing product acceptance still partial |
| Optimize the renderer immediately or investigate until all symptoms disappear | Pursues the desired responsive experience directly | Does not establish causality or bound cost; may require unavailable hardware or a broader rewrite |
| Require an initially usable API34 phone; use API36 tablet only when available in Studio | Starts with available access and isolates workloads | Cannot establish physical/release smoothness or missing tablet compatibility |
| Require physical/profileable-release evidence now | Stronger player-performance evidence | Availability and build procedure have not been supplied |

## Decision

Dev agreed to revised P-010 and its three recommendations by answering “yes” to the explicit proposal-agreement question on 2026-11-30. That agreement approved the proposal. Dev subsequently answered “agree” to the separate T-010 task/execution question, approving the task for `sol-high` inline execution in a new Session B; implementation has not started here.

- Diagnose first. Permit **at most one persistent causally supported correction total**, including any measurement/screenshot-harness repair. Diagnostic-only trace probes remain debug/test-only collection and do not authorize speculative optimization.
- Require a usable **API34 phone at initial preflight**. An initially missing/unusable phone leaves the task blocked/partial; an offline audit alone cannot complete it. The **API36 tablet is optional**, only when Dev makes it available through Studio. Use one workload/host at a time. Emulator launch/restart stays in Studio.
- Allow **120 minutes active diagnosis/optional-fix work**, including collection and analysis; record required build/regression execution waiting and Dev/device-setup waiting separately, with finite timeouts pinned in T-010. The execution budget starts in the later Session B.
- Allow **at most eight named cases, three attempts per case and two leading causal hypotheses**. Four phone cases are required: short/half-board playback, ordinary play/Pause/Resume/Home, and instrumentation entry/exit. Four matching tablet cases are optional. Failed prechecks and interrupted attempts consume their case allowance; reaching three stops that case, not the whole matrix.
- Any fix needs a preserved comparable baseline/reproducer, meaningful regression or matched performance check, and **at least one reserved remaining post-fix attempt plus sufficient active time**. One matched before/after comparison must fit the same matrix/caps. If no slot remains, report the finding without changing production code. A changed but unverified candidate is not shipped.
- Stop globally at the active cap, when the approved matrix is complete/exhausted, or when a previously usable required host cannot support reliable collection within its capped attempts. A documented inconclusive/no-finding report can complete the bounded investigation. Broader work, additional cases or extra investigation require review.

Frame cost ([ISS-013](../issues/ISS-013-renderer-dense-frame-cost.md)), focus ANRs ([ISS-015](../issues/ISS-015-classic-tablet-focus-anr.md)) and device/ADB stalls ([ISS-016](../issues/ISS-016-publication-phone-shell-stall.md)) remain separate until causal evidence connects them. A restart followed by passing tests is not a diagnosis or fix.

## Why

The accepted recommendation bounds uncertain work and preserves evidence before a correction. T-009's passing regressions and accepted appearance do not establish responsive play or explain the focus/device failures. This is the proposal's engineering rationale accepted by Dev; no further personal rationale is inferred.

## Consequences

T-010 must specify case IDs, source/APK provenance, timeouts, attempt/effort accounting and checkable report outputs before separate task approval. Missing optional hosts and unavailable trace channels remain explicit gaps. Historical frame samples predate publication timing/input corrections and cannot serve as a matched optimization baseline.

Completing this investigation does not automatically close T-009 partial acceptance, the three issues, API23 coverage or inherited M1/M3 gaps. Preserve DD-015 spawning, DD-017 presentation, DD-019 lifecycle, six-cell starts and 240ms intervals. Physical/release smoothness needs its own evidence; no universal FPS target or zero-ANR guarantee is created.
