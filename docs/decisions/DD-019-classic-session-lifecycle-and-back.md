# DD-019 Classic session lifecycle and Back

**Decided by:** Dev, selecting Back behavior and agreeing P-009 · **Date:** 2026-11-29 · **Status:** accepted — six-cell initial-length clause superseded by [DD-021](DD-021-three-cell-classic-start.md) on 2026-11-30; other clauses remain accepted
**Satisfies:** [P-009](../requirements/P-009-playable-classic-gameplay.md), M4.1–M4.5; [T-009](../requirements/T-009-playable-classic-gameplay.md), separately approved by Dev on 2026-11-29. Separate Session B implementation and partial acceptance are recorded in the [worklog](../worklog/T-009-2026-11-29.md).

## Question

How should playable Classic handle Back, interruption and restarting without losing the active interval or creating extra loops?

## Options considered

| Option | For | Against |
|---|---|---|
| Back immediately abandons the round and returns to Modes | Reuses the placeholder exit behavior | Discards an active round without an explicit exit action |
| Back opens/retains Pause; results Back returns Home | Makes active-round exit explicit and retains a resumable board | Requires session-state Back handling |
| Foreground return automatically resumes, or resumes a fresh full interval | Simpler scheduling | Violates explicit resume or changes progress already shown before pause |
| Freeze active interval time and resume only on request | Preserves the stable plan, queue and visual phase | Requires one retained timing record and stale-work guards |

## Decision

Back from READY or RUNNING opens Pause. Back while paused leaves Pause visible; Home explicitly exits. Back from GAME OVER or BOARD COMPLETE returns Home. Pause and results are state-driven overlays within the same destination and game owner.

One destination-scoped ViewModel owns the trusted Classic snapshot, one coroutine-driven logical loop and immutable UI state. Start from six cells, 240 ms per cell and the existing engine input queue. The engine plans each move; later input cannot alter the in-flight plan. Rendering interpolates the same interval without deciding outcomes.

Keep pause as an owner-level gate around the current Classic snapshot, whose enum has no PAUSED value. Explicit pause or loss of resumed/interactive eligibility freezes the plan, pending turns and elapsed active interval. Returning foreground never resumes automatically. Explicit Resume continues the remaining interval, or restores READY if paused before first input. Paused/background time is excluded; a delayed scheduler wake commits at most one move and discards missed intervals.

Restart/Retry retains the round profile and Classic mode, replaces session identity/history, clears score/queue and waits in READY. Activity recreation retains the in-memory round, paused. Home invalidates pending work and removes the game entry; ViewModel clearance cancels jobs. A new process starts Home under [DD-011](DD-011-shell-process-restoration.md); no active round is saved.

Only playable Classic supersedes [DD-009](DD-009-m17-navigation-foundation.md)'s placeholder Back-to-Modes clause. MDAS keeps its existing placeholder/Difficulty return behavior under DD-013. [DD-017](DD-017-native-renderer-presentation-contract.md)'s history, first-heading, wrap, growth and lethal-plan presentation remain unchanged.

## Why

Dev explicitly agreed to the presented Back behavior (“yes agree”), then agreed to revised P-009 including its timing/ownership contract on 2026-11-29. The engineering rationale in the proposal is preserving progress, explicit control and a single authoritative loop; no further user rationale is invented. Exact internal interfaces belong to the separately reviewed task.

## Consequences

Tests must distinguish READY pause, mid-interval pause, foreground eligibility and explicit resume. Session/generation guards must reject stale ticks/actions after replacement or exit. Test recreation separately from saved-task process relaunch. Existing architecture diagrams remain conceptual; this decision and T-009 define the scoped implementation without approving MDAS runtime construction or storage.
