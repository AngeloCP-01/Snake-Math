# T-016 Diagnose the Vivo Classic shading mismatch

**Owner:** Dev, with Codex implementation · **Created:** 2026-12-12 · **Source:** [P-016](P-016-vivo-shading-parity.md), agreed by Dev on 2026-12-12, and [DD-028](../decisions/DD-028-vivo-shading-parity.md).

**Approval:** Dev separately approved T-016 on 2026-12-12 by answering “yes” to inline Sol High execution in a new Session B.

**Complexity and routing:** Complex. Draw identity, wrap geometry and capture timing interact. [Session A](codex://threads/01a268b4-7fec-7600-9410-a43982d11afa) used `gpt-6.3-astra` high. Dev selected inline `sol-high` for Session B instrumentation and verification. Superpowers 7.1.0 planning and required implementation skills were readable under `C:/Users/ThinkPad/.codex/plugins/cache/openai-curated-remote/superpowers/7.1.0/skills/`.

**Session B handoff:** Confirm Sol High against live metadata. Complete Step 1 before editing, then start Step 2 with the failing restoration test and the focused `ShadingVisibilityTest` command under [Verification commands](#verification-commands). Qualify on Studio-visible API 34 before starting the 15-minute Vivo ledger. Reserve at least the final three minutes for restoration. Diagnose and report only.

**Session B execution (2026-12-12).** Dev authorized inline Astra High in [the implementation session](codex://threads/01a26ab2-9e37-7791-804c-7a564f6d65cf) after the live profile check and confirmed Studio visibility. [Baseline](../verification/T-016/receipts/baseline.json), [API 34 qualification](../verification/T-016/receipts/api34-qualification.json), [attempt register](../verification/T-016/attempts.json).

## Requirement

Determine whether the [Vivo Y04 failure](../verification/T-015/receipts/vivo-parity.log) follows a specific shading omission, varies with capture sequence or remains unexplained. Supply reproducible evidence for the next decision while preserving ordinary Classic play.

## Steps

Use `executing-plans`, `test-driven-development`, `systematic-debugging` for failures and `verification-before-completion`. Work inline. For each new behavior save the focused failing result, implement the minimum change, then save its passing rerun. Keep experimental findings separate from failures of the diagnostic itself.

1. [x] **Preserve the starting state.** Verify approval, runtime, skills, [tracker](../task-tracker.md), [T-015 worklog](../worklog/T-015-2026-12-12.md), [ISS-023](../issues/ISS-023-vivo-visible-shading-pixel-parity.md) and [prior preservation](../verification/T-015/receipts/final-preservation.json). Compare branch `feature/t011-renderer-performance` and HEAD `ac44a7dd088e1546ea3b9fb935df0ed3cc75be51`. Snapshot pending tracked and untracked inputs and record the index before editing. Check all three [T-015 APKs](../verification/T-015/receipts/apk-identities.json), the manifest hash and its 138 inputs. Account for drift without resetting files. Keep old evidence read-only. Mark T-016 in progress.

2. [x] **Prove a single-copy restoration.** Start with `ShadingVisibilityTest.restorationOnlyAddsTheRequestedGroupOnOneCopy`. Use middle (6,8), head and tail (20,20), board 12 × 16, scale 20. At translation (0,0) expect mask 1 normally, 3 with moving restored and 1 again when removed. At (−12,0) both groups miss and the first copy’s override must leave mask 0. Also test fixed-only, force-all, head-only visibility, reference always 3 and the absence of a probe.

   Use a debug-only, fixture-scoped `ShadingParityProbe` supplied through a composition local, with inert release defaults. Pass it from `GameBoard` through `SnakeDrawing` to the existing visibility helper. For each copy keep the original mask (fixed 1, combined moving 2) and return only that mask OR the requested restoration bits for that translation. Reference always submits both. Record actual returned masks, middle/head/tail bounds, translated bounds and scale. Keep the existing predicate and ribbon loop unchanged. No global toggle, intent extra or new player mode.

3. [x] **Prove the evidence can distinguish a difference from a bad sample.** In `ShadingParityEvidenceTest` compare identical 3 × 2 boards, then change pixels (2,0) and (0,1). Require count 2, inclusive bounds (0,0)–(2,1), first coordinate (2,0) in row order, both ARGB values and exactly those two highlighted pixels. Test unequal sizes, incompatible formats, blank captures, the previous pose repeated, wrong mode, missing or reused draw IDs and an ambiguous draw association. Each must prevent a causal verdict. Test unstable same-mode controls and failed reinstatement too.

   Implement `compareBoards(reference: Bitmap, candidate: Bitmap): BoardDifference` in the companion. Retain `Bitmap.sameAs` on the originals, record dimensions, config and color space, and report any disagreement with pixel enumeration. Save lossless PNGs and a difference mask for comparable pairs. Keep unsupported comparisons explicit. Verify saved images against the captured pixels. Write outside drawing under target app `files/t016/<runId>/` with fresh validated IDs, unique sample names and a manifest. Never capture the full display.

4. [x] **Bind evidence to real draws.** Add an opt-in `diagnoseVisibleShadingParity` alongside the original unchanged parity assertion. First demonstrate that a missing probe fails the evidence check. Reuse `ShadingBoard`, the [course](../../app/src/androidTest/java/com/acp/snakemath/feature/classic/ClassicRendererReplayCourse.kt) and the real board. In memory, bracket each draw with a new sequence number, requested sample, actual renderer identity, pose, phase, board size, playable rectangle, cell scale, translations and Step 2 records. For each group, 28 times the number of enabled copies must equal the existing observer’s path count. Verify identity for both modes. A fresh draw and matching semantics are necessary but cannot alone prove the captured frame. Keep all candidate draw records if association is ambiguous.

5. [x] **Exercise the two histories.** Follow the exact original order from 252 dp through 268 dp, 348 dp high, including short poses, sampled dense poses and phases. Preserve the preceding ordinal 41 phase 1 pair, the first mismatch if earlier and the target at ordinal 50 phase 0. Confirm head (0,14) → (0,15), tail (3,0) → (3,15) and apple (6,8). Also open a fresh fixture directly at the target. For each history run both reference-first and candidate-first target orders, keeping the lead-in unchanged. Capture two independent pairs per order, **16 target images minimum per device**. Request fresh redraws and verify distinct draw IDs. Compare within modes, across modes and against the preceding distinct pose. Preserve the first attempt even if later samples agree.

6. [x] **Test causality only on stable evidence.** Require repeatable cross-mode differences and identical valid same-mode controls in both orders for the history being tested. First force every group on in the candidate. If that matches reference, restore one actually skipped (translation, group) at a time against the normal candidate, then reinstate the skip. Repeat the successful sequence independently. Attribute a trigger only if the reference is recovered exactly and the original difference returns on both cycles with unchanged other decisions. If no group was skipped, no single restoration works, controls vary or the discrepancy follows capture order, report those observations separately. Never infer a GPU cause from bounds or a clean rerun.

7. [x] **Qualify before Vivo use.** Build and archive the new debug, companion and release APKs and input hashes. Verify release isolation with positive controls for the debug probe and companion method, preserving T-015 checks. On Studio-visible API 34, verify installed hashes for each pair. Run the archived parity test unchanged, then the new pair’s affected native tests and Steps 4–6. With no natural mismatch, exercise restoration plumbing on a known skipped group and verify the mask change separately. Require complete, readable evidence and passing original API 34 checks. Resolve harness errors and requalify any changed pair before Vivo use.

8. [x] **Use at most 900 active Vivo seconds.** Start a persistent ledger before the first Vivo setup command. Include verification, installs, tests, transfers, retries and restoration. Use one writer, fresh attempt IDs, bounded command timeouts and cumulative time across reconnects. Reserve the last 180 seconds for restoration, increasing the reserve if setup indicates slower installs. Do not start work that cannot fit. Record starting serial, device identity and both installed package hashes. If the original T-015 pair is absent or differs, establish a verified way to restore the actual initial state before replacing anything. Never clear data or uninstall.

   Run the archived test unchanged first. Preserve its actual test summary, including any new failure site. Then use the exact API 34 qualified diagnostic pair for Steps 4–6. Check installed hashes after each switch. Pull and verify only this run’s evidence. Stop sampling by the reserve deadline, restore the original pair without clearing data and recheck hashes. Stop all device work at the cap. Report any interruption or unverified restoration immediately. No manual play is needed.

9. [x] **Review and report.** Compare like-for-like captures within each device and build. Publish a table by history, order, mode, draw ID and restoration with image links, differences, skipped copies and limitations. Separate the archived outcome, diagnostic validity, reproducible trigger and unknown mechanism. Account for every attempt and elapsed second. Recheck archived inputs, pending changes and index. Update task, tracker, issues and worklog with actual evidence, model/session accounting and any missing coverage. Leave T-015 partial.

### Verification commands

Run from the repository root. The T-016 inspection script and native tests below are deliverables. Use focused tests for each red/green cycle.

```powershell
git status --short --branch
git rev-parse HEAD
.\gradlew.bat :app:testDebugUnitTest --tests '*ShadingVisibilityTest' --console=plain
.\gradlew.bat :app:assembleDebug :app:assembleDebugAndroidTest :app:testDebugUnitTest :app:lintDebug :app:assembleRelease --console=plain
python docs/verification/T-016/inspect_release.py
git diff --check
```

Bind `$serial`, `$appApk` and `$companionApk` to the verified device and matched pair. Check the paths and SHA-256 of both installed base APKs against the selected manifest. Select a fresh alphanumeric `$runId` of up to 32 characters per diagnostic attempt. Use the Step 8 timeouts and budget for every Vivo command.

```powershell
adb -s $serial install -r $appApk
adb -s $serial install -r $companionApk
$runner = 'com.acp.snakemath.test/androidx.test.runner.AndroidJUnitRunner'
$experiment = 'com.acp.snakemath.feature.classic.ClassicRendererExperimentTest'
# Archived pair on each device
adb -s $serial shell am instrument -w -r -e class "$experiment#visibleShadingMatchesReferenceAcrossSeams" $runner
# Diagnostic pair on API 34 only, including the original assertion
adb -s $serial shell am instrument -w -r -e class "com.acp.snakemath.feature.classic.ShadingParityEvidenceTest,com.acp.snakemath.core.ui.drawing.GameBoardTest,$experiment" $runner
# Diagnostic pair on each device
adb -s $serial shell am instrument -w -r -e class "$experiment#diagnoseVisibleShadingParity" -e parityRunId $runId $runner
```

Require the expected method names, test counts and assertion results in runner output. A process exit alone cannot establish success. The opt-in method skips without a run ID. Validate that a recorded mismatch remains visible in the evidence even when evidence collection succeeds.

### Review focus

| Failure mode | Required check |
|---|---|
| Restoration leaks into another copy or launch | Step 2 masks and Step 7 launch tests |
| Conversion or format hides a bitmap difference | Step 3 original equality, format checks and PNG round-trip |
| Repeated captures share a draw or show the previous pose | Steps 3–5 invalid sample tests and preceding images |
| A transient recovery looks like a fix | Steps 3 and 6 negative controls and repeated reinstatement |
| Wrong build or lost transport consumes restoration time | Steps 7–8 hash checks, recorded deadlines and final package state |

## Definition of done

- [x] Baseline, archived pair, new artifact identities, red/green results, JVM, lint, release isolation and API 34 qualification recorded before Vivo work.
- [x] Archived test result and diagnostic evidence on both devices include both histories, orders and independent redraws. Every reported difference is traceable to saved images and per-copy evidence or explicitly marked uncomparable.
- [x] Restoration controls executed where eligible. Any attribution meets Step 6. An unreproduced or unstable result is explicitly inconclusive. Missing required captures leave the task partial.
- [x] Device ledger is within 900 seconds, original installed state verified, prior evidence preserved, worklog and issue links updated. No performance or production acceptance inferred.

**Result.** Completed on 2026-12-12. The [Vivo findings](../verification/T-016/findings.md) isolate the moving-group omission on (0, −16) at the target. The [ledger](../verification/T-016/receipts/vivo-ledger.json) records 216.250 seconds including verified restoration. [Worklog](../worklog/T-016-2026-12-12.md). T-015 remains partial.

## Existing behaviour that must not change

- Keep [DD-017](../decisions/DD-017-native-renderer-presentation-contract.md), [DD-026](../decisions/DD-026-two-axis-dense-vivo-replay.md) and [DD-027](../decisions/DD-027-vivo-visible-shading.md). Preserve both clips, paths, 28 bands, layer order, wrap, gameplay, launch guards, exact comparison and existing fixture selection.
- Default and release use reference. Keep all overrides confined to the instrumented debug fixture. No release capture, file writing, extra bounds computation or diagnostic controls.

## Files and lines that matter

Under `app/src/<source set>/java/com/acp/snakemath/`, use the following source sets and pre-edit anchors.

- `testDebug/core/ui/drawing/ShadingVisibilityTest.kt:46` and `debug/core/ui/drawing/ShadingVisibility.kt:10–84` for mask tests and observation. Add `debug/core/ui/drawing/ShadingParityProbe.kt`. Mirror only inert signatures in `release/core/ui/drawing/ShadingVisibility.kt:8–16`.
- `main/core/ui/drawing/GameBoard.kt:43–112` and `main/core/ui/drawing/SnakeDrawing.kt:13–45,95–110` for fixture wiring and recording the decisions used for drawing.
- Extend `androidTest/feature/classic/ClassicRendererExperimentTest.kt:154–280`. Add `ShadingParityEvidence.kt` and `ShadingParityEvidenceTest.kt` beside it. Reuse `ClassicRendererReplayCourse.kt` unchanged.
- Create `docs/verification/T-016/` with `.gitignore`, `README.md`, `inspect_release.py` adapted from [T-015](../verification/T-015/inspect_release.py), `findings.md`, `attempts.json`, `receipts/apk-identities.json`, `receipts/release-isolation.json`, `receipts/vivo-ledger.json`, per-attempt `receipts/<runId>/` and ignored `local/` for archives.
- Update this task, [tracker](../task-tracker.md), [ISS-023](../issues/ISS-023-vivo-visible-shading-pixel-parity.md) and [ISS-013](../issues/ISS-013-renderer-dense-frame-cost.md). Create `docs/worklog/T-016-YYYY-MM-DD.md` dated at execution.

## Reference

The [original assertion](../verification/T-015/receipts/vivo-parity.log) and the same-device reference board define the comparison. This investigation introduces no screen design. Compare every board pixel including playable edges, corners and surrounding frame.

## Out of scope

Fixing the renderer or capture procedure, changing tolerances, new rendering modes, performance replays, ordinary swipe tests, other devices, changing app data, promotion, commits and publication.
