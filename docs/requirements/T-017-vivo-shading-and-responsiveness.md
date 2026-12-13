# T-017 Correct the Classic shading skip and measure Vivo responsiveness

**Owner:** Dev with Codex · **Created:** 2026-12-12 · **Source:** [P-017](P-017-vivo-shading-and-responsiveness.md), agreed by Dev on 2026-12-12, and [DD-029](../decisions/DD-029-vivo-shading-and-responsiveness.md).

**Approval:** Dev separately approved T-017 on 2026-12-13 by answering “yes” to inline Sol High implementation in a new Session B.

**Complexity and routing:** Complex. A one-rule change interacts with wrap rendering, capture identity, frame timing, real input and device restoration. Dev selected inline `sol-high` with one fresh read-only review. [Session A](codex://threads/01a26ab2-9e37-7791-804c-7a564f6d65cf) used Dev’s selected `gpt-6.3-astra` high. Local Superpowers 7.1.0 is available under `C:/Users/ThinkPad/.codex/plugins/cache/openai-curated-remote/superpowers/7.1.0/skills/`.

**Session B handoff.** Confirm the live Sol High profile and required local skills. Preserve the pending checkout and verify both archived APK sets before editing. Start TDD with Step 2 and the [focused Gradle command](#verification-commands). Qualify on Studio-visible API 34 before any Vivo command. Stop before timing unless both devices pass the visual and submission checks.

## Requirement

Keep Classic’s artwork exact while testing whether fewer shading submissions reduce long frame gaps and delayed turns for Dev on the Vivo Y04. Report a negative result as readily as a gain. Keep the experimental renderer disabled by default.

## Steps

Use the installed executing-plans, test-driven-development, systematic-debugging and verification-before-completion skills. Work in order. Save the first focused failing result and passing rerun for each new behavior. Use the commands below. Preserve failed attempts.

### Task 1: Qualify and measure the corrected candidate

1. [x] **Preserve the starting state.** Verify approval, live profile, skills, [tracker](../task-tracker.md), [T-016 worklog](../worklog/T-016-2026-12-12.md) and [preservation receipt](../verification/T-016/receipts/final-preservation.json). Check branch `feature/t011-renderer-performance`, HEAD `ac44a7dd088e1546ea3b9fb935df0ed3cc75be51`, index, pending tracked and untracked bytes. Snapshot and verify before edits. Check both [T-015](../verification/T-015/receipts/apk-identities.json) and [T-016](../verification/T-016/receipts/apk-identities.json) APK sets, manifests and archived inputs against their recorded states. T-016 supersedes some T-015 source bytes. Account for drift, never reset. Mark in progress.

2. [x] **Reproduce the missing submission.** Add `ShadingVisibilityTest.keepsMovingOnlyWhenBothGroupsWouldBeSkipped`. Use the existing zero-radius section helper with this test core, first without a probe. Run the focused JVM test and require expected 2, actual 0.

```kotlin
val board = BoardSize(12, 16)
val inside = listOf(section(6.0, 8.0))
val outside = listOf(section(20.0, 20.0))
val visibility = ShadingVisibility(inside)
visibility.prepare(outside, outside)
assertEquals(2, visibility.groups(RoutePoint(-12.0, 0.0), board, 20.0))
assertEquals(1, visibility.groups(RoutePoint(0.0, 0.0), board, 20.0))
```

3. [x] **Change only the debug selection.** In `ShadingVisibility.groups(translation, board, cellPx): Int`, compute the same fixed and moving bits. For culling only, map combined 0 to 2, preserve 1, 2 and 3. Reference stays 3. Pass the corrected mask as the original decision to the existing optional probe before restoration. Run the full focused class. Update the old double-miss expectations in `restorationOnlyAddsTheRequestedGroupOnOneCopy` to 2 and to 3 with fixed restored. In `uncertainOrChangingBoundsStaySafe` keep direct predicate assertions for the 12.04 edge at scales 20 and 40 and use a visible fixed middle to distinguish combined masks 3 and 1. Cover all four raw masks, probe present/absent, reference, adjacent translations and removal of overrides. Require all green.

4. [x] **Prove the board comparison cannot repair its own failure.** First add a failing native test for the corrected target and an offline negative test using the [original Vivo evidence](../verification/T-016/receipts/Vivof0a3f12f56c0/verified.json). Add an opt-in companion method `verifyCorrectedShadingParity` using a fresh alphanumeric `parityRunId` of 1–32 characters, skipped without that ID. Reuse the existing diagnostic sampling through a comparison-only branch. Never enter `investigate` restoration or plumbing in that branch, even on mismatch. Keep the old assertion and its course unchanged. Save board-only PNGs, masks and manifest under a fresh target-app `files/t017/<runId>/` before asserting success. Keep the first unexpected pair even if a later attempt passes.

5. [x] **Validate the complete evidence.** Reuse both T-016 histories, both mode orders, two pairs per order and the 94-pair lead-in per sequence. With no intervention expect 392 distinct single-draw samples, 224 comparisons and 16 targets at 268 × 348 dp, head ordinal 50, phase 0. Expect candidate masks 2, 2, 3, 3 respectively on (0, −16), (12, −16), (0, 0), (12, 0). Verify 56 fixed plus 112 moving paths versus reference 112 plus 112, and a separate four-copy straight DOWN reduction. Check modes, pose, observed counts, original and returned masks, PNG round trips and hashes. Require exact original equality and zero enumerated differences for every comparable same-pose check. Require each target to differ from both saved ordinal 41 phase 1 controls. Reject missing, duplicate, blank, ambiguous, unsupported, stale or restored samples. Test those rejection paths and a valid case. A collection pass alone cannot qualify.

6. [x] **Prove timing and safety checks offline.** Adapt the [T-015 tools](../verification/T-015/README.md) under T-017 with pair ID `t017`. Keep the existing trace schema, route and fixture receipt path. Update capture, analysis, shading validation and comparison together. Use only the new manifest’s exact hashes. Reuse [T-016 device safeguards](../verification/T-016/vivo.py) with the budget below. Test rejection of old hashes with the same mode name, incorrect order, skipped tests, insufficient exposure, unhealthy chunks, duplicate tokens, ambiguous first presentation, mismatched queue depths, paused sessions, deadline exhaustion and disconnect during restoration. Verify a simulated recovery restores both original hashes before offline processing. Require a passing offline suite.

7. [x] **Qualify on Studio-visible API 34.** Archive debug, companion and release APKs with input hashes. Require JVM and lint success, and release isolation with positive debug and companion controls including the new method. Verify both installed base APK hashes after each switch. Run the affected native suite, unchanged full seam comparison, submission test and Step 5 checks. Require exact expected methods, counts and results, allowing only the known opt-in skips without IDs. Run 30-second two-axis trace smokes per renderer with fresh IDs, seven-second chunks, actual shading counts, turns, crossings on both axes and valid display joins. Check ordinary input collection with emulator gestures, including accepted and rejected swipes. Keep screenshots and the parity probe off during timing. Requalify any changed pair before Vivo use.

8. [ ] **Protect device time.** Begin a persistent single-writer ledger before the first Vivo command. Cap active work at 2,700 seconds across attempts and reconnects, including setup, validation, installs, retries, transfers and restoration. Protect 720 seconds for real play and at least 180 for restoration. Stop pre-play work by 1,800 seconds and all sampling and transfers by 2,520 seconds, earlier if installation speed requires a larger reserve. Bound every command and start only work that fits. Record Y04 identity, 60 Hz, thermal and battery context and both starting hashes. Verify restorable originals before replacement. Never clear data or uninstall. Keep the same qualified pair throughout. Recheck installed hashes, repeat the full seam and count tests and Step 5 on Vivo before timing. Any visual failure, missing savings or invalid qualification stops timing. Preserve evidence and restore.

9. [ ] **Measure long-snake motion.** Pre-register fresh IDs in order for `candidate-reference`, `candidate-first`, `candidate-repeat`, `candidate-restored` with modes reference → visible_shading → visible_shading → reference. Run 215 active seconds each, seven-second chunks, [32 cells, two-axis wrap](../decisions/DD-026-two-axis-dense-vivo-replay.md), 240 ms moves. Verify identity, fixture completion, presented frames and actual submission savings. Retain every unsuccessful attempt. Never mix series, devices or APK pairs.

10. [ ] **Measure real input.** Confirm Dev is ready before starting the play window. Use two ordinary launches, reference then corrected, aiming for 32 cells. Budget up to 300 capture seconds each within the reserved window, allowing for overhead. Ask Dev about visible hesitations and late turns after each. No injected input on Vivo. At length ≥19 require at least ten traceable real queued turns per renderer after matching. Within equal queue depth and length bands 19–24, 25–31 and ≥32, take equal chronological counts from both, up to the smaller count per band. Show all eligible samples separately. Report recognition to acceptance, recognition to affected plan, recognition to first displayed turn, consecutive commits and commit to first display. Compute recognition-to-plan per sample by summing recognition-to-acceptance and acceptance-to-plan before calculating percentiles. Separate ready, rejected, unmatched and ambiguous events. Missing player or coverage leaves this part partial.

11. [ ] **Restore on every exit.** Stop capture, preserve run-specific files and restore the actual initial app and companion with replacement installs. Recheck both hashes within the hard limit. On transport loss, charge retries to the same ledger, verify identity before recovery and prioritize restoration. Report interruptions or unverified state immediately. Do remaining offline analysis after restoration.

12. [ ] **Judge and report.** Apply [P-017 §7](P-017-vivo-shading-and-responsiveness.md#7-how-we-will-know-it-works) and [DD-027](../decisions/DD-027-vivo-visible-shading.md). Use qualified presentations in parse-clean chunks only, never bridge gaps between chunks. Per replay require ≥100 eligible seconds, ≥25 straight DOWN four-copy seconds, turns and head crossings on both axes. Compare the first 25 eligible DOWN seconds including the whole last gap. Report actual exposure, p50/p95/p99/max, missed deadlines, counts and per-minute rates above 100 and 500 ms, broader freezes, missing time and attribution limits under [ISS-022](../issues/ISS-022-vivo-trace-slice-depth.md). Both corrected runs must individually reach whole-run p95 ≤50 ms, p99 ≤83.4 ms, fewer gaps above 100 ms per minute than either reference and no gaps above 500 ms including swaps. Judge upload suppression separately using recurrence in both matched references, zero candidate signatures and unambiguous association. Report real-turn counts, median, p95, worst and Dev’s feedback separately. Insufficient coverage is inconclusive. A slowdown or player-visible freeze prevents a smooth-play conclusion. Record the result, unresolved issues and next decision, recheck archives, pending files and index, then update task, tracker and worklog.

### Verification commands

From the repository root, run the focused test before the correction and again after it. The host tools below are deliverables. Record commands, hashes, exit codes and runner summaries.

```powershell
git status --short --branch
git rev-parse HEAD
.\gradlew.bat :app:testDebugUnitTest --tests '*ShadingVisibilityTest' --console=plain
.\gradlew.bat :app:assembleDebug :app:assembleDebugAndroidTest :app:testDebugUnitTest :app:lintDebug :app:assembleRelease --console=plain
$dir = 'docs/verification/T-017'
python -m unittest discover -s $dir -p 'test_*.py'
python "$dir/inspect_release.py"
python "$dir/qualify.py" --serial $api34 --run-id $freshId
python "$dir/vivo.py" --serial $vivo --register "$dir/attempts.json"
python "$dir/analyze.py" "$dir/local/$runId"
python "$dir/compare.py" "$dir/attempts.json"
git diff --check
```

Bind serials to confirmed devices and use fresh IDs. Run the Vivo entry only after the API 34 qualification receipt passes. The writer owns all device calls and waits for Dev before ordinary launches. Analyze each captured run. The qualification and device scripts must select `ShadingParityEvidenceTest`, `GameBoardTest`, `ClassicRendererExperimentTest` and `ClassicGestureTest` on API 34, the original parity and count methods on Vivo, and the opt-in `ClassicRendererExperimentTest#verifyCorrectedShadingParity` separately with its ID on each.

### Review focus

| Risk | Evidence required |
|---|---|
| A rule for one device or a changed nonzero selection | Steps 2–3, raw mask truth table and translation tests |
| A successful restoration hides a mismatch | Steps 4–5, no overrides, negative and positive evidence checks |
| Older APK or mixed trace series passes by name | Steps 6–9, identity checks and registered order |
| A delayed turn disappears from the reported sample | Steps 6, 10 and 12, all outcomes and matched samples |
| Retries consume play or restoration time | Steps 6, 8 and 11, simulated failures and final ledger |

## Definition of done

- [x] Preservation, TDD receipts, build, lint, JVM, offline suite, release inspection and Studio-visible API 34 qualification recorded.
- [ ] Complete exact visual evidence on both devices, required target and DOWN counts, no restoration during comparisons, and no performance run before qualification.
- [ ] Four qualified Vivo replays and matched real turns reported against all criteria. Separate the measured verdict from completion of the investigation. Missing required evidence remains partial.
- [ ] Device cap and reservations honored, initial hashes restored, archives and index preserved, linked results and handoff updated. No promotion.

## Existing behaviour that must not change

Keep [DD-017](../decisions/DD-017-native-renderer-presentation-contract.md), both clips, all 28 bands, layer order, artwork, continuous route, movement, engine rules, input, difficulty, lifecycle and launch guards. Ordinary and release launches stay on reference. Preserve the original parity assertion, replay course and existing historical evidence.

## Files and lines that matter

- Under `app/src/<source set>/java/com/acp/snakemath/`, edit `testDebug/core/ui/drawing/ShadingVisibilityTest.kt:10–105`, `debug/core/ui/drawing/ShadingVisibility.kt:79` and `androidTest/feature/classic/ClassicRendererExperimentTest.kt:221–365`. Reuse `ShadingParityEvidence.kt`, `ShadingParityProbe.kt`, `ClassicRendererTraceTest.kt` and `ClassicRendererReplayCourse.kt` unchanged.
- Create `docs/verification/T-017/` with `.gitignore`, `README.md`, `qualify.py`, `vivo.py`, `verify_run.py`, `inspect_release.py`, `capture.py`, `analyze.py`, `compare.py`, `test_vivo.py`, `test_parity.py`, `test_analysis.py`, `test_comparison.py`, `attempts.json`, `findings.md`, `receipts/{baseline,apk-identities,release-isolation,api34-qualification,vivo-ledger,final-preservation}.json`, `receipts/build-inputs.sha256`, per-attempt `receipts/<runId>/` and ignored `local/` for bulk inputs. Reuse T-015 SQL and trace configuration, T-012 trace health and the verified T-014 Trace Processor read-only.
- Update this task, [tracker](../task-tracker.md), [ISS-013](../issues/ISS-013-renderer-dense-frame-cost.md), [ISS-023](../issues/ISS-023-vivo-visible-shading-pixel-parity.md) and create `docs/worklog/T-017-YYYY-MM-DD.md` dated at execution.

## Reference

Use the same-device reference board at every pose. The [T-016 Vivo reference](../verification/T-016/receipts/Vivof0a3f12f56c0/boards/sequenceRC1R.png) identifies the target. Exact comparisons use the new pair. No screen redesign.

## Out of scope

Production enablement, fallback experiments, changed tolerances, altered art or clipping, different gameplay timing, rendering backend replacement, repeating the clip experiment, other devices, commits and publishing.

## Samsung follow-up

On 2026-12-13 Dev authorized a separate run on the connected Samsung SM-A366U. [DD-030](../decisions/DD-030-samsung-device-test.md) supersedes the device exclusion and package restoration rule for this run. Keep the qualified pair installed for manual testing. Restore the original display timeout and refresh setting, and verify the installed hashes. Keep Samsung results separate from the Vivo checklist and use the same remaining allowance.

- [x] [Samsung evidence](../verification/T-017/samsung-findings.md) recorded, including both player reports, the approved short restart, wrap analysis, incomplete replay qualification and verified phone settings. The [ledger](../verification/T-017/receipts/samsung-ledger.json) closed at 2,420.694 seconds. The Vivo steps remain open.
