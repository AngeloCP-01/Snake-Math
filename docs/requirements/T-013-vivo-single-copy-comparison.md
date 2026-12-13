# T-013 Run the Vivo comparison with single-copy controls

**Owner:** Dev, with Codex implementation · **Created:** 2026-12-05 · **Source:** [P-013](P-013-vivo-single-copy-controls.md), agreed by Dev on 2026-12-05, and [DD-024](../decisions/DD-024-vivo-shared-fixture-shape.md).

**Approval:** Approved on 2026-12-05 by Dev, who answered “yes” to the separate T-013 approval and execution question. Implementation was reserved for Session B.

**Session B result (2026-12-05):** Both API 34 smoke cases passed. Four fresh Vivo captures qualified with four targets per case. No associated display gap exceeded 100 ms. See the [findings](../verification/T-013/findings.md) and [worklog](../worklog/T-013-2026-12-05.md).

**Complexity and selected execution:** Complex. The companion change is small, but the result depends on APK provenance, physical capture, and qualifying displayed frames across cases. Dev selected `sol-high` inline in a new Session B. Local Codex settings for Session A specify `gpt-6.2-sol` with high reasoning. The live runtime ID was unavailable. The Session B Superpowers files were verified locally readable on 2026-12-05 at `C:/Users/ThinkPad/.codex/plugins/cache/openai-curated-remote/superpowers/7.0.1/skills/`.

**Session B handoff:** Read the tracker, P-013, DD-024, ISS-020 and the T-012 evidence listed below. Verify the execution profile and checkout, then add the failing starting-shape assertion before changing the fixture. Reuse the hash-verified T-012 app, build the new companion and verify both interior controls on API 34 before starting the four bounded Vivo captures. Steps 2–6 contain the build, smoke and capture commands.

## Requirement

Build a companion test APK that gives both interior cases single-copy targets. Capture a fresh Vivo matrix with the shared initial shape and compare at least three qualifying targets per case. Deliver the identified APK pair, trace evidence and conclusion for Dev.

## Steps

1. **Preflight the checkout and evidence.** Read P-013, DD-024, ISS-020, the T-012 findings and the current tracker. Verify separate T-013 approval, execution profile and local `executing-plans`, `test-driven-development` and `verification-before-completion` skills in the new Session B. Use `systematic-debugging` on failures. Record the branch, HEAD and working changes before editing. Confirm the T-012 app and release APK hashes and source identity from the existing receipt. Verify and preserve the original trace hashes, archived T-011 and T-012 APKs and the four raw T-012 captures. Mark T-013 in progress when implementation starts.
2. **Verify the fixture change test first.** In `ClassicEdgeTraceTest.productionEdgeTraceFixture`, assert through the existing ready state that the 11-cell snake starts at `(6,startY)` and ends, in order, with `(6,startY+8)`, `(5,startY+8)`, `(4,startY+8)`. Keep the existing per-commit path, apple, score and length checks. Run `.\gradlew.bat :app:assembleDebugAndroidTest --console=plain` and install the resulting test APK alongside the identified T-012 app. Run the opt-in `interior_straight` fixture once on the existing API 34 emulator to see the starting-shape assertion fail with the old layout. Then change only the fixture construction in `ClassicEdgeTraceTest.kt` to build nine cells at x=6 for y=`startY..startY+8` followed by the approved two rear cells. Use the same geometry shifted four rows for both wrap cases. Compute the apple choice through the existing row-major candidate logic. Each case must still run through the production owner, route and clock. Both turn cases queue RIGHT during the second UP plan.

   | Argument | Start head | UP lead-ins | Target | Target copies |
   | --- | --- | --- | --- | ---: |
   | `interior_straight` | (6,5) | (6,4), (6,3) | UP to (6,2) | 1 |
   | `interior_turn` | (6,5) | (6,4), (6,3) | RIGHT to (7,3) | 1 |
   | `straight_wrap` | (6,1) | (6,0), (6,15) | UP to (6,14) | 2 |
   | `turn_at_wrap` | (6,1) | (6,0), (6,15) | RIGHT to (7,15) | 2 |

