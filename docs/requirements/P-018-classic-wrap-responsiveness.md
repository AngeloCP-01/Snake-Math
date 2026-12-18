# P-018 Keep Classic responsive through border wraps — proposal

**Proposed by:** Codex for Dev · **Date:** 2026-12-13 · **Status:** agreed on 2026-12-13 by Dev

Session A follows [PR #7](https://github.com/AngeloCP-01/Snake-Math/pull/7) at `87ce82c`. Dev answered “YES” to P-018 as written, including four matched routes, one conditional fix, Samsung first, separate Vivo confirmation and a fresh 20 + 40 minute Samsung limit. [DD-031](../decisions/DD-031-classic-wrap-responsiveness.md) records the decision. Dev separately approved [T-018](T-018-classic-wrap-responsiveness.md) and its execution approach on 2026-12-13 for a new Session B. Dev authorized the current Codex model. The requested planning profile is `sol-high`, exact runtime ID and effort unknown. Local Superpowers 7.1.0 is available.

## 1. Purpose, as I understand it

- **For whom** — Classic players steering a long snake on mid-range and lower-end phones.
- **Problem** — At score 310 Dev noticed pronounced pauses on wraps and smaller hesitations when avoiding the edges. A pause during a turn can hide where the head will go next.
- **Business value** — Preserve predictable steering and the approved artwork. Identify the work worth optimizing before spending more time on phone trials.
- **Sources** — Dev’s play report and planning choices on 2026-12-13, [T-017 Samsung results](../verification/T-017/samsung-findings.md), [ISS-013](../issues/ISS-013-renderer-dense-frame-cost.md) and [T-017 handoff](../worklog/T-017-2026-12-13.md).

## 2. Hypothesis

The cost may persist **until the tail clears the border**. In the two timed games, 29 of 33 gaps over 100 ms began while an earlier crossing remained in the body. One began on the head crossing, two on adjacent moves and one lacked history. The games contained just 1.92 seconds of confirmed clear play at 19+ cells. Their routes differed, and captured turns only reached length 26. Dev’s score-310 observation is separate.

[GameBoard](../../app/src/main/java/com/acp/snakemath/core/ui/drawing/GameBoard.kt) prepares one route, then repeats shadow, body and head drawing for each translated copy. [SnakeDrawing](../../app/src/main/java/com/acp/snakemath/core/ui/drawing/SnakeDrawing.kt) also recalculates spot positions along that route inside each body draw. Repeated calculations or drawing commands could delay presentation. Alternatively the game loop could be late, or drawing could finish quickly and the display could still stall. [Vivo evidence](../verification/T-014/findings.md#32-cell-shading-comparison-on-vivo) includes both upload and buffer-swap waits. Their cause on Samsung is unknown.

The [earlier short test](../verification/T-013/findings.md) covered about one second per case at 11 cells. The [long replay](../decisions/DD-026-two-axis-dense-vivo-replay.md) spent nearly every measured Samsung second at four copies. Three of its four runs had no gaps over 100 ms. A matched interior control at the same length, speed and turn sequence can distinguish a border effect from general dense-snake cost.

## 3. Proposed first version (MVP)

| In | Why |
|---|---|
| Use the existing Classic owner, engine, renderer and instrumented replay path with a 32-cell snake, 12 × 16 board, 240 ms steps and no growth. | Match the earlier dense target of score 290. Keep normal play at its three-cell start. |
| Move a single loop to four positions. Test reference only in the first visit. | Change where the edges intersect the snake while holding the movement sequence constant. |
| Measure head approach, crossing, body spanning, tail exit and recovery. Record actual copy counts independently. | [ISS-020](../issues/ISS-020-vivo-interior-fixture-copy-count.md) showed that padded art bounds can request extra copies even when grid cells are clear. |
| If the comparison isolates repeated work, test **one** reversible debug rendering change with the same artwork. | A second visit is justified only by a measurable operation and a prediction that can fail. |
| Repeat on the Samsung SM-A366U at verified 60 Hz and collect real swipes on the second visit. | Check the phone where Dev noticed the pattern and compare perceived motion with display timing. |

| Out (later) | Why it can wait |
|---|---|
| Vivo Y04 confirmation, production enablement or claims across devices | The Y04 needs its own approval, allowance and [pixel check](../issues/ISS-023-vivo-visible-shading-pixel-parity.md). |
| New graphics backend, reduced detail, changed clipping or fewer shading bands, slower movement, input or game rule changes | Each changes what players see or how they steer. Keep [DD-017](../decisions/DD-017-native-renderer-presentation-contract.md) and [the game loop](../snake-math-prd.md#35-game-loop) intact. |
| Additional fixes, MDAS or persistence | Keep this comparison attributable to one change. |

### One route in four positions

My proposed loop visits each cell in columns 2–9 and rows 2–13 once per lap, using zero-based coordinates. Start at (2,7). Travel up five cells in column 2, right one, down five in column 3 and continue alternating through column 9. From (9,7) step down to (9,8). Sweep the lower half back to column 2, alternating five down and five up with one step left between columns. From (2,8) step up to close the lap. Initialize the body from the preceding 31 positions on the same loop. Place the apple at (0,0) and translate it with the route.

| Placement | Offset modulo board | Expected head crossings per 96 moves |
|---|---|---|
| Interior | (0,0) | None |
| Horizontal | (6,0) | Right and left |
| Vertical | (0,8) | Down and up |
| Both axes | (6,8) | All four, including intervals when the body spans both axes |

Counting the proposed grid positions gives 96 distinct cells, cardinal neighbors through the lap join and no apple contact in any placement. Horizontal crossings fall on moves 24 and 72, vertical on 48 and 96. Each single-axis lap has 62 committed poses spanning its border and 34 clear. The combined lap has 34 horizontal-only, 34 vertical-only and 28 spanning both. It never clears both axes at once, so judge tail exit and recovery **per axis**. These are design calculations. Actual rendered copy counts require native checks.

Verify the full lap including the join, fixed apple, absence of growth or collisions, same headings and actual one-copy interior before phone timing. The current [fixture](../../app/src/androidTest/java/com/acp/snakemath/feature/classic/ClassicRendererTraceTest.kt) requires a crossing. Use exact route-specific expectations for new placements and preserve all historical courses and assertions. If a check fails, correct the shared fixture and requalify all placements.

## 4. Configurable, not fixed

| Setting | Who sets it | Default I propose | Why it should not be fixed |
|---|---|---|---|
| Capture order | Operator before collection | Interior → horizontal → vertical → both, then reverse the order. Two 80-second runs per placement. | Balance early and late exposure. Record heat, charging, refresh rate and interruptions for each run. |
| Device time | Dev | Fresh Samsung allowance of 20 minutes for diagnosis and up to 40 for a supported fix. | Stop early if comparison, safety, time or appearance checks fail. No transfer between visits. |
| Play window | Dev and operator | Reserve 12 minutes in visit two for reference then candidate, up to five captured minutes each. | Confirm readiness immediately before each launch and record feedback separately. |
| Candidate | Session B within §7 | Reference by default. Select one measured operation and record the predicted saving before editing. | Different waits call for different remedies. |

Charge setup, device checks, installs, waits while active, retries, transfers and restoration to one persistent ledger with separate visit limits. Eight captures take 10 minutes 40 seconds per visit before overhead. Reserve at least three minutes **per visit** to restore and verify both initial APKs and any changed settings. Stop pre-play work by minute 25 in visit two. Increase restoration time if needed. Skip work that cannot fit. No phone work during offline analysis or development. Preserve the [previous ledger](../verification/T-017/receipts/samsung-ledger.json), evidence, private identifiers and app data. Verify the physical device and restorable starting state before any change. No clearing data or uninstalling. I propose temporarily limiting refresh to 60 Hz and extending display timeout to 30 minutes if needed, then reading back the original values on every exit.

## 5. Decisions I have made

| Decision | Reason | Easy to reverse? |
|---|---|---|
| Use the same reference renderer for all four baseline placements. Keep debug experiments isolated from ordinary and release launches. | The previous corrected and reference games followed different routes. | Yes |
| Match by lap position, direction and turn status. Report crossing state and observed copy count separately. | A translated route can add a copy before the head crosses or retain one after the tail leaves. | Yes |
| Keep seven-second trace chunks. Derive crossing history from verified move ordinals and the fixed course. | At 240 ms the head-to-tail delay spans 31 moves, about 7.44 seconds. One chunk cannot hold that history. [ISS-022](../issues/ISS-022-vivo-trace-slice-depth.md) limits longer captures. | Yes |

## 6. Decisions that need business judgement (keep this short)

### D1. How far should the investigation go?

| Option | Trade-off |
|---|---|
| A. Matched routes followed by one conditional fix | Tests a specific remedy in the same work unit when diagnosis succeeds. Requires a second phone visit. |
| B. Matched routes only | Shorter device use. A separate review precedes any fix. |
| C. Start with ordinary games | Closest to natural play. Length, direction, turns and border exposure vary together. |

**Dev selected A**, using Samsung first and leaving Vivo for separate confirmation. My recommendation is to stop after diagnosis if §7 does not isolate work the renderer can avoid. This preserves the remaining time and avoids a speculative change.

## 7. How we will know it works

1. **Qualify before each visit.** Use test-first development in Session B. Verify Studio-visible API 34, build, JVM, lint, affected native tests, fixture and trace checks, release isolation and exact installed app and companion hashes. Validate a genuinely interior one-copy lap and actual crossings in each wrap placement. Use fresh IDs, record all attempts and reject unhealthy traces. Keep image collection and parity probes off during timing.
2. **Require comparable coverage.** Per run require two complete laps and at least 45 eligible seconds after a common 32-move lead-in. Compare all 96 lap positions with equal weight, preserving whole-run figures separately. Require observed approach, crossing, body and exit in both directions of every enabled axis in each pass. Validate ordinal predictions against actual session, head, heading and crossing markers. Unknown positions stay unmatched. Conflicting replay identities or positions invalidate the run. Never bridge chunks, pauses, launches or sessions when timing. Count missing markers, time and gaps outside the comparison separately.

   **Trace boundaries.** T-017 lost four operation markers at chunk ends. For this new series, exclude a draw from operation counts only if the enclosing draw demonstrably extends past the trace boundary and has no confirmed presentation. Record each exclusion and the unfiltered totals. A missing count on any other eligible draw invalidates that run for attribution or savings. A missing frame token alone cannot prove truncation. Keep all otherwise eligible display gaps in the pacing report. Test these rules before capture and leave the T-017 verdict unchanged.

3. **Decide whether to change anything.** Report p50, p95, p99, worst displayed gap, deadline misses and rates above 100 and 500 ms. Compare each wrap placement to interior in both passes. Require a repeatable excess of at least one 60 Hz frame in p95 display gap or at least two additional gaps over 100 ms per eligible minute, on the same placement and metric in both passes. Locate the excess in the crossing sequence. Separate commit delays, drawing time, main-thread waits and associated render or display waits. Require a matching increase in a specific repeated rendering operation on both passes. If evidence is mixed or implicates only an unexplained wait, report it and stop.
4. **Test one prediction.** Select the qualifying placement with the largest repeatable excess rate over 100 ms, breaking ties by p95 and then the registered order. A possible fix if repeated spot preparation dominates is computing spot transforms once per frame and reusing them across copies. Any selected change must remove measured duplicate per-copy work without changing any visible draw, layer order, physics or controls. Record the mechanism, operation count and expected timing effect first. Require fewer measured operations and exact reference pixels in the original seam suite, the [T-017 histories](../verification/T-017/findings.md#exact-board-comparison) and the new crossing, tail and interior poses on both API 34 and Samsung. Stop on a mismatch, missing proof or absent saving.
5. **Judge the candidate against fresh controls.** On one new qualified pair, run reference → candidate → candidate → reference for the selected placement and the interior control, 80 seconds each. Apply the same coverage rules. Both candidate wrap runs must beat both wrap references on the triggering metric, reach whole-run p95 ≤50 ms and p99 ≤83.4 ms, and have no gap above 500 ms. Require fewer gaps over 100 ms per minute than both wrap references when the controls reproduce them. A quiet baseline cannot demonstrate freeze suppression. Apply the §7.3 excess thresholds to detect repeatable interior regressions. Report all slower outcomes.
6. **Check real play.** Aim for 32 cells, with both wraps and clear movement. Match at least ten queued turns per renderer by length band and queue depth using [T-017’s method](T-017-vivo-shading-and-responsiveness.md#task-1-qualify-and-measure-the-corrected-candidate). Report all eligible and matched recognition-to-acceptance, plan and first-display times, consecutive commits and commit-to-display delay, including rejected, unmatched and ambiguous outcomes. Ask about pauses and late turns. Missing coverage, repeatable regression or visible pauses preclude a smooth-play conclusion. A diagnostic result alone cannot qualify a fix.

## 8. Risks and what I do not know yet

- A synthetic loop has many vertical runs. It can isolate a placement effect for this route while missing a rare stall or a different turn pattern. Preserve real-play findings separately.
- Temperature, capture overhead or a missing draw marker can distort a comparison. Keep incomplete attempts, distinguish missing data from zero events and avoid replacing slow valid results.
- A change may reduce duplicated work without improving displayed movement. Report that outcome and retain reference. No automatic fallback experiment or production promotion.
- The Samsung finding cannot establish lower-end performance. Keep [ISS-013](../issues/ISS-013-renderer-dense-frame-cost.md) and [ISS-023](../issues/ISS-023-vivo-visible-shading-pixel-parity.md) open pending separate evidence.
