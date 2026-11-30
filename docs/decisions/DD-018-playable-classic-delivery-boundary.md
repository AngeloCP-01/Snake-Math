# DD-018 Playable Classic delivery boundary

**Decided by:** Dev, agreeing P-009 · **Date:** 2026-11-29 · **Status:** accepted
**Satisfies:** [P-009](../requirements/P-009-playable-classic-gameplay.md), M4.1–M4.5; [T-009](../requirements/T-009-playable-classic-gameplay.md), separately approved by Dev on 2026-11-29. Separate Session B implementation and partial acceptance are recorded in the [worklog](../worklog/T-009-2026-11-29.md).

## Question

What should the first Classic UI delivery include now that the engine and native renderer are merged?

## Options considered

| Option | For | Against |
|---|---|---|
| A — M4.1 integration foundation only | Small implementation surface | Leaves input, interruption and terminal flow as separate incomplete deliveries |
| B — M4.1–M4.5 playable Classic | One reviewable round with steering, score, pause and results | Best scores remain unavailable until a later task |
| C — All M4, including M4.6 persistence | Completes the milestone in one work unit | Adds storage, asynchronous load/error states and Home/Modes wiring to loop/lifecycle integration |

## Decision

Use B. Replace only the Classic non-playable destination with a READY round, swipe controls, current score, pause/resume/restart and results/retry/Home. Reuse T-007's rules and T-008's accepted renderer. M4.6 DataStore and live best-score wiring remain a later work unit.

Use the existing forest phone/tablet layout direction with P-009's scoped adaptations: correct the wall warning to wrapping instructions; show BEST — / BEST SCORE — with unavailable semantics; overlay Pause and Classic results on the frozen Classic board; label a filled board BOARD COMPLETE. Reuse approved runtime artwork and the native board rather than screenshot backgrounds. This agreement does not approve unrelated gallery screens or claim native appearance acceptance.

This supersedes [DD-009](DD-009-m17-navigation-foundation.md)'s non-playable content/no-board/no-loop boundary **for Classic when T-009 is approved and implemented**. Its historical M1.7 purpose and MDAS placeholder remain intact. Active-game Back and session timing are governed by [DD-019](DD-019-classic-session-lifecycle-and-back.md).

## Why

Codex recommended an end-to-end playable slice while keeping persistence's separate failures out of this review. Dev selected the scope (“yes agree wih that”), then agreed to the revised P-009 including the listed screen adaptations (“yes agree”), on 2026-11-29. No additional personal rationale or approval of unpresented alternatives is inferred.

## Consequences

T-009 must verify production integration rather than reuse engine/debug-viewer evidence as gameplay proof. Home/Modes bests stay unavailable; M4.6 remains unchecked. Retain M1/M3 device and frame-cost issues. Dev separately approved T-009 on 2026-11-29, selecting `sol-high` inline in a new Session B; Session B started on 2026-11-29; results and remaining acceptance belong in the T-009 worklog. Commit, publication and release are not authorized by this decision or task approval.