3. **Build and identify the tested pair.** Run `.\gradlew.bat :app:assembleDebug :app:assembleDebugAndroidTest :app:testDebugUnitTest :app:lintDebug :app:assembleRelease --console=plain` with a 15-minute outer deadline. Compare production and debug source inputs to T-012 and use the archived T-012 app after verifying its recorded SHA-256. Archive the rebuilt test APK separately and record both paths, hashes, source inputs and runner. Reuse the T-012 release isolation receipt after verifying the archived release hash and the production source inputs. If generated app or release bytes differ, record which artifact the evidence applies to. Inspect any newly substituted APK with the existing isolation procedure in the T-013 folder before claiming coverage.
4. **Verify on API 34 before using a Vivo attempt.** Install the exact test pair on the existing approved Studio emulator using `adb -s <emulator> install -r <apk>` for each APK. Run the affected renderer and Classic screen/lifecycle suite plus the fixture without opt-in args via `am instrument`. Expect product passes and the existing expected opt-in assumptions. Smoke both named interior cases with fresh run IDs and the existing readiness gate and recorder. For each, require a passing fixture receipt, matched commit and display evidence, and one translation on every target draw in at least one complete replay. Use a 20-minute outer budget for native verification. A failed or unavailable smoke leaves the case unverified and does not consume the physical budget.
5. **Collect the fresh four-case Vivo matrix.** Verify the Vivo Y04/V2430 on Android 15/API 35 is awake, unlocked and foreground-ready within the initial 10-minute setup window. Verify both installed APK hashes and the installed runner, replacing with `-r` if needed to retain app data. Prefer the existing Studio Profiler procedure when controls are available. Otherwise use the previously verified ADB Perfetto recorder with an unchanged copy of the T-012 17-second config. Keep one foreground writer, fresh `t013-*` run IDs, the three-second warmup, the fixture’s four replays per attempt, and the same display and trace settings across cases. Keep the `(6,0)→(6,15)` crossing separately labeled for both edge cases. Release the fixture gate only after trace readiness and wait for the final presentation and result receipt. Allow at most two started attempts per case within 45 active minutes of capture and analysis. Count failures, retain all outcomes and use the T-012 limits of 10 seconds for ordinary ADB commands, 30 seconds for each pull, 120 seconds for the fixture and 180 seconds per capture. Record setup and build/regression waits separately. Stop when all cases qualify or a limit or host loss prevents further eligible data.
6. **Analyze and deliver.** Reuse the T-012 frame and health queries. Require the approved paths and direction with 11 cells and no growth, expected copies on every target draw, a matched target and following displayed pose, and trace health adequate for the window. Match the fixture IDs and installed pair to each capture. Reject mismatches and record the reason. Associate draws with the innermost completed app frame token and its SurfaceFlinger display token. Take the same number of complete replays per case in capture order, with at least three each, and select them before reading gap outcomes. Compare actual plan-to-commit exposure, gap counts over 100 ms and 500 ms, entry and exit gaps, and the longest associated main and RenderThread waits. Exclude setup, reset and deliberate pauses. State whether the short observations support the turn-plus-wrap relationship, leave it unsupported on those windows or leave the comparison inconclusive.
7. **Update project records.** Save identities, attempts, native smoke, analysis and findings under `docs/verification/T-013/`. Keep APKs and raw traces under its ignored `local/` directory. Record tool, model, session, waits and exact checks in a new worklog. Update the tracker and T-013 checkboxes. Record whether ISS-020’s single-copy fixture criterion was met. Update ISS-013 from the evidence and confirm T-012’s retained hashes before delivery.

### Capture and analysis commands

Run with the existing local Python and Trace Processor. Copy the two helper files into the new task’s ignored folder so its output stays separate from T-012. Set `$serial`, `$case` and `$run` for each invocation.

```powershell
$runner = 'docs/verification/T-013/local/runner'
New-Item -ItemType Directory -Force $runner | Out-Null
Copy-Item 'docs/verification/T-012/capture.py','docs/verification/T-012/vivo-trace.pbtxt' $runner
python "$runner/capture.py" $serial $case $run
$trace = "$runner/local/$run/capture.pftrace"
trace_processor_shell query --full-sort --format csv -f docs/verification/T-012/compare.sql $trace
trace_processor_shell query --full-sort --format csv -f docs/verification/T-012/trace-health.sql $trace
```

