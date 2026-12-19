# P-022 Keep Classic smooth with animated board objects — proposal

**Proposed by:** Codex for Dev · **Date:** 2026-12-19 · **Status:** agreed on 2026-12-19 by Dev

Dev answered “yes” to P-022 with both test loads, the timing targets and the new trace allowance. [DD-036](../decisions/DD-036-classic-animated-board-performance.md) records the decision. Task approval is separate.

## 1. Purpose, as I understand it

- **For whom:** Classic players need consistent movement and timely steering, including when a long snake crosses both edges.
- **Problem:** All 576 eligible T-021 moves exceeded two refreshes from plan to first visible progress. The game also committed late on 539 of those moves. Phone repeat 1 lost packets and stays excluded. [Move evidence](../verification/T-021/receipts/moves.csv) · [ISS-025](../issues/ISS-025-classic-phone-trace-packet-loss.md)
- **Business value:** Leave enough time in each frame for more than the snake and apple. A faster empty board is only useful if steering and movement stay smooth as the scene gets busier.
- **Source of this understanding:** On 2026-12-19 Dev kept performance ahead of M4.6, selected Astra High and asked for 100× better performance than today. Dev described future grass, jumping crickets worth bonus points and other objects, and chose both test loads below.

## 2. Hypothesis

Some delayed ticks may share a cause with slow drawing. The game loop publishes on the main thread, which can be waiting for the renderer when a move is due. Reducing recurring drawing work could give that thread more time to commit the next move. The tablet may be limited elsewhere in the display pipeline. [Game loop](../../app/src/main/java/com/acp/snakemath/feature/game/GameViewModel.kt) · [Android renderer synchronization](https://android.googlesource.com/platform/frameworks/base/+/refs/heads/main/libs/hwui/renderthread/DrawFrameTask.cpp)

### What the saved traces show

These are exploratory calculations on the three eligible [T-021 runs](../verification/T-021/receipts/summary.json). Each row covers 192 transitions using the experimental debug mesh. The [current default](../../app/src/main/java/com/acp/snakemath/core/ui/drawing/ClassicRendererOptions.kt) still draws the reference snake. No new captures were taken.

For each display gap, count only the time beyond two refreshes plus 0.1 ms. A 100 ms gap at 60 Hz contributes about 66.6 ms. Sum the excess per minute of active play. This weights a long freeze more heavily than a small miss. Using the original T-021 presentation windows, the phone lost **11.96 seconds per minute** by this measure. The tablet lost **4.51 and 4.98 seconds per minute**. The [earlier default comparisons](../verification/T-020/findings.md) had incomplete two-axis coverage. A fresh default baseline is needed before calculating a gain.

| Run | Display gaps over two refreshes | Gaps per active minute | Late time overlapping main-thread `postAndWait` | Of that overlap, time in render flush / swap | Median geometry preparation, first / later frames |
|---|---:|---:|---:|---:|---:|
| Phone 2 | 946 / 1,422 | 1,026.3 | 71.9% | 63.5% / 23.3% | 5.16 / 0.57 ms |
| Tablet 1 | 480 / 1,949 | 549.3 | 72.2% | 9.8% / 78.6% | 5.53 / 0.90 ms |
| Tablet 2 | 509 / 1,900 | 582.7 | 73.6% | 9.4% / 78.5% | 5.31 / 0.87 ms |

**Reproduction method.** Divide the count above two refreshes plus 0.1 ms by the measured window in minutes. For each CSV row, take the positive interval from the latest possible deadline to the earliest possible publication. Intersect the union of those intervals with the same process's main-thread `postAndWait` spans. Intersect that overlap separately with `flush commands` and `eglSwapBuffersWithDamageKHR` spans on threads carrying `DrawFrames` events. Merge spans before summing durations. For preparation, match each presented board pose at heads 127–318 to the enclosing `SM.board.draw` and its `SM.board.prepare` child. Split the first positive app tokens in the CSV from the other presented frames. Use the original trace files and [pinned processor](T-021-classic-wrap-timing.md#reproduce-offline).

These percentages measure concurrent activity. They cannot establish causation or replace [DD-035's whole-move decision](../decisions/DD-035-classic-wrap-timing.md). On the tablet, `dequeueBuffer` alone overlapped about 62–63% of those waits and can nest inside swap. Adding those percentages would double-count time.

### What to test first

The [board](../../app/src/main/java/com/acp/snakemath/core/ui/drawing/GameBoard.kt) already reads animation progress during drawing. The [mesh](../../app/src/debug/java/com/acp/snakemath/core/ui/drawing/ClassicMeshDrawing.kt) limits visible triangle ranges, yet each translated copy still records the full outline, silhouette clip and spot loop. I propose bounding the work submitted for each copy. Skip only art proved wholly outside the playable clip. Preserve every intersecting component, antialiasing margin, shadow, spot, tongue and head. Measure the commands actually avoided and whether the display benefits. Android may already discard some of this work. [Compose draw-phase guidance](https://developer.android.com/develop/ui/compose/performance/bestpractices) · [Android drawing costs](https://developer.android.com/topic/performance/issues/render)

The 96-cell route and apple leave 95 free cells on the phone and 223 on the tablet. Even after excluding all eight neighbors of the route and apple across wrapped borders, 44 phone cells and 172 tablet cells remain. Both can hold the heavier 28-object load with one object per cell.

For the extra objects, prepare the images once, retain the static grass with the field where possible, and update only the moving sprites from one shared visual clock. Keep all of them in board coordinates so snake wrapping never multiplies their count. Use tight image bounds to limit transparent pixels and keep artwork preparation out of frame callbacks. Verify drawing cost and actual presentation independently. [Android on overdraw](https://developer.android.com/topic/performance/rendering/overdraw) · [Drawing performance](https://developer.android.com/develop/ui/views/layout/custom-views/optimizing-view)

Reusing stable geometry across moves could also help the first frame, but even eliminating 5 ms would leave much of the observed first-motion delay. Keep that experiment separate.

## 3. Proposed first version (MVP)

| In | Why |
|---|---|
| One local, profileable, non-debuggable test build based on release | Test today's default, the existing mesh and the optimized mesh under identical compiler settings, tracing and assets. Share only the needed debug renderer and replay hooks with this isolated variant and verify release isolation. [Android benchmarking guidance](https://developer.android.com/topic/performance/benchmarking/macrobenchmark-overview) · [Profileable builds](https://developer.android.com/studio/profile) |
| One candidate that skips provably invisible translated artwork | Test whether the same picture can be drawn with fewer commands. Use focused counting and image tests before timing. |
| Two fixed loads with static, swaying and jumping objects | Measure what the extra animations cost by running the same optimized snake alone and under both loads. Use test-only sprites with visible detail, transparency and shadows. Keep every object visible throughout the replay. |
| A fresh comparison using the existing [32-cell two-axis course](../../app/src/androidTest/java/com/acp/snakemath/feature/classic/ClassicRendererReplayCourse.kt), native resolution and measured refresh | Compare the same route and inputs on both Studio-visible emulators. Keep T-021 as historical context. |
| Ordinary play and visual checks on both profiles | Verify three-cell starts, swipes, queued turns, growth, pause, resume and retry. Review normal-speed motion and matched stills across seams. |

| Out (later) | Why it can wait |
|---|---|
| Shipping decorations, cricket behavior, bonus scoring, collision or spawning rules, new runtime art | Test stand-ins carry no game state. Production decisions would change the existing [decoration rules](../design-system/README.md) or gameplay and need their own review. |
| Physical phones, release promotion or changes to the reference default | Physical testing is paused. Emulator results depend on host load. [DD-034](../decisions/DD-034-classic-canvas-mesh.md) · [Android emulator caveat](https://developer.android.com/codelabs/android-macrobenchmark-inspect) |
| A second optimization, dedicated GPU surface, new framework or game-loop rewrite | Multiple simultaneous changes would obscure which one helped. |
| Lower resolution, simpler art, slower ticks, dropped turns, extra input buffering or intentional frame skipping | These defeat the player-facing goal. |

## 4. Configurable, not fixed

| Setting | Who sets it | Default I propose | Why it should not be fixed |
|---|---|---|---|
| Scene | Test runner | A = today's default, B = existing mesh, C = optimized mesh, D and E = C with the loads below | A→C measures the total gain on the same scene. B→C isolates the new optimization. C→D and C→E measure the extra cost. A→D and A→E answer whether busier scenes beat today's game. |
| D, lighter load | Dev selected both loads | 12 grass tufts (8 still, 4 swaying) and 2 jumping crickets | Six moving objects. Fix the seed, paths, sizes, speed and phases across repeats. Keep all motion inside free cells clear of the entire route and apple. |
| E, heavier load | Dev selected both loads | 24 grass tufts (16 still, 8 swaying) and 4 jumping crickets | Twelve moving objects. Preserve D's original objects and add the same mix again in other free cells at the same scale. |
| Profile and order | Test runner | Pixel 6 Pro API 34, then Pixel Tablet API 36. A/B/C/D/E then E/D/C/B/A on each. | Reduce order bias and keep conclusions profile-specific. |
| Qualification allowance | Dev at proposal review | One short trace per profile, at most 15 seconds of recording each, before the timed series | Prove marker access, frame linkage and receipt retrieval on the isolated build. Exclude these traces from performance comparisons. |
| Timed comparison allowance | Dev at proposal review | Twenty timed attempts, 240 seconds each including cleanup. One 96-move warm-up lap and two measured laps per attempt. | Twenty-two new trace attempts including qualification. Share one ledger across sessions, count failures and allow no replacements. T-021's four attempts are spent. |

## 5. Decisions I have made

| Decision | Reason | Easy to reverse? |
|---|---|---|
| Dev kept Classic performance first and selected Astra High | Dev's 2026-12-19 direction. | Dev can revise priorities and profile. |
| Dev chose both test loads on 2026-12-19 | Check whether doubling the scene load affects play. | Test quantities only. Final object counts and gameplay remain open. |
| Keep the 240 ms loop, no catch-up, two-turn queue, board profiles, original art and explicit resume | Existing [architecture](../architecture.md#8-commands-ticks-and-concurrency) and [presentation contract](../decisions/DD-017-native-renderer-presentation-contract.md). | Requires separate review. |
| I propose today's default as the starting point and the existing mesh as a second control | Dev wants the gain over today's game. The mesh comparison shows how much of the gain comes from earlier work. | Yes, before approval. |

## 6. Decisions that need business judgement (keep this short)

### D1. What should 100× mean?

| Option | What it costs / means |
|---|---|
| A. Cut excess display time per minute by 99% versus today's default, both with and without the extra objects | Weighs freezes by duration. Require smooth motion, on-time turns and visible animation as well. |
| B. Support 100 times as many animated extras at the same smoothness | Today's board has zero extras and already misses the timing targets in local tests. There is no positive starting capacity for this ratio. |
| C. Reduce CPU time for one drawing operation by 99% | Easier to isolate, but the player can still experience late motion. |

**I recommend A** as a stretch goal. For example, if today's default spends 20 seconds per minute beyond the threshold, the optimized board must stay at or below 0.20 seconds per minute in all three scenes. The 100× figure applies only to that measure. At 60 Hz there are about 16.7 ms in each refresh. Dividing the phone's 123.73 ms first-motion p95 by 100 gives 1.24 ms, below one refresh. A 100× end-to-end latency promise would be misleading.

### D2. Which approach should go first?

| Approach | Trade-off |
|---|---|
| A. Bound per-copy drawing and compare on a release-like build | Directly tests recurring work. The display may still wait for buffers, especially on tablet. |
| B. Carry stable geometry across commits | Targets first-frame preparation. Requires careful invalidation on growth, corners, wrap and restart. |
| C. Move to a dedicated rendering surface | More control over presentation, with new lifecycle, synchronization, input and art-parity responsibilities. |

**I recommend A** with a stop before timed captures if the candidate fails to reduce submitted work or alters the visuals. The experiment can disprove the hypothesis. Neither a 100× improvement nor a production switch is assumed.

## 7. How we will know it works

1. Verify all five scenes run on the same isolated build. Confirm default and release isolation, identical 240 ms scheduling, intended profile, effective renderer, native resolution, refresh, graphics backend and host conditions. Preserve original fixtures and receipts. Compare B and C at matched native pixels, including fractional turns, grazing edges, four copies, head entry, tail exit, growth and shadows. Require identical output for the optimization. Record existing A/B differences separately under DD-034.
2. Measure 192 consecutive transitions per run. For a display gap from one app presentation to the next, count the portion after the first two measured refresh periods plus 0.1 ms that falls inside the measured window. Include gaps straddling its edges using adjacent known presentations. Sum in seconds and divide by active minutes. Require known boundaries, complete coverage and at least one second of excess per A run to avoid a tiny denominator. Require `100 × max(C, D, E) ≤ A` for each repeat on each profile using unrounded rates. Publish raw counts, durations, worst gaps and each comparison. If the baseline exposure is insufficient, leave the ratio open. Report any zero with its observed duration.
3. Require the [absolute targets](P-020-classic-renderer-performance.md#7-how-we-will-know-it-works) on every C, D and E run. Both loads must pass. At least 95% of displayed intervals within one refresh and 99% within two, zero display or changed-pose gaps above 100 ms, tick p95 within one refresh of 240 ms and first visible progress within two refreshes of every plan. Apply the 0.1 ms allowance only at refresh boundaries. Check accepted turns reach the intended plans. Report p50, p95 and worst timings separately.
4. Verify the extra objects are actually rendered and animate independently of logical ticks. Check visible counts, distinct phases, pause and resume, and confirm that the course, score and snake poses match the unloaded replay at equivalent phases. Track changed snake poses separately so moving grass cannot hide a frozen snake. Report p95 board drawing time, frame deadline margin where observable, and the change from C to each load. Never infer GPU capacity from CPU drawing time alone. [Frame timing metrics](https://developer.android.com/topic/performance/benchmarking/macrobenchmark-metrics)
5. Trace identities, losses, missing markers, dropped frames, repeated poses and window edges must remain auditable. When complete evidence shows a planned move never appeared, count it as a performance failure and retain the run. Report the missing motion explicitly and never assign it zero latency. When lost data prevents telling whether the move appeared, exclude the run from comparison and mark coverage incomplete. Report actual gains, regressions and mixed outcomes. The returning Session A independently reviews the diff and reruns offline tests before writing the worklog.

**Proposed acceptance.** The experiment is complete when all twenty timed runs qualify and the functional and visual checks pass, including a valid negative result. A stopped or incomplete comparison stays partial. Assess the performance goal separately. Claim 100× only for the specified observed measure when the paired rule passes. Require the absolute targets as well to accept the candidate for further consideration. A follow-up optimization requires separate review.

## 8. Risks and what I do not know yet

- The current replay depends on debug-only tools. Verify access to trace markers, fixture output and installed identities on a non-debuggable test build before spending a timed slot. If equivalent evidence is unavailable, return the limitation for review.
- Smaller recorded work may save little on the GPU. Compare visible commands, wait overlap and presented motion separately. Check both profiles for regressions.
- The saved phone sample is one eligible run. A fresh paired baseline is essential. A qualified negative finding can inform a later proposal. Physical-device performance and [ISS-013](../issues/ISS-013-renderer-dense-frame-cost.md) remain open.

Session A used local Superpowers 7.1.0 brainstorming and read-only analysis of existing artifacts. Dev requested Astra High. The current runtime identifies as `gpt-6.3-astra`, with effort unverified. Two independent builder checks requested `gpt-6.3-astra` at high effort. They prompted explicit qualification limits, separate experiment and performance criteria, and rules for both loads, the baseline and missing motion. Context7 served current Compose guidance because the project's BOM 2025.11.01 had no indexed version.
