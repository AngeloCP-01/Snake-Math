# P-014 Investigate Classic renderer stalls on Vivo — proposal

**Proposed by:** Codex for Dev’s review · **Date:** 2026-12-05 · **Status:** agreed on 2026-12-05 by Dev

Session A requested `sol-high`. The local Codex configuration selects `gpt-6.2-sol` with high reasoning. The live runtime ID and effort are unavailable for verification. Superpowers 7.0.1 is available locally.

Dev answered “yes” to P-014, including the proposed budget and fallback. [DD-025](../decisions/DD-025-vivo-renderer-investigation-scope.md) records the agreement. On 2026-12-05, Dev separately approved [T-014](T-014-vivo-renderer-upload-investigation.md) for inline `sol-high` execution in a new Session B.

## 1. Purpose, as I understand it

- **For whom:** Classic players on the Vivo Y04 and Dev, who reproduced the freeze and lag around score 80 in ordinary play.
- **Problem:** The new manual trace shows presentation gaps of 1.58 s and 1.61 s during straight DOWN moves at 11 cells with two draw copies. View recording took roughly 4.4 ms. Each gap overlaps about 1.5 s in a RenderThread texture-upload slice, with most of that time spent asleep. The texture source and underlying wait remain open. [Manual Vivo trace](../trace/README.md#capture-20261205T212407), [trace analysis](../research/android-classic-rendering-performance.md#what-the-evidence-says)
- **Business value:** Find out whether a specific change could reduce freezes on the affected phone while preserving the game people already play.
- **Source of this understanding:** Dev’s 2026-12-05 retest, [ISS-013](../issues/ISS-013-renderer-dense-frame-cost.md) and [T-013 findings](../verification/T-013/findings.md). T-013 measured about one second of target play per case and saw zero gaps over 100 ms. Its matched cases leave the intermittent ordinary-play symptom open.

## 2. Hypothesis

The silhouette clip, the changing shading paths it covers, or the interaction between them may contribute to the long upload-side waits. An 11-cell snake can trigger the symptom during straight motion. Use longer play to establish whether that signature recurs, then vary one draw operation per comparison. The prepared head bitmap is a later candidate if the signature persists with the simplified body. Upload dimensions and thread wakeups alone cannot identify the source texture. [Rendering research](../research/android-classic-rendering-performance.md), [snake drawing](../../app/src/main/java/com/acp/snakemath/core/ui/drawing/SnakeDrawing.kt)

Static frame, field and grid commands are re-recorded during movement. Retaining those commands could lower routine recording cost. That experiment has a separate baseline, metric and decision from the upload-stall investigation. [Board drawing](../../app/src/main/java/com/acp/snakemath/core/ui/drawing/GameBoard.kt), [rendering research](../research/android-classic-rendering-performance.md#changes-worth-comparing)

## 3. Proposed first version (MVP)

| In | Why |
| --- | --- |
| Start with the unmodified renderer on the Vivo. Capture repeated ordinary Classic play around score 80 and a longer controlled 11-cell replay with straight DOWN seam-spanning moves and comparable one-copy interior intervals. Include cold first use and warmed play. | Ordinary play tests Dev’s observation. A replay supplies matched routes and measured exposure for comparisons. Keep head crossings distinct from moves that continue while the body spans the seam. |
| If the signature recurs in a repeatable baseline, use the debug-only body and head comparisons below. | Test which submitted draw work changes the symptom while keeping movement and frame markers comparable. |
| Compare retained frame, field and grid commands with the original board recording in an independent A/B experiment using the full snake renderer in both arms. Key the static drawing to board profile, size and style. Keep the interpolation read with the moving content. | Measure recurring recording cost without introducing an offscreen bitmap or changing apple layering. Run this after the baseline even if the freeze does not recur, within the agreed budget. |
| Preserve the approved presentation and play contract in the reference and any candidate proposed for production. | Retain the continuous route, smooth turns and joins, tapered tail, shading, spots, shadow, feathered atlas head, rectangular playable clip and wrap continuity. Keep apples above the body and below the head. Keep the 240 ms logical cadence, interpolation and swipe handling, including first-swipe start, queued turns and reversal rejection. [DD-017](../decisions/DD-017-native-renderer-presentation-contract.md), [architecture](../architecture.md#8-commands-ticks-and-concurrency) |

| Out (later) | Why it can wait |
| --- | --- |
| Production renderer changes and promotion of debug variants | Review a visually equivalent candidate with matched measurements before selecting a production change. The flat body and omitted head are debug probes. |
| Forced offscreen composition, a surface or GL rewrite, moving geometry or bitmap preparation to a worker, and broad device performance acceptance | These have separate costs and need evidence that the work they address is material. |
| Retesting earlier matrices, gameplay or asset changes, and MDAS work | The next investigation targets the current Classic symptom on the Vivo Y04. |

## 4. Configurable, not fixed

| Setting | Who sets it | Default I propose | Why it should not be fixed |
| --- | --- | --- | --- |
| Baseline and comparison exposure | Dev through proposal and task review | Three independent runs per measured condition, targeting three minutes of qualifying active play per run. Select the 10–12-cell band, including score 80 at 11 cells, in ordinary play and hold 11 cells in the replay. Record actual exposure by copy count and scenario. Record cold first-use observations per launch and warmed exposure separately. | Makes exposure much longer than T-013 and lets the task set trace chunk lengths based on buffer and storage checks. |
| Capture budget | Dev through proposal and task review | Up to 120 active device minutes for setup, capture and retries. Reserve 25 minutes for the independent static-board A/B. Use the other 95 minutes for the baseline, eligible body comparisons and the conditional head check in that order. Count started attempts and keep partial outcomes. | Protects time for the routine-cost question while giving the freeze investigation most of the available device time. |
| Ordinary-play operator | Dev and the Session B operator | Propose Dev drive ordinary play when available during the approved Session B. If live play is unavailable, run the controlled 11-cell baseline and static-board comparison and record the ordinary-play evidence gap. | The natural route to score 80 depends on a player. Matched ordinary-play variant runs depend on continued player availability. |
| Device and build conditions | Capture operator | Use the same Vivo Y04 and match build type, marker configuration, display settings, capture configuration and replay inputs within each pair. Record APK hashes, thermal state and run order. | Makes later repeat runs auditable and distinguishes first use, warmup and device variation. |

## 5. Decisions I have made

Dev agreed to these recommendations through the complete proposal.

| Decision | Reason | Easy to reverse? |
| --- | --- | --- |
| Full body → flat body with clip | Omit only the shading-ribbon draw calls. Keep geometry preparation, base silhouette, shadow, spots, body clip, head, route and wrap translations. This tests ribbon submission under the existing clip. | Yes, debug only. |
| Flat body with clip → same flat body without the silhouette clip | Toggle only the body’s silhouette clip. Base fill and spot draw calls remain the same. The board’s rectangular clip stays in all arms. If the flat clipped arm loses the symptom, compare the full renderer with and without the silhouette clip within the budget. This tests the clip in a workload that still reproduces, while issuing the same shading draws. Record any change in pixel coverage and treat an effect seen only with shading as context-dependent. | Yes, debug only. |
| If equivalent long waits persist through the body probes, compare the last reproducing body condition with and without the head bitmap draw | Keep bitmap preparation, head geometry, destination bounds and translation counts fixed. Omit only the bitmap draw in the probe. Compare cold and warm results separately. If later evidence supports bitmap sizing or warming, change one of those at a time in a follow-up. | Yes, debug only. |
| Preserve the pending T-011 through T-013 work and all three manual Vivo traces | Keep historical evidence, including the earlier APKs and capture receipts, in place. Give future runs fresh IDs and a separate evidence folder. Record source and artifact identities and verify the three trace hashes. | Yes, new evidence stays alongside the earlier work. |

## 6. Decisions that need business judgement (keep this short)

### D1. How should we use the remaining device time if the longer baseline yields no matchable upload stall?

| Option | What it costs / means |
| --- | --- |
| A. Record stall attribution as inconclusive and use the reserved time for the independent static-board comparison | Covers a quiet baseline and stalls seen only in ordinary-play windows that cannot be matched. Produces a routine-cost result while keeping the freeze open under ISS-013. |
| B. Spend the remaining session on longer ordinary-play and replay exposure | Gives the intermittent freeze more chances to recur. The static-board result moves to a later session. |

**Agreed option:** A, with the 25-minute reservation. The static-board question is measurable with routine frames, and further stall sampling can be reviewed using the recorded exposure.

## 7. How we will know it works

- **Qualify the baseline.** Record active exposure and event rate per active minute for 10–12-cell ordinary play, exact 11-cell replay windows, one and two copies, and cold versus warmed runs. Use actual length, direction, copy and crossing markers. Exclude deliberate pauses, reset time and setup. Include stalls that occur during active play in the measured elapsed time. Require a trace-associated recurrence in a baseline that can be matched across variants before starting causal comparisons. If only ordinary play reproduces it, report that separately and use ordinary play for a comparison only if exposure, scenario and copy counts can be matched. Preserve clean segments, trace-health results and all attempts, including capture failures.
- **Compare the same evidence in each arm.** Report presentation-gap p50, p95, p99 and maximum, counts and rates over 100 ms and 500 ms, and frame deadline overruns. Match actual app and SurfaceFlinger frame tokens around the worst events and account for dropped, ambiguous or unmatched tokens. Inspect view recording, main-thread `postAndWait`, RenderThread upload duration and thread state, buffer waits including `dequeueBuffer` and swap, and late surface presentation. Count the recurring signature as a long display gap over 500 ms with an associated long texture-upload wait that explains most of the gap. Preserve comparable exposure and repeat with the original setting restored to check for drift.
- **Recommend a stall-related change for production review** only if the reference repeatedly reproduces the relevant signature, the candidate reduces the rate or duration of those stalls across matched repeat runs, and the symptom returns with the original setting restored. A single quiet run with a rare baseline event is inconclusive. A debug probe can identify a draw operation worth pursuing. A production candidate must reproduce the benefit with approved visuals and no material regression in routine frame pacing, movement or swipe response. Even a consistent draw-operation effect leaves texture identity open unless the trace directly establishes it.
- **Recommend the static board layer for production review** if repeated matched runs with the full renderer show reduced static command recording and a consistent reduction in p95 UI draw-recording time beyond observed baseline run-to-run variation. Check presentation-gap p95/p99 and missed deadlines for regressions, and compare the board at the same size and style and after a resize or profile change. Verify the playable corners, wrap, apple layering and board semantics. Report this as a routine recording gain. [Board drawing](../../app/src/main/java/com/acp/snakemath/core/ui/drawing/GameBoard.kt)
- **Report the Session B outcome.** Publish the eligible exposure, measurements, limitations, visual and gameplay checks, and the recommendation for each tested change. Record a bounded inconclusive result if the baseline or comparison is too sparse. Keep ISS-013 open unless later evidence supports closure within its broader scope.

## 8. Risks and what I do not know yet

- The observed stalls may be too rare for the proposed budget. Longer matched exposure and restored reference runs help distinguish a change from device or time-of-run variation.
- The current body clip also masks spots. The flat-body clip comparison holds their draw calls fixed and tests the clip in that diagnostic context. It leaves clip-and-ribbon interaction unresolved if the result depends on the shaded workload.
- Long traces can lose events or overwrite the incident. Verify trace coverage and token association for each measured span. Use trace-sized chunks and keep run-wise totals when collecting multiple chunks.
- A command-retaining board layer can reduce recording while leaving GPU replay cost or contributing other overhead. Measure both recording and presentation before recommending promotion.
- Session A covers proposal review, explicit agreement and subsequent task drafting and separate approval. Device captures, diagnostic implementation and build verification belong to a separately approved Session B.
