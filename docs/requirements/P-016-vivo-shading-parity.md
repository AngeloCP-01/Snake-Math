# P-016 Diagnose the Vivo shading mismatch — proposal

**Proposed by:** Codex for Dev’s review · **Date:** 2026-12-12 · **Status:** agreed on 2026-12-12 by Dev

Dev selected Astra High for planning. [Session A](codex://threads/01a268b4-7fec-7600-9410-a43982d11afa) turn metadata confirms `gpt-6.3-astra` high. Dev answered “yes” to Option A including 15 active Vivo minutes. [DD-028](../decisions/DD-028-vivo-shading-parity.md) records the agreement. Dev separately approved [T-016](T-016-vivo-shading-parity.md) on 2026-12-12 for inline `sol-high` execution in a new Session B.

## 1. Purpose, as I understand it

- **For whom:** Classic players on the Vivo Y04 and the developer evaluating a way to reduce freezes.
- **Problem:** The debug renderer skips shading it expects to fall completely outside the board. [API 34 qualification](../verification/T-015/receipts/api34-qualification.json) passed, but [the Vivo test](../verification/T-015/receipts/vivo-parity.log) reported unequal bitmaps at 268 dp, head ordinal 50, phase 0. It saved neither image. The separate path count test cannot tell us which groups this pose skipped.
- **Business value:** Find out whether the optimization changes the artwork before spending more device time measuring speed.
- **Sources:** [T-015 findings](../verification/T-015/findings.md), [worklog](../worklog/T-015-2026-12-12.md), [ISS-023](../issues/ISS-023-vivo-visible-shading-pixel-parity.md) and [ISS-013](../issues/ISS-013-renderer-dense-frame-cost.md).

## 2. Hypothesis

The [32-cell course](../../app/src/androidTest/java/com/acp/snakemath/feature/classic/ClassicRendererReplayCourse.kt) starts at [head ordinal 31](../../app/src/main/java/com/acp/snakemath/core/ui/drawing/RenderHistory.kt). After 19 moves the head travels from (0,14) toward (0,15) and the tail wraps from (3,0) toward (3,15). The [test](../../app/src/androidTest/java/com/acp/snakemath/feature/classic/ClassicRendererExperimentTest.kt) jumps from ordinal 41 at phase 1 to 50 at phase 0. These coordinates follow from the fixture. The log gives no location for the difference.

If a skipped group matters, restoring that group on the same translated copy should reproducibly remove the difference. If identical modes disagree or a capture matches the preceding pose, investigate capture stability first. Both explanations remain open.

## 3. Proposed first version (MVP)

| In | Why |
|---|---|
| Preserve the checkout and [T-015 APKs](../verification/T-015/receipts/apk-identities.json). Rerun the original test unchanged. Qualify each diagnostic pair on the Studio-visible API 34 emulator before Vivo use. | Keep the historical failure separate from observations on a modified build. |
| Capture the original sequence through the failure, then the isolated pose. Repeat with both mode orders and independent redraws of each mode. | Distinguish an order-dependent or stale image from a repeatable difference. Retain the preceding frame for comparison. |
| Save lossless board images, exact comparison results, a difference image and per-copy draw decisions. | Locate changed pixels against the playable rectangle and the translated middle, head and tail bounds. Record the actual decisions in [SnakeDrawing](../../app/src/main/java/com/acp/snakemath/core/ui/drawing/SnakeDrawing.kt), including the combined moving group. |
| On stable mismatches, force all groups to draw, then restore individual skipped groups on the affected copies under test control. | Isolate the smallest reproducible trigger while keeping clips, paths, order, pose and artwork fixed. |

| Out (later) | Why it can wait |
|---|---|
| Renderer or capture fixes, pixel tolerances, production changes | Review the evidence first. Keep [DD-017](../decisions/DD-017-native-renderer-presentation-contract.md) and [DD-027](../decisions/DD-027-vivo-visible-shading.md) intact. |
| Timed replays, manual swipes and other performance experiments | Exact parity remains a prerequisite. No player is needed for this diagnosis. |

## 4. Configurable, not fixed

| Setting | Who sets it | Default I propose | Why it should not be fixed |
|---|---|---|---|
| Active Vivo time | Dev at review | 15 minutes including setup, installs, retries, pulls and restoring the original pair | The original two tests took about 35 seconds. Allow for diagnostic runs and stop at the cap. This is a new allowance. |
| Diagnostic controls | Test operator | Off outside the instrumented comparison | No new player setting. Keep release and ordinary launches on reference. |

## 5. Decisions I have made

| Decision | Reason | Easy to reverse? |
|---|---|---|
| Keep all new evidence separate, indexed by attempt, device and APK hashes. | All three archived APKs and 138 [build inputs](../verification/T-015/receipts/build-inputs.sha256) matched during proposal review. Preserve failed attempts too. | Yes |
| Save only board captures. Reserve time to restore and verify the original installed pair without clearing data. | Dev uses this phone for ordinary Classic play. | Yes |

## 6. Decisions that need business judgement (keep this short)

### D1. How far should this investigation go?

| Option | What it costs / means |
|---|---|
| A. Diagnose and report | Spend up to 15 active Vivo minutes. Return a reproducible trigger or a precise account of what remains unknown. Review any correction separately. |
| B. Repeat only the archived test | Faster. Another failure would still lack the two images and the draw decisions. |
| C. Include a conditional debug fix | Could shorten the path to another parity check. Requires a broader scope and time to qualify a changed build on both devices. |

**My recommendation:** A. The missing evidence determines whether to change the renderer, the capture procedure or neither.

## 7. How we will know it works

- Identify each board by mode, pose, phase, dimensions, scale and draw sequence. Keep the original exact bitmap check. Report dimensions and format separately if the images cannot be compared pixel for pixel.
- For each comparable pair, report the differing pixel count, bounding rectangle, first coordinates and color values. Check for blank, stale or ambiguous captures even when images match.
- At the target pose collect at least two independent draws per mode in each order. Require stable same-mode controls and a repeatable difference that disappears on restoration and returns when the skip is reinstated before attributing it to a group. Report any uncertainty about the underlying rendering mechanism separately.
- Report inconsistent, unreproduced or incomplete evidence as inconclusive. A later clean run alone cannot erase [the original failure](../issues/ISS-023-vivo-visible-shading-pixel-parity.md). Keep T-015 partial and the candidate disabled for normal play.

## 8. Risks and what I do not know yet

- Extra observation can affect timing. Keep the unmodified run, collect draw facts in memory and write images outside drawing. Separate results by build.
- A draw record alone cannot prove which frame reached the capture. Compare the preceding image, repeat independently and flag ambiguous associations.
- If USB access or the time limit cuts coverage short, record the missing comparisons and installed build state. Do not extend the allowance automatically.
