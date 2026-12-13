# P-015 Keep Classic shading while reducing off-board drawing on Vivo — proposal

**Proposed by:** Codex for Dev’s review · **Date:** 2026-12-12 · **Status:** agreed on 2026-12-12 by Dev

Session A follows the [T-014 handoff](../verification/T-014/handoff.md). Local configuration selects `gpt-6.3-astra` with high reasoning as requested there. The live model ID and effort are unverified. Superpowers 7.1.0 is available locally. Dev answered “yes” to P-015 including option A, the acceptance targets and device budget. [DD-027](../decisions/DD-027-vivo-visible-shading.md) records that agreement. Dev separately approved [T-015](T-015-vivo-visible-shading.md) on 2026-12-12 for inline `sol-high` execution in a new Session B.

## 1. Purpose, as I understand it

- **For whom:** Classic players on the Vivo Y04, particularly once the snake reaches 32 cells, equivalent to score 290.
- **Problem:** Players see uneven movement and long freezes. In [three shaded replays](../verification/T-014/receipts/32-cell-shading-comparison.json), the 95th percentile (p95) gap between displayed frames was about 83 ms. Eight gaps of 1.63–2.00 seconds overlapped long texture uploads. Removing shading brought p95 near 33 ms and produced zero matching uploads over 319.90 eligible seconds, but changed the approved appearance. One 1.73-second freeze remained.
- **Business value:** Find out whether a small change can keep the game responsive and preserve the artwork before investing in a different renderer.
- **Source of this understanding:** [Dev’s ordinary play and controlled runs](../verification/T-014/findings.md), [worklog](../worklog/T-014-2026-12-08.md), [ISS-013](../issues/ISS-013-renderer-dense-frame-cost.md) and [DD-026](../decisions/DD-026-two-axis-dense-vivo-replay.md).

## 2. Hypothesis

[GameBoard](../../app/src/main/java/com/acp/snakemath/core/ui/drawing/GameBoard.kt) selects translated copies using the full snake’s bounds. For each copy, [SnakeDrawing](../../app/src/main/java/com/acp/snakemath/core/ui/drawing/SnakeDrawing.kt) submits 28 cached middle paths and 28 paths combining the moving ends. Four copies can mean 224 shading submissions even when only one end touches a particular copy. If the app skips wholly invisible groups, it may reduce the work behind the long waits without changing a single visible pixel. For example, skipping the moving group on two copies would save 56 submissions. This is an illustration, not a measured saving.

The [comparison](../verification/T-014/receipts/32-cell-shading-comparison.json) implicates shading but leaves the uploaded texture unidentified. The renderer may already discard some invisible work. First isolate the effect of the silhouette clip with the existing diagnostic. Investigate the remaining swap stall independently.

## 3. Proposed first version (MVP)

| In | Why |
|---|---|
| Run the existing `shaded_unclipped` diagnostic between fresh shaded references using the archived [measured APKs](../verification/T-014/receipts/two-axis-apk-identities.json). | It removes the silhouette clip around both shading and spots. Keep the rectangular board clip. A speedup would implicate this combination, with visual spill possible. |
| Test one debug-only candidate with all clips enabled. Compute conservative bounds separately for the fixed middle, head-end and tail-end shading from the existing [body sections](../../app/src/main/java/com/acp/snakemath/core/ui/drawing/SnakeBodySections.kt). | For each translation, skip all 28 middle paths only when the middle misses the grid. Skip the combined moving paths only when **both** ends miss. Include band overlap, antialiasing and rounding margin at the actual cell scale. Draw when uncertain. Keep path construction, order, copy selection and other layers identical. Count submitted and skipped groups separately from copies. |
| Audit the [swap overlap](../verification/T-014/receipts/32-cell-flat-02-swap-overlap.csv) and [thread states](../verification/T-014/receipts/32-cell-flat-02-swap-thread-states.csv), then classify new long gaps. | [App frame 52203767 and display token 52203921](../verification/T-014/receipts/t014-vivo-32-flat-02/metrics-parse-clean.json) show 2.26 ms in dequeue and an 11.38 ms display frame. RenderThread slept for 1.707 seconds during swap. Separate the following UI frame’s wait from that stalled frame. Check buffer queues, fences, scheduler wakeups and SurfaceFlinger timing where available. Record unresolved causes. |
| Measure move timing on replay and real swipes in ordinary play. | Active milliseconds divided by verified moves averaged 317–332 ms in the references and 251–252 ms with flat shading. These whole-run ratios include partial intervals. The [replay](../../app/src/androidTest/java/com/acp/snakemath/feature/classic/ClassicRendererTraceTest.kt) calls the game owner directly and cannot measure touch latency. |

| Out (later) | Why it can wait |
|---|---|
| Production enablement, flat shading, removing clips in play, fewer bands or changing the art | Preserve [DD-017](../decisions/DD-017-native-renderer-presentation-contract.md). Any promotion requires review of measured results. |
| Moving the game loop, changing the 240 ms interval, queue or lifecycle, or attempting a swap fix | [Main-thread waits](../verification/T-014/receipts/32-cell-reference-main-waits.csv) can delay both input and drawing. Establish where time is lost first. |
| Retained board or moving layer, mesh, shader, separate surface, other modes and devices | [Static retention](../verification/T-014/receipts/static-board-comparison.json) gave inconsistent gains. A new drawing backend introduces separate fidelity and timing questions. |

