# P-007 Classic game engine — proposal

**Proposed by:** Codex, following Dev's request to start the next proposal · **Date:** 2026-11-28 · **Status:** agreed on 2026-11-28 by Dev, advancing the revised scope/spawning direction to task review (“draft the task”).

**Roadmap scope:** Dev agreed on 2026-11-28 to the recommended M2.1–M2.8 Classic Game Engine scope and selected spawning on any unoccupied cell with no snake relocation, recorded in [DD-015](../decisions/DD-015-classic-spawning-without-relocation.md). After requesting task drafting, Dev separately approved [T-007](T-007-classic-game-engine.md) on 2026-11-28 by requesting its implementation in a new Session B. T-007 is complete; see its [worklog](../worklog/T-007-2026-11-28.md) and [verification](../verification/T-007/README.md). Proposal agreement and task approval remain distinct recorded gates.

**Planning profile and tools:** Project-requested `sol-high`; exact main-session runtime model ID/profile mapping unknown. Local Superpowers 7.0.1 brainstorming and writing-plans instructions are readable at `C:/Users/ThinkPad/.codex/plugins/cache/openai-curated-remote/superpowers/7.0.1/skills/`. Writing-plans applies after proposal agreement. One known contributing user conversation so far, on 2026-11-28; no implementation or native verification in this session.

**Read-only review:** One builder-check context was requested as `gpt-6.2-sol`/high; its executed identity is independently unverified. It found no further consequential product questions beyond D1/D2. Incorporated its clarifications on first input and deferred pause commands. The subsequent user decision in DD-015 removes the reviewed fallback entirely; its recovery-pose advice no longer applies. This context is part of the same user conversation, not a second session.

## 1. Purpose, as I understand it

- **For whom:** Players of Classic Apple, and developers building its native board and controls in later milestones.
- **Problem:** Home, Modes and Difficulty now lead to honest non-playable destinations. There is no native grid engine to calculate movement, apples, growth, collisions or scores independently of the screen.
- **Business value:** Establish tested gameplay rules before adding drawing and Android lifecycle integration, reducing the risk that visual work conceals incorrect outcomes. This is an offline game; no revenue mechanism is proposed.
- **Source of this understanding:** Dev's 2026-11-28 request; [tracker](../task-tracker.md), [PRD](../snake-math-prd.md), [architecture](../architecture.md), [handoff](../android-prototype-handoff.md), [DD-009 entry boundary](../decisions/DD-009-m17-navigation-foundation.md) and [T-006 worklog](../worklog/T-006-2026-11-28.md).

## 2. Hypothesis

A complete, deterministic Classic rules engine is the next useful milestone slice. Keep it in the existing application module under `core/model/` and `core/game/`, with mirrored JVM tests. It takes immutable state, explicit commands and controlled randomness and returns a coherent next state. It has no Android, Compose, resource, persistence, coroutine or wall-clock dependencies. Existing mode/difficulty entry models remain separate from active round state.

Each logical tick moves one cell on a fixed board. Plan the next move before its interval and commit it at the boundary, so later rendering can interpolate toward a stable destination. A later swipe can queue a future turn but cannot change the move already in progress. This adopts the relevant proposed architecture contract without implementing its future ViewModel, loop or renderer. Exact names and signatures belong in the separately reviewed task.

### Approaches considered

| Approach | Trade-off |
|---|---|
| A — Complete Classic rules engine with JVM tests, M2.1–M2.8 | Verifies movement together with its collision, growth and placement consequences; a bounded but complex implementation |
| B — Grid, movement and queued turns first | Smaller first task; requires another rules review before apple/growth/collision behavior is coherent |
| C — Engine plus playable Classic screen | Produces visible gameplay sooner, but combines M2–M4 and introduces renderer, gestures, lifecycle and persistence work |

**Selected scope:** Dev agreed to recommendation A on 2026-11-28 (“lets proceed with that recommendation, i agree with it”). A follows the existing milestone order and provides a useful tested boundary for M3. Dev subsequently rejected automatic relocation and chose any unoccupied cell for apple spawning (DD-015), then requested “draft the task” after those revisions were presented. T-007's exact API, task poses and test breakdown were subsequently separately approved and implemented in Session B.

## 3. Proposed first version (MVP)