For the ordinary affected suite, use this runner on the approved API 34 emulator.

```powershell
$classes = 'com.acp.snakemath.core.ui.drawing.GameBoardTest,com.acp.snakemath.feature.classic.ClassicGameScreenTest,com.acp.snakemath.feature.classic.ClassicGameLifecycleTest,com.acp.snakemath.feature.classic.ClassicEdgeTraceTest'
adb -s $serial shell am instrument -w -r -e class $classes com.acp.snakemath.test/androidx.test.runner.AndroidJUnitRunner
```

### Review focus

- A stale or mismatched APK pair can yield the expected head path with the old body. Verify both installed hashes and the starting-shape assertion.
- One-copy status can fail near the end of interpolation. Check every measured target draw in each accepted replay.
- Open Vivo frame ancestors can attach several frame tokens to one draw. Verify unique associations and a displayed post-target pose through the existing frame query.
- A missing frame or invalid trace must produce an incomplete replay. Retain the attempt and specify which evidence failed before aggregating.
- Entry gaps, exit gaps and crossing controls can share a display boundary. Report their scopes individually and exclude fixture resets from stall metrics.

## Definition of done

- [x] The companion starts the same translated 11-cell shape in all four cases. The fixture shape assertion fails on the original layout and passes with the new shape.
- [x] The app and companion APKs have separate verified hashes and source identity. Build, JVM, lint, release isolation and affected native test results have receipts. The installed Vivo pair is verified if the device is available.
- [x] Both interior cases produce one-copy, display-associated native smoke evidence. Target directions and lengths match the fixture.
- [x] The fresh Vivo matrix has at least three qualifying targets per case, the same sample count per case, and separately labeled crossing controls. A case below the minimum has a specific recorded blocker and the matrix stays partial.
- [x] Findings include gap counts, longest waits, exposures, attempt outcomes and a conclusion limited to the observed windows. The original traces and T-011/T-012 artifacts are hash-verified and preserved.

## Existing behaviour that must not change

- The production owner, renderer, trace marker names, frame association contract, Classic rules, three-cell starts and existing MDAS and Home flow.
- The opt-in runner, case names, required args, 12×16 board, 240 ms clock, fixed apple, lead-ins and target destinations.
- The T-011 work and T-012 artifacts, including the original companion and four original capture results.

## Files and lines that matter

- `app/src/androidTest/java/com/acp/snakemath/feature/classic/ClassicEdgeTraceTest.kt:60` and `:113` — construct the correct initial shape and assert it through the real fixture. The case table begins at line 181.
- `docs/verification/T-012/capture.py`, `vivo-trace.pbtxt`, `compare.sql`, `trace-health.sql`, `inspect_release.py` and `retest.md` — source configuration, capture and analysis tooling, release inspection and Studio workflow. Reuse the originals.
- Create `docs/verification/T-013/.gitignore`, `README.md`, `attempts.json`, `findings.md` and receipts for APK identity, device setup, checks and captures. Archive APKs and bulk traces in `docs/verification/T-013/local/`.
- Update `docs/task-tracker.md`, this task, `docs/issues/ISS-020-vivo-interior-fixture-copy-count.md` and `docs/issues/ISS-013-renderer-dense-frame-cost.md` from the evidence. Create `docs/worklog/T-013-YYYY-MM-DD.md` from the worklog template.

## Reference

[P-013](P-013-vivo-single-copy-controls.md), [DD-024](../decisions/DD-024-vivo-shared-fixture-shape.md), [T-012 capture handoff](../verification/T-012/retest.md), [original APK identity](../verification/T-012/receipts/apk-identities.json), [T-012 attempt register](../verification/T-012/attempts.json) and [T-012 findings](../verification/T-012/findings.md).

## Out of scope

- Production renderer or gameplay changes, performance fixes, new tracing APIs, Studio automation, or broader device coverage.
- Substituting the earlier edge traces for fresh runs, revising the original T-012 outcomes, optimizing draw bounds, or collecting ordinary-play confirmation.
- Builds, native tests and physical capture before a separately approved Session B. Publishing, committing or merging requires its own authorization.
