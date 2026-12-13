# P-017 Keep Classic responsive on the Vivo Y04 — proposal

**Proposed by:** Codex for Dev’s review · **Date:** 2026-12-12 · **Status:** agreed on 2026-12-12 by Dev

Dev authorized Astra High for [this planning session](codex://threads/01a26ab2-9e37-7791-804c-7a564f6d65cf). Live metadata shows `gpt-6.3-astra` high. Dev answered “agree” to Option A, including the criteria below and up to 45 active Vivo minutes with 12 reserved for real play and at least three for restoration. [DD-029](../decisions/DD-029-vivo-shading-and-responsiveness.md) records the decision. Dev separately approved [T-017](T-017-vivo-shading-and-responsiveness.md) on 2026-12-13 for inline `sol-high` implementation in a new Session B.

## 1. Purpose, as I understand it

- **For whom:** Classic players on lower-end phones, starting with Dev’s Vivo Y04.
- **Problem:** Dev wants turns to feel immediate and movement to stay smooth as the snake gets longer. Dev reports that Mobile Legends feels smooth on this same phone. [Earlier Vivo reference runs](../verification/T-015/findings.md) had about 11 gaps over 100 ms per eligible minute and pauses approaching two seconds.
- **Business value:** Find out whether a small rendering change can reduce freezes and keep swipes responsive while preserving the approved artwork. A player should be able to steer a long snake through a wrap without losing sight of its movement.
- **Sources:** Dev’s feedback on 2026-12-12, [T-016 findings](../verification/T-016/findings.md), [ISS-023](../issues/ISS-023-vivo-visible-shading-pixel-parity.md) and [ISS-013](../issues/ISS-013-renderer-dense-frame-cost.md).

## 2. Hypothesis

When the snake wraps, the game draws shifted copies. Each copy has 28 shading paths for the middle and 28 for the moving ends together. The debug optimization can skip either group. On the Vivo, one copy skipped both. Restoring just its moving ends recovered the exact reference in all four [restoration cycles](../verification/T-016/findings.md#what-changed-during-restoration).

I propose keeping the moving group whenever the existing visibility test would skip both groups on one copy. In [ShadingVisibility](../../app/src/debug/java/com/acp/snakemath/core/ui/drawing/ShadingVisibility.kt), only mask 0 would become 2. Masks 1, 2 and 3 stay unchanged. At the failing pose this predicts 168 shading submissions versus 224 on reference. No special case for a phone, coordinate, direction or snake length.

The [Vivo draw records](../verification/T-016/receipts/Vivof0a3f12f56c0/boards/manifest.json) allow a preliminary count. Take the first reference-first lead-in and first target candidate, keeping only candidate samples with head ordinal at least 31. Across those 61 samples, 244 copies had original masks 0, 1, 2 and 3 respectively 11, 65, 7 and 161 times. Counting 28 paths per enabled group gives 13,664 on reference, 11,032 under the failed optimization and a projected 11,340 with the proposed rule. That is **17% fewer paths than reference** on these selected samples. They are unevenly spaced poses. Only timed play can establish an improvement.

## 3. Proposed first version (MVP)

| In | Why |
|---|---|
| Change one rule in the existing debug-only `visible_shading` candidate. Preserve both clips, 28 bands, draw order, wrapping, tick rate and swipe queue. | Isolate the effect under [DD-017](../decisions/DD-017-native-renderer-presentation-contract.md). |
| Qualify on Studio-visible API 34, then repeat exact visual and submission checks on the Vivo. | The original mismatch appeared only on the phone. Stop before timing on any mismatch, invalid evidence or missing savings. |
| Once qualified, compare four matched long-snake replays and two ordinary-play sessions on one verified build pair. | Measure visible motion and how quickly a real swipe affects the displayed turn. |
| Preserve the pending checkout, T-015/T-016 archives and original installed packages. Use fresh evidence, bounded commands and verified restoration. | Keep comparisons reproducible and leave Dev’s phone as found. |

| Out (later) | Why it can wait |
|---|---|
| Production enablement, artwork changes, tolerances, new rendering backends, game speed or input changes | Each would require separate evidence and approval. |
| Repeating the clip experiment, testing additional phones or claiming a GPU cause | The [clip comparison](../verification/T-015/findings.md#vivo-silhouette-clip-comparison) already showed that a better typical frame gap can coexist with more freezes. |

## 4. Configurable, not fixed

| Setting | Who sets it | Default I propose | Why it should not be fixed |
|---|---|---|---|
| Vivo allowance | Dev at review | Up to 45 active minutes including checks, installs, transfers, retries and restoration. Protect 12 minutes for real play and at least 3 for restoration. | Four 215-second replays take 14 minutes 20 seconds before overhead. Stop early if a gate fails. No previous allowance carries forward. |
| Real play | Dev | One reference and one candidate session, aiming for 32 cells in each | A player must be available. Missing dense turns leave swipe evidence partial. |
| Renderer selection | Test operator | Reference unless a valid debug experiment is explicitly launched | Keep ordinary launches and release on reference. |

## 5. Decisions I have made

| Decision | Reason | Easy to reverse? |
|---|---|---|
| Keep the old APKs and analysis records read-only. Give the corrected pair new hashes and its own results. | Distinguish the known failure from a new comparison with the same debug label. | Yes |
| Keep draw recording and image writes off during timing. | Collecting every image changes the workload. | Yes |
| Report frame gaps, freezes and input response separately. | A faster average can hide a two-second freeze or a delayed turn. | Yes |

## 6. Decisions that need business judgement (keep this short)

### D1. Which correction should we test?

| Option | What it costs or means |
|---|---|
| A. Keep the moving ends only when both groups would be skipped | Recreates the effective intervention at the known pose while retaining about 17% projected savings across the selected long-snake samples. Other poses still need testing. |
| B. Always keep moving ends and skip only the off-board middle | Simpler policy but projects 13,160 paths on those samples, about 4% below reference. It gives up the only saving in the earlier four-copy DOWN control. |

**My recommendation** is A with the 45-minute maximum and the checks below. If A fails, preserve the first failing evidence and review it before trying another approach.

## 7. How we will know it works

1. **Appearance and work.** Verify the corrected rule, absence of leaked overrides, release isolation, both installed hashes and the full original seam comparison on both devices. Repeat T-016’s original sequence and isolated target, both orders, two pairs per order, with fresh draw IDs and no restoration enabled. Require complete valid controls, zero differing pixels, expected masks, 168 versus 224 paths at the target and a reduction on a four-copy straight DOWN pose. Keep the preceding pose and all attempts. Qualify trace collection on API 34 before Vivo use.
2. **Smooth movement.** Reuse the [DD-026 route](../decisions/DD-026-two-axis-dense-vivo-replay.md) and [P-015 measurement rules](P-015-vivo-visible-shading.md#7-how-we-will-know-it-works) for the candidate comparison only. On the Vivo at 60 Hz use 32 cells, 240 ms moves, seven-second chunks and reference → corrected → corrected → reference, 215 active seconds each. Require 100 eligible seconds and 25 eligible four-copy DOWN seconds per run, turns and crossings on both axes. Retain unmatched time and trace errors separately. Use the first 25 eligible DOWN seconds with whole gaps for matched comparisons.
3. **Progress threshold.** In each corrected replay, require p95 displayed frame gap ≤ 50 ms, p99 ≤ 83.4 ms, fewer gaps over 100 ms per eligible minute than both references, and zero gaps over 500 ms in eligible windows, including swap waits. Report the worst gap, missed deadlines and every broader freeze. Follow [DD-027](../decisions/DD-027-vivo-visible-shading.md) for upload attribution. These thresholds measure progress toward smooth play. Even a passing result can contain noticeable hitches.
4. **Real turns.** At 19+ cells require at least ten traceable real turns per renderer, matched by comparable length and queue depth. Report swipe recognition to acceptance, affected plan and first displayed turn, plus commit intervals and commit-to-display delay. Show median, p95, worst, rejected inputs and missing matches. Ask Dev whether motion hesitated or turns felt late. Small samples are descriptive. Missing evidence, a reproducible slowdown or a player-visible freeze prevents a smooth-play conclusion.

## 8. Risks and what I do not know yet

- Only one pose established the trigger. The graphics mechanism remains unknown. Exact parity could fail elsewhere.
- The saved paths may cost little. If pauses persist, use the longest recorded gaps and their upload, swap and input evidence to choose the next investigation.
- A quiet reference or missing exposure can hide rare freezes. Report incomplete comparisons as inconclusive. Restore and verify both original packages within the agreed cap, even after interruption.
- This experiment can demonstrate improvement on one phone. Broader device confidence and production rollout require separate review.
