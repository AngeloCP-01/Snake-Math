# DD-023 Controlled Vivo edge-wrap comparison

**Decided by:** Dev · **Date:** 2026-12-02 · **Status:** accepted
**Satisfies:** [P-012](../requirements/P-012-vivo-edge-wrap-diagnostics.md), agreed on 2026-12-02. Dev separately approved [T-012](../requirements/T-012-vivo-edge-wrap-diagnostics.md) on 2026-12-02 for `sol-high` inline execution in a new Session B.

## Question

How should we test whether turning near an active wrap triggers the repeated rendering waits observed during Classic play on the Vivo?

## Options considered

| Option | For | Against |
| --- | --- | --- |
| Debug marker APK and four controlled Vivo cases through the companion test APK | Matches length and cadence and labels actual move and draw state | Needs workstation access and a small instrumented route |
| Debug marker APK with ordinary play only | Fast physical feedback from a single install | Apple collection, direction and length vary between observations |
| Fixture launched inside the app APK | One install for both workflows | Adds a debug entry point and its associated release checks |

## Decision

Dev chose the Vivo Y04 as the primary host and answered “yes” to the P-012 proposal question on 2026-12-02. Deliver a debug APK with on-demand markers for ordinary play and a companion test APK for the four controlled 11-cell cases at the existing 240ms cadence. Classify interior straight movement, an interior turn, a straight wrap and a turn while the snake spans an edge from game and renderer state. Collect short traces using the existing Studio workflow. The comparison includes up to two captures per case, one optional ordinary-play capture and 90 active minutes. Dev separately approved T-012's timeout and outcome checks on the same date.

## Why

Both physical captures show a render wait at the worst stalls. Dev observed smoother straight wraps and freezes while turning near an active wrap. Frame and input events alone cannot associate a stall with an applied turn, seam crossing or draw-copy count. The controlled cases make that comparison possible at a length associated with the reported lag.

## Consequences

Keep trace plumbing debug-only and test the release boundary. Retain the production owner, Classic rules and approved renderer presentation. A completed investigation may report insufficient evidence. A performance correction needs its own review after the comparison. Keep the original traces and closed T-010/T-011 matrices as historical evidence. The approved scope is specific to Vivo diagnosis and leaves broader performance acceptance open.
