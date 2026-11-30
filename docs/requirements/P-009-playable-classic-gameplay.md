# P-009 Playable Classic gameplay — proposal

**Proposed by:** Codex, following Dev's request to start the next proposal · **Date:** 2026-11-29 · **Status:** agreed on 2026-11-29 by Dev

**Agreed roadmap scope:** M4.1–M4.5 as one playable Classic slice; leave M4.6 best-score persistence for a subsequent proposal/task. Dev selected the recommended boundary on 2026-11-29 (“yes agree wih that” in response to the scope question), then selected D2's recommended Back behavior (“yes agree”), then agreed to the revised written P-009 including the screen adaptations and task-drafting request (“yes agree”). [DD-018](../decisions/DD-018-playable-classic-delivery-boundary.md) and [DD-019](../decisions/DD-019-classic-session-lifecycle-and-back.md) record the accepted choices. Dev subsequently **separately approved [T-009](T-009-playable-classic-gameplay.md)** on 2026-11-29 (“yes approve”), selecting `sol-high`, inline execution in a new Session B. Session B started on 2026-11-29; results and remaining acceptance belong in the T-009 worklog.

**Planning profile and tools:** Project-requested `sol-high`; exact main-session runtime model ID/profile mapping is unknown from the available session metadata. Local Superpowers 7.0.1 brainstorming, its builder-check prompt, and writing-plans are verified readable at `C:/Users/ThinkPad/.codex/plugins/cache/openai-curated-remote/superpowers/7.0.1/skills/`. Writing-plans was applied after proposal agreement to draft T-009. One known contributing user conversation so far, on 2026-11-29. No build or native checks have run in this planning session.

**Read-only builder check:** One review context was requested as `gpt-6.2-sol`/high; its executed identity is independently unverified. The review identified continuous-drag input semantics, confirmed against the browser source and clarified below. It found no further consequential user questions beyond the identified scope, Back and presentation review. This is a contributing context within the same user conversation, not an additional session.

## 1. Purpose, as I understand it

- **For whom:** Players trying the first native Classic round, and Dev reviewing how the tested rules and approved snake behave together on Android.
- **Problem:** The merged Classic engine and native board renderer exist independently. Home → Modes → Classic still ends at a non-playable destination; there is no production game owner, swipe input or round lifecycle.
- **Business value:** Deliver a reviewable native gameplay loop and round flow before adding storage or MDAS. This offline scope introduces no revenue mechanism.
- **Source of this understanding:** Dev's 2026-11-29 request; the M4 handoff in the [tracker](../task-tracker.md); [PRD Development Approach](../snake-math-prd.md#development-approach), [architecture §§5–9](../architecture.md), [Android handoff](../android-prototype-handoff.md), merged [T-007 engine](T-007-classic-game-engine.md) / [worklog](../worklog/T-007-2026-11-28.md) and [T-008 renderer](T-008-custom-snake-rendering.md) / [worklog](../worklog/T-008-2026-11-29.md).

## 2. Hypothesis

The next useful deliverable is a complete, bounded Classic round: enter READY, swipe to start, steer toward apples, see the current score, pause/resume, and retry or return Home after a loss or completed board. Including pause and results makes the production integration safe to leave and possible to review end to end. Storage can follow without changing movement or rendering.

Reuse `ClassicEngine`, its immutable snapshots and stable `PlannedMove`, and the existing `GameBoard`, `ClassicRenderAdapter` and ordered render history. A destination-scoped ViewModel owns the round and one logical coroutine loop. Screens forward actions and collect immutable UI state with lifecycle awareness; frame interpolation remains presentation work and never commits gameplay. Use the established single module, typed navigation and explicit construction. Do not introduce a dependency-injection framework, a second engine, or speculative MDAS runtime abstractions.

### Proposed round and timing contract

