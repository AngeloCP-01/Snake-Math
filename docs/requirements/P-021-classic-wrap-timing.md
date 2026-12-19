# P-021 Where Classic loses time during wraps — proposal

**Proposed by:** Codex for Dev · **Date:** 2026-12-19 · **Status:** agreed on 2026-12-19 by Dev

Dev agreed to option A and the four-attempt diagnostic as written. [DD-035](../decisions/DD-035-classic-wrap-timing.md) records the decision. Dev separately approved [T-021](T-021-classic-wrap-timing.md) on 2026-12-19 for subagent-driven implementation with staged reviews in a new Session B.

## 1. Purpose, as I understand it

- **For whom:** Dev needs to choose the next fix for Classic players who see the snake hesitate or respond late.
- **Problem:** The debug mesh reduced shading work, yet both emulators still missed the timing targets. We can see late ticks and late frames. We need to know how much delay each stage contributes to the same move.
- **Business value:** Spend the next engineering effort on a measured source of delay and keep a small replay to check the result.
- **Source of this understanding:** Dev requested the [T-020 follow-up](../verification/T-020/findings.md#proposed-follow-up) on 2026-12-19 and selected mesh only, twice per emulator. [ISS-013](../issues/ISS-013-renderer-dense-frame-cost.md) remains open.

## 2. Hypothesis

If the same stage repeatedly accounts for most of the wait from a tick's deadline to visible motion, it gives us a place to investigate first. A late commit can delay the next move before drawing starts. A timely commit can still be followed by a long wait for a frame. The two profiles may differ.

I propose the two-axis course (`wrap_xy`). It exercised four copies on both profiles. The phone had the largest mesh tick p95 in the series, and the tablet showed a similar shortfall across repeats. The first tablet repeat had an unidentified board draw, so its numbers are descriptive only. [T-020 results](../verification/T-020/receipts/summary.json)

| Emulator | Tick interval p95, runs 1 / 2 | Plan to first motion p95, runs 1 / 2 |
|---|---:|---:|
| Pixel 6 Pro API 34 | 379.0 / 323.3 ms | 227.0 / 133.9 ms |
| Pixel Tablet API 36 | 306.5 / 306.8 ms | 121.0 / 128.6 ms |

These summaries describe different intervals. Compute the breakdown from individual moves in fresh traces. A single course can locate delay during wrapping but cannot establish whether wrapping caused it.

## 3. Proposed first version (MVP)

| In | Why |
|---|---|
| Four fresh debug runs, two per Studio-visible emulator, one emulator at a time | Check repeatability within each profile at native resolution, with the same verified APK pair and effective `canvas_mesh` renderer. |
| Reuse the [32-cell replay](../../app/src/androidTest/java/com/acp/snakemath/feature/classic/ClassicMeshReplayTest.kt), one 96-move warm-up lap and two measured laps per run | Keep the route, turn sequence, head crossings and tail exits reproducible. These are scripted turns. |
| Trace the scheduled deadline, published state, frame submission and presentation for each measured transition | Separate time waiting for the move, preparing and submitting its frame, and waiting for that frame to appear. |
| A per-move record and a short finding for each emulator | Show the evidence for one follow-up, mixed delays or insufficient coverage. Preserve missed and ambiguous events. |

| Out (later) | Why it can wait |
|---|---|
| Performance fixes, renderer promotion, new artwork or gameplay changes | Review a targeted change separately once the delay is located. The reference renderer stays the default under [DD-034](../decisions/DD-034-classic-canvas-mesh.md). |
| More placements, a speedup claim, physical phones or ordinary swipe acceptance | Each requires its own controls. Physical testing stays paused. The tablet's [ISS-024](../issues/ISS-024-tablet-visible-shading-pixel-parity.md) remains a separate visual check. |

## 4. Configurable, not fixed

| Setting | Who sets it | Default I propose | Why it should not be fixed |
|---|---|---|---|
| Emulator and repeat | Verification runner | Phone 12 × 16, then tablet 20 × 16, repeats 1 and 2 | Bind each fresh run ID to the intended profile and record actual API, resolution, refresh period and graphics backend. |
| Trace detail | Implementer during qualification | Check preserved traces first, add only missing debug timing markers | Capture the same evidence on both profiles while limiting measurement overhead. Keep raw traces local and share sanitized results. |

## 5. Decisions I have made

| Decision | Reason | Easy to reverse? |
|---|---|---|
| Dev chose two mesh runs per emulator on 2026-12-19 | Focus on the remaining delay in the candidate. | Yes, through scope review. |
| Preserve the 240 ms interval, one loop, no catch-up, input queue, wrapping and interpolation | Existing [timing contract](../architecture.md#8-commands-ticks-and-concurrency) and [presentation decision](../decisions/DD-017-native-renderer-presentation-contract.md). | Requires separate approval. |
| I propose four attempts total with all failures retained | Prevent selecting runs by outcome. Missing evidence remains partial. | Yes, before capture. |

## 6. Decisions that need business judgement (keep this short)

### D1. Which replay should guide the next fix?

| Approaches | What it costs / means |
|---|---|
| A. Mesh only, two-axis wraps on both emulators | Four runs, the same four-copy workload on both profiles. One historical tablet run had incomplete coverage. |
| B. Mesh only, horizontal wraps on both emulators | Same cost and simpler crossings. One tablet run also had incomplete coverage. The phone showed less severe delays. |
| C. Add the default renderer on the chosen course | Eight runs could reveal shared delays. Dev selected mesh only during discovery. |

**My recommendation** was A. It tests the most demanding observed phone case and gives a direct repeat on the tablet. Dev agreed to the course, attempt limit and evidence rule below.

## 7. How we will know it works

1. Account for 192 transitions per run, 768 overall. For each measured head ordinal `h`, use the deadline of the incoming move from `h−1`, the commit publishing `h`, and the first presented frame showing positive progress on the new plan at `h`. Include the preceding warm-up interval for the first deadline. The final commit that immediately pauses the replay closes the window. Keep the original tick, plan-to-motion and display-gap metrics alongside this breakdown. [Game loop](../../app/src/main/java/com/acp/snakemath/feature/game/GameViewModel.kt) · [T-020 analysis](../verification/T-020/compare.py)
2. Derive each deadline from the actual interval start plus 240 ms on a verified common clock. Link run, process, session, ordinal, board pose, app frame token and display token. Keep dropped frames and repeated poses visible. Require a directly observed or defensibly bounded buffer handoff for the presented frame. App-frame completion can include later GPU work. If the handoff is missing, report the combined commit-to-display time and mark the split unknown. [Perfetto FrameTimeline](https://perfetto.dev/docs/data-sources/frametimeline)
3. Report counts, median, p95 and worst times by stage and repeat. Show the slow moves individually. Verify ordered times and that the three intervals sum to deadline-to-display within stated clock precision. Reject ambiguous joins, trace loss, incorrect routes, pauses, renderer fallback and missing coverage for attribution. Test those rejection paths before relying on results.
4. Flag a move when the incoming tick exceeds 240 ms by more than one measured refresh or the new plan takes more than two refreshes to show motion. Use [T-020's rounding allowance](../verification/T-020/compare.py). For each repeat, ask whether one stage takes over half the deadline-to-display time on a strict majority of flagged moves, even allowing for timestamp uncertainty. Require at least ten flagged moves per repeat and the same stage in both repeats to recommend it on that profile. This ranks time spent and leaves the underlying cause open.
5. A complete diagnosis accounts for every transition with valid evidence in all four runs. Report mixed results or too few slow moves when appropriate. Incomplete measurement yields a partial result with the missing evidence identified. A recommendation for both devices requires agreement on both profiles. Keep the [T-020 acceptance targets](P-020-classic-renderer-performance.md#7-how-we-will-know-it-works) open.

## 8. Risks and what I do not know yet

- A trace may lack an unambiguous buffer post or clock alignment. Check both historical profiles before fresh runs and document the available precision. Keep partial measurements if a stage cannot be separated.
- An unidentified frame could hide the earliest motion. Count the affected moves and preserve the gap. Avoid assigning the next available frame by timestamp alone.
- Host load and tracing can change the timing. Record conditions and marker volume. A repeatable emulator result applies to that workload. A physical-phone claim needs separate evidence.

**Session A** · Dev authorized `gpt-6.3-astra` for planning and review on 2026-12-19. Local Superpowers 7.1.0 brainstorming used. The read-only builder review requested `gpt-6.3-astra` at high effort and found no outstanding planning questions.