| In | Why |
|---|---|
| Immutable grid coordinates, cardinal directions, fixed board configuration and Classic round snapshots | Separate cell rules from pixel geometry and Android device classification |
| Phone 12 × 16 and tablet 20 × 16 configurations, passed explicitly at round creation | Preserve the agreed board policy without adding a device adapter |
| READY state; first valid direction command starts a round; one-cell planned/committed moves | Preserve swipe-to-start and prepare a stable rendering boundary |
| At most two queued valid turns; reversal validation against the last queued/current planned direction | Preserve responsive cell-boundary input without rewriting active movement |
| Wrapping across every border, applied before collection and collision checks | Implement the confirmed native rules rather than historical browser wall collisions |
| One apple randomly selected from all unoccupied cells, +10 and one-cell growth on collection | Deliver Classic spawning and scoring without guaranteeing a currently clear route |
| Self-collision, non-growing vacating-tail exception, full-board completion and terminal no-op behavior | Cover the edge cases that determine a valid round |
| Spawning preserves the snake's committed pose, heading and turn queue, including when free cells are separated from the head by its body | Preserve continuous movement and leave navigation to the player, per DD-015 |
| Deterministic JVM tests throughout M2 rather than a final testing-only pass | Establish each rule and its interactions before rendering |

| Out (later) | Why it can wait |
|---|---|
| Canvas board, snake artwork, route smoothing and visual interpolation | M3 owns rendering and native fidelity |
| Playable destination, gesture detector, ViewModel/coroutine loop, platform lifecycle and pause/results UI | M4 owns Classic integration; game-entry placeholders remain as they are |
| Pure pause/resume/restart commands and paused interval bookkeeping | Review with M4's pause/retry behavior; M2 exposes fresh-round creation and explicit movement boundaries only |
| Best-score persistence or settings changes | M4 persistence has its own repository and DataStore boundary |
| MDAS engine, math generation or numerical difficulty bounds | M5–M6; do not invent future mode states or generator abstractions now |
| Closing inherited device/Studio/TalkBack acceptance, dependency upgrades or Gradle module changes | Separate concerns; their existing evidence and open issues remain valid |

## 4. Configurable, not fixed

| Setting | Who sets it | Default I propose | Why it should not be fixed |
|---|---|---|---|
| Board profile | Future platform adapter; explicit fixtures now | 12 × 16 phone / 20 × 16 tablet | Both approved profiles must use the same rules; a round retains its profile |
| Starting pose | Central domain configuration | Six contiguous horizontal cells, facing right; adapt the handoff pose to each board | Avoid scattering coordinates across engine and tests; exact tablet pose is an engineering recommendation for the task |
| Random selection | Engine caller | Injected random source; deterministic tests | Tests must control apple choices without relying on global randomness |
| Tick timing | Future loop owner | Handoff's 240ms baseline | The engine processes explicit boundaries and never sleeps or owns a timer |
| Score per apple and turn capacity | Product rules, centralized | +10; at most two turns | Preserve the accepted values; these are not new player settings |

## 5. Decisions I have made

Inherited decisions retain their original approval. The engineering recommendations here are agent proposals, not additional user decisions.

| Decision | Reason | Easy to reverse? |
|---|---|---|
| Retain the existing single module and pure Kotlin domain packages | Accepted [DD-005 package contract](../decisions/DD-005-package-structure.md) and enforced architecture boundaries | Module split is deferred |
| Preserve border wrapping, self-hit-only loss, +10/growth and full-board success | Current native PRD supersedes historical wall collision behavior | Requires product review to change |
| Spawn on any unoccupied cell while keeping the snake in place | Dev rejected startling relocation and left navigation to the player; [DD-015](../decisions/DD-015-classic-spawning-without-relocation.md) | Requires product review to change |
| Use one authoritative immutable transition and a stable planned move | Prevent rules duplication and late-input changes to an interval already being drawn | API details are specified in approved T-007 |
| Keep the current Home/Modes/Difficulty/navigation behavior and non-playable destinations | This proposal advances engine rules, not their screen integration | Playable integration needs its own approval |
| Defer runtime scheduling and Android lifecycle ownership | Pure rules can be tested without a device or clock | Add them in M4 |

## 6. Decisions that need business judgement (keep this short)

### D1. How much should the next work unit cover?

**Agreed by Dev on 2026-11-28:** A, the complete M2 Classic engine, followed by M3 rendering and M4 playable integration. This leaves visible gameplay unavailable until those later milestones; an engine test passing will not be reported as a playable Android game.

