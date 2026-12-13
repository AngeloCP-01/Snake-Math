# P-013 Complete the Vivo wrap comparison — proposal

**Proposed by:** Codex for Dev’s review · **Date:** 2026-12-05 · **Status:** agreed on 2026-12-05 by Dev

Dev answered “yes” to the shared fixture shape and a fresh capture of all four cases on 2026-12-05. [DD-024](../decisions/DD-024-vivo-shared-fixture-shape.md) records that choice. Planning used the local `gpt-6.2-sol` high setting. The live runtime ID was unavailable.

## 1. Purpose, as I understand it

- **For whom:** Dev, who is investigating intermittent Classic stalls on the Vivo Y04.
- **Problem:** T-012 measured four qualifying straight-wrap and four turn-at-wrap targets. Both interior controls drew two copies because the retained tail history put their padded route beyond row 16. The edge targets had zero gaps over 100 ms, but the full comparison lacks eligible interior controls.
- **Business value:** Finish the controlled comparison before deciding whether the observed stalls justify a renderer change.
- **Source of this understanding:** Dev asked to continue on 2026-12-05. [T-012 findings](../verification/T-012/findings.md), [ISS-020](../issues/ISS-020-vivo-interior-fixture-copy-count.md), [DD-023](../decisions/DD-023-vivo-wrap-comparison.md)

## 2. Hypothesis

Use the same starting snake shape in all four replays, shifted four rows up for the edge cases. Keep the front nine cells vertical at x=6 and place the two rear cells at x=5 and x=4 on the ninth cell’s row. This moves the retained tail sample one row in without moving either interior head target. After the two UP lead-ins, the two cases in each pair have the same pre-target pose and differ in the selected target direction.

A bounds calculation using the current retained visit, 647×436 prepared head and renderer padding of about 1.64 cells predicts one copy for both interior targets and two for both edge targets throughout their intervals. Shifting the old straight interior setup one row up would still submit a second copy near the end of the UP target, this time because the padded head reaches beyond row 0. Native trace markers will verify the actual translation counts. [Retained history](../../app/src/main/java/com/acp/snakemath/core/ui/drawing/RenderHistory.kt), [art bounds](../../app/src/main/java/com/acp/snakemath/core/ui/drawing/SnakeDrawing.kt)

## 3. Proposed first version (MVP)

| In | Why |
| --- | --- |
| Update the companion fixture’s initial shape for all four cases. Keep 11 cells, the 12×16 phone board, the 240 ms cadence, the apple at (0,8) and the original lead-ins and targets. | Use equivalent starting geometry and keep the recorded move contract comparable. |
| Verify the actual copy counts in a native smoke run, then collect all four Vivo cases together with fresh run IDs under the same display and trace settings. | Measure the changed geometry on the real renderer and compare targets from the same collection session. |
| Retain the original recordings, T-011 work and T-012 artifacts. Identify the app and new companion APK by hash and save the new captures and analysis in a separate evidence folder. | Preserve provenance across the original and revised fixtures. |

| Out (later) | Why it can wait |
| --- | --- |
| Renderer, art, rules, production starts, instrumentation contract and broader device acceptance | The follow-up changes the controlled test workload. Observed waits can inform later work. |
| A fix for the intermittent stalls | The available traces still leave the cause open. |

## 4. Configurable, not fixed

| Setting | Who sets it | Default I propose | Why it should not be fixed |
| --- | --- | --- | --- |
| Fixture case and run ID | Capture operator | Four named cases with fresh run IDs | Exposes each case to the same capture process and keeps receipts identifiable. |
| Capture budget | Dev through proposal and task approval | A fresh set with up to two started attempts per case and 45 active minutes. Keep the T-012 setup and per-attempt deadlines. | Gives one retry for a failed or incomplete capture and bounds the investigation. |

## 5. Decisions I have made

| Decision | Reason | Easy to reverse? |
| --- | --- | --- |
| Propose a shared shape of `(6,startY)` through `(6,startY+8)` followed by `(5,startY+8)` and `(4,startY+8)`, head first. | Matches both pairs and keeps the planned destinations and active tail direction. | Yes, companion fixture only. |
| Propose reusing the identified T-012 app APK if its hash matches, paired with a rebuilt companion. | The test changes the starting cells through the existing owner and renderer seams. | Yes, the original pair remains available. |

| Case | `startY` | Target after UP, UP | Padded y bounds at full travel | Expected copies |
| --- | ---: | --- | --- | ---: |
| Interior straight | 5 | UP to (6,2) | 0.857 to 15.143 | 1 |
| Interior turn | 5 | RIGHT to (7,3) | 1.857 to 15.143 | 1 |
| Straight wrap | 1 | UP to (6,14) | −3.143 to 11.143 | 2 |
| Turn at wrap | 1 | RIGHT to (7,15) | −2.143 to 11.143 | 2 |

The edge bounds use the renderer’s lifted coordinates. Both edge cases retain the head crossing from (6,0) to (6,15) as a separate control. Bounds above are calculated from the source, with native verification pending.

## 6. Decisions that need business judgement (keep this short)

### D1. Which cases should we capture again?

| Option | What it costs / means |
| --- | --- |
| A. Capture all four with the shared rear shape | Uses two extra edge captures and compares all four cases with the same tail geometry, device session and trace settings. |
| B. Capture only the revised interior pair and reuse the earlier edge traces | Saves two edge captures and leaves the interior and edge runs with different tail geometry and collection sessions. |

**Agreed option:** A. Using the same geometry and conditions gives a cleaner comparison of the turn with and without the extra wrap copy.

## 7. How we will know it works

- Capture at least three complete, display-associated target intervals per case. Match actual head paths, turns, logical crossings, two UP lead-ins, stable length and no growth. The trace must show one copy throughout each interior target and two throughout each edge target.
- Compare the same number of qualifying targets per case and report actual plan-to-commit exposure. Count display gaps over 100 ms and 500 ms, report entry and exit gaps separately and inspect the longest associated main and RenderThread waits. Record trace health and all attempt outcomes.
- Verify the original artifact hashes and record the tested pair. A valid comparison can still leave the intermittent stall’s cause inconclusive.

## 8. Risks and what I do not know yet

- The calculated copy count is a prediction. Verify both revised interior cases with an opt-in native smoke trace before using a Vivo attempt.
- Four short captures sample a small number of turns. Their results can address the observed windows while leaving rarer stalls unresolved.
- The Vivo needs to be awake and unlocked for foreground readiness. If unavailable, record that limit and retain the independently verified fixture evidence.