## 4. Configurable, not fixed

| Setting | Who sets it | Default I propose | Why it should not be fixed |
|---|---|---|---|
| Debug comparison | Test operator | Reference unless a valid experiment and fresh run ID are supplied | Each variant needs a reversible control. Release stays unchanged. |
| Physical device time | Dev at proposal review | Up to 60 active Vivo minutes including setup and retries, reserving 12 for ordinary play when a player is available | Seven replays at 215 seconds take about 25 minutes before overhead. T-014’s allowance applied to that investigation alone. Stop at the cap and report shortfalls. |
| Exposure and targets | Dev at proposal review | Section 7, fixed before capture | Match actual measured play across runs despite trace loss. |

## 5. Decisions I have made

| Decision | Reason | Easy to reverse? |
|---|---|---|
| Keep the archived and new builds in separate comparisons. | The [later guard pair](../verification/T-014/receipts/stale-launch-apk-identities.json) differs from the Vivo pair. Use the guarded checkout for the new build and verify identical hashes within each comparison. | Yes |
| Preserve pending T-011 through T-014 files, traces and receipts. Give new evidence its own location. | The branch at `ac44a7d` alone cannot reproduce the measured build. | Yes |
| Keep the candidate experimental even if the clip probe is faster. | Invisible shading and clipping are separate questions. A changed appearance cannot qualify. | Yes |

## 6. Decisions that need business judgement (keep this short)

### D1. Which change should we evaluate after the clip probe?

| Option | What it costs / means |
|---|---|
| A. Skip invisible shading groups | Smallest change with exact pixel comparison. Savings may be limited if the long middle intersects most copies. |
| B. Simplify visible shading geometry | Could save more work on every copy. Requires new checks for color, taper, joins and seam fidelity. |
| C. Stop after diagnosis | Uses less device time and leaves a faithful candidate for another work unit. |

**My recommendation:** A, with the measurement limits below. If the candidate cannot eliminate submissions on the target route, record that result and stop before spending Vivo time on it.

## 7. How we will know it works

1. **Qualify before comparing.** On API 34, verify mode identity and compare reference and candidate board pixels at identical ready, straight, turning and horizontal, vertical and corner seam poses, including moving ends, growth and short snakes. Require zero differing pixels, unchanged layering, continuous taper, spots, shadow and atlas head, and fewer shading submissions on a four-copy DOWN pose. Check the same key poses on Vivo and observe ordinary play. Reject visible differences.
2. **Match the runs.** Use the [capture procedure](../verification/T-014/README.md), Vivo Y04 at 60 Hz, 32 cells, `two_axis_wrap`, 240 ms and seven-second chunks. Run reference → unclipped → restored reference, then on one newly qualified pair run reference → candidate → candidate → restored reference. Target 215 active seconds per run. Require at least 100 eligible seconds and 25 seconds straight DOWN with four copies per run, with turns and head crossings on both axes represented. Compare the first 25 eligible seconds of that stratum per run, retaining whole gaps and reporting exact exposure and rates. Also report all eligible time and all long events. Keep turns, crossings and unknowns separate.
3. **Audit coverage.** Use only qualified presentations in chunks free of reported parse errors for primary results. Apply [ISS-022](../issues/ISS-022-vivo-trace-slice-depth.md) and the [T-014 review](../verification/T-014/review.md). Record failed attempts, lost time, unmatched tokens, uncovered tails and broader results. Never bridge chunks. Report p50/p95/p99, maximum, missed deadlines and rates over 100 and 500 ms per eligible minute.
4. **Judge pacing and stalls separately.** In both candidate runs aim for whole-run p95 ≤ 50 ms, p99 ≤ 83.4 ms and fewer gaps over 100 ms per minute than either control. Require zero gaps over 500 ms across eligible candidate windows, including swaps. For upload suppression require recurrence in both bracketing references in matched DOWN exposure and zero candidate signatures. A signature requires a gap over 500 ms with an associated RenderThread upload overlapping more than half the gap. A quiet control, missing exposure or ambiguous attribution leaves the relevant conclusion inconclusive. Report any broader or ordinary-play freeze even if the primary windows pass.
5. **Check responsiveness.** Measure consecutive commit intervals and commit-to-first-presentation by session and move ordinal. In ordinary play on the new pair, aim for 32 cells and require at least ten traceable real turns per mode at 19+ cells (score 160+, the [dense play band](../decisions/DD-026-two-axis-dense-vivo-replay.md)). Match comparable lengths and queue depths. Time swipe recognition to queue acceptance, first affected plan and first displayed turn. Separate rejected swipes and unmatched samples. Report counts, median, p95 and worst cases, labeling small samples descriptive only. Missing or unmatched dense play leaves input evidence partial. Do not recommend promotion with incomplete evidence, a reproducible slowdown or gameplay changes. Keep [ISS-013](../issues/ISS-013-renderer-dense-frame-cost.md) open for unresolved symptoms.

## 8. Risks and what I do not know yet

- Broad bounds may save little. Compare submission counts and actual frame timing before drawing conclusions about renderer cost.
- A shorter trace can miss a rare freeze. Report exactly how long each case was observed and whether the restored reference reproduced it.
- A swap wait can survive improved shading. If no fence or wakeup can be identified, retain the event as unexplained and describe what evidence is missing.
- A player or the Vivo may be unavailable. Report that coverage as partial. Emulator results qualify the setup only.