### D2. Should Classic relocate the snake to make an apple reachable?

**Decided by Dev on 2026-11-28:** No relocation. Spawn the next apple randomly on any unoccupied cell, regardless of whether the current body blocks a path to it. Keep its position until collection or round end. The player must navigate carefully; spawning never moves or shortens the snake, resets its heading or clears queued turns. Normal movement, growth and scoring continue unchanged.

The earlier agent recommendation to relocate while preserving length and the historical browser's six-cell reset are rejected. [DD-015](../decisions/DD-015-classic-spawning-without-relocation.md) records the alternatives and Dev's reason: unexpected relocation could startle the player. An entirely filled board still completes the round successfully; a blocked path alone creates no new terminal condition.

## 7. How we will know it works

- JVM tests verify both 12 × 16 and 20 × 16 boards, initial READY state, score zero and one valid apple. Invalid commands do not mutate a snapshot or start a round.
- With the initial rightward pose, a first right/up/down command starts the first plan; left is rejected. Cells and score change only on commit. Late turns cannot change that plan. While RUNNING, repeated same-direction input, reversals and new input beyond a full two-turn queue are ignored. No more than two useful turns wait and at most one is consumed per boundary.
- All four borders wrap correctly, including corner-adjacent turns. Wrapped destinations use the same apple, body and vacating-tail rules as interior destinations.
- Eating gives exactly +10, grows by exactly one cell and produces one new valid apple unless the board is full. Ordinary movement preserves length and score. A collision ends the round without committing an invalid overlapping body; later commands cannot restart or advance a terminal round.
- Spawning considers every currently unoccupied cell, including cells separated from the head by its body; it neither guarantees nor tests a clear path. Controlled randomness selects among candidates without unbounded retry loops. Spawning preserves the post-movement/growth snapshot's body, length, heading, score and turn queue. Tests distinguish a blocked path from full-board completion, cover the last free cell and verify ordinary self-collision without automatic rescue.
- Transitions preserve their input snapshots, legal cell bounds, ordered contiguous Classic body and unoccupied apple invariant. Small synthetic fixtures exercise near-full and full boards without changing the production board profiles.
- The later task defines RED→GREEN evidence and runs the standard assembly, JVM and lint checks. New domain sources are inspected for forbidden dependencies. No emulator/native acceptance claim follows from these JVM results.

## 8. Risks and what I do not know yet

- **Proposal agreed; task separately approved and completed.** D1/D2 are settled in this proposal/DD-015. Dev's subsequent 2026-11-28 request to implement T-007 supplied separate task approval in a new Session B; its worklog records the verified engine result and remaining acceptance boundaries.
- **Architecture APIs remain proposals.** Adopt only the Classic transition/planning subset needed here; do not treat this proposal as approval of shared MDAS state, pause timing, event infrastructure or future repository wiring. Task review must make collection, replacement spawning and terminal transition ordering precise.
- **Browser behavior is historical.** Copying its wall checks, MDAS reset logic or six-cell fallback would contradict native rules. DD-015 removes Classic reachability filtering and relocation.
- **Broader foundation acceptance remains partial.** [ISS-006](../issues/ISS-006-t005-native-acceptance-gaps.md) and the [T-006 worklog](../worklog/T-006-2026-11-28.md) retain API/device/rotation/Studio and manual TalkBack gaps. [ISS-009](../issues/ISS-009-native-capture-interruption.md) retains its unknown capture symptom. Pure engine work cannot close these checks.
- **Profile accounting:** Planning requests `sol-high`; exact main runtime identity is unknown. The engine task is expected to be complex because direction queues, collision ordering, move planning and dense spawning interact, so `sol-high` is the proposed execution profile for later task review.
- **Current baseline:** Clean `main` at `e05b4b6` when this session began. Local merge `bacb4dbabba7155e1dd4fcc1b4e3a5f14b0a7cf7` records PR #5's merge on 2026-11-28; no live GitHub state was queried. The subsequent toolchain commit is retained and has not been rebuilt in this planning session.

Proposal agreement and task approval remain separate. [T-007](T-007-classic-game-engine.md) received its own approval and was completed in a new Session B. Its [worklog](../worklog/T-007-2026-11-28.md) and [verification](../verification/T-007/README.md) carry implementation evidence; the planning profile/review notes above retain their Session A history.