- Enter Classic with a fresh six-cell, right-facing READY round. The first valid swipe starts its first planned interval; a reversal rejected by the existing engine does not start it. READY has no moving loop.
- Retain the engine's two-turn queue and reversal rules. Swipes cannot change an interval already in flight. Use a density-aware native threshold calibrated against the browser baseline; its exact dp value and gesture detector are implementation choices to document and verify in the task.
- Preserve the [browser's input semantics](../assets/game/snake-grid-gameplay-prototype.html): a gesture begins on the board; each threshold crossing during that contact emits its dominant-axis direction and rebases the gesture origin. One continuous drag can therefore queue successive turns without lifting. Equal-axis displacement chooses the vertical direction as in the reference. Release/cancellation clears the contact; overlays consume input instead of steering the frozen board. The browser's 16 CSS-pixel threshold is a calibration reference, not a literal Android pixel value.
- Start from 240 ms per logical cell with no speed selector. Serialize commands and commits; commit one fixed engine plan per interval. Delayed work advances once and starts the next interval from the current monotonic time, without missed-tick bursts.
- Retain ordered visual history and DD-017's first-heading, wrap, growth and lethal-plan treatment. Each committed safe move advances history once; retry/restart creates fresh history and a fresh session identity. Frame progress comes from the same active interval timing as the logical loop, without recomposing the entire HUD each frame.
- Explicit pause or loss of the destination's resumed/interactive lifecycle freezes the plan, queued turns and active interval fraction. Pause is idempotent; foreground return alone never resumes. Explicit Resume continues the remaining active interval, or returns a previously READY round to READY.
- Keep pause state in the session owner around the existing engine snapshot. `ClassicStatus` currently has no PAUSED value; this proposal does not require altering tested movement rules or manufacturing modified engine snapshots. While paused, the owner rejects movement commands and tick commits.
- Retry/restart retains Classic and the round's board profile, resets score/queue/history and returns to READY. Home removes the game entry and disposes its jobs; stale callbacks and tick generations cannot affect a replacement round. Activity recreation retains the in-memory round in a paused state; a fresh process follows the existing Home policy, without saved rounds.

These integration choices were accepted through P-009 agreement; they do not approve the architecture's remaining MDAS or persistence proposals.

### Approaches considered

| Approach | What it delivers / trade-off |
|---|---|
| A — M4.1 integration foundation only | A smaller state/renderer connection, but player input, pause and terminal flow remain separate deliverables; useful mainly as internal scaffolding |
| B — M4.1–M4.5 playable Classic, storage later | One end-to-end round with lifecycle and retry checks; larger than A, but excludes repository/storage/Home score wiring |
| C — M4.1–M4.6 including DataStore | Completes the milestone together; adds asynchronous storage, load/error states, atomic best updates and Home/Modes wiring to the loop/lifecycle review |

**Selected approach:** B, recommended by Codex and selected by Dev on 2026-11-29. The stated engineering rationale is Codex's; no additional user rationale is inferred.

## 3. Proposed first version (MVP)

| In | Why |
|---|---|
| Replace only the Classic placeholder with playable gameplay | Reuses the current entry flow without prematurely implementing MDAS |
| ViewModel-owned immutable UI state, one logical loop and frame interpolation | Connects tested rules and renderer with explicit ownership |
| Swipe-only steering and first-swipe start | Established product controls; no directional buttons |
| Current score, one apple, ready hint and pause control | Minimum usable Classic HUD |
| Pause overlay with Resume, Restart and Home | Supports explicit interruption and exit without abandoning an active clock |
| Results over the frozen board with final score, Retry and Home | Handles both self-collision and full-board completion honestly |
| Phone 12 × 16 portrait and tablet 20 × 16 landscape | Preserve the fixed product profiles, square cells and existing orientation policy |
| Deterministic scheduling/state tests and native gesture/lifecycle/layout evidence | Engine-only and debug-viewer evidence cannot establish production integration |

| Out (later) | Why it can wait |
|---|---|
| M4.6 Preferences DataStore and live best-score wiring | An independent storage boundary; retains its own approval and verification |
| MDAS engine/gameplay and numeric difficulty bounds | M5/M6; keep its current selected-difficulty placeholder and navigation behavior |
| Settings persistence/audio, loading motion, themes and new artwork | Outside the playable Classic slice |
| Renderer redesign or a broad performance rewrite | Preserve the accepted visuals; diagnose production measurements under ISS-013 before proposing wider work |
| Closing inherited M1/M3 acceptance or minor engine/render API issues by assumption | Only new evidence or an explicitly approved fix/exception can change their status |

**Agreed best-score presentation for the storage gap:** Preserve Home/Modes' existing unavailable bests. Gameplay/results show a labeled unavailable best (using the existing unavailable-value treatment), alongside the authoritative current/final score. Do not show zero as a loaded best or invent a session-best feature. M4.6 remains unchecked until persistence and its consumers are implemented and verified.

**Screen references and review status:** Reuse the forest theme, bundled fonts, 16dp gutters, 48dp minimum actions and responsive insets/font scaling from the [design system](../design-system/README.md) and [tokens](../design-system/tokens.json). The primary gameplay layout reference is [phone Classic](../design-system/previews/phone-classic.png), supplemented by [tablet Classic](../design-system/previews/tablet-classic.png), [pause](../design-system/previews/phone-pause.png) and [results](../design-system/previews/phone-results.png). Dev's P-009 agreement accepts only the scoped Classic adaptations below, not the gallery wholesale. The historical wall-warning copy is superseded by wrapping, and sample scores do not authorize fabricated live bests. Native appearance still needs implementation review. The approved moving-snake specification and [DD-017](../decisions/DD-017-native-renderer-presentation-contract.md) continue to govern rendering.

### Agreed scoped screen adaptations

- **Classic gameplay:** Keep the compact logo, current-score/Best panel, pause action, Classic Apple label and framed board. On phones, stack the HUD/instructions above the board; on tablets, use an information rail beside the board. Replace the historical wall warning with “Wrap around the edges. Avoid your own body.” Keep the READY hint “SWIPE TO MOVE”. The actual native renderer supplies the snake/apple; the reference screenshot is not a runtime background.
- **Unavailable best:** Display `BEST —` in the gameplay panel and `BEST SCORE —` in results, with an accessibility description identifying the value as unavailable. The current score starts at zero; the best remains unavailable until M4.6. Preserve existing Home/Modes presentation.
- **Pause:** Reuse the rounded dark-green card and lime Resume action over the frozen Classic board under a scrim, with Restart and Home below. The historical pause image shows MDAS beneath the card; the Classic version has no question or hearts. Pause remains visible on Back, and returning foreground never dismisses it or resumes play.
- **Results:** Reuse the score card over the frozen Classic board, labeled CLASSIC APPLE, with the actual final score, unavailable best, TRY AGAIN and HOME. Self-collision shows GAME OVER; filling the board shows BOARD COMPLETE. The historical results image's MDAS label, hearts and illustrative best are not part of the Classic adaptation.
- **Fit and access:** Preserve forest/cream/lime/gold styling, safe insets, square cells and at least 48dp actions. Adapt decorative text and spacing to available bounds/font scale before shrinking the board or clipping controls. Native verification and Dev's later appearance review remain required even if these layout directions are agreed.

**Review evidence:** The four linked PNGs were inspected in Session A on 2026-11-29. Installed `ui-ux-pro-max` and `mobile-android-design` guidance was consulted for touch targets, adaptive layout and state ownership, retaining the project's custom theme. The UI search script could not run because neither the Python shim nor `py -3` had a configured interpreter; no database match is claimed. These written adaptations follow the repository's existing design references and constraints.

## 4. Configurable, not fixed

| Setting | Who sets it | Default I propose | Why it should not be fixed |
|---|---|---|---|
| Round board profile | Existing stable device classification at round creation | Phone 12 × 16; tablet 20 × 16 | Select per device; retain throughout the round, including resize/retry |
| Logical interval | Central session configuration, injectable for tests | 240 ms | Keep timing testable and tunable; no player speed control in this scope |
| Clock, tick waiting and randomness | Constructor/test seams | Monotonic production time and ordinary random apple selection | Verify interruption, stale work and delayed ticks deterministically |
| Swipe threshold | Central native input configuration | Calibrate in dp during implementation | Browser pixels are not Android density-independent units |
| HUD/overlay layout | Current available bounds and font scale | Stacked phone; rail/board tablet | Fit the fixed logical profile without clipping controls or changing cells |

No new user settings, language selection or themes are proposed.

## 5. Decisions I have made

| Decision | Reason | Easy to reverse? |
|---|---|---|
| Preserve T-007 movement, queued turns, wrapping, self-collision, vacating-tail exception and DD-015 spawning | Accepted product/engine behavior; integration must not reinterpret it | Requires explicit scope/decision review to change |
| Reuse T-008's native renderer and DD-017 presentation contract | Appearance accepted; avoids replacing reviewed geometry/art | Engineering wiring may vary; visuals are preserved |
| Dev selected playable M4.1–M4.5 with persistence deferred on 2026-11-29 | Agent recommendation concentrates review on one coherent round/lifecycle boundary; no additional user rationale recorded | Yes, through explicit scope revision |
| Pause as an owner-level gate around trusted engine state; accepted through P-009 | Fits the current engine API and preserves its invariants | Yes; exact interface remains a task-level choice |
| Pause/results as state within the game destination; accepted through P-009 | Keeps one session and frozen board instead of creating extra game owners | Yes, within the agreed ownership boundary |
| Dev selected D2 A on 2026-11-29: Back opens/retains Pause and returns Home from results | Explicit agreement to the presented behavior; no additional user rationale recorded | Yes, through explicit decision revision |
| Keep this conversation in Session A | Proposal agreement and task approval are distinct gates before a new Session B | Only Dev can explicitly change the session workflow |

## 6. Decisions that need business judgement (keep this short)

### D1. What is the first M4 delivery boundary?

| Option | What it costs / means |
|---|---|
| A — Integration foundation only | Smallest change, but no complete playable round |
| B — Playable Classic, M4.1–M4.5 | Includes swipes, score, pause and results; bests remain visibly unavailable until M4.6 |
| C — All M4 including persistent bests | Adds storage/repository and Home/Modes score wiring to this work unit |

**My recommendation:** B, because the tested engine and renderer are ready for one playable round while persistence adds a separate set of failure and lifecycle cases. **Dev's choice:** B, selected on 2026-11-29 (“yes agree wih that” in response to the scope question).

### D2. How should system Back behave inside playable Classic?

| Option | What it costs / means |
|---|---|
| A — Back opens pause from READY/RUNNING; remains on pause when already paused; returns Home from results | Matches the proposed architecture; makes exiting an active round explicit through Home |
| B — Back abandons the round and returns to Modes | Closer to the existing non-playable placeholder, but discards the active round immediately |

**My recommendation:** A. The current placeholder contract in DD-009 does not itself approve active-game Back behavior. **Dev's choice:** A, selected on 2026-11-29 (“yes agree” to the explicit Back-behavior question), recorded in DD-019 after complete proposal agreement. The MDAS placeholder contract remains intact.

D1, D2 and the scoped presentation are agreed. Dev agreed to the complete revised written proposal on 2026-11-29, then separately approved T-009 and `sol-high` inline execution (“yes approve”). DD-018/DD-019 record the choices. Session B implemented T-009 on 2026-11-29–30; its [worklog](../worklog/T-009-2026-11-29.md) records partial acceptance and the later publication review. This proposal does not authorize M4.6 or the P-010 follow-up.

## 7. How we will know it works

1. Home → Modes → Classic opens one READY round; accepted first input starts movement only after the first 240 ms interval. Unsupported/reverse input, queued turns, apples, +10 growth, four-edge wrapping, self-collision and full-board completion preserve T-007 behavior.
2. Deterministic owner tests cover pause before first input, pause mid-interval, explicit resume, delayed wake-up without catch-up, repeated lifecycle events, rapid restart/retry and stale ticks. At most one logical loop exists, disposal cancels it, and paused time never advances cells or interpolation.
3. Native gesture tests cover threshold rejection, all four accepted directions, successive turns within one continuous board drag, origin rebasing, release/cancellation and blocked overlay input; native lifecycle tests cover background/foreground, Activity recreation and explicit resume. Fresh-process entry still reaches Home rather than restoring a round.
4. Score changes only at authoritative commits. Growth, turn/wrap history, first-heading facing and collision freeze remain synchronized with the existing renderer. Retry resets history without animating across the board; results preserve the final valid board.
5. Phone/tablet layouts retain the correct fixed profile and square cells, readable current/final/unavailable-best labels, safe insets and usable controls at supported sizes and increased font scale. Record actual orientation evidence independently of fitting a synthetic grid. Native appearance requires Dev's review of the scoped screens.
6. Run the task's eventual build/JVM/lint and relevant connected tests. Proposed baseline: `.\gradlew.bat :app:assembleDebug :app:testDebugUnitTest :app:lintDebug`, plus `:app:connectedDebugAndroidTest` on available Studio-visible devices. Exact cases/commands belong in the separately reviewed task; no present success claim is made.
7. Measure actual production 240 ms gameplay frame behavior on available phone/tablet hosts, recording build/device, route length and measurement limits. Keep ISS-013 open until its own acceptance is met; available emulator timing cannot establish physical/release smoothness. Any usability blocker found here must be diagnosed and addressed within approved scope or returned for a focused scope decision.

## 8. Risks and what I do not know yet

- **Implementation verification:** P-009 and T-009 are separately approved; Session B must verify the selected execution profile/local skills and satisfy the task's checks before claiming implementation or native acceptance.
- **Production rendering cost:** [ISS-013](../issues/ISS-013-renderer-dense-frame-cost.md) records measured emulator/debug cost, including dense repeated-route fixtures. A production loop does not resolve it; measure representative Classic lengths and retain the accepted visuals.
- **Device coverage:** [ISS-011](../issues/ISS-011-renderer-native-acceptance-coverage.md) retains missing API 34 tablet/API 23 evidence. Prior API 36 tablet results are supplemental. Launch/restart emulators through Studio; if UI control is unavailable, Dev launches them and the agent uses ADB. Studio visibility must be confirmed separately.
- **Inherited findings:** [ISS-010](../issues/ISS-010-classic-state-construction-contract.md) is avoided by using engine-produced snapshots. [ISS-012](../issues/ISS-012-single-cell-render-interpolation.md) concerns unsupported one-cell synthetic animation, not the six-cell Classic start. [ISS-014](../issues/ISS-014-renderer-black-capture-after-interruption.md) remains an unreproduced capture symptom; diagnose a recurrence without automatic retry masking. Inherited M1 acceptance remains partial.
- **Lifecycle ownership:** Lifecycle-aware UI collection alone is not a game-pause command. Context7 checked official [Compose/ViewModel ownership](https://developer.android.com/develop/ui/compose/migrate/other-considerations) and [Lifecycle paired effects](https://developer.android.com/jetpack/androidx/releases/lifecycle) on 2026-11-29. These support destination ownership and lifecycle signals; explicit resume, retained interval time and stale-loop guards are game-specific proposals here. Preserve the repository's pinned versions unless an approved capability needs a verified compatible addition.
- **Planning versus execution:** T-009 defines files/interfaces, test seams and dependency verification. This Session A created planning/decision/tracker records only; no dependency installation, product code or native verification is claimed.
